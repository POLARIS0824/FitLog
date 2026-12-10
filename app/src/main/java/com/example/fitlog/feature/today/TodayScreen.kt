package com.example.fitlog.feature.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.components.ErrorBanner
import com.example.fitlog.core.ui.components.ErrorBannerAction
import com.example.fitlog.core.ui.components.PageMaxWidth
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.today.components.CustomExerciseDialog
import com.example.fitlog.feature.today.components.CustomMoodDialog
import com.example.fitlog.feature.today.components.DateFocusHeader
import com.example.fitlog.feature.today.components.DeletionUndoBar
import com.example.fitlog.feature.today.components.EmptyWorkoutCard
import com.example.fitlog.feature.today.components.ExerciseList
import com.example.fitlog.feature.today.components.FocusPickerSheet
import com.example.fitlog.feature.today.components.NoteSection
import com.example.fitlog.feature.today.components.QuickKeyboard
import com.example.fitlog.feature.today.components.RestDayCard
import com.example.fitlog.feature.today.components.TopBar
import kotlinx.coroutines.delay

@Composable
fun TodayRoute(
    viewModel: TodayViewModel,
    onOpenCalendar: () -> Unit,
    onOpenCatalog: () -> Unit,
    onChangeVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.pendingDeletion) {
        if (state.pendingDeletion != null) {
            delay(4_500L)
            viewModel.dismissPendingDeletion()
        }
    }

    TodayScreen(
        state = state,
        onOpenCalendar = onOpenCalendar,
        onOpenCatalog = onOpenCatalog,
        onChangeVault = onChangeVault,
        onOpenFocusPicker = viewModel::openFocusPicker,
        onCloseFocusPicker = viewModel::closeFocusPicker,
        onSelectFocusPreset = viewModel::selectFocusPreset,
        onSubmitCustomFocus = viewModel::selectCustomFocus,
        onSetRestDay = viewModel::setRestDay,
        onSwitchFromRestToTraining = viewModel::switchFromRestToTraining,
        onAddExercise = viewModel::addExercise,
        onSelectExercise = { localId -> viewModel.selectExercise(localId) },
        onSelectGroup = { localId, groupIdx -> viewModel.selectExercise(localId, groupIdx) },
        onRemoveGroup = viewModel::removeSetGroup,
        onDeleteExercise = viewModel::deleteExercise,
        onUndoDelete = viewModel::undoDeleteExercise,
        onSetExercisePickerOpen = viewModel::setExercisePickerOpen,
        onReplaceActiveExercise = viewModel::replaceActiveExercise,
        onOpenCustomExerciseDialog = viewModel::openCustomExerciseDialog,
        onCloseCustomExerciseDialog = viewModel::closeCustomExerciseDialog,
        onCreateCustomExercise = viewModel::createCustomExercise,
        onSelectLoadMode = viewModel::setActiveLoadMode,
        onFocusField = viewModel::focusField,
        onAddSetGroup = viewModel::addSetGroup,
        onInputDigit = viewModel::inputDigit,
        onInputDecimal = viewModel::inputDecimal,
        onBackspace = viewModel::backspace,
        onClearField = viewModel::clearActiveField,
        onStepField = viewModel::stepActiveField,
        onDismissKeyboard = viewModel::dismissKeyboard,
        onNoteChange = viewModel::updateNote,
        onToggleMood = viewModel::toggleMood,
        onSelectMoodPreset = viewModel::selectMoodPreset,
        onOpenCustomMoodDialog = viewModel::openCustomMoodDialog,
        onCloseCustomMoodDialog = viewModel::closeCustomMoodDialog,
        onSaveCustomMoodLabels = viewModel::saveCustomMoodLabels,
        onSetMoodBarEnabled = viewModel::setMoodBarEnabled,
        onClearNote = viewModel::clearNote,
        onClearError = viewModel::clearError,
        modifier = modifier,
    )
}

