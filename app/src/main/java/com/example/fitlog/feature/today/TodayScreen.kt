package com.example.fitlog.feature.today

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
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
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPopoverHost
import com.example.fitlog.core.ui.components.PageMaxWidth
import com.example.fitlog.core.ui.components.fitLogTopBarProgressiveBlur
import com.example.fitlog.core.ui.components.rememberFitLogPopoverHostState
import com.example.fitlog.core.ui.components.rememberTopBarBlurRadius
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.today.components.DeletionUndoSnackbar
import com.example.fitlog.feature.today.components.DocumentTitle
import com.example.fitlog.feature.today.components.EmptyWorkoutCard
import com.example.fitlog.feature.today.components.ExerciseDatabaseCard
import com.example.fitlog.feature.today.components.FocusPickerSheet
import com.example.fitlog.feature.today.components.MarkdownSourceSheet
import com.example.fitlog.feature.today.components.NoteArea
import com.example.fitlog.feature.today.components.QuickKeyboard
import com.example.fitlog.feature.today.components.RestDayCard
import com.example.fitlog.feature.today.components.TodayTopBar
import kotlin.math.hypot
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun TodayRoute(
    viewModel: TodayViewModel,
    onChangeVault: () -> Unit,
    modifier: Modifier = Modifier,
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
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class, FlowPreview::class)
@Composable
private fun TodayScreen(
    state: TodayUiState,
    onAction: (TodayAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageColor = FitLogTokens.colors.paperBg
    val motion = MaterialTheme.motionScheme
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.isImeVisible
    val activeExerciseAnchor = remember { BringIntoViewAnchor() }
    val addButtonAnchor = remember { BringIntoViewAnchor() }
    val noteCardAnchor = remember { BringIntoViewAnchor() }

    var isNoteFocused by remember { mutableStateOf(false) }
    val wasImeVisible = remember { BooleanHolder(isImeVisible) }
    val scrollViewportHeightPx = remember { mutableIntStateOf(0) }
    val isUserDragging = remember { BooleanHolder(false) }

    val activeEditor = state.activeEditor
    val isFocusPickerOpen = state.overlay == TodayOverlay.FocusPicker
    var pendingPreviewFocus by remember(state.overlay) {
        mutableStateOf(state.draft.focus)
    }
    val previewDraft = remember(state.draft, state.catalog, state.templates, isFocusPickerOpen, pendingPreviewFocus) {
        if (!isFocusPickerOpen || pendingPreviewFocus == null) {
            state.draft
        } else {
            val previewFocus = pendingPreviewFocus!!
            if (previewFocus.isRestDay) {
                state.draft.copy(focus = previewFocus)
            } else {
                val importDefs = state.exercisesForFocus(previewFocus)
                val shouldPreviewImport = importDefs.isNotEmpty() &&
                    (previewFocus != state.draft.focus || state.draft.exercises.isEmpty())
                if (shouldPreviewImport) {
                    state.draft.copy(
                        focus = previewFocus,
                        exercises = importDefs.map { def ->
                            def.toDefaultEntry().copy(localId = "preview_${def.id.value}")
                        },
                    )
                } else {
                    state.draft.copy(focus = previewFocus)
                }
            }
        }
    }
    val previewDayBodyMode = when {
        previewDraft.isRestDay -> DayBodyMode.RestDay
        previewDraft.exercises.isNotEmpty() -> DayBodyMode.Exercises
        previewDraft.focus == null -> DayBodyMode.PickFocus
        else -> DayBodyMode.EmptyWorkout
    }
    val suggestedExercises = remember(state.catalog, state.templates, state.draft.focus, state.draft.isRestDay) {
        state.suggestedExercises
    }
    val undoBarGradient = remember(pageColor) {
        Brush.verticalGradient(
            colors = listOf(Color.Transparent, pageColor),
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
    val latestIsImeVisible by rememberUpdatedState(isImeVisible)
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

    // Mutual exclusion: opening QuickKeyboard clears text focus and hides system IME.
    SideEffect(state.isKeyboardVisible) {
        if (state.isKeyboardVisible) {
            clearTextInputFocus()
        }
    }

    // Opening any overlay clears background note focus.
    SideEffect(state.overlay) {
        if (state.overlay !is TodayOverlay.None) {
            if (isNoteFocused) {
                clearTextInputFocus()
            }
        }
    }

    // Sync with system IME visibility:
    // - IME opening dismisses QuickKeyboard (mutual exclusion)
    // - IME closing clears note focus so the cursor does not remain stuck
    SideEffect(isImeVisible) {
        if (isImeVisible && !wasImeVisible.value) {
            if (state.isKeyboardVisible && (isNoteFocused || state.overlay !is TodayOverlay.None)) {
                onAction(TodayAction.DismissKeyboard)
            }
        } else if (!isImeVisible && wasImeVisible.value) {
            if (isNoteFocused) {
                focusManager.clearFocus(force = true)
            }
        }
        wasImeVisible.value = isImeVisible
    }

    LaunchedEffect(scrollState) {
        val dragInteractions = mutableListOf<DragInteraction.Start>()
        scrollState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> dragInteractions.add(interaction)
                is DragInteraction.Stop -> dragInteractions.remove(interaction.start)
                is DragInteraction.Cancel -> dragInteractions.remove(interaction.start)
            }
            isUserDragging.value = dragInteractions.isNotEmpty()
        }
    }

    // Unified scroll-into-view for both QuickKeyboard and system IME with 12.dp bottom clearance.
    val clearancePx = with(density) { KeyboardClearanceDp.toPx() }
    LaunchedEffect(
        scrollTarget,
        activeEditor?.exerciseId,
        state.draft.exercises.size,
    ) {
        if (scrollTarget == ScrollIntoViewTarget.None) return@LaunchedEffect
        if (scrollTarget == ScrollIntoViewTarget.DailyNoteCard) {
            // Follow IME viewport shrinking frame-by-frame without debounce so the entire note
            // card + 12.dp clearance rises in a single smooth motion instead of two separate lifts.
            var lastViewportHeight = scrollViewportHeightPx.intValue
            var lastCardHeight = noteCardAnchor.heightPx
            snapshotFlow {
                Triple(
                    scrollViewportHeightPx.intValue,
                    latestIsImeVisible,
                    noteCardAnchor.heightPx,
                )
            }
                .distinctUntilChanged()
                .collect { (viewportHeight, imeVisible, cardHeight) ->
                    val viewportShrank = viewportHeight in 1 until lastViewportHeight
                    val cardGrew = cardHeight > lastCardHeight && lastCardHeight > 0
                    lastViewportHeight = viewportHeight
                    lastCardHeight = cardHeight

                    if (!imeVisible || isUserDragging.value) return@collect

                    if (viewportShrank) {
                        val targetScroll = scrollState.maxValue
                        if (scrollState.value < targetScroll) {
                            scrollState.scrollTo(targetScroll)
                        }
                    } else if (cardGrew) {
                        noteCardAnchor.bringIntoView(clearancePx)
                    }
                }
        } else {
            val anchor = when (scrollTarget) {
                ScrollIntoViewTarget.ActiveExercise -> activeExerciseAnchor
                ScrollIntoViewTarget.AddExerciseButton -> addButtonAnchor
                ScrollIntoViewTarget.DailyNoteCard,
                ScrollIntoViewTarget.None,
                -> null
            } ?: return@LaunchedEffect
            snapshotFlow {
                Pair(
                    scrollViewportHeightPx.intValue,
                    anchor.heightPx,
                )
            }
                .distinctUntilChanged()
                .debounce(60L)
                .collect {
                    if (!scrollState.isScrollInProgress) {
                        anchor.bringIntoView(clearancePx)
                    }
                }
        }
    }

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
            modifier = Modifier.fillMaxSize(),
            containerColor = pageColor,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TodayTopBar(
                    date = previewDraft.date,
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
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                if (state.isLoading) {
                    FitLogLoadingPage(
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                    )
                } else {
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
                            .pointerInput(Unit) {
                                val maxTapSlop = viewConfiguration.touchSlop * 0.5f
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val downPos = down.position
                                    val downTime = down.uptimeMillis
                                    val startScroll = scrollState.value
                                    var cancelled = down.isConsumed || scrollState.isScrollInProgress
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Final)
                                        if (event.changes.size > 1) {
                                            cancelled = true
                                        }
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                            ?: break
                                        if (change.isConsumed || scrollState.isScrollInProgress || scrollState.value != startScroll) {
                                            cancelled = true
                                        }
                                        val distance = hypot(
                                            (change.position.x - downPos.x).toDouble(),
                                            (change.position.y - downPos.y).toDouble(),
                                        ).toFloat()
                                        if (distance > maxTapSlop) {
                                            cancelled = true
                                        }
                                        if (!change.pressed) {
                                            val isShortTap = change.uptimeMillis - downTime < 300L
                                            if (!cancelled && isShortTap) {
                                                if (latestIsNoteFocused) {
                                                    clearTextInputFocus()
                                                }
                                                if (latestIsKeyboardVisible) {
                                                    latestOnAction(TodayAction.DismissKeyboard)
                                                }
                                            }
                                            break
                                        }
                                    }
                                }
                            }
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
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                                actions = {
                                    FitLogErrorBannerAction(
                                        label = stringResource(R.string.common_dismiss),
                                        onClick = { onAction(TodayAction.ClearError) },
                                    )
                                },
                            )
                        }

                        DocumentTitle(
                            focus = previewDraft.focus,
                            onOpenFocusPicker = {
                                clearTextInputFocus()
                                onAction(TodayAction.OpenFocusPicker)
                            },
                        )

                        AnimatedContent(
                            targetState = previewDayBodyMode,
                            transitionSpec = {
                                fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
                            },
                            label = "day_body",
                            modifier = Modifier.padding(horizontal = 16.dp),
                        ) { mode ->
                            when (mode) {
                                DayBodyMode.RestDay -> RestDayCard(
                                    onSwitchToTraining = {
                                        clearTextInputFocus()
                                        onAction(TodayAction.SwitchFromRestToTraining)
                                    },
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
                                )
                                DayBodyMode.Exercises -> ExerciseDatabaseCard(
                                    exercises = previewDraft.exercises,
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
                                )
                            }
                        }

                        NoteArea(
                            text = state.draft.note,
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
                                .padding(start = 16.dp, end = 16.dp, top = 16.dp),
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
                            enter = fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it },
                            exit = fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.defaultSpatialSpec()) { it },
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

    when (val overlay = state.overlay) {
        TodayOverlay.None -> Unit
        TodayOverlay.FocusPicker -> {
            val selectedImportCount = remember(state.catalog, state.templates, pendingPreviewFocus) {
                state.exercisesForFocus(pendingPreviewFocus).size
            }
            FocusPickerSheet(
                templates = state.templates,
                selectedFocus = pendingPreviewFocus,
                selectedImportCount = selectedImportCount,
                onPreviewFocus = { pendingPreviewFocus = it },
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
                onDismiss = { onAction(TodayAction.CloseOverlay) },
            )
        }
        is TodayOverlay.ConfirmReplaceExercises -> {
            AlertDialog(
                onDismissRequest = { onAction(TodayAction.CloseOverlay) },
                title = { Text(text = stringResource(R.string.today_confirm_replace_title)) },
                text = {
                    Text(
                        text = stringResource(
                            R.string.today_confirm_replace_message,
                            overlay.currentCount,
                            overlay.importCount,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { onAction(TodayAction.ConfirmOverlayAction) }) {
                        Text(text = stringResource(R.string.today_confirm_replace_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onAction(TodayAction.CloseOverlay) }) {
                        Text(text = stringResource(R.string.common_cancel))
                    }
                },
            )
        }
        is TodayOverlay.ConfirmSwitchToRestDay -> {
            AlertDialog(
                onDismissRequest = { onAction(TodayAction.CloseOverlay) },
                title = { Text(text = stringResource(R.string.today_confirm_rest_title)) },
                text = {
                    Text(
                        text = stringResource(
                            R.string.today_confirm_rest_message,
                            overlay.currentCount,
                        ),
                    )
                },
                confirmButton = {
                    TextButton(onClick = { onAction(TodayAction.ConfirmOverlayAction) }) {
                        Text(text = stringResource(R.string.today_confirm_rest_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { onAction(TodayAction.CloseOverlay) }) {
                        Text(text = stringResource(R.string.common_cancel))
                    }
                },
            )
        }
    }
}

@Immutable
private data class QuickKeyboardPayload(
    val activeExercise: ExerciseEntry,
    val activeGroup: SetGroup,
    val activeLoadMode: WeightMode,
    val activeField: EntryField,
    val fieldInputBuffer: String,
    val isExercisePickerOpen: Boolean,
)

private class BooleanHolder(var value: Boolean)

private class BringIntoViewAnchor {
    private val requester = BringIntoViewRequester()
    private var widthPx: Int = 0
    private val heightPxState = mutableIntStateOf(0)

    val heightPx: Int
        get() = heightPxState.intValue

    fun modifier(): Modifier = Modifier
        .onSizeChanged {
            widthPx = it.width
            heightPxState.intValue = it.height
        }
        .bringIntoViewRequester(requester)

    suspend fun bringIntoView(extraBottomPx: Float) {
        requester.bringIntoView(
            computeBringIntoViewRect(
                widthPx = widthPx,
                heightPx = heightPxState.intValue,
                extraBottomPx = extraBottomPx,
            ),
        )
    }
}

private fun Modifier.expandChildBringIntoView(extraBottom: Dp): Modifier =
    this then ExpandChildBringIntoViewElement(extraBottom)

private data class ExpandChildBringIntoViewElement(
    val extraBottom: Dp,
) : ModifierNodeElement<ExpandChildBringIntoViewNode>() {
    override fun create(): ExpandChildBringIntoViewNode =
        ExpandChildBringIntoViewNode(extraBottom)

    override fun update(node: ExpandChildBringIntoViewNode) {
        node.extraBottom = extraBottom
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "expandChildBringIntoView"
        properties["extraBottom"] = extraBottom
    }
}

private class ExpandChildBringIntoViewNode(
    var extraBottom: Dp,
) : Modifier.Node(), BringIntoViewModifierNode {
    override suspend fun bringIntoView(
        childCoordinates: LayoutCoordinates,
        boundsProvider: () -> androidx.compose.ui.geometry.Rect?,
    ) {
        val extraBottomPx = with(requireDensity()) { extraBottom.toPx() }
        bringIntoView {
            val size = requireLayoutCoordinates().size
            computeBringIntoViewRect(
                widthPx = size.width,
                heightPx = size.height,
                extraBottomPx = extraBottomPx,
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
