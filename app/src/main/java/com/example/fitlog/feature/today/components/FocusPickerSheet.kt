package com.example.fitlog.feature.today.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.normalizeLookupKey
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogModalBottomSheet
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogSheetLayout
import com.example.fitlog.core.ui.components.FitLogSheetOptionRow
import com.example.fitlog.core.ui.components.FitLogSheetPrimaryButton
import com.example.fitlog.core.ui.components.FitLogSheetSecondaryButton
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusPickerSheet(
    templates: List<TrainingTemplate>,
    initialSelectedFocus: TrainingFocus?,
    exerciseCounts: Map<TrainingTemplateId, Int>,
    onConfirmWithImport: (TrainingFocus) -> Unit,
    onConfirmWithoutImport: (TrainingFocus) -> Unit,
    onManageTemplates: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedFocus by remember(initialSelectedFocus) {
        mutableStateOf(initialSelectedFocus)
    }
    val selectedImportCount = remember(templates, exerciseCounts, selectedFocus) {
        val focus = selectedFocus?.takeIf { !it.isRestDay } ?: return@remember 0
        val matchedTemplate = findMatchingTemplate(templates, focus) ?: return@remember 0
        exerciseCounts[matchedTemplate.id] ?: 0
    }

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
            exerciseCounts = exerciseCounts,
            onSelectFocus = { selectedFocus = it },
        )
    }
}

private fun findMatchingTemplate(
    templates: List<TrainingTemplate>,
    focus: TrainingFocus,
): TrainingTemplate? {
    val key = normalizeLookupKey(focus.tag)
    if (key.isEmpty()) return null
    return templates.firstOrNull { normalizeLookupKey(it.name) == key }
        ?: templates.firstOrNull { template ->
            template.aliases.any { normalizeLookupKey(it) == key }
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
    exerciseCounts: Map<TrainingTemplateId, Int>,
    onSelectFocus: (TrainingFocus) -> Unit,
) {
    val isRestSelected = selectedFocus?.isRestDay == true
    val selectedTemplateId = selectedFocus
        ?.takeIf { !it.isRestDay }
        ?.let { findMatchingTemplate(templates, it)?.id }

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
                        val isSelected = template.id == selectedTemplateId && !isRestSelected
                        val exerciseCount = exerciseCounts[template.id] ?: 0
                        FitLogSheetOptionRow(
                            label = template.name,
                            selected = isSelected,
                            onClick = { onSelectFocus(targetFocus) },
                            badge = {
                                FitLogPill(
                                    text = stringResource(R.string.focus_exercise_count, exerciseCount),
                                )
                            },
                        )
                    }
                }
            }
        }

        FitLogCard {
            FitLogSheetOptionRow(
                label = stringResource(R.string.focus_rest),
                selected = isRestSelected,
                onClick = { onSelectFocus(TrainingFocus.REST) },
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
    val isRest = selectedFocus?.isRestDay == true
    val canImport = selectedFocus != null && !isRest && selectedImportCount > 0
    val ctaText = when {
        isRest -> stringResource(R.string.focus_cta_switch_rest)
        canImport -> stringResource(R.string.focus_cta_switch_and_import)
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

    FitLogSheetSecondaryButton(
        text = stringResource(R.string.focus_cta_switch_only),
        visible = canImport,
        onClick = {
            val target = selectedFocus ?: return@FitLogSheetSecondaryButton
            if (canImport) {
                onConfirmWithoutImport(target)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "训练主题选择面板")
@Composable
private fun FocusPickerSheetPreview() {
    val sampleTemplates = listOf(
        TrainingTemplate(
            id = TrainingTemplateId("chest_triceps"),
            name = stringResource(R.string.focus_chest_triceps),
        ),
        TrainingTemplate(
            id = TrainingTemplateId("back_biceps"),
            name = stringResource(R.string.focus_back_biceps),
        ),
    )
    val sampleCounts = mapOf(
        TrainingTemplateId("chest_triceps") to 4,
        TrainingTemplateId("back_biceps") to 5,
    )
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
                    templates = sampleTemplates,
                    selectedFocus = TrainingFocus.CHEST_TRICEPS,
                    exerciseCounts = sampleCounts,
                    onSelectFocus = {},
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "训练主题选择面板 - 深色")
@Composable
private fun FocusPickerSheetDarkPreview() {
    val sampleTemplates = listOf(
        TrainingTemplate(
            id = TrainingTemplateId("chest_triceps"),
            name = stringResource(R.string.focus_chest_triceps),
        ),
        TrainingTemplate(
            id = TrainingTemplateId("back_biceps"),
            name = stringResource(R.string.focus_back_biceps),
        ),
    )
    val sampleCounts = mapOf(
        TrainingTemplateId("chest_triceps") to 4,
        TrainingTemplateId("back_biceps") to 5,
    )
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
                    templates = sampleTemplates,
                    selectedFocus = TrainingFocus.REST,
                    exerciseCounts = sampleCounts,
                    onSelectFocus = {},
                )
            }
        }
    }
}
