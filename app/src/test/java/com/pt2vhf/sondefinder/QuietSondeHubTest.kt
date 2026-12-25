package com.pt2vhf.sondefinder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * SondeHub asks apps not to poll: one request, then its live feed. What the app still asks on a
 * timer, how the sonde on screen follows the feed, and the pause after a refusal (HTTP 429).
 */
class QuietSondeHubTest {
    private val min = 60_000L

    private fun s(serial: String, timeMs: Long) =
        Sonde(serial, "RS41", -23.5, -46.6, 1000.0, 5.0, 10.0, 90.0, 403.0, timeMs, "T", 12.5, 900.0)

    @Test fun listIsAskedOnceAMinuteWhileASondeFliesAndEveryTwoOtherwise() {
        val now = 10_000_000L
        assertEquals(60_000L, SondeFeed.pollInterval(listOf(s("A", now - 60_000)), now))
        assertEquals(120_000L, SondeFeed.pollInterval(listOf(s("A", now - FlightLogic.LIVE_MS - 1)), now))
        assertEquals(120_000L, SondeFeed.pollInterval(emptyList(), now))
    }

    @Test fun failedListIsTriedAgainInHalfAMinute() {
        assertEquals(30_000L, SondeFeed.pollInterval(emptyList(), 10_000_000L, failed = true))
    }

    @Test fun recoveryReportsAreAskedEveryTenMinutes() {
        assertEquals(10 * min, SondeFeed.REC_MS)
    }

    @Test fun alarmAsksWhoIsFlyingEveryFiveMinutes() {
        assertEquals(5 * min, LandingAlarm.DISCOVER_MS)
        assertEquals(min, LandingAlarm.INTERVAL_MS) // the predictions already received are still looked at every minute
    }

    @Test fun trackIsAskedOnSelectionThenEveryFiveMinutesOnlyWhileFlying() {
        assertTrue(SondeFeed.detailDue(same = false, ok = true, live = false, hasLanding = true, sinceMs = 0))
        assertFalse(SondeFeed.detailDue(same = true, ok = true, live = true, hasLanding = true, sinceMs = 5 * min))
        assertTrue(SondeFeed.detailDue(same = true, ok = true, live = true, hasLanding = true, sinceMs = 5 * min + 1))
        // landed: the track no longer changes
        assertFalse(SondeFeed.detailDue(same = true, ok = true, live = false, hasLanding = true, sinceMs = 600 * min))
    }

    @Test fun failedTrackIsAskedAgainAfterAMinute() {
        assertFalse(SondeFeed.detailDue(same = true, ok = false, live = false, hasLanding = true, sinceMs = min))
        assertTrue(SondeFeed.detailDue(same = true, ok = false, live = false, hasLanding = true, sinceMs = min + 1))
    }

    @Test fun landedSondeWithoutLandingPlaceIsLookedUpAgainEveryTenMinutes() {
        assertFalse(SondeFeed.detailDue(same = true, ok = true, live = false, hasLanding = false, sinceMs = 10 * min))
        assertTrue(SondeFeed.detailDue(same = true, ok = true, live = false, hasLanding = false, sinceMs = 10 * min + 1))
    }

    @Test fun feedPositionsMoveTheSondeOnScreenForwardOnly() {
        val shown = s("A", 100_000)
        assertTrue(SondeFeed.fresher(shown, s("A", 102_000)))
        assertFalse(SondeFeed.fresher(shown, s("A", 101_000))) // too close: several receivers send the same seconds
        assertFalse(SondeFeed.fresher(shown, s("A", 99_000)))
        assertFalse(SondeFeed.fresher(shown, s("B", 200_000))) // another sonde
    }

    @Test fun listNeverTakesTheSondeBackInTime() {
        val listed = s("A", 150_000)
        val ahead = s("A", 200_000)
        assertSame(ahead, SondeFeed.newest(ahead, listed))
        assertSame(listed, SondeFeed.newest(s("A", 100_000), listed))
        assertSame(listed, SondeFeed.newest(s("B", 900_000), listed))
        assertSame(listed, SondeFeed.newest(null, listed))
        val other = s("B", 10_000)
        assertEquals(listOf(ahead, other), SondeFeed.withNewest(listOf(listed, other), ahead))
        assertEquals(listOf(ahead, other), SondeFeed.withNewest(listOf(ahead, other), listed))
    }

    @Test fun newPositionsExtendTheTrack() {
        val track = listOf(Point(-23.4, -46.5, 500.0, 90_000), Point(-23.45, -46.55, 800.0, 100_000))
        val more = SondeFeed.extend(track, s("A", 105_000))
        assertEquals(3, more.size)
        val p = more.last()
        assertEquals(105_000L, p.timeMs)
        assertEquals(-23.5, p.lat, 1e-9); assertEquals(-46.6, p.lon, 1e-9); assertEquals(1000.0, p.alt, 1e-9)
        assertEquals(10.0, p.velH, 1e-9); assertEquals(12.5, p.temp, 1e-9) // the extremes of the flight keep counting
        assertSame(track, SondeFeed.extend(track, s("A", 100_000))) // not newer than the last point
        assertTrue(SondeFeed.extend(emptyList(), s("A", 105_000)).isEmpty()) // the track itself has not arrived yet
    }

