package com.pt2vhf.sondefinder

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.widget.Toast
import kotlin.math.abs
import kotlin.math.atan2

/**
 * Where the user is heading: GPS course while moving, electronic compass when stopped.
 * [location] gives the last fix (for the magnetic declination); [onChange] runs on every new heading.
 */
class HeadingTracker(private val ctx: Context, private val location: () -> Location?,
                     private val onChange: () -> Unit) : SensorEventListener {

    private val sensors = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val prefs = ctx.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    var heading = 0f
        private set
    var haveHeading = false
        private set
    /** True while the heading comes from the GPS course. */
    var fromGps = false
        private set
    /** False when the phone has no usable compass sensor at all. */
    var hasSensor = true
        private set
    /** Compass reading before the manual correction. */
    var rawMag = 0f
        private set
    /** Manual correction in degrees (long press on the compass). */
    var offset = prefs.getFloat("compassOffset", 0f)
        private set
    /** false: always the phone's compass (needle follows where the phone points).
     *  true (default: in the field it beat the magnetometer): GPS course while moving (phone fixed
     *  in a car mount, avoids magnetic interference). */
    var gpsWhenMoving = prefs.getBoolean("gpsWhenMoving", true)
        private set

    private var magHeading = 0f
    private var haveMag = false
    private var useBackAxis = false
    private var gpsCourse = 0f
    private var gpsCourseAt = 0L
    private val rot = FloatArray(9)
    private val grav = FloatArray(3)
    private val geo = FloatArray(3)
    private var haveGrav = false
    private var haveGeo = false
    private var calibrationHintShown = false

    /**
     * Rotation vector only when the phone has a gyroscope; many phones without one expose no
     * (or an unreliable) rotation vector. Otherwise the classic accelerometer + magnetometer.
     */
    fun register() {
        val gyro = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val rv = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val acc = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sensors.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        hasSensor = true
        if (gyro != null && rv != null) {
            sensors.registerListener(this, rv, SensorManager.SENSOR_DELAY_UI)
        } else if (acc != null && mag != null) {
            sensors.registerListener(this, acc, SensorManager.SENSOR_DELAY_UI)
            sensors.registerListener(this, mag, SensorManager.SENSOR_DELAY_UI)
        } else if (rv != null) {
            sensors.registerListener(this, rv, SensorManager.SENSOR_DELAY_UI)
        } else {
            hasSensor = false
        }
    }

    fun unregister() { sensors.unregisterListener(this) }

    fun toggleGpsWhenMoving() {
        gpsWhenMoving = !gpsWhenMoving
        prefs.edit().putBoolean("gpsWhenMoving", gpsWhenMoving).apply()
    }

    /** Saves the manual correction (kept between −180 and 180) and returns it. */
    fun setOffset(o: Float): Float {
        val v = Bearing.normOffset(o)
        offset = v
        prefs.edit().putFloat("compassOffset", v).apply()
        haveHeading = false
        return v
    }

    /** New GPS fix: keeps its course when the user is really moving. */
    fun onLocation(location: Location) {
        // Moving (>= 1.2 m/s, ~4 km/h): the GPS course is the travel direction and is immune to
        // magnetic interference (car body, mounts, electronics).
        if (location.hasBearing() && location.hasSpeed() && location.speed >= 1.2f &&
            (!location.hasBearingAccuracy() || location.bearingAccuracyDegrees <= 30f)) {
            gpsCourse = location.bearing; gpsCourseAt = System.currentTimeMillis()
            update()
        }
    }

    override fun onSensorChanged(e: SensorEvent) {
        when (e.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> SensorManager.getRotationMatrixFromVector(rot, e.values)
            Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_MAGNETIC_FIELD -> {
                val buf = if (e.sensor.type == Sensor.TYPE_ACCELEROMETER) { haveGrav = true; grav } else { haveGeo = true; geo }
                for (i in 0..2) buf[i] += (e.values[i] - buf[i]) * 0.2f   // low-pass
                if (!haveGrav || !haveGeo) return
                if (!SensorManager.getRotationMatrix(rot, null, grav, geo)) return
            }
            else -> return
        }
        // rot maps device axes to world (x = East, y = North, z = Up).
        // Lying flat (screen up/down) the heading is where the TOP of the phone points;
        // standing up (hand or car mount) it is where the BACK of the phone points.
        // getOrientation() always uses the top, which flips 180° when the phone is upright
        // and leaning back, as in a car mount.
        val zUp = abs(rot[8])
        if (useBackAxis && zUp > 0.6f) useBackAxis = false
        else if (!useBackAxis && zUp < 0.45f) useBackAxis = true
        val vx = if (useBackAxis) -rot[2] else rot[1]
        val vy = if (useBackAxis) -rot[5] else rot[4]
        if (vx * vx + vy * vy < 1e-4f) return
        var az = Math.toDegrees(atan2(vx.toDouble(), vy.toDouble())).toFloat()
        location()?.let {
            az += GeomagneticField(it.latitude.toFloat(), it.longitude.toFloat(), it.altitude.toFloat(), System.currentTimeMillis()).declination
        }
        rawMag = (az + 360f) % 360f
        magHeading = (rawMag + offset + 720f) % 360f
        haveMag = true
        update()
    }

    /** Effective heading: GPS course while moving, electronic compass when stopped. */
    fun update() {
        // GPS course only when chosen, or when the phone has no compass at all
        val gpsFresh = (gpsWhenMoving || !hasSensor) && System.currentTimeMillis() - gpsCourseAt < 4000L
        fromGps = gpsFresh
        val target = if (gpsFresh) gpsCourse else if (haveMag) magHeading else return
        if (!haveHeading) { heading = target; haveHeading = true }
        else heading = Bearing.smooth(heading, target, if (gpsFresh) 0.35f else 0.15f)
        onChange()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        val t = sensor?.type ?: return
        if ((t == Sensor.TYPE_MAGNETIC_FIELD || t == Sensor.TYPE_ROTATION_VECTOR) &&
            accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW && !calibrationHintShown) {
            calibrationHintShown = true
            Toast.makeText(ctx, R.string.calibrate_hint, Toast.LENGTH_LONG).show()
        }
    }
}
