package com.pt2vhf.sondefinder

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Handler
import android.os.VibrationEffect
import android.os.Vibrator

/**
 * Proximity detector, Geiger-counter style: short clicks whose rate rises on a log scale as you get
 * closer, from one click every ~2.5 s at 5 km to ~16 per second within 5 m (slightly irregular,
 * like a real counter). Vibration joins in under 500 m; a different tone under 15 m.
 * [distance] is the distance (m) to the target, or null; [onLabel] refreshes the button text.
 */
class Detector(private val ctx: Context, private val ui: Handler, private val distance: () -> Float?,
               private val onLabel: (Float?) -> Unit) {

    companion object {
        const val MAX_M = 5000f    // starts clicking at 5 km

        /** Time between clicks (ms) at [d] metres, before the random jitter. */
        fun baseIntervalMs(d: Float): Double {
            val x = (d.coerceIn(5f, MAX_M) / 5f).toDouble()
            return 60.0 * Math.pow(x, Math.log(2500.0 / 60.0) / Math.log(MAX_M / 5.0))
        }
    }

    var on = false
        private set
    private var tone: ToneGenerator? = null
    private var nextBeepAt = 0L
    private var lastLabelAt = 0L

    fun set(on: Boolean) {
        this.on = on
        ui.removeCallbacks(loop)
        if (on) {
            if (tone == null) tone = try { ToneGenerator(AudioManager.STREAM_MUSIC, 90) } catch (e: Exception) { null }
            nextBeepAt = 0; ui.post(loop)
        } else {
            tone?.release(); tone = null
        }
        onLabel(distance())
    }

    private val loop = object : Runnable {
        override fun run() {
            if (!on) return
            val d = distance()
            val now = System.currentTimeMillis()
            if (now - lastLabelAt > 500) { onLabel(d); lastLabelAt = now }
            if (d != null && d <= MAX_M && now >= nextBeepAt) {
                val jitter = 0.75 + Math.random() * 0.5
                nextBeepAt = now + (baseIntervalMs(d) * jitter).toLong().coerceAtLeast(40L)
                tone?.startTone(if (d < 15) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP, if (d < 15) 60 else 18)
                if (d < 500) try {
                    val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                    v.vibrate(VibrationEffect.createOneShot(if (d < 15) 80 else 20, VibrationEffect.DEFAULT_AMPLITUDE))
                } catch (_: Exception) {}
            }
            ui.postDelayed(this, 20)
        }
    }
}
