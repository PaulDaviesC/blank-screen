package com.blankscreen.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blankscreen.ui.theme.BlankWhite

@Composable
fun Modifier.plainClickable(onClick: () -> Unit): Modifier =
    plainClickable(onClickLabel = null, onClick = onClick)

@Composable
fun Modifier.plainClickable(
    onClickLabel: String?,
    onClick: () -> Unit,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return this
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .clickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onClickLabel = onClickLabel,
            onClick = onClick,
        )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.plainCombinedClickable(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onLongClickLabel: String = "Pin or unpin favourite",
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return this
        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        .combinedClickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onClick = onClick,
            onLongClick = onLongClick,
            onLongClickLabel = onLongClickLabel,
        )
}

@Composable
fun PlainTextButton(
    label: String,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = BlankWhite,
        fontSize = 18.sp,
        modifier = Modifier
            .plainClickable(onClickLabel = label, onClick = onClick)
            .padding(vertical = 8.dp),
    )
}
