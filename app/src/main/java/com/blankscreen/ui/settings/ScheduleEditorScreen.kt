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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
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
        TimeStepper(
            label = "Start",
            minutes = draft.startMinutes,
            is24Hour = is24Hour,
            locale = locale,
            onChange = { viewModel.updateEditor(draft.copy(startMinutes = it)) },
        )
        Spacer(Modifier.height(12.dp))
        TimeStepper(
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
                text = "Save",
                color = BlankWhite,
                fontSize = 16.sp,
                modifier = Modifier.plainClickable { viewModel.saveEditor() },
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
private fun TimeStepper(
    label: String,
    minutes: Int,
    is24Hour: Boolean,
    locale: Locale,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = BlankWhite, fontSize = 16.sp)
        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "–",
                color = BlankWhite,
                fontSize = 20.sp,
                modifier = Modifier.plainClickable { onChange(wrapMinutes(minutes - 15)) },
            )
            Text(
                text = TimeFormat.minutesLabel(minutes, is24Hour, locale),
                color = BlankWhite,
                fontSize = 16.sp,
            )
            Text(
                text = "+",
                color = BlankWhite,
                fontSize = 20.sp,
                modifier = Modifier.plainClickable { onChange(wrapMinutes(minutes + 15)) },
            )
        }
    }
}

private fun wrapMinutes(value: Int): Int {
    val day = 24 * 60
    return ((value % day) + day) % day
}
