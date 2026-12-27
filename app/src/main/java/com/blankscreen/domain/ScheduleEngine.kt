package com.blankscreen.domain

import com.blankscreen.data.FocusSchedule
import java.time.Clock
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

    fun isScheduleActive(schedule: FocusSchedule, clock: Clock): Boolean {
        if (!schedule.enabled) return false
        if (schedule.daysOfWeek.isEmpty()) return false
        if (schedule.startMinutes == schedule.endMinutes) return false
        if (schedule.startMinutes !in 0..1439 || schedule.endMinutes !in 0..1439) return false

        val now = ZonedDateTime.now(clock)
        val nowMinutes = now.hour * 60 + now.minute
        val today = now.dayOfWeek
        val yesterday = today.minus(1)

        return if (schedule.endMinutes > schedule.startMinutes) {
            today in schedule.daysOfWeek &&
                nowMinutes >= schedule.startMinutes &&
                nowMinutes < schedule.endMinutes
        } else {
            val lateNight =
                today in schedule.daysOfWeek && nowMinutes >= schedule.startMinutes
            val earlyMorning =
                yesterday in schedule.daysOfWeek && nowMinutes < schedule.endMinutes
            lateNight || earlyMorning
        }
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
        if (schedule.daysOfWeek.isEmpty()) {
            return ScheduleValidation.Invalid("Select at least one day")
        }
        if (schedule.startMinutes == schedule.endMinutes) {
            return ScheduleValidation.Invalid("Start and end times must differ")
        }
        if (schedule.startMinutes !in 0..1439 || schedule.endMinutes !in 0..1439) {
            return ScheduleValidation.Invalid("Times must fall within a single day")
        }
        val name = schedule.name.trim().ifBlank { DEFAULT_SCHEDULE_NAME }
        return ScheduleValidation.Valid(schedule.copy(name = name))
    }

    fun newSchedule(
        name: String = DEFAULT_SCHEDULE_NAME,
        daysOfWeek: Set<java.time.DayOfWeek> = java.time.DayOfWeek.entries.toSet(),
        startMinutes: Int = 9 * 60,
        endMinutes: Int = 18 * 60,
        enabled: Boolean = true,
        id: String = UUID.randomUUID().toString(),
    ): FocusSchedule = FocusSchedule(
        id = id,
        name = name,
        daysOfWeek = daysOfWeek,
        startMinutes = startMinutes,
        endMinutes = endMinutes,
        enabled = enabled,
    )
}
