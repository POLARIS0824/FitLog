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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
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
import com.example.fitlog.core.model.TrainingFocusPreset
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.PageMaxWidth
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.today.components.CustomExerciseDialog
import com.example.fitlog.feature.today.components.CustomMoodDialog
import com.example.fitlog.feature.today.components.DeletionUndoBar
import com.example.fitlog.feature.today.components.EmptyWorkoutCard
import com.example.fitlog.feature.today.components.ExerciseList
import com.example.fitlog.feature.today.components.FocusHeader
import com.example.fitlog.feature.today.components.FocusPickerSheet
import com.example.fitlog.feature.today.components.NoteSection
import com.example.fitlog.feature.today.components.QuickKeyboard
import com.example.fitlog.feature.today.components.RestDayCard
import com.example.fitlog.feature.today.components.TopBar
import kotlin.math.hypot
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun TodayRoute(
    viewModel: TodayViewModel,
    onChangeVault: () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    TodayScreen(
        state = state,
        onChangeVault = onChangeVault,
        onBack = onBack,
        onOpenFocusPicker = viewModel::openFocusPicker,
        onCloseOverlay = viewModel::closeOverlay,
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
        onNoteFocusLost = viewModel::flushPendingSave,
        onToggleMood = viewModel::toggleMood,
        onOpenCustomMoodDialog = viewModel::openCustomMoodDialog,
        onSaveCustomMoodLabels = viewModel::saveCustomMoodLabels,
        onSetMoodBarEnabled = viewModel::setMoodBarEnabled,
        onClearNote = viewModel::clearNote,
        onClearError = viewModel::clearError,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class, FlowPreview::class)
@Composable
private fun TodayScreen(
    state: TodayUiState,
    onChangeVault: () -> Unit,
    onBack: (() -> Unit)?,
    onOpenFocusPicker: () -> Unit,
    onCloseOverlay: () -> Unit,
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
    onNoteFocusLost: () -> Unit,
    onToggleMood: (String) -> Unit,
    onOpenCustomMoodDialog: () -> Unit,
    onSaveCustomMoodLabels: (List<String>) -> Unit,
    onSetMoodBarEnabled: (Boolean) -> Unit,
    onClearNote: () -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageColor = FitLogTokens.colors.page
    val motion = MaterialTheme.motionScheme
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.isImeVisible
    val activeExerciseAnchor = remember { BringIntoViewAnchor() }
    val addButtonAnchor = remember { BringIntoViewAnchor() }
    val noteCardAnchor = remember { BringIntoViewAnchor() }

    var isNoteFocused by remember { mutableStateOf(false) }
    val wasImeVisible = remember { BooleanHolder(isImeVisible) }
    var revealedExerciseId by remember { mutableStateOf<String?>(null) }
    val scrollViewportHeightPx = remember { mutableIntStateOf(0) }
    val isUserDragging = remember { BooleanHolder(false) }

    val activeEditor = state.activeEditor
    val suggestedExercises = remember(state.catalog, state.draft.focus, state.draft.isRestDay) {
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
    val latestRevealedExerciseId by rememberUpdatedState(revealedExerciseId)
    val latestOnDismissKeyboard by rememberUpdatedState(onDismissKeyboard)

    val clearTextInputFocus: () -> Unit = {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
    }

    SideEffect(state.draft.exercises) {
        if (revealedExerciseId != null && state.draft.exercises.none { it.localId == revealedExerciseId }) {
            revealedExerciseId = null
        }
    }

    // Mutual exclusion: opening QuickKeyboard clears text focus and hides system IME.
    SideEffect(state.isKeyboardVisible) {
        if (state.isKeyboardVisible) {
            clearTextInputFocus()
            revealedExerciseId = null
        }
    }

    // Opening any overlay collapses swiped rows and clears background note focus.
    SideEffect(state.overlay) {
        if (state.overlay !is TodayOverlay.None) {
            revealedExerciseId = null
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
                onDismissKeyboard()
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
        state.isMoodBarEnabled,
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

    val hasBackTarget = activeEditor?.isExercisePickerOpen == true ||
        state.isKeyboardVisible ||
        isNoteFocused ||
        revealedExerciseId != null

    BackHandler(enabled = hasBackTarget) {
        when {
            activeEditor?.isExercisePickerOpen == true -> onSetExercisePickerOpen(false)
            state.isKeyboardVisible -> onDismissKeyboard()
            isNoteFocused -> clearTextInputFocus()
            revealedExerciseId != null -> revealedExerciseId = null
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = pageColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopBar(
                date = state.draft.date,
                onChangeVault = {
                    clearTextInputFocus()
                    onChangeVault()
                },
                onBack = onBack,
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = PageMaxWidth)
                    .padding(top = innerPadding.calculateTopPadding())
                    .imePadding(),
            ) {

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .onSizeChanged { scrollViewportHeightPx.intValue = it.height }
                    .verticalScroll(scrollState)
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
                                            latestOnDismissKeyboard()
                                        }
                                        if (latestRevealedExerciseId != null) {
                                            revealedExerciseId = null
                                        }
                                    }
                                    break
                                }
                            }
                        }
                    }
                    .then(
                        if (isImeVisible || state.isKeyboardVisible) {
                            Modifier.padding(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = KeyboardClearanceDp,
                            )
                        } else {
                            Modifier
                                .navigationBarsPadding()
                                .padding(
                                    start = 16.dp,
                                    end = 16.dp,
                                    bottom = 96.dp,
                                )
                        },
                    ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                state.error?.let { error ->
                    val message = when (error) {
                        TodayError.Generic -> stringResource(R.string.today_error_generic)
                        is TodayError.Message -> error.text
                    }
                    FitLogErrorBanner(
                        message = message,
                        actions = {
                            FitLogErrorBannerAction(
                                label = stringResource(R.string.common_dismiss),
                                onClick = onClearError,
                            )
                        },
                    )
                }

                FocusHeader(
                    focus = state.draft.focus,
                    onOpenFocusPicker = {
                        clearTextInputFocus()
                        onOpenFocusPicker()
                    },
                )

                AnimatedContent(
                    targetState = state.dayBodyMode,
                    transitionSpec = {
                        fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec())
                    },
                    label = "day_body",
                ) { mode ->
                    when (mode) {
                        DayBodyMode.RestDay -> RestDayCard(
                            onSwitchToTraining = {
                                clearTextInputFocus()
                                onSwitchFromRestToTraining()
                            },
                        )
                        DayBodyMode.EmptyWorkout -> EmptyWorkoutCard(
                            onAddFirstExercise = {
                                clearTextInputFocus()
                                onAddExercise()
                            },
                            onSetRestDay = {
                                clearTextInputFocus()
                                onSetRestDay()
                            },
                        )
                        DayBodyMode.Exercises -> ExerciseList(
                            exercises = state.draft.exercises,
                            activeExerciseId = activeEditor?.exerciseId,
                            activeGroupIndex = activeEditor?.groupIndex ?: 0,
                            activeRowModifier = activeExerciseAnchor.modifier(),
                            addButtonModifier = addButtonAnchor.modifier(),
                            revealedExerciseId = revealedExerciseId,
                            onRevealedExerciseIdChange = { revealedExerciseId = it },
                            onSelectExercise = { localId ->
                                clearTextInputFocus()
                                onSelectExercise(localId)
                            },
                            onSelectGroup = { localId, groupIndex ->
                                clearTextInputFocus()
                                onSelectGroup(localId, groupIndex)
                            },
                            onRemoveGroup = onRemoveGroup,
                            onDeleteExercise = onDeleteExercise,
                            onAddExercise = {
                                clearTextInputFocus()
                                onAddExercise()
                            },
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
                    onNoteFocusChanged = { focused ->
                        val wasFocused = isNoteFocused
                        isNoteFocused = focused
                        if (focused) {
                            revealedExerciseId = null
                            if (state.isKeyboardVisible) {
                                onDismissKeyboard()
                            }
                        } else if (wasFocused) {
                            onNoteFocusLost()
                        }
                    },
                    onToggleMood = { label ->
                        clearTextInputFocus()
                        onToggleMood(label)
                    },
                    onOpenCustomMoodDialog = {
                        clearTextInputFocus()
                        onOpenCustomMoodDialog()
                    },
                    onSetMoodBarEnabled = { enabled ->
                        clearTextInputFocus()
                        onSetMoodBarEnabled(enabled)
                    },
                    onClearNote = {
                        clearTextInputFocus()
                        onClearNote()
                    },
                    cardModifier = noteCardAnchor
                        .modifier()
                        .expandChildBringIntoView(extraBottom = KeyboardClearanceDp),
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
            ) {
                AnimatedVisibility(
                    visible = state.pendingDeletion != null,
                    enter = fadeIn(motion.fastEffectsSpec()) + slideInVertically(motion.fastSpatialSpec()) { it / 2 },
                    exit = fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { it / 2 },
                ) {
                    val deletedName = state.pendingDeletion?.entry?.canonicalName.orEmpty()
                    val undoBarModifier = Modifier
                        .fillMaxWidth()
                        .background(undoBarGradient)
                        .then(
                            if (state.isKeyboardVisible || isImeVisible) {
                                Modifier
                            } else {
                                Modifier.navigationBarsPadding()
                            },
                        )
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = if (state.isKeyboardVisible) 8.dp else 16.dp,
                        )
                    DeletionUndoBar(
                        exerciseName = deletedName,
                        onUndo = onUndoDelete,
                        modifier = undoBarModifier,
                    )
                }

                val activeExercise = state.activeExercise
                val activeGroup = state.activeGroup
                AnimatedVisibility(
                    visible = state.isKeyboardVisible && activeEditor != null && activeExercise != null && activeGroup != null,
                    enter = fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it },
                    exit = fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.defaultSpatialSpec()) { it },
                ) {
                    if (activeEditor != null && activeExercise != null && activeGroup != null) {
                        QuickKeyboard(
                            activeExercise = activeExercise,
                            activeGroup = activeGroup,
                            activeLoadMode = state.activeLoadMode,
                            activeField = activeEditor.field,
                            fieldInputBuffer = activeEditor.input.text,
                            isExercisePickerOpen = activeEditor.isExercisePickerOpen,
                            suggestedExercises = suggestedExercises,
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
    }

    when (state.overlay) {
        TodayOverlay.None -> Unit
        TodayOverlay.FocusPicker -> FocusPickerSheet(
            currentFocus = state.draft.focus,
            onSelectPreset = onSelectFocusPreset,
            onSubmitCustomFocus = onSubmitCustomFocus,
            onDismiss = onCloseOverlay,
        )
        TodayOverlay.CustomExercise -> CustomExerciseDialog(
            onDismiss = onCloseOverlay,
            onConfirm = onCreateCustomExercise,
        )
        TodayOverlay.CustomMood -> CustomMoodDialog(
            currentLabels = state.persistentMoodLabels,
            onDismiss = onCloseOverlay,
            onSave = onSaveCustomMoodLabels,
        )
    }
}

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
                    date = DiaryDate.fromFileName("2026-12-11.md") ?: DiaryDate("2026-12-11"),
                    focus = TrainingFocus.CHEST_TRICEPS,
                    mood = "状态很好",
                    exercises = sampleExercises,
                    note = "肩部热身很充分，平板卧推发力稳定。",
                ),
                catalog = sampleCatalog,
            ),
            onChangeVault = {},
            onBack = {},
            onOpenFocusPicker = {},
            onCloseOverlay = {},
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
            onNoteFocusLost = {},
            onToggleMood = {},
            onOpenCustomMoodDialog = {},
            onSaveCustomMoodLabels = {},
            onSetMoodBarEnabled = {},
            onClearNote = {},
            onClearError = {},
        )
    }
}
