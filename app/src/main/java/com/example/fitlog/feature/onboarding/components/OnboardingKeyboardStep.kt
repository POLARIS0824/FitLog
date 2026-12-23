package com.example.fitlog.feature.onboarding.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.ui.theme.fitLogSurfaceBorder
import com.example.fitlog.feature.onboarding.KeyboardTourStep
import com.example.fitlog.feature.onboarding.OnboardingSandboxState
import com.example.fitlog.feature.today.api.EntryField
import com.example.fitlog.feature.today.api.ExerciseDatabaseCard
import com.example.fitlog.feature.today.api.QuickKeyboard
import com.example.fitlog.feature.today.api.QuickKeyboardSpotlightModifiers
import kotlin.math.roundToInt

internal enum class SpotlightAnchor {
    ExerciseCard,
    CoachmarkPill,
    ExercisePicker,
    LoadMode,
    ParameterTiles,
    AddGroup,
    DigitTopLeft,
    DigitBottomRight,
    StepPlus,
    StepMinus,
    FinishKey,
}

@Stable
internal class OnboardingSpotlightState {
    private var rootCoords: LayoutCoordinates? = null
    private var viewportCoords: LayoutCoordinates? = null
    var scrollOffset by mutableIntStateOf(0)
    var layoutVersion by mutableIntStateOf(0)
        private set
    private val anchorCoords = HashMap<SpotlightAnchor, LayoutCoordinates>()
    private val lastRects = HashMap<SpotlightAnchor, Rect>()
    private var lastViewportRect: Rect? = null

    fun updateRoot(coords: LayoutCoordinates) {
        if (!coords.isAttached) return
        rootCoords = coords
        syncCachedRects()
    }

    fun updateViewport(coords: LayoutCoordinates) {
        if (!coords.isAttached) return
        viewportCoords = coords
        val root = rootCoords?.takeIf { it.isAttached } ?: return
        val rect = root.localBoundingBoxOf(coords, clipBounds = false)
        if (lastViewportRect != rect) {
            lastViewportRect = rect
            layoutVersion += 1
        }
    }

    fun record(anchor: SpotlightAnchor, coords: LayoutCoordinates) {
        if (!coords.isAttached) return
        anchorCoords[anchor] = coords
        val root = rootCoords?.takeIf { it.isAttached } ?: return
        val rect = root.localBoundingBoxOf(coords, clipBounds = false)
        if (lastRects[anchor] != rect) {
            lastRects[anchor] = rect
            layoutVersion += 1
        }
    }

    private fun syncCachedRects() {
        val root = rootCoords?.takeIf { it.isAttached } ?: return
        var changed = false
        viewportCoords?.takeIf { it.isAttached }?.let { vp ->
            val rect = root.localBoundingBoxOf(vp, clipBounds = false)
            if (lastViewportRect != rect) {
                lastViewportRect = rect
                changed = true
            }
        }
        anchorCoords.forEach { (anchor, coords) ->
            if (coords.isAttached) {
                val rect = root.localBoundingBoxOf(coords, clipBounds = false)
                if (lastRects[anchor] != rect) {
                    lastRects[anchor] = rect
                    changed = true
                }
            }
        }
        if (changed) {
            layoutVersion += 1
        }
    }

    fun rectOf(anchor: SpotlightAnchor): Rect? {
        val root = rootCoords?.takeIf { it.isAttached } ?: return null
        val target = anchorCoords[anchor]?.takeIf { it.isAttached } ?: return null
        return root.localBoundingBoxOf(target, clipBounds = false)
    }

    fun viewportRect(): Rect? {
        val root = rootCoords?.takeIf { it.isAttached } ?: return null
        val viewport = viewportCoords?.takeIf { it.isAttached } ?: return null
        return root.localBoundingBoxOf(viewport, clipBounds = false)
    }
}

