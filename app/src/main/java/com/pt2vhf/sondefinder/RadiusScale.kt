package com.pt2vhf.sondefinder

import kotlin.math.abs

/** Search radius of the filter: limits and the values the slider stops at (pure, unit tested). */
object RadiusScale {
    const val MAX_KM = 200
    const val DEFAULT_KM = 100

    /**
     * Slider stops, in km: every km up to 25 (the whole range before 1.13.3, so no saved value is
     * lost), then every 5 km up to 100 and every 10 km up to [MAX_KM].
     */
    val KM: IntArray = ((1..25) + (30..100 step 5) + (110..MAX_KM step 10)).toIntArray()

    /** Radius at a slider position (clamped to the ends). */
    fun km(position: Int): Int = KM[position.coerceIn(0, KM.lastIndex)]

    /** Slider position of the stop nearest to [km]. */
    fun position(km: Int): Int = KM.indices.minByOrNull { abs(KM[it] - km) } ?: 0
}
