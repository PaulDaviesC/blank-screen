package com.blankscreen.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.blankscreen.ui.apps.AppListScreen
import com.blankscreen.ui.home.HomeScreen
import com.blankscreen.ui.search.FocusSearchScreen
import com.blankscreen.ui.settings.ScheduleEditorScreen
import com.blankscreen.ui.settings.SettingsScreen
import com.blankscreen.ui.theme.BlankBlack

@Composable
fun BlankScreenRoot(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
    onHideIme: () -> Unit,
) {
    BackHandler {
        viewModel.onBack()
        onHideIme()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BlankBlack)
            .safeDrawingPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        when (state.screen) {
            LauncherScreen.Home -> HomeScreen(
                state = state,
                viewModel = viewModel,
            )
            LauncherScreen.AppList -> AppListScreen(
                state = state,
                viewModel = viewModel,
            )
            LauncherScreen.FocusSearch -> FocusSearchScreen(
                state = state,
                viewModel = viewModel,
            )
            LauncherScreen.Settings -> SettingsScreen(
                state = state,
                viewModel = viewModel,
            )
            LauncherScreen.ScheduleEditor -> ScheduleEditorScreen(
                state = state,
                viewModel = viewModel,
            )
        }
    }
}
