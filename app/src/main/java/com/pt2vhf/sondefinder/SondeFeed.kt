package com.pt2vhf.sondefinder

/**
 * What the screen shows, from the SondeHub answers: which sondes are in the filter, which one is
 * selected, and the track/prediction of the selected one. No screen state here; [load] and
 * [detail] block on the network and run on the screen's background threads.
 */
object SondeFeed {
    // SondeHub asks apps not to poll: one request, then its live feed (PredictionFeed). The feed has
    // no "sondes near a place", so the list is still asked on a timer, as seldom as the screen can bear:
    // https://github.com/projecthorus/sondehub-infra/wiki/API-(Beta)
    const val POLL_MS = 60_000L       // the list while a sonde is flying (one request at a time, never queued)
    const val IDLE_MS = 120_000L      // ...and while none is
    const val FAIL_MS = 30_000L       // after a list request that failed
    const val REC_MS = 600_000L       // recovery reports
    const val TRACK_MS = 300_000L     // track of a flying sonde; in between it grows with the positions that arrive
    const val RETRY_MS = 60_000L      // a track request that failed
    const val LOOK_MS = 600_000L      // a flight summary that failed or had no landing is asked again after this
    const val STEP_MS = 2_000L        // feed positions closer than this to the one on screen are skipped

    /** When to ask for the list again: once a minute while a sonde flies, every two minutes otherwise. */
    fun pollInterval(all: List<Sonde>, now: Long, failed: Boolean = false): Long = when {
        failed -> FAIL_MS
        all.any { now - it.timeMs < FlightLogic.LIVE_MS } -> POLL_MS
        else -> IDLE_MS
    }

    /**
     * Whether to ask (again) for the track and flight summary of the sonde on screen, [sinceMs] after
     * the last answer: at once for another sonde ([same] false); a flying one ([live]) every few
     * minutes; one that landed only while its landing place is unknown, since its track no longer
     * changes. [ok]: the last track request worked.
     */
    fun detailDue(same: Boolean, ok: Boolean, live: Boolean, hasLanding: Boolean, sinceMs: Long): Boolean = when {
        !same -> true
        !ok -> sinceMs > RETRY_MS
        live -> sinceMs > TRACK_MS
        else -> !hasLanding && sinceMs > LOOK_MS
    }

    /** A feed position replaces the one on screen: same sonde and far enough ahead (several receivers send the same seconds). */
    fun fresher(shown: Sonde, frame: Sonde): Boolean = frame.serial == shown.serial && frame.timeMs >= shown.timeMs + STEP_MS

    /** The feed can be ahead of the list: the sonde on screen never goes back in time. */
    fun newest(shown: Sonde?, listed: Sonde): Sonde =
        if (shown != null && shown.serial == listed.serial && shown.timeMs > listed.timeMs) shown else listed

    /** The list with the newer position of [s] in its place. */
    fun withNewest(list: List<Sonde>, s: Sonde): List<Sonde> =
        list.map { if (it.serial == s.serial && s.timeMs > it.timeMs) s else it }

    /** The track with a newer position at its end. An empty track stays empty: the flight so far has not arrived yet. */
    fun extend(track: List<Point>, s: Sonde): List<Point> =
        if (track.isEmpty() || s.timeMs <= track.last().timeMs) track
        else track + Point(s.lat, s.lon, s.alt, s.timeMs, s.velH, s.temp)

    /** A frame from a receiver that does not decode everything keeps what the previous frame of the same sonde had. */
    fun fill(frame: Sonde, prev: Sonde): Sonde = if (frame.serial != prev.serial) frame else frame.copy(
        type = frame.type.ifBlank { prev.type },
        freq = if (frame.freq.isNaN()) prev.freq else frame.freq,
        temp = if (frame.temp.isNaN()) prev.temp else frame.temp,
        pressure = if (frame.pressure.isNaN()) prev.pressure else frame.pressure)

    /** Archived flights plus live sondes, one entry per serial: the most recently heard wins. */
    fun merge(hist: Collection<SondeHub.Flight>, live: List<Sonde>): List<Sonde> {
        val merged = HashMap<String, Sonde>()
        for (f in hist) merged[f.sonde.serial] = f.sonde
        for (o in live) { val p = merged[o.serial]; if (p == null || o.timeMs >= p.timeMs) merged[o.serial] = o }
        return merged.values.toList()
    }

