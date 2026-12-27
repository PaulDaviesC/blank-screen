package com.blankscreen.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val hideIme = remember(keyboard, focusManager) {
        {
            keyboard?.hide()
            focusManager.clearFocus()
        }
    }

    var skipInitialDismiss = remember { booleanArrayOf(true) }
    LaunchedEffect(state.imeDismissNonce) {
        if (skipInitialDismiss[0]) {
            skipInitialDismiss[0] = false
            return@LaunchedEffect
        }
        hideIme()
    }

    BackHandler {
        viewModel.onBack()
        hideIme()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BlankBlack)
            .safeDrawingPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        if (!state.isReady) {
            return@Box
        }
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
