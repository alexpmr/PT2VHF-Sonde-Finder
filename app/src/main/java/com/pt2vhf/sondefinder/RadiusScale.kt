package com.pt2vhf.sondefinder

import kotlin.math.abs

/** Search radius of the filter: limits and the values the slider stops at (pure, unit tested). */
object RadiusScale {
    const val MAX_KM = 25
    const val DEFAULT_KM = 25

    /** Slider stops, in km. */
    val KM: IntArray = (1..MAX_KM).toList().toIntArray()

    /** Radius at a slider position (clamped to the ends). */
    fun km(position: Int): Int = KM[position.coerceIn(0, KM.lastIndex)]

    /** Slider position of the stop nearest to [km]. */
    fun position(km: Int): Int = KM.indices.minByOrNull { abs(KM[it] - km) } ?: 0
}
