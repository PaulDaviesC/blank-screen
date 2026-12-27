package com.blankscreen.ui.home

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blankscreen.domain.ShortcutIntents
import com.blankscreen.ui.LauncherUiState
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.TimeFormat
import com.blankscreen.ui.components.PlainTextButton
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
    val phoneIntent = remember(context) { ShortcutIntents.phoneIntent(context.packageManager) }
    val cameraIntent = remember(context) { ShortcutIntents.cameraIntent(context.packageManager) }
    val showFavorites = state.favorites.isNotEmpty() &&
        !(state.isFocusMode && state.settings.hideFavoritesInFocusMode)
    val searchFocus = remember { FocusRequester() }
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
            .pointerInput(state.isFocusMode) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragAccum < -80f) {
                            viewModel.openAppListOrSearch()
                            if (state.isFocusMode) {
                                searchFocus.requestFocus()
                            }
                        }
                        dragAccum = 0f
                    },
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
                ),
        ) {
            Text(
                text = TimeFormat.clock(state.now, is24Hour, locale),
                style = TextStyle(
                    color = BlankWhite,
                    fontSize = 64.sp,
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

        Spacer(Modifier.height(28.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (showFavorites) {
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

        if (state.isFocusMode) {
            BasicTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(BlankWhite),
                textStyle = TextStyle(color = BlankWhite, fontSize = 20.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        state.visibleApps.singleOrNull()?.let(viewModel::launchApp)
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(searchFocus)
                    .padding(vertical = 8.dp),
                decorationBox = { inner ->
                    if (state.query.isEmpty()) {
                        Text("Search", color = BlankDim, fontSize = 20.sp)
                    }
                    inner()
                },
            )
            if (state.visibleApps.isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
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

        Spacer(Modifier.height(12.dp))

        Text(
            text = "Settings",
            color = BlankDim,
            fontSize = 14.sp,
            modifier = Modifier
                .plainClickable { viewModel.openSettings() }
                .padding(vertical = 4.dp),
        )

        Spacer(Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (phoneIntent != null) {
                PlainTextButton("Phone") {
                    ShortcutIntents.startSafe(context, phoneIntent)
                }
            } else {
                Spacer(Modifier)
            }
            if (cameraIntent != null) {
                PlainTextButton("Camera") {
                    ShortcutIntents.startSafe(context, cameraIntent)
                }
            }
        }
    }
}
