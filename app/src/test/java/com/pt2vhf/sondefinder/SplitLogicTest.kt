package com.pt2vhf.sondefinder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** Pure logic moved out of MainActivity (1.13.0 split): same results as before the move. */
class FormatTest {
    private val br = Locale.forLanguageTag("pt-BR")

    @Test fun distanceParts() {
        assertEquals(Pair("850", "m"), Format.distParts(850.0, br))
        assertEquals(Pair("3,20", "km"), Format.distParts(3200.0, br))
        assertEquals(Pair("3.20", "km"), Format.distParts(3200.0, Locale.US))
        assertEquals(Pair("120", "km"), Format.distParts(120_000.0, br))
    }

    @Test fun altitudeKeepsNumberAndUnitTogether() {
        assertEquals("1.075\u00A0m", Format.altText(1075.0, false, br))
        assertEquals("3.527\u00A0ft", Format.altText(1075.0, true, br))
        assertEquals("—", Format.altText(Double.NaN, false, br))
    }

    @Test fun temperatureUsesRealMinusSign() {
        assertEquals("−56,5\u00A0°C", Format.tempText(-56.5, false, br))
        assertEquals("32,0\u00A0°F", Format.tempText(0.0, true, br))
        assertEquals("—", Format.tempText(Double.NaN, true, br))
    }

    @Test fun pressureKeepsTwoDecimalsWhenSmall() {
        assertEquals("1013,2\u00A0hPa", Format.pressText(1013.2, br))
        assertEquals("5,43\u00A0hPa", Format.pressText(5.432, br))
        assertEquals("—", Format.pressText(0.0, br))
        assertEquals("—", Format.pressText(Double.NaN, br))
    }

    @Test fun cardinalIndexWrapsAround() {
        assertEquals(0, Format.cardinalIndex(0.0))
        assertEquals(0, Format.cardinalIndex(350.0))
        assertEquals(2, Format.cardinalIndex(90.0))
        assertEquals(4, Format.cardinalIndex(-180.0))
        assertEquals(7, Format.cardinalIndex(315.0))
    }
}

class BearingTest {
    @Test fun diffTakesTheShortWay() {
        assertEquals(20f, Bearing.diff(10f, 350f), 1e-4f)
        assertEquals(-20f, Bearing.diff(350f, 10f), 1e-4f)
        assertEquals(90f, Bearing.diff(180f, 90f), 1e-4f)
    }

    @Test fun smoothMovesPartOfTheWayAcrossNorth() {
        assertEquals(357f, Bearing.smooth(350f, 10f, 0.35f), 1e-3f)
        assertEquals(1.5f, Bearing.smooth(0f, 10f, 0.15f), 1e-3f)
    }

    @Test fun offsetStaysWithinPlusMinus180() {
        assertEquals(-90f, Bearing.normOffset(270f), 1e-4f)
        assertEquals(180f, Bearing.normOffset(180f), 1e-4f)
        assertEquals(10f, Bearing.normOffset(-350f), 1e-4f)
        assertEquals(0f, Bearing.normOffset(720f), 1e-4f)
    }
}

class DetectorTest {
    @Test fun clickRateFollowsTheLogScale() {
        assertEquals(2500.0, Detector.baseIntervalMs(5000f), 1.0)
        assertEquals(60.0, Detector.baseIntervalMs(5f), 0.5)
        assertEquals(60.0, Detector.baseIntervalMs(1f), 0.5) // closer than 5 m: as fast as 5 m
        assertTrue(Detector.baseIntervalMs(100f) < Detector.baseIntervalMs(1000f))
    }
}

class SondeFeedTest {
    private fun s(serial: String, t: Long, lat: Double = 0.0) =
        Sonde(serial, "RS41", lat, 0.0, 1000.0, Double.NaN, Double.NaN, Double.NaN, Double.NaN, t, "")

