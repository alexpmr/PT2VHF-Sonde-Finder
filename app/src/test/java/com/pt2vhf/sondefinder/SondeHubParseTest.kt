package com.pt2vhf.sondefinder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** SondeHub v2 answers, trimmed from real responses of 02/12/2026 (callsigns and names replaced). */
class SondeHubParseTest {

    private val nearby = """
        {"W1120629": {"software_name": "radiosonde_auto_rx", "uploader_callsign": "TEST-11",
          "datetime": "2026-12-02T18:54:34.996000Z", "manufacturer": "Vaisala", "type": "RS41",
          "serial": "W1120629", "subtype": "RS41-SGP", "frame": 8674, "lat": 47.26494, "lon": 10.73352,
          "alt": 2421.66115, "temp": 2.3, "humidity": 15.8, "pressure": 771.53, "vel_v": -4.06389,
          "vel_h": 1.96769, "heading": 135.66411, "frequency": 402.499525},
         "V4130555": {"uploader_callsign": "TEST-2", "datetime": "2026-12-02T18:50:00Z", "type": "RS92",
          "subtype": null, "serial": "V4130555", "lat": 46.1, "lon": 7.2, "alt": 15000.0, "vel_v": 5.1},
         "NOPOS": {"serial": "NOPOS", "datetime": "2026-12-02T18:50:00Z", "lat": null, "lon": 7.0}}
    """.trimIndent()

    @Test fun nearbyReadsAllFields() {
        val list = SondeHub.parseNearby(nearby).associateBy { it.serial }
        assertEquals(2, list.size) // the sonde without a position is skipped
        val s = list.getValue("W1120629")
        assertEquals("RS41-SGP", s.type) // subtype wins over type
        assertEquals(47.26494, s.lat, 1e-9); assertEquals(10.73352, s.lon, 1e-9)
        assertEquals(2421.66115, s.alt, 1e-9)
        assertEquals(-4.06389, s.velV, 1e-9); assertEquals(1.96769, s.velH, 1e-9)
        assertEquals(135.66411, s.heading, 1e-9); assertEquals(402.499525, s.freq, 1e-9)
        assertEquals(2.3, s.temp, 1e-9); assertEquals(771.53, s.pressure, 1e-9)
        assertEquals("TEST-11", s.uploader)
        assertEquals(SondeHub.parseTime("2026-12-02T18:54:34.996Z"), s.timeMs)
    }

    @Test fun nearbyMissingFieldsAreNaN() {
        val s = SondeHub.parseNearby(nearby).first { it.serial == "V4130555" }
        assertEquals("RS92", s.type) // null subtype falls back to type
        assertTrue(s.temp.isNaN()); assertTrue(s.pressure.isNaN()); assertTrue(s.freq.isNaN())
    }

    @Test fun emptyNearby() = assertTrue(SondeHub.parseNearby("{}").isEmpty())

    @Test fun predictionDataAsString() {
        // the API sends "data" as a JSON string
        val body = """[{"vehicle": "W1120629", "descending": 1, "landed": 0,
            "data": "[{\"time\": 1796237670, \"lat\": 47.2649, \"lon\": 10.7335, \"alt\": 2424.1}, {\"time\": 1796238270, \"lat\": 47.2710, \"lon\": 10.7402, \"alt\": 820.5}]"},
            {"vehicle": "OTHER", "data": "[{\"time\": 1, \"lat\": 1.0, \"lon\": 2.0, \"alt\": 3.0}]"}]"""
        val p = SondeHub.parsePredictions(listOf("W1120629"), body)
        assertEquals(setOf("W1120629"), p.keys) // sondes not asked for are ignored
        val land = p.getValue("W1120629").landing!!
        assertEquals(47.2710, land.lat, 1e-9); assertEquals(10.7402, land.lon, 1e-9)
        assertEquals(1796238270_000L, land.timeMs)
    }

    @Test fun predictionDataAsArrayAndBroken() {
        val body = """[{"vehicle": "A", "data": [{"time": 10, "lat": 1.5, "lon": 2.5, "alt": 100}]},
            {"vehicle": "B", "data": "not json"}, {"vehicle": "C", "data": "[]"}]"""
        val p = SondeHub.parsePredictions(listOf("A", "B", "C"), body)
        assertEquals(setOf("A"), p.keys)
        assertEquals(10_000L, p.getValue("A").landing!!.timeMs)
    }

    // live feed (MQTT over WebSocket), trimmed from a message of 22/12/2026 on prediction/X3742916
    private val feed = """{"serial": "X3742916", "type": "RS41", "subtype": "RS41-SGP", "datetime": "2026-12-22T23:54:00Z",
        "position": [-49.0478, -25.4810], "altitude": 8815.98, "ascent_rate": 4.26, "descent_rate": 4.6,
        "burst_altitude": 26700.0, "descending": false, "landed": false,
        "data": [{"time": 1797983640, "lat": -25.481, "lon": -49.0478, "alt": 8816},
                 {"time": 1797987180, "lat": -25.4701, "lon": -48.9312, "alt": 26700},
                 {"time": 1797990725, "lat": -25.4342, "lon": -48.8619, "alt": 51}]}"""

