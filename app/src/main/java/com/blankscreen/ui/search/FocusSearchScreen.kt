package com.blankscreen.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blankscreen.domain.SearchFilter
import com.blankscreen.ui.LauncherUiState
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.components.SyncedQueryField
import com.blankscreen.ui.components.plainClickable
import com.blankscreen.ui.theme.BlankMuted
import com.blankscreen.ui.theme.BlankWhite

@Composable
fun FocusSearchScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp),
    ) {
        Text("Search", color = BlankWhite, fontSize = 22.sp)
        Spacer(Modifier.height(16.dp))
        SyncedQueryField(
            query = state.query,
            resetNonce = state.imeDismissNonce,
            placeholder = "Type an app name",
            fontSize = 22.sp,
            onQueryChange = viewModel::onQueryChange,
            focusRequester = focusRequester,
            onSearch = {
                state.visibleApps.singleOrNull()?.let(viewModel::launchApp)
            },
        )
        Spacer(Modifier.height(8.dp))
        val searchableLength = SearchFilter.normalize(state.query.trim()).count { it.isLetterOrDigit() }
        if (searchableLength in 1 until com.blankscreen.data.LauncherSettings.DEFAULT_MIN_SEARCH_CHARS) {
            Text(
                text = "Keep typing",
                color = BlankMuted,
                fontSize = 14.sp,
            )
        }
        if (state.statusMessage != null) {
            Text(state.statusMessage, color = BlankMuted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(state.visibleApps, key = { it.componentName }) { app ->
                Text(
                    text = app.label,
                    color = BlankWhite,
                    fontSize = 20.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .plainClickable { viewModel.launchApp(app) }
                        .padding(vertical = 10.dp),
                )
            }
        }
    }
}
