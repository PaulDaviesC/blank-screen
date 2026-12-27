package com.blankscreen.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "blank_screen_settings",
)

class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.launcherDataStore)

    val settings: Flow<LauncherSettings> = dataStore.data.map { prefs ->
        LauncherSettings(
            schedules = SettingsJson.decodeSchedules(prefs[SCHEDULES_JSON]),
            manualFocusOverride = prefs[MANUAL_FOCUS] ?: false,
            minSearchCharsInFocus = LauncherSettings.clampMinSearchChars(
                prefs[MIN_SEARCH_CHARS] ?: LauncherSettings.DEFAULT_MIN_SEARCH_CHARS,
            ),
            favoriteComponents = SettingsJson.decodeFavorites(prefs[FAVORITES_JSON]),
            hideFavoritesInFocusMode = prefs[HIDE_FAVORITES] ?: false,
        )
    }

    suspend fun setManualFocusOverride(enabled: Boolean) {
        dataStore.edit { it[MANUAL_FOCUS] = enabled }
    }

    suspend fun setMinSearchCharsInFocus(value: Int) {
        dataStore.edit {
            it[MIN_SEARCH_CHARS] = LauncherSettings.clampMinSearchChars(value)
        }
    }

    suspend fun setHideFavoritesInFocusMode(hide: Boolean) {
        dataStore.edit { it[HIDE_FAVORITES] = hide }
    }

    suspend fun setSchedules(schedules: List<FocusSchedule>) {
        dataStore.edit { it[SCHEDULES_JSON] = SettingsJson.encodeSchedules(schedules) }
    }

    suspend fun setFavorites(favorites: List<String>) {
        dataStore.edit { it[FAVORITES_JSON] = SettingsJson.encodeFavorites(favorites) }
    }

    companion object {
        val SCHEDULES_JSON = stringPreferencesKey("schedules_json")
        val FAVORITES_JSON = stringPreferencesKey("favorites_json")
        val MANUAL_FOCUS = booleanPreferencesKey("manual_focus_override")
        val MIN_SEARCH_CHARS = intPreferencesKey("min_search_chars_in_focus")
        val HIDE_FAVORITES = booleanPreferencesKey("hide_favorites_in_focus_mode")
    }
}
