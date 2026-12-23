package com.pt2vhf.sondefinder

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import java.io.IOException
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Landing predictions from SondeHub's live feed (MQTT over WebSocket), the way SondeHub asks apps to
 * get them: since 12/2026 its REST predictor answers 403 to third-party apps.
 * https://github.com/projecthorus/sondehub-infra/wiki/MQTT-Websockets
 *
 * One connection, and one topic per sonde (never a wildcard): the sonde on screen and, with the
 * landing alarm on, the ones flying around. SondeHub publishes a prediction per flying sonde about
 * once a minute. The last one of each sonde is kept, so a sonde shows it again at once when it is
 * selected again or has just landed.
 */
class PredictionFeed(private val onPrediction: (String, Prediction) -> Unit) {
    companion object {
        const val KEEP_ALIVE_S = 60         // promised to the server; a ping goes every PING_S
        const val PING_S = 30L
        const val SILENT_MS = 90_000L       // nothing received for this long, pings included: connection dead
        const val RETRY_MS = 15_000L        // wait before connecting again; doubles on each failure...
        const val RETRY_MAX_MS = 300_000L   // ...up to this, so a server in trouble is left alone
        const val KEEP = 100                // predictions kept before the ones no longer listened to go
    }

    private val io = Executors.newSingleThreadScheduledExecutor()
    private val http by lazy { OkHttpClient() }
    private val clientId = "pt2vhf-sondefinder-" + UUID.randomUUID().toString().take(8)
    private val latest = ConcurrentHashMap<String, Prediction>()

    // everything below is only touched on [io]
    private var active = false
    private var selected: String? = null
    private var alarm: Set<String> = emptySet()
    private var url: String? = null
    private var ws: WebSocket? = null
    private var generation = 0              // callbacks of a connection already given up are ignored
    private var ready = false               // the server accepted the connection (CONNACK)
    private var subscribed: Set<String> = emptySet()
    private var reader = Mqtt.Reader()
    private var packetId = 0
    private var lastRxAt = 0L
    private var retryMs = RETRY_MS
    private var retry: ScheduledFuture<*>? = null

    init { io.scheduleWithFixedDelay({ guard { keepAlive() } }, PING_S, PING_S, TimeUnit.SECONDS) }

    /** The sonde on screen, while it is in the air (null: none). */
    fun select(serial: String?) = post { if (selected != serial) { selected = serial; sync() } }

    /** The flying sondes the landing alarm watches. */
    fun alarm(serials: Set<String>) = post { if (alarm != serials) { alarm = serials; sync() } }

    /** Off while the app is not on the screen: the connection closes, what was asked for is remembered. */
    fun active(on: Boolean) = post { if (active != on) { active = on; sync() } }

    /** Last prediction received for a sonde in this run of the app. */
    fun latest(serial: String): Prediction? = latest[serial]

    fun latest(serials: Collection<String>): Map<String, Prediction> =
        serials.mapNotNull { s -> latest[s]?.let { s to it } }.toMap()

    fun shutdown() { post { active = false; sync() }; io.shutdown() }

    private fun guard(f: () -> Unit) { try { f() } catch (e: Exception) {} }
    private fun post(f: () -> Unit) { try { io.execute { guard(f) } } catch (e: RejectedExecutionException) {} }
    /** logcat, tag PredictionFeed: what the feed did (sonde serials and landing places are public data). */
    private fun log(m: String) { Log.i("PredictionFeed", m) }
    private fun nextId(): Int { packetId = packetId % 65535 + 1; return packetId }

    private fun wanted(): Set<String> =
        if (!active) emptySet() else (alarm + listOfNotNull(selected)).filter { SondeHub.predictionTopic(it) != null }.toSet()

