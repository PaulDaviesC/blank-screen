package com.blankscreen.data

import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsJsonTest {

    @Test
    fun schedulesRoundTripThroughJson() {
        val schedules = listOf(
            FocusSchedule(
                id = "1",
                name = "Working Hours",
                daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                startMinutes = 540,
                endMinutes = 1080,
                enabled = true,
            ),
            FocusSchedule(
                id = "2",
                name = "Night",
                daysOfWeek = setOf(DayOfWeek.SATURDAY),
                startMinutes = 1320,
                endMinutes = 420,
                enabled = false,
            ),
        )
        val encoded = SettingsJson.encodeSchedules(schedules)
        assertEquals(schedules, SettingsJson.decodeSchedules(encoded))
    }

    @Test
    fun favoritesRoundTripAndPreserveOrder() {
        val favorites = listOf("com.android.phone/.DialtactsActivity", "com.android.camera/.Camera")
        val encoded = SettingsJson.encodeFavorites(favorites)
        assertEquals(favorites, SettingsJson.decodeFavorites(encoded))
    }

    @Test
    fun unknownKeysAreIgnored() {
        val raw = """
            [{"id":"1","name":"Focus","daysOfWeek":["MONDAY"],"startMinutes":60,"endMinutes":120,"enabled":true,"futureField":true}]
        """.trimIndent()
        val decoded = SettingsJson.decodeSchedules(raw)
        assertEquals(1, decoded.size)
        assertEquals("Focus", decoded.first().name)
        assertEquals(setOf(DayOfWeek.MONDAY), decoded.first().daysOfWeek)
    }

    @Test
    fun corruptSchedulesFallBackToEmptyList() {
        assertEquals(emptyList<FocusSchedule>(), SettingsJson.decodeSchedules("{not-json"))
        assertEquals(emptyList<FocusSchedule>(), SettingsJson.decodeSchedules("{\"oops\":true}"))
        assertEquals(emptyList<FocusSchedule>(), SettingsJson.decodeSchedules(""))
        assertEquals(emptyList<FocusSchedule>(), SettingsJson.decodeSchedules(null))
    }

    @Test
    fun corruptFavoritesFallBackToEmptyList() {
        assertEquals(emptyList<String>(), SettingsJson.decodeFavorites("not-a-list"))
        assertEquals(emptyList<String>(), SettingsJson.decodeFavorites("{]"))
        assertEquals(emptyList<String>(), SettingsJson.decodeFavorites(null))
    }

    @Test
    fun minSearchCharsAreClampedOnReadAndWriteBounds() {
        assertEquals(1, LauncherSettings.clampMinSearchChars(0))
        assertEquals(1, LauncherSettings.clampMinSearchChars(-4))
        assertEquals(2, LauncherSettings.clampMinSearchChars(2))
        assertEquals(5, LauncherSettings.clampMinSearchChars(5))
        assertEquals(5, LauncherSettings.clampMinSearchChars(99))
        assertTrue(LauncherSettings.DEFAULT_MIN_SEARCH_CHARS in 1..5)
    }
}
