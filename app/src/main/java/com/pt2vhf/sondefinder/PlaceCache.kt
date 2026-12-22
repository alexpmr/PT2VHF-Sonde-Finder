package com.pt2vhf.sondefinder

import android.content.Context
import android.os.Handler
import java.util.Locale
import java.util.concurrent.Executors

/** Addresses of points on the map: looked up one at a time in the background and remembered. */
class PlaceCache(private val ctx: Context, private val ui: Handler, private val onReady: () -> Unit) {
    private val io = Executors.newSingleThreadExecutor()
    private var busy = false
    private val found = LinkedHashMap<String, String>() // "lat,lon" (4 decimals ≈ 10 m) → address or ""

    private fun key(lat: Double, lon: Double) = String.format(Locale.US, "%.4f,%.4f", lat, lon)

    /** Address of the point if already looked up (never asks for it). */
    fun known(lat: Double, lon: Double): String? = found[key(lat, lon)]?.ifBlank { null }

    /** Address of the point if known; otherwise asks for it (one lookup at a time) and returns null. */
    fun get(lat: Double, lon: Double): String? {
        val k = key(lat, lon)
        found[k]?.let { return it.ifBlank { null } }
        if (!busy) {
            busy = true
            io.execute {
                val a = Places.lookup(ctx.applicationContext, lat, lon)
                ui.post {
                    busy = false
                    if (found.size > 50) found.remove(found.keys.first())
                    found[k] = a ?: ""
                    onReady()
                }
            }
        }
        return null
    }

    fun shutdown() { io.shutdownNow() }
}
