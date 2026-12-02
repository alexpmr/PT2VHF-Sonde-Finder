package com.pt2vhf.sondefinder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import java.util.concurrent.Executors

/**
 * Landing alarm with the app closed: a foreground service (Android requires the fixed
 * "alarm on" notification) that checks once a minute and posts an alarm notification.
 * Runs only while the alarm is on and "also with the app closed" is chosen in Settings.
 */
class LandingAlarmService : Service(), LocationListener {

    companion object {
        private const val CH_RUN = "alarm_running"
        private const val CH_HIT = "alarm_hit"
        private const val ID_RUN = 1
        private const val ID_HIT = 2
        private const val ACTION_STOP = "com.pt2vhf.sondefinder.ALARM_STOP"
        const val EXTRA_SERIAL = "serial"

        /** Starts or stops the service to match the settings. Call from the screen (app in front). */
        fun sync(c: Context) {
            val i = Intent(c, LandingAlarmService::class.java)
            if (LandingAlarm.inService(c)) {
                try { c.startForegroundService(i) } catch (_: Exception) {}
            } else c.stopService(i)
        }
    }

    private val ui = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private var busy = false
    private var lastAt = 0L
    private var me: Location? = null
    private val alerted = HashSet<String>()
    private lateinit var locations: LocationManager

    private val tick = object : Runnable {
        override fun run() { check(); ui.postDelayed(this, LandingAlarm.INTERVAL_MS) }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        locations = getSystemService(LOCATION_SERVICE) as LocationManager
        channels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            getSharedPreferences("cfg", MODE_PRIVATE).edit().putBoolean("alarmBg", false).apply()
            stopSelf(); return START_NOT_STICKY
        }
        if (!LandingAlarm.inService(this)) { stopSelf(); return START_NOT_STICKY }
        try {
            val n = running()
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID_RUN, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            else startForeground(ID_RUN, n)
        } catch (_: Exception) {
            // no location permission, or a restart from the background that Android refuses
            stopSelf(); return START_NOT_STICKY
        }
        startLocation()
        ui.removeCallbacks(tick); ui.post(tick)
        return START_STICKY
    }

    override fun onDestroy() {
        ui.removeCallbacks(tick)
        try { locations.removeUpdates(this) } catch (_: SecurityException) {}
        io.shutdownNow()
        super.onDestroy()
    }

    private fun startLocation() {
        try {
            locations.removeUpdates(this)
            for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
                if (!locations.isProviderEnabled(p)) continue
                // one fix a minute is enough: the alarm radius is kilometres
                locations.requestLocationUpdates(p, LandingAlarm.INTERVAL_MS, 100f, this, Looper.getMainLooper())
                locations.getLastKnownLocation(p)?.let { if (me == null || it.time > me!!.time) me = it }
            }
        } catch (_: SecurityException) {}
    }

    override fun onLocationChanged(location: Location) {
        me = location
        // location callbacks also wake the CPU: check here when the handler was held back by sleep
        if (System.currentTimeMillis() - lastAt >= LandingAlarm.INTERVAL_MS) check()
    }

    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) {}
    override fun onProviderDisabled(provider: String) {}

    private fun check() {
        val km = LandingAlarm.km(this)
        if (km <= 0 || !LandingAlarm.background(this)) { stopSelf(); return }
        val loc = me ?: return
        if (busy) return
        val now = System.currentTimeMillis()
        if (now - lastAt < LandingAlarm.INTERVAL_MS - 2000) return
        lastAt = now; busy = true
        val done = HashSet(alerted)
        io.execute {
            val hits = try { LandingAlarm.check(loc.latitude, loc.longitude, km, done, now) } catch (_: Exception) { emptyList() }
            ui.post {
                busy = false
                if (hits.isNotEmpty()) { hits.forEach { alerted.add(it.serial) }; notifyHits(hits) }
            }
        }
    }

    private fun channels() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_RUN, getString(R.string.alarm_ch_running), NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(CH_HIT, getString(R.string.alarm_title), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
        })
    }

    private fun openApp(serial: String?, code: Int): PendingIntent {
        val i = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (serial != null) i.putExtra(EXTRA_SERIAL, serial)
        return PendingIntent.getActivity(this, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    private fun running(): Notification {
        val stop = PendingIntent.getService(this, 1, Intent(this, LandingAlarmService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CH_RUN)
            .setSmallIcon(R.drawable.ic_antenna)
            .setContentTitle(getString(R.string.alarm_running_title))
            .setContentText(getString(R.string.alarm_running_text, LandingAlarm.km(this)))
            .setContentIntent(openApp(null, 0))
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, getString(R.string.alarm_running_stop), stop).build())
            .build()
    }

    private fun notifyHits(hits: List<FlightLogic.AlarmHit>) {
        val text = LandingAlarm.lines(this, hits)
        val n = Notification.Builder(this, CH_HIT)
            .setSmallIcon(R.drawable.ic_antenna)
            .setContentTitle(getString(R.string.alarm_title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(openApp(hits.first().serial, 2))
            .setAutoCancel(true)
            .build()
        try { getSystemService(NotificationManager::class.java).notify(ID_HIT, n) } catch (_: SecurityException) {}
    }
}
