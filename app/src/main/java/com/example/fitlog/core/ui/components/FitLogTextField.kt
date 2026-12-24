package com.example.fitlog.core.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import kotlinx.coroutines.flow.distinctUntilChanged

private val SingleLineControlFilter = InputTransformation {
    val chars = asCharSequence()
    for (i in chars.length - 1 downTo 0) {
        val ch = chars[i]
        if (ch == '\n' || ch == '\r' || ch == '\t' || ch.isISOControl()) {
            replace(i, i + 1, "")
        }
    }
}

@Composable
fun FitLogTextField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Done,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    onDone: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    FitLogCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
    ) {
        FitLogInlineTextField(
            state = state,
            placeholder = placeholder,
            imeAction = imeAction,
            keyboardType = keyboardType,
            onDone = onDone,
            leading = leading,
            trailing = trailing,
        )
    }
}

@Composable
fun FitLogInlineTextField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Done,
    keyboardType: androidx.compose.ui.text.input.KeyboardType = androidx.compose.ui.text.input.KeyboardType.Text,
    onDone: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = FitLogTokens.colors

    BasicTextField(
        state = state,
        inputTransformation = SingleLineControlFilter,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.ink),
        cursorBrush = SolidColor(colors.primary),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction,
        ),
        onKeyboardAction = { performDefaultAction ->
            if (onDone != null) {
                onDone()
            } else {
                performDefaultAction()
            }
        },
        decorator = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(
                        start = if (leading != null) 12.dp else 16.dp,
                        end = if (trailing != null) 4.dp else 16.dp,
                    ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leading?.invoke()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
                trailing?.invoke()
            }
        },
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun FitLogSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchState = rememberTextFieldState(initialText = query)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)

    LaunchedEffect(searchState) {
        snapshotFlow { searchState.text.toString() }
            .distinctUntilChanged()
            .collect { currentOnQueryChange(it) }
    }

    LaunchedEffect(query) {
        if (searchState.text.toString() != query) {
            searchState.edit { replace(0, length, query) }
        }
    }

    FitLogTextField(
        state = searchState,
        placeholder = placeholder,
        modifier = modifier,
        imeAction = ImeAction.Search,
        onDone = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        },
        leading = {
            Icon(
                painter = painterResource(R.drawable.search_24px),
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size(18.dp),
            )
        },
        trailing = if (searchState.text.isNotEmpty()) {
            {
                IconButton(onClick = { searchState.clearText() }) {
                    Icon(
                        painter = painterResource(R.drawable.close_24px),
                        contentDescription = stringResource(R.string.common_clear),
                        tint = colors.inkMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        } else {
            null
        },
    )
}

@Composable
fun FitLogInputHelperRow(
    normalizedLength: Int,
    maxLength: Int,
    errorMessage: String?,
    modifier: Modifier = Modifier,
) {
    val showCounter = normalizedLength >= (maxLength - 4).coerceAtLeast(1) || normalizedLength > maxLength
    if (errorMessage == null && !showCounter) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) {
            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        if (showCounter) {
            Text(
                text = "$normalizedLength/$maxLength",
                style = MaterialTheme.typography.labelSmall.tabular,
                color = if (normalizedLength > maxLength) {
                    MaterialTheme.colorScheme.error
                } else {
                    FitLogTokens.colors.inkMuted
                },
            )
        }
    }
}

fun Modifier.clearFocusOnOutsideTap(): Modifier = composed {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    pointerInput(focusManager, keyboardController) {
        detectTapGestures(
            onTap = {
                focusManager.clearFocus(force = true)
                keyboardController?.hide()
            },
        )
    }
}
