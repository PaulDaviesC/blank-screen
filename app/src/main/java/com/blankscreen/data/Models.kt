package com.blankscreen.data

import java.time.DayOfWeek
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

data class AppEntry(
    val componentName: String,
    val packageName: String,
    val label: String,
)

object DayOfWeekSerializer : KSerializer<DayOfWeek> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("DayOfWeek", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: DayOfWeek) {
        encoder.encodeString(value.name)
    }

    override fun deserialize(decoder: Decoder): DayOfWeek =
        DayOfWeek.valueOf(decoder.decodeString())
}

@Serializable
data class TimeWindow(
    val startMinutes: Int,
    val endMinutes: Int,
)

@Serializable
data class FocusSchedule(
    val id: String,
    val name: String,
    val dayWindows: Map<@Serializable(with = DayOfWeekSerializer::class) DayOfWeek, TimeWindow> = emptyMap(),
    val enabled: Boolean = true,
) {
    val daysOfWeek: Set<DayOfWeek> get() = dayWindows.keys
}

data class LauncherSettings(
    val schedules: List<FocusSchedule> = emptyList(),
    val manualFocusOverride: Boolean = false,
    val favoriteComponents: List<String> = emptyList(),
    val hideFavoritesInFocusMode: Boolean = false,
    val hasPromptedDefaultHome: Boolean = false,
    val fallbackLauncherComponent: String? = null,
    val suppressedUntilEpochMillis: Long? = null,
    val hasPromptedNotifications: Boolean = false,
) {
    companion object {
        const val DEFAULT_MIN_SEARCH_CHARS = 2
    }
}
