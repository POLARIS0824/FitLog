package com.example.fitlog.feature.today.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scrim
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.ui.theme.fitLogSurfaceBorder
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val MaxSuggestedExercises = 5
private val MenuGapAboveTrigger = 4.dp
private val MenuWidth = 240.dp
private val MenuMaxHeight = 340.dp

internal sealed interface PickerTarget {
    data class Suggestion(val index: Int) : PickerTarget
    data object Custom : PickerTarget
}

private sealed interface PillGestureState {
    data object Idle : PillGestureState
    data class Pressed(val wasOpen: Boolean) : PillGestureState
    data class Sliding(val hovered: PickerTarget? = null) : PillGestureState
}

internal class ExercisePickerOverlayController {
    var rootCoords: LayoutCoordinates? = null
    var triggerBounds by mutableStateOf(Rect.Zero)
    var hoveredTarget by mutableStateOf<PickerTarget?>(null)
    val optionBounds: HashMap<PickerTarget, Rect> = HashMap()

    fun boundsInRoot(coords: LayoutCoordinates): Rect {
        val root = rootCoords
        return if (root != null && root.isAttached && coords.isAttached) {
            root.localBoundingBoxOf(coords, clipBounds = false)
        } else {
            Rect.Zero
        }
    }
}

internal val LocalExercisePickerOverlay =
    staticCompositionLocalOf<ExercisePickerOverlayController?> { null }

@Composable
internal fun ExercisePickerPill(
    activeExercise: ExerciseEntry,
    isPickerOpen: Boolean,
    suggestedExercises: List<ExerciseDefinition>,
    onSetPickerOpen: (Boolean) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onOpenCustomExerciseDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val overlay = LocalExercisePickerOverlay.current
    val displayedSuggestions = remember(suggestedExercises) {
        suggestedExercises.take(MaxSuggestedExercises)
    }
    var gestureState by remember { mutableStateOf<PillGestureState>(PillGestureState.Idle) }

    val latestPickerOpen by rememberUpdatedState(isPickerOpen)
    val latestSuggested by rememberUpdatedState(displayedSuggestions)
    val latestOnSetPickerOpen by rememberUpdatedState(onSetPickerOpen)
    val latestOnSelectExercise by rememberUpdatedState(onSelectExercise)
    val latestOnOpenCustomDialog by rememberUpdatedState(onOpenCustomExerciseDialog)

    SideEffect {
        if (!isPickerOpen) {
            overlay?.optionBounds?.clear()
        }
    }

    ExercisePickerTrigger(
        canonicalName = activeExercise.canonicalName,
        isHighlighted = false,
        pickerActionDescription = stringResource(R.string.exercise_picker_cd),
        onTogglePicker = {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            latestOnSetPickerOpen(!latestPickerOpen)
        },
        modifier = modifier
            .onPlaced { coords ->
                overlay?.triggerBounds = overlay.boundsInRoot(coords)
            }
            .exercisePickerPressSlide(
                overlay = overlay,
                haptic = haptic,
                getIsPickerOpen = { latestPickerOpen },
                getSuggested = { latestSuggested },
                getGestureState = { gestureState },
                setGestureState = { state ->
                    gestureState = state
                    overlay?.hoveredTarget = (state as? PillGestureState.Sliding)?.hovered
                },
                onSetPickerOpen = { latestOnSetPickerOpen(it) },
                onSelectExercise = { latestOnSelectExercise(it) },
                onOpenCustomDialog = { latestOnOpenCustomDialog() },
            ),
    )
}

