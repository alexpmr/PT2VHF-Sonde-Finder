package com.pt2vhf.sondefinder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** 1.13.2: speed unit chosen in Settings and height above the ground. */
class SpeedAndHeightTest {
    private val br = Locale.forLanguageTag("pt-BR")

    @Test fun speedUnits() {
        assertEquals(36.0, Units.speed(10.0, Units.KMH), 1e-9)
        assertEquals(10.0, Units.speed(10.0, Units.MS), 0.0)
        assertEquals(19.43844, Units.speed(10.0, Units.KN), 1e-5)
        assertTrue(Units.speed(Double.NaN, Units.KN).isNaN())
    }

    @Test fun speedTextKeepsNumberAndUnitTogether() {
        assertEquals("36\u00A0km/h", Format.speedText(10.0, Units.KMH, br))
        assertEquals("10,0\u00A0m/s", Format.speedText(10.0, Units.MS, br))
        assertEquals("19\u00A0kn", Format.speedText(10.0, Units.KN, br))
        assertEquals("—", Format.speedText(Double.NaN, Units.KN, br))
    }

    @Test fun heightUsesLandingGroundThenUserAltitude() {
        assertEquals(900.0, FlightLogic.height(1000.0, 100.0, 50.0), 0.0)
        assertEquals(950.0, FlightLogic.height(1000.0, null, 50.0), 0.0)
        assertEquals(950.0, FlightLogic.height(1000.0, Double.NaN, 50.0), 0.0)
        assertTrue(FlightLogic.height(1000.0, null, null).isNaN())
        assertTrue(FlightLogic.height(Double.NaN, 100.0, null).isNaN())
    }
}