@Composable
private fun TodayScreen(
    state: TodayUiState,
    onOpenCalendar: () -> Unit,
    onOpenCatalog: () -> Unit,
    onChangeVault: () -> Unit,
    onOpenFocusPicker: () -> Unit,
    onCloseFocusPicker: () -> Unit,
    onSelectFocusPreset: (TrainingFocusPreset) -> Unit,
    onSubmitCustomFocus: (String) -> Unit,
    onSetRestDay: () -> Unit,
    onSwitchFromRestToTraining: () -> Unit,
    onAddExercise: () -> Unit,
    onSelectExercise: (String) -> Unit,
    onSelectGroup: (String, Int) -> Unit,
    onRemoveGroup: (String, Int) -> Unit,
    onDeleteExercise: (String) -> Unit,
    onUndoDelete: () -> Unit,
    onSetExercisePickerOpen: (Boolean) -> Unit,
    onReplaceActiveExercise: (ExerciseDefinition) -> Unit,
    onOpenCustomExerciseDialog: () -> Unit,
    onCloseCustomExerciseDialog: () -> Unit,
    onCreateCustomExercise: (String, WeightBasis) -> Unit,
    onSelectLoadMode: (LoadMode) -> Unit,
    onFocusField: (EntryField) -> Unit,
    onAddSetGroup: () -> Unit,
    onInputDigit: (Char) -> Unit,
    onInputDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClearField: () -> Unit,
    onStepField: (Int) -> Unit,
    onDismissKeyboard: () -> Unit,
    onNoteChange: (String) -> Unit,
    onToggleMood: (String) -> Unit,
    onSelectMoodPreset: (List<String>) -> Unit,
    onOpenCustomMoodDialog: () -> Unit,
    onCloseCustomMoodDialog: () -> Unit,
    onSaveCustomMoodLabels: (List<String>) -> Unit,
    onSetMoodBarEnabled: (Boolean) -> Unit,
    onClearNote: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageColor = FitLogTokens.colors.page
    val motion = MaterialTheme.motionScheme
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageColor)
            .statusBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = PageMaxWidth),
        ) {
            TopBar(
                onOpenCalendar = onOpenCalendar,
                onOpenCatalog = onOpenCatalog,
                onChangeVault = onChangeVault,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                state.errorMessage?.takeIf { it.isNotBlank() }?.let { message ->
                    ErrorBanner(
                        message = message,
                        actions = {
                            ErrorBannerAction(
                                label = "关闭",
                                onClick = onClearError,
                            )
                        },
                    )
                }

                DateFocusHeader(
                    date = state.draft.date,
                    focus = state.draft.focus,
                    onOpenFocusPicker = onOpenFocusPicker,
                )

                val dayBodyMode = when {
                    state.draft.isRestDay -> 0
                    state.isEmptyWorkoutDay -> 1
                    else -> 2
                }
                AnimatedContent(
                    targetState = dayBodyMode,
                    transitionSpec = {
                        fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
                    },
                    label = "day_body",
                ) { mode ->
                    when (mode) {
                        0 -> RestDayCard(
                            onSwitchToTraining = onSwitchFromRestToTraining,
                        )
                        1 -> EmptyWorkoutCard(
                            onAddFirstExercise = onAddExercise,
                            onSetRestDay = onSetRestDay,
                        )
                        else -> ExerciseList(
                            exercises = state.draft.exercises,
                            activeExerciseId = state.activeExerciseId,
                            activeGroupIndex = state.activeGroupIndex,
                            onSelectExercise = onSelectExercise,
                            onSelectGroup = onSelectGroup,
                            onRemoveGroup = onRemoveGroup,
                            onDeleteExercise = onDeleteExercise,
                            onAddExercise = onAddExercise,
                        )
                    }
                }

                NoteSection(
                    note = state.draft.note,
                    selectedMood = state.draft.mood,
                    isMoodBarEnabled = state.isMoodBarEnabled,
                    persistentMoodLabels = state.persistentMoodLabels,
                    isRestDay = state.draft.isRestDay,
                    onNoteChange = onNoteChange,
                    onToggleMood = onToggleMood,
                    onSelectMoodPreset = onSelectMoodPreset,
                    onOpenCustomMoodDialog = onOpenCustomMoodDialog,
                    onSetMoodBarEnabled = onSetMoodBarEnabled,
                    onClearNote = onClearNote,
                )

                Spacer(
                    modifier = Modifier.height(
                        if (state.isKeyboardVisible) 24.dp else 96.dp,
                    ),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                AnimatedVisibility(
                    visible = state.pendingDeletion != null,
                    enter = fadeIn(motion.fastEffectsSpec()) + slideInVertically(motion.fastSpatialSpec()) { it / 2 },
                    exit = fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { it / 2 },
                ) {
                    val deletedName = state.pendingDeletion?.entry?.canonicalName.orEmpty()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, pageColor),
                                ),
                            )
                            .padding(
                                PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 8.dp,
                                    bottom = if (state.isKeyboardVisible) 8.dp else 16.dp,
                                ),
                            ),
                    ) {
                        DeletionUndoBar(
                            exerciseName = deletedName,
                            onUndo = onUndoDelete,
                        )
                    }
                }

                val activeExercise = state.activeExercise
                val activeGroup = state.activeGroup
                AnimatedVisibility(
                    visible = state.isKeyboardVisible && activeExercise != null && activeGroup != null,
                    enter = fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it },
                    exit = fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.defaultSpatialSpec()) { it },
                ) {
                    if (activeExercise != null && activeGroup != null) {
                        QuickKeyboard(
                            activeExercise = activeExercise,
                            activeGroup = activeGroup,
                            activeLoadMode = state.activeLoadMode,
                            activeField = state.activeField,
                            fieldInputBuffer = state.fieldInputBuffer,
                            isExercisePickerOpen = state.isExercisePickerOpen,
                            suggestedExercises = state.suggestedExercises,
                            onSetExercisePickerOpen = onSetExercisePickerOpen,
                            onSelectExercise = onReplaceActiveExercise,
                            onOpenCustomExerciseDialog = onOpenCustomExerciseDialog,
                            onSelectLoadMode = onSelectLoadMode,
                            onFocusField = onFocusField,
                            onAddSetGroup = onAddSetGroup,
                            onInputDigit = onInputDigit,
                            onInputDecimal = onInputDecimal,
                            onBackspace = onBackspace,
                            onClearField = onClearField,
                            onStepField = onStepField,
                            onFinish = onDismissKeyboard,
                        )
                    }
                }
            }
        }
    }

    if (state.isFocusPickerOpen) {
        FocusPickerSheet(
            currentFocus = state.draft.focus,
            onSelectPreset = onSelectFocusPreset,
            onSubmitCustomFocus = onSubmitCustomFocus,
            onDismiss = onCloseFocusPicker,
        )
    }

    if (state.isCustomExerciseDialogOpen) {
        CustomExerciseDialog(
            onDismiss = onCloseCustomExerciseDialog,
            onConfirm = onCreateCustomExercise,
        )
    }

    if (state.isCustomMoodDialogOpen) {
        CustomMoodDialog(
            currentLabels = state.persistentMoodLabels,
            onDismiss = onCloseCustomMoodDialog,
            onSave = onSaveCustomMoodLabels,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TodayScreenPreview() {
    val sampleCatalog = listOf(
        ExerciseDefinition(
            id = ExerciseId("dumbbell_flat_bench_press"),
            canonicalName = "哑铃平板卧推",
            defaultBasis = WeightBasis.PER_SIDE,
            focusTags = listOf("胸肌与三头"),
        ),
        ExerciseDefinition(
            id = ExerciseId("incline_dumbbell_press"),
            canonicalName = "上斜哑铃卧推",
            defaultBasis = WeightBasis.PER_SIDE,
            focusTags = listOf("胸肌与三头"),
        ),
        ExerciseDefinition(
            id = ExerciseId("triceps_pushdown"),
            canonicalName = "绳索下压",
            defaultBasis = WeightBasis.TOTAL,
            focusTags = listOf("胸肌与三头"),
        ),
    )
    val sampleExercises = listOf(
        ExerciseEntry(
            localId = "ex-1",
            exerciseId = ExerciseId("dumbbell_flat_bench_press"),
            canonicalName = "哑铃平板卧推",
            groups = listOf(
                SetGroup(
                    load = Load.Weighted(amount = 22.5, basis = WeightBasis.PER_SIDE),
                    sets = 4,
                    reps = RepsSpec.Uniform(10),
                ),
            ),
        ),
        ExerciseEntry(
            localId = "ex-2",
            exerciseId = ExerciseId("triceps_pushdown"),
            canonicalName = "绳索下压",
            groups = listOf(
                SetGroup(
                    load = Load.Weighted(amount = 25.0, basis = WeightBasis.TOTAL),
                    sets = 3,
                    reps = RepsSpec.Uniform(12),
                ),
            ),
        ),
    )
    FitLogTheme(dynamicColor = false) {
        TodayScreen(
            state = TodayUiState(
                isLoading = false,
                vaultName = "FitLog",
                draft = DiaryDraft(
                    date = DiaryDate("2026-04-15"),
                    focus = TrainingFocus.CHEST_TRICEPS,
                    mood = "状态很好",
                    exercises = sampleExercises,
                    note = "肩部热身很充分，平板卧推发力稳定。",
                ),
                catalog = sampleCatalog,
            ),
            onOpenCalendar = {},
            onOpenCatalog = {},
            onChangeVault = {},
            onOpenFocusPicker = {},
            onCloseFocusPicker = {},
            onSelectFocusPreset = {},
            onSubmitCustomFocus = {},
            onSetRestDay = {},
            onSwitchFromRestToTraining = {},
            onAddExercise = {},
            onSelectExercise = {},
            onSelectGroup = { _, _ -> },
            onRemoveGroup = { _, _ -> },
            onDeleteExercise = {},
            onUndoDelete = {},
            onSetExercisePickerOpen = {},
            onReplaceActiveExercise = {},
            onOpenCustomExerciseDialog = {},
            onCloseCustomExerciseDialog = {},
            onCreateCustomExercise = { _, _ -> },
            onSelectLoadMode = {},
            onFocusField = {},
            onAddSetGroup = {},
            onInputDigit = {},
            onInputDecimal = {},
            onBackspace = {},
            onClearField = {},
            onStepField = {},
            onDismissKeyboard = {},
            onNoteChange = {},
            onToggleMood = {},
            onSelectMoodPreset = {},
            onOpenCustomMoodDialog = {},
            onCloseCustomMoodDialog = {},
            onSaveCustomMoodLabels = {},
            onSetMoodBarEnabled = {},
            onClearNote = {},
            onClearError = {},
        )
    }
}
