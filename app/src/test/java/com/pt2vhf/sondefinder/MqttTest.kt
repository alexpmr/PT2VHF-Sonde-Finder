package com.pt2vhf.sondefinder

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

/**
 * MQTT 3.1.1 packets of the SondeHub live feed. The bytes sent are the ones a probe sent to
 * wss://ws-reader.v2.sondehub.org/ on 22/12/2026 (answered with CONNACK 0 and the predictions).
 */
class MqttTest {
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }
    private fun text(s: String) = s.toByteArray(Charsets.UTF_8)

    /** A PUBLISH as the server sends it: topic, optional packet id (QoS > 0), payload. */
    private fun publish(topic: String, payload: ByteArray, qos: Int = 0): ByteArray {
        val t = text(topic)
        val body = bytes(t.size shr 8, t.size and 255) + t + (if (qos > 0) bytes(0, 7) else ByteArray(0)) + payload
        val len = ArrayList<Int>()
        var n = body.size
        do { var d = n % 128; n /= 128; if (n > 0) d = d or 128; len.add(d) } while (n > 0)
        return bytes(0x30 or (qos shl 1)) + bytes(*len.toIntArray()) + body
    }

    @Test fun connectPacket() {
        val expected = bytes(0x10, 20, 0, 4) + text("MQTT") + bytes(4, 2, 0, 60, 0, 8) + text("pt2vhf-x")
        assertArrayEquals(expected, Mqtt.connect("pt2vhf-x", 60))
    }

    @Test fun subscribeSeveralTopicsInOnePacket() {
        val expected = bytes(0x82, 32, 0, 1, 0, 12) + text("prediction/A") + bytes(0, 0, 12) + text("prediction/B") + bytes(0)
        assertArrayEquals(expected, Mqtt.subscribe(1, listOf("prediction/A", "prediction/B")))
    }

    @Test fun unsubscribePacket() {
        val expected = bytes(0xA2, 16, 0, 2, 0, 12) + text("prediction/A")
        assertArrayEquals(expected, Mqtt.unsubscribe(2, listOf("prediction/A")))
    }

    @Test fun pingAndDisconnect() {
        assertArrayEquals(bytes(0xC0, 0), Mqtt.PINGREQ)
        assertArrayEquals(bytes(0xE0, 0), Mqtt.DISCONNECT)
    }

    @Test fun readerJoinsPacketsCutAnywhere() {
        val payload = text("x".repeat(300) + "ação") // over 127 bytes: the length takes two bytes
        val stream = bytes(0x20, 2, 0, 0) + publish("prediction/X1", payload) + bytes(0xD0, 0)
        val r = Mqtt.Reader()
        val got = ArrayList<Mqtt.Packet>()
        for (cut in listOf(0..2, 3..5, 6..199, 200 until stream.size)) got.addAll(r.feed(stream.sliceArray(cut)))
        assertEquals(listOf(Mqtt.CONNACK, Mqtt.PUBLISH, Mqtt.PINGRESP), got.map { it.type })
        assertEquals(0, got[0].connackCode)
        val (topic, body) = got[1].publish()!!
        assertEquals("prediction/X1", topic)
        assertEquals("x".repeat(300) + "ação", body)
    }

    @Test fun readerGivesEveryPacketOfOneChunk() {
        val stream = publish("a", text("1")) + publish("b", text("2")) + publish("c", text("3"))
        assertEquals(listOf("a=1", "b=2", "c=3"), Mqtt.Reader().feed(stream).map { p -> p.publish()!!.let { "${it.first}=${it.second}" } })
    }

    @Test fun publishWithQosSkipsThePacketId() {
        val p = Mqtt.Reader().feed(publish("prediction/X1", text("{}"), qos = 1)).single()
        assertEquals(Pair("prediction/X1", "{}"), p.publish())
    }

    @Test fun connackRefused() {
        val p = Mqtt.Reader().feed(bytes(0x20, 2, 0, 5)).single()
        assertEquals(5, p.connackCode)
        assertNull(p.publish()) // not a PUBLISH
    }

    @Test fun brokenPublishIsNull() {
        // topic length says 200 bytes, the packet has 3
        assertNull(Mqtt.Reader().feed(bytes(0x30, 5, 0, 200, 1, 2, 3)).single().publish())
    }

    @Test fun oversizedPacketIsRefused() {
        try {
            Mqtt.Reader().feed(bytes(0x30, 0xFF, 0xFF, 0xFF, 0x7F)) // 268 MB announced
            fail("expected IOException")
        } catch (e: IOException) {
            assertTrue(e.message!!.isNotEmpty())
        }
    }
}