    @Test fun partialFramesKeepWhatWasKnown() {
        val full = s("A", 100_000)
        val bare = Sonde("A", "", -23.6, -46.7, 800.0, -5.0, 3.0, 80.0, Double.NaN, 103_000, "U")
        val f = SondeFeed.fill(bare, full)
        assertEquals("RS41", f.type)
        assertEquals(12.5, f.temp, 1e-9); assertEquals(900.0, f.pressure, 1e-9); assertEquals(403.0, f.freq, 1e-9)
        assertEquals(-23.6, f.lat, 1e-9); assertEquals(800.0, f.alt, 1e-9); assertEquals(103_000L, f.timeMs)
        assertSame(bare, SondeFeed.fill(bare, s("B", 1)))
    }

    @Test fun feedTopicsAreOnePerSondeNeverAWildcard() {
        assertEquals("sondes/X2812226", SondeHub.telemetryTopic("X2812226"))
        assertNull(SondeHub.telemetryTopic("#"))
        assertNull(SondeHub.telemetryTopic("A/B"))
        assertNull(SondeHub.telemetryTopic(""))
        // position and prediction of the sonde on screen; only the prediction of the alarm's sondes
        assertEquals(setOf("prediction/A1", "sondes/A1", "prediction/B2"), SondeHub.feedTopics("A1", setOf("B2", "A1")))
        assertEquals(setOf("prediction/B2"), SondeHub.feedTopics(null, setOf("B2")))
        assertTrue(SondeHub.feedTopics("#", setOf("a/b", "+")).isEmpty())
    }

    private val frame = """{"software_name": "radiosonde_auto_rx", "uploader_callsign": "TEST-11",
        "datetime": "2026-12-02T18:54:34.996000Z", "manufacturer": "Vaisala", "type": "RS41", "serial": "W1120629",
        "subtype": "RS41-SGP", "frame": 8674, "lat": 47.26494, "lon": 10.73352, "alt": 2421.66115, "temp": 2.3,
        "humidity": 15.8, "pressure": 771.53, "vel_v": -4.06389, "vel_h": 1.96769, "heading": 135.66411,
        "frequency": 402.499525}"""

    @Test fun feedPositionIsReadLikeTheOnesOfTheList() {
        val s = SondeHub.parseTelemetry(frame).single()
        assertEquals("W1120629", s.serial); assertEquals("RS41-SGP", s.type)
        assertEquals(47.26494, s.lat, 1e-9); assertEquals(10.73352, s.lon, 1e-9); assertEquals(2421.66115, s.alt, 1e-9)
        assertEquals(-4.06389, s.velV, 1e-9); assertEquals(1.96769, s.velH, 1e-9)
        assertEquals(2.3, s.temp, 1e-9); assertEquals(771.53, s.pressure, 1e-9)
        assertEquals(SondeHub.parseTime("2026-12-02T18:54:34.996000Z"), s.timeMs)
        assertEquals(2, SondeHub.parseTelemetry("[$frame, $frame]").size) // several frames in one message
    }

    @Test fun brokenFeedMessagesAreLeftOut() {
        assertTrue(SondeHub.parseTelemetry("not json").isEmpty())
        assertTrue(SondeHub.parseTelemetry("").isEmpty())
        assertTrue(SondeHub.parseTelemetry("""{"serial": "X", "datetime": "2026-12-02T18:54:34Z", "lat": null, "lon": 1.0}""").isEmpty())
        assertTrue(SondeHub.parseTelemetry("""{"datetime": "2026-12-02T18:54:34Z", "lat": 1.0, "lon": 1.0}""").isEmpty()) // no serial
        assertTrue(SondeHub.parseTelemetry("""{"serial": "X", "lat": 1.0, "lon": 1.0}""").isEmpty()) // no time
    }

    private fun refused(f: () -> Unit): Long =
        try { f(); fail("the request went out"); 0L } catch (e: SondeHub.RateLimited) { e.untilMs }

    @Test fun refusalPausesEveryRequestForTenMinutes() {
        val p = SondeHub.Pause()
        val now = 1_000_000L
        p.check(now)             // nothing refused yet
        p.answer(200, null, now) // a good answer changes nothing
        p.check(now)
        assertEquals(now + 10 * min, refused { p.answer(429, null, now) })
        assertEquals(now + 10 * min, refused { p.check(now + 10 * min - 1) }) // nothing goes out meanwhile
        p.check(now + 10 * min)  // over: requests go out again
    }

    @Test fun blockIsAPauseToo() {
        val p = SondeHub.Pause()
        assertEquals(10 * min, refused { p.answer(403, null, 0L) })
        refused { p.check(1L) }
    }

    @Test fun otherErrorsDoNotPause() {
        val p = SondeHub.Pause()
        p.answer(500, null, 0L); p.answer(404, null, 0L); p.answer(502, "3600", 0L)
        p.check(1L)
    }

    @Test fun pauseFollowsTheServerWithinLimits() {
        assertEquals(10 * min, SondeHub.pauseMs(null))
        assertEquals(10 * min, SondeHub.pauseMs("soon"))
        assertEquals(10 * min, SondeHub.pauseMs("5"))    // never under the 10 minutes SondeHub mentions
        assertEquals(30 * min, SondeHub.pauseMs(" 1800 "))
        assertEquals(60 * min, SondeHub.pauseMs("999999999999")) // never over an hour
        assertEquals(10 * min, SondeHub.pauseMs("-7"))
    }
}
