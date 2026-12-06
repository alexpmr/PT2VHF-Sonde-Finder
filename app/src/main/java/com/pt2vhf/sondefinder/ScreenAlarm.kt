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
 * away whose predicted landing is near. Plays the sound and vibrates, then hands the sondes to
 * [onHits] (each sonde only once). [kmSetting] is the distance chosen in Settings (0 = off).
 */
class ScreenAlarm(private val ctx: Context, private val ui: Handler, private val kmSetting: () -> Int,
                  private val onHits: (List<FlightLogic.AlarmHit>) -> Unit) {
    private val io = Executors.newSingleThreadExecutor()
    private var busy = false
    private var lastAt = 0L
    private val alerted = HashSet<String>()

    fun check(lat: Double, lon: Double) {
        val km = kmSetting()
        // "also with the app closed": LandingAlarmService checks and notifies, even with the app open
        if (km <= 0 || busy || LandingAlarm.inService(ctx)) return
        val now = System.currentTimeMillis()
        if (now - lastAt < LandingAlarm.INTERVAL_MS) return
        lastAt = now; busy = true
        val done = HashSet(alerted)
        io.execute {
            val hits = try { LandingAlarm.check(lat, lon, km, done, now) } catch (e: Exception) { emptyList() }
            ui.post {
                busy = false
                if (hits.isNotEmpty() && kmSetting() > 0) {
                    hits.forEach { alerted.add(it.serial) }
                    ring()
                    onHits(hits)
                }
            }
        }
    }

    /** The distance changed in Settings: check again right away and forget who was already announced. */
    fun reset() { alerted.clear(); lastAt = 0 }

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
