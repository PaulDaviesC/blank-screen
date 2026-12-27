package com.blankscreen.domain

import com.blankscreen.data.FocusSchedule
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
        // 2026-12-27 is a Sunday
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 27, 12, 0)))
    }

    @Test
    fun overnightLateNightMatchesToday() {
        val schedule = overnight()
        // Monday 22:00 starts the Monday overnight window
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 22, 0)))
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 23, 30)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 21, 59)))
    }

    @Test
    fun overnightEarlyMorningUsesPreviousDay() {
        val schedule = overnight()
        // Tuesday 06:30 is carryover from Monday
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 29, 6, 30)))
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 29, 0, 0)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 29, 7, 0)))
    }

    @Test
    fun sundayNightCarriesIntoMondayMorning() {
        val schedule = overnight().copy(
            daysOfWeek = setOf(DayOfWeek.SUNDAY),
        )
        // 2026-12-27 is Sunday; 2026-12-28 is Monday
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 27, 22, 0)))
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 6, 30)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 7, 0)))
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 22, 0)))
    }

    @Test
    fun overnightDoesNotCarryOverWhenPreviousDayIsNotSelected() {
        val schedule = overnight().copy(daysOfWeek = setOf(DayOfWeek.MONDAY))
        // Tuesday morning would require Monday, which is selected — still active
        assertTrue(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 29, 6, 0)))
        // Monday morning would require Sunday, which is not selected
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 28, 6, 0)))
        // Sunday night is not selected
        assertFalse(ScheduleEngine.isScheduleActive(schedule, clockAt(2026, 12, 27, 23, 0)))
    }

    @Test
    fun disabledEmptyDaysAndEqualTimesAreInactive() {
        val clock = clockAt(2026, 12, 28, 12, 0)
        assertFalse(ScheduleEngine.isScheduleActive(weekdayHours().copy(enabled = false), clock))
        assertFalse(ScheduleEngine.isScheduleActive(weekdayHours().copy(daysOfWeek = emptySet()), clock))
        assertFalse(
            ScheduleEngine.isScheduleActive(
                weekdayHours().copy(startMinutes = 12 * 60, endMinutes = 12 * 60),
                clock,
            ),
        )
    }

    @Test
    fun overlappingSchedulesKeepSettingsListOrder() {
        val first = weekdayHours().copy(id = "a", name = "Morning")
        val second = weekdayHours().copy(id = "b", name = "Work", startMinutes = 10 * 60)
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
        val emptyDays = ScheduleEngine.validate(weekdayHours().copy(daysOfWeek = emptySet()))
        assertTrue(emptyDays is ScheduleValidation.Invalid)

        val equal = ScheduleEngine.validate(weekdayHours().copy(startMinutes = 600, endMinutes = 600))
        assertTrue(equal is ScheduleValidation.Invalid)
    }

    @Test
    fun blankNameSavesAsFocus() {
        val result = ScheduleEngine.validate(weekdayHours().copy(name = "   "))
        assertTrue(result is ScheduleValidation.Valid)
        assertEquals("Focus", (result as ScheduleValidation.Valid).schedule.name)
    }

    private fun weekdayHours() = FocusSchedule(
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
        enabled = true,
    )

    private fun overnight() = FocusSchedule(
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
        enabled = true,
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
