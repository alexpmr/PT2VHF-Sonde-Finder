package com.pt2vhf.sondefinder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** 1.13.5: vertical speed in the unit chosen in Settings; highest and lowest values of the flight. */
class PeaksAndVerticalSpeedTest {
    private val br = Locale.forLanguageTag("pt-BR")
    private fun p(alt: Double, velH: Double = Double.NaN, temp: Double = Double.NaN) = Point(0.0, 0.0, alt, 0, velH, temp)
    private fun sonde(alt: Double, velH: Double, temp: Double) =
        Sonde("S1", "RS41", 0.0, 0.0, alt, -5.0, velH, 90.0, 403.0, 0, "", temp)

    @Test fun verticalSpeedInMetresPerSecondOrKnots() {
        assertEquals("+5,2\u00A0m/s", Format.vSpeedText(5.2, Units.MS, br))
        assertEquals("−8,0\u00A0m/s", Format.vSpeedText(-8.0, Units.MS, br))
        assertEquals("+10,1\u00A0kt", Format.vSpeedText(5.2, Units.KN, br))
        assertEquals("−19,4\u00A0kt", Format.vSpeedText(-10.0, Units.KN, br))
        assertEquals("—", Format.vSpeedText(Double.NaN, Units.KN, br))
    }

    @Test fun verticalSpeedIsNeverInKmh() =
        assertEquals("+5,2\u00A0m/s", Format.vSpeedText(5.2, Units.KMH, br))

    @Test fun peaksAreTheExtremesOfTheTrack() {
        val track = listOf(p(1000.0, 5.0, 20.0), p(31000.0, 42.0, -62.5), p(8000.0, 12.0, -30.0))
        val k = FlightLogic.peaks(track, sonde(7000.0, 10.0, -25.0))
        assertEquals(31000.0, k.maxAlt, 0.0)
        assertEquals(42.0, k.maxVelH, 0.0)
        assertEquals(-62.5, k.minTemp, 0.0)
    }

    /** The track is asked for less often than the position: what the sonde says now counts too. */
    @Test fun currentValuesCountToo() {
        val track = listOf(p(1000.0, 5.0, 20.0), p(2000.0, 6.0, 15.0))
        val k = FlightLogic.peaks(track, sonde(2500.0, 9.0, 12.0))
        assertEquals(2500.0, k.maxAlt, 0.0)
        assertEquals(9.0, k.maxVelH, 0.0)
        assertEquals(12.0, k.minTemp, 0.0)
    }

    /** Without a track "the highest so far" would only repeat the current value. */
    @Test fun noPeaksWithoutATrack() {
        for (track in listOf(emptyList(), listOf(p(1000.0, 5.0, 20.0)))) {
            val k = FlightLogic.peaks(track, sonde(2500.0, 9.0, 12.0))
            assertTrue(k.maxAlt.isNaN()); assertTrue(k.maxVelH.isNaN()); assertTrue(k.minTemp.isNaN())
        }
    }

    /** Key frames of an old flight carry the altitude only: speed and temperature stay unknown. */
    @Test fun whatTheTrackLacksStaysUnknown() {
        val k = FlightLogic.peaks(listOf(p(300.0), p(30000.0), p(500.0)), sonde(500.0, 3.0, 18.0))
        assertEquals(30000.0, k.maxAlt, 0.0)
        assertTrue(k.maxVelH.isNaN()); assertTrue(k.minTemp.isNaN())
    }

    /** A sonde without the sensor reports −273 °C: that is not a temperature of the air. */
    @Test fun impossibleTemperaturesAreIgnored() {
        val k = FlightLogic.peaks(listOf(p(1000.0, 5.0, -273.0), p(2000.0, 6.0, -40.0)), sonde(2500.0, 9.0, -273.0))
        assertEquals(-40.0, k.minTemp, 0.0)
    }

    @Test fun peaksWorkWithoutTheSonde() =
        assertEquals(2000.0, FlightLogic.peaks(listOf(p(1000.0), p(2000.0)), null).maxAlt, 0.0)
}
