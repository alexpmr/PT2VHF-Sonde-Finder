package com.pt2vhf.sondefinder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LandingAlarmTest {
    /** A fresh install starts with the landing alarm on at 5 km, and Settings can show that choice. */
    @Test fun defaultIsFiveKmAndOneOfTheChoices() {
        assertEquals(5, LandingAlarm.DEFAULT_KM)
        assertTrue(LandingAlarm.DEFAULT_KM in LandingAlarm.KM)
    }
}
