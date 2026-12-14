package com.example.fitlog.feature.today.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogModalBottomSheet
import com.example.fitlog.core.ui.components.FitLogSheetLayout
import com.example.fitlog.core.ui.components.FitLogSheetOptionRow
import com.example.fitlog.core.ui.components.FitLogSheetPrimaryButton
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusPickerSheet(
    templates: List<TrainingTemplate>,
    selectedFocus: TrainingFocus?,
    selectedImportCount: Int,
    onPreviewFocus: (TrainingFocus) -> Unit,
    onConfirmWithImport: (TrainingFocus) -> Unit,
    onConfirmWithoutImport: (TrainingFocus) -> Unit,
    onManageTemplates: () -> Unit,
    onDismiss: () -> Unit,
) {
    FitLogModalBottomSheet(
        title = stringResource(R.string.focus_picker_title),
        onDismissRequest = onDismiss,
        headerAction = { FocusPickerHeaderAction(onClick = onManageTemplates) },
        footer = {
            SheetActions(
                selectedFocus = selectedFocus,
                selectedImportCount = selectedImportCount,
                onConfirmWithImport = onConfirmWithImport,
                onConfirmWithoutImport = onConfirmWithoutImport,
            )
        },
    ) {
        FocusPickerBody(
            templates = templates,
            selectedFocus = selectedFocus,
            onPreviewFocus = onPreviewFocus,
        )
    }
}

@Composable
private fun FocusPickerHeaderAction(onClick: () -> Unit) {
    FitLogFloatingIconButton(
        onClick = onClick,
    ) {
        Icon(
            painter = painterResource(R.drawable.tune_24px),
            contentDescription = stringResource(R.string.template_manage_title),
        )
    }
}

@Composable
private fun FocusPickerBody(
    templates: List<TrainingTemplate>,
    selectedFocus: TrainingFocus?,
    onPreviewFocus: (TrainingFocus) -> Unit,
) {
    val isRestSelected = selectedFocus?.isRestDay == true

    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (templates.isNotEmpty()) {
            FitLogCard {
                Column {
                    templates.forEachIndexed { index, template ->
                        if (index > 0) {
                            FitLogDivider()
                        }
                        val targetFocus = TrainingFocus.fromTag(template.name)
                            ?: TrainingFocus.Custom(template.name)
                        val isSelected = selectedFocus?.tag == targetFocus.tag && !isRestSelected
                        FitLogSheetOptionRow(
                            label = template.name,
                            selected = isSelected,
                            onClick = { onPreviewFocus(targetFocus) },
                        )
                    }
                }
            }
        }

        FitLogCard {
            FitLogSheetOptionRow(
                label = stringResource(R.string.focus_rest),
                selected = isRestSelected,
                onClick = { onPreviewFocus(TrainingFocus.REST) },
                leading = {
                    Icon(
                        painter = painterResource(R.drawable.bedtime_24px),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun ColumnScope.SheetActions(
    selectedFocus: TrainingFocus?,
    selectedImportCount: Int,
    onConfirmWithImport: (TrainingFocus) -> Unit,
    onConfirmWithoutImport: (TrainingFocus) -> Unit,
) {
    val colors = FitLogTokens.colors
    val motion = MaterialTheme.motionScheme
    val isRest = selectedFocus?.isRestDay == true
    val canImport = selectedFocus != null && !isRest && selectedImportCount > 0
    val ctaText = when {
        isRest -> stringResource(R.string.focus_cta_switch_rest)
        canImport -> stringResource(R.string.focus_cta_switch_and_import, selectedImportCount)
        else -> stringResource(R.string.common_done)
    }

    FitLogSheetPrimaryButton(
        text = ctaText,
        enabled = selectedFocus != null,
        onClick = {
            val target = selectedFocus ?: return@FitLogSheetPrimaryButton
            if (canImport) {
                onConfirmWithImport(target)
            } else {
                onConfirmWithoutImport(target)
            }
        },
        leadingIcon = if (canImport) {
            {
                Icon(
                    painter = painterResource(R.drawable.add_2_24px),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        } else {
            null
        },
    )

    val secondaryAlpha by animateFloatAsState(
        targetValue = if (canImport) 1f else 0f,
        animationSpec = motion.fastEffectsSpec(),
        label = "focus_secondary_cta_alpha",
    )

    TextButton(
        onClick = {
            val target = selectedFocus ?: return@TextButton
            onConfirmWithoutImport(target)
        },
        enabled = canImport,
        shape = ButtonDefaults.textShape,
        colors = ButtonDefaults.textButtonColors(
            contentColor = colors.inkSub,
        ),
        contentPadding = ButtonDefaults.contentPaddingFor(
            ButtonDefaults.ExtraSmallContainerHeight,
        ),
        modifier = Modifier
            .padding(top = 8.dp)
            .heightIn(min = ButtonDefaults.ExtraSmallContainerHeight)
            .graphicsLayer { alpha = secondaryAlpha },
    ) {
        Text(
            text = stringResource(R.string.focus_cta_switch_only),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "训练主题选择面板")
@Composable
private fun FocusPickerSheetPreview() {
    FitLogTheme {
        Surface(
            shape = BottomSheetDefaults.ExpandedShape,
            color = FitLogTokens.colors.paperBg,
        ) {
            FitLogSheetLayout(
                title = stringResource(R.string.focus_picker_title),
                showDragHandle = true,
                headerAction = { FocusPickerHeaderAction(onClick = {}) },
                footer = {
                    SheetActions(
                        selectedFocus = TrainingFocus.CHEST_TRICEPS,
                        selectedImportCount = 4,
                        onConfirmWithImport = {},
                        onConfirmWithoutImport = {},
                    )
                },
            ) {
                FocusPickerBody(
                    templates = emptyList(),
                    selectedFocus = TrainingFocus.CHEST_TRICEPS,
                    onPreviewFocus = {},
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "训练主题选择面板 - 深色")
@Composable
private fun FocusPickerSheetDarkPreview() {
    FitLogTheme(darkTheme = true) {
        Surface(
            shape = BottomSheetDefaults.ExpandedShape,
            color = FitLogTokens.colors.paperBg,
        ) {
            FitLogSheetLayout(
                title = stringResource(R.string.focus_picker_title),
                showDragHandle = true,
                headerAction = { FocusPickerHeaderAction(onClick = {}) },
                footer = {
                    SheetActions(
                        selectedFocus = TrainingFocus.REST,
                        selectedImportCount = 0,
                        onConfirmWithImport = {},
                        onConfirmWithoutImport = {},
                    )
                },
            ) {
                FocusPickerBody(
                    templates = emptyList(),
                    selectedFocus = TrainingFocus.REST,
                    onPreviewFocus = {},
                )
            }
        }
    }
}