@Composable
internal fun ExercisePickerOverlayHost(
    controller: ExercisePickerOverlayController,
    activeExercise: ExerciseEntry?,
    isPickerOpen: Boolean,
    suggestedExercises: List<ExerciseDefinition>,
    onSetPickerOpen: (Boolean) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onOpenCustomExerciseDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val displayedSuggestions = remember(suggestedExercises) {
        suggestedExercises.take(MaxSuggestedExercises)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = isPickerOpen && activeExercise != null,
            enter = fadeIn(motion.fastEffectsSpec()),
            exit = fadeOut(motion.fastEffectsSpec()),
        ) {
            Scrim(
                contentDescription = stringResource(R.string.common_close),
                onClick = { onSetPickerOpen(false) },
                color = FitLogTokens.scrim,
            )
        }

        val triggerBounds = controller.triggerBounds
        AnimatedVisibility(
            visible = isPickerOpen && activeExercise != null && triggerBounds != Rect.Zero,
            enter = fadeIn(motion.fastEffectsSpec()) + scaleIn(
                animationSpec = motion.fastSpatialSpec(),
                initialScale = 0.92f,
                transformOrigin = TransformOrigin(0.15f, 1f),
            ),
            exit = fadeOut(motion.fastEffectsSpec()) + scaleOut(
                animationSpec = motion.fastEffectsSpec(),
                targetScale = 0.95f,
                transformOrigin = TransformOrigin(0.15f, 1f),
            ),
            modifier = Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val gapPx = MenuGapAboveTrigger.roundToPx()
                val horizontalMarginPx = 12.dp.roundToPx()
                val maxX = (constraints.maxWidth - placeable.width - horizontalMarginPx)
                    .coerceAtLeast(horizontalMarginPx)
                val x = triggerBounds.left.roundToInt().coerceIn(horizontalMarginPx, maxX)
                val y = (triggerBounds.top.roundToInt() - placeable.height - gapPx).coerceAtLeast(0)
                layout(constraints.maxWidth, constraints.maxHeight) {
                    placeable.placeRelative(x, y)
                }
            },
        ) {
            if (activeExercise != null) {
                ExercisePickerMenu(
                    suggestedExercises = displayedSuggestions,
                    activeExerciseId = activeExercise.exerciseId.value,
                    hoveredTarget = controller.hoveredTarget,
                    onOptionBoundsChanged = { target, coords ->
                        controller.optionBounds[target] = controller.boundsInRoot(coords)
                    },
                    onSelectExercise = { def ->
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                        onSelectExercise(def)
                        onSetPickerOpen(false)
                    },
                    onOpenCustomExerciseDialog = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSetPickerOpen(false)
                        onOpenCustomExerciseDialog()
                    },
                )
            }
        }

        AnimatedVisibility(
            visible = isPickerOpen && activeExercise != null && triggerBounds != Rect.Zero,
            enter = fadeIn(motion.fastEffectsSpec()),
            exit = fadeOut(motion.fastEffectsSpec()),
        ) {
            if (activeExercise != null) {
                val widthDp = with(density) { triggerBounds.width.toDp() }
                val heightDp = with(density) { triggerBounds.height.toDp() }
                ExercisePickerTrigger(
                    canonicalName = activeExercise.canonicalName,
                    isHighlighted = true,
                    pickerActionDescription = stringResource(R.string.exercise_picker_cd),
                    onTogglePicker = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSetPickerOpen(false)
                    },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onSetPickerOpen(false)
                    },
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = triggerBounds.left.roundToInt(),
                                y = triggerBounds.top.roundToInt(),
                            )
                        }
                        .size(width = widthDp, height = heightDp),
                )
            }
        }
    }
}

