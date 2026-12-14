package com.example.fitlog.feature.today.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

private class StringHolder(var value: String)

@Composable
fun NoteArea(
    text: String,
    onTextChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val textFieldState = rememberTextFieldState(initialText = text)
    val lastEmittedText = remember { StringHolder(text) }
    val latestOnTextChange by rememberUpdatedState(onTextChange)
    val latestOnFocusChanged by rememberUpdatedState(onFocusChanged)
    val noteEditorDescription = stringResource(R.string.today_cd_note_editor)
    val noteTextStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = 16.sp,
        lineHeight = 26.sp,
        color = colors.ink,
    )

    SideEffect(text) {
        if ((text != lastEmittedText.value) && (textFieldState.text.toString() != text)) {
            lastEmittedText.value = text
            textFieldState.setTextAndPlaceCursorAtEnd(text)
        }
    }

    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .collect { current ->
                if (current != lastEmittedText.value) {
                    lastEmittedText.value = current
                    latestOnTextChange(current)
                }
            }
    }

    BasicTextField(
        state = textFieldState,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .onFocusChanged { latestOnFocusChanged(it.isFocused) }
            .semantics {
                contentDescription = noteEditorDescription
            },
        textStyle = noteTextStyle,
        cursorBrush = SolidColor(colors.primary),
        lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 4),
        decorator = { innerTextField ->
            Box(modifier = Modifier.fillMaxWidth()) {
                if (textFieldState.text.isEmpty()) {
                    Text(
                        text = stringResource(R.string.today_note_placeholder),
                        style = noteTextStyle.copy(color = colors.inkMuted),
                    )
                }
                innerTextField()
            }
        },
    )
}

@Preview(name = "随记区 - 空状态", showBackground = true, locale = "zh-rCN")
@Composable
private fun NoteAreaEmptyPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            NoteArea(
                text = "",
                onTextChange = {},
                onFocusChanged = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "随记区 - 含内容", showBackground = true, locale = "zh-rCN")
@Composable
private fun NoteAreaFilledPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            NoteArea(
                text = "肩部热身充分，推举节奏稳定。",
                onTextChange = {},
                onFocusChanged = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(
    name = "随记区 - 暗色模式",
    showBackground = true,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun NoteAreaDarkPreview() {
    FitLogTheme(darkTheme = true) {
        Surface(color = FitLogTokens.colors.paperBg) {
            NoteArea(
                text = "",
                onTextChange = {},
                onFocusChanged = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
