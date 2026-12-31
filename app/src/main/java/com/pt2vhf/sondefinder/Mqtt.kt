package com.pt2vhf.sondefinder

import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * The few MQTT 3.1.1 packets the SondeHub live feed needs (connect, subscribe at QoS 0, ping), as
 * plain bytes: no screen, no network here (unit tested). The transport is [PredictionFeed].
 */
object Mqtt {
    const val CONNACK = 2
    const val PUBLISH = 3
    const val PINGRESP = 13
    val PINGREQ = byteArrayOf(0xC0.toByte(), 0)
    val DISCONNECT = byteArrayOf(0xE0.toByte(), 0)

    /** Largest packet accepted. A prediction is ~10 kB; more than this is not the feed we asked for. */
    const val MAX_PACKET = 1 shl 20

    private fun str(s: String): ByteArray {
        val b = s.toByteArray(Charsets.UTF_8)
        return byteArrayOf((b.size shr 8).toByte(), b.size.toByte()) + b
    }

    private fun packet(first: Int, body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(body.size + 5)
        out.write(first)
        var n = body.size
        do { var d = n % 128; n /= 128; if (n > 0) d = d or 128; out.write(d) } while (n > 0)
        out.write(body)
        return out.toByteArray()
    }

    private fun u16(n: Int) = byteArrayOf((n shr 8).toByte(), n.toByte())

    /** Clean session, no user or password. */
    fun connect(clientId: String, keepAliveSec: Int): ByteArray =
        packet(0x10, str("MQTT") + byteArrayOf(4, 2) + u16(keepAliveSec) + str(clientId))

    fun subscribe(id: Int, topics: List<String>): ByteArray =
        packet(0x82, topics.fold(u16(id)) { b, t -> b + str(t) + byteArrayOf(0) })

    fun unsubscribe(id: Int, topics: List<String>): ByteArray =
        packet(0xA2, topics.fold(u16(id)) { b, t -> b + str(t) })

    class Packet(val type: Int, val flags: Int, val body: ByteArray) {
        /** CONNACK return code (0 = accepted); -1 for any other packet. */
        val connackCode: Int get() = if (type == CONNACK && body.size >= 2) body[1].toInt() and 255 else -1

        /** Topic and text of a PUBLISH; null for any other packet, or a broken one. */
        fun publish(): Pair<String, String>? {
            if (type != PUBLISH || body.size < 2) return null
            val topicLen = ((body[0].toInt() and 255) shl 8) or (body[1].toInt() and 255)
            val start = 2 + topicLen + if (flags and 6 != 0) 2 else 0 // QoS > 0 carries a packet id
            if (start > body.size) return null
            return Pair(String(body, 2, topicLen, Charsets.UTF_8), String(body, start, body.size - start, Charsets.UTF_8))
        }
    }

    /** Puts the packets back together: the WebSocket may cut one in pieces or send several at once. */
    class Reader {
        private var buf = ByteArray(0)

        /** Packets completed by [chunk]. Throws when the stream announces a packet over [MAX_PACKET]. */
        fun feed(chunk: ByteArray): List<Packet> {
            buf += chunk
            val out = ArrayList<Packet>()
            var at = 0
            while (true) {
                // fixed header: type/flags, then the length in 1 to 4 bytes (7 bits each, low first)
                var len = 0; var shift = 0; var i = at + 1; var known = false
                while (i < buf.size && i <= at + 4) {
                    val d = buf[i++].toInt() and 255
                    len = len or ((d and 127) shl shift); shift += 7
                    if (d and 128 == 0) { known = true; break }
                }
                if (!known) {
                    if (i > at + 4) throw IOException("MQTT: packet length over 4 bytes")
                    break
                }
                if (len > MAX_PACKET) throw IOException("MQTT: packet of $len bytes")
                if (buf.size - i < len) break
                val first = buf[at].toInt() and 255
                out.add(Packet(first shr 4, first and 15, buf.copyOfRange(i, i + len)))
                at = i + len
            }
            if (at > 0) buf = buf.copyOfRange(at, buf.size)
            return out
        }
    }
}
