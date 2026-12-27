package com.blankscreen.domain

import com.blankscreen.data.FocusSchedule
import com.blankscreen.data.TimeWindow
import java.time.Clock
import java.time.DayOfWeek
import java.time.ZonedDateTime
import java.util.UUID

data class FocusState(
    val isFocusMode: Boolean,
    val activeSchedules: List<FocusSchedule>,
    val activeLabel: String?,
)

sealed class ScheduleValidation {
    data class Valid(val schedule: FocusSchedule) : ScheduleValidation()
    data class Invalid(val message: String) : ScheduleValidation()
}

object ScheduleEngine {
    const val DEFAULT_SCHEDULE_NAME = "Focus"
    const val MANUAL_FOCUS_LABEL = "Manual Focus"

    fun nowMinutes(clock: Clock): Int {
        val now = ZonedDateTime.now(clock)
        return now.hour * 60 + now.minute
    }

    fun isWindowActive(window: TimeWindow, nowMinutes: Int, sameDay: Boolean): Boolean {
        if (!isValidWindow(window)) return false
        return if (window.endMinutes > window.startMinutes) {
            sameDay && nowMinutes >= window.startMinutes && nowMinutes < window.endMinutes
        } else if (sameDay) {
            nowMinutes >= window.startMinutes
        } else {
            nowMinutes < window.endMinutes
        }
    }

    fun isScheduleActive(schedule: FocusSchedule, clock: Clock): Boolean {
        if (!schedule.enabled) return false
        if (schedule.dayWindows.isEmpty()) return false

        val now = ZonedDateTime.now(clock)
        val nowMinutes = now.hour * 60 + now.minute
        val today = now.dayOfWeek
        val yesterday = today.minus(1)

        val todayWindow = schedule.dayWindows[today]
        if (todayWindow != null && isWindowActive(todayWindow, nowMinutes, sameDay = true)) {
            return true
        }
        val yesterdayWindow = schedule.dayWindows[yesterday]
        return yesterdayWindow != null &&
            yesterdayWindow.startMinutes > yesterdayWindow.endMinutes &&
            isWindowActive(yesterdayWindow, nowMinutes, sameDay = false)
    }

    fun activeSchedules(schedules: List<FocusSchedule>, clock: Clock): List<FocusSchedule> =
        schedules.filter { isScheduleActive(it, clock) }

    fun evaluate(
        schedules: List<FocusSchedule>,
        manualFocusOverride: Boolean,
        clock: Clock,
    ): FocusState {
        val active = activeSchedules(schedules, clock)
        val isFocusMode = manualFocusOverride || active.isNotEmpty()
        val activeLabel = when {
            active.isNotEmpty() -> active.first().name
            manualFocusOverride -> MANUAL_FOCUS_LABEL
            else -> null
        }
        return FocusState(
            isFocusMode = isFocusMode,
            activeSchedules = active,
            activeLabel = activeLabel,
        )
    }

    fun validate(schedule: FocusSchedule): ScheduleValidation {
        if (schedule.dayWindows.isEmpty()) {
            return ScheduleValidation.Invalid("Select at least one day")
        }
        schedule.dayWindows.values.forEach { window ->
            if (!isValidWindow(window)) {
                return ScheduleValidation.Invalid("Each enabled day needs different start and end times")
            }
        }
        val name = schedule.name.trim().ifBlank { DEFAULT_SCHEDULE_NAME }
        return ScheduleValidation.Valid(schedule.copy(name = name))
    }

    fun uniformWindows(
        days: Set<DayOfWeek>,
        startMinutes: Int,
        endMinutes: Int,
    ): Map<DayOfWeek, TimeWindow> = days.associateWith { TimeWindow(startMinutes, endMinutes) }

    fun newSchedule(
        name: String = DEFAULT_SCHEDULE_NAME,
        daysOfWeek: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
        startMinutes: Int = 9 * 60,
        endMinutes: Int = 18 * 60,
        enabled: Boolean = true,
        id: String = UUID.randomUUID().toString(),
        dayWindows: Map<DayOfWeek, TimeWindow> = uniformWindows(daysOfWeek, startMinutes, endMinutes),
    ): FocusSchedule = FocusSchedule(
        id = id,
        name = name,
        dayWindows = dayWindows,
        enabled = enabled,
    )

    private fun isValidWindow(window: TimeWindow): Boolean =
        window.startMinutes != window.endMinutes &&
            window.startMinutes in 0..1439 &&
            window.endMinutes in 0..1439
}
