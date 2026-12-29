package com.blankscreen.handoff

import com.blankscreen.data.FocusSchedule
import com.blankscreen.data.LauncherSettings
import com.blankscreen.data.SettingsJson

data class HandoffSnapshot(
    val resolved: Boolean,
    val schedules: List<FocusSchedule> = emptyList(),
    val manualFocusOverride: Boolean = false,
    val suppressedUntilEpochMillis: Long? = null,
    val fallbackLauncherComponent: String? = null,
    val resolvedFallbackComponent: String? = null,
    val fallbackAvailable: Boolean = true,
    val hasPromptedDefaultHome: Boolean = false,
) {
    fun toLauncherSettings(): LauncherSettings = LauncherSettings(
        schedules = schedules,
        manualFocusOverride = manualFocusOverride,
        hasPromptedDefaultHome = hasPromptedDefaultHome,
        fallbackLauncherComponent = fallbackLauncherComponent,
        suppressedUntilEpochMillis = suppressedUntilEpochMillis,
    )

    companion object {
        val UNRESOLVED = HandoffSnapshot(resolved = false)

        fun fromSettings(
            settings: LauncherSettings,
            previous: HandoffSnapshot? = null,
        ): HandoffSnapshot {
            val fallback = settings.fallbackLauncherComponent?.trim()?.ifEmpty { null }
            val previousFallback = previous?.fallbackLauncherComponent
            val sameFallback = fallback != null && fallback == previousFallback
            val resolvedFallback = when {
                fallback == null -> null
                sameFallback && !previous?.resolvedFallbackComponent.isNullOrBlank() ->
                    previous?.resolvedFallbackComponent
                else -> fallback
            }
            val available = when {
                fallback == null -> true
                sameFallback -> previous?.fallbackAvailable ?: true
                else -> true
            }
            return HandoffSnapshot(
                resolved = true,
                schedules = settings.schedules,
                manualFocusOverride = settings.manualFocusOverride,
                suppressedUntilEpochMillis = settings.suppressedUntilEpochMillis,
                fallbackLauncherComponent = fallback,
                resolvedFallbackComponent = resolvedFallback,
                fallbackAvailable = available,
                hasPromptedDefaultHome = settings.hasPromptedDefaultHome,
            )
        }
    }
}

object HandoffSnapshotCodec {
    const val KEY_RESOLVED = "resolved"
    const val KEY_SCHEDULES_JSON = "schedules_json"
    const val KEY_MANUAL_FOCUS = "manual_focus_override"
    const val KEY_SUPPRESSED_UNTIL = "suppressed_until_epoch_millis"
    const val KEY_FALLBACK = "fallback_launcher_component"
    const val KEY_RESOLVED_FALLBACK = "resolved_fallback_component"
    const val KEY_FALLBACK_AVAILABLE = "fallback_available"
    const val KEY_HAS_PROMPTED_DEFAULT_HOME = "has_prompted_default_home"

    fun encode(snapshot: HandoffSnapshot): Map<String, String> {
        val values = linkedMapOf(
            KEY_RESOLVED to snapshot.resolved.toString(),
            KEY_SCHEDULES_JSON to SettingsJson.encodeSchedules(snapshot.schedules),
            KEY_MANUAL_FOCUS to snapshot.manualFocusOverride.toString(),
            KEY_FALLBACK_AVAILABLE to snapshot.fallbackAvailable.toString(),
            KEY_HAS_PROMPTED_DEFAULT_HOME to snapshot.hasPromptedDefaultHome.toString(),
        )
        snapshot.suppressedUntilEpochMillis?.let { values[KEY_SUPPRESSED_UNTIL] = it.toString() }
        snapshot.fallbackLauncherComponent?.let { values[KEY_FALLBACK] = it }
        snapshot.resolvedFallbackComponent?.let { values[KEY_RESOLVED_FALLBACK] = it }
        return values
    }

    fun decode(values: Map<String, String>): HandoffSnapshot? {
        if (values[KEY_RESOLVED] != "true") return null
        val schedules = SettingsJson.decodeSchedulesOrNull(values[KEY_SCHEDULES_JSON]) ?: return null
        val suppressed = values[KEY_SUPPRESSED_UNTIL]?.toLongOrNull()
        val fallback = values[KEY_FALLBACK]?.trim()?.ifEmpty { null }
        val resolvedFallback = values[KEY_RESOLVED_FALLBACK]?.trim()?.ifEmpty { null } ?: fallback
        return HandoffSnapshot(
            resolved = true,
            schedules = schedules,
            manualFocusOverride = values[KEY_MANUAL_FOCUS] == "true",
            suppressedUntilEpochMillis = suppressed,
            fallbackLauncherComponent = fallback,
            resolvedFallbackComponent = resolvedFallback,
            fallbackAvailable = values[KEY_FALLBACK_AVAILABLE] != "false",
            hasPromptedDefaultHome = values[KEY_HAS_PROMPTED_DEFAULT_HOME] == "true",
        )
    }
}
