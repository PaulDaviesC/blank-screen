package com.blankscreen.ui

data class ModeChangeResult(
    val screen: LauncherScreen,
    val clearQuery: Boolean,
    val hideIme: Boolean,
)

object ModeTransition {
    fun onFocusModeChanged(
        previousFocusMode: Boolean?,
        currentFocusMode: Boolean,
        screen: LauncherScreen,
        query: String,
    ): ModeChangeResult? {
        if (previousFocusMode == null || previousFocusMode == currentFocusMode) {
            return null
        }
        val browsingOrSearching = screen == LauncherScreen.AppList ||
            screen == LauncherScreen.FocusSearch ||
            (screen == LauncherScreen.Home && query.isNotEmpty())
        if (!browsingOrSearching) {
            return ModeChangeResult(screen = screen, clearQuery = false, hideIme = false)
        }
        return ModeChangeResult(
            screen = LauncherScreen.Home,
            clearQuery = true,
            hideIme = true,
        )
    }
}