    @Test fun predictionShownPrefersTheLiveFeed() {
        val live = Prediction(listOf(Point(1.0, 1.0, 0.0, 10)))
        val shown = Prediction(listOf(Point(2.0, 2.0, 0.0, 20)))
        val looked = Prediction(listOf(Point(3.0, 3.0, 0.0, 0)))
        assertEquals(live, SondeFeed.prediction(live, shown, looked))
        // no feed message (flight over): what is on the screen stays; the one-time lookup only fills an empty card
        assertEquals(shown, SondeFeed.prediction(null, shown, looked))
        assertEquals(looked, SondeFeed.prediction(null, null, looked))
        assertNull(SondeFeed.prediction(null, null, null))
    }

    @Test fun trackShownSurvivesAFailedRefresh() {
        val fresh = listOf(Point(1.0, 1.0, 0.0, 10)); val shown = listOf(Point(2.0, 2.0, 0.0, 20))
        val frames = listOf(Point(3.0, 3.0, 0.0, 30))
        assertEquals(fresh, SondeFeed.track(fresh, shown, frames))
        assertEquals(shown, SondeFeed.track(null, shown, frames))        // request failed
        assertEquals(shown, SondeFeed.track(emptyList(), shown, frames)) // answer without points
        assertEquals(frames, SondeFeed.track(emptyList(), emptyList(), frames)) // old flight: summary only
        assertEquals(frames, SondeFeed.track(null, emptyList(), frames))
        assertTrue(SondeFeed.track(null, emptyList(), null).isEmpty())
    }

    @Test fun liveFrameWinsOverOlderArchive() {
        val hist = listOf(SondeHub.Flight(s("A", 100), null, emptyList()), SondeHub.Flight(s("B", 50), null, emptyList()))
        val merged = SondeFeed.merge(hist, listOf(s("A", 200), s("C", 10))).associateBy { it.serial }
        assertEquals(setOf("A", "B", "C"), merged.keys)
        assertEquals(200L, merged.getValue("A").timeMs)
    }

    @Test fun archiveKeptWhenNewerThanLive() {
        val merged = SondeFeed.merge(listOf(SondeHub.Flight(s("A", 300), null, emptyList())), listOf(s("A", 200)))
        assertEquals(300L, merged.single().timeMs)
    }

    @Test fun hideRecoveredKeepsTheManualChoice() {
        val rec = mapOf("A" to Recovery("A", true, "", "", 0), "B" to Recovery("B", true, "", "", 0),
            "C" to Recovery("C", false, "", "", 0))
        val list = listOf(s("A", 1), s("B", 1), s("C", 1), s("D", 1))
        assertEquals(listOf("B", "C", "D"), SondeFeed.visible(list, true, rec, "B").map { it.serial })
        assertEquals(4, SondeFeed.visible(list, false, rec, null).size)
    }

    @Test fun pickPrefersManualThenMostRecentThenNearest() {
        val far = s("FAR", 60_000, lat = 2.0)
        val near = s("NEAR", 61_000, lat = 1.0)   // same 30 s slot as FAR
        val old = s("OLD", 1_000, lat = 0.1)
        val dist = { o: Sonde -> o.lat.toFloat() }
        assertEquals("NEAR", SondeFeed.pick(listOf(far, old, near), null, dist)?.serial)
        assertEquals("OLD", SondeFeed.pick(listOf(far, old, near), "OLD", dist)?.serial)
        assertEquals("NEAR", SondeFeed.pick(listOf(far, old, near), "GONE", dist)?.serial)
        assertNull(SondeFeed.pick(emptyList(), null, dist))
    }

    @Test fun trackCoversTheWholeFlight() {
        val h = 3_600_000L
        assertEquals("6h", SondeFeed.trackDuration(0))
        assertEquals("12h", SondeFeed.trackDuration(3 * h))
        assertEquals("1d", SondeFeed.trackDuration(9 * h))
        assertEquals("3d", SondeFeed.trackDuration(21 * h))
    }

    @Test fun longWindowsPollSlowlyUnlessFlying() {
        val now = 10_000_000L
        val flying = listOf(s("A", now - 60_000))
        val old = listOf(s("A", now - FlightLogic.LIVE_MS - 1))
        assertEquals(SondeFeed.POLL_MS, SondeFeed.pollInterval(12, old, now))
        assertEquals(120_000L, SondeFeed.pollInterval(48, old, now))
        assertEquals(SondeFeed.POLL_MS, SondeFeed.pollInterval(48, flying, now))
    }
}
