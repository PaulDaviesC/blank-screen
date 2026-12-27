package com.blankscreen.data

import com.blankscreen.domain.ScheduleEngine
import com.blankscreen.domain.ScheduleValidation
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

object SettingsJson {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeSchedules(schedules: List<FocusSchedule>): String =
        json.encodeToString(ListSerializer(FocusSchedule.serializer()), schedules)

    fun decodeSchedules(raw: String?): List<FocusSchedule> {
        if (raw.isNullOrBlank()) return emptyList()
        val decoded = try {
            json.decodeFromString(ListSerializer(FocusSchedule.serializer()), raw)
        } catch (_: Exception) {
            return emptyList()
        }
        val seenIds = mutableSetOf<String>()
        return decoded.mapNotNull { schedule ->
            if (schedule.id.isBlank() || !seenIds.add(schedule.id)) {
                return@mapNotNull null
            }
            when (val result = ScheduleEngine.validate(schedule)) {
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
}
