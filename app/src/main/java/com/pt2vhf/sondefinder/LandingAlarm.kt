package com.pt2vhf.sondefinder

import android.content.Context

/** Landing alarm check, run by the screen while the app is open (ScreenAlarm). */
object LandingAlarm {
    const val INTERVAL_MS = 60_000L     // one check per minute
    const val DISCOVER_MS = INTERVAL_MS
    const val SEARCH_M = 400_000        // flying sondes this far away may still land near the user
    val KM = intArrayOf(0, 2, 5, 10, 20, 50)
    const val DEFAULT_KM = 5            // on at 5 km until the user chooses another distance (or off) in Settings

    /**
     * Blocking (network): flying sondes whose predicted landing is within [km] of the user. The
     * predictions come from the live [feed], told here which sondes to listen to: a sonde seen for
     * the first time is announced on a later check, once its prediction has arrived (about a minute).
     */
    fun check(lat: Double, lon: Double, km: Int, alerted: Set<String>, feed: PredictionFeed,
              now: Long = System.currentTimeMillis()): List<FlightLogic.AlarmHit> {
        val flying = SondeHub.nearby(lat, lon, SEARCH_M, 15 * 60)
            .filter { FlightLogic.phase(it.velV, now - it.timeMs) != Phase.NONE }
            .map { it.serial }.filter { it !in alerted }
        feed.alarm(flying.toSet())
        return FlightLogic.alarmHits(lat, lon, km * 1000.0, feed.latest(flying), now, alerted)
    }

    /** One line per sonde: "S1234567: predicted landing 3.20 km from you (~12 min)". */
    fun lines(c: Context, hits: List<FlightLogic.AlarmHit>, now: Long = System.currentTimeMillis()): String =
        hits.joinToString("\n") { h ->
            val d = if (h.distM < 1000) String.format(MainActivity.BR, "%.0f m", h.distM)
                else String.format(MainActivity.BR, "%.2f km", h.distM / 1000)
            val eta = if (h.landing.timeMs > now) " " + c.getString(R.string.alarm_eta, ((h.landing.timeMs - now) / 60_000).toInt()) else ""
            c.getString(R.string.alarm_line, h.serial, d, eta)
        }

    fun km(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE).getInt("alarmKm", DEFAULT_KM).takeIf { it in KM } ?: 0
}
