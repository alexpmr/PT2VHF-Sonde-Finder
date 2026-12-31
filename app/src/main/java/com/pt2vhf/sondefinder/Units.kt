package com.pt2vhf.sondefinder

/** Display units chosen in Settings (altitude m/ft, temperature °C/°F, speed km/h, m/s or knots; vertical speed m/s or knots). Data stays metric. */
object Units {
    const val FT_PER_M = 3.28084
    const val KMH = 0; const val MS = 1; const val KN = 2 // speed units, as saved in Settings
    fun alt(m: Double, feet: Boolean): Double = if (feet) m * FT_PER_M else m
    fun temp(c: Double, fahrenheit: Boolean): Double = if (fahrenheit) c * 9.0 / 5.0 + 32.0 else c
    /** Speed in m/s shown in [unit] (KMH, MS or KN). */
    fun speed(ms: Double, unit: Int): Double = when (unit) { MS -> ms; KN -> ms * 1.943844; else -> ms * 3.6 }
}
