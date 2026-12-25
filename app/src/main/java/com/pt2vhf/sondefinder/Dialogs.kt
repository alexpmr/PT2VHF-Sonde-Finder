package com.pt2vhf.sondefinder

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import android.widget.CheckBox
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * The option dialogs (map, settings, filter, about). They only show the choices and hand the
 * result back: the screen decides what to do with it.
 */
object Dialogs {
    private val THEME = android.R.style.Theme_Material_Dialog_Alert

    private val mapStyleNames = linkedMapOf("dark" to R.string.style_dark, "fiord" to R.string.style_fiord,
        "positron" to R.string.style_positron, "liberty" to R.string.style_liberty, SondeMap.SATELLITE to R.string.style_satellite)

    /** Rounded option button; [on] marks the current choice. */
    fun chip(c: Context, text: String, on: Boolean, click: () -> Unit): TextView {
        val d = c.resources.displayMetrics.density
        return TextView(c).apply {
            this.text = text
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(if (on) Color.parseColor("#0E1419") else MainActivity.WHITE)
            setBackgroundResource(if (on) R.drawable.bg_chip_on else R.drawable.bg_chip_off)
            gravity = Gravity.CENTER
            minWidth = (56 * d).toInt()
            setPadding((14 * d).toInt(), 0, (14 * d).toInt(), 0)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (40 * d).toInt()).apply {
                marginEnd = (8 * d).toInt()
            }
            setOnClickListener { click() }
        }
    }

    private fun column(c: Context): LinearLayout {
        val d = c.resources.displayMetrics.density
        return LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * d).toInt(), (8 * d).toInt(), (20 * d).toInt(), 0)
        }
    }

    private fun label(c: Context, t: String): TextView {
        val d = c.resources.displayMetrics.density
        return TextView(c).apply {
            text = t; textSize = 12f; setTextColor(MainActivity.MUTED); letterSpacing = 0.08f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, (14 * d).toInt(), 0, (8 * d).toInt())
        }
    }

    /** A row of chips that scrolls sideways when it does not fit. */
    private fun scroll(c: Context, row: LinearLayout) =
        HorizontalScrollView(c).apply { isHorizontalScrollBarEnabled = false; addView(row) }

    /**
     * Map style and brightness, previewed on the map while the dialog is open ([onStyle],
     * [onBrightness]); [onSave] keeps the style chosen (the brightness is the last one previewed).
     */
    fun mapSettings(a: Activity, style: String, brightness: Int, onStyle: (String) -> Unit,
                    onBrightness: (Int) -> Unit, onSave: (String) -> Unit) {
        val d = a.resources.displayMetrics.density
        var st = style
        val box = column(a)
        val row = LinearLayout(a)
        fun fill() {
            row.removeAllViews()
            for ((k, r) in mapStyleNames) row.addView(chip(a, a.getString(r), k == st) { st = k; onStyle(k); fill() })
        }
        fill()
        val value = TextView(a).apply { setTextColor(MainActivity.WHITE); textSize = 13f }
        fun showValue(v: Int) { value.text = if (v == 0) "0" else String.format(MainActivity.BR, "%+d", v) }
        showValue(brightness)
        val seek = SeekBar(a).apply {
            max = 100; progress = brightness + 50
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    showValue(p - 50); onBrightness(p - 50)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        box.addView(label(a, a.getString(R.string.map_style_label)))
        box.addView(scroll(a, row))
        box.addView(label(a, a.getString(R.string.map_brightness_label)))
        box.addView(LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(seek, LinearLayout.LayoutParams(0, (44 * d).toInt(), 1f))
            addView(value)
        })
        AlertDialog.Builder(a, THEME)
            .setTitle(R.string.map_settings_title)
            .setView(box)
            .setNegativeButton(R.string.cancel) { _, _ -> onBrightness(brightness); onStyle(style) }
            .setNeutralButton(R.string.align_reset) { _, _ -> onBrightness(0); onSave(st) }
            .setPositiveButton(R.string.apply) { _, _ -> onSave(st) }
            .show()
    }

    /** What the Settings dialog edits. */
    data class Settings(val feet: Boolean, val fahrenheit: Boolean, val mapStyle: String, val alarmKm: Int,
                        val speedUnit: Int, val vSpeedUnit: Int)

    /** Settings: units (altitude, temperature, horizontal and vertical speed), map type and the landing alarm. */
    fun settings(a: Activity, cur: Settings, onApply: (Settings) -> Unit) {
        val d = a.resources.displayMetrics.density
        var feet = cur.feet
        var fahr = cur.fahrenheit
        var style = cur.mapStyle
        var alarm = cur.alarmKm
        var speed = cur.speedUnit
        var vSpeed = cur.vSpeedUnit
        val box = column(a)
        val altRow = LinearLayout(a)
        val tRow = LinearLayout(a)
        val mRow = LinearLayout(a)
        val aRow = LinearLayout(a)
        val sRow = LinearLayout(a)
        val vRow = LinearLayout(a)
        fun fill() {
            altRow.removeAllViews(); tRow.removeAllViews(); aRow.removeAllViews(); mRow.removeAllViews(); sRow.removeAllViews()
            vRow.removeAllViews()
            for ((k, r) in mapStyleNames) mRow.addView(chip(a, a.getString(r), k == style) { style = k; fill() })
            altRow.addView(chip(a, a.getString(R.string.unit_m), !feet) { feet = false; fill() })
            altRow.addView(chip(a, a.getString(R.string.unit_ft), feet) { feet = true; fill() })
            tRow.addView(chip(a, "°C", !fahr) { fahr = false; fill() })
            tRow.addView(chip(a, "°F", fahr) { fahr = true; fill() })
            sRow.addView(chip(a, "km/h", speed == Units.KMH) { speed = Units.KMH; fill() })
            sRow.addView(chip(a, "m/s", speed == Units.MS) { speed = Units.MS; fill() })
            sRow.addView(chip(a, a.getString(R.string.unit_kn), speed == Units.KN) { speed = Units.KN; fill() })
            vRow.addView(chip(a, "m/s", vSpeed != Units.KN) { vSpeed = Units.MS; fill() })
            vRow.addView(chip(a, a.getString(R.string.unit_kn), vSpeed == Units.KN) { vSpeed = Units.KN; fill() })
            for (k in LandingAlarm.KM) aRow.addView(chip(a, if (k == 0) a.getString(R.string.alarm_off) else "$k km", k == alarm) { alarm = k; fill() })
        }
        fill()
        box.addView(label(a, a.getString(R.string.units_alt_label)))
        box.addView(altRow)
        box.addView(label(a, a.getString(R.string.units_temp_label)))
        box.addView(tRow)
        box.addView(label(a, a.getString(R.string.units_speed_label)))
        box.addView(sRow)
        box.addView(label(a, a.getString(R.string.units_vspeed_label)))
        box.addView(vRow)
        box.addView(label(a, a.getString(R.string.map_type_label)))
        box.addView(scroll(a, mRow))
        box.addView(label(a, a.getString(R.string.alarm_label)))
        box.addView(scroll(a, aRow))
        box.addView(TextView(a).apply {
            text = a.getString(R.string.alarm_hint)
            textSize = 12f; setTextColor(MainActivity.MUTED); setPadding(0, (10 * d).toInt(), 0, 0)
        })
        AlertDialog.Builder(a, THEME)
            .setTitle(R.string.settings_title)
            .setView(ScrollView(a).apply { addView(box) })
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.apply) { _, _ -> onApply(Settings(feet, fahr, style, alarm, speed, vSpeed)) }
            .show()
    }

    /** Filter: radius (the stops of [RadiusScale]), time window and whether recovered sondes are hidden. */
    fun filter(a: Activity, radiusKm: Int, windowH: Int, hideRecovered: Boolean,
               onApply: (radiusKm: Int, windowH: Int, hideRecovered: Boolean) -> Unit) {
        val d = a.resources.displayMetrics.density
        var r = radiusKm
        var w = windowH
        var hide = hideRecovered
        val box = column(a)
        val wRow = LinearLayout(a)
        val hRow = LinearLayout(a)
        fun fill() {
            wRow.removeAllViews(); hRow.removeAllViews()
            hRow.addView(chip(a, a.getString(R.string.show_all), !hide) { hide = false; fill() })
            hRow.addView(chip(a, a.getString(R.string.hide_recovered), hide) { hide = true; fill() })
            for (h in MainActivity.WINDOWS_H) wRow.addView(chip(a, Format.windowLabel(a, h), h == w) { w = h; fill() })
        }
        fill()
        box.addView(label(a, a.getString(R.string.radius_label)))
        // radius: one slider position per stop of RadiusScale
        val rValue = TextView(a).apply {
            setTextColor(MainActivity.WHITE); textSize = 14f; text = "$r km"; minWidth = (56 * d).toInt(); gravity = Gravity.END
        }
        val rSeek = SeekBar(a).apply {
            max = RadiusScale.KM.lastIndex; progress = RadiusScale.position(r)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) { r = RadiusScale.km(p); rValue.text = "$r km" }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        box.addView(LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(rSeek, LinearLayout.LayoutParams(0, (44 * d).toInt(), 1f))
            addView(rValue)
        })
        box.addView(label(a, a.getString(R.string.window_label)))
        box.addView(scroll(a, wRow))
        box.addView(label(a, a.getString(R.string.recovered_label)))
        box.addView(scroll(a, hRow))
        box.addView(TextView(a).apply {
            text = a.getString(R.string.long_window_hint)
            textSize = 12f; setTextColor(MainActivity.MUTED); setPadding(0, (14 * d).toInt(), 0, 0)
        })
        AlertDialog.Builder(a, THEME)
            .setTitle(R.string.filter_title)
            .setView(ScrollView(a).apply { addView(box) })
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.apply) { _, _ -> onApply(r, w, hide) }
            .show()
    }

    /** About: version, the usage-count switch, update check and the site. */
    fun about(a: Activity) {
        val d = a.resources.displayMetrics.density
        val box = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((22 * d).toInt(), (10 * d).toInt(), (22 * d).toInt(), 0)
        }
        box.addView(TextView(a).apply {
            val day = UpdateManager.builtOn() // smaller font, after the version
            val msg = android.text.SpannableString(a.getString(R.string.about_msg, "${UpdateManager.installedVersion(a)} $day"))
            val at = msg.indexOf(day)
            if (at >= 0) msg.setSpan(android.text.style.RelativeSizeSpan(0.8f), at, at + day.length, 0)
            text = msg
            setTextColor(MainActivity.WHITE); textSize = 15f
        })
        box.addView(CheckBox(a).apply {
            text = a.getString(R.string.usage_label); setTextColor(MainActivity.WHITE); textSize = 14f
            isChecked = UsagePing.enabled(a)
            setPadding(0, (8 * d).toInt(), 0, (8 * d).toInt())
            setOnCheckedChangeListener { _, on -> UsagePing.setEnabled(a, on) }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            topMargin = (12 * d).toInt()
        })
        AlertDialog.Builder(a, THEME)
            .setTitle(R.string.app_name)
            .setView(ScrollView(a).apply { addView(box) })
            .setPositiveButton(R.string.check_updates) { _, _ -> StoreUpdate.check(a, true) }
            .setNeutralButton("www.PT2VHF.com") { _, _ ->
                try { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.pt2vhf.com/sonde"))) } catch (_: Exception) {}
            }
            .setNegativeButton(R.string.close, null)
            .show()
    }
}