@Composable
internal fun OnboardingKeyboardStep(
    sandbox: OnboardingSandboxState,
    tourStep: KeyboardTourStep,
    isTourActive: Boolean,
    spotlightState: OnboardingSpotlightState,
    onAdvanceTour: () -> Unit,
    onDismissTour: () -> Unit,
    onRestartTour: () -> Unit,
    onSelectExercise: (String) -> Unit,
    onSelectGroup: (String, Int) -> Unit,
    onRemoveGroup: (String, Int) -> Unit,
    onSetExercisePickerOpen: (Boolean) -> Unit,
    onSwitchExercise: (ExerciseDefinition) -> Unit,
    onSelectLoadMode: (WeightMode) -> Unit,
    onFocusField: (EntryField) -> Unit,
    onAddSetGroup: () -> Unit,
    onInputDigit: (Char) -> Unit,
    onInputDecimal: () -> Unit,
    onBackspace: () -> Unit,
    onClearField: () -> Unit,
    onStepField: (Int) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    scrollState: ScrollState = rememberScrollState(),
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current

    spotlightState.scrollOffset = scrollState.value

    LaunchedEffect(tourStep, isTourActive, sandbox.activeExercise.groups.size) {
        if (!isTourActive) return@LaunchedEffect
        val viewport = spotlightState.viewportRect() ?: return@LaunchedEffect
        val spots = resolveTargetSpotlights(tourStep, spotlightState)
        if (spots.isEmpty()) return@LaunchedEffect
        val marginPx = with(density) { 12.dp.toPx() }
        val minTop = spots.minOf { it.rect.top }
        val maxBottom = spots.maxOf { it.rect.bottom }
        val delta = when {
            maxBottom + marginPx > viewport.bottom -> maxBottom + marginPx - viewport.bottom
            minTop - marginPx < viewport.top -> minTop - marginPx - viewport.top
            else -> 0f
        }
        if (delta != 0f) {
            val target = (scrollState.value + delta.roundToInt()).coerceIn(0, scrollState.maxValue)
            if (target != scrollState.value) {
                scrollState.animateScrollTo(target)
            }
        }
    }

    val spotlightModifiers = remember(spotlightState) {
        QuickKeyboardSpotlightModifiers(
            exercisePicker = Modifier.onGloballyPositioned { spotlightState.record(SpotlightAnchor.ExercisePicker, it) },
            loadMode = Modifier.onGloballyPositioned { spotlightState.record(SpotlightAnchor.LoadMode, it) },
            parameterTiles = Modifier.onGloballyPositioned { spotlightState.record(SpotlightAnchor.ParameterTiles, it) },
            addGroup = Modifier.onGloballyPositioned { spotlightState.record(SpotlightAnchor.AddGroup, it) },
            digitTopLeft = Modifier.onGloballyPositioned { spotlightState.record(SpotlightAnchor.DigitTopLeft, it) },
            digitBottomRight = Modifier.onGloballyPositioned { spotlightState.record(SpotlightAnchor.DigitBottomRight, it) },
            stepPlus = Modifier.onGloballyPositioned { spotlightState.record(SpotlightAnchor.StepPlus, it) },
            stepMinus = Modifier.onGloballyPositioned { spotlightState.record(SpotlightAnchor.StepMinus, it) },
            finishKey = Modifier.onGloballyPositioned { spotlightState.record(SpotlightAnchor.FinishKey, it) },
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.onboarding_keyboard_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .semantics { heading() },
        )

        Spacer(modifier = Modifier.height(10.dp))

        ExerciseDatabaseCard(
            exercises = sandbox.exercises,
            activeExerciseId = sandbox.activeExercise.localId,
            activeGroupIndex = sandbox.safeActiveGroupIndex,
            onSelectExercise = onSelectExercise,
            onSelectGroup = onSelectGroup,
            onRemoveGroup = onRemoveGroup,
            onDeleteExercise = {},
            onAddExercise = {},
            swipeEnabled = false,
            showAddRow = false,
            modifier = Modifier.onGloballyPositioned { spotlightState.record(SpotlightAnchor.ExerciseCard, it) },
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (isTourActive) {
            KeyboardCoachmarkBar(
                tourStep = tourStep,
                onNext = onAdvanceTour,
                onSkip = onDismissTour,
                modifier = Modifier.onGloballyPositioned { spotlightState.record(SpotlightAnchor.CoachmarkPill, it) },
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.onboarding_keyboard_free_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.onboarding_keyboard_replay_tour),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onPrimaryContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onRestartTour)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        QuickKeyboard(
            activeExercise = sandbox.activeExercise,
            activeGroup = sandbox.activeGroup,
            activeLoadMode = sandbox.activeLoadMode,
            activeField = sandbox.activeField,
            fieldInputBuffer = sandbox.fieldInputBuffer,
            isExercisePickerOpen = sandbox.isExercisePickerOpen,
            suggestedExercises = sandbox.suggestedExercises,
            onSetExercisePickerOpen = onSetExercisePickerOpen,
            onSelectExercise = onSwitchExercise,
            onSelectOtherExercises = { onSetExercisePickerOpen(false) },
            onSelectLoadMode = onSelectLoadMode,
            onFocusField = onFocusField,
            onAddSetGroup = onAddSetGroup,
            onInputDigit = onInputDigit,
            onInputDecimal = onInputDecimal,
            onBackspace = onBackspace,
            onClearField = onClearField,
            onStepField = onStepField,
            onFinish = onFinish,
            onDismiss = onFinish,
            embedded = true,
            spotlightModifiers = spotlightModifiers,
        )
    }
}

@Composable
internal fun OnboardingKeyboardSpotlightOverlay(
    tourStep: KeyboardTourStep,
    spotlightState: OnboardingSpotlightState,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scrimColor = FitLogTokens.scrim
    val highlightColor = colors.primary

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
    ) {
        val scrollTick = spotlightState.scrollOffset
        val versionTick = spotlightState.layoutVersion
        if (scrollTick < -1 || versionTick < -1) return@Canvas

        drawRect(color = scrimColor)

        val viewport = spotlightState.viewportRect()
        val clipTop = viewport?.top ?: 0f
        val clipBottom = viewport?.bottom ?: size.height
        if (clipBottom <= clipTop) return@Canvas

        val cardRect = spotlightState.rectOf(SpotlightAnchor.ExerciseCard)
        val coachRect = spotlightState.rectOf(SpotlightAnchor.CoachmarkPill)
        val targetRects = resolveTargetSpotlights(tourStep, spotlightState)

        clipRect(
            left = 0f,
            top = clipTop,
            right = size.width,
            bottom = clipBottom,
        ) {
            cardRect?.let { rect ->
                val r = 16.dp.toPx()
                drawRoundRect(
                    color = highlightColor,
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                    cornerRadius = CornerRadius(r, r),
                    blendMode = BlendMode.Clear,
                )
            }

            coachRect?.let { rect ->
                val r = rect.height / 2f
                drawRoundRect(
                    color = highlightColor,
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                    cornerRadius = CornerRadius(r, r),
                    blendMode = BlendMode.Clear,
                )
            }

            val inset = 2.dp.toPx()
            val strokeWidth = 2.dp.toPx()
            targetRects.forEach { spot ->
                val left = spot.rect.left - inset
                val top = spot.rect.top - inset
                val width = spot.rect.width + inset * 2f
                val height = spot.rect.height + inset * 2f
                val radius = if (spot.isPill) height / 2f else spot.cornerDp.dp.toPx()
                drawRoundRect(
                    color = highlightColor,
                    topLeft = Offset(left, top),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(radius, radius),
                    blendMode = BlendMode.Clear,
                )
                drawRoundRect(
                    color = highlightColor,
                    topLeft = Offset(left, top),
                    size = Size(width, height),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(width = strokeWidth),
                )
            }
        }
    }
}