private fun Modifier.exercisePickerPressSlide(
    overlay: ExercisePickerOverlayController?,
    haptic: HapticFeedback,
    getIsPickerOpen: () -> Boolean,
    getSuggested: () -> List<ExerciseDefinition>,
    getGestureState: () -> PillGestureState,
    setGestureState: (PillGestureState) -> Unit,
    onSetPickerOpen: (Boolean) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onOpenCustomDialog: () -> Unit,
): Modifier = pointerInput(overlay) {
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val wasOpen = getIsPickerOpen()
        val downPos = down.position
        setGestureState(PillGestureState.Pressed(wasOpen = wasOpen))
        if (!wasOpen) {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onSetPickerOpen(true)
        }

        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id }
                    ?: event.changes.firstOrNull()
                    ?: break

                if (!change.pressed) {
                    when (val finalState = getGestureState()) {
                        is PillGestureState.Sliding -> when (val target = finalState.hovered) {
                            is PickerTarget.Suggestion -> {
                                val def = getSuggested().getOrNull(target.index)
                                if (def != null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onSelectExercise(def)
                                }
                                onSetPickerOpen(false)
                            }
                            PickerTarget.Custom -> {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSetPickerOpen(false)
                                onOpenCustomDialog()
                            }
                            null -> onSetPickerOpen(false)
                        }
                        is PillGestureState.Pressed -> {
                            if (finalState.wasOpen) {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onSetPickerOpen(false)
                            }
                        }
                        PillGestureState.Idle -> Unit
                    }
                    change.consume()
                    break
                }

                val distance = hypot(
                    (change.position.x - downPos.x).toDouble(),
                    (change.position.y - downPos.y).toDouble(),
                ).toFloat()
                if (getGestureState() is PillGestureState.Pressed && distance > touchSlop) {
                    setGestureState(PillGestureState.Sliding(hovered = null))
                }

                val slidingState = getGestureState() as? PillGestureState.Sliding
                if (slidingState != null && overlay != null) {
                    change.consume()
                    val pointerInRoot = Offset(
                        x = overlay.triggerBounds.left + change.position.x,
                        y = overlay.triggerBounds.top + change.position.y,
                    )
                    val hit = overlay.optionBounds.entries.firstOrNull { (_, rect) ->
                        rect.contains(pointerInRoot)
                    }?.key
                    if (hit != slidingState.hovered) {
                        if (hit != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                        setGestureState(PillGestureState.Sliding(hovered = hit))
                    }
                }
            }
        } finally {
            setGestureState(PillGestureState.Idle)
        }
    }
}

