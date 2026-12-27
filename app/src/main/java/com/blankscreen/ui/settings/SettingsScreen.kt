package com.blankscreen.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.os.Build
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blankscreen.MainActivity
import com.blankscreen.data.FocusSchedule
import com.blankscreen.data.LauncherSettings
import com.blankscreen.domain.FallbackLauncherResolver
import com.blankscreen.domain.HomeLauncherCandidate
import com.blankscreen.domain.SearchFilter
import com.blankscreen.domain.ShortcutIntents
import com.blankscreen.focus.FocusNotificationManager
import com.blankscreen.ui.LauncherUiState
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.TimeFormat
import com.blankscreen.ui.components.ActionChip
import com.blankscreen.ui.components.BorderedTextField
import com.blankscreen.ui.components.HairlineDivider
import com.blankscreen.ui.components.MonoToggle
import com.blankscreen.ui.components.OutlinedMonoButton
import com.blankscreen.ui.components.PrimaryMonoButton
import com.blankscreen.ui.components.SelectedBorder
import com.blankscreen.ui.components.SelectionPill
import com.blankscreen.ui.components.SettingsSection
import com.blankscreen.ui.components.StickyScreenHeader
import com.blankscreen.ui.components.ToggleRow
import com.blankscreen.ui.theme.BlankDim
import com.blankscreen.ui.theme.BlankMuted
import com.blankscreen.ui.theme.BlankWhite
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    var pickerExpanded by remember { mutableStateOf(false) }
    val homeLaunchers by produceState(emptyList<HomeLauncherCandidate>(), state.shortcutNonce, state.apps) {
        value = withContext(Dispatchers.IO) { FallbackLauncherResolver.query(context) }
    }
    val alreadyDefault by produceState(false, state.shortcutNonce, state.apps) {
        value = withContext(Dispatchers.IO) { ShortcutIntents.isDefaultHome(context) }
    }
    val savedFallback = state.settings.fallbackLauncherComponent
    val savedFallbackAvailable = savedFallback == null ||
        homeLaunchers.any { it.componentName == savedFallback }
    val showPickerResults = pickerExpanded && (
        if (state.isFocusMode) {
            SearchFilter.normalize(pickerQuery.trim()).count { it.isLetterOrDigit() } >=
                LauncherSettings.DEFAULT_MIN_SEARCH_CHARS
        } else {
            pickerQuery.trim().isNotEmpty()
        }
    )
    val pickerApps = if (!showPickerResults) {
        emptyList()
    } else if (state.isFocusMode) {
        SearchFilter.filterFocusMode(state.apps, pickerQuery)
    } else {
        SearchFilter.filterNormalMode(state.apps, pickerQuery)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        StickyScreenHeader(title = "Settings", onBack = { viewModel.onBack() })
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (state.statusMessage != null) {
                Text(state.statusMessage, color = BlankMuted, fontSize = 14.sp)
            }

            SettingsSection("Focus") {
                ToggleRow(
                    title = "Manual Focus Mode",
                    checked = state.settings.manualFocusOverride,
                    onCheckedChange = viewModel::setManualFocusOverride,
                )
                HairlineDivider()
                ToggleRow(
                    title = "Hide favourites in Focus Mode",
                    checked = state.settings.hideFavoritesInFocusMode,
                    onCheckedChange = viewModel::setHideFavoritesInFocusMode,
                )
                if (state.isFocusMode) {
                    HairlineDivider()
                    Spacer(Modifier.height(8.dp))
                    OutlinedMonoButton("Turn off for this session") {
                        viewModel.turnOffFocusForSession()
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (state.focusSuppressed && state.settings.suppressedUntilEpochMillis != null) {
                    HairlineDivider()
                    Text(
                        text = "Paused until ${FocusNotificationManager.formatPausedUntil(state.settings.suppressedUntilEpochMillis, context)}",
                        color = BlankMuted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                    OutlinedMonoButton("Resume Focus") { viewModel.resumeFocus() }
                    Spacer(Modifier.height(8.dp))
                }
                if (Build.VERSION.SDK_INT >= 33 && !FocusNotificationManager.canPost(context)) {
                    HairlineDivider()
                    Spacer(Modifier.height(8.dp))
                    OutlinedMonoButton("Enable Focus notification") {
                        (context as? MainActivity)?.requestNotificationPermission()
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            SettingsSection("Schedules") {
                if (state.settings.schedules.isEmpty()) {
                    Text(
                        "No schedules",
                        color = BlankMuted,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
                state.settings.schedules.forEachIndexed { index, schedule ->
                    if (index > 0) HairlineDivider()
                    ScheduleRow(
                        schedule = schedule,
                        is24Hour = is24Hour,
                        locale = locale,
                        onToggle = { viewModel.toggleSchedule(schedule.id) },
                        onEdit = { viewModel.startEditSchedule(schedule) },
                        onDelete = { viewModel.deleteSchedule(schedule.id) },
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedMonoButton("Add schedule") { viewModel.startAddSchedule() }
                Spacer(Modifier.height(8.dp))
            }

            SettingsSection("Home Launcher Outside Focus") {
                Text(
                    text = "When Focus Mode is off, Home can open another launcher. Open Blank Screen from that launcher's app list to reach Settings.",
                    color = BlankDim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
                if (savedFallback != null && !savedFallbackAvailable) {
                    Text(
                        text = "Previously selected launcher is unavailable",
                        color = BlankMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                Column(modifier = Modifier.selectableGroup()) {
                    HomeLauncherChoice(
                        label = "None (use Blank Screen)",
                        selected = savedFallback == null,
                        onClick = { viewModel.setFallbackLauncherComponent(null) },
                    )
                    homeLaunchers.forEach { launcher ->
                        HairlineDivider()
                        HomeLauncherChoice(
                            label = launcher.label,
                            selected = savedFallback == launcher.componentName,
                            onClick = { viewModel.setFallbackLauncherComponent(launcher.componentName) },
                        )
                    }
                }
                if (homeLaunchers.isEmpty()) {
                    Text(
                        text = "No other Home launchers found.",
                        color = BlankMuted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }

            PrimaryMonoButton(
                label = if (alreadyDefault) "Blank Screen is the default launcher" else "Set as Default Launcher",
                outlined = alreadyDefault,
            ) {
                (context as? MainActivity)?.requestDefaultLauncher()
                    ?: ShortcutIntents.startSafe(context, ShortcutIntents.homeSettingsIntent())
            }

            SettingsSection("Favourites") {
                if (favoriteApps.isEmpty()) {
                    Text(
                        text = "Pin an app below, or long-press it in the Normal Mode list.",
                        color = BlankMuted,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
                favoriteApps.forEachIndexed { index, app ->
                    if (index > 0) HairlineDivider()
                    Column(modifier = Modifier.padding(vertical = 10.dp)) {
                        Text(app.label, color = BlankWhite, fontSize = 16.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ActionChip(
                                label = "Up",
                                enabled = index > 0,
                                contentDescription = "Move ${app.label} up",
                                onClick = { viewModel.moveFavorite(app.componentName, -1) },
                            )
                            ActionChip(
                                label = "Down",
                                enabled = index < favoriteApps.lastIndex,
                                contentDescription = "Move ${app.label} down",
                                onClick = { viewModel.moveFavorite(app.componentName, 1) },
                            )
                            ActionChip(
                                label = "Unpin",
                                contentDescription = "Unpin ${app.label}",
                                onClick = { viewModel.unpinFavorite(app.componentName) },
                            )
                        }
                    }
                }
                HairlineDivider()
                Text(
                    text = if (pickerExpanded) "Add favourite" else "Add favourite",
                    color = BlankWhite,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 8.dp)
                        .then(
                            Modifier.padding(0.dp),
                        ),
                )
                OutlinedMonoButton(if (pickerExpanded) "Hide app list" else "Add favourite") {
                    pickerExpanded = !pickerExpanded
                    if (!pickerExpanded) pickerQuery = ""
                }
                if (pickerExpanded) {
                    Spacer(Modifier.height(8.dp))
                    BorderedTextField(
                        value = pickerQuery,
                        onValueChange = { pickerQuery = it },
                        placeholder = if (state.isFocusMode) "Type an app name" else "Search apps",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (state.isFocusMode && pickerQuery.trim().isNotEmpty() && pickerApps.isEmpty()) {
                        Text(
                            "Keep typing",
                            color = BlankMuted,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                    pickerApps.forEach { app ->
                        val pinned = app.componentName in state.settings.favoriteComponents
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = pinned,
                                    role = Role.Checkbox,
                                    onValueChange = { viewModel.toggleFavorite(app.componentName) },
                                )
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = app.label,
                                color = BlankWhite,
                                fontSize = 16.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp),
                            )
                            SelectionPill(selected = pinned)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(12.dp))
        }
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
            .then(
                if (selected) {
                    Modifier.border(1.dp, SelectedBorder, RoundedCornerShape(10.dp))
                } else {
                    Modifier
                },
            )
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = BlankWhite,
            fontSize = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        SelectionPill(selected = selected)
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
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(
                    value = schedule.enabled,
                    role = Role.Switch,
                    onValueChange = { onToggle() },
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(schedule.name, color = BlankWhite, fontSize = 16.sp, modifier = Modifier.weight(1f))
            MonoToggle(checked = schedule.enabled)
        }
        Text(
            text = scheduleSummary(schedule, is24Hour, locale),
            color = BlankMuted,
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionChip(
                label = "Edit",
                contentDescription = "Edit ${schedule.name} schedule",
                onClick = onEdit,
            )
            ActionChip(
                label = "Delete",
                contentDescription = "Delete ${schedule.name} schedule",
                onClick = onDelete,
            )
        }
    }
}

internal fun daysLabel(days: Set<DayOfWeek>, locale: Locale): String {
    val ordered = DayOfWeek.entries.filter { it in days }
    if (ordered.size == 7) return "Every day"
    return ordered.joinToString(" ") { it.getDisplayName(TextStyle.SHORT, locale) }
}

internal fun scheduleSummary(schedule: FocusSchedule, is24Hour: Boolean, locale: Locale): String {
    val ordered = DayOfWeek.entries.filter { it in schedule.dayWindows }
    if (ordered.isEmpty()) return "No days"
    val windows = ordered.map { schedule.dayWindows.getValue(it) }
    val sameHours = windows.distinct().size == 1
    if (sameHours) {
        val window = windows.first()
        return "${daysLabel(schedule.daysOfWeek, locale)} · ${TimeFormat.minutesLabel(window.startMinutes, is24Hour, locale)}–${TimeFormat.minutesLabel(window.endMinutes, is24Hour, locale)}"
    }
    return ordered.joinToString(" · ") { day ->
        val window = schedule.dayWindows.getValue(day)
        "${day.getDisplayName(TextStyle.SHORT, locale)} ${TimeFormat.minutesLabel(window.startMinutes, is24Hour, locale)}–${TimeFormat.minutesLabel(window.endMinutes, is24Hour, locale)}"
    }
}