    @Test fun feedPredictionReadsSerialAndPath() {
        val (serial, p) = SondeHub.parsePrediction(feed)!!
        assertEquals("X3742916", serial)
        assertEquals(3, p.path.size)
        val land = p.landing!!
        assertEquals(-25.4342, land.lat, 1e-9); assertEquals(-48.8619, land.lon, 1e-9); assertEquals(51.0, land.alt, 0.0)
        assertEquals(1797990725_000L, land.timeMs)
    }

    @Test fun feedPredictionDataAsString() {
        val (serial, p) = SondeHub.parsePrediction("""{"serial": "A", "data": "[{\"time\": 10, \"lat\": 1.5, \"lon\": 2.5, \"alt\": 100}]"}""")!!
        assertEquals("A", serial); assertEquals(10_000L, p.landing!!.timeMs)
    }

    @Test fun feedPredictionWithoutPathIsNull() {
        assertNull(SondeHub.parsePrediction("""{"serial": "A", "data": []}"""))
        assertNull(SondeHub.parsePrediction("""{"serial": "A", "data": "not json"}"""))
        assertNull(SondeHub.parsePrediction("""{"serial": "A", "data": [{"time": 1, "lat": null, "lon": 2.0}]}"""))
        assertNull(SondeHub.parsePrediction("""{"data": [{"time": 1, "lat": 1.0, "lon": 2.0, "alt": 3.0}]}"""))
        assertNull(SondeHub.parsePrediction("not json")); assertNull(SondeHub.parsePrediction("[]"))
    }

    @Test fun predictionTopicOnlyForPlainSerials() {
        assertEquals("prediction/X3742916", SondeHub.predictionTopic("X3742916"))
        assertEquals("prediction/DFM-21012345", SondeHub.predictionTopic("DFM-21012345"))
        // never a wildcard or another level: that would subscribe to every sonde in the world
        for (bad in listOf("#", "+", "A/B", "A#", "", " ", "A B")) assertNull(bad, SondeHub.predictionTopic(bad))
    }

    @Test fun trackSortedByTime() {
        val body = """{"W1": {
            "2026-12-02T18:54:35.000000Z": {"datetime": "2026-12-02T18:54:35.000000Z", "lat": 47.3, "lon": 10.7, "alt": 2400.0},
            "2026-12-02T18:53:35.000000Z": {"datetime": "2026-12-02T18:53:35.000000Z", "lat": 47.2, "lon": 10.6, "alt": 2650.0},
            "2026-12-02T18:52:35.000000Z": {"datetime": "2026-12-02T18:52:35.000000Z", "lat": null, "lon": 10.5}}}"""
        val t = SondeHub.parseTrack("W1", body)
        assertEquals(2, t.size)
        assertEquals(2650.0, t[0].alt, 0.0); assertEquals(2400.0, t[1].alt, 0.0)
        assertTrue(t[0].timeMs < t[1].timeMs)
    }

    @Test fun trackOfAnotherSondeIsEmpty() {
        assertTrue(SondeHub.parseTrack("W1", "{}").isEmpty())
    }

    @Test fun recoveredKeepsLatestReport() {
        val body = """[{"datetime": "2026-12-02T01:40:00", "serial": "X1313325", "lat": 49.1897, "lon": 8.052,
              "recovered": true, "recovered_by": "Tester", "description": "Komplett geborgen"},
            {"datetime": "2026-12-01T10:00:00", "serial": "X1313325", "recovered": false, "recovered_by": "Other", "description": ""},
            {"datetime": "2026-12-02T01:03:53", "serial": "X1313339", "recovered": false, "recovered_by": "", "description": "Not found"},
            {"datetime": "2026-12-02T01:03:53", "serial": "", "recovered": true}]"""
        val r = SondeHub.parseRecovered("  $body\n")
        assertEquals(2, r.size)
        val a = r.getValue("X1313325")
        assertTrue(a.recovered); assertEquals("Tester", a.by); assertEquals("Komplett geborgen", a.description)
        assertFalse(r.getValue("X1313339").recovered)
    }

    @Test fun recoveredAsObject() {
        val r = SondeHub.parseRecovered("""{"x": {"serial": "S1", "recovered": true, "datetime": "2026-12-02T01:00:00"}}""")
        assertTrue(r.getValue("S1").recovered)
    }

    @Test fun timeWithoutZoneIsUtc() {
        assertEquals(SondeHub.parseTime("2026-12-02T01:40:00Z"), SondeHub.parseTime("2026-12-02T01:40:00"))
        assertEquals(0L, SondeHub.parseTime("garbage")); assertEquals(0L, SondeHub.parseTime(null))
    }
}
