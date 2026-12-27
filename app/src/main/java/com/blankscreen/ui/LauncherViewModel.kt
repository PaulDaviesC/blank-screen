package com.blankscreen.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blankscreen.data.AppEntry
import com.blankscreen.data.AppRepository
import com.blankscreen.data.FocusSchedule
import com.blankscreen.data.LauncherSettings
import com.blankscreen.data.SettingsRepository
import com.blankscreen.domain.ScheduleEngine
import com.blankscreen.domain.ScheduleValidation
import com.blankscreen.domain.SearchFilter
import java.time.Clock
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LauncherScreen {
    Home,
    AppList,
    FocusSearch,
    Settings,
    ScheduleEditor,
}

data class LauncherUiState(
    val screen: LauncherScreen = LauncherScreen.Home,
    val apps: List<AppEntry> = emptyList(),
    val settings: LauncherSettings = LauncherSettings(),
    val favorites: List<AppEntry> = emptyList(),
    val query: String = "",
    val visibleApps: List<AppEntry> = emptyList(),
    val isFocusMode: Boolean = false,
    val activeLabel: String? = null,
    val now: ZonedDateTime = ZonedDateTime.now(),
    val editorSchedule: FocusSchedule? = null,
    val editorError: String? = null,
    val imeDismissNonce: Int = 0,
)

