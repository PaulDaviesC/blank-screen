package com.blankscreen.ui.settings

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blankscreen.data.TimeWindow
import com.blankscreen.ui.LauncherUiState
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.TimeFormat
import com.blankscreen.ui.components.ActionChip
import com.blankscreen.ui.components.BorderedTextField
import com.blankscreen.ui.components.ChipFill
import com.blankscreen.ui.components.HairlineDivider
import com.blankscreen.ui.components.MonoToggle
import com.blankscreen.ui.components.OutlinedMonoButton
import com.blankscreen.ui.components.PrimaryMonoButton
import com.blankscreen.ui.components.SettingsSection
import com.blankscreen.ui.components.StickyScreenHeader
import com.blankscreen.ui.components.plainClickable
import com.blankscreen.ui.theme.BlankMuted
import com.blankscreen.ui.theme.BlankWhite
import java.time.DayOfWeek
import java.time.format.TextStyle as DayTextStyle
import java.util.Locale

@Composable
fun ScheduleEditorScreen(
    state: LauncherUiState,
    viewModel: LauncherViewModel,
) {
    val draft = state.editorSchedule ?: return
    val context = LocalContext.current
    val is24Hour = TimeFormat.is24Hour(context)
    val locale = Locale.getDefault()

    Column(modifier = Modifier.fillMaxSize()) {
        StickyScreenHeader(title = "Schedule", onBack = { viewModel.cancelEditor() })
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SettingsSection("Schedule Name") {
                Spacer(Modifier.height(8.dp))
                BorderedTextField(
                    value = draft.name,
                    onValueChange = { viewModel.updateEditor(draft.copy(name = it)) },
                    placeholder = "Focus",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }

            SettingsSection("Weekly Hours") {
                if (draft.dayWindows.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    ActionChip(
                        label = "Copy to all on",
                        contentDescription = "Copy hours to all enabled days",
                        onClick = {
                            val source = draft.dayWindows.values.first()
                            viewModel.updateEditor(
                                draft.copy(
                                    dayWindows = draft.dayWindows.mapValues { source },
                                ),
                            )
                        },
                    )
                }
                DayOfWeek.entries.forEachIndexed { index, day ->
                    if (index > 0 || draft.dayWindows.isNotEmpty()) HairlineDivider()
                    val window = draft.dayWindows[day]
                    val enabled = window != null
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = enabled,
                                    role = Role.Switch,
                                    onValueChange = { on ->
                                        val next = draft.dayWindows.toMutableMap()
                                        if (on) {
                                            next[day] = TimeWindow(9 * 60, 17 * 60)
                                        } else {
                                            next.remove(day)
                                        }
                                        viewModel.updateEditor(draft.copy(dayWindows = next))
                                    },
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = day.getDisplayName(DayTextStyle.FULL, locale),
                                color = BlankWhite,
                                fontSize = 16.sp,
                                modifier = Modifier.weight(1f),
                            )
                            MonoToggle(checked = enabled)
                        }
                        if (window != null) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TimePill(
                                    label = "Start: ${TimeFormat.minutesLabel(window.startMinutes, is24Hour, locale)}",
                                    onClick = {
                                        showTimePicker(context, window.startMinutes, is24Hour) { minutes ->
                                            val next = draft.dayWindows.toMutableMap()
                                            next[day] = window.copy(startMinutes = minutes)
                                            viewModel.updateEditor(draft.copy(dayWindows = next))
                                        }
                                    },
                                )
                                TimePill(
                                    label = "End: ${TimeFormat.minutesLabel(window.endMinutes, is24Hour, locale)}",
                                    onClick = {
                                        showTimePicker(context, window.endMinutes, is24Hour) { minutes ->
                                            val next = draft.dayWindows.toMutableMap()
                                            next[day] = window.copy(endMinutes = minutes)
                                            viewModel.updateEditor(draft.copy(dayWindows = next))
                                        }
                                    },
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            ActionChip(
                                label = "Copy to all on",
                                contentDescription = "Copy ${day.getDisplayName(DayTextStyle.FULL, locale)} hours to all enabled days",
                                onClick = {
                                    viewModel.updateEditor(
                                        draft.copy(dayWindows = draft.dayWindows.mapValues { window }),
                                    )
                                },
                            )
                        }
                    }
                }
            }

            if (state.editorError != null) {
                Text(state.editorError, color = BlankMuted, fontSize = 14.sp)
            }

            PrimaryMonoButton(if (state.editorSaving) "Saving" else "Save") {
                if (!state.editorSaving) viewModel.saveEditor()
            }
            OutlinedMonoButton("Cancel") { viewModel.cancelEditor() }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun TimePill(
    label: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ChipFill)
            .border(1.dp, BlankWhite, RoundedCornerShape(10.dp))
            .plainClickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = BlankWhite, fontSize = 14.sp)
    }
}

private fun showTimePicker(
    context: android.content.Context,
    minutes: Int,
    is24Hour: Boolean,
    onPicked: (Int) -> Unit,
) {
    TimePickerDialog(
        context,
        { _, hour, minute -> onPicked(hour * 60 + minute) },
        minutes / 60,
        minutes % 60,
        is24Hour,
    ).show()
}
