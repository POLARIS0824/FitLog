package com.example.fitlog.feature.template

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.ExerciseNameConstraints
import com.example.fitlog.core.model.TemplateNameConstraints
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.ui.components.DeletionUndoSnackbar
import com.example.fitlog.core.ui.components.FitLogConfirmDialog
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.FitLogPopoverHost
import com.example.fitlog.core.ui.components.FitLogSharedKeys
import com.example.fitlog.core.ui.components.SwipeToDeleteRow
import com.example.fitlog.core.ui.components.fitLogSharedContainerBounds
import com.example.fitlog.core.ui.components.fitLogSharedSecondaryEnterExit
import com.example.fitlog.core.ui.components.fitLogSharedTextBounds
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.components.rememberFitLogPopoverHostState
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.template.components.AddTemplateExerciseSheet
import com.example.fitlog.feature.template.components.ReorderableTemplateCard
import com.example.fitlog.feature.template.components.TemplateNameSheet
import com.example.fitlog.feature.template.components.TemplateTopBar
import com.example.fitlog.feature.template.components.WeightBasisPill

@Composable
fun TemplateEditRoute(
    viewModel: TemplateEditViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnBack by rememberUpdatedState(onBack)
    var backDispatched by remember { mutableStateOf(false) }

    LaunchedEffect(state.isDeleted) {
        if (state.isDeleted && !backDispatched) {
            backDispatched = true
            currentOnBack()
        }
    }

    val onAction: (TemplateEditAction) -> Unit = remember(viewModel, onBack) {
        { action ->
            when (action) {
                TemplateEditAction.Back -> {
                    viewModel.onAction(action)
                    onBack()
                }
                else -> viewModel.onAction(action)
            }
        }
    }

    TemplateEditScreen(
        state = state,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
private fun TemplateEditScreen(
    state: TemplateEditUiState,
    onAction: (TemplateEditAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val latestOnAction by rememberUpdatedState(onAction)
    val isScrolled by remember(scrollState) {
        derivedStateOf { scrollState.value > 0 }
    }
    val popoverHostState = rememberFitLogPopoverHostState()

    val pendingDeletion = state.pendingDeletion
    val deletedExerciseMessage = pendingDeletion?.let {
        stringResource(R.string.today_deleted_exercise, it.exercise.canonicalName)
    }
    val undoActionLabel = stringResource(R.string.common_undo)

    LaunchedEffect(pendingDeletion?.exercise?.id) {
        snackbarHostState.currentSnackbarData?.dismiss()
        if (pendingDeletion != null && deletedExerciseMessage != null) {
            val result = snackbarHostState.showSnackbar(
                message = deletedExerciseMessage,
                actionLabel = undoActionLabel,
                duration = SnackbarDuration.Indefinite,
            )
            if (result == SnackbarResult.ActionPerformed) {
                latestOnAction(TemplateEditAction.UndoRemoveExercise)
            }
        }
    }

    BackHandler(enabled = popoverHostState.isOpen || state.isReordering) {
        when {
            popoverHostState.isOpen -> popoverHostState.dismiss()
            state.isReordering -> onAction(TemplateEditAction.ToggleReordering)
        }
    }

    val sharedContainerModifier = state.template?.let { template ->
        Modifier.fitLogSharedContainerBounds(
            key = FitLogSharedKeys.TemplateCard(template.id.value),
            shape = MaterialTheme.shapes.large,
        )
    } ?: Modifier

    FitLogPopoverHost(
        hostState = popoverHostState,
        modifier = modifier,
    ) {
        FitLogPageScaffold(
            modifier = sharedContainerModifier,
            isScrolled = isScrolled,
            topBar = {
                TemplateTopBar(
                    title = stringResource(R.string.template_edit_title),
                    isReordering = state.isReordering,
                    showSortAction = !state.isLoading && state.exercises.size > 1,
                    onBack = { onAction(TemplateEditAction.Back) },
                    onToggleReordering = { onAction(TemplateEditAction.ToggleReordering) },
                    modifier = Modifier.fitLogSharedSecondaryEnterExit(),
                )
            },
            bottomOverlay = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(horizontal = pageMargin(), vertical = 12.dp),
                ) { data ->
                    DeletionUndoSnackbar(
                        snackbarData = data,
                        onDismiss = { onAction(TemplateEditAction.DismissPendingDeletion) },
                    )
                }
            },
        ) { innerPadding ->
            when (val loadState = state.loadState) {
                TemplateEditLoadState.Loading -> {
                    FitLogLoadingPage(
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                    )
                }

                is TemplateEditLoadState.Ready -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(top = innerPadding.calculateTopPadding())
                            .navigationBarsPadding()
                            .padding(bottom = 84.dp),
                    ) {
                        state.error?.let { error ->
                            FitLogErrorBanner(
                                message = error.toLocalizedMessage(),
                                modifier = Modifier.padding(horizontal = pageMargin(), vertical = 4.dp),
                                actions = {
                                    FitLogErrorBannerAction(
                                        label = stringResource(R.string.common_dismiss),
                                        onClick = { onAction(TemplateEditAction.ClearError) },
                                    )
                                },
                            )
                        }

                        val template = loadState.template
                        if (template != null) {
                            FitLogDocumentTitle(
                                text = template.name,
                                titleModifier = Modifier.fitLogSharedTextBounds(
                                    FitLogSharedKeys.TemplateTitle(template.id.value),
                                ),
                                onClick = if (!state.isReordering) {
                                    { onAction(TemplateEditAction.OpenRenameSheet) }
                                } else {
                                    null
                                },
                                trailingIcon = if (!state.isReordering) {
                                    {
                                        Icon(
                                            painter = painterResource(R.drawable.edit_24px),
                                            contentDescription = stringResource(R.string.template_cd_rename),
                                            tint = colors.inkMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                } else {
                                    null
                                },
                            )

                            ReorderableTemplateCard(
                                items = loadState.exercises,
                                itemKey = { it.id.value },
                                isReordering = state.isReordering,
                                onMove = { from, to -> onAction(TemplateEditAction.MoveExercise(from, to)) },
                                onCommitReorder = { onAction(TemplateEditAction.CommitReorder) },
                                actionLabel = stringResource(R.string.template_add_exercise_action),
                                onActionClick = { onAction(TemplateEditAction.OpenAddExerciseSheet) },
                                emptyText = {
                                    Text(
                                        text = stringResource(R.string.template_empty_exercises),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.inkSub,
                                    )
                                },
                                modifier = Modifier.padding(horizontal = pageMargin()),
                            ) { exercise, reordering, dragHandle ->
                                TemplateExerciseRow(
                                    exercise = exercise,
                                    isReordering = reordering,
                                    dragHandle = dragHandle,
                                    onChangeBasis = { mode ->
                                        onAction(TemplateEditAction.ChangeExerciseBasis(exercise.id, mode))
                                    },
                                    onRemove = {
                                        onAction(TemplateEditAction.RemoveExercise(exercise.id))
                                    },
                                )
                            }

                            if (loadState.exercises.isNotEmpty()) {
                                Text(
                                    text = stringResource(R.string.template_global_basis_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted,
                                    modifier = Modifier
                                        .fitLogSharedSecondaryEnterExit()
                                        .padding(
                                            horizontal = pageMargin() + 4.dp,
                                            vertical = 10.dp,
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    when (val overlay = state.overlay) {
        TemplateEditOverlay.None -> Unit
        is TemplateEditOverlay.RenameTemplate -> {
            val currentName = state.template?.name.orEmpty()
            TemplateNameSheet(
                title = stringResource(R.string.template_rename_sheet_title),
                initialName = currentName,
                confirmLabel = stringResource(R.string.common_save),
                maxLength = TemplateNameConstraints.MAX_LENGTH,
                errorMessage = overlay.error?.toLocalizedMessage(),
                isSubmitting = overlay.isSubmitting,
                onQueryChange = { onAction(TemplateEditAction.UpdateSearchQuery(it)) },
                onConfirm = { onAction(TemplateEditAction.RenameTemplate(it)) },
                onDismiss = { onAction(TemplateEditAction.DismissOverlay) },
                onDelete = { onAction(TemplateEditAction.RequestDeleteTemplate) },
                canDelete = state.canDeleteTemplate,
                deleteDisabledHint = if (!state.canDeleteTemplate) {
                    stringResource(R.string.template_delete_last_hint)
                } else {
                    null
                },
            )
        }
        is TemplateEditOverlay.ConfirmDeleteTemplate -> {
            val templateName = state.template?.name.orEmpty()
            val title = if (templateName.isNotEmpty()) {
                stringResource(R.string.template_confirm_delete_title_named, templateName)
            } else {
                stringResource(R.string.template_confirm_delete_title)
            }
            FitLogConfirmDialog(
                title = title,
                message = stringResource(
                    R.string.template_confirm_delete_message,
                    overlay.exerciseCount,
                ),
                confirmLabel = stringResource(R.string.template_confirm_delete_action),
                dismissLabel = stringResource(R.string.common_cancel),
                onConfirm = { onAction(TemplateEditAction.ConfirmDeleteTemplate) },
                onDismiss = {
                    if (!overlay.isSubmitting) {
                        onAction(TemplateEditAction.DismissOverlay)
                    }
                },
                isDestructive = true,
                confirmEnabled = !overlay.isSubmitting,
                dismissEnabled = !overlay.isSubmitting,
            )
        }
        is TemplateEditOverlay.AddExercise -> AddTemplateExerciseSheet(
            suggestions = state.filteredExercises,
            maxLength = ExerciseNameConstraints.MAX_LENGTH,
            errorMessage = overlay.error?.toLocalizedMessage(),
            isSubmitting = overlay.isSubmitting,
            onQueryChange = { onAction(TemplateEditAction.UpdateSearchQuery(it)) },
            onSelectExisting = { onAction(TemplateEditAction.AddExistingExercise(it)) },
            onCreateAndAdd = { name ->
                onAction(TemplateEditAction.CreateAndAddExercise(name))
            },
            onDismiss = { onAction(TemplateEditAction.DismissOverlay) },
        )
    }
}

@Composable
private fun TemplateExerciseRow(
    exercise: ExerciseDefinition,
    isReordering: Boolean,
    dragHandle: @Composable () -> Unit,
    onChangeBasis: (WeightMode) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val mode = WeightMode.fromBasis(exercise.defaultBasis)

    SwipeToDeleteRow(
        deleteDescription = stringResource(
            R.string.template_cd_remove_exercise,
            exercise.canonicalName,
        ),
        onDelete = onRemove,
        enabled = !isReordering,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.surface)
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            dragHandle()
            Text(
                text = exercise.canonicalName,
                style = MaterialTheme.typography.bodyLarge,
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 12.dp),
            ) {
                WeightBasisPill(
                    mode = mode,
                    enabled = !isReordering,
                    onSelectMode = onChangeBasis,
                )
            }
        }
    }
}

@Preview(name = "编辑模板 - 浅色", showBackground = true, widthDp = 390, heightDp = 760, locale = "zh-rCN")
@Composable
private fun TemplateEditLightPreview() {
    FitLogTheme {
        TemplateEditScreen(
            state = sampleTemplateEditState(isReordering = false),
            onAction = {},
        )
    }
}

@Preview(
    name = "编辑模板 - 深色",
    showBackground = true,
    widthDp = 390,
    heightDp = 760,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun TemplateEditDarkPreview() {
    FitLogTheme(darkTheme = true) {
        TemplateEditScreen(
            state = sampleTemplateEditState(isReordering = false),
            onAction = {},
        )
    }
}

private fun sampleTemplateEditState(isReordering: Boolean): TemplateEditUiState {
    val exercises = listOf(
        ExerciseDefinition(
            id = ExerciseId("barbell_bench_press"),
            canonicalName = "平板杠铃卧推",
            defaultBasis = WeightBasis.TOTAL,
        ),
        ExerciseDefinition(
            id = ExerciseId("dumbbell_incline_bench_press"),
            canonicalName = "上斜哑铃卧推",
            defaultBasis = WeightBasis.PER_SIDE,
        ),
        ExerciseDefinition(
            id = ExerciseId("cable_triceps_pushdown"),
            canonicalName = "绳索下压",
            defaultBasis = WeightBasis.TOTAL,
        ),
        ExerciseDefinition(
            id = ExerciseId("parallel_bar_dips"),
            canonicalName = "双杠臂屈伸",
            defaultBasis = WeightBasis.BODYWEIGHT,
        ),
    )
    return TemplateEditUiState(
        isLoading = false,
        template = TrainingTemplate(
            id = TrainingTemplateId("preset_chest_triceps"),
            name = "胸肌与三头",
            exerciseIds = exercises.map { it.id },
        ),
        totalTemplateCount = 4,
        exercises = exercises,
        isReordering = isReordering,
    )
}
