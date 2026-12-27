package com.blankscreen.data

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
        return try {
            json.decodeFromString(ListSerializer(FocusSchedule.serializer()), raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encodeFavorites(favorites: List<String>): String =
        json.encodeToString(ListSerializer(String.serializer()), favorites)

    fun decodeFavorites(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString(ListSerializer(String.serializer()), raw)
        } catch (_: Exception) {
            emptyList()
        }
    }
}
