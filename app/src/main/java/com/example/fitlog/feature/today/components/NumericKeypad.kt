package com.example.fitlog.feature.today.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.TABULAR_FIGURES
import com.example.fitlog.feature.today.EntryField

private val KeyHeight = 52.dp
private val KeySpacing = 8.dp

@Composable
internal fun NumericKeypad(
    activeField: EntryField,
    onInputDigit: (Char) -> Unit,
    onInputDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClearField: () -> Unit,
    onStepField: (Int) -> Unit,
    onFinish: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val isDark = scheme.surface.luminance() < 0.5f
    val keyContainerColor = if (isDark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest
    val isWeightField = activeField == EntryField.WEIGHT
    val plusLabel = if (isWeightField) "+2.5" else "+1"
    val minusLabel = if (isWeightField) "-2.5" else "-1"
    val keyShapes = ButtonDefaults.shapes(
        shape = MaterialTheme.shapes.large,
        pressedShape = MaterialTheme.shapes.medium,
    )
    val iconKeyShapes = IconButtonDefaults.shapes(
        shape = MaterialTheme.shapes.large,
        pressedShape = MaterialTheme.shapes.medium,
    )
    val keypadNumStyle = MaterialTheme.typography.titleLargeEmphasized.copy(
        fontSize = 22.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = TABULAR_FIGURES,
    )
    val handleDigitInput: (Char) -> Unit = { digit ->
        haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        onInputDigit(digit)
    }
    val handleStepInput: (Int) -> Unit = { direction ->
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onStepField(direction)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(KeySpacing),
    ) {
        // Row 1: 1, 2, 3, +step
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeySpacing),
        ) {
            DigitKey('1', keyContainerColor, keyShapes, keypadNumStyle, handleDigitInput, Modifier.weight(1f))
            DigitKey('2', keyContainerColor, keyShapes, keypadNumStyle, handleDigitInput, Modifier.weight(1f))
            DigitKey('3', keyContainerColor, keyShapes, keypadNumStyle, handleDigitInput, Modifier.weight(1f))
            StepKey(plusLabel, keyShapes, { handleStepInput(1) }, Modifier.weight(1f))
        }

        // Row 2: 4, 5, 6, -step
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeySpacing),
        ) {
            DigitKey('4', keyContainerColor, keyShapes, keypadNumStyle, handleDigitInput, Modifier.weight(1f))
            DigitKey('5', keyContainerColor, keyShapes, keypadNumStyle, handleDigitInput, Modifier.weight(1f))
            DigitKey('6', keyContainerColor, keyShapes, keypadNumStyle, handleDigitInput, Modifier.weight(1f))
            StepKey(minusLabel, keyShapes, { handleStepInput(-1) }, Modifier.weight(1f))
        }

        // Row 3: 7, 8, 9, Backspace
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeySpacing),
        ) {
            DigitKey('7', keyContainerColor, keyShapes, keypadNumStyle, handleDigitInput, Modifier.weight(1f))
            DigitKey('8', keyContainerColor, keyShapes, keypadNumStyle, handleDigitInput, Modifier.weight(1f))
            DigitKey('9', keyContainerColor, keyShapes, keypadNumStyle, handleDigitInput, Modifier.weight(1f))
            val backspaceDesc = stringResource(R.string.today_cd_backspace)
            FilledTonalIconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                    onBackspace()
                },
                shapes = iconKeyShapes,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(KeyHeight)
                    .semantics { contentDescription = backspaceDesc },
            ) {
                Icon(
                    painter = painterResource(R.drawable.backspace_24px),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Row 4: '.', 0, AC, 完成
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(KeySpacing),
        ) {
            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                    onInputDecimal()
                },
                enabled = isWeightField,
                shapes = keyShapes,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = keyContainerColor,
                    contentColor = scheme.onSurface,
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(KeyHeight),
            ) {
                Text(
                    text = ".",
                    style = keypadNumStyle,
                )
            }

            DigitKey('0', keyContainerColor, keyShapes, keypadNumStyle, handleDigitInput, Modifier.weight(1f))

            val clearDesc = stringResource(R.string.common_clear)
            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onClearField()
                },
                shapes = keyShapes,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = scheme.secondaryContainer,
                    contentColor = scheme.primary,
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(KeyHeight)
                    .semantics { contentDescription = clearDesc },
            ) {
                Text(
                    text = stringResource(R.string.keypad_clear),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            val doneDesc = stringResource(R.string.common_done)
            FilledIconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onFinish()
                },
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(KeyHeight)
                    .semantics { contentDescription = doneDesc },
            ) {
                Icon(
                    painter = painterResource(R.drawable.check_24px),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun DigitKey(
    digit: Char,
    containerColor: Color,
    shapes: ButtonShapes,
    textStyle: TextStyle,
    onInputDigit: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = { onInputDigit(digit) },
        shapes = shapes,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = containerColor,
            contentColor = scheme.onSurface,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.height(KeyHeight),
    ) {
        Text(
            text = digit.toString(),
            style = textStyle,
        )
    }
}

@Composable
private fun StepKey(
    label: String,
    shapes: ButtonShapes,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = onClick,
        shapes = shapes,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = scheme.secondaryContainer,
            contentColor = scheme.onSecondaryContainer,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.height(KeyHeight),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = TABULAR_FIGURES),
        )
    }
}

@Preview(name = "数字键盘 - 重量模式", showBackground = true)
@Composable
private fun NumericKeypadPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            Box(modifier = Modifier.padding(16.dp)) {
                NumericKeypad(
                    activeField = EntryField.WEIGHT,
                    onInputDigit = {},
                    onInputDecimal = {},
                    onBackspace = {},
                    onClearField = {},
                    onStepField = {},
                    onFinish = {},
                )
            }
        }
    }
}
