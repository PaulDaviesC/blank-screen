package com.blankscreen.domain

import com.blankscreen.data.FocusSchedule
import com.blankscreen.data.TimeWindow
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleEngineTest {

    private val zone: ZoneId = ZoneId.of("UTC")

    @Test
    fun normalWindowIsActiveInsideHalfOpenRange() {
        val schedule = weekdayHours()
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 9, 0)))
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 12, 30)))
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 17, 59)))
    }

    @Test
    fun halfOpenBoundariesActivateAtStartAndDeactivateAtEnd() {
        val schedule = weekdayHours()
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 9, 0)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 8, 59)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 18, 0)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 18, 1)))
    }

    @Test
    fun scheduleIsInactiveOnDaysOutsideSet() {
        val schedule = weekdayHours()
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 27, 12, 0)))
    }

    @Test
    fun overnightLateNightMatchesToday() {
        val schedule = overnight()
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 22, 0)))
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 23, 30)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 21, 59)))
    }

    @Test
    fun overnightEarlyMorningUsesPreviousDay() {
        val schedule = overnight()
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 29, 6, 30)))
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 29, 0, 0)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 29, 7, 0)))
    }

    @Test
    fun sundayNightCarriesIntoMondayMorning() {
        val schedule = overnight().copy(
            dayWindows = mapOf(DayOfWeek.SUNDAY to TimeWindow(22 * 60, 7 * 60)),
        )
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 27, 22, 0)))
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 6, 30)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 7, 0)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 22, 0)))
    }

    @Test
    fun overnightDoesNotCarryOverWhenPreviousDayIsNotSelected() {
        val schedule = overnight().copy(
            dayWindows = mapOf(DayOfWeek.MONDAY to TimeWindow(22 * 60, 7 * 60)),
        )
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 29, 6, 0)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 6, 0)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 27, 23, 0)))
    }

    @Test
    fun differentHoursOnMondayAndTuesday() {
        val schedule = FocusSchedule(
            id = "split",
            name = "Split",
            dayWindows = mapOf(
                DayOfWeek.MONDAY to TimeWindow(9 * 60, 17 * 60),
                DayOfWeek.TUESDAY to TimeWindow(10 * 60, 18 * 60),
            ),
        )
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 9, 30)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 29, 9, 30)))
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 29, 10, 0)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 17, 0)))
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 29, 17, 30)))
    }

    @Test
    fun sundayOvernightCarryOverDoesNotUseMondayHours() {
        val schedule = FocusSchedule(
            id = "mixed",
            name = "Mixed",
            dayWindows = mapOf(
                DayOfWeek.SUNDAY to TimeWindow(22 * 60, 7 * 60),
                DayOfWeek.MONDAY to TimeWindow(9 * 60, 17 * 60),
            ),
        )
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 6, 30)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 8, 0)))
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 9, 0)))
    }

    @Test
    fun disabledEmptyDaysAndEqualTimesAreInactive() {
        val clock = clockAt(2026, 12, 28, 12, 0)
        assertFalse(ScheduleEngine.isScheduleActive(weekdayHours().copy(enabled = false), clock))
        assertFalse(ScheduleEngine.isScheduleActive(weekdayHours().copy(dayWindows = emptyMap()), clock))
        assertFalse(
            ScheduleEngine.isScheduleActive(
                weekdayHours().copy(
                    dayWindows = mapOf(DayOfWeek.MONDAY to TimeWindow(12 * 60, 12 * 60)),
                ),
                clock,
            ),
        )
    }

    @Test
    fun overlappingSchedulesKeepSettingsListOrder() {
        val first = weekdayHours().copy(id = "a", name = "Morning")
        val second = weekdayHours().copy(
            id = "b",
            name = "Work",
            dayWindows = ScheduleEngine.uniformWindows(weekdayHours().daysOfWeek, 10 * 60, 18 * 60),
        )
        val clock = clockAt(2026, 12, 28, 11, 0)
        val active = ScheduleEngine.activeSchedules(listOf(first, second), clock)
        assertEquals(listOf("Morning", "Work"), active.map { it.name })

        val state = ScheduleEngine.evaluate(listOf(first, second), manualFocusOverride = false, clock)
        assertTrue(state.isFocusMode)
        assertEquals("Morning", state.activeLabel)
    }

    @Test
    fun manualOverrideForcesFocusAndUsesManualLabelWhenNoSchedule() {
        val clock = clockAt(2026, 12, 27, 12, 0)
        val state = ScheduleEngine.evaluate(emptyList(), manualFocusOverride = true, clock)
        assertTrue(state.isFocusMode)
        assertEquals(ScheduleEngine.MANUAL_FOCUS_LABEL, state.activeLabel)
    }

    @Test
    fun activeScheduleLabelWinsOverManualOverride() {
        val clock = clockAt(2026, 12, 28, 11, 0)
        val state = ScheduleEngine.evaluate(
            schedules = listOf(weekdayHours()),
            manualFocusOverride = true,
            clock = clock,
        )
        assertTrue(state.isFocusMode)
        assertEquals("Working Hours", state.activeLabel)
    }

    @Test
    fun focusModeIsOffOutsideWindowsWithoutOverride() {
        val clock = clockAt(2026, 12, 28, 20, 0)
        val state = ScheduleEngine.evaluate(listOf(weekdayHours()), manualFocusOverride = false, clock)
        assertFalse(state.isFocusMode)
        assertEquals(null, state.activeLabel)
    }

    @Test
    fun validationRejectsEmptyDaysAndEqualTimes() {
        val emptyDays = ScheduleEngine.validate(weekdayHours().copy(dayWindows = emptyMap()))
        assertTrue(emptyDays is ScheduleValidation.Invalid)

        val equal = ScheduleEngine.validate(
            weekdayHours().copy(dayWindows = mapOf(DayOfWeek.MONDAY to TimeWindow(600, 600))),
        )
        assertTrue(equal is ScheduleValidation.Invalid)
    }

    @Test
    fun currentSessionEndUsesLatestOverlappingWindow() {
        val morning = weekdayHours()
        val later = weekdayHours().copy(
            id = "late",
            dayWindows = ScheduleEngine.uniformWindows(weekdayHours().daysOfWeek, 10 * 60, 19 * 60),
        )
        val now = ZonedDateTime.of(LocalDateTime.of(2026, 12, 28, 11, 0), zone)
        val end = ScheduleEngine.currentSessionEnd(listOf(morning, later), now)
        assertEquals(
            ZonedDateTime.of(LocalDateTime.of(2026, 12, 28, 19, 0), zone).toInstant(),
            end,
        )
    }

    @Test
    fun currentSessionEndHandlesOvernightWindow() {
        val schedule = ScheduleEngine.newSchedule(
            id = "night",
            name = "Night",
            daysOfWeek = setOf(DayOfWeek.MONDAY),
            startMinutes = 22 * 60,
            endMinutes = 2 * 60,
        )
        val mondayNight = ZonedDateTime.of(LocalDateTime.of(2026, 12, 28, 23, 0), zone)
        assertEquals(
            ZonedDateTime.of(LocalDateTime.of(2026, 12, 29, 2, 0), zone).toInstant(),
            ScheduleEngine.currentSessionEnd(listOf(schedule), mondayNight),
        )
        val tuesdayMorning = ZonedDateTime.of(LocalDateTime.of(2026, 12, 29, 1, 0), zone)
        assertEquals(
            ZonedDateTime.of(LocalDateTime.of(2026, 12, 29, 2, 0), zone).toInstant(),
            ScheduleEngine.currentSessionEnd(listOf(schedule), tuesdayMorning),
        )
    }

    @Test
    fun suppressionTurnsFocusOffUntilSessionEndThenNextSessionResumes() {
        val schedule = weekdayHours()
        val mondayAfternoon = clockAt(2026, 12, 28, 14, 0)
        val end = ScheduleEngine.currentSessionEnd(
            listOf(schedule),
            ZonedDateTime.of(LocalDateTime.of(2026, 12, 28, 14, 0), zone),
        )!!
        val suppressed = ScheduleEngine.evaluate(
            schedules = listOf(schedule),
            manualFocusOverride = false,
            clock = mondayAfternoon,
            suppressedUntilEpochMillis = end.toEpochMilli(),
        )
        assertFalse(suppressed.isFocusMode)
        assertTrue(suppressed.suppressed)

        val mondayEvening = ScheduleEngine.evaluate(
            schedules = listOf(schedule),
            manualFocusOverride = false,
            clock = clockAt(2026, 12, 28, 17, 0),
            suppressedUntilEpochMillis = end.toEpochMilli(),
        )
        assertFalse(mondayEvening.isFocusMode)

        val tuesdayMorning = ScheduleEngine.evaluate(
            schedules = listOf(schedule),
            manualFocusOverride = false,
            clock = clockAt(2026, 12, 29, 9, 0),
            suppressedUntilEpochMillis = end.toEpochMilli(),
        )
        assertTrue(tuesdayMorning.isFocusMode)
        assertFalse(tuesdayMorning.suppressed)
    }

    @Test
    fun manualFocusOverrideIgnoresAndOutranksSuppression() {
        val end = ZonedDateTime.of(LocalDateTime.of(2026, 12, 28, 18, 0), zone).toInstant()
        val state = ScheduleEngine.evaluate(
            schedules = listOf(weekdayHours()),
            manualFocusOverride = true,
            clock = clockAt(2026, 12, 28, 14, 0),
            suppressedUntilEpochMillis = end.toEpochMilli(),
        )
        assertTrue(state.isFocusMode)
        assertFalse(state.suppressed)
    }

    @Test
    fun currentSessionEndIsNullWhenOnlyManualFocusIsActive() {
        val now = ZonedDateTime.of(LocalDateTime.of(2026, 12, 27, 12, 0), zone)
        assertEquals(null, ScheduleEngine.currentSessionEnd(listOf(weekdayHours()), now))
        val state = ScheduleEngine.evaluate(
            schedules = listOf(weekdayHours()),
            manualFocusOverride = true,
            clock = clockAt(2026, 12, 27, 12, 0),
        )
        assertTrue(state.isFocusMode)
        assertEquals(null, state.sessionEnd)
    }

    @Test
    fun blankNameSavesAsFocus() {
        val result = ScheduleEngine.validate(weekdayHours().copy(name = "   "))
        assertTrue(result is ScheduleValidation.Valid)
        assertEquals("Focus", (result as ScheduleValidation.Valid).schedule.name)
    }

    private fun weekdayHours() = ScheduleEngine.newSchedule(
        id = "work",
        name = "Working Hours",
        daysOfWeek = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        ),
        startMinutes = 9 * 60,
        endMinutes = 18 * 60,
    )

    private fun overnight() = ScheduleEngine.newSchedule(
        id = "night",
        name = "Night",
        daysOfWeek = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY,
        ),
        startMinutes = 22 * 60,
        endMinutes = 7 * 60,
    )

    private fun clockAt(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Clock {
        val instant = ZonedDateTime.of(LocalDateTime.of(year, month, day, hour, minute), zone).toInstant()
        return Clock.fixed(instant, zone)
    }
}
