package com.pt2vhf.sondefinder

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapView
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.roundToInt

class MainActivity : Activity(), LocationListener {

    companion object {
        /** Serial of the sonde to select when the screen opens from an alarm. */
        const val EXTRA_SERIAL = "serial"
        const val MAX_RADIUS_KM = RadiusScale.MAX_KM
        const val DEFAULT_RADIUS_KM = RadiusScale.DEFAULT_KM  // filter until the user changes it...
        const val DEFAULT_WINDOW_H = 24   // ...and the last 24 h (must be one of WINDOWS_H)
        val WINDOWS_H = intArrayOf(1, 3, 6, 12, 24, 48, 168, 360, 720, 2160, 4320, 8760)
        const val STALE_MS = 30_000L      // no fresh list for this long: say so instead of "live"
        val ACCENT = Color.parseColor("#FF8A3D")
        val BLUE = Color.parseColor("#4DA3FF")
        val WHITE = Color.parseColor("#E8EDF1")
        val GREEN = Color.parseColor("#3DDC84")
        val AMBER = Color.parseColor("#FFC43D")
        val RED = Color.parseColor("#FF5C7A")
        val MUTED = Color.parseColor("#9AA7B2")
        val BR: Locale get() = Locale.getDefault()
    }

    private lateinit var map: SondeMap
    private lateinit var compass: CompassView

    private val ui = Handler(Looper.getMainLooper())
    // One job in flight per executor: a new poll is skipped while the previous one runs, so a slow
    // network can never build a queue of old requests (that once left the map 25 min behind).
    private val io = Executors.newSingleThreadExecutor()        // sonde list
    private val detailIo = Executors.newSingleThreadExecutor()  // track + prediction of the selected sonde
    private var listBusy = false
    private var detailBusy = false
    private var lastOkAt = 0L
    private var alarmKm = 0
    private var altFeet = false   // Settings: altitude in feet instead of metres
    private var tempF = false     // Settings: temperature in °F instead of °C
    private var speedUnit = Units.KMH // Settings: horizontal speed in km/h, m/s or knots
    private var vSpeedUnit = Units.MS // Settings: vertical speed in m/s or knots
    private var showHeight = false    // altitude cards show the height above the ground (tap to switch)

    private var me: Location? = null
    private var sonde: Sonde? = null
    private var track: List<Point> = emptyList()
    private var pred: Prediction? = null
    // flight summaries asked one sonde at a time (the landing of a flight that is over), and when
    private val looked = HashMap<String, SondeHub.Flight>()
    private val lookedAt = HashMap<String, Long>()
    // history (/sondes/summary), cached: it only changes when the filter or place changes
    private var histFlights: Map<String, SondeHub.Flight> = emptyMap()
    private var histKey = ""
    private var histAt = 0L
    private var sortByAge = false
    private var detailSerial: String? = null
    private var lastDetailAt = 0L
    private var detailOk = true        // the last track request of the sonde on screen worked
    private var netError: String? = null
    private var limitedUntil = 0L      // SondeHub refused the requests: nothing is asked until then
    private var onScreen = false
    private var emptyResult = false
    private var targetLanding = false
    private var compassMode = false
    private var mapHeadingUp = false
    private var lastMapRot = 0f
    private var lastConeHeading = -999f // map beam last drawn heading
    private var autoFitDone = false
    private var all: List<Sonde> = emptyList()
    private var manualSerial: String? = null
    private var radiusKm = DEFAULT_RADIUS_KM
    private var pendingSerial: String? = null // from the alarm notification: select it once the list arrives
    private var windowH = DEFAULT_WINDOW_H
    private var recoveries: Map<String, Recovery> = emptyMap()
    private var lastRecAt = 0L
    private var hideRecovered = false

    private lateinit var head: HeadingTracker
    private val detector: Detector = Detector(this, ui, { targetDistance() }) { updateDetectorLabel(it) }
    private val places: PlaceCache = PlaceCache(this, ui) { renderPlaces() }
    // SondeHub's live feed: positions of the sonde on screen, and landing predictions (its and the alarm's)
    private val feed = PredictionFeed({ s -> ui.post { onLive(s) } }) { serial, p ->
        ui.post { if (sonde?.serial == serial) { pred = p; render(); updateMap() } } }
    private val alarm: ScreenAlarm = ScreenAlarm(this, ui, { alarmKm }, feed) { showAlarm(it) }
    private lateinit var locations: LocationManager

    // ---------------------------------------------------------------- lifecycle

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        setContentView(R.layout.activity_main)
        head = HeadingTracker(this, { me }) { if (compassMode) renderCompass() else { rotateMap(); updateCone() } }
        locations = getSystemService(LOCATION_SERVICE) as LocationManager

        getSharedPreferences("cfg", MODE_PRIVATE).let {
            radiusKm = it.getInt("radiusKm", DEFAULT_RADIUS_KM).coerceIn(1, MAX_RADIUS_KM); windowH = it.getInt("windowH", DEFAULT_WINDOW_H)
            // 1.13.0: the old 6 h default becomes 12 h once (6 h was almost always the untouched default)
            if (!it.getBoolean("window12", false)) {
                if (windowH == 6) { windowH = 12; it.edit().putInt("windowH", 12).apply() }
                it.edit().putBoolean("window12", true).apply()
            }
            hideRecovered = it.getBoolean("hideRecovered", false)
            mapHeadingUp = it.getBoolean("mapHeadingUp", false)
            mapStyle = it.getString("mapStyle", "dark") ?: "dark"
            mapBrightness = it.getInt("mapBrightness", 0)
            sortByAge = it.getBoolean("sortByAge", false)
            alarmKm = LandingAlarm.km(this)
            detectorWanted = it.getBoolean("detectorOn", true)
            altFeet = it.getBoolean("altFeet", false)
            tempF = it.getBoolean("tempF", false)
            speedUnit = it.getInt("speedUnit", Units.KMH).coerceIn(Units.KMH, Units.KN)
            vSpeedUnit = if (it.getInt("vSpeedUnit", Units.MS) == Units.KN) Units.KN else Units.MS
            showHeight = it.getBoolean("showHeight", false)
        }
        setupMap(savedInstanceState)
        if (mapHeadingUp) ui.postDelayed({ setMapHeadingUp(true, false) }, 1000)
        compass = findViewById(R.id.compass)
        compass.setOnLongClickListener { showAlignDialog(); true }
        findViewById<TextView>(R.id.btnHeadingMode).setOnClickListener {
            head.toggleGpsWhenMoving()
            renderHeadingMode(); head.update()
        }
        renderHeadingMode()
        findViewById<View>(R.id.btnSound).setOnClickListener {
            setDetector(!detector.on)
            Toast.makeText(this, if (detector.on) R.string.detector_on_toast else R.string.detector_off, Toast.LENGTH_SHORT).show()
        }
        findViewById<View>(R.id.btnFilter).setOnClickListener { showFilterDialog() }
        findViewById<View>(R.id.btnList).setOnClickListener { showListDialog() }
        findViewById<View>(R.id.btnAuto).setOnClickListener { select(null) }
        findViewById<View>(R.id.btnDetector).setOnClickListener { setDetector(!detector.on) }

