package com.blankscreen.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.blankscreen.handoff.HandoffCache
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "blank_screen_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
    private val handoffCache: HandoffCache? = null,
) {
    constructor(context: Context) : this(
        context.applicationContext.launcherDataStore,
        HandoffCache.get(context),
    )

    val settings: Flow<LauncherSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs -> prefs.toSettings() }

    suspend fun setManualFocusOverride(enabled: Boolean) {
        editAndMirror { prefs ->
            prefs[MANUAL_FOCUS] = enabled
            if (enabled) {
                prefs.remove(SUPPRESSED_UNTIL)
            }
        }
    }

    suspend fun suppressFocusUntil(epochMillis: Long?) {
        editAndMirror { prefs ->
            prefs[MANUAL_FOCUS] = false
            if (epochMillis == null) {
                prefs.remove(SUPPRESSED_UNTIL)
            } else {
                prefs[SUPPRESSED_UNTIL] = epochMillis
            }
        }
    }

    suspend fun clearFocusSuppression() {
        editAndMirror { it.remove(SUPPRESSED_UNTIL) }
    }

    suspend fun setHasPromptedNotifications(prompted: Boolean) {
        editAndMirror { it[HAS_PROMPTED_NOTIFICATIONS] = prompted }
    }

    suspend fun claimNotificationsPrompt(): Boolean {
        var claimed = false
        editAndMirror { prefs ->
            if (prefs[HAS_PROMPTED_NOTIFICATIONS] != true) {
                prefs[HAS_PROMPTED_NOTIFICATIONS] = true
                claimed = true
            }
        }
        return claimed
    }

    suspend fun setHideFavoritesInFocusMode(hide: Boolean) {
        editAndMirror { it[HIDE_FAVORITES] = hide }
    }

    suspend fun setHasPromptedDefaultHome(prompted: Boolean) {
        editAndMirror { it[HAS_PROMPTED_DEFAULT_HOME] = prompted }
    }

    suspend fun claimDefaultHomePrompt(): Boolean {
        var claimed = false
        editAndMirror { prefs ->
            if (prefs[HAS_PROMPTED_DEFAULT_HOME] != true) {
                prefs[HAS_PROMPTED_DEFAULT_HOME] = true
                claimed = true
            }
        }
        return claimed
    }

    suspend fun setFallbackLauncherComponent(componentName: String?) {
        editAndMirror { prefs ->
            val cleaned = componentName?.trim().orEmpty()
            if (cleaned.isEmpty()) {
                prefs.remove(FALLBACK_LAUNCHER_COMPONENT)
            } else {
                prefs[FALLBACK_LAUNCHER_COMPONENT] = cleaned
            }
        }
    }

    suspend fun updateFavorites(transform: (List<String>) -> List<String>) {
        editAndMirror { prefs ->
            val current = SettingsJson.decodeFavorites(prefs[FAVORITES_JSON])
            prefs[FAVORITES_JSON] = SettingsJson.encodeFavorites(
                transform(current).map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            )
        }
    }

    suspend fun updateSchedules(transform: (List<FocusSchedule>) -> List<FocusSchedule>) {
        editAndMirror { prefs ->
            val current = SettingsJson.decodeSchedules(prefs[SCHEDULES_JSON])
            prefs[SCHEDULES_JSON] = SettingsJson.encodeSchedules(transform(current))
            prefs.remove(SUPPRESSED_UNTIL)
        }
    }

    private suspend fun editAndMirror(block: (MutablePreferences) -> Unit) {
        var mirrored: LauncherSettings? = null
        dataStore.edit { prefs ->
            block(prefs)
            mirrored = prefs.toSettings()
        }
        mirrored?.let { handoffCache?.write(it) }
    }

    companion object {
        val SCHEDULES_JSON = stringPreferencesKey("schedules_json")
        val FAVORITES_JSON = stringPreferencesKey("favorites_json")
        val MANUAL_FOCUS = booleanPreferencesKey("manual_focus_override")
        val MIN_SEARCH_CHARS = intPreferencesKey("min_search_chars_in_focus")
        val HIDE_FAVORITES = booleanPreferencesKey("hide_favorites_in_focus_mode")
        val HAS_PROMPTED_DEFAULT_HOME = booleanPreferencesKey("has_prompted_default_home")
        val FALLBACK_LAUNCHER_COMPONENT = stringPreferencesKey("fallback_launcher_component")
        val SUPPRESSED_UNTIL = longPreferencesKey("suppressed_until_epoch_millis")
        val HAS_PROMPTED_NOTIFICATIONS = booleanPreferencesKey("has_prompted_notifications")

        fun Preferences.toSettings(): LauncherSettings = LauncherSettings(
            schedules = SettingsJson.decodeSchedules(this[SCHEDULES_JSON]),
            manualFocusOverride = this[MANUAL_FOCUS] ?: false,
            favoriteComponents = SettingsJson.decodeFavorites(this[FAVORITES_JSON]),
            hideFavoritesInFocusMode = this[HIDE_FAVORITES] ?: false,
            hasPromptedDefaultHome = this[HAS_PROMPTED_DEFAULT_HOME] ?: false,
            fallbackLauncherComponent = this[FALLBACK_LAUNCHER_COMPONENT]?.trim()?.ifEmpty { null },
            suppressedUntilEpochMillis = this[SUPPRESSED_UNTIL],
            hasPromptedNotifications = this[HAS_PROMPTED_NOTIFICATIONS] ?: false,
        )
    }
}
