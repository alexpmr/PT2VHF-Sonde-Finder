package com.pt2vhf.sondefinder

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.VibrationEffect
import android.os.Vibrator
import java.util.concurrent.Executors

/**
 * Landing alarm while the app is open. Every minute while enabled: flying sondes up to 400 km
 * away whose predicted landing is near. SondeHub is asked which sondes are flying only every few
 * minutes; their predictions arrive by the live feed. Plays the sound and vibrates, then hands the
 * sondes to [onHits] (each sonde only once). [kmSetting] is the distance chosen in Settings (0 = off).
 */
class ScreenAlarm(private val ctx: Context, private val ui: Handler, private val kmSetting: () -> Int,
                  private val feed: PredictionFeed, private val onHits: (List<FlightLogic.AlarmHit>) -> Unit) {
    private val io = Executors.newSingleThreadExecutor()
    private var busy = false
    private var lastAt = 0L
    private var flying: Set<String> = emptySet() // sondes in the air around, as of [flyingAt]
    private var flyingAt = 0L
    private val alerted = HashSet<String>()

    fun check(lat: Double, lon: Double) {
        val km = kmSetting()
        if (km <= 0 || busy) return
        val now = System.currentTimeMillis()
        if (now - lastAt < LandingAlarm.INTERVAL_MS) return
        lastAt = now; busy = true
        val done = HashSet(alerted)
        val known = flying
        val ask = now - flyingAt >= LandingAlarm.DISCOVER_MS
        io.execute {
            // a request that fails keeps the sondes already known, and is made again at the next check
            val asked = if (ask) try { LandingAlarm.flying(lat, lon, now) } catch (e: Exception) { null } else null
            val hits = try { LandingAlarm.check(lat, lon, km, asked ?: known, done, feed, now) } catch (e: Exception) { emptyList() }
            ui.post {
                busy = false
                if (asked != null) { flying = asked; flyingAt = now }
                if (hits.isNotEmpty() && kmSetting() > 0) {
                    hits.forEach { alerted.add(it.serial) }
                    ring()
                    onHits(hits)
                }
            }
        }
    }

    /** The distance changed in Settings: check again right away and forget who was already announced. */
    fun reset() { alerted.clear(); lastAt = 0; flying = emptySet(); flyingAt = 0; feed.alarm(emptySet()) }

    fun shutdown() { io.shutdownNow() }

    private fun ring() {
        try {
            ToneGenerator(AudioManager.STREAM_ALARM, 100).let { t ->
                t.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 2500)
                ui.postDelayed({ t.release() }, 3000)
            }
        } catch (_: Exception) {}
        try {
            (ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
                .vibrate(VibrationEffect.createWaveform(longArrayOf(0, 600, 300, 600, 300, 600), -1))
        } catch (_: Exception) {}
    }
}
