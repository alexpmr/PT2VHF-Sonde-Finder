package com.pt2vhf.sondefinder

/** MQTT 3.1.1 packets of the SondeHub live feed (not written yet: see MqttTest). */
object Mqtt {
    const val CONNACK = 2
    const val PUBLISH = 3
    const val PINGRESP = 13
    val PINGREQ = ByteArray(0)
    val DISCONNECT = ByteArray(0)

    fun connect(clientId: String, keepAliveSec: Int): ByteArray = ByteArray(0)
    fun subscribe(id: Int, topics: List<String>): ByteArray = ByteArray(0)
    fun unsubscribe(id: Int, topics: List<String>): ByteArray = ByteArray(0)

    class Packet(val type: Int, val flags: Int, val body: ByteArray) {
        val connackCode: Int get() = -1
        fun publish(): Pair<String, String>? = null
    }

    class Reader {
        fun feed(chunk: ByteArray): List<Packet> = emptyList()
    }
}