@Composable
private fun ExercisePickerTrigger(
    canonicalName: String,
    isHighlighted: Boolean,
    pickerActionDescription: String,
    onTogglePicker: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = FitLogTokens.colors
    val motion = MaterialTheme.motionScheme

    val triggerBg by animateColorAsState(
        targetValue = if (isHighlighted) colors.surface else colors.keyMuted,
        animationSpec = motion.fastEffectsSpec(),
        label = "exercise_pill_bg",
    )

    Box(
        modifier = modifier
            .height(KeyboardHeaderControlHeight)
            .widthIn(max = 180.dp)
            .then(
                if (isHighlighted) {
                    Modifier.fitLogShadow(FitLogShadow.TactileKey, CircleShape)
                } else {
                    Modifier
                },
            )
            .clip(CircleShape)
            .background(triggerBg)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.DropdownList, onClick = onClick)
                } else {
                    Modifier.semantics(mergeDescendants = true) {
                        role = Role.DropdownList
                        onClick(label = pickerActionDescription) {
                            onTogglePicker()
                            true
                        }
                    }
                },
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = canonicalName,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ExercisePickerMenu(
    suggestedExercises: List<ExerciseDefinition>,
    activeExerciseId: String,
    hoveredTarget: PickerTarget?,
    onOptionBoundsChanged: (PickerTarget, LayoutCoordinates) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onOpenCustomExerciseDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val menuShape = MaterialTheme.shapes.large
    val itemShape = MaterialTheme.shapes.medium

    Surface(
        shape = menuShape,
        color = colors.surface,
        border = fitLogSurfaceBorder(),
        shadowElevation = 0.dp,
        modifier = modifier
            .width(MenuWidth)
            .fitLogShadow(level = FitLogShadow.Popover, shape = menuShape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = MenuMaxHeight)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
        ) {
            suggestedExercises.forEachIndexed { index, definition ->
                val target = PickerTarget.Suggestion(index)
                val isCurrent = definition.id.value == activeExerciseId
                val isHovered = hoveredTarget == target

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .heightIn(min = 40.dp)
                        .clip(itemShape)
                        .background(if (isHovered) colors.stone else Color.Transparent)
                        .semantics {
                            role = Role.RadioButton
                            selected = isCurrent
                        }
                        .clickable { onSelectExercise(definition) }
                        .onPlaced { coords -> onOptionBoundsChanged(target, coords) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = definition.canonicalName,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (isCurrent) {
                        Icon(
                            painter = painterResource(R.drawable.check_24px),
                            contentDescription = null,
                            tint = scheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            FitLogDivider(modifier = Modifier.padding(vertical = 4.dp))

            val isCustomHovered = hoveredTarget == PickerTarget.Custom
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .heightIn(min = 40.dp)
                    .clip(itemShape)
                    .background(if (isCustomHovered) colors.stone else Color.Transparent)
                    .clickable(onClick = onOpenCustomExerciseDialog)
                    .onPlaced { coords -> onOptionBoundsChanged(PickerTarget.Custom, coords) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.add_24px),
                    contentDescription = null,
                    tint = scheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = stringResource(R.string.today_add_exercise),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = scheme.onPrimaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun sampleSuggestedExercises(): List<ExerciseDefinition> = listOf(
    ExerciseDefinition(
        id = ExerciseId("flat_bench_press"),
        canonicalName = "平板杠铃卧推",
        defaultBasis = WeightBasis.TOTAL,
    ),
    ExerciseDefinition(
        id = ExerciseId("incline_dumbbell_press"),
        canonicalName = "上斜哑铃卧推",
        defaultBasis = WeightBasis.PER_SIDE,
    ),
    ExerciseDefinition(
        id = ExerciseId("cable_pushdown"),
        canonicalName = "绳索下压",
        defaultBasis = WeightBasis.TOTAL,
    ),
    ExerciseDefinition(
        id = ExerciseId("seated_cable_row"),
        canonicalName = "坐姿器械划船（宽握）",
        defaultBasis = WeightBasis.TOTAL,
    ),
    ExerciseDefinition(
        id = ExerciseId("parallel_bar_dip"),
        canonicalName = "双杠臂屈伸",
        defaultBasis = WeightBasis.BODYWEIGHT,
    ),
)

@Preview(name = "动作选择胶囊", showBackground = true)
@Composable
private fun ExercisePickerPillPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.dock) {
            ExercisePickerPill(
                activeExercise = ExerciseEntry(
                    localId = "ex-1",
                    exerciseId = ExerciseId("cable_pushdown"),
                    canonicalName = "绳索下压",
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(25.0, basis = WeightBasis.TOTAL),
                            sets = 2,
                            reps = RepsSpec.Uniform(6),
                        ),
                    ),
                ),
                isPickerOpen = false,
                suggestedExercises = sampleSuggestedExercises(),
                onSetPickerOpen = {},
                onSelectExercise = {},
                onOpenCustomExerciseDialog = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "动作选择菜单", showBackground = true)
@Composable
private fun ExercisePickerMenuPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            Box(modifier = Modifier.padding(24.dp)) {
                ExercisePickerMenu(
                    suggestedExercises = sampleSuggestedExercises(),
                    activeExerciseId = "cable_pushdown",
                    hoveredTarget = PickerTarget.Suggestion(1),
                    onOptionBoundsChanged = { _, _ -> },
                    onSelectExercise = {},
                    onOpenCustomExerciseDialog = {},
                )
            }
        }
    }
}

@Preview(name = "动作选择展开态", showBackground = true, widthDp = 390, heightDp = 640)
@Composable
private fun ExercisePickerExpandedPreview() {
    val activeExercise = ExerciseEntry(
        localId = "ex-1",
        exerciseId = ExerciseId("cable_pushdown"),
        canonicalName = "绳索下压",
        groups = listOf(
            SetGroup(
                load = Load.Weighted(25.0, basis = WeightBasis.TOTAL),
                sets = 2,
                reps = RepsSpec.Uniform(6),
            ),
        ),
    )
    val controller = remember { ExercisePickerOverlayController() }
    val suggestions = sampleSuggestedExercises()
    FitLogTheme {
        CompositionLocalProvider(LocalExercisePickerOverlay provides controller) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FitLogTokens.colors.paperBg)
                    .onPlaced { controller.rootCoords = it },
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(FitLogTokens.colors.dock)
                        .padding(14.dp),
                ) {
                    ExercisePickerPill(
                        activeExercise = activeExercise,
                        isPickerOpen = true,
                        suggestedExercises = suggestions,
                        onSetPickerOpen = {},
                        onSelectExercise = {},
                        onOpenCustomExerciseDialog = {},
                    )
                }
                ExercisePickerOverlayHost(
                    controller = controller,
                    activeExercise = activeExercise,
                    isPickerOpen = true,
                    suggestedExercises = suggestions,
                    onSetPickerOpen = {},
                    onSelectExercise = {},
                    onOpenCustomExerciseDialog = {},
                )
            }
        }
    }
}
