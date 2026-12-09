package com.example.fitlog.feature.today

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryDraft
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.components.ErrorBanner
import com.example.fitlog.core.ui.components.LoadingPage
import com.example.fitlog.core.ui.components.PageMaxWidth
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun TodayRoute(
    viewModel: TodayViewModel,
    onOpenCalendar: () -> Unit,
    onOpenCatalog: () -> Unit,
    onChangeVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val savedFileName = uiState.savedFileName
    LaunchedEffect(savedFileName) {
        if (savedFileName != null) {
            snackbarHostState.showSnackbar(
                context.getString(R.string.today_saved_toast, savedFileName),
            )
            viewModel.consumeSavedToast()
        }
    }

    val quickEntryActions = remember(viewModel) {
        QuickEntryActions(
            onTogglePicker = viewModel::toggleQuickPicker,
            onSelectExercise = viewModel::selectQuickExercise,
            onApplyLast = viewModel::applyLastForQuickExercise,
            onSearchQueryChange = viewModel::updateQuickSearch,
            onQuickCreateExercise = viewModel::quickCreateAndSelectExercise,
            onSetBasis = viewModel::setQuickBasis,
            onSelectGroup = viewModel::selectQuickGroup,
            onAddGroup = viewModel::addQuickGroup,
            onRemoveGroup = viewModel::removeQuickGroup,
            onFocusField = viewModel::focusQuickField,
            onDigit = viewModel::inputQuickDigit,
            onDecimal = viewModel::inputQuickDecimal,
            onBackspace = viewModel::backspaceQuick,
            onStep = viewModel::stepQuick,
            onCommit = viewModel::commitQuickEntry,
            onRemoveEditing = viewModel::removeEditingExercise,
            onCollapse = viewModel::closeQuickEntry,
        )
    }

    TodayScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onOpenCalendar = onOpenCalendar,
        onOpenCatalog = onOpenCatalog,
        onChangeVault = onChangeVault,
        onSelectFocus = viewModel::selectFocus,
        onOpenFocusPicker = viewModel::openFocusPicker,
        onAddExercise = viewModel::openQuickEntry,
        onEditExercise = viewModel::openEditQuickEntry,
        onToggleExerciseCompleted = viewModel::toggleExerciseCompleted,
        onNoteInputChange = viewModel::updateNoteInput,
        onAppendNote = viewModel::appendNote,
        onRemoveNote = viewModel::removeNote,
        onFinishToday = viewModel::finishToday,
        onEnterEditMode = viewModel::enterEditMode,
        quickEntryActions = quickEntryActions,
        modifier = modifier,
    )
}

