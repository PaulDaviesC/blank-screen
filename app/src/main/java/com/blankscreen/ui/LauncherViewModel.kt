package com.blankscreen.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.blankscreen.data.AppEntry
import com.blankscreen.data.AppRepository
import com.blankscreen.data.FavoriteReconciler
import com.blankscreen.data.FocusSchedule
import com.blankscreen.data.LauncherSettings
import com.blankscreen.data.PackageInstallState
import com.blankscreen.data.SettingsRepository
import com.blankscreen.domain.ScheduleEngine
import com.blankscreen.domain.ScheduleValidation
import com.blankscreen.domain.SearchFilter
import com.blankscreen.domain.SystemZoneClock
import java.io.IOException
import java.time.Clock
import java.time.ZonedDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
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
    val isReady: Boolean = false,
    val screen: LauncherScreen = LauncherScreen.Home,
    val apps: List<AppEntry> = emptyList(),
    val settings: LauncherSettings = LauncherSettings(),
    val favorites: List<AppEntry> = emptyList(),
    val query: String = "",
    val visibleApps: List<AppEntry> = emptyList(),
    val isFocusMode: Boolean = false,
    val scheduledFocusActive: Boolean = false,
    val focusSuppressed: Boolean = false,
    val sessionEndEpochMillis: Long? = null,
    val activeLabel: String? = null,
    val now: ZonedDateTime = ZonedDateTime.now(),
    val editorSchedule: FocusSchedule? = null,
    val editorError: String? = null,
    val editorSaving: Boolean = false,
    val imeDismissNonce: Int = 0,
    val shortcutNonce: Int = 0,
    val statusMessage: String? = null,
)

