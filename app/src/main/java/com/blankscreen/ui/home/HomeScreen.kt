package com.blankscreen.ui.home

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blankscreen.domain.ShortcutIntents
import com.blankscreen.ui.LauncherUiState
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.TimeFormat
import com.blankscreen.ui.components.PlainTextButton
import com.blankscreen.ui.components.SyncedQueryField
import com.blankscreen.ui.components.plainClickable
import com.blankscreen.ui.components.plainCombinedClickable
import com.blankscreen.ui.theme.BlankDim
import com.blankscreen.ui.theme.BlankMuted
import com.blankscreen.ui.theme.BlankWhite
import java.util.Locale

@Composable
fun HomeScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val context = LocalContext.current
    val locale = Locale.getDefault()
    val is24Hour = TimeFormat.is24Hour(context)
    val phoneAvailable = remember(state.shortcutNonce, state.apps) {
        ShortcutIntents.phoneIntent(context.packageManager) != null
    }
    val cameraAvailable = remember(state.shortcutNonce, state.apps) {
        ShortcutIntents.cameraAvailable(context.packageManager)
    }
    val showFavorites = state.favorites.isNotEmpty() &&
        !(state.isFocusMode && state.settings.hideFavoritesInFocusMode)
    val searchFocus = remember { FocusRequester() }
    var dragAccum by remember { mutableFloatStateOf(0f) }
    val showSearchResults = state.isFocusMode && state.visibleApps.isNotEmpty()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compact = maxHeight < 560.dp
        val clockSize = if (compact) 40.sp else 64.sp
        val topGap = if (compact) 12.dp else 28.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = if (compact) 12.dp else 20.dp)
                .pointerInput(state.isFocusMode) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragAccum < -80f) {
                                viewModel.openAppListOrSearch()
                            }
                            dragAccum = 0f
                        },
                        onDragCancel = { dragAccum = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            dragAccum += dragAmount
                        },
                    )
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .plainCombinedClickable(
                        onClick = {},
                        onLongClick = { viewModel.openSettings() },
                        onLongClickLabel = "Open settings",
                    ),
            ) {
                Text(
                    text = TimeFormat.clock(state.now, is24Hour, locale),
                    style = TextStyle(
                        color = BlankWhite,
                        fontSize = clockSize,
                        letterSpacing = (-1).sp,
                    ),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = TimeFormat.date(state.now, locale),
                    style = TextStyle(color = BlankMuted, fontSize = 16.sp),
                )
                if (state.activeLabel != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.activeLabel,
                        style = TextStyle(color = BlankDim, fontSize = 14.sp),
                    )
                }
            }

            Spacer(Modifier.height(topGap))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when {
                    showSearchResults -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.visibleApps, key = { it.componentName }) { app ->
                                Text(
                                    text = app.label,
                                    color = BlankWhite,
                                    fontSize = 18.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .plainClickable { viewModel.launchApp(app) }
                                        .padding(vertical = 2.dp),
                                )
                            }
                        }
                    }
                    showFavorites -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(state.favorites, key = { it.componentName }) { app ->
                                Text(
                                    text = app.label,
                                    color = BlankWhite,
                                    fontSize = 20.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .plainClickable { viewModel.launchApp(app) }
                                        .padding(vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (state.isFocusMode) {
                SyncedQueryField(
                    query = state.query,
                    resetNonce = state.imeDismissNonce,
                    placeholder = "Search",
                    fontSize = 20.sp,
                    onQueryChange = viewModel::onQueryChange,
                    focusRequester = searchFocus,
                    onSearch = {
                        state.visibleApps.singleOrNull()?.let(viewModel::launchApp)
                    },
                )
            } else {
                Text(
                    text = "Apps",
                    color = BlankMuted,
                    fontSize = 16.sp,
                    modifier = Modifier
                        .plainClickable { viewModel.openAppListOrSearch() }
                        .padding(vertical = 8.dp),
                )
            }

            if (state.statusMessage != null) {
                Text(
                    text = state.statusMessage,
                    color = BlankMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Settings",
                color = BlankDim,
                fontSize = 14.sp,
                modifier = Modifier
                    .plainClickable { viewModel.openSettings() }
                    .padding(vertical = 4.dp),
            )

            Spacer(Modifier.height(if (compact) 8.dp else 18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (phoneAvailable) {
                    PlainTextButton("Phone") {
                        viewModel.launchShortcut(
                            started = ShortcutIntents.startPhone(context),
                            failureMessage = "Phone is unavailable",
                        )
                    }
                } else {
                    Spacer(Modifier)
                }
                if (cameraAvailable) {
                    PlainTextButton("Camera") {
                        viewModel.launchShortcut(
                            started = ShortcutIntents.startCamera(context),
                            failureMessage = "Camera is unavailable",
                        )
                    }
                }
            }
        }
    }
}