@Composable
internal fun TodayScreen(
    uiState: TodayUiState,
    snackbarHostState: SnackbarHostState,
    onOpenCalendar: () -> Unit,
    onOpenCatalog: () -> Unit,
    onChangeVault: () -> Unit,
    onSelectFocus: (TrainingFocus) -> Unit,
    onOpenFocusPicker: () -> Unit,
    onAddExercise: () -> Unit,
    onEditExercise: (ExerciseEntry) -> Unit,
    onToggleExerciseCompleted: (String) -> Unit,
    onNoteInputChange: (String) -> Unit,
    onAppendNote: () -> Unit,
    onRemoveNote: (Int) -> Unit,
    onFinishToday: () -> Unit,
    onEnterEditMode: () -> Unit,
    quickEntryActions: QuickEntryActions = QuickEntryActions(),
    modifier: Modifier = Modifier,
) {
    val motion = MaterialTheme.motionScheme
    val ambientTargetColor = ambientTintFor(uiState.draft.focus)
    val ambientColor by animateColorAsState(
        targetValue = ambientTargetColor,
        animationSpec = motion.slowEffectsSpec(),
        label = "todayAmbientTint",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FitLogTokens.colors.noteCanvas),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.55f)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.55f to ambientColor.copy(alpha = 0.14f),
                            1.0f to ambientColor.copy(alpha = 0.34f),
                        ),
                    ),
                ),
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        ) { innerPadding ->
            if (uiState.isLoading) {
                LoadingPage(modifier = Modifier.padding(innerPadding))
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TodayTopChrome(
                        date = uiState.draft.date,
                        onOpenCalendar = onOpenCalendar,
                        onOpenCatalog = onOpenCatalog,
                        onChangeVault = onChangeVault,
                        modifier = Modifier
                            .widthIn(max = PageMaxWidth)
                            .fillMaxWidth(),
                    )

                    if (!uiState.errorMessage.isNullOrBlank()) {
                        ErrorBanner(
                            message = uiState.errorMessage,
                            modifier = Modifier
                                .widthIn(max = PageMaxWidth)
                                .fillMaxWidth()
                                .padding(horizontal = pageMargin(), vertical = 6.dp),
                        )
                    }

                    AnimatedContent(
                        targetState = uiState.mode,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        transitionSpec = {
                            (fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it / 16 }) togetherWith
                                (fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { -it / 20 })
                        },
                        label = "todayModeTransition",
                    ) { mode ->
                        when (mode) {
                            TodayMode.FOCUS_PICKER -> FocusPickerContent(
                                selectedFocus = uiState.draft.focus,
                                onSelectFocus = onSelectFocus,
                            )
                            TodayMode.EDITING -> SentenceEditContent(
                                draft = uiState.draft,
                                catalog = uiState.catalog,
                                recentByExerciseId = uiState.recentByExerciseId,
                                quickEntry = uiState.quickEntry,
                                noteInput = uiState.noteInput,
                                isSaving = uiState.isSaving,
                                onOpenFocusPicker = onOpenFocusPicker,
                                onAddExercise = onAddExercise,
                                onEditExercise = onEditExercise,
                                onNoteInputChange = onNoteInputChange,
                                onAppendNote = onAppendNote,
                                onRemoveNote = onRemoveNote,
                                onFinishToday = onFinishToday,
                                quickEntryActions = quickEntryActions,
                            )
                            TodayMode.READING -> QuietReadingContent(
                                draft = uiState.draft,
                                onToggleExerciseCompleted = onToggleExerciseCompleted,
                                onEnterEditMode = onEnterEditMode,
                                onOpenCalendar = onOpenCalendar,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayTopChrome(
    date: DiaryDate,
    onOpenCalendar: () -> Unit,
    onOpenCatalog: () -> Unit,
    onChangeVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val margin = pageMargin()
    val formattedDate = remember(date) { formatLocalizedTodayDate(date) }

    Column(
        modifier = modifier.padding(horizontal = margin, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onOpenCalendar,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.list_alt_24px),
                    contentDescription = stringResource(R.string.today_open_calendar),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            IconButton(
                onClick = onChangeVault,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.folder_open_24px),
                    contentDescription = stringResource(R.string.home_change_vault),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onOpenCatalog,
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    painter = painterResource(R.drawable.settings_24px),
                    contentDescription = stringResource(R.string.today_open_catalog),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text(
            text = formattedDate,
            style = FitLogTokens.type.cardMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun FocusPickerContent(
    selectedFocus: TrainingFocus?,
    onSelectFocus: (TrainingFocus) -> Unit,
) {
    val margin = pageMargin()
    val rows = remember { TrainingFocus.entries.chunked(2) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = PageMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = margin)
                .padding(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = stringResource(R.string.focus_question),
                style = FitLogTokens.type.sentenceScaffold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        pair.forEach { focus ->
                            FocusOptionCard(
                                focus = focus,
                                selected = focus == selectedFocus,
                                onClick = { onSelectFocus(focus) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusOptionCard(
    focus: TrainingFocus,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        FitLogTokens.colors.card
    }
    val border = if (selected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    }

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.largeIncreased,
        color = containerColor,
        border = border,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(focus.titleRes()),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(focus.subtitleRes()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SentenceEditContent(
    draft: DiaryDraft,
    catalog: List<com.example.fitlog.core.model.ExerciseDefinition>,
    recentByExerciseId: Map<ExerciseId, ExerciseEntry>,
    quickEntry: QuickEntryState?,
    noteInput: String,
    isSaving: Boolean,
    onOpenFocusPicker: () -> Unit,
    onAddExercise: () -> Unit,
    onEditExercise: (ExerciseEntry) -> Unit,
    onNoteInputChange: (String) -> Unit,
    onAppendNote: () -> Unit,
    onRemoveNote: (Int) -> Unit,
    onFinishToday: () -> Unit,
    quickEntryActions: QuickEntryActions,
) {
    val margin = pageMargin()
    val focus = draft.focus ?: TrainingFocus.NOTE_ONLY
    val motion = MaterialTheme.motionScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = PageMaxWidth)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = margin)
                .padding(top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.today_sentence_prefix),
                    style = FitLogTokens.type.sentenceScaffold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                InlineSlotPill(
                    text = "${stringResource(focus.titleRes())} ⌄",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onOpenFocusPicker,
                )

                if (focus.supportsExercises()) {
                    Text(
                        text = stringResource(R.string.today_sentence_planned),
                        style = FitLogTokens.type.sentenceScaffold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    draft.exercises.forEachIndexed { index, entry ->
                        if (index > 0) {
                            Text(
                                text = "、",
                                style = FitLogTokens.type.sentenceScaffold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val isBeingEdited = quickEntry?.editingLocalId == entry.localId
                        val summary = if (isBeingEdited) {
                            quickEntry.previewSummary()
                        } else {
                            DiaryMarkdownFormatter.formatExerciseSummary(entry)
                        }
                        val displayName = if (isBeingEdited) {
                            quickEntry.selectedExercise.canonicalName
                        } else {
                            entry.canonicalName
                        }
                        ExerciseLogPill(
                            name = displayName,
                            stat = summary,
                            highlighted = isBeingEdited,
                            completed = false,
                            onClick = { onEditExercise(entry) },
                        )
                    }

                    if (quickEntry != null && !quickEntry.isEditingExisting) {
                        if (draft.exercises.isNotEmpty()) {
                            Text(
                                text = "、",
                                style = FitLogTokens.type.sentenceScaffold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ExerciseLogPill(
                            name = quickEntry.selectedExercise.canonicalName,
                            stat = quickEntry.previewSummary(),
                            highlighted = true,
                            completed = false,
                            onClick = {},
                        )
                    } else if (quickEntry == null) {
                        InlineSlotPill(
                            text = stringResource(R.string.today_sentence_add_exercise),
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            border = BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            ),
                            onClick = onAddExercise,
                        )
                    }
                    if (draft.exercises.isNotEmpty() || (quickEntry != null && !quickEntry.isEditingExisting)) {
                        Text(
                            text = "。",
                            style = FitLogTokens.type.sentenceScaffold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.today_sentence_note_prompt),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                draft.notes.forEachIndexed { index, note ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_note),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = { onRemoveNote(index) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.close_24px),
                                contentDescription = stringResource(R.string.exercise_remove),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        if (noteInput.isEmpty()) {
                            Text(
                                text = stringResource(R.string.today_sentence_note_prompt),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            )
                        }
                        BasicTextField(
                            value = noteInput,
                            onValueChange = onNoteInputChange,
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onAppendNote() }),
                            singleLine = true,
                        )
                    }
                    AnimatedVisibility(visible = noteInput.isNotBlank()) {
                        IconButton(
                            onClick = onAppendNote,
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.add_24px),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        AnimatedContent(
            targetState = quickEntry != null,
            modifier = Modifier.fillMaxWidth(),
            transitionSpec = {
                (fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it / 2 }) togetherWith
                    (fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { it / 2 })
            },
            label = "todayBottomDrawer",
        ) { showingKeypad ->
            if (showingKeypad && quickEntry != null) {
                ExerciseQuickKeyboard(
                    state = quickEntry,
                    catalog = catalog,
                    recentByExerciseId = recentByExerciseId,
                    actions = quickEntryActions,
                )
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = PageMaxWidth)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = margin)
                        .padding(top = 8.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.today_sentence_done_hint),
                        style = FitLogTokens.type.cardMeta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onFinishToday,
                        enabled = !isSaving,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.today_sentence_done_button),
                            style = MaterialTheme.typography.labelLargeEmphasized,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuietReadingContent(
    draft: DiaryDraft,
    onToggleExerciseCompleted: (String) -> Unit,
    onEnterEditMode: () -> Unit,
    onOpenCalendar: () -> Unit,
) {
    val margin = pageMargin()
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val triggerThresholdPx = with(density) { 88.dp.toPx() }
    val maxPullPx = with(density) { 128.dp.toPx() }
    val pullOffset = remember { Animatable(0f) }
    val currentOpenCalendar by rememberUpdatedState(onOpenCalendar)

    val focus = draft.focus ?: TrainingFocus.NOTE_ONLY
    val totalSets = remember(draft.exercises) {
        draft.exercises.sumOf { entry -> entry.groups.sumOf { it.sets } }
    }
    val completedCount = remember(draft.exercises) {
        draft.exercises.count { it.completed }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(scrollState) {
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        if (scrollState.value == 0 && (dragAmount > 0f || pullOffset.value > 0f)) {
                            val next = (pullOffset.value + dragAmount * 0.55f).coerceIn(0f, maxPullPx)
                            scope.launch { pullOffset.snapTo(next) }
                        }
                    },
                    onDragEnd = {
                        val shouldOpen = pullOffset.value >= triggerThresholdPx
                        scope.launch {
                            pullOffset.animateTo(0f)
                        }
                        if (shouldOpen) {
                            currentOpenCalendar()
                        }
                    },
                    onDragCancel = {
                        scope.launch { pullOffset.animateTo(0f) }
                    },
                )
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        if (pullOffset.value > 8f) {
            val ready = pullOffset.value >= triggerThresholdPx
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
                    .offset { IntOffset(0, (pullOffset.value * 0.35f).roundToInt()) },
                shape = CircleShape,
                color = if (ready) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            ) {
                Text(
                    text = "↓ ${stringResource(R.string.today_pull_before)}",
                    style = FitLogTokens.type.cardMeta,
                    color = if (ready) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .widthIn(max = PageMaxWidth)
                .fillMaxSize()
                .offset { IntOffset(0, (pullOffset.value * 0.45f).roundToInt()) }
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(horizontal = margin)
                .padding(top = 28.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.today_sentence_prefix),
                    style = FitLogTokens.type.sentenceScaffold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(focus.titleRes()),
                    style = FitLogTokens.type.sentenceSlot,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                if (draft.exercises.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.today_sentence_planned),
                        style = FitLogTokens.type.sentenceScaffold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    draft.exercises.forEachIndexed { index, entry ->
                        if (index > 0) {
                            Text(
                                text = "、",
                                style = FitLogTokens.type.sentenceScaffold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        ExerciseLogPill(
                            name = entry.canonicalName,
                            stat = DiaryMarkdownFormatter.formatExerciseSummary(entry),
                            highlighted = false,
                            completed = entry.completed,
                            onClick = { onToggleExerciseCompleted(entry.localId) },
                        )
                    }
                    Text(
                        text = "。",
                        style = FitLogTokens.type.sentenceScaffold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (draft.notes.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    draft.notes.forEach { note ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_note),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .size(16.dp),
                            )
                            Text(
                                text = note,
                                style = FitLogTokens.type.noteBody,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            val metaLine = when {
                draft.exercises.isNotEmpty() -> stringResource(
                    R.string.today_meta_summary,
                    draft.exercises.size,
                    totalSets,
                    completedCount,
                )
                draft.notes.isNotEmpty() -> stringResource(
                    R.string.today_meta_notes_only,
                    draft.notes.size,
                )
                else -> null
            }
            if (metaLine != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = metaLine,
                    style = FitLogTokens.type.cardMeta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        FloatingActionButton(
            onClick = onEnterEditMode,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 3.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.add_24px),
                contentDescription = stringResource(R.string.today_edit_action),
            )
        }
    }
}

@Composable
private fun InlineSlotPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    border: BorderStroke? = null,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = border,
    ) {
        Text(
            text = text,
            style = FitLogTokens.type.sentenceSlot,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun ExerciseLogPill(
    name: String,
    stat: String,
    highlighted: Boolean,
    completed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = when {
        highlighted -> MaterialTheme.colorScheme.primaryContainer
        completed -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val nameColor = when {
        highlighted -> MaterialTheme.colorScheme.onPrimaryContainer
        completed -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val statColor = when {
        completed -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.primary
    }
    val border = if (highlighted) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
        null
    }

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        border = border,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (completed) {
                Icon(
                    painter = painterResource(R.drawable.check_24px),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = name,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = nameColor,
                textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None,
            )
            if (stat.isNotBlank()) {
                Text(
                    text = stat,
                    style = FitLogTokens.type.noteCode,
                    color = statColor,
                    textDecoration = if (completed) TextDecoration.LineThrough else TextDecoration.None,
                )
            }
        }
    }
}

@Composable
private fun ambientTintFor(focus: TrainingFocus?): Color {
    val scheme = MaterialTheme.colorScheme
    return when (focus) {
        TrainingFocus.CHEST_TRICEPS, TrainingFocus.FULL_BODY -> scheme.primaryContainer
        TrainingFocus.BACK_BICEPS, TrainingFocus.LEGS_SHOULDERS -> scheme.secondaryContainer
        TrainingFocus.CARDIO, TrainingFocus.REST, TrainingFocus.NOTE_ONLY -> scheme.tertiaryContainer
        null -> scheme.primaryContainer
    }
}

private fun formatLocalizedTodayDate(date: DiaryDate): String {
    val localDate = runCatching { LocalDate.parse(date.iso) }.getOrElse { return date.iso }
    val locale = Locale.getDefault()
    val pattern = if (locale.language == Locale.CHINESE.language) {
        "M月d日 · EEEE"
    } else {
        "MMM d · EEEE"
    }
    return DateTimeFormatter.ofPattern(pattern, locale).format(localDate)
}

@Preview(showBackground = true)
@Composable
private fun TodayFocusPickerPreview() {
    FitLogTheme(dynamicColor = false) {
        TodayScreen(
            uiState = TodayUiState(
                draft = DiaryDraft(date = DiaryDate("2026-04-12")),
                mode = TodayMode.FOCUS_PICKER,
                isLoading = false,
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onOpenCalendar = {},
            onOpenCatalog = {},
            onChangeVault = {},
            onSelectFocus = {},
            onOpenFocusPicker = {},
            onAddExercise = {},
            onEditExercise = {},
            onToggleExerciseCompleted = {},
            onNoteInputChange = {},
            onAppendNote = {},
            onRemoveNote = {},
            onFinishToday = {},
            onEnterEditMode = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TodayEditModePreview() {
    FitLogTheme(dynamicColor = false) {
        TodayScreen(
            uiState = TodayUiState(
                draft = DiaryDraft(
                    date = DiaryDate("2026-04-12"),
                    focus = TrainingFocus.CHEST_TRICEPS,
                    exercises = listOf(
                        ExerciseEntry(
                            localId = "1",
                            exerciseId = ExerciseId("dumbbell_flat_bench_press"),
                            canonicalName = "哑铃平板卧推",
                            groups = listOf(
                                SetGroup(
                                    load = Load.Weighted(22.5, WeightUnit.KG, WeightBasis.PER_SIDE),
                                    sets = 4,
                                    reps = RepsSpec.Uniform(8),
                                ),
                            ),
                        ),
                    ),
                    notes = listOf("肩部状态不错，下放控制稳一点"),
                ),
                mode = TodayMode.EDITING,
                isLoading = false,
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onOpenCalendar = {},
            onOpenCatalog = {},
            onChangeVault = {},
            onSelectFocus = {},
            onOpenFocusPicker = {},
            onAddExercise = {},
            onEditExercise = {},
            onToggleExerciseCompleted = {},
            onNoteInputChange = {},
            onAppendNote = {},
            onRemoveNote = {},
            onFinishToday = {},
            onEnterEditMode = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TodayReadingModePreview() {
    FitLogTheme(dynamicColor = false) {
        TodayScreen(
            uiState = TodayUiState(
                draft = DiaryDraft(
                    date = DiaryDate("2026-04-12"),
                    focus = TrainingFocus.BACK_BICEPS,
                    exercises = listOf(
                        ExerciseEntry(
                            localId = "1",
                            exerciseId = ExerciseId("bodyweight_pull_up"),
                            canonicalName = "自重引体向上",
                            groups = listOf(
                                SetGroup(Load.Bodyweight, 4, RepsSpec.Uniform(6)),
                                SetGroup(Load.Bodyweight, 2, RepsSpec.Uniform(5)),
                            ),
                            completed = true,
                        ),
                        ExerciseEntry(
                            localId = "2",
                            exerciseId = ExerciseId("lat_pulldown"),
                            canonicalName = "高位下拉",
                            groups = listOf(
                                SetGroup(
                                    Load.Weighted(55.0, WeightUnit.KG, WeightBasis.TOTAL),
                                    4,
                                    RepsSpec.Uniform(12),
                                ),
                            ),
                            completed = false,
                        ),
                    ),
                    notes = listOf("背阔肌发力感比上周清晰"),
                ),
                mode = TodayMode.READING,
                isLoading = false,
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onOpenCalendar = {},
            onOpenCatalog = {},
            onChangeVault = {},
            onSelectFocus = {},
            onOpenFocusPicker = {},
            onAddExercise = {},
            onEditExercise = {},
            onToggleExerciseCompleted = {},
            onNoteInputChange = {},
            onAppendNote = {},
            onRemoveNote = {},
            onFinishToday = {},
            onEnterEditMode = {},
        )
    }
}