private data class SpotlightRect(
    val rect: Rect,
    val cornerDp: Float = 10f,
    val isPill: Boolean = false,
)

private fun resolveTargetSpotlights(
    step: KeyboardTourStep,
    spotlightState: OnboardingSpotlightState,
): List<SpotlightRect> = when (step) {
    KeyboardTourStep.StepWeight -> listOfNotNull(
        spotlightState.rectOf(SpotlightAnchor.StepPlus)?.let { SpotlightRect(it, cornerDp = 10f) },
        spotlightState.rectOf(SpotlightAnchor.StepMinus)?.let { SpotlightRect(it, cornerDp = 10f) },
    )
    KeyboardTourStep.Digits -> {
        val topLeft = spotlightState.rectOf(SpotlightAnchor.DigitTopLeft)
        val bottomRight = spotlightState.rectOf(SpotlightAnchor.DigitBottomRight)
        if (topLeft != null && bottomRight != null) {
            listOf(
                SpotlightRect(
                    rect = Rect(
                        left = minOf(topLeft.left, bottomRight.left),
                        top = minOf(topLeft.top, bottomRight.top),
                        right = maxOf(topLeft.right, bottomRight.right),
                        bottom = maxOf(topLeft.bottom, bottomRight.bottom),
                    ),
                    cornerDp = 10f,
                ),
            )
        } else {
            emptyList()
        }
    }
    KeyboardTourStep.FieldSwitch -> listOfNotNull(
        spotlightState.rectOf(SpotlightAnchor.ParameterTiles)?.let { SpotlightRect(it, cornerDp = 14f) },
    )
    KeyboardTourStep.AddGroup -> listOfNotNull(
        spotlightState.rectOf(SpotlightAnchor.AddGroup)?.let { SpotlightRect(it, cornerDp = 14f) },
    )
    KeyboardTourStep.LoadMode -> listOfNotNull(
        spotlightState.rectOf(SpotlightAnchor.LoadMode)?.let { SpotlightRect(it, isPill = true) },
    )
    KeyboardTourStep.ExerciseSwitcher -> listOfNotNull(
        spotlightState.rectOf(SpotlightAnchor.ExercisePicker)?.let { SpotlightRect(it, isPill = true) },
    )
    KeyboardTourStep.FinishKey -> listOfNotNull(
        spotlightState.rectOf(SpotlightAnchor.FinishKey)?.let { SpotlightRect(it, isPill = true) },
    )
}

