package com.pt2vhf.sondefinder

/**
 * What the screen shows, from the SondeHub answers: which sondes are in the filter, which one is
 * selected, and the track/prediction of the selected one. No screen state here; [load] and
 * [detail] block on the network and run on the screen's background threads.
 */
object SondeFeed {
    const val POLL_MS = 5_000L        // nearby poll interval (one request at a time, never queued)

    /** History windows change slowly: poll every 2 min, unless a sonde is flying. */
    fun pollInterval(windowH: Int, all: List<Sonde>, now: Long): Long {
        val flying = all.any { now - it.timeMs < FlightLogic.LIVE_MS }
        return if (windowH > 24 && !flying) 120_000L else POLL_MS
    }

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

    /** Which prediction the screen shows (not written yet: see SondeFeedTest). */
    fun prediction(live: Prediction?, shown: Prediction?, lookedUp: Prediction?): Prediction? = null

    /** Null fields: that request failed. */
    class Detail(val track: List<Point>?, val pred: Prediction?)

    /** Blocking (network): track and prediction of a sonde last heard [ageMs] ago. */
    fun detail(serial: String, ageMs: Long, archived: SondeHub.Flight?): Detail {
        var tr = try { SondeHub.track(serial, trackDuration(ageMs)) } catch (e: Exception) { null }
        var pr = try { SondeHub.prediction(serial) } catch (e: Exception) { null }
        // old flights: no live track/prediction any more, use the archived summary
        if (archived != null) {
            if (tr.isNullOrEmpty()) tr = archived.frames
            if (pr == null && archived.landing != null) pr = Prediction(listOf(archived.landing))
        }
        return Detail(tr, pr)
    }
}