class LauncherViewModel @JvmOverloads constructor(
    application: Application,
    private val clock: Clock = Clock.systemDefaultZone(),
) : AndroidViewModel(application) {

    private val appRepository = AppRepository(application, viewModelScope)
    private val settingsRepository = SettingsRepository(application)

    private val screen = MutableStateFlow(LauncherScreen.Home)
    private val query = MutableStateFlow("")
    private val now = MutableStateFlow(ZonedDateTime.now(clock))
    private val editorSchedule = MutableStateFlow<FocusSchedule?>(null)
    private val editorError = MutableStateFlow<String?>(null)
    private val imeDismissNonce = MutableStateFlow(0)

    val uiState: StateFlow<LauncherUiState> = combine(
        combine(screen, query, now, editorSchedule, editorError) { currentScreen, currentQuery, currentNow, editor, error ->
            Quint(currentScreen, currentQuery, currentNow, editor, error)
        },
        combine(appRepository.apps, appRepository.loaded, settingsRepository.settings, imeDismissNonce) { apps, loaded, settings, nonce ->
            Quad(apps, loaded, settings, nonce)
        },
    ) { nav, data ->
        val focus = ScheduleEngine.evaluate(
            schedules = data.settings.schedules,
            manualFocusOverride = data.settings.manualFocusOverride,
            clock = clock,
        )
        val favorites = resolveFavorites(data.apps, data.settings.favoriteComponents)
        val visibleApps = when {
            focus.isFocusMode -> SearchFilter.filterFocusMode(
                apps = data.apps,
                query = nav.query,
                minSearchCharsInFocus = data.settings.minSearchCharsInFocus,
            )
            else -> SearchFilter.filterNormalMode(data.apps, nav.query)
        }
        val resolvedScreen = resolveScreen(nav.screen, focus.isFocusMode)
        LauncherUiState(
            screen = resolvedScreen,
            apps = data.apps,
            settings = data.settings,
            favorites = favorites,
            query = nav.query,
            visibleApps = visibleApps,
            isFocusMode = focus.isFocusMode,
            activeLabel = focus.activeLabel,
            now = nav.now,
            editorSchedule = nav.editor,
            editorError = nav.error,
            imeDismissNonce = data.nonce,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LauncherUiState(now = ZonedDateTime.now(clock)),
    )

    init {
        appRepository.start()
        viewModelScope.launch {
            combine(appRepository.apps, appRepository.loadSucceeded, settingsRepository.settings) { apps, succeeded, settings ->
                Triple(apps, succeeded, settings.favoriteComponents)
            }.collect { (apps, succeeded, favorites) ->
                if (!succeeded) return@collect
                val installed = apps.map { it.componentName }.toSet()
                val pruned = favorites.filter { it in installed }
                if (pruned != favorites) {
                    settingsRepository.setFavorites(pruned)
                }
            }
        }
    }

    fun onResume() {
        refreshTime()
        appRepository.refresh()
    }

    fun onTimeTick() {
        refreshTime()
    }

    fun resetToHome() {
        screen.value = LauncherScreen.Home
        editorSchedule.value = null
        editorError.value = null
        clearSearchAndHideIme()
    }

    fun clearSearchAndHideIme() {
        query.value = ""
        imeDismissNonce.value = imeDismissNonce.value + 1
    }

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun openAppListOrSearch() {
        val focus = currentFocusMode()
        screen.value = if (focus) LauncherScreen.FocusSearch else LauncherScreen.AppList
        if (!focus) {
            query.value = ""
        }
    }

    fun openSettings() {
        screen.value = LauncherScreen.Settings
        editorSchedule.value = null
        editorError.value = null
        clearSearchAndHideIme()
    }

    fun onBack(): Boolean {
        return when (screen.value) {
            LauncherScreen.Home -> true
            LauncherScreen.ScheduleEditor -> {
                screen.value = LauncherScreen.Settings
                editorSchedule.value = null
                editorError.value = null
                true
            }
            LauncherScreen.AppList,
            LauncherScreen.FocusSearch,
            LauncherScreen.Settings,
            -> {
                resetToHome()
                true
            }
        }
    }

    fun launchApp(entry: AppEntry) {
        appRepository.launch(entry.componentName)
        resetToHome()
    }

    fun toggleFavorite(componentName: String) {
        viewModelScope.launch {
            val current = uiState.value.settings.favoriteComponents.toMutableList()
            if (componentName in current) {
                current.remove(componentName)
            } else {
                current.add(componentName)
            }
            settingsRepository.setFavorites(current)
        }
    }

    fun unpinFavorite(componentName: String) {
        viewModelScope.launch {
            val current = uiState.value.settings.favoriteComponents.filterNot { it == componentName }
            settingsRepository.setFavorites(current)
        }
    }

    fun moveFavorite(componentName: String, delta: Int) {
        viewModelScope.launch {
            val current = uiState.value.settings.favoriteComponents.toMutableList()
            val index = current.indexOf(componentName)
            if (index < 0) return@launch
            val target = (index + delta).coerceIn(0, current.lastIndex)
            if (target == index) return@launch
            current.removeAt(index)
            current.add(target, componentName)
            settingsRepository.setFavorites(current)
        }
    }

    fun setManualFocusOverride(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setManualFocusOverride(enabled) }
    }

    fun setMinSearchCharsInFocus(value: Int) {
        viewModelScope.launch { settingsRepository.setMinSearchCharsInFocus(value) }
    }

    fun setHideFavoritesInFocusMode(hide: Boolean) {
        viewModelScope.launch { settingsRepository.setHideFavoritesInFocusMode(hide) }
    }

    fun toggleSchedule(id: String) {
        viewModelScope.launch {
            val updated = uiState.value.settings.schedules.map { schedule ->
                if (schedule.id == id) schedule.copy(enabled = !schedule.enabled) else schedule
            }
            settingsRepository.setSchedules(updated)
        }
    }

    fun deleteSchedule(id: String) {
        viewModelScope.launch {
            val updated = uiState.value.settings.schedules.filterNot { it.id == id }
            settingsRepository.setSchedules(updated)
        }
    }

    fun startAddSchedule() {
        editorSchedule.value = ScheduleEngine.newSchedule()
        editorError.value = null
        screen.value = LauncherScreen.ScheduleEditor
    }

    fun startEditSchedule(schedule: FocusSchedule) {
        editorSchedule.value = schedule
        editorError.value = null
        screen.value = LauncherScreen.ScheduleEditor
    }

    fun updateEditor(schedule: FocusSchedule) {
        editorSchedule.value = schedule
        editorError.value = null
    }

    fun saveEditor() {
        val draft = editorSchedule.value ?: return
        when (val result = ScheduleEngine.validate(draft)) {
            is ScheduleValidation.Invalid -> editorError.value = result.message
            is ScheduleValidation.Valid -> {
                viewModelScope.launch {
                    val current = uiState.value.settings.schedules
                    val exists = current.any { it.id == result.schedule.id }
                    val updated = if (exists) {
                        current.map { if (it.id == result.schedule.id) result.schedule else it }
                    } else {
                        current + result.schedule
                    }
                    settingsRepository.setSchedules(updated)
                    editorSchedule.value = null
                    editorError.value = null
                    screen.value = LauncherScreen.Settings
                }
            }
        }
    }

    fun cancelEditor() {
        editorSchedule.value = null
        editorError.value = null
        screen.value = LauncherScreen.Settings
    }

    override fun onCleared() {
        appRepository.stop()
        super.onCleared()
    }

    private fun refreshTime() {
        now.value = ZonedDateTime.now(clock)
    }

    private fun currentFocusMode(): Boolean {
        val state = uiState.value
        return ScheduleEngine.evaluate(
            schedules = state.settings.schedules,
            manualFocusOverride = state.settings.manualFocusOverride,
            clock = clock,
        ).isFocusMode
    }

    private fun resolveFavorites(apps: List<AppEntry>, favoriteComponents: List<String>): List<AppEntry> {
        val byComponent = apps.associateBy { it.componentName }
        return favoriteComponents.mapNotNull { byComponent[it] }
    }

    private fun resolveScreen(current: LauncherScreen, isFocusMode: Boolean): LauncherScreen {
        if (isFocusMode && current == LauncherScreen.AppList) return LauncherScreen.FocusSearch
        if (!isFocusMode && current == LauncherScreen.FocusSearch) return LauncherScreen.AppList
        return current
    }

    private data class Quint<A, B, C, D, E>(
        val screen: A,
        val query: B,
        val now: C,
        val editor: D,
        val error: E,
    )

    private data class Quad<A, B, C, D>(
        val apps: A,
        val loaded: B,
        val settings: C,
        val nonce: D,
    )
}
