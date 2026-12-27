package com.blankscreen.domain

import java.time.ZoneId
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class SystemZoneClockTest {

    @Test
    fun zoneTracksSystemDefaultAfterTimezoneChange() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val clock = SystemZoneClock()
            assertEquals(ZoneId.of("UTC"), clock.zone)

            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            assertEquals(ZoneId.of("America/New_York"), clock.zone)
            assertEquals(ZoneId.systemDefault(), clock.zone)
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
