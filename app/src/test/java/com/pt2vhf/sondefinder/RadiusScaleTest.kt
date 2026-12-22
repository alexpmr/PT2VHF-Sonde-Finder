package com.pt2vhf.sondefinder

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Search radius of the filter (1.13.3): up to 200 km, 100 km until the user changes it. */
class RadiusScaleTest {
    @Test fun goesUpTo200KmAndStartsAt100Km() {
        assertEquals(200, RadiusScale.MAX_KM)
        assertEquals(100, RadiusScale.DEFAULT_KM)
        assertEquals(1, RadiusScale.KM.first())
        assertEquals(200, RadiusScale.KM.last())
    }

    @Test fun keepsEveryKmUpTo25AsBefore() {
        assertArrayEquals((1..25).toList().toIntArray(), RadiusScale.KM.copyOfRange(0, 25))
        for (km in 1..25) assertEquals(km, RadiusScale.km(RadiusScale.position(km)))
    }

    @Test fun stepsOf5KmTo100AndOf10KmTo200() {
        val above25 = RadiusScale.KM.filter { it > 25 }
        assertEquals((30..100 step 5).toList() + (110..200 step 10).toList(), above25)
        for (i in 1..RadiusScale.KM.lastIndex) assertTrue(RadiusScale.KM[i] > RadiusScale.KM[i - 1])
    }

    @Test fun defaultIsASliderStop() {
        assertEquals(RadiusScale.DEFAULT_KM, RadiusScale.km(RadiusScale.position(RadiusScale.DEFAULT_KM)))
    }

    @Test fun everyStopRoundTrips() {
        for (i in RadiusScale.KM.indices) assertEquals(i, RadiusScale.position(RadiusScale.km(i)))
    }

    @Test fun offStepValuesGoToTheNearestStop() {
        assertEquals(25, RadiusScale.km(RadiusScale.position(27)))
        assertEquals(30, RadiusScale.km(RadiusScale.position(28)))
        assertEquals(100, RadiusScale.km(RadiusScale.position(104)))
        assertEquals(200, RadiusScale.km(RadiusScale.position(999)))
        assertEquals(1, RadiusScale.km(RadiusScale.position(0)))
    }

    @Test fun positionOutOfRangeIsClamped() {
        assertEquals(1, RadiusScale.km(-3))
        assertEquals(200, RadiusScale.km(10_000))
    }
}
