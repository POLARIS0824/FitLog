package com.example.fitlog.feature.today

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.Dp
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightMode
import kotlin.math.hypot
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged

@Immutable
internal data class QuickKeyboardPayload(
    val activeExercise: ExerciseEntry,
    val activeGroup: SetGroup,
    val activeLoadMode: WeightMode,
    val activeField: EntryField,
    val fieldInputBuffer: String,
    val isExercisePickerOpen: Boolean,
)

internal class BooleanHolder(var value: Boolean)

internal class BringIntoViewAnchor {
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

internal fun Modifier.expandChildBringIntoView(extraBottom: Dp): Modifier =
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
        boundsProvider: () -> Rect?,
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

internal fun Modifier.dismissInputOnBackgroundTap(
    scrollState: ScrollState,
    shouldDismissNote: () -> Boolean,
    shouldDismissKeyboard: () -> Boolean,
    onDismissNote: () -> Unit,
    onDismissKeyboard: () -> Unit,
): Modifier = pointerInput(scrollState) {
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
                    if (shouldDismissNote()) {
                        onDismissNote()
                    }
                    if (shouldDismissKeyboard()) {
                        onDismissKeyboard()
                    }
                }
                break
            }
        }
    }
}

@Composable
internal fun TodayInputExclusionEffects(
    isKeyboardVisible: Boolean,
    overlay: TodayOverlay,
    isImeVisible: Boolean,
    isNoteFocused: Boolean,
    onClearTextInputFocus: () -> Unit,
    onClearFocusOnly: () -> Unit,
    onDismissKeyboard: () -> Unit,
) {
    val wasImeVisible = remember { BooleanHolder(isImeVisible) }
    val latestIsKeyboardVisible by rememberUpdatedState(isKeyboardVisible)
    val latestOverlay by rememberUpdatedState(overlay)
    val latestIsNoteFocused by rememberUpdatedState(isNoteFocused)
    val latestOnClearTextInputFocus by rememberUpdatedState(onClearTextInputFocus)
    val latestOnClearFocusOnly by rememberUpdatedState(onClearFocusOnly)
    val latestOnDismissKeyboard by rememberUpdatedState(onDismissKeyboard)

    LaunchedEffect(isKeyboardVisible) {
        if (isKeyboardVisible) {
            latestOnClearTextInputFocus()
        }
    }

    LaunchedEffect(overlay) {
        if (overlay !is TodayOverlay.None && latestIsNoteFocused) {
            latestOnClearTextInputFocus()
        }
    }

    LaunchedEffect(isImeVisible) {
        if (isImeVisible && !wasImeVisible.value) {
            if (latestIsKeyboardVisible && (latestIsNoteFocused || latestOverlay !is TodayOverlay.None)) {
                latestOnDismissKeyboard()
            }
        } else if (!isImeVisible && wasImeVisible.value) {
            if (latestIsNoteFocused) {
                latestOnClearFocusOnly()
            }
        }
        wasImeVisible.value = isImeVisible
    }
}

@OptIn(FlowPreview::class)
@Composable
internal fun TodayInputScrollEffects(
    scrollState: ScrollState,
    scrollTarget: ScrollIntoViewTarget,
    activeExerciseId: String?,
    exerciseCount: Int,
    isImeVisible: Boolean,
    scrollViewportHeightPx: () -> Int,
    activeExerciseAnchor: BringIntoViewAnchor,
    addButtonAnchor: BringIntoViewAnchor,
    noteCardAnchor: BringIntoViewAnchor,
) {
    val density = LocalDensity.current
    val isUserDragging = remember { BooleanHolder(false) }
    val latestIsImeVisible by rememberUpdatedState(isImeVisible)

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

    val clearancePx = with(density) { KeyboardClearanceDp.toPx() }
    LaunchedEffect(
        scrollTarget,
        activeExerciseId,
        exerciseCount,
    ) {
        if (scrollTarget == ScrollIntoViewTarget.None) return@LaunchedEffect
        if (scrollTarget == ScrollIntoViewTarget.DailyNoteCard) {
            var lastViewportHeight = scrollViewportHeightPx()
            var lastCardHeight = noteCardAnchor.heightPx
            snapshotFlow {
                Triple(
                    scrollViewportHeightPx(),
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
                    scrollViewportHeightPx(),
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
}