@Composable
private fun KeyboardCoachmarkBar(
    tourStep: KeyboardTourStep,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val isLast = tourStep.nextOrNull() == null

    Surface(
        shape = CircleShape,
        color = colors.surface,
        border = fitLogSurfaceBorder(),
        modifier = modifier
            .fillMaxWidth()
            .fitLogShadow(level = FitLogShadow.Popover, shape = CircleShape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FitLogPill(
                text = stringResource(
                    R.string.onboarding_step_fraction,
                    tourStep.stepNumber,
                    KeyboardTourStep.entries.size,
                ),
                tone = FitLogPillTone.Accent,
                compact = true,
            )

            Text(
                text = stringResource(tourStep.tipStringRes()),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            Text(
                text = stringResource(
                    if (isLast) R.string.common_done else R.string.onboarding_tour_next,
                ),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onPrimaryContainer,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onNext)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )

            Text(
                text = stringResource(R.string.onboarding_skip),
                style = MaterialTheme.typography.labelMedium,
                color = colors.inkSub,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onSkip)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            )
        }
    }
}

private fun KeyboardTourStep.tipStringRes(): Int = when (this) {
    KeyboardTourStep.StepWeight -> R.string.onboarding_tour_step_weight
    KeyboardTourStep.Digits -> R.string.onboarding_tour_step_digits
    KeyboardTourStep.FieldSwitch -> R.string.onboarding_tour_step_fields
    KeyboardTourStep.AddGroup -> R.string.onboarding_tour_step_add_group
    KeyboardTourStep.LoadMode -> R.string.onboarding_tour_step_load_mode
    KeyboardTourStep.ExerciseSwitcher -> R.string.onboarding_tour_step_exercise_picker
    KeyboardTourStep.FinishKey -> R.string.onboarding_tour_step_finish
}
