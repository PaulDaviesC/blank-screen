package com.blankscreen.data

import com.blankscreen.domain.ScheduleEngine
import com.blankscreen.domain.ScheduleValidation
import java.time.DayOfWeek
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Serializable
private data class FocusScheduleDto(
    val id: String,
    val name: String,
    val enabled: Boolean = true,
    val dayWindows: Map<@Serializable(with = DayOfWeekSerializer::class) DayOfWeek, TimeWindow> = emptyMap(),
    val daysOfWeek: Set<@Serializable(with = DayOfWeekSerializer::class) DayOfWeek> = emptySet(),
    val startMinutes: Int? = null,
    val endMinutes: Int? = null,
)

object SettingsJson {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeSchedules(schedules: List<FocusSchedule>): String =
        json.encodeToString(ListSerializer(FocusSchedule.serializer()), schedules)

    fun decodeSchedules(raw: String?): List<FocusSchedule> =
        decodeSchedulesOrNull(raw) ?: emptyList()

    fun decodeSchedulesOrNull(raw: String?): List<FocusSchedule>? {
        if (raw.isNullOrBlank()) return emptyList()
        val decoded = try {
            json.decodeFromString(ListSerializer(FocusScheduleDto.serializer()), raw)
        } catch (_: Exception) {
            return null
        }
        val seenIds = mutableSetOf<String>()
        return decoded.mapNotNull { dto ->
            if (dto.id.isBlank() || !seenIds.add(dto.id)) {
                return@mapNotNull null
            }
            val migrated = migrate(dto) ?: return@mapNotNull null
            when (val result = ScheduleEngine.validate(migrated)) {
                is ScheduleValidation.Valid -> result.schedule
                is ScheduleValidation.Invalid -> null
            }
        }
    }

    fun encodeFavorites(favorites: List<String>): String =
        json.encodeToString(ListSerializer(String.serializer()), favorites)

    fun decodeFavorites(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val decoded = try {
            json.decodeFromString(ListSerializer(String.serializer()), raw)
        } catch (_: Exception) {
            return emptyList()
        }
        return decoded.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    private fun migrate(dto: FocusScheduleDto): FocusSchedule? {
        val windows = when {
            dto.dayWindows.isNotEmpty() -> dto.dayWindows
            dto.daysOfWeek.isNotEmpty() && dto.startMinutes != null && dto.endMinutes != null ->
                ScheduleEngine.uniformWindows(dto.daysOfWeek, dto.startMinutes, dto.endMinutes)
            else -> return null
        }
        return FocusSchedule(
            id = dto.id,
            name = dto.name,
            dayWindows = windows,
            enabled = dto.enabled,
        )
    }
}
