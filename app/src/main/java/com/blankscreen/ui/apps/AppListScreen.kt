package com.blankscreen.ui.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blankscreen.ui.LauncherUiState
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.components.plainCombinedClickable
import com.blankscreen.ui.theme.BlankDim
import com.blankscreen.ui.theme.BlankMuted
import com.blankscreen.ui.theme.BlankWhite

@Composable
fun AppListScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val favorites = state.settings.favoriteComponents.toSet()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
    ) {
        Text("Apps", color = BlankWhite, fontSize = 22.sp)
        Spacer(Modifier.height(16.dp))
        BasicTextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            singleLine = true,
            cursorBrush = SolidColor(BlankWhite),
            textStyle = TextStyle(color = BlankWhite, fontSize = 18.sp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            decorationBox = { inner ->
                if (state.query.isEmpty()) {
                    Text("Search", color = BlankDim, fontSize = 18.sp)
                }
                inner()
            },
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(state.visibleApps, key = { it.componentName }) { app ->
                val pinned = app.componentName in favorites
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .plainCombinedClickable(
                            onClick = { viewModel.launchApp(app) },
                            onLongClick = { viewModel.toggleFavorite(app.componentName) },
                        )
                        .padding(vertical = 10.dp),
                ) {
                    Text(app.label, color = BlankWhite, fontSize = 20.sp)
                    if (pinned) {
                        Text("Pinned", color = BlankMuted, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
