package com.pt2vhf.sondefinder

import android.content.Context
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Texts for the values on screen (distance, altitude, temperature, pressure, age, time).
 * Number and unit are joined by a no-break space, so "1.075 m" never splits across lines.
 */
object Format {
    /** Build day ("2026-12-25") as a short date in the phone's language: 25/12/2026, 12/25/26, 25.12.26. */
    fun buildDate(iso: String, l: Locale = Locale.getDefault()): String = try {
        java.time.LocalDate.parse(iso).format(
            java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.SHORT).withLocale(l))
    } catch (_: Exception) { iso }

    /** Number and unit apart: the compass screen shows them in different sizes. */
    fun distParts(m: Double, l: Locale = Locale.getDefault()): Pair<String, String> =
        if (m < 1000) Pair(String.format(l, "%.0f", m), "m")
        else if (m < 100_000) Pair(String.format(l, "%.2f", m / 1000), "km")
        else Pair(String.format(l, "%.0f", m / 1000), "km")

    fun altText(a: Double, feet: Boolean, l: Locale = Locale.getDefault()): String = if (a.isNaN()) "—"
        else String.format(l, if (feet) "%,.0f ft" else "%,.0f m", Units.alt(a, feet))

    fun tempText(c: Double, fahrenheit: Boolean, l: Locale = Locale.getDefault()): String = if (c.isNaN()) "—"
        else String.format(l, if (fahrenheit) "%.1f °F" else "%.1f °C", Units.temp(c, fahrenheit)).replace("-", "−")

    fun speedText(ms: Double, unit: Int, l: Locale = Locale.getDefault()): String = if (ms.isNaN()) "—"
        else String.format(l, when (unit) { Units.MS -> "%.1f m/s"; Units.KN -> "%.0f kt"; else -> "%.0f km/h" },
            Units.speed(ms, unit))

    /** Vertical speed with its sign, in m/s or in knots ([Units.KN]); always one decimal. */
    fun vSpeedText(ms: Double, unit: Int, l: Locale = Locale.getDefault()): String = if (ms.isNaN()) "—"
        else (if (unit == Units.KN) String.format(l, "%+.1f\u00A0kt", Units.speed(ms, Units.KN))
              else String.format(l, "%+.1f\u00A0m/s", ms)).replace("-", "−")

    /** hPa; very small values (stratosphere) keep two decimals. */
    fun pressText(h: Double, l: Locale = Locale.getDefault()): String = if (h.isNaN() || h <= 0) "—"
        else String.format(l, if (h < 10) "%.2f hPa" else "%.1f hPa", h)

    /** Position of a direction in degrees among the 8 compass points (0 = N, 2 = E ...). */
    fun cardinalIndex(d: Double): Int = (((d % 360 + 360) % 360) / 45.0).roundToInt() % 8

    fun cardinal(c: Context, d: Double): String = c.resources.getStringArray(R.array.cardinals8)[cardinalIndex(d)]

    fun age(c: Context, sec: Long): String = when {
        sec < 90 -> c.getString(R.string.ago_s, sec)
        sec < 90 * 60 -> c.getString(R.string.ago_min, sec / 60)
        sec < 48 * 3600 -> c.getString(R.string.ago_h, sec / 3600.0)
        sec < 365L * 86400 -> c.getString(R.string.ago_d, sec / 86400)
        else -> c.getString(R.string.ago_y, sec / (365.0 * 86400))
    }

    /** "14:32", with the date when it is not today. */
    fun clock(ms: Long): String {
        val today = android.text.format.DateUtils.isToday(ms)
        return android.text.format.DateFormat.format(if (today) "HH:mm" else "dd/MM HH:mm", ms).toString()
    }

    /** Time window of the filter: "12 h", "7 d", "1 year". */
    fun windowLabel(c: Context, h: Int): String = when {
        h == 8760 -> c.getString(R.string.one_year)
        h % 24 == 0 && h >= 48 -> c.getString(R.string.days_short, h / 24)
        else -> c.getString(R.string.hours_short, h)
    }
}

/** Angles in degrees, compass style (0–360, clockwise). */
object Bearing {
    /** Shortest turn from [from] to [target], between −180 and 180. */
    fun diff(target: Float, from: Float): Float {
        var d = target - from
        if (d > 180) d -= 360f
        if (d < -180) d += 360f
        return d
    }

    /** [heading] moved the fraction [k] of the way towards [target], the short way round. */
    fun smooth(heading: Float, target: Float, k: Float): Float = (heading + diff(target, heading) * k + 360f) % 360f

    /** Manual compass correction, kept between −180 and 180. */
    fun normOffset(o: Float): Float {
        var v = ((o % 360f) + 360f) % 360f
        if (v > 180f) v -= 360f
        return v
    }
}
