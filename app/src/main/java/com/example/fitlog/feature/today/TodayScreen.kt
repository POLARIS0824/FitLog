package com.example.fitlog.feature.today

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.components.DeletionUndoSnackbar
import com.example.fitlog.core.ui.components.DiaryTransitionSource
import com.example.fitlog.core.ui.components.FitLogConfirmDialog
import com.example.fitlog.core.ui.components.FitLogDialog
import com.example.fitlog.core.ui.components.FitLogDialogAction
import com.example.fitlog.core.ui.components.FitLogDialogActionTone
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPopoverHost
import com.example.fitlog.core.ui.components.FitLogSharedKeys
import com.example.fitlog.core.ui.components.PageMaxWidth
import com.example.fitlog.core.ui.components.fitLogSharedContainerBounds
import com.example.fitlog.core.ui.components.fitLogSharedSecondaryEnterExit
import com.example.fitlog.core.ui.components.fitLogSharedTextBounds
import com.example.fitlog.core.ui.components.fitLogTopBarProgressiveBlur
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.components.rememberFitLogPopoverHostState
import com.example.fitlog.core.ui.components.rememberTopBarBlurRadius
import com.example.fitlog.core.ui.format.displayName
import com.example.fitlog.core.ui.format.formatMonthDay
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.today.components.DocumentTitle
import com.example.fitlog.feature.today.components.EmptyWorkoutCard
import com.example.fitlog.feature.today.components.ExerciseDatabaseCard
import com.example.fitlog.feature.today.components.FocusPickerSheet
import com.example.fitlog.feature.today.components.MarkdownSourceSheet
import com.example.fitlog.feature.today.components.NoteArea
import com.example.fitlog.feature.today.components.QuickKeyboard
import com.example.fitlog.feature.today.components.RestDayCard
import com.example.fitlog.feature.today.components.TodayTopBar