class LauncherViewModel @JvmOverloads constructor(
    application: Application,
    private val clock: Clock = SystemZoneClock(),
) : AndroidViewModel(application) {

    private val appRepository = AppRepository(application, viewModelScope)
    private val settingsRepository = SettingsRepository(application)

    private val screen = MutableStateFlow(LauncherScreen.Home)
    private val query = MutableStateFlow("")
    private val now = MutableStateFlow(ZonedDateTime.now(clock))
    private val editorSchedule = MutableStateFlow<FocusSchedule?>(null)
    private val editorError = MutableStateFlow<String?>(null)
    private val editorSaving = MutableStateFlow(false)
    private val imeDismissNonce = MutableStateFlow(0)
    private val shortcutNonce = MutableStateFlow(0)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val settingsReady = MutableStateFlow(false)
    private var lastFocusMode: Boolean? = null
    private var favoritesReconciled = false

    val uiState: StateFlow<LauncherUiState> = combine(
        combine(screen, query, now, editorSchedule, editorError) { currentScreen, currentQuery, currentNow, editor, error ->
            NavBits(currentScreen, currentQuery, currentNow, editor, error)
        },
        combine(
            combine(appRepository.apps, appRepository.loaded, settingsRepository.settings) { apps, loaded, settings ->
                Triple(apps, loaded, settings)
            },
            combine(imeDismissNonce, shortcutNonce, statusMessage, editorSaving, settingsReady) { ime, shortcuts, status, saving, ready ->
                StatusBits(ime, shortcuts, status, saving, ready)
            },
        ) { data, status ->
            DataBits(data.first, data.second, data.third, status)
        },
    ) { nav, data ->
        val focus = ScheduleEngine.evaluate(
            schedules = data.settings.schedules,
            manualFocusOverride = data.settings.manualFocusOverride,
            clock = clock,
            suppressedUntilEpochMillis = data.settings.suppressedUntilEpochMillis,
        )
        applyModeTransition(focus.isFocusMode)
        val favorites = FavoriteReconciler.visibleFavorites(
            data.settings.favoriteComponents,
            data.apps,
        )
        val visibleApps = when {
            focus.isFocusMode -> SearchFilter.filterFocusMode(
                apps = data.apps,
                query = query.value,
                minSearchCharsInFocus = LauncherSettings.DEFAULT_MIN_SEARCH_CHARS,
            )
            else -> SearchFilter.filterNormalMode(data.apps, query.value)
        }
        LauncherUiState(
            isReady = data.status.ready && data.loaded,
            screen = screen.value,
            apps = data.apps,
            settings = data.settings,
            favorites = favorites,
            query = query.value,
            visibleApps = visibleApps,
            isFocusMode = focus.isFocusMode,
            scheduledFocusActive = focus.scheduledFocusActive,
            focusSuppressed = focus.suppressed,
            sessionEndEpochMillis = focus.sessionEnd?.toEpochMilli(),
            activeLabel = focus.activeLabel,
            now = nav.now,
            editorSchedule = nav.editor,
            editorError = nav.error,
            editorSaving = data.status.saving,
            imeDismissNonce = data.status.ime,
            shortcutNonce = data.status.shortcuts,
            statusMessage = data.status.status,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LauncherUiState(now = ZonedDateTime.now(clock)),
    )

    init {
        appRepository.start()
        viewModelScope.launch {
            settingsRepository.settings.collect {
                settingsReady.value = true
            }
        }
        viewModelScope.launch {
            appRepository.uninstalledPackages.collect { packageName ->
                persist {
                    settingsRepository.updateFavorites { current ->
                        FavoriteReconciler.pruneUninstalledPackage(current, packageName)
                    }
                    val fallback = settingsRepository.settings.first().fallbackLauncherComponent
                    if (FavoriteReconciler.packageNameOf(fallback.orEmpty()) == packageName) {
                        settingsRepository.setFallbackLauncherComponent(null)
                    }
                }
            }
        }
        viewModelScope.launch {
            combine(appRepository.loadSucceeded, settingsRepository.settings) { succeeded, settings ->
                succeeded to settings.favoriteComponents
            }.collect { (succeeded, favorites) ->
                if (!succeeded || favoritesReconciled) return@collect
                favoritesReconciled = true
                val pruned = FavoriteReconciler.pruneConfirmedUninstalled(favorites) { packageName ->
                    appRepository.installState(packageName) == PackageInstallState.Uninstalled
                }
                if (pruned != favorites) {
                    persist { settingsRepository.updateFavorites { pruned } }
                }
            }
        }
    }

    fun onResume() {
        refreshTime()
        shortcutNonce.value = shortcutNonce.value + 1
        appRepository.refresh()
        applyModeTransition(currentFocusMode())
    }

    fun onTimeTick() {
        refreshTime()
        applyModeTransition(currentFocusMode())
    }

    fun resetToHome() {
        screen.value = LauncherScreen.Home
        editorSchedule.value = null
        editorError.value = null
        editorSaving.value = false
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
        val launched = appRepository.launch(entry.componentName)
        if (launched) {
            resetToHome()
        } else {
            statusMessage.value = "Could not open ${entry.label}"
        }
    }

    fun launchShortcut(started: Boolean, failureMessage: String) {
        clearSearchAndHideIme()
        if (!started) {
            statusMessage.value = failureMessage
        }
    }

    fun toggleFavorite(componentName: String) {
        persist {
            settingsRepository.updateFavorites { current ->
                if (componentName in current) current - componentName else current + componentName
            }
        }
    }

    fun unpinFavorite(componentName: String) {
        persist {
            settingsRepository.updateFavorites { current -> current.filterNot { it == componentName } }
        }
    }

    fun moveFavorite(componentName: String, delta: Int) {
        persist {
            val visible = uiState.value.apps.map { it.componentName }.toSet()
            settingsRepository.updateFavorites { current ->
                FavoriteReconciler.moveVisibleFavorite(current, componentName, delta, visible)
            }
        }
    }

    fun refreshShortcuts() {
        shortcutNonce.value = shortcutNonce.value + 1
    }

    fun reportStatus(message: String) {
        statusMessage.value = message
    }

    fun reportEditorError(message: String) {
        editorError.value = message
    }

    fun setManualFocusOverride(enabled: Boolean) {
        persist { settingsRepository.setManualFocusOverride(enabled) }
    }

    fun turnOffFocusForSession() {
        persist {
            val settings = settingsRepository.settings.first()
            val end = ScheduleEngine.currentSessionEnd(settings.schedules, ZonedDateTime.now(clock))
            settingsRepository.suppressFocusUntil(end?.toEpochMilli())
        }
    }

    fun resumeFocus() {
        persist { settingsRepository.clearFocusSuppression() }
    }

    fun markNotificationsPrompted() {
        persist { settingsRepository.setHasPromptedNotifications(true) }
    }

    fun setHideFavoritesInFocusMode(hide: Boolean) {
        persist { settingsRepository.setHideFavoritesInFocusMode(hide) }
    }

    fun setFallbackLauncherComponent(componentName: String?) {
        persist { settingsRepository.setFallbackLauncherComponent(componentName) }
    }

    fun toggleSchedule(id: String) {
        persist {
            settingsRepository.updateSchedules { current ->
                current.map { schedule ->
                    if (schedule.id == id) schedule.copy(enabled = !schedule.enabled) else schedule
                }
            }
        }
    }

    fun deleteSchedule(id: String) {
        persist {
            settingsRepository.updateSchedules { current -> current.filterNot { it.id == id } }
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
        if (editorSaving.value) return
        val draft = editorSchedule.value ?: return
        when (val result = ScheduleEngine.validate(draft)) {
            is ScheduleValidation.Invalid -> editorError.value = result.message
            is ScheduleValidation.Valid -> {
                editorSaving.value = true
                viewModelScope.launch {
                    try {
                        settingsRepository.updateSchedules { current ->
                            val exists = current.any { it.id == result.schedule.id }
                            if (exists) {
                                current.map { if (it.id == result.schedule.id) result.schedule else it }
                            } else {
                                current + result.schedule
                            }
                        }
                        if (screen.value == LauncherScreen.ScheduleEditor &&
                            editorSchedule.value?.id == draft.id
                        ) {
                            editorSchedule.value = null
                            editorError.value = null
                            screen.value = LauncherScreen.Settings
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: IOException) {
                        editorError.value = "Could not save schedule"
                    } finally {
                        editorSaving.value = false
                    }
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

    private fun persist(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                statusMessage.value = null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                statusMessage.value = "Could not save settings"
            }
        }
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
            suppressedUntilEpochMillis = state.settings.suppressedUntilEpochMillis,
        ).isFocusMode
    }

    private fun applyModeTransition(currentFocusMode: Boolean) {
        val change = ModeTransition.onFocusModeChanged(
            previousFocusMode = lastFocusMode,
            currentFocusMode = currentFocusMode,
            screen = screen.value,
            query = query.value,
        )
        lastFocusMode = currentFocusMode
        if (change == null) return
        screen.value = change.screen
        if (change.clearQuery) {
            query.value = ""
        }
        if (change.hideIme) {
            imeDismissNonce.value = imeDismissNonce.value + 1
        }
    }

    private data class NavBits<A, B, C, D, E>(
        val screen: A,
        val query: B,
        val now: C,
        val editor: D,
        val error: E,
    )

    private data class StatusBits(
        val ime: Int,
        val shortcuts: Int,
        val status: String?,
        val saving: Boolean,
        val ready: Boolean,
    )

    private data class DataBits(
        val apps: List<AppEntry>,
        val loaded: Boolean,
        val settings: LauncherSettings,
        val status: StatusBits,
    )
}