    /** "Hide recovered" drops the sondes already found, except the one chosen by hand. */
    fun visible(list: List<Sonde>, hideRecovered: Boolean, rec: Map<String, Recovery>, manual: String?): List<Sonde> =
        if (hideRecovered) list.filter { rec[it.serial]?.recovered != true || it.serial == manual } else list

    /** Manual choice if still present, else the most recently heard (ties → nearest, by [dist]). */
    fun pick(list: List<Sonde>, manual: String?, dist: (Sonde) -> Float): Sonde? =
        list.firstOrNull { it.serial == manual }
            ?: list.sortedWith(compareByDescending<Sonde> { it.timeMs / 30_000 }.thenBy { dist(it) }).firstOrNull()

    /**
     * Track period long enough to include the whole flight of a sonde last heard [ageMs] ago
     * (a flight lasts ~2–3 h). The API accepts only some values: 6h, 12h, 1d, 3d.
     */
    fun trackDuration(ageMs: Long): String {
        val h = ageMs / 3_600_000L
        return when { h < 3 -> "6h"; h < 9 -> "12h"; h < 21 -> "1d"; else -> "3d" }
    }

    class Query(val lat: Double, val lon: Double, val radiusM: Int, val lastSec: Int, val manual: String?,
                val hideRecovered: Boolean,
                /** Ask again for the recovery reports; otherwise [knownRec] is used. */
                val wantRec: Boolean, val knownRec: Map<String, Recovery>,
                /** Ask again for the archived flights (windows over 3 days); otherwise [knownHist]. */
                val wantHist: Boolean, val knownHist: Map<String, SondeHub.Flight>)

    /** [rec] is null when the reports were not asked for, or the request failed. */
    class Result(val list: List<Sonde>, val chosen: Sonde?, val rec: Map<String, Recovery>?,
                 val hist: Map<String, SondeHub.Flight>)

    /** Blocking (network): the sondes in the filter and the one to show. */
    fun load(q: Query, dist: (Sonde) -> Float): Result {
        val rec = if (q.wantRec) try {
            // reports arrive after the landing, so look a month past the window
            SondeHub.recovered(q.lat, q.lon, q.radiusM, q.lastSec + 30 * 86400)
        } catch (e: Exception) { null } else null
        // live data covers only the last few days; older flights come from the summaries
        val live = SondeHub.nearby(q.lat, q.lon, q.radiusM, minOf(q.lastSec, 3 * 86400))
        val hist = if (q.wantHist) SondeHub.history(q.lat, q.lon, q.radiusM, q.lastSec.toLong()).associateBy { it.sonde.serial }
            else q.knownHist
        val list = visible(merge(hist.values, live), q.hideRecovered, rec ?: q.knownRec, q.manual)
        return Result(list, pick(list, q.manual, dist), rec, hist)
    }

    /**
     * The prediction the screen shows: the live feed's when there is one; else the one already on
     * the screen for this sonde; the one-time lookup of the flight summary only fills an empty card
     * (it can be older than what the feed sent while the sonde was flying).
     */
    fun prediction(live: Prediction?, shown: Prediction?, lookedUp: Prediction?): Prediction? = live ?: shown ?: lookedUp

    /**
     * The track the screen shows: the new one; if that request failed or came empty, the one already
     * on the screen for this sonde; else the key frames of the flight summary (old flights have no
     * live track any more).
     */
    fun track(fresh: List<Point>?, shown: List<Point>, frames: List<Point>?): List<Point> =
        fresh?.takeIf { it.isNotEmpty() } ?: shown.ifEmpty { frames ?: emptyList() }

    /** [track] null: that request failed. [flight]: the flight summary, given or looked up now. */
    class Detail(val track: List<Point>?, val flight: SondeHub.Flight?) {
        /** The landing kept in the summary: a place, without the path or the time. */
        val pred: Prediction? get() = flight?.landing?.let { Prediction(listOf(it)) }
    }

    /**
     * Blocking (network): track of a sonde last heard [ageMs] ago and its flight summary: [known]
     * (from the archive or an earlier lookup) or, with [lookUp], asked now. The prediction of a
     * sonde in the air is not asked for: it arrives by itself (PredictionFeed).
     */
    fun detail(s: Sonde, ageMs: Long, known: SondeHub.Flight?, lookUp: Boolean): Detail {
        val tr = try { SondeHub.track(s.serial, trackDuration(ageMs)) } catch (e: Exception) { null }
        val fl = known ?: if (lookUp) try { SondeHub.flight(s) } catch (e: Exception) { null } else null
        return Detail(tr, fl)
    }
}
