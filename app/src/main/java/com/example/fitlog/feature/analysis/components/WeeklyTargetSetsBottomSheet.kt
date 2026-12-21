package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogModalBottomSheet
import com.example.fitlog.core.ui.components.FitLogSegmentedControl
import com.example.fitlog.core.ui.components.FitLogSheetPrimaryButton
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.core.vault.AnalysisPreferences

private val WeeklyTargetPresets = listOf(40, 50, 60, 70)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyTargetSetsBottomSheet(
    selectedSets: Int,
    recentFourWeekAverageSets: Int? = null,
    onSaveSets: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val textFieldState = rememberTextFieldState(initialText = selectedSets.toString())
    val parsedValue = textFieldState.text.toString().toIntOrNull()
    val validValue = parsedValue?.takeIf {
        it in AnalysisPreferences.MIN_WEEKLY_TARGET_SETS..AnalysisPreferences.MAX_WEEKLY_TARGET_SETS
    }
    val canDecrement = (parsedValue ?: selectedSets) > AnalysisPreferences.MIN_WEEKLY_TARGET_SETS
    val canIncrement = (parsedValue ?: selectedSets) < AnalysisPreferences.MAX_WEEKLY_TARGET_SETS
    val subtitle = if (recentFourWeekAverageSets != null) {
        stringResource(R.string.analysis_weekly_target_subtitle_with_avg, recentFourWeekAverageSets)
    } else {
        stringResource(R.string.analysis_weekly_target_subtitle)
    }

    fun stepBy(delta: Int) {
        val base = parsedValue ?: selectedSets
        val next = (base + delta).coerceIn(
            AnalysisPreferences.MIN_WEEKLY_TARGET_SETS,
            AnalysisPreferences.MAX_WEEKLY_TARGET_SETS,
        )
        textFieldState.setTextAndPlaceCursorAtEnd(next.toString())
    }

    FitLogModalBottomSheet(
        title = stringResource(R.string.analysis_weekly_target_sheet_title),
        onDismissRequest = onDismiss,
        footer = {
            FitLogSheetPrimaryButton(
                text = stringResource(R.string.analysis_weekly_target_save),
                enabled = validValue != null,
                onClick = { validValue?.let(onSaveSets) },
            )
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.tabular,
                color = colors.inkSub,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            FitLogCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(
                        onClick = { stepBy(-1) },
                        enabled = canDecrement,
                        shape = MaterialTheme.shapes.medium,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = colors.stone,
                            contentColor = colors.ink,
                            disabledContainerColor = colors.stone.copy(alpha = 0.5f),
                            disabledContentColor = colors.inkMuted,
                        ),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.remove_24px),
                            contentDescription = stringResource(R.string.analysis_cd_decrease_target),
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BasicTextField(
                            state = textFieldState,
                            inputTransformation = InputTransformation {
                                val chars = asCharSequence()
                                if (chars.length > 3 || chars.any { !it.isDigit() }) {
                                    revertAllChanges()
                                }
                            },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = MaterialTheme.typography.displaySmall.tabular.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.ink,
                                textAlign = TextAlign.Center,
                            ),
                            cursorBrush = SolidColor(colors.primary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                            ),
                            onKeyboardAction = { validValue?.let(onSaveSets) },
                            modifier = Modifier.widthIn(min = 56.dp, max = 96.dp),
                        )
                        Text(
                            text = stringResource(R.string.analysis_weekly_target_unit_per_week),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSub,
                        )
                    }

                    FilledTonalIconButton(
                        onClick = { stepBy(1) },
                        enabled = canIncrement,
                        shape = MaterialTheme.shapes.medium,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = colors.stone,
                            contentColor = colors.ink,
                            disabledContainerColor = colors.stone.copy(alpha = 0.5f),
                            disabledContentColor = colors.inkMuted,
                        ),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.add_24px),
                            contentDescription = stringResource(R.string.analysis_cd_increase_target),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            if (validValue == null) {
                Text(
                    text = stringResource(
                        R.string.analysis_weekly_target_range_hint,
                        AnalysisPreferences.MIN_WEEKLY_TARGET_SETS,
                        AnalysisPreferences.MAX_WEEKLY_TARGET_SETS,
                    ),
                    style = MaterialTheme.typography.labelSmall.tabular,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            FitLogSegmentedControl(
                items = WeeklyTargetPresets,
                selectedItem = parsedValue?.takeIf { it in WeeklyTargetPresets },
                onSelectItem = { preset ->
                    textFieldState.setTextAndPlaceCursorAtEnd(preset.toString())
                },
                label = { preset ->
                    stringResource(R.string.analysis_muscle_sets_count, preset)
                },
                height = 44.dp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
