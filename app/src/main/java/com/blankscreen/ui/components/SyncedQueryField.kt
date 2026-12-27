package com.blankscreen.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.blankscreen.ui.theme.BlankDim
import com.blankscreen.ui.theme.BlankWhite

@Composable
fun SyncedQueryField(
    query: String,
    resetNonce: Int,
    placeholder: String,
    fontSize: TextUnit,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onSearch: (() -> Unit)? = null,
) {
    var field by remember { mutableStateOf(TextFieldValue(query, TextRange(query.length))) }

    LaunchedEffect(resetNonce) {
        field = TextFieldValue(query, TextRange(query.length))
    }
    LaunchedEffect(query) {
        if (query != field.text) {
            field = TextFieldValue(query, TextRange(query.length))
        }
    }

    BasicTextField(
        value = field,
        onValueChange = { next ->
            field = next
            onQueryChange(next.text)
        },
        singleLine = true,
        cursorBrush = SolidColor(BlankWhite),
        textStyle = TextStyle(color = BlankWhite, fontSize = fontSize),
        keyboardOptions = KeyboardOptions(imeAction = if (onSearch != null) ImeAction.Search else ImeAction.Default),
        keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
        modifier = modifier
            .fillMaxWidth()
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .padding(vertical = 8.dp),
        decorationBox = { inner ->
            if (field.text.isEmpty()) {
                Text(placeholder, color = BlankDim, fontSize = fontSize)
            }
            inner()
        },
    )
}
