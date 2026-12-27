package com.blankscreen.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blankscreen.data.FocusSchedule
import com.blankscreen.data.LauncherSettings
import com.blankscreen.domain.FallbackLauncherResolver
import com.blankscreen.domain.SearchFilter
import com.blankscreen.domain.ShortcutIntents
import com.blankscreen.ui.LauncherUiState
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.TimeFormat
import com.blankscreen.ui.components.SyncedQueryField
import com.blankscreen.ui.components.plainClickable
import com.blankscreen.ui.theme.BlankDim
import com.blankscreen.ui.theme.BlankMuted
import com.blankscreen.ui.theme.BlankWhite
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun SettingsScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val context = LocalContext.current
    val is24Hour = TimeFormat.is24Hour(context)
    val locale = Locale.getDefault()
    val favoriteApps = state.settings.favoriteComponents.mapNotNull { component ->
        state.apps.find { it.componentName == component }
    }
    var pickerQuery by remember { mutableStateOf("") }
    val homeLaunchers = remember(context) { FallbackLauncherResolver.query(context) }
    val pickerApps = if (state.isFocusMode) {
        SearchFilter.filterFocusMode(
            apps = state.apps,
            query = pickerQuery,
            minSearchCharsInFocus = state.settings.minSearchCharsInFocus,
        )
    } else {
        SearchFilter.filterNormalMode(state.apps, pickerQuery)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 20.dp),
    ) {
        Text("Settings", color = BlankWhite, fontSize = 22.sp)
        Spacer(Modifier.height(24.dp))

        if (state.statusMessage != null) {
            Text(state.statusMessage, color = BlankMuted, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
        }

        SectionLabel("Focus")
        SettingRow(
            title = "Manual Focus Mode",
            value = if (state.settings.manualFocusOverride) "On" else "Off",
            onClick = { viewModel.setManualFocusOverride(!state.settings.manualFocusOverride) },
        )
        SettingRow(
            title = "Hide favourites in Focus Mode",
            value = if (state.settings.hideFavoritesInFocusMode) "On" else "Off",
            onClick = {
                viewModel.setHideFavoritesInFocusMode(!state.settings.hideFavoritesInFocusMode)
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Search characters", color = BlankWhite, fontSize = 16.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text(
                    text = "–",
                    color = BlankWhite,
                    fontSize = 20.sp,
                    modifier = Modifier.plainClickable {
                        viewModel.setMinSearchCharsInFocus(state.settings.minSearchCharsInFocus - 1)
                    },
                )
                Text(
                    text = state.settings.minSearchCharsInFocus.toString(),
                    color = BlankWhite,
                    fontSize = 16.sp,
                )
                Text(
                    text = "+",
                    color = BlankWhite,
                    fontSize = 20.sp,
                    modifier = Modifier.plainClickable {
                        viewModel.setMinSearchCharsInFocus(state.settings.minSearchCharsInFocus + 1)
                    },
                )
            }
        }
        Text(
            text = "Focus Mode search waits until this many characters are typed (${LauncherSettings.MIN_SEARCH_CHARS_FLOOR}–${LauncherSettings.MIN_SEARCH_CHARS_CEILING}).",
            color = BlankDim,
            fontSize = 13.sp,
        )

        Spacer(Modifier.height(28.dp))
        SectionLabel("Schedules")
        if (state.settings.schedules.isEmpty()) {
            Text("No schedules", color = BlankMuted, fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
        }
        state.settings.schedules.forEach { schedule ->
            ScheduleRow(
                schedule = schedule,
                is24Hour = is24Hour,
                locale = locale,
                onToggle = { viewModel.toggleSchedule(schedule.id) },
                onEdit = { viewModel.startEditSchedule(schedule) },
                onDelete = { viewModel.deleteSchedule(schedule.id) },
            )
        }
        Text(
            text = "Add schedule",
            color = BlankWhite,
            fontSize = 16.sp,
            modifier = Modifier
                .plainClickable { viewModel.startAddSchedule() }
                .padding(vertical = 12.dp),
        )

        Spacer(Modifier.height(20.dp))
        SectionLabel("Favourites")
        if (favoriteApps.isEmpty()) {
            Text(
                text = "Pin an app below, or long-press it in the Normal Mode list.",
                color = BlankMuted,
                fontSize = 15.sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        favoriteApps.forEach { app ->
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(app.label, color = BlankWhite, fontSize = 16.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text(
                        text = "Up",
                        color = BlankMuted,
                        fontSize = 14.sp,
                        modifier = Modifier.plainClickable { viewModel.moveFavorite(app.componentName, -1) },
                    )
                    Text(
                        text = "Down",
                        color = BlankMuted,
                        fontSize = 14.sp,
                        modifier = Modifier.plainClickable { viewModel.moveFavorite(app.componentName, 1) },
                    )
                    Text(
                        text = "Unpin",
                        color = BlankMuted,
                        fontSize = 14.sp,
                        modifier = Modifier.plainClickable { viewModel.unpinFavorite(app.componentName) },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Add favourite", color = BlankDim, fontSize = 13.sp)
        SyncedQueryField(
            query = pickerQuery,
            resetNonce = 0,
            placeholder = if (state.isFocusMode) "Type an app name" else "Search apps",
            fontSize = 16.sp,
            onQueryChange = { pickerQuery = it },
        )
        if (state.isFocusMode && pickerQuery.trim().isNotEmpty() && pickerApps.isEmpty()) {
            Text("Keep typing", color = BlankMuted, fontSize = 13.sp)
        }
        pickerApps.forEach { app ->
            val pinned = app.componentName in state.settings.favoriteComponents
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .plainClickable { viewModel.toggleFavorite(app.componentName) }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(app.label, color = BlankWhite, fontSize = 16.sp)
                Text(if (pinned) "Unpin" else "Pin", color = BlankMuted, fontSize = 14.sp)
            }
        }

        Spacer(Modifier.height(28.dp))
        SectionLabel("Home Launcher Outside Focus")
        Text(
            text = "When Focus Mode is off, Home can open another launcher. Open Blank Screen from that launcher's app list to reach Settings.",
            color = BlankDim,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        HomeLauncherChoice(
            label = "None (use Blank Screen)",
            selected = state.settings.fallbackLauncherComponent == null,
            onClick = { viewModel.setFallbackLauncherComponent(null) },
        )
        homeLaunchers.forEach { launcher ->
            HomeLauncherChoice(
                label = launcher.label,
                selected = state.settings.fallbackLauncherComponent == launcher.componentName,
                onClick = { viewModel.setFallbackLauncherComponent(launcher.componentName) },
            )
        }
        if (homeLaunchers.isEmpty()) {
            Text(
                text = "No other Home launchers found.",
                color = BlankMuted,
                fontSize = 14.sp,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }

        Spacer(Modifier.height(28.dp))
        Text(
            text = "Set as Default Launcher",
            color = BlankWhite,
            fontSize = 16.sp,
            modifier = Modifier
                .plainClickable {
                    ShortcutIntents.startSafe(context, ShortcutIntents.defaultLauncherIntent(context))
                }
                .padding(vertical = 12.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HomeLauncherChoice(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .plainClickable(onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = BlankWhite, fontSize = 16.sp)
        Text(if (selected) "Selected" else "Select", color = BlankMuted, fontSize = 14.sp)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = BlankDim,
        fontSize = 13.sp,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}

@Composable
private fun SettingRow(
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .plainClickable(onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, color = BlankWhite, fontSize = 16.sp)
        Text(value, color = BlankMuted, fontSize = 16.sp)
    }
}

@Composable
private fun ScheduleRow(
    schedule: FocusSchedule,
    is24Hour: Boolean,
    locale: Locale,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Column(modifier = Modifier.padding(vertical = 10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(schedule.name, color = BlankWhite, fontSize = 16.sp)
            Text(
                text = if (schedule.enabled) "On" else "Off",
                color = BlankMuted,
                fontSize = 16.sp,
                modifier = Modifier.plainClickable(onToggle),
            )
        }
        Text(
            text = "${daysLabel(schedule.daysOfWeek, locale)}  ${TimeFormat.minutesLabel(schedule.startMinutes, is24Hour, locale)}–${TimeFormat.minutesLabel(schedule.endMinutes, is24Hour, locale)}",
            color = BlankMuted,
            fontSize = 13.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(
                text = "Edit",
                color = BlankMuted,
                fontSize = 14.sp,
                modifier = Modifier.plainClickable(onEdit),
            )
            Text(
                text = "Delete",
                color = BlankMuted,
                fontSize = 14.sp,
                modifier = Modifier.plainClickable(onDelete),
            )
        }
    }
}

internal fun daysLabel(days: Set<DayOfWeek>, locale: Locale): String {
    val ordered = DayOfWeek.entries.filter { it in days }
    if (ordered.size == 7) return "Every day"
    return ordered.joinToString(" ") { it.getDisplayName(TextStyle.SHORT, locale) }
}
