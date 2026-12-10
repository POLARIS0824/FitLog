package com.example.fitlog.feature.today.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.today.EntryField

private val KeyHeight = 44.dp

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
    val isWeightField = activeField == EntryField.WEIGHT
    val plusLabel = if (isWeightField) "+2.5" else "+1"
    val minusLabel = if (isWeightField) "-2.5" else "-1"

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Row 1: 1, 2, 3, +step
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DigitKey('1', onInputDigit, Modifier.weight(1f))
            DigitKey('2', onInputDigit, Modifier.weight(1f))
            DigitKey('3', onInputDigit, Modifier.weight(1f))
            StepKey(plusLabel, { onStepField(1) }, Modifier.weight(1f))
        }

        // Row 2: 4, 5, 6, -step
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DigitKey('4', onInputDigit, Modifier.weight(1f))
            DigitKey('5', onInputDigit, Modifier.weight(1f))
            DigitKey('6', onInputDigit, Modifier.weight(1f))
            StepKey(minusLabel, { onStepField(-1) }, Modifier.weight(1f))
        }

        // Row 3: 7, 8, 9, Backspace
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DigitKey('7', onInputDigit, Modifier.weight(1f))
            DigitKey('8', onInputDigit, Modifier.weight(1f))
            DigitKey('9', onInputDigit, Modifier.weight(1f))
            FilledTonalIconButton(
                onClick = onBackspace,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = FitLogTokens.colors.card,
                    contentColor = scheme.onSurfaceVariant,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(KeyHeight)
                    .semantics { contentDescription = "退格" },
            ) {
                Icon(
                    painter = painterResource(R.drawable.backspace_24px),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Row 4: '.', 0, 清零, 完成
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilledTonalButton(
                onClick = onInputDecimal,
                enabled = isWeightField,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = FitLogTokens.colors.card,
                    contentColor = scheme.onSurface,
                    disabledContainerColor = FitLogTokens.colors.cardInset,
                    disabledContentColor = scheme.outline,
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(KeyHeight),
            ) {
                Text(
                    text = ".",
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            DigitKey('0', onInputDigit, Modifier.weight(1f))

            FilledTonalButton(
                onClick = onClearField,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = FitLogTokens.colors.card,
                    contentColor = scheme.onSurfaceVariant,
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(KeyHeight),
            ) {
                Text(
                    text = "清零",
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            Button(
                onClick = onFinish,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                ),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(KeyHeight),
            ) {
                Icon(
                    painter = painterResource(R.drawable.check_24px),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "完成",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Composable
private fun DigitKey(
    digit: Char,
    onInputDigit: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = { onInputDigit(digit) },
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = FitLogTokens.colors.card,
            contentColor = scheme.onSurface,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.height(KeyHeight),
    ) {
        Text(
            text = digit.toString(),
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

@Composable
private fun StepKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = scheme.secondaryContainer,
            contentColor = scheme.onSecondaryContainer,
        ),
        contentPadding = PaddingValues(0.dp),
        modifier = modifier.height(KeyHeight),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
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
