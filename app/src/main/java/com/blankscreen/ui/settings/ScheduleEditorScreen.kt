package com.blankscreen.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blankscreen.ui.LauncherUiState
import com.blankscreen.ui.LauncherViewModel
import com.blankscreen.ui.TimeFormat
import com.blankscreen.ui.components.plainClickable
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 20.dp),
    ) {
        Text("Schedule", color = BlankWhite, fontSize = 22.sp)
        Spacer(Modifier.height(20.dp))

        Text("Name", color = BlankDim, fontSize = 13.sp)
        BasicTextField(
            value = draft.name,
            onValueChange = { viewModel.updateEditor(draft.copy(name = it)) },
            singleLine = true,
            cursorBrush = SolidColor(BlankWhite),
            textStyle = TextStyle(color = BlankWhite, fontSize = 18.sp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            decorationBox = { inner ->
                if (draft.name.isEmpty()) {
                    Text("Focus", color = BlankDim, fontSize = 18.sp)
                }
                inner()
            },
        )

        Spacer(Modifier.height(12.dp))
        Text("Days", color = BlankDim, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DayOfWeek.entries.forEach { day ->
                val selected = day in draft.daysOfWeek
                Text(
                    text = day.getDisplayName(DayTextStyle.SHORT, locale),
                    color = if (selected) BlankWhite else BlankDim,
                    fontSize = 14.sp,
                    modifier = Modifier.plainClickable {
                        val next = draft.daysOfWeek.toMutableSet()
                        if (selected) next.remove(day) else next.add(day)
                        viewModel.updateEditor(draft.copy(daysOfWeek = next))
                    },
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        TimeEditor(
            label = "Start",
            minutes = draft.startMinutes,
            is24Hour = is24Hour,
            locale = locale,
            onChange = { viewModel.updateEditor(draft.copy(startMinutes = it)) },
        )
        Spacer(Modifier.height(12.dp))
        TimeEditor(
            label = "End",
            minutes = draft.endMinutes,
            is24Hour = is24Hour,
            locale = locale,
            onChange = { viewModel.updateEditor(draft.copy(endMinutes = it)) },
        )

        if (state.editorError != null) {
            Spacer(Modifier.height(16.dp))
            Text(state.editorError, color = BlankMuted, fontSize = 14.sp)
        }

        Spacer(Modifier.height(28.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Text(
                text = if (state.editorSaving) "Saving" else "Save",
                color = if (state.editorSaving) BlankDim else BlankWhite,
                fontSize = 16.sp,
                modifier = Modifier.plainClickable {
                    if (!state.editorSaving) viewModel.saveEditor()
                },
            )
            Text(
                text = "Cancel",
                color = BlankMuted,
                fontSize = 16.sp,
                modifier = Modifier.plainClickable { viewModel.cancelEditor() },
            )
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
    var editing by remember { mutableStateOf(false) }
    val hour24 = minutes / 60
    val minute = minutes % 60
    val isPm = hour24 >= 12
    val hour12 = when (val h = hour24 % 12) {
        0 -> 12
        else -> h
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = BlankWhite, fontSize = 16.sp)
            Text(
                text = TimeFormat.minutesLabel(minutes, is24Hour, locale),
                color = BlankWhite,
                fontSize = 16.sp,
                modifier = Modifier.plainClickable { editing = !editing },
            )
        }
        if (editing) {
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumberField(
                    value = if (is24Hour) hour24 else hour12,
                    range = if (is24Hour) 0..23 else 1..12,
                    onValue = { hour ->
                        val nextHour = if (is24Hour) {
                            hour
                        } else {
                            toHour24(hour, isPm)
                        }
                        onChange(nextHour * 60 + minute)
                    },
                )
                Text(":", color = BlankWhite, fontSize = 16.sp)
                NumberField(
                    value = minute,
                    range = 0..59,
                    pad = true,
                    onValue = { nextMinute -> onChange(hour24 * 60 + nextMinute) },
                )
                if (!is24Hour) {
                    Text(
                        text = if (isPm) "PM" else "AM",
                        color = BlankWhite,
                        fontSize = 16.sp,
                        modifier = Modifier.plainClickable {
                            val nextHour = if (isPm) hour24 - 12 else hour24 + 12
                            onChange(nextHour.coerceIn(0, 23) * 60 + minute)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberField(
    value: Int,
    range: IntRange,
    pad: Boolean = false,
    onValue: (Int) -> Unit,
) {
    var text by remember(value) { mutableStateOf(if (pad) value.toString().padStart(2, '0') else value.toString()) }
    BasicTextField(
        value = text,
        onValueChange = { next ->
            val digits = next.filter { it.isDigit() }.take(2)
            text = digits
            digits.toIntOrNull()?.let { parsed ->
                if (parsed in range) onValue(parsed)
            }
        },
        singleLine = true,
        cursorBrush = SolidColor(BlankWhite),
        textStyle = TextStyle(color = BlankWhite, fontSize = 18.sp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.padding(vertical = 4.dp),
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