    /** Brings the connection in line with what is wanted: open it, close it, or change the topics. */
    private fun sync() {
        val want = wanted()
        if (want.isEmpty()) { close(); return }
        val s = ws
        if (s == null) { if (retry == null) open(); return } // a retry is waiting: do not jump the queue
        if (!ready) return // the topics go out once the server accepts the connection
        val drop = subscribed - want
        val add = want - subscribed
        if (drop.isNotEmpty()) s.send(Mqtt.unsubscribe(nextId(), drop.mapNotNull { SondeHub.predictionTopic(it) }).toByteString())
        if (add.isNotEmpty()) s.send(Mqtt.subscribe(nextId(), add.mapNotNull { SondeHub.predictionTopic(it) }).toByteString())
        if (drop.isNotEmpty() || add.isNotEmpty()) log("listening to ${want.size} sonde(s): ${want.take(5).joinToString(",")}")
        subscribed = want
        if (latest.size > KEEP) latest.keys.retainAll(want)
    }

    private fun request(address: String) = Request.Builder().url(address)
        .header("Sec-WebSocket-Protocol", "mqtt").header("User-Agent", SondeHub.UA).build()

    private fun open() {
        // SondeHub says where the feed is; asked once per run of the app
        val address = url ?: (try { SondeHub.feedUrl() } catch (e: Exception) { SondeHub.FEED_URL }).also { url = it }
        val req = try { request(address) } catch (e: IllegalArgumentException) { url = SondeHub.FEED_URL; request(SondeHub.FEED_URL) }
        val gen = ++generation
        log("connecting to $address")
        reader = Mqtt.Reader(); ready = false; subscribed = emptySet(); lastRxAt = System.currentTimeMillis()
        ws = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) =
                post { if (gen == generation) webSocket.send(Mqtt.connect(clientId, KEEP_ALIVE_S).toByteString()) }
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) =
                post { if (gen == generation) received(bytes.toByteArray()) }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null) }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = post { if (gen == generation) lost() }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = post { if (gen == generation) lost() }
        })
    }

    private fun received(chunk: ByteArray) {
        lastRxAt = System.currentTimeMillis()
        val packets = try { reader.feed(chunk) } catch (e: IOException) { drop(); return }
        for (p in packets) {
            if (p.type == Mqtt.CONNACK) {
                if (p.connackCode != 0) { log("refused by the server: ${p.connackCode}"); drop(); return }
                ready = true
                log("connected")
                sync()
            } else if (p.type == Mqtt.PUBLISH) {
                val (serial, pred) = p.publish()?.let { SondeHub.parsePrediction(it.second) } ?: continue
                if (serial !in subscribed) continue
                retryMs = RETRY_MS // the feed works: the next failure starts from the short wait again
                if (latest.put(serial, pred) == null) pred.landing?.let { log("first prediction of $serial: ${pred.path.size} points, landing ${it.lat},${it.lon}") }
                onPrediction(serial, pred)
            }
        }
    }

    private fun keepAlive() {
        val s = ws ?: return
        if (System.currentTimeMillis() - lastRxAt > SILENT_MS) { log("silent for over ${SILENT_MS / 1000} s"); drop() }
        else if (ready) s.send(Mqtt.PINGREQ.toByteString())
    }

    /** The connection ended or failed: try again later, waiting longer each time. */
    private fun lost() {
        ws = null; ready = false; subscribed = emptySet()
        if (wanted().isEmpty() || retry != null) return
        log("connection lost, trying again in ${retryMs / 1000} s")
        retry = io.schedule(Runnable { guard { retry = null; sync() } }, retryMs, TimeUnit.MILLISECONDS)
        retryMs = minOf(retryMs * 2, RETRY_MAX_MS)
    }

    /** Bad data or silence: give this connection up and treat it as lost. */
    private fun drop() { generation++; ws?.cancel(); lost() }

    /** Nothing is wanted any more: say goodbye and forget the retry. */
    private fun close() {
        retry?.cancel(false); retry = null
        val s = ws ?: return
        generation++
        if (ready) s.send(Mqtt.DISCONNECT.toByteString())
        s.close(1000, null)
        log("closed")
        ws = null; ready = false; subscribed = emptySet()
    }
}