        findViewById<View>(R.id.navMap).setOnClickListener { showCompass(false) }
        findViewById<View>(R.id.navCompass).setOnClickListener { showCompass(true) }
        findViewById<View>(R.id.segLast).setOnClickListener { targetLanding = false; render() }
        findViewById<View>(R.id.segLand).setOnClickListener { targetLanding = true; render() }
        findViewById<View>(R.id.btnCenter).setOnClickListener { fitAll() }
        findViewById<View>(R.id.btnOrient).setOnClickListener { setMapHeadingUp(!mapHeadingUp, true) }
        findViewById<View>(R.id.btnAbout).setOnClickListener { Dialogs.about(this) }
        findViewById<View>(R.id.btnSettings).setOnClickListener { showSettings() }
        for (id in listOf(R.id.vAlt, R.id.cAlt)) (findViewById<View>(id).parent as View).setOnClickListener { toggleHeight() }
        findViewById<View>(R.id.sheetHandle).setOnClickListener { setSheetCollapsed(!sheetCollapsed) }
        setSheetCollapsed(getSharedPreferences("cfg", MODE_PRIVATE).getBoolean("sheetCollapsed", false))
        showTitle()
        StoreUpdate.check(this, false)
        UsagePing.maybeSend(this)
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            // Android 13+ (and predictive back on 16): onBackPressed is no longer called
            onBackInvokedDispatcher.registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT) { handleBack() }
        }
        findViewById<View>(R.id.btnCenter).setOnLongClickListener { fitEverything(); true }
        findViewById<View>(R.id.btnCopy).setOnClickListener { showCopyShare() }
        findViewById<View>(R.id.btnNav).setOnClickListener { navigate() }
        showCompass(false)
        render()
        pendingSerial = intent?.getStringExtra(EXTRA_SERIAL)
        TesterInvite.maybeShow(this)
    }

    /** Tap on the alarm notification while the screen is already open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val serial = intent.getStringExtra(EXTRA_SERIAL) ?: return
        showCompass(false)
        if (all.any { it.serial == serial }) select(serial) else pendingSerial = serial
    }

    override fun onResume() {
        super.onResume()
        map.onResume()
        startLocation()
        head.register()
        onScreen = true
        feed.active(true)
        ui.post(poll)
        ui.post(tick)
        detector.set(detectorWanted) // onPause silences it; back on screen it returns to what the user left
        StoreUpdate.onResume(this)
    }

    override fun onPause() {
        super.onPause()
        map.onPause()
        head.unregister()
        onScreen = false
        feed.active(false)
        try { locations.removeUpdates(this) } catch (_: SecurityException) {}
        ui.removeCallbacks(poll)
        ui.removeCallbacks(tick)
        detector.set(false)
    }

    override fun onStart() { super.onStart(); map.onStart() }
    override fun onStop() { super.onStop(); map.onStop() }
    override fun onLowMemory() { super.onLowMemory(); map.onLowMemory() }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); map.onSaveInstanceState(outState) }

    override fun onDestroy() {
        super.onDestroy()
        map.onDestroy()
        io.shutdownNow(); detailIo.shutdownNow(); alarm.shutdown(); places.shutdown(); feed.shutdown()
    }

    // ---------------------------------------------------------------- map

    private fun setupMap(saved: Bundle?) {
        map = SondeMap(this, findViewById<MapView>(R.id.map), saved, mapStyle, mapBrightness)
        findViewById<View>(R.id.btnMapStyle).setOnClickListener { showMapSettings() }
        map.onOtherClick = { serial -> select(serial) }
        map.onSelectedClick = { showCompass(true) }
        map.onLandingClick = { targetLanding = true; showCompass(true) }
        map.onBearing = { b ->
            findViewById<View>(R.id.btnOrient).rotation = -b
            updateChipArrow()
        }
    }

    private fun ll(lat: Double, lon: Double) = LatLng(lat, lon)

    private fun fitEverything() {
        val pts = ArrayList<LatLng>()
        me?.let { pts.add(ll(it.latitude, it.longitude)) }
        for (o in all) pts.add(ll(o.lat, o.lon))
        if (pts.size < 2) { fitAll(); return }
        map.fit(pts, 50)
    }

    private fun fitAll() {
        val pts = ArrayList<LatLng>()
        me?.let { pts.add(ll(it.latitude, it.longitude)) }
        sonde?.let { pts.add(ll(it.lat, it.lon)) }
        pred?.landing?.let { pts.add(ll(it.lat, it.lon)) }
        map.fit(pts, 70)
    }

    private fun syncOthers() {
        val now = System.currentTimeMillis()
        map.setOthers(all.filter { it.serial != sonde?.serial }.map { o ->
            val kind = when {
                recoveries[o.serial]?.recovered == true -> SondeMap.Kind.RECOVERED
                now - o.timeMs < 10 * 60_000L -> SondeMap.Kind.LIVE
                else -> SondeMap.Kind.OLD
            }
            SondeMap.Other(o.serial, o.lat, o.lon, kind, FlightLogic.phase(o.velV, now - o.timeMs))
        })
        findViewById<TextView>(R.id.btnList).text = resources.getQuantityString(R.plurals.sondes_count, all.size, all.size)
    }

    private fun updateMap() {
        syncOthers()
        val s = sonde
        val u = me
        if (u != null) map.setUser(u.latitude, u.longitude)
        val land = pred?.landing
        map.setSelected(s?.lat, s?.lon, track.map { ll(it.lat, it.lon) },
            if (s != null && land != null && s.velV < 0) ll(land.lat, land.lon) else null,
            lineToUser = u != null && s != null,
            phase = if (s == null || recoveries[s.serial]?.recovered == true) Phase.NONE
                else FlightLogic.phase(s.velV, System.currentTimeMillis() - s.timeMs))
        if (!autoFitDone && (s != null || u != null)) {
            fitAll(); if (s != null && u != null) autoFitDone = true
        }
    }

    // ---------------------------------------------------------------- data

    private val poll = object : Runnable {
        override fun run() {
            fetch()
            ui.postDelayed(this, pollInterval())
        }
    }

    /** The list: once a minute while a sonde flies, every two otherwise, sooner after a request that failed. */
    private fun pollInterval() = SondeFeed.pollInterval(all, System.currentTimeMillis(), netError != null)

    /** The list arrived, or failed: the next request is timed from now, with what is known now. */
    private fun pollLater() { if (onScreen) { ui.removeCallbacks(poll); ui.postDelayed(poll, pollInterval()) } }

    /** SondeHub refused the requests (SondeHub.RateLimited): say once until when nothing is asked. */
    private fun limited(until: Long) {
        if (until == limitedUntil) return
        limitedUntil = until
        Toast.makeText(this, getString(R.string.rate_limited_toast, clock(until)), Toast.LENGTH_LONG).show()
    }

    private fun clock(ms: Long): String = android.text.format.DateFormat.getTimeFormat(this).format(java.util.Date(ms))

    private fun fetch() {
        val loc = me ?: return
        if (listBusy) return // previous request still running: skip, never queue
        val lat = loc.latitude; val lon = loc.longitude
        val manual = manualSerial
        val radiusM = radiusKm * 1000
        val lastSec = windowH * 3600
        val hKey = "$radiusM/$lastSec/${"%.2f".format(Locale.US, lat)}/${"%.2f".format(Locale.US, lon)}"
        val wantHist = windowH > 72 && (hKey != histKey || System.currentTimeMillis() - histAt > 30 * 60_000L)
        val q = SondeFeed.Query(lat, lon, radiusM, lastSec, manual, hideRecovered,
            wantRec = System.currentTimeMillis() - lastRecAt > SondeFeed.REC_MS, knownRec = recoveries,
            wantHist = wantHist, knownHist = if (windowH > 72 && hKey == histKey) histFlights else emptyMap())
        listBusy = true
        io.execute {
            try {
                val res = FloatArray(1)
                val r = SondeFeed.load(q) { o -> Location.distanceBetween(lat, lon, o.lat, o.lon, res); res[0] }
                val list = r.list; val nearest = r.chosen; val rec = r.rec; val hist = r.hist
                ui.post {
                    listBusy = false
                    if (radiusM != radiusKm * 1000 || lastSec != windowH * 3600 || manual != manualSerial) return@post // stale
                    netError = null; limitedUntil = 0
                    lastOkAt = System.currentTimeMillis()
                    all = list
                    if (wantHist) { histFlights = hist; histKey = hKey; histAt = System.currentTimeMillis() }
                    if (rec != null) { recoveries = rec; lastRecAt = System.currentTimeMillis() }
                    if (manual != null && list.none { it.serial == manual }) {
                        manualSerial = null
                        Toast.makeText(this, getString(R.string.chosen_left_filter), Toast.LENGTH_LONG).show()
                    }
                    emptyResult = nearest == null
                    if (nearest == null) { sonde = null; track = emptyList(); pred = null }
                    else {
                        if (nearest.serial != sonde?.serial) {
                            autoFitDone = false
                            if (nearest.serial != detailSerial) { track = emptyList(); pred = feed.latest(nearest.serial) }
                        }
                        // the feed can be ahead of the list: the sonde on screen never goes back in time
                        val cur = SondeFeed.newest(sonde, nearest)
                        sonde = cur; all = SondeFeed.withNewest(list, cur)
                        val same = cur.serial == detailSerial
                        if (same) track = SondeFeed.extend(track, cur)
                        val t = System.currentTimeMillis()
                        if (SondeFeed.detailDue(same, detailOk, t - cur.timeMs < FlightLogic.LIVE_MS, pred?.landing != null, t - lastDetailAt))
                            fetchDetail(cur, hist[cur.serial])
                    }
                    // the feed only carries sondes in the air: listen while the one on screen is being heard
                    feed.select(nearest?.takeIf { System.currentTimeMillis() - it.timeMs < FlightLogic.LIVE_MS }?.serial)
                    render(); updateMap()
                    pollLater()
                    // opened from the alarm notification: show that sonde if it is within the filter
                    pendingSerial?.let { p -> pendingSerial = null; if (list.any { it.serial == p }) select(p) }
                }
            } catch (e: Exception) {
                ui.post {
                    listBusy = false
                    if (e is SondeHub.RateLimited) { netError = null; limited(e.untilMs) }
                    else netError = e.message ?: getString(R.string.network_error)
                    render(); pollLater()
                }
            }
        }
    }

    /** Track and flight summary of the selected sonde, on their own thread so the list keeps updating. */
    private fun fetchDetail(s: Sonde, archived: SondeHub.Flight?) {
        if (detailBusy) return
        detailBusy = true
        val serial = s.serial
        val now = System.currentTimeMillis()
        val ageMs = if (s.timeMs > 0) now - s.timeMs else 0L
        val known = archived ?: looked[serial]
        // one lookup per sonde, and only while there is no prediction for it
        val lookUp = known == null && feed.latest(serial) == null && now - (lookedAt[serial] ?: 0L) > SondeFeed.LOOK_MS
        if (lookUp) lookedAt[serial] = now
        detailIo.execute {
            val d = SondeFeed.detail(s, ageMs, known, lookUp)
            ui.post {
                detailBusy = false
                if (lookUp) d.flight?.let { looked[serial] = it }
                val cur = sonde
                if (cur?.serial != serial) { // selection changed meanwhile: ask for its track now, not at the next list
                    if (cur != null) fetchDetail(cur, histFlights[cur.serial])
                    return@post
                }
                val same = detailSerial == serial
                // a failed refresh keeps what was already shown for this sonde
                track = SondeFeed.track(d.track, if (same) track else emptyList(), d.flight?.frames)
                pred = SondeFeed.prediction(feed.latest(serial), if (same) pred else null, d.pred)
                detailSerial = serial; detailOk = d.track != null; lastDetailAt = System.currentTimeMillis()
                render(); updateMap()
            }
        }
    }

    /** A position of the sonde on screen straight from the live feed: no waiting for the next list. */
    private fun onLive(frame: Sonde) {
        val cur = sonde ?: return
        if (!SondeFeed.fresher(cur, frame)) return
        val s = SondeFeed.fill(frame, cur)
        sonde = s; all = SondeFeed.withNewest(all, s)
        if (s.serial == detailSerial) track = SondeFeed.extend(track, s)
        render(); updateMap()
    }

    // ---------------------------------------------------------------- landing alarm

    /** Alarm with the app open (ScreenAlarm already rang): say which sondes and offer to show the nearest. */
    private fun showAlarm(hits: List<FlightLogic.AlarmHit>) {
        val lines = LandingAlarm.lines(this, hits)
        val first = hits.first().serial
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(R.string.alarm_title)
            .setMessage(lines)
            .apply { if (all.any { it.serial == first }) setPositiveButton(R.string.alarm_view) { _, _ -> select(first) } }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    // ---------------------------------------------------------------- location & heading

    private fun startLocation() {
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 1)
            return
        }
        try {
            for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
                if (locations.isProviderEnabled(p)) {
                    locations.requestLocationUpdates(p, 1000L, 0f, this)
                    locations.getLastKnownLocation(p)?.let { if (me == null) onLocationChanged(it) }
                }
            }
        } catch (_: SecurityException) {}
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != 1) return // 2: notifications for the landing alarm
        if (grantResults.any { it == PackageManager.PERMISSION_GRANTED }) startLocation()
        else Toast.makeText(this, getString(R.string.no_location_perm), Toast.LENGTH_LONG).show()
    }

    override fun onLocationChanged(location: Location) {
        val firstFix = me == null
        val cur = me
        // prefer GPS; accept network fix only if no recent better one
        if (cur != null && location.provider == LocationManager.NETWORK_PROVIDER &&
            cur.provider == LocationManager.GPS_PROVIDER && location.time - cur.time < 15000) return
        me = location
        if (firstFix) ui.post { fetch() }
        head.onLocation(location)
        if (mapHeadingUp && !compassMode) map.follow(location.latitude, location.longitude)
        render(); updateMap()
    }

    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}

    private fun renderHeadingMode() {
        findViewById<TextView>(R.id.btnHeadingMode).text =
            getString(if (head.gpsWhenMoving) R.string.hmode_gps else R.string.hmode_compass)
    }

    private fun updateCone() {
        if (abs(Bearing.diff(head.heading, lastConeHeading)) < 2f) return
        lastConeHeading = head.heading
        map.setCone(head.heading, head.fromGps)
    }

    private fun rotateMap() {
        if (!mapHeadingUp) return
        if (abs(Bearing.diff(head.heading, lastMapRot)) < 1f) return
        lastMapRot = head.heading
        map.setBearing(head.heading, false)
    }

    private fun setMapHeadingUp(on: Boolean, announce: Boolean) {
        mapHeadingUp = on
        getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("mapHeadingUp", on).apply()
        if (on) {
            lastMapRot = head.heading + 10f // force an update
            map.setBearing(head.heading, true)
            me?.let { map.follow(it.latitude, it.longitude) }
        } else {
            map.setBearing(0f, true)
        }
        if (announce) Toast.makeText(this, if (on) R.string.map_heading_up else R.string.map_north_up, Toast.LENGTH_SHORT).show()
    }

    private var chipBearing = 0f
    private fun updateChipArrow() {
        // icon points NE by default; on a rotated map the arrow must follow the map
        // symmetric arrow pointing up; on a rotated map it must follow the map
        findViewById<ImageView>(R.id.chipArrow).rotation = chipBearing - map.bearing
    }

    private var mapStyle = "dark"
    private var mapBrightness = 0

    // ---------------------------------------------------------------- rendering

    private val tick = object : Runnable {
        override fun run() {
            renderAge()
            me?.let { alarm.check(it.latitude, it.longitude) } // looks at most once a minute
            ui.postDelayed(this, 1000L)
        }
    }

    private fun showCompass(on: Boolean) {
        compassMode = on
        findViewById<View>(R.id.mapScreen).visibility = if (on) View.GONE else View.VISIBLE
        findViewById<View>(R.id.compassScreen).visibility = if (on) View.VISIBLE else View.GONE
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val navOn = findViewById<View>(if (on) R.id.navCompass else R.id.navMap)
        val navOff = findViewById<View>(if (on) R.id.navMap else R.id.navCompass)
        navOn.setBackgroundResource(R.drawable.bg_nav_on)
        navOff.background = null
        findViewById<ImageView>(R.id.navMapIcon).setColorFilter(if (on) MUTED else WHITE)
        findViewById<TextView>(R.id.navMapText).setTextColor(if (on) MUTED else WHITE)
        findViewById<ImageView>(R.id.navCompassIcon).setColorFilter(if (on) WHITE else MUTED)
        findViewById<TextView>(R.id.navCompassText).setTextColor(if (on) WHITE else MUTED)
        render()
    }

    private fun txt(id: Int, s: CharSequence) { findViewById<TextView>(id).text = s }

    // values as text: Format does the work, here only the units chosen in Settings
    private fun cardinal(d: Double) = Format.cardinal(this, d)
    private fun fmtAlt(a: Double) = Format.altText(a, altFeet)
    private fun fmtTemp(c: Double) = Format.tempText(c, tempF)
    /** Small line under a value: the highest or the lowest of the flight ([label]); hidden when not known. */
    private fun peakLine(id: Int, label: Int, v: Double, text: (Double) -> String) {
        val t = findViewById<TextView>(id)
        t.visibility = if (v.isNaN()) View.GONE else View.VISIBLE
        if (!v.isNaN()) t.text = getString(label, text(v))
    }

    /** Altitude cards: a tap switches between altitude (sea level) and height above the ground. */
    private fun toggleHeight() {
        showHeight = !showHeight
        getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("showHeight", showHeight).apply()
        Toast.makeText(this, if (showHeight) R.string.height_toast else R.string.altitude_toast, Toast.LENGTH_LONG).show()
        render()
    }
    private fun fmtPress(h: Double) = Format.pressText(h)
    private fun fmtDist(m: Double) = Format.distParts(m)
    private fun fmtClock(ms: Long) = Format.clock(ms)
    private fun ageText(sec: Long) = Format.age(this, sec)
    private fun windowLabel(h: Int) = Format.windowLabel(this, h)

    private fun ageColor(sec: Long) = when { sec < 30 -> GREEN; sec < 120 -> AMBER; else -> RED }

    /**
     * Landing field (map and compass): falling → "~12 min" under "Landing in";
     * already down → "~14:32" (with the date when not today) under "Landed".
     */
    private fun renderLanding(s: Sonde?) {
        val now = System.currentTimeMillis()
        val land = pred?.landing
        val ground = land?.alt?.takeIf { !it.isNaN() } ?: me?.takeIf { it.hasAltitude() }?.altitude ?: 0.0
        val l = if (s == null) null else FlightLogic.landing(s.alt, s.velV, s.timeMs, land?.timeMs, ground, now,
            recoveries[s.serial]?.recovered == true)
        val text = when {
            l == null -> "—"
            l.landed -> "~" + fmtClock(l.timeMs)
            l.timeMs - now < 60_000 -> getString(R.string.lt_1min)
            else -> getString(R.string.approx_min, ((l.timeMs - now) / 60_000.0).roundToInt())
        }
        val label = getString(if (l?.landed == true) R.string.landed_label else R.string.landing_in)
        txt(R.id.vEta, text); txt(R.id.cEta, text); txt(R.id.vEtaLabel, label); txt(R.id.cEtaLabel, label)
    }

    /** Map card: landing place (prediction) or last position; compass: the current target. */
    private fun renderPlaces() {
        val s = sonde
        val land = pred?.landing
        if (s == null) { txt(R.id.vPlace, "—"); txt(R.id.cPlace, ""); return }
        val (mlat, mlon) = if (land != null) Pair(land.lat, land.lon) else Pair(s.lat, s.lon)
        txt(R.id.vPlaceLabel, getString(if (land != null) R.string.landing_place else R.string.last_place))
        txt(R.id.vPlace, places.get(mlat, mlon) ?: "…")
        val (clat, clon) = if (targetLanding && land != null) Pair(land.lat, land.lon) else Pair(s.lat, s.lon)
        txt(R.id.cPlace, places.get(clat, clon) ?: "")
    }

    private fun setDot(id: Int, color: Int) {
        (findViewById<View>(id).background.mutate() as GradientDrawable).setColor(color)
    }

    private fun renderAge() {
        val s = sonde
        val live = findViewById<TextView>(R.id.liveText)
        when {
            me == null -> { live.text = getString(R.string.waiting_gps); setDot(R.id.liveDot, AMBER) }
            System.currentTimeMillis() < limitedUntil -> {
                live.text = getString(R.string.rate_limited, clock(limitedUntil)); setDot(R.id.liveDot, AMBER)
            }
            netError != null -> { live.text = getString(R.string.no_connection); setDot(R.id.liveDot, RED) }
            // requests still running but nothing new for a while: never claim "live" on old data
            lastOkAt > 0 && System.currentTimeMillis() - lastOkAt > pollInterval() + STALE_MS -> {
                live.text = getString(R.string.stale_data, ageText((System.currentTimeMillis() - lastOkAt) / 1000))
                setDot(R.id.liveDot, AMBER)
            }
            else -> { live.text = getString(R.string.live); setDot(R.id.liveDot, GREEN) }
        }
        if (s == null || s.timeMs == 0L) {
            txt(R.id.age, "—"); txt(R.id.cAge, "—"); renderLanding(null); return
        }
        val sec = ((System.currentTimeMillis() - s.timeMs) / 1000).coerceAtLeast(0)
        val c = ageColor(sec)
        for (id in listOf(R.id.age, R.id.cAge)) {
            findViewById<TextView>(id).apply { text = ageText(sec); setTextColor(c) }
        }
        setDot(R.id.freshDot, c); setDot(R.id.cFreshDot, c)
        renderLanding(s)
    }

    private fun render() {
        txt(R.id.btnFilter, "$radiusKm km · ${windowLabel(windowH)}" + if (alarmKm > 0) " · 🔔 $alarmKm km" else "")
        txt(R.id.modeLabel, getString(if (manualSerial != null) R.string.mode_manual else R.string.mode_auto))
        for (id in listOf(R.id.vAltLabel, R.id.cAltLabel)) txt(id, getString(if (showHeight) R.string.height else R.string.altitude))
        findViewById<View>(R.id.btnAuto).visibility = if (manualSerial != null) View.VISIBLE else View.GONE
        val s = sonde
        if (s == null) {
            txt(R.id.serial, "—"); txt(R.id.cSerial, "—")
            txt(R.id.stype, when {
                me == null -> getString(R.string.waiting_gps_lc)
                System.currentTimeMillis() < limitedUntil -> getString(R.string.rate_limited_sondehub, clock(limitedUntil))
                netError != null -> getString(R.string.no_connection_sondehub)
                emptyResult -> getString(R.string.no_sonde_in, radiusKm, windowLabel(windowH))
                else -> getString(R.string.searching)
            })
            txt(R.id.cType, findViewById<TextView>(R.id.stype).text)
            txt(R.id.badge, "—")
            for (id in listOf(R.id.vAlt, R.id.vVv, R.id.vVh, R.id.vHead, R.id.vFreq, R.id.vEta, R.id.coords,
                R.id.cAlt, R.id.cElev, R.id.cEta, R.id.chipDist, R.id.cDist, R.id.vTemp, R.id.vPress, R.id.vPlace)) txt(id, "—")
            txt(R.id.cPlace, ""); compass.phase = Phase.NONE
            txt(R.id.via, ""); txt(R.id.cVv, "")
            for (id in listOf(R.id.vAltMax, R.id.vVhMax, R.id.vTempMin)) findViewById<View>(id).visibility = View.GONE
            findViewById<View>(R.id.warn).visibility = View.GONE
            findViewById<View>(R.id.cWarn).visibility = View.GONE
            txt(R.id.chipBearing, getString(if (me == null) R.string.waiting_gps_lc else R.string.no_sonde))
            txt(R.id.cBearing, "")
            compass.bearing = null
            renderSegment(); renderAge(); renderCompass()
            return
        }

        txt(R.id.serial, s.serial)
        txt(R.id.stype, s.type)
        txt(R.id.cSerial, s.serial)
        txt(R.id.cType, listOfNotNull(s.type.ifBlank { null },
            if (s.freq.isNaN()) null else String.format(BR, "%.3f MHz", s.freq)).joinToString(" · "))
        val ageSec = (System.currentTimeMillis() - s.timeMs) / 1000
        val recv = recoveries[s.serial]
        txt(R.id.badge, when {
            recv?.recovered == true -> getString(R.string.st_recovered)
            ageSec > 600 -> getString(R.string.st_no_signal)
            s.velV.isNaN() -> "—"
            s.velV < -1.0 -> getString(R.string.st_descending)
            s.velV > 1.0 -> getString(R.string.st_ascending)
            ageSec > 300 -> getString(R.string.st_landed)
            else -> getString(R.string.st_stable)
        })
        findViewById<TextView>(R.id.badge).setTextColor(if (recv?.recovered == true) GREEN else Color.parseColor("#FFB07A"))
        txt(R.id.via, if (s.uploader.isBlank()) "" else getString(R.string.via, s.uploader))
        // warnings: already recovered / signal lost high above ground
        val warns = ArrayList<String>()
        if (recv != null) {
            val head = if (recv.recovered) {
                if (recv.by.isNotBlank()) getString(R.string.recovered_by, recv.by) else getString(R.string.recovered)
            } else {
                if (recv.by.isNotBlank()) getString(R.string.failed_by, recv.by) else getString(R.string.failed)
            }
            warns.add(head + if (recv.description.isNotBlank()) ": ${recv.description}" else ".")
        }
        val myAlt = me?.takeIf { it.hasAltitude() }?.altitude
        if (ageSec > 600 && !s.alt.isNaN() && myAlt != null && s.alt - myAlt > 300) {
            warns.add(getString(R.string.high_last, fmtAlt(s.alt - myAlt),
                if (s.heading.isNaN()) "" else getString(R.string.along_heading, s.heading, cardinal(s.heading))))
        }
        for (id in listOf(R.id.warn, R.id.cWarn)) findViewById<TextView>(id).apply {
            text = warns.joinToString("\n")
            visibility = if (warns.isEmpty() || (id == R.id.warn && sheetCollapsed)) View.GONE else View.VISIBLE
        }
        // altitude as the tap on the card chose it: above sea level, or above the ground
        fun altAs(a: Double) = if (!showHeight) a
            else FlightLogic.height(a, pred?.landing?.alt, me?.takeIf { it.hasAltitude() }?.altitude)
        val peak = FlightLogic.peaks(track, s)
        val altShown = fmtAlt(altAs(s.alt))
        txt(R.id.vAlt, altShown); txt(R.id.cAlt, altShown)
        peakLine(R.id.vAltMax, R.string.peak_max, altAs(peak.maxAlt)) { fmtAlt(it) }
        txt(R.id.vVv, Format.vSpeedText(s.velV, vSpeedUnit))
        findViewById<TextView>(R.id.vVv).setTextColor(if (!s.velV.isNaN() && s.velV < 0) Color.parseColor("#FFB07A") else WHITE)
        txt(R.id.vVh, Format.speedText(s.velH, speedUnit))
        peakLine(R.id.vVhMax, R.string.peak_max, peak.maxVelH) { Format.speedText(it, speedUnit) }
        txt(R.id.vHead, if (s.heading.isNaN()) "—" else String.format(BR, "%.0f° %s", s.heading, cardinal(s.heading)))
        txt(R.id.vFreq, if (s.freq.isNaN()) "—" else String.format(BR, "%.3f", s.freq))
        txt(R.id.coords, String.format(Locale.US, "%.5f, %.5f", s.lat, s.lon))
        txt(R.id.vTemp, fmtTemp(s.temp)); txt(R.id.vPress, fmtPress(s.pressure))
        peakLine(R.id.vTempMin, R.string.peak_min, peak.minTemp) { fmtTemp(it) }
        compass.phase = if (recoveries[s.serial]?.recovered == true) Phase.NONE
            else FlightLogic.phase(s.velV, System.currentTimeMillis() - s.timeMs)
        renderPlaces()
        txt(R.id.cVv, if (s.velV.isNaN()) ""
            else (if (s.velV < 0) "↓ " else "↑ ") + Format.vSpeedText(abs(s.velV), vSpeedUnit).removePrefix("+"))

        val u = me
        if (u != null) {
            val r = FloatArray(2)
            Location.distanceBetween(u.latitude, u.longitude, s.lat, s.lon, r)
            var b = r[1].toDouble(); if (b < 0) b += 360
            txt(R.id.chipDist, fmtDist(r[0].toDouble()).let { "${it.first}\u00A0${it.second}" })
            txt(R.id.chipBearing, getString(R.string.chip_bearing, b, cardinal(b)))
            chipBearing = b.toFloat(); updateChipArrow()
            if (!s.alt.isNaN()) {
                val myAlt = if (u.hasAltitude()) u.altitude else 0.0
                val el = Math.toDegrees(atan2(s.alt - myAlt, r[0].toDouble()))
                txt(R.id.cElev, String.format(BR, "%.0f°", el))
            } else txt(R.id.cElev, "—")
        }
        renderSegment(); renderAge(); renderCompass()
    }

    private fun renderSegment() {
        val last = findViewById<TextView>(R.id.segLast)
        val land = findViewById<TextView>(R.id.segLand)
        val hasLand = pred?.landing != null
        if (!hasLand && targetLanding) targetLanding = false
        last.setBackgroundResource(if (!targetLanding) R.drawable.bg_seg_on else 0)
        land.setBackgroundResource(if (targetLanding) R.drawable.bg_seg_on else 0)
        last.setTextColor(if (!targetLanding) WHITE else MUTED)
        land.setTextColor(if (targetLanding) WHITE else if (hasLand) MUTED else Color.parseColor("#55626D"))
        land.isEnabled = hasLand
    }

    private fun renderCompass() {
        if (!compassMode) return
        compass.heading = head.heading
        val s = sonde
        val u = me
        val tgt: Pair<Double, Double>? = if (s == null) null
            else if (targetLanding) pred?.landing?.let { Pair(it.lat, it.lon) }
            else Pair(s.lat, s.lon)
        val color = if (targetLanding) WHITE else ACCENT
        compass.needleColor = color
        findViewById<TextView>(R.id.cCaption).apply {
            text = getString(if (targetLanding) R.string.to_landing else R.string.to_last_position)
            setTextColor(color)
        }
        if (tgt == null || u == null) {
            compass.bearing = null
            txt(R.id.cDist, "—"); txt(R.id.cBearing, if (u == null) getString(R.string.waiting_gps_lc) else "")
            return
        }
        val r = FloatArray(2)
        Location.distanceBetween(u.latitude, u.longitude, tgt.first, tgt.second, r)
        var b = r[1].toDouble(); if (b < 0) b += 360
        compass.bearing = b.toFloat()
        val dist = fmtDist(r[0].toDouble())
        txt(R.id.cDist, dist.first); txt(R.id.cUnit, dist.second)
        var rel = (b - head.heading).toFloat()
        if (rel > 180) rel -= 360f
        if (rel < -180) rel += 360f
        val turn = when {
            !head.haveHeading -> getString(if (head.hasSensor) R.string.no_compass else R.string.no_compass_sensor)
            abs(rel) <= 5 -> getString(R.string.straight_ahead)
            else -> getString(if (rel > 0) R.string.turn_right else R.string.turn_left, abs(rel))
        }
        txt(R.id.cBearing, getString(R.string.bearing_line, b, cardinal(b), turn) +
            if (!head.haveHeading) "" else getString(if (head.fromGps) R.string.heading_src_gps else R.string.heading_src_mag, head.heading) +
                if (head.fromGps || head.offset == 0f) "" else getString(R.string.offset_suffix, head.offset))
    }

    // ---------------------------------------------------------------- selection & filter

    /** Pick a sonde by serial (manual), or null to go back to automatic (most recent). */
    private fun select(serial: String?) {
        manualSerial = serial
        val chosen = serial?.let { k -> all.firstOrNull { it.serial == k } }
        if (chosen != null && chosen.serial != sonde?.serial) {
            sonde = chosen; track = emptyList(); pred = feed.latest(chosen.serial); targetLanding = false
            autoFitDone = false
        }
        lastDetailAt = 0
        render(); updateMap()
        ui.removeCallbacks(poll); ui.post(poll)
    }

    private fun showMapSettings() = Dialogs.mapSettings(this, mapStyle, mapBrightness,
        onStyle = { map.setStyleName(it) },
        onBrightness = { mapBrightness = it; map.setBrightness(it) },
        onSave = { saveMapSettings(it) })

    private fun saveMapSettings(style: String) {
        mapStyle = style
        getSharedPreferences("cfg", MODE_PRIVATE).edit()
            .putString("mapStyle", style).putInt("mapBrightness", mapBrightness).apply()
    }

    /** Top bar: "PT2VHF Sonde Finder <version> (<build day>)", version in a lighter tone, day in a smaller font. */
    private fun showTitle() {
        val name = "PT2VHF Sonde Finder"
        val day = UpdateManager.builtOn()
        val t = android.text.SpannableString("$name ${UpdateManager.installedVersion(this)} $day")
        t.setSpan(android.text.style.RelativeSizeSpan(0.8f), t.length - day.length, t.length, 0)
        t.setSpan(android.text.style.ForegroundColorSpan(MUTED), name.length, t.length, 0)
        t.setSpan(android.text.style.StyleSpan(android.graphics.Typeface.NORMAL), name.length, t.length, 0)
        findViewById<TextView>(R.id.appTitle).text = t
    }

    private var sheetCollapsed = false

    /** Map card: collapsed keeps only the handle and the serial/age row, so more map is visible. */
    private fun setSheetCollapsed(on: Boolean) {
        sheetCollapsed = on
        val sheet = findViewById<LinearLayout>(R.id.sheet)
        for (i in 2 until sheet.childCount) {
            val v = sheet.getChildAt(i)
            // the warning line keeps its own visibility rule when expanded
            if (on) v.visibility = View.GONE
            else if (v.id != R.id.warn) v.visibility = View.VISIBLE
        }
        if (!on) render()
        txt(R.id.sheetChevron, if (on) "▴" else "▾")
        getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("sheetCollapsed", on).apply()
    }

    /** Settings: units (altitude, temperature, horizontal and vertical speed), map type and the landing alarm. */
    private fun showSettings() = Dialogs.settings(this,
        Dialogs.Settings(altFeet, tempF, mapStyle, alarmKm, speedUnit, vSpeedUnit)) { s ->
        altFeet = s.feet; tempF = s.fahrenheit; speedUnit = s.speedUnit; vSpeedUnit = s.vSpeedUnit
        if (s.mapStyle != mapStyle) { map.setStyleName(s.mapStyle); saveMapSettings(s.mapStyle) }
        if (s.alarmKm != alarmKm) { alarmKm = s.alarmKm; alarm.reset() }
        getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("altFeet", s.feet)
            .putBoolean("tempF", s.fahrenheit).putInt("alarmKm", s.alarmKm).putInt("speedUnit", s.speedUnit).putInt("vSpeedUnit", s.vSpeedUnit).apply()
        render()
    }

    private fun showFilterDialog() = Dialogs.filter(this, radiusKm, windowH, hideRecovered) { r, w, hide ->
        radiusKm = r; windowH = w; hideRecovered = hide; lastRecAt = 0
        getSharedPreferences("cfg", MODE_PRIVATE).edit().putInt("radiusKm", r).putInt("windowH", w)
            .putBoolean("hideRecovered", hide).apply()
        all = emptyList(); sonde = null; track = emptyList(); pred = null; histKey = ""
        manualSerial = null; autoFitDone = false; lastDetailAt = 0; emptyResult = false
        render(); updateMap()
        ui.removeCallbacks(poll); ui.post(poll)
        ui.postDelayed({ fitEverything() }, 2500)
    }

    private fun showListDialog() {
        val u = me
        if (all.isEmpty()) { Toast.makeText(this, getString(R.string.no_sonde_filter), Toast.LENGTH_SHORT).show(); return }
        val res = FloatArray(1)
        val now = System.currentTimeMillis()
        val sorted = if (sortByAge) all.sortedByDescending { it.timeMs } else all.sortedBy {
            if (u == null) 0f else { Location.distanceBetween(u.latitude, u.longitude, it.lat, it.lon, res); res[0] }
        }
        val items = ArrayList<String>()
        items.add((if (manualSerial == null) "● " else "") + getString(R.string.auto_most_recent))
        for (o in sorted) {
            val dist = if (u == null) "" else {
                Location.distanceBetween(u.latitude, u.longitude, o.lat, o.lon, res)
                fmtDist(res[0].toDouble()).let { "${it.first}\u00A0${it.second}" }
            }
            val mark = if (manualSerial == o.serial) "● " else ""
            val rv = recoveries[o.serial]
            val tag = if (rv?.recovered == true) "  ·  " + getString(R.string.tag_recovered) else if (rv != null) "  ·  " + getString(R.string.tag_not_found) else ""
            items.add("$mark${o.serial}  ·  $dist  ·  ${ageText((now - o.timeMs) / 1000).replace(' ', '\u00A0')}  ·  ${fmtAlt(o.alt)}$tag")
        }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(R.string.choose_title)
            .setItems(items.toTypedArray()) { _, i -> select(if (i == 0) null else sorted[i - 1].serial) }
            .setNegativeButton(R.string.close, null)
            // ⇅ toggles the order (nearest first / most recent first) and reopens the list
            .setNeutralButton(getString(if (sortByAge) R.string.sort_by_distance else R.string.sort_by_age)) { _, _ ->
                sortByAge = !sortByAge
                getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("sortByAge", sortByAge).apply()
                showListDialog()
            }
            .show()
    }

    // ---------------------------------------------------------------- proximity detector

    /** Distance (m) from the user to the compass target, or null. */
    private fun targetDistance(): Float? {
        val u = me ?: return null
        val s = sonde ?: return null
        val t = if (targetLanding) pred?.landing?.let { Pair(it.lat, it.lon) } ?: return null else Pair(s.lat, s.lon)
        val r = FloatArray(1)
        Location.distanceBetween(u.latitude, u.longitude, t.first, t.second, r)
        return r[0]
    }

    private var detectorWanted = true // on until the user turns it off; remembered between sessions

    /** Detector buttons: turn it on/off and remember the choice for the next time the app opens. */
    private fun setDetector(on: Boolean) {
        detectorWanted = on
        getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("detectorOn", on).apply()
        detector.set(on)
    }

    private fun updateDetectorLabel(d: Float?) {
        findViewById<ImageView>(R.id.btnSound).setColorFilter(if (detector.on) ACCENT else WHITE)
        val b = findViewById<TextView>(R.id.btnDetector)
        if (!detector.on) {
            b.text = getString(R.string.detector_off); b.setTextColor(WHITE); return
        }
        val acc = me?.takeIf { it.hasAccuracy() }?.let { getString(R.string.gps_acc, it.accuracy) } ?: ""
        b.text = when {
            d == null -> getString(R.string.detector_no_target)
            d > Detector.MAX_M -> getString(R.string.detector_far, acc)
            else -> getString(R.string.detector_dist, d, acc)
        }
        b.setTextColor(when { d == null || d > Detector.MAX_M -> MUTED; d < 50 -> GREEN; d < 300 -> AMBER; else -> ACCENT })
    }

    // ---------------------------------------------------------------- compass alignment

    /** Manual alignment: point the phone (top, or back if upright) at a known direction. */
    private fun showAlignDialog() {
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(R.string.align_title)
            .setMessage(getString(R.string.align_msg, head.rawMag, head.offset))
            .setPositiveButton(R.string.align_now) { _, _ -> setOffset(-head.rawMag) }
            .setNeutralButton(R.string.align_flip) { _, _ -> setOffset(head.offset + 180f) }
            .setNegativeButton(R.string.align_reset) { _, _ -> setOffset(0f) }
            .show()
    }

    private fun setOffset(o: Float) {
        Toast.makeText(this, getString(R.string.align_done, head.setOffset(o)), Toast.LENGTH_SHORT).show()
    }

    // ---------------------------------------------------------------- back / exit

    /** Back: compass screen returns to the map; on the map, confirm before closing. */
    private fun handleBack() {
        if (compassMode) { showCompass(false); return }
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(R.string.exit_title)
            .setMessage(R.string.exit_msg)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.exit_yes) { _, _ -> finish() }
            .show()
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        // Android 8–12 (and 13+ when the callback above is not used)
        handleBack()
    }

    private fun copyCoords() {
        val s = sonde ?: return
        val text = String.format(Locale.US, "%.6f, %.6f", s.lat, s.lon)
        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(s.serial, text))
        Toast.makeText(this, getString(R.string.coords_copied), Toast.LENGTH_SHORT).show()
    }

    /** Copy button: copy the coordinates (as before) or share the sonde with other apps. */
    private fun showCopyShare() {
        if (sonde == null) return
        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setItems(arrayOf(getString(R.string.copy_coords), getString(R.string.share_sonde))) { _, i ->
                if (i == 0) copyCoords() else share()
            }
            .show()
    }

    /** Text for WhatsApp etc.: serial, last position and predicted landing (with address and map links). */
    private fun share() {
        val s = sonde ?: return
        val now = System.currentTimeMillis()
        fun link(lat: Double, lon: Double) = String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", lat, lon)
        fun coords(lat: Double, lon: Double) = String.format(Locale.US, "%.6f, %.6f", lat, lon)
        val out = StringBuilder(getString(R.string.share_head, s.serial, s.type).trim()).append('\n')
        out.append(getString(R.string.share_last, coords(s.lat, s.lon), fmtAlt(s.alt), ageText((now - s.timeMs).coerceAtLeast(0) / 1000)))
        places.known(s.lat, s.lon)?.let { out.append('\n').append(it) }
        out.append('\n').append(link(s.lat, s.lon))
        pred?.landing?.let { l ->
            val time = if (l.timeMs > 0) " (~" + fmtClock(l.timeMs) + ")" else ""
            out.append("\n\n").append(getString(R.string.share_landing, coords(l.lat, l.lon), time))
            places.known(l.lat, l.lon)?.let { out.append('\n').append(it) }
            out.append('\n').append(link(l.lat, l.lon))
        }
        out.append("\n\nSondeHub: https://sondehub.org/#!f=${Uri.encode(s.serial)}&q=${Uri.encode(s.serial)}")
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, out.toString())
        try { startActivity(Intent.createChooser(send, getString(R.string.share_sonde))) } catch (_: Exception) {}
    }

    /**
     * Navigate: to the predicted landing when there is one (the place shown on the card), else the
     * last position; on the compass screen, the chosen target.
     */
    private fun navigate() {
        val s = sonde ?: return
        val land = pred?.landing
        val toLanding = land != null && (!compassMode || targetLanding)
        val (lat, lon) = if (toLanding) Pair(land!!.lat, land.lon) else Pair(s.lat, s.lon)
        Toast.makeText(this, if (toLanding) R.string.nav_to_landing else R.string.nav_to_last, Toast.LENGTH_SHORT).show()
        val uri = Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", lat, lon, lat, lon, Uri.encode(s.serial)))
        try { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        catch (e: Exception) { Toast.makeText(this, getString(R.string.no_nav_app), Toast.LENGTH_SHORT).show() }
    }
}
