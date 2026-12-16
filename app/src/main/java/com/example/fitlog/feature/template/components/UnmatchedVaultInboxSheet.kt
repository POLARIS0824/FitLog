package com.example.fitlog.feature.template.components

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.ui.components.FitLogBackButton
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogCardActionRow
import com.example.fitlog.core.ui.components.FitLogConfirmDialog
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogMultiPageModalBottomSheet
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogSearchField
import com.example.fitlog.core.ui.components.FitLogSheetDragHandle
import com.example.fitlog.core.ui.components.FitLogSheetLayout
import com.example.fitlog.core.ui.components.FitLogSheetOptionRow
import com.example.fitlog.core.ui.components.FitLogSheetPageTransition
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.vault.CatalogSearchMatcher
import com.example.fitlog.core.vault.UnmatchedVaultItem
import com.example.fitlog.core.vault.VaultUnmatchedReport

private sealed interface SelectedUnmatchedTarget {
    val item: UnmatchedVaultItem

    data class Exercise(override val item: UnmatchedVaultItem) : SelectedUnmatchedTarget
    data class FocusTag(override val item: UnmatchedVaultItem) : SelectedUnmatchedTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnmatchedVaultInboxSheet(
    report: VaultUnmatchedReport?,
    exercises: List<ExerciseDefinition>,
    templates: List<TrainingTemplate>,
    isScanning: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    onRescan: () -> Unit,
    onBindExerciseAlias: (rawName: String, targetExerciseId: ExerciseId) -> Unit,
    onCreateExercise: (rawName: String) -> Unit,
    onBindTagAlias: (rawTag: String, targetTemplateId: TrainingTemplateId) -> Unit,
    onCreateTemplate: (rawTag: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTarget by remember { mutableStateOf<SelectedUnmatchedTarget?>(null) }
    var pendingCreateConfirmation by remember { mutableStateOf<SelectedUnmatchedTarget?>(null) }

    BackHandler(enabled = selectedTarget != null) {
        selectedTarget = null
    }

    pendingCreateConfirmation?.let { pending ->
        val isExercise = pending is SelectedUnmatchedTarget.Exercise
        FitLogConfirmDialog(
            title = stringResource(
                if (isExercise) {
                    R.string.unmatched_inbox_confirm_create_exercise_title
                } else {
                    R.string.unmatched_inbox_confirm_create_template_title
                },
                pending.item.rawName,
            ),
            message = stringResource(
                if (isExercise) {
                    R.string.unmatched_inbox_confirm_create_exercise_message
                } else {
                    R.string.unmatched_inbox_confirm_create_template_message
                },
                pending.item.rawName,
            ),
            confirmLabel = stringResource(R.string.unmatched_inbox_confirm_create_action),
            dismissLabel = stringResource(R.string.common_cancel),
            onConfirm = {
                if (!isSubmitting) {
                    if (isExercise) {
                        onCreateExercise(pending.item.rawName)
                    } else {
                        onCreateTemplate(pending.item.rawName)
                    }
                    pendingCreateConfirmation = null
                    selectedTarget = null
                }
            },
            onDismiss = { pendingCreateConfirmation = null },
        )
    }

    FitLogMultiPageModalBottomSheet(
        currentPage = selectedTarget,
        isForwardTransition = { from, to -> from == null && to != null },
        onDismissRequest = onDismiss,
    ) { pageTarget ->
        UnmatchedVaultInboxSheetPage(
            activeTarget = pageTarget,
            report = report,
            exercises = exercises,
            templates = templates,
            isScanning = isScanning,
            isSubmitting = isSubmitting,
            errorMessage = errorMessage,
            onSelectTarget = { selectedTarget = it },
            onBackToList = { selectedTarget = null },
            onRequestCreate = { pendingCreateConfirmation = it },
            onRescan = onRescan,
            onBindExerciseAlias = { rawName, targetId ->
                onBindExerciseAlias(rawName, targetId)
                selectedTarget = null
            },
            onBindTagAlias = { rawTag, targetId ->
                onBindTagAlias(rawTag, targetId)
                selectedTarget = null
            },
        )
    }
}

@Composable
private fun UnmatchedVaultInboxSheetPage(
    activeTarget: SelectedUnmatchedTarget?,
    report: VaultUnmatchedReport?,
    exercises: List<ExerciseDefinition>,
    templates: List<TrainingTemplate>,
    isScanning: Boolean,
    isSubmitting: Boolean,
    errorMessage: String?,
    onSelectTarget: (SelectedUnmatchedTarget) -> Unit,
    onBackToList: () -> Unit,
    onRequestCreate: (SelectedUnmatchedTarget) -> Unit,
    onRescan: () -> Unit,
    onBindExerciseAlias: (rawName: String, targetExerciseId: ExerciseId) -> Unit,
    onBindTagAlias: (rawTag: String, targetTemplateId: TrainingTemplateId) -> Unit,
) {
    val colors = FitLogTokens.colors
    var searchQuery by remember(activeTarget) { mutableStateOf("") }

    val unmatchedExercises = report?.unmatchedExercises.orEmpty()
    val unmatchedFocusTags = report?.unmatchedFocusTags.orEmpty()
    val isEmpty = unmatchedExercises.isEmpty() && unmatchedFocusTags.isEmpty()

    if (activeTarget != null) {
        val isExercise = activeTarget is SelectedUnmatchedTarget.Exercise
        val filteredExercises = remember(exercises, searchQuery, isExercise) {
            if (!isExercise) {
                emptyList()
            } else if (searchQuery.isBlank()) {
                exercises
            } else {
                CatalogSearchMatcher.searchExercises(exercises, searchQuery)
            }
        }
        val filteredTemplates = remember(templates, searchQuery, isExercise) {
            if (isExercise) {
                emptyList()
            } else if (searchQuery.isBlank()) {
                templates
            } else {
                CatalogSearchMatcher.searchTemplates(templates, searchQuery)
            }
        }

        FitLogSheetLayout(
            title = activeTarget.item.rawName,
            showDragHandle = false,
            includeInsets = false,
            headerLeading = {
                FitLogBackButton(onClick = onBackToList)
            },
            headerAction = {
                FitLogPill(
                    text = stringResource(
                        R.string.unmatched_inbox_occurrence_count,
                        activeTarget.item.occurrenceCount,
                    ),
                )
            },
            footer = {
                FitLogCard {
                    FitLogCardActionRow(
                        label = stringResource(
                            if (isExercise) {
                                R.string.unmatched_inbox_create_exercise_action
                            } else {
                                R.string.unmatched_inbox_create_template_action
                            },
                        ),
                        onClick = {
                            if (!isSubmitting) {
                                onRequestCreate(activeTarget)
                            }
                        },
                    )
                }
            },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (errorMessage != null) {
                    FitLogErrorBanner(message = errorMessage)
                }

                Text(
                    text = stringResource(
                        if (isExercise) {
                            R.string.unmatched_inbox_pick_exercise_target
                        } else {
                            R.string.unmatched_inbox_pick_template_target
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkMuted,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                FitLogSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = stringResource(
                        if (isExercise) {
                            R.string.unmatched_inbox_search_exercise_hint
                        } else {
                            R.string.unmatched_inbox_search_template_hint
                        },
                    ),
                )

                FitLogCard {
                    if (isExercise) {
                        if (filteredExercises.isEmpty()) {
                            Text(
                                text = stringResource(R.string.exercise_library_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 20.dp),
                            )
                        } else {
                            Column(modifier = Modifier.selectableGroup()) {
                                filteredExercises.forEachIndexed { index, target ->
                                    if (index > 0) {
                                        FitLogDivider()
                                    }
                                    FitLogSheetOptionRow(
                                        label = target.canonicalName,
                                        selected = false,
                                        onClick = {
                                            if (!isSubmitting) {
                                                onBindExerciseAlias(activeTarget.item.rawName, target.id)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    } else {
                        if (filteredTemplates.isEmpty()) {
                            Text(
                                text = stringResource(R.string.unmatched_inbox_empty_templates),
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.inkMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 20.dp),
                            )
                        } else {
                            Column(modifier = Modifier.selectableGroup()) {
                                filteredTemplates.forEachIndexed { index, target ->
                                    if (index > 0) {
                                        FitLogDivider()
                                    }
                                    FitLogSheetOptionRow(
                                        label = target.name,
                                        selected = false,
                                        onClick = {
                                            if (!isSubmitting) {
                                                onBindTagAlias(activeTarget.item.rawName, target.id)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    FitLogSheetLayout(
        title = stringResource(R.string.unmatched_inbox_title),
        showDragHandle = false,
        includeInsets = false,
        headerAction = {
            FitLogFloatingIconButton(
                onClick = { if (!isSubmitting) onRescan() },
                enabled = !isScanning,
            ) {
                Icon(
                    painter = painterResource(R.drawable.refresh_24px),
                    contentDescription = stringResource(R.string.unmatched_inbox_rescan),
                    modifier = Modifier.size(18.dp),
                )
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (errorMessage != null) {
                FitLogErrorBanner(message = errorMessage)
            }

            if (isEmpty) {
                FitLogCard {
                    Text(
                        text = stringResource(R.string.unmatched_inbox_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSub,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                    )
                }
            } else {
                if (unmatchedExercises.isNotEmpty()) {
                    SheetSectionLabel(
                        text = stringResource(R.string.unmatched_inbox_section_exercises),
                    )
                    FitLogCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            unmatchedExercises.forEachIndexed { index, item ->
                                if (index > 0) {
                                    FitLogDivider()
                                }
                                UnmatchedItemSummaryRow(
                                    item = item,
                                    onClick = {
                                        if (!isSubmitting) {
                                            onSelectTarget(SelectedUnmatchedTarget.Exercise(item))
                                        }
                                    },
                                )
                            }
                        }
                    }
                }

                if (unmatchedFocusTags.isNotEmpty()) {
                    if (unmatchedExercises.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    SheetSectionLabel(
                        text = stringResource(R.string.unmatched_inbox_section_tags),
                    )
                    FitLogCard {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            unmatchedFocusTags.forEachIndexed { index, item ->
                                if (index > 0) {
                                    FitLogDivider()
                                }
                                UnmatchedItemSummaryRow(
                                    item = item,
                                    onClick = {
                                        if (!isSubmitting) {
                                            onSelectTarget(SelectedUnmatchedTarget.FocusTag(item))
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UnmatchedItemSummaryRow(
    item: UnmatchedVaultItem,
    onClick: () -> Unit,
) {
    val colors = FitLogTokens.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = item.rawName,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        FitLogPill(
            text = stringResource(
                R.string.unmatched_inbox_occurrence_count,
                item.occurrenceCount,
            ),
        )
        Icon(
            painter = painterResource(R.drawable.chevron_right_24px),
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(name = "历史未归类 - 列表", showBackground = true, widthDp = 390, locale = "zh-rCN")
@Composable
private fun UnmatchedInboxLightPreview() {
    FitLogTheme {
        Surface(
            color = FitLogTokens.colors.paperBg,
            shape = BottomSheetDefaults.ExpandedShape,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                FitLogSheetDragHandle()
                FitLogSheetPageTransition<SelectedUnmatchedTarget?>(
                    currentPage = null,
                    isForwardTransition = { from, to -> from == null && to != null },
                ) { pageTarget ->
                    UnmatchedVaultInboxSheetPage(
                        activeTarget = pageTarget,
                        report = VaultUnmatchedReport(
                            scannedDiaryCount = 12,
                            unmatchedExercises = listOf(
                                UnmatchedVaultItem("卧推哑铃", "卧推哑铃", 4, DiaryDate("2026-03-18")),
                                UnmatchedVaultItem("高位拉背", "高位拉背", 2, DiaryDate("2026-03-12")),
                            ),
                            unmatchedFocusTags = listOf(
                                UnmatchedVaultItem("胸肩", "胸肩", 3, DiaryDate("2026-03-15")),
                            ),
                        ),
                        exercises = listOf(
                            ExerciseDefinition(ExerciseId("barbell_bench_press"), "杠铃卧推"),
                            ExerciseDefinition(ExerciseId("lat_pulldown"), "高位下拉"),
                        ),
                        templates = listOf(
                            TrainingTemplate(TrainingTemplateId("chest"), "胸肌与三头", emptyList()),
                        ),
                        isScanning = false,
                        isSubmitting = false,
                        errorMessage = null,
                        onSelectTarget = {},
                        onBackToList = {},
                        onRequestCreate = {},
                        onRescan = {},
                        onBindExerciseAlias = { _, _ -> },
                        onBindTagAlias = { _, _ -> },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Preview(
    name = "历史未归类 - 深色处理子页",
    showBackground = true,
    widthDp = 390,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun UnmatchedInboxSubpageDarkPreview() {
    val sample = UnmatchedVaultItem("卧推哑铃", "卧推哑铃", 4, DiaryDate("2026-03-18"))
    FitLogTheme(darkTheme = true) {
        Surface(
            color = FitLogTokens.colors.paperBg,
            shape = BottomSheetDefaults.ExpandedShape,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                FitLogSheetDragHandle()
                FitLogSheetPageTransition<SelectedUnmatchedTarget?>(
                    currentPage = SelectedUnmatchedTarget.Exercise(sample),
                    isForwardTransition = { from, to -> from == null && to != null },
                ) { pageTarget ->
                    UnmatchedVaultInboxSheetPage(
                        activeTarget = pageTarget,
                        report = VaultUnmatchedReport(
                            scannedDiaryCount = 12,
                            unmatchedExercises = listOf(sample),
                            unmatchedFocusTags = emptyList(),
                        ),
                        exercises = listOf(
                            ExerciseDefinition(ExerciseId("barbell_bench_press"), "杠铃卧推"),
                            ExerciseDefinition(ExerciseId("dumbbell_flat_bench_press"), "哑铃平板卧推"),
                        ),
                        templates = emptyList(),
                        isScanning = false,
                        isSubmitting = false,
                        errorMessage = null,
                        onSelectTarget = {},
                        onBackToList = {},
                        onRequestCreate = {},
                        onRescan = {},
                        onBindExerciseAlias = { _, _ -> },
                        onBindTagAlias = { _, _ -> },
                    )
                }
            }
        }
    }
}
