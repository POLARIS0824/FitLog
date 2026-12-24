package com.example.fitlog.feature.template

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.ExerciseNameConstraints
import com.example.fitlog.core.model.TemplateNameConstraints
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.ui.components.FitLogConfirmDialog
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPopoverHost
import com.example.fitlog.core.ui.components.FitLogSegmentedControl
import com.example.fitlog.core.ui.components.FitLogSharedKeys
import com.example.fitlog.core.ui.components.fitLogSharedContainerBounds
import com.example.fitlog.core.ui.components.fitLogSharedTextBounds
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.template.components.AddTemplateSheet
import com.example.fitlog.feature.template.components.ExerciseDetailSheet
import com.example.fitlog.feature.template.components.ExerciseLibrarySection
import com.example.fitlog.feature.template.components.ExerciseNameSheet
import com.example.fitlog.feature.template.components.ReorderableTemplateCard
import com.example.fitlog.feature.template.components.TemplateTopBar
import com.example.fitlog.feature.template.components.UnmatchedInboxTopBarButton
import com.example.fitlog.feature.template.components.UnmatchedVaultInboxSheet

@Composable
fun TemplateListRoute(
    viewModel: TemplateListViewModel,
    onBack: () -> Unit,
    onOpenTemplate: (TrainingTemplateId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnOpenTemplate by rememberUpdatedState(onOpenTemplate)

    LaunchedEffect(viewModel) {
        viewModel.navEvents.collect { event ->
            when (event) {
                is TemplateListNavEvent.OpenTemplate -> currentOnOpenTemplate(event.templateId)
            }
        }
    }

    val onAction: (TemplateListAction) -> Unit = remember(viewModel, onBack, onOpenTemplate) {
        { action ->
            when (action) {
                TemplateListAction.Back -> {
                    viewModel.onAction(action)
                    onBack()
                }
                is TemplateListAction.OpenTemplate -> {
                    viewModel.onAction(action)
                    onOpenTemplate(action.templateId)
                }
                else -> viewModel.onAction(action)
            }
        }
    }

    TemplateListScreen(
        state = state,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
private fun TemplateListScreen(
    state: TemplateListUiState,
    onAction: (TemplateListAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val clearSearchFocus: () -> Unit = {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }
    val scrollState = rememberScrollState()
    val isScrolled by remember(scrollState) {
        derivedStateOf { scrollState.value > 0 }
    }

    BackHandler(enabled = state.isReordering) {
        onAction(TemplateListAction.ToggleReordering)
    }

    FitLogPopoverHost {
        FitLogPageScaffold(
            modifier = modifier,
            isScrolled = isScrolled,
            topBar = {
                TemplateTopBar(
                    title = stringResource(R.string.template_manage_title),
                    isReordering = state.isReordering,
                    showSortAction = !state.isLoading &&
                        state.activeTab == TemplateManagementTab.TEMPLATES &&
                        state.templates.size > 1,
                    onBack = { onAction(TemplateListAction.Back) },
                    onToggleReordering = { onAction(TemplateListAction.ToggleReordering) },
                    trailingAction = if (!state.isLoading && state.activeTab == TemplateManagementTab.EXERCISES) {
                        {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                UnmatchedInboxTopBarButton(
                                    unmatchedReport = state.unmatchedReport,
                                    isScanning = state.isScanningUnmatched,
                                    onClick = {
                                        clearSearchFocus()
                                        onAction(TemplateListAction.OpenUnmatchedInbox)
                                    },
                                )
                                FitLogFloatingIconButton(
                                    onClick = {
                                        clearSearchFocus()
                                        onAction(TemplateListAction.OpenCreateExerciseSheet)
                                    },
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.add_24px),
                                        contentDescription = stringResource(R.string.exercise_library_create_action),
                                        tint = colors.ink,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    } else {
                        null
                    },
                )
            },
        ) { innerPadding ->
        when (val loadState = state.loadState) {
            TemplateListLoadState.Loading -> {
                FitLogLoadingPage(
                    modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                )
            }

            is TemplateListLoadState.Ready -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(top = innerPadding.calculateTopPadding())
                        .navigationBarsPadding()
                        .padding(bottom = 32.dp),
                ) {
                    state.error?.let { error ->
                        FitLogErrorBanner(
                            message = error.toLocalizedMessage(),
                            modifier = Modifier.padding(horizontal = pageMargin(), vertical = 4.dp),
                            actions = {
                                FitLogErrorBannerAction(
                                    label = stringResource(R.string.common_dismiss),
                                    onClick = { onAction(TemplateListAction.ClearError) },
                                )
                            },
                        )
                    }

                    FitLogSegmentedControl(
                        items = TemplateManagementTab.entries,
                        selectedItem = state.activeTab,
                        onSelectItem = {
                            clearSearchFocus()
                            onAction(TemplateListAction.SelectTab(it))
                        },
                        label = { stringResource(it.labelRes) },
                        groupContentDescription = stringResource(R.string.template_tab_group_cd),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = pageMargin(), vertical = 8.dp),
                    )

                    val reducedMotion = FitLogMotion.isReduced
                    AnimatedContent(
                        targetState = state.activeTab,
                        transitionSpec = {
                            FitLogMotion.directionalContentTransform(
                                forward = targetState.ordinal > initialState.ordinal,
                                reduced = reducedMotion,
                                slideFraction = 5,
                            )
                        },
                        label = "template_management_tab",
                    ) { activeTab ->
                        when (activeTab) {
                            TemplateManagementTab.TEMPLATES -> {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    FitLogDocumentTitle(
                                        text = stringResource(R.string.template_section_focuses),
                                    )

                                    ReorderableTemplateCard(
                                        items = loadState.templates,
                                        itemKey = { it.id.value },
                                        isReordering = state.isReordering,
                                        onMove = { from, to -> onAction(TemplateListAction.MoveTemplate(from, to)) },
                                        onCommitReorder = { onAction(TemplateListAction.CommitReorder) },
                                        actionLabel = stringResource(R.string.template_create_action),
                                        onActionClick = { onAction(TemplateListAction.OpenCreateSheet) },
                                        emptyText = {
                                            Text(
                                                text = stringResource(R.string.template_empty_focuses),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.inkSub,
                                            )
                                        },
                                        modifier = Modifier.padding(horizontal = pageMargin()),
                                    ) { template, reordering, dragHandle ->
                                        TemplateListRow(
                                            template = template,
                                            isReordering = reordering,
                                            dragHandle = dragHandle,
                                            onClick = { onAction(TemplateListAction.OpenTemplate(template.id)) },
                                        )
                                    }
                                }
                            }

                            TemplateManagementTab.EXERCISES -> {
                                ExerciseLibrarySection(
                                    allExercises = state.exercises,
                                    exercises = state.filteredLibraryExercises,
                                    templates = state.templates,
                                    searchQuery = state.exerciseSearchQuery,
                                    activeFilter = state.exerciseFilter,
                                    presetExerciseIds = state.presetExerciseIds,
                                    onSearchQueryChange = {
                                        onAction(TemplateListAction.UpdateExerciseSearchQuery(it))
                                    },
                                    onSelectFilter = {
                                        clearSearchFocus()
                                        onAction(TemplateListAction.SelectExerciseFilter(it))
                                    },
                                    onSelectExercise = {
                                        clearSearchFocus()
                                        onAction(TemplateListAction.OpenExerciseDetail(it))
                                    },
                                    modifier = Modifier.padding(horizontal = pageMargin()),
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    when (val overlay = state.overlay) {
        TemplateListOverlay.None -> Unit
        is TemplateListOverlay.CreateTemplate -> AddTemplateSheet(
            suggestions = state.filteredTemplates,
            maxLength = TemplateNameConstraints.MAX_LENGTH,
            errorMessage = overlay.error?.toLocalizedMessage(),
            isSubmitting = overlay.isSubmitting,
            onQueryChange = { onAction(TemplateListAction.UpdateSearchQuery(it)) },
            onSelectPreset = { onAction(TemplateListAction.ImportPresetTemplate(it)) },
            onCreateCustom = { onAction(TemplateListAction.CreateTemplate(it)) },
            onDismiss = { onAction(TemplateListAction.DismissOverlay) },
        )
        is TemplateListOverlay.CreateExercise -> ExerciseNameSheet(
            title = stringResource(R.string.exercise_library_create_sheet_title),
            initialName = "",
            confirmLabel = stringResource(R.string.exercise_library_create_action),
            maxLength = ExerciseNameConstraints.MAX_LENGTH,
            errorMessage = overlay.error?.toLocalizedMessage(),
            isSubmitting = overlay.isSubmitting,
            onQueryChange = { onAction(TemplateListAction.ClearOverlayError) },
            onConfirm = { onAction(TemplateListAction.CreateExercise(it)) },
            onDismiss = { onAction(TemplateListAction.DismissOverlay) },
        )
        is TemplateListOverlay.ExerciseDetail -> {
            val exercise = state.exercises.firstOrNull { it.id == overlay.exerciseId }
            if (exercise != null) {
                val otherExercises = remember(state.exercises, exercise.id) {
                    state.exercises.filterNot { it.id == exercise.id }
                }
                ExerciseDetailSheet(
                    exercise = exercise,
                    otherExercises = otherExercises,
                    isPreset = exercise.id in state.presetExerciseIds,
                    protectedPresetName = state.protectedPresetNames[exercise.id],
                    isReferenced = exercise.id in state.referencedExerciseIds,
                    isSubmitting = overlay.isSubmitting,
                    errorMessage = overlay.error?.toLocalizedMessage(),
                    onPromoteAlias = { onAction(TemplateListAction.RenameExercise(exercise.id, it)) },
                    onChangeBasis = {
                        onAction(TemplateListAction.ChangeExerciseBasis(exercise.id, it))
                    },
                    onChangePrimaryMuscle = {
                        onAction(TemplateListAction.ChangeExercisePrimaryMuscle(exercise.id, it))
                    },
                    onAddAlias = { onAction(TemplateListAction.AddExerciseAlias(exercise.id, it)) },
                    onRemoveAlias = {
                        onAction(TemplateListAction.RemoveExerciseAlias(exercise.id, it))
                    },
                    onMergeInto = { targetId ->
                        onAction(TemplateListAction.RequestMergeExercise(exercise.id, targetId))
                    },
                    onRequestDelete = {
                        onAction(TemplateListAction.RequestDeleteExercise(exercise.id))
                    },
                    onClearError = { onAction(TemplateListAction.ClearOverlayError) },
                    onDismiss = { onAction(TemplateListAction.DismissOverlay) },
                )
            }
        }
        is TemplateListOverlay.ConfirmDeleteExercise -> {
            FitLogConfirmDialog(
                title = stringResource(R.string.exercise_confirm_delete_title),
                message = stringResource(
                    R.string.exercise_confirm_delete_message,
                    overlay.exerciseName,
                ),
                confirmLabel = stringResource(R.string.common_delete),
                dismissLabel = stringResource(R.string.common_cancel),
                onConfirm = { onAction(TemplateListAction.ConfirmDeleteExercise) },
                onDismiss = {
                    if (!overlay.isSubmitting) {
                        onAction(TemplateListAction.DismissOverlay)
                    }
                },
                isDestructive = true,
                confirmEnabled = !overlay.isSubmitting,
                dismissEnabled = !overlay.isSubmitting,
            )
        }
        is TemplateListOverlay.ConfirmMergeExercise -> {
            FitLogConfirmDialog(
                title = stringResource(
                    R.string.exercise_confirm_merge_title,
                    overlay.sourceName,
                ),
                message = stringResource(
                    R.string.exercise_confirm_merge_message,
                    overlay.sourceName,
                    overlay.targetName,
                ),
                confirmLabel = stringResource(R.string.exercise_confirm_merge_action),
                dismissLabel = stringResource(R.string.common_cancel),
                onConfirm = { onAction(TemplateListAction.ConfirmMergeExercise) },
                onDismiss = {
                    if (!overlay.isSubmitting) {
                        onAction(TemplateListAction.DismissOverlay)
                    }
                },
                isDestructive = true,
                confirmEnabled = !overlay.isSubmitting,
                dismissEnabled = !overlay.isSubmitting,
            )
        }
        is TemplateListOverlay.UnmatchedInbox -> UnmatchedVaultInboxSheet(
            report = state.unmatchedReport,
            exercises = state.exercises,
            templates = state.templates,
            isScanning = state.isScanningUnmatched,
            isSubmitting = overlay.isSubmitting,
            errorMessage = overlay.error?.toLocalizedMessage(),
            onRescan = { onAction(TemplateListAction.ScanUnmatchedVaultItems) },
            onBindExerciseAlias = { rawName, targetId ->
                onAction(TemplateListAction.BindUnmatchedExerciseAsAlias(rawName, targetId))
            },
            onCreateExercise = { rawName ->
                onAction(TemplateListAction.CreateExerciseFromUnmatched(rawName))
            },
            onBindTagAlias = { rawTag, targetTemplateId ->
                onAction(TemplateListAction.BindUnmatchedTagAsTemplateAlias(rawTag, targetTemplateId))
            },
            onCreateTemplate = { rawTag ->
                onAction(TemplateListAction.CreateTemplateFromUnmatched(rawTag))
            },
            onDismiss = { onAction(TemplateListAction.DismissOverlay) },
        )
    }
}

@Composable
private fun TemplateListRow(
    template: TrainingTemplate,
    isReordering: Boolean,
    dragHandle: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val colors = FitLogTokens.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .fitLogSharedContainerBounds(
                key = FitLogSharedKeys.TemplateCard(template.id.value),
                shape = MaterialTheme.shapes.large,
            )
            .heightIn(min = 52.dp)
            .then(
                if (!isReordering) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dragHandle()
        Text(
            text = template.name,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .fitLogSharedTextBounds(key = FitLogSharedKeys.TemplateTitle(template.id.value)),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp),
        ) {
            FitLogPill(
                text = stringResource(R.string.focus_exercise_count, template.exerciseIds.size),
            )
            if (!isReordering) {
                Icon(
                    painter = painterResource(R.drawable.chevron_right_24px),
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Preview(name = "模板管理 - 浅色", showBackground = true, widthDp = 390, heightDp = 760, locale = "zh-rCN")
@Composable
private fun TemplateListLightPreview() {
    FitLogTheme {
        TemplateListScreen(
            state = TemplateListUiState(
                isLoading = false,
                templates = samplePreviewTemplates(),
                presetExerciseIds = emptySet(),
                protectedPresetNames = emptyMap(),
            ),
            onAction = {},
        )
    }
}

@Preview(
    name = "模板管理 - 深色排序态",
    showBackground = true,
    widthDp = 390,
    heightDp = 760,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun TemplateListDarkReorderingPreview() {
    FitLogTheme(darkTheme = true) {
        TemplateListScreen(
            state = TemplateListUiState(
                isLoading = false,
                templates = samplePreviewTemplates(),
                isReordering = true,
                presetExerciseIds = emptySet(),
                protectedPresetNames = emptyMap(),
            ),
            onAction = {},
        )
    }
}

private fun samplePreviewTemplates(): List<TrainingTemplate> = listOf(
    TrainingTemplate(
        id = TrainingTemplateId("preset_chest_triceps"),
        name = "胸肌与三头",
        exerciseIds = List(4) { ExerciseId("chest_$it") },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_back_biceps"),
        name = "背部与二头",
        exerciseIds = List(4) { ExerciseId("back_$it") },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_legs_core"),
        name = "腿部与核心",
        exerciseIds = List(5) { ExerciseId("legs_$it") },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_shoulders"),
        name = "肩部推举",
        exerciseIds = List(4) { ExerciseId("shoulder_$it") },
    ),
)