@Composable
fun TodayRoute(
    viewModel: TodayViewModel,
    onChangeVault: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionDate: DiaryDate? = null,
    sharedTransitionSource: DiaryTransitionSource = DiaryTransitionSource.Home,
    onManageTemplates: () -> Unit = {},
    onEditTemplate: (TrainingTemplateId) -> Unit = {},
    onBack: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnManageTemplates by rememberUpdatedState(onManageTemplates)
    val currentOnEditTemplate by rememberUpdatedState(onEditTemplate)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshFromDiskIfChanged()
    }

    LaunchedEffect(viewModel) {
        viewModel.navEvents.collect { event ->
            when (event) {
                TodayNavEvent.OpenTemplateManagement -> currentOnManageTemplates()
                is TodayNavEvent.OpenTemplateEdit -> currentOnEditTemplate(event.templateId)
            }
        }
    }

    val onAction: (TodayAction) -> Unit = remember(viewModel, onChangeVault, onBack) {
        { action ->
            when (action) {
                TodayAction.Back -> onBack?.invoke()
                TodayAction.ChangeVault -> onChangeVault()
                else -> viewModel.onAction(action)
            }
        }
    }

    TodayScreen(
        state = state,
        onAction = onAction,
        sharedTransitionDate = sharedTransitionDate,
        sharedTransitionSource = sharedTransitionSource,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodayScreen(
    state: TodayUiState,
    onAction: (TodayAction) -> Unit,
    sharedTransitionDate: DiaryDate? = null,
    sharedTransitionSource: DiaryTransitionSource = DiaryTransitionSource.Home,
    modifier: Modifier = Modifier,
) {
    val pageColor = FitLogTokens.colors.paperBg
    val sharedCalendarDateIso = sharedTransitionDate
        ?.takeIf { sharedTransitionSource == DiaryTransitionSource.Calendar }
        ?.iso
    val secondaryModifier = if (sharedTransitionDate != null) {
        Modifier.fitLogSharedSecondaryEnterExit()
    } else {
        Modifier
    }
    val dayBodyEnterSpec = FitLogMotion.t2EnterSpec<Float>()
    val dayBodyExitSpec = FitLogMotion.t2ExitSpec<Float>()
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isImeVisible = WindowInsets.isImeVisible
    val activeExerciseAnchor = remember { BringIntoViewAnchor() }
    val addButtonAnchor = remember { BringIntoViewAnchor() }
    val noteCardAnchor = remember { BringIntoViewAnchor() }

    var isNoteFocused by remember { mutableStateOf(false) }
    val scrollViewportHeightPx = remember { mutableIntStateOf(0) }

    val activeEditor = state.activeEditor
    val suggestedExercises = remember(state.catalog, state.templates, state.draft.focus, state.draft.isRestDay) {
        state.suggestedExercises
    }
    val horizontalMargin = pageMargin()
    val undoBarGradient = remember(pageColor) {
        Brush.verticalGradient(
            colors = listOf(pageColor.copy(alpha = 0f), pageColor),
        )
    }
    val inputSource = resolveInputSource(
        isNoteFocused = isNoteFocused,
        isImeVisible = isImeVisible,
        isKeyboardVisible = state.isKeyboardVisible,
    )
    val scrollTarget = resolveScrollIntoViewTarget(
        inputSource = inputSource,
        exercises = state.draft.exercises,
        activeExerciseId = activeEditor?.exerciseId,
    )

    val latestIsKeyboardVisible by rememberUpdatedState(state.isKeyboardVisible)
    val latestIsNoteFocused by rememberUpdatedState(isNoteFocused)
    val latestOnAction by rememberUpdatedState(onAction)

    val pendingDeletion = state.pendingDeletion
    val deletedExerciseMessage = pendingDeletion?.let {
        stringResource(R.string.today_deleted_exercise, it.entry.canonicalName)
    }
    val undoActionLabel = stringResource(R.string.common_undo)

    LaunchedEffect(pendingDeletion?.entry?.localId) {
        snackbarHostState.currentSnackbarData?.dismiss()
        if (pendingDeletion != null && deletedExerciseMessage != null) {
            val result = snackbarHostState.showSnackbar(
                message = deletedExerciseMessage,
                actionLabel = undoActionLabel,
                duration = SnackbarDuration.Indefinite,
            )
            if (result == SnackbarResult.ActionPerformed) {
                latestOnAction(TodayAction.UndoDelete)
            }
        }
    }

    val clearTextInputFocus: () -> Unit = {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }
    val latestClearTextInputFocus by rememberUpdatedState(clearTextInputFocus)

    TodayInputExclusionEffects(
        isKeyboardVisible = state.isKeyboardVisible,
        overlay = state.overlay,
        isImeVisible = isImeVisible,
        isNoteFocused = isNoteFocused,
        onClearTextInputFocus = clearTextInputFocus,
        onClearFocusOnly = { focusManager.clearFocus(force = true) },
        onDismissKeyboard = { onAction(TodayAction.DismissKeyboard) },
    )

    TodayInputScrollEffects(
        scrollState = scrollState,
        scrollTarget = scrollTarget,
        activeExerciseId = activeEditor?.exerciseId,
        exerciseCount = state.draft.exercises.size,
        isImeVisible = isImeVisible,
        scrollViewportHeightPx = { scrollViewportHeightPx.intValue },
        activeExerciseAnchor = activeExerciseAnchor,
        addButtonAnchor = addButtonAnchor,
        noteCardAnchor = noteCardAnchor,
    )

    val isScrolled by remember(scrollState) {
        derivedStateOf { scrollState.value > 0 }
    }
    val topBarBlurRadius = rememberTopBarBlurRadius(isScrolled = isScrolled)

    val popoverHostState = rememberFitLogPopoverHostState()
    val hasBackTarget = popoverHostState.isOpen ||
        state.isKeyboardVisible ||
        isNoteFocused

    BackHandler(enabled = hasBackTarget) {
        when {
            popoverHostState.isOpen -> popoverHostState.dismiss()
            state.isKeyboardVisible -> onAction(TodayAction.DismissKeyboard)
            isNoteFocused -> clearTextInputFocus()
        }
    }

    FitLogPopoverHost(
        hostState = popoverHostState,
        modifier = modifier,
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (sharedTransitionDate != null) {
                        Modifier.fitLogSharedContainerBounds(
                            key = FitLogSharedKeys.DiaryCard(
                                dateIso = sharedTransitionDate.iso,
                                source = sharedTransitionSource,
                            ),
                            shape = MaterialTheme.shapes.large,
                        )
                    } else {
                        Modifier
                    },
                ),
            containerColor = pageColor,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TodayTopBar(
                    date = state.draft.date,
                    canEdit = state.loadState is TodayLoadState.Ready,
                    titleModifier = if (sharedCalendarDateIso != null) {
                        Modifier.fitLogSharedTextBounds(
                            FitLogSharedKeys.DiaryDateText(
                                dateIso = sharedCalendarDateIso,
                                source = DiaryTransitionSource.Calendar,
                            ),
                        )
                    } else {
                        Modifier
                    },
                    secondaryModifier = secondaryModifier,
                    onBack = {
                        clearTextInputFocus()
                        onAction(TodayAction.Back)
                    },
                    onOpenFocusPicker = {
                        clearTextInputFocus()
                        onAction(TodayAction.OpenFocusPicker)
                    },
                    onManageTemplates = {
                        clearTextInputFocus()
                        onAction(TodayAction.OpenTemplateManagement)
                    },
                    onViewMarkdown = {
                        clearTextInputFocus()
                        onAction(TodayAction.OpenMarkdownSource)
                    },
                    onDeleteRecord = {
                        clearTextInputFocus()
                        onAction(TodayAction.RequestDeleteTodayRecord)
                    },
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                when (val loadState = state.loadState) {
                    TodayLoadState.Loading -> {
                        FitLogLoadingPage(
                            modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                        )
                    }
                    is TodayLoadState.Error -> {
                        val message = when (val error = loadState.error) {
                            TodayError.Generic -> stringResource(R.string.today_error_generic)
                            is TodayError.Message -> error.text
                        }
                        Column(
                            modifier = Modifier
                                .widthIn(max = PageMaxWidth)
                                .fillMaxSize()
                                .padding(top = innerPadding.calculateTopPadding())
                                .padding(horizontal = 16.dp, vertical = 16.dp)
                                .navigationBarsPadding(),
                        ) {
                            FitLogErrorBanner(
                                message = message,
                                actions = {
                                    FitLogErrorBannerAction(
                                        label = stringResource(R.string.common_retry),
                                        onClick = { onAction(TodayAction.RetryLoad) },
                                    )
                                },
                            )
                        }
                    }
                    is TodayLoadState.Ready -> {
                        Column(
                            modifier = Modifier
                                .widthIn(max = PageMaxWidth)
                                .fillMaxSize()
                                .consumeWindowInsets(innerPadding)
                                .imePadding(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .fitLogTopBarProgressiveBlur(
                                        topBarHeight = innerPadding.calculateTopPadding(),
                                        blurRadius = topBarBlurRadius,
                                    )
                                    .onSizeChanged { scrollViewportHeightPx.intValue = it.height }
                                    .verticalScroll(scrollState)
                                    .padding(top = innerPadding.calculateTopPadding())
                                    .dismissInputOnBackgroundTap(
                                        scrollState = scrollState,
                                        shouldDismissNote = { latestIsNoteFocused },
                                        shouldDismissKeyboard = { latestIsKeyboardVisible },
                                        onDismissNote = { latestClearTextInputFocus() },
                                        onDismissKeyboard = { latestOnAction(TodayAction.DismissKeyboard) },
                                    )
                                    .then(
                                        if (isImeVisible || state.isKeyboardVisible) {
                                            Modifier.padding(bottom = KeyboardClearanceDp)
                                        } else {
                                            Modifier
                                                .navigationBarsPadding()
                                                .padding(bottom = 96.dp)
                                        },
                                    ),
                            ) {
                                state.error?.let { error ->
                                    val message = when (error) {
                                        TodayError.Generic -> stringResource(R.string.today_error_generic)
                                        is TodayError.Message -> error.text
                                    }
                                    FitLogErrorBanner(
                                        message = message,
                                        modifier = Modifier.padding(horizontal = horizontalMargin, vertical = 4.dp),
                                        actions = {
                                            FitLogErrorBannerAction(
                                                label = stringResource(R.string.common_dismiss),
                                                onClick = { onAction(TodayAction.ClearError) },
                                            )
                                        },
                                    )
                                }

                                if (state.hasExternalConflict) {
                                    FitLogErrorBanner(
                                        message = stringResource(R.string.today_external_conflict_message),
                                        modifier = Modifier.padding(horizontal = horizontalMargin, vertical = 4.dp),
                                        actions = {
                                            FitLogErrorBannerAction(
                                                label = stringResource(R.string.today_external_conflict_reload),
                                                onClick = { onAction(TodayAction.ReloadExternalConflict) },
                                            )
                                            FitLogErrorBannerAction(
                                                label = stringResource(R.string.today_external_conflict_overwrite),
                                                onClick = { onAction(TodayAction.ForceOverwriteConflict) },
                                            )
                                        },
                                    )
                                }

                                DocumentTitle(
                                    focus = loadState.draft.focus,
                                    templateName = state.activeTemplate?.name,
                                    date = sharedTransitionDate,
                                    sharedTransitionSource = sharedTransitionSource,
                                    onOpenFocusPicker = {
                                        clearTextInputFocus()
                                        onAction(TodayAction.OpenFocusPicker)
                                    },
                                )

                                AnimatedContent(
                                    targetState = loadState.dayBodyMode,
                                    transitionSpec = {
                                        (fadeIn(dayBodyEnterSpec) togetherWith fadeOut(dayBodyExitSpec))
                                            .using(SizeTransform(clip = false))
                                    },
                                    label = "day_body",
                                    modifier = Modifier.padding(horizontal = horizontalMargin),
                                ) { mode ->
                                    when (mode) {
                                        DayBodyMode.RestDay -> RestDayCard(
                                            onSwitchToTraining = {
                                                clearTextInputFocus()
                                                onAction(TodayAction.SwitchFromRestToTraining)
                                            },
                                            onCancelRestDay = {
                                                clearTextInputFocus()
                                                onAction(TodayAction.ClearRestDay)
                                            },
                                            modifier = secondaryModifier,
                                        )
                                        DayBodyMode.PickFocus -> EmptyWorkoutCard(
                                            needsFocus = true,
                                            onPrimaryAction = {
                                                clearTextInputFocus()
                                                onAction(TodayAction.OpenFocusPicker)
                                            },
                                            onSetRestDay = {
                                                clearTextInputFocus()
                                                onAction(TodayAction.SetRestDay)
                                            },
                                            modifier = secondaryModifier,
                                        )
                                        DayBodyMode.EmptyWorkout -> EmptyWorkoutCard(
                                            needsFocus = false,
                                            onPrimaryAction = {
                                                clearTextInputFocus()
                                                onAction(TodayAction.AddExercise)
                                            },
                                            onSetRestDay = {
                                                clearTextInputFocus()
                                                onAction(TodayAction.SetRestDay)
                                            },
                                            modifier = secondaryModifier,
                                        )
                                        DayBodyMode.Exercises -> ExerciseDatabaseCard(
                                            exercises = loadState.draft.exercises,
                                            activeExerciseId = activeEditor?.exerciseId,
                                            activeGroupIndex = activeEditor?.groupIndex ?: 0,
                                            onSelectExercise = { localId ->
                                                clearTextInputFocus()
                                                onAction(TodayAction.SelectExercise(localId))
                                            },
                                            onSelectGroup = { localId, groupIndex ->
                                                clearTextInputFocus()
                                                onAction(TodayAction.SelectGroup(localId, groupIndex))
                                            },
                                            onRemoveGroup = { localId, groupIndex ->
                                                onAction(TodayAction.RemoveGroup(localId, groupIndex))
                                            },
                                            onDeleteExercise = { localId ->
                                                onAction(TodayAction.DeleteExercise(localId))
                                            },
                                            onAddExercise = {
                                                clearTextInputFocus()
                                                onAction(TodayAction.AddExercise)
                                            },
                                            activeExerciseModifier = activeExerciseAnchor.modifier(),
                                            addButtonModifier = addButtonAnchor.modifier(),
                                            sharedTransitionDate = sharedTransitionDate?.takeIf {
                                                sharedTransitionSource == DiaryTransitionSource.Calendar
                                            },
                                            sharedTransitionSource = sharedTransitionSource,
                                        )
                                    }
                                }

                                NoteArea(
                                    text = loadState.draft.note,
                                    onTextChange = { onAction(TodayAction.UpdateNote(it)) },
                                    onFocusChanged = { focused ->
                                        val wasFocused = isNoteFocused
                                        isNoteFocused = focused
                                        if (focused) {
                                            if (state.isKeyboardVisible) {
                                                onAction(TodayAction.DismissKeyboard)
                                            }
                                        } else if (wasFocused) {
                                            onAction(TodayAction.NoteFocusLost)
                                        }
                                    },
                                    modifier = noteCardAnchor
                                        .modifier()
                                        .expandChildBringIntoView(extraBottom = KeyboardClearanceDp)
                                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                                        .then(secondaryModifier),
                                )
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val snackbarModifier = Modifier
                                    .fillMaxWidth()
                                    .background(undoBarGradient)
                                    .then(
                                        if (state.isKeyboardVisible || isImeVisible) {
                                            Modifier
                                        } else {
                                            Modifier.navigationBarsPadding()
                                        },
                                    )
                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = snackbarModifier,
                                ) { snackbarData ->
                                    DeletionUndoSnackbar(
                                        snackbarData = snackbarData,
                                        onDismiss = { latestOnAction(TodayAction.DismissPendingDeletion) },
                                    )
                                }

                                val activeExercise = state.activeExercise
                                val activeGroup = state.activeGroup
                                val currentKeyboardPayload = if (
                                    state.isKeyboardVisible &&
                                    activeEditor != null &&
                                    activeExercise != null &&
                                    activeGroup != null
                                ) {
                                    QuickKeyboardPayload(
                                        activeExercise = activeExercise,
                                        activeGroup = activeGroup,
                                        activeLoadMode = state.activeLoadMode,
                                        activeField = activeEditor.field,
                                        fieldInputBuffer = activeEditor.input.text,
                                        isExercisePickerOpen = activeEditor.isExercisePickerOpen,
                                    )
                                } else {
                                    null
                                }
                                var cachedKeyboardPayload by remember { mutableStateOf<QuickKeyboardPayload?>(null) }
                                SideEffect {
                                    if (currentKeyboardPayload != null) {
                                        cachedKeyboardPayload = currentKeyboardPayload
                                    }
                                }
                                val displayKeyboardPayload = currentKeyboardPayload ?: cachedKeyboardPayload

                                AnimatedVisibility(
                                    visible = currentKeyboardPayload != null,
                                    enter = fadeIn(FitLogMotion.t2EnterSpec()) +
                                        expandVertically(
                                            animationSpec = FitLogMotion.t2SizeSpec(),
                                            expandFrom = Alignment.Top,
                                            clip = false,
                                        ),
                                    exit = fadeOut(FitLogMotion.t2ExitSpec()) +
                                        shrinkVertically(
                                            animationSpec = FitLogMotion.t2SizeSpec(),
                                            shrinkTowards = Alignment.Top,
                                            clip = false,
                                        ),
                                ) {
                                    val payload = displayKeyboardPayload
                                    if (payload != null) {
                                        QuickKeyboard(
                                            activeExercise = payload.activeExercise,
                                            activeGroup = payload.activeGroup,
                                            activeLoadMode = payload.activeLoadMode,
                                            activeField = payload.activeField,
                                            fieldInputBuffer = payload.fieldInputBuffer,
                                            isExercisePickerOpen = payload.isExercisePickerOpen,
                                            suggestedExercises = suggestedExercises,
                                            onSetExercisePickerOpen = { onAction(TodayAction.SetExercisePickerOpen(it)) },
                                            onSelectExercise = { onAction(TodayAction.ReplaceActiveExercise(it)) },
                                            onSelectOtherExercises = { onAction(TodayAction.OpenCurrentTemplateEdit) },
                                            onSelectLoadMode = { onAction(TodayAction.SelectLoadMode(it)) },
                                            onFocusField = { onAction(TodayAction.FocusField(it)) },
                                            onAddSetGroup = { onAction(TodayAction.AddSetGroup) },
                                            onInputDigit = { onAction(TodayAction.InputDigit(it)) },
                                            onInputDecimal = { onAction(TodayAction.InputDecimal) },
                                            onBackspace = { onAction(TodayAction.Backspace) },
                                            onClearField = { onAction(TodayAction.ClearField) },
                                            onStepField = { onAction(TodayAction.StepField(it)) },
                                            onFinish = { onAction(TodayAction.DismissKeyboard) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    when (val overlay = state.overlay) {
        TodayOverlay.None -> Unit
        TodayOverlay.FocusPicker -> {
            val exerciseCounts = remember(state.catalog, state.templates) {
                val catalogIds = state.catalog.mapTo(HashSet()) { it.id }
                state.templates.associate { template ->
                    template.id to template.exerciseIds.count { it in catalogIds }
                }
            }
            FocusPickerSheet(
                templates = state.templates,
                initialSelectedFocus = state.draft.focus,
                exerciseCounts = exerciseCounts,
                onConfirmWithImport = { onAction(TodayAction.ApplyFocusWithImport(it)) },
                onConfirmWithoutImport = { onAction(TodayAction.ApplyFocusOnly(it)) },
                onManageTemplates = { onAction(TodayAction.OpenTemplateManagement) },
                onDismiss = { onAction(TodayAction.CloseOverlay) },
            )
        }
        is TodayOverlay.MarkdownSource -> {
            MarkdownSourceSheet(
                fileName = overlay.fileName,
                markdown = overlay.content,
                warnings = overlay.warnings,
                onDismiss = { onAction(TodayAction.CloseOverlay) },
            )
        }
        is TodayOverlay.ConfirmReplaceExercises -> {
            FitLogDialog(
                title = stringResource(R.string.today_confirm_replace_title),
                message = stringResource(
                    R.string.today_confirm_replace_message,
                    overlay.currentCount,
                    overlay.targetFocus.displayName(),
                ),
                actions = listOf(
                    FitLogDialogAction(
                        label = stringResource(R.string.today_confirm_replace_action),
                        onClick = { onAction(TodayAction.ConfirmOverlayAction) },
                        tone = FitLogDialogActionTone.DESTRUCTIVE,
                    ),
                    FitLogDialogAction(
                        label = stringResource(R.string.focus_cta_switch_only),
                        onClick = { onAction(TodayAction.ApplyFocusOnly(overlay.targetFocus)) },
                        tone = FitLogDialogActionTone.DEFAULT,
                    ),
                    FitLogDialogAction(
                        label = stringResource(R.string.common_cancel),
                        onClick = { onAction(TodayAction.CloseOverlay) },
                        tone = FitLogDialogActionTone.MUTED,
                    ),
                ),
                onDismiss = { onAction(TodayAction.CloseOverlay) },
            )
        }
        is TodayOverlay.ConfirmSwitchToRestDay -> {
            FitLogConfirmDialog(
                title = stringResource(R.string.today_confirm_rest_title),
                message = stringResource(
                    R.string.today_confirm_rest_message,
                    overlay.currentCount,
                ),
                confirmLabel = stringResource(R.string.today_confirm_rest_action),
                dismissLabel = stringResource(R.string.common_cancel),
                onConfirm = { onAction(TodayAction.ConfirmOverlayAction) },
                onDismiss = { onAction(TodayAction.CloseOverlay) },
                isDestructive = true,
            )
        }
        is TodayOverlay.ConfirmDeleteTodayRecord -> {
            val dateLabel = formatMonthDay(state.draft.date)
            val message = when {
                overlay.exerciseCount > 0 && overlay.hasNote -> stringResource(
                    R.string.today_confirm_delete_message_exercises_and_note,
                    dateLabel,
                    overlay.exerciseCount,
                )
                overlay.exerciseCount > 0 -> stringResource(
                    R.string.today_confirm_delete_message_exercises,
                    dateLabel,
                    overlay.exerciseCount,
                )
                overlay.hasNote -> stringResource(
                    R.string.today_confirm_delete_message_note,
                    dateLabel,
                )
                else -> stringResource(
                    R.string.today_confirm_delete_message_empty,
                    dateLabel,
                )
            }
            FitLogConfirmDialog(
                title = stringResource(R.string.today_confirm_delete_title),
                message = message,
                confirmLabel = stringResource(R.string.common_delete),
                dismissLabel = stringResource(R.string.common_cancel),
                onConfirm = { onAction(TodayAction.ConfirmOverlayAction) },
                onDismiss = { onAction(TodayAction.CloseOverlay) },
                isDestructive = true,
            )
        }
    }
}

@Preview(showBackground = true, locale = "zh-rCN")
@Composable
private fun TodayScreenPreview() {
    val sampleCatalog = listOf(
        ExerciseDefinition(
            id = ExerciseId("dumbbell_flat_bench_press"),
            canonicalName = "哑铃平板卧推",
            defaultBasis = WeightBasis.PER_SIDE,
        ),
        ExerciseDefinition(
            id = ExerciseId("incline_dumbbell_press"),
            canonicalName = "上斜哑铃卧推",
            defaultBasis = WeightBasis.PER_SIDE,
        ),
        ExerciseDefinition(
            id = ExerciseId("triceps_pushdown"),
            canonicalName = "绳索下压",
            defaultBasis = WeightBasis.TOTAL,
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
    FitLogTheme {
        TodayScreen(
            state = TodayUiState(
                isLoading = false,
                hasLoaded = true,
                vaultName = "FitLog",
                draft = DiaryDraft(
                    date = DiaryDate.fromFileName("2026-12-11.md") ?: DiaryDate("2026-12-11"),
                    focus = TrainingFocus.CHEST_TRICEPS,
                    exercises = sampleExercises,
                    note = "肩部热身很充分，平板卧推发力稳定。",
                ),
                catalog = sampleCatalog,
            ),
            onAction = {},
        )
    }
}
