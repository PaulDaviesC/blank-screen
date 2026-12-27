package com.blankscreen.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blankscreen.ui.LauncherUiState
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.TimeFormat
import com.blankscreen.ui.components.BorderedTextField
import com.blankscreen.ui.components.ChipFill
import com.blankscreen.ui.components.HairlineDivider
import com.blankscreen.ui.components.OutlinedMonoButton
import com.blankscreen.ui.components.PrimaryMonoButton
import com.blankscreen.ui.components.SettingsSection
import com.blankscreen.ui.components.StickyScreenHeader
import com.blankscreen.ui.components.plainClickable
import com.blankscreen.ui.theme.BlankBlack
import com.blankscreen.ui.theme.BlankDim
import com.blankscreen.ui.theme.BlankMuted
import com.blankscreen.ui.theme.BlankWhite
import java.time.DayOfWeek
import java.time.format.TextStyle as DayTextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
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
            SettingsSection("Name") {
                Spacer(Modifier.height(8.dp))
                BorderedTextField(
                    value = draft.name,
                    onValueChange = { viewModel.updateEditor(draft.copy(name = it)) },
                    placeholder = "Focus",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }

            SettingsSection("Days") {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DayOfWeek.entries.forEach { day ->
                        val selected = day in draft.daysOfWeek
                        Text(
                            text = day.getDisplayName(DayTextStyle.SHORT, locale),
                            color = if (selected) BlankBlack else BlankDim,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (selected) BlankWhite else ChipFill)
                                .border(
                                    1.dp,
                                    if (selected) BlankWhite else BlankDim,
                                    RoundedCornerShape(999.dp),
                                )
                                .plainClickable {
                                    val next = draft.daysOfWeek.toMutableSet()
                                    if (selected) next.remove(day) else next.add(day)
                                    viewModel.updateEditor(draft.copy(daysOfWeek = next))
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            SettingsSection("Time") {
                TimeEditor(
                    label = "Start",
                    minutes = draft.startMinutes,
                    is24Hour = is24Hour,
                    locale = locale,
                    onChange = { viewModel.updateEditor(draft.copy(startMinutes = it)) },
                )
                HairlineDivider()
                TimeEditor(
                    label = "End",
                    minutes = draft.endMinutes,
                    is24Hour = is24Hour,
                    locale = locale,
                    onChange = { viewModel.updateEditor(draft.copy(endMinutes = it)) },
                )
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
private fun TimeEditor(
    label: String,
    minutes: Int,
    is24Hour: Boolean,
    locale: Locale,
    onChange: (Int) -> Unit,
) {
    val hour24 = minutes / 60
    val minute = minutes % 60
    val isPm = hour24 >= 12
    val hour12 = when (val h = hour24 % 12) {
        0 -> 12
        else -> h
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = BlankWhite, fontSize = 16.sp)
            Text(
                text = TimeFormat.minutesLabel(minutes, is24Hour, locale),
                color = BlankMuted,
                fontSize = 14.sp,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NumberField(
                value = if (is24Hour) hour24 else hour12,
                range = if (is24Hour) 0..23 else 1..12,
                modifier = Modifier.width(72.dp),
                onValue = { hour ->
                    val nextHour = if (is24Hour) hour else toHour24(hour, isPm)
                    onChange(nextHour * 60 + minute)
                },
            )
            Text(":", color = BlankWhite, fontSize = 18.sp)
            NumberField(
                value = minute,
                range = 0..59,
                pad = true,
                modifier = Modifier.width(72.dp),
                onValue = { nextMinute -> onChange(hour24 * 60 + nextMinute) },
            )
            if (!is24Hour) {
                Text(
                    text = if (isPm) "PM" else "AM",
                    color = BlankBlack,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(BlankWhite)
                        .plainClickable {
                            val nextHour = if (isPm) hour24 - 12 else hour24 + 12
                            onChange(nextHour.coerceIn(0, 23) * 60 + minute)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun NumberField(
    value: Int,
    range: IntRange,
    modifier: Modifier = Modifier,
    pad: Boolean = false,
    onValue: (Int) -> Unit,
) {
    BorderedTextField(
        value = if (pad) value.toString().padStart(2, '0') else value.toString(),
        onValueChange = { next ->
            val digits = next.filter { it.isDigit() }.take(2)
            digits.toIntOrNull()?.let { parsed ->
                if (parsed in range) onValue(parsed)
            }
        },
        placeholder = "00",
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
        keyboardType = KeyboardType.Number,
    )
}

private fun toHour24(hour12: Int, isPm: Boolean): Int {
    val normalized = hour12.coerceIn(1, 12)
    return when {
        normalized == 12 && !isPm -> 0
        normalized == 12 && isPm -> 12
        isPm -> normalized + 12
        else -> normalized
    }
}
