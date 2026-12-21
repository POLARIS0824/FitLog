package com.example.fitlog.core.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scrim
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTokens
import kotlin.math.hypot
import kotlin.math.roundToInt

sealed interface FitLogPopoverPlacement {
    data object AboveStart : FitLogPopoverPlacement
    data object BelowStart : FitLogPopoverPlacement
    data object BelowEnd : FitLogPopoverPlacement
    data class MorphOverEnd(
        val selectedIndex: Int,
        val itemCount: Int,
    ) : FitLogPopoverPlacement
}

internal sealed interface PopoverGestureState<out K : Any> {
    data object Idle : PopoverGestureState<Nothing>
    data class Pressed(val wasOpen: Boolean) : PopoverGestureState<Nothing>
    data class Sliding<K : Any>(val hovered: K? = null) : PopoverGestureState<K>
}

internal class ActivePopoverEntry(
    val id: Any,
    val placement: FitLogPopoverPlacement,
    val menuGap: Dp,
    val getTriggerBounds: () -> Rect,
    val onDismiss: () -> Unit,
    val menuContent: @Composable () -> Unit,
    val elevatedTrigger: (@Composable (onDismiss: () -> Unit) -> Unit)?,
)

@Stable
class FitLogPopoverHostState {
    internal var rootCoords: LayoutCoordinates? = null
    internal var activeEntry by mutableStateOf<ActivePopoverEntry?>(null)

    val isOpen: Boolean
        get() = activeEntry != null

    fun dismiss() {
        activeEntry?.onDismiss?.invoke()
    }

    internal fun boundsInRoot(coords: LayoutCoordinates): Rect {
        val root = rootCoords
        return if (root != null && root.isAttached && coords.isAttached) {
            root.localBoundingBoxOf(coords, clipBounds = false)
        } else {
            Rect.Zero
        }
    }

    internal fun show(entry: ActivePopoverEntry) {
        val previous = activeEntry
        if (previous != null && previous.id != entry.id) {
            previous.onDismiss()
        }
        activeEntry = entry
    }

    internal fun hide(id: Any) {
        if (activeEntry?.id == id) {
            activeEntry = null
        }
    }
}

@Composable
fun rememberFitLogPopoverHostState(): FitLogPopoverHostState = remember { FitLogPopoverHostState() }

val LocalFitLogPopoverHost = staticCompositionLocalOf<FitLogPopoverHostState?> { null }

@Composable
fun FitLogPopoverHost(
    modifier: Modifier = Modifier,
    hostState: FitLogPopoverHostState = rememberFitLogPopoverHostState(),
    content: @Composable BoxScope.() -> Unit,
) {
    BackHandler(enabled = hostState.isOpen) {
        hostState.dismiss()
    }
    CompositionLocalProvider(LocalFitLogPopoverHost provides hostState) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .onPlaced { hostState.rootCoords = it },
        ) {
            content()
            FitLogPopoverOverlayLayer(hostState = hostState)
        }
    }
}

@Composable
private fun FitLogPopoverOverlayLayer(hostState: FitLogPopoverHostState) {
    val reducedMotion = FitLogMotion.isReduced
    val enterSpec = FitLogMotion.t3EnterSpec<Float>()
    val exitSpec = FitLogMotion.t3ExitSpec<Float>()
    val currentEntry = hostState.activeEntry
    val lastEntryHolder = remember { PopoverEntryHolder() }
    if (currentEntry != null) {
        lastEntryHolder.entry = currentEntry
    }

    val isVisible = currentEntry != null
    val renderEntry = currentEntry ?: lastEntryHolder.entry
    val showContent = isVisible && renderEntry != null

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = isVisible,
            enter = fadeIn(enterSpec),
            exit = fadeOut(exitSpec),
        ) {
            Scrim(
                contentDescription = stringResource(R.string.common_close),
                onClick = { hostState.dismiss() },
                color = FitLogTokens.scrim,
            )
        }

        val placement = renderEntry?.placement ?: FitLogPopoverPlacement.BelowEnd
        val transformOrigin = when (placement) {
            FitLogPopoverPlacement.AboveStart -> TransformOrigin(0.15f, 1f)
            FitLogPopoverPlacement.BelowStart -> TransformOrigin(0.15f, 0f)
            FitLogPopoverPlacement.BelowEnd -> TransformOrigin(0.92f, 0f)
            is FitLogPopoverPlacement.MorphOverEnd -> {
                val fraction = ((placement.selectedIndex + 0.5f) / placement.itemCount.coerceAtLeast(1))
                    .coerceIn(0.15f, 0.85f)
                TransformOrigin(0.85f, fraction)
            }
        }

        val menuEnter = if (reducedMotion) {
            fadeIn(enterSpec)
        } else {
            fadeIn(enterSpec) + scaleIn(
                animationSpec = enterSpec,
                initialScale = if (placement is FitLogPopoverPlacement.MorphOverEnd) 0.86f else 0.92f,
                transformOrigin = transformOrigin,
            )
        }
        val menuExit = if (reducedMotion) {
            fadeOut(exitSpec)
        } else {
            fadeOut(exitSpec) + scaleOut(
                animationSpec = exitSpec,
                targetScale = if (placement is FitLogPopoverPlacement.MorphOverEnd) 0.9f else 0.95f,
                transformOrigin = transformOrigin,
            )
        }

        AnimatedVisibility(
            visible = showContent,
            enter = menuEnter,
            exit = menuExit,
            modifier = Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val triggerBounds = renderEntry?.getTriggerBounds?.invoke() ?: Rect.Zero
                layout(constraints.maxWidth, constraints.maxHeight) {
                    if (triggerBounds != Rect.Zero) {
                        val gapPx = (renderEntry?.menuGap ?: 4.dp).roundToPx()
                        val horizontalMarginPx = 12.dp.roundToPx()
                        val maxX = (constraints.maxWidth - placeable.width - horizontalMarginPx)
                            .coerceAtLeast(horizontalMarginPx)
                        val rawX = when (placement) {
                            FitLogPopoverPlacement.AboveStart,
                            FitLogPopoverPlacement.BelowStart,
                            -> triggerBounds.left.roundToInt()
                            FitLogPopoverPlacement.BelowEnd,
                            is FitLogPopoverPlacement.MorphOverEnd,
                            -> (triggerBounds.right - placeable.width).roundToInt()
                        }
                        val x = rawX.coerceIn(horizontalMarginPx, maxX)
                        val maxY = (constraints.maxHeight - placeable.height).coerceAtLeast(0)
                        val rawY = when (placement) {
                            FitLogPopoverPlacement.AboveStart -> triggerBounds.top.roundToInt() - placeable.height - gapPx
                            FitLogPopoverPlacement.BelowStart,
                            FitLogPopoverPlacement.BelowEnd,
                            -> triggerBounds.bottom.roundToInt() + gapPx
                            is FitLogPopoverPlacement.MorphOverEnd -> {
                                val fraction = ((placement.selectedIndex + 0.5f) / placement.itemCount.coerceAtLeast(1))
                                    .coerceIn(0.15f, 0.85f)
                                (triggerBounds.center.y - placeable.height * fraction).roundToInt()
                            }
                        }
                        val y = rawY.coerceIn(0, maxY)
                        placeable.placeRelative(x, y)
                    }
                }
            },
        ) {
            renderEntry?.menuContent?.invoke()
        }

        val elevated = renderEntry?.elevatedTrigger
        if (showContent && elevated != null) {
            Box(
                modifier = Modifier.layout { measurable, constraints ->
                    val triggerBounds = renderEntry.getTriggerBounds()
                    val targetWidth = triggerBounds.width.roundToInt().coerceIn(0, constraints.maxWidth)
                    val targetHeight = triggerBounds.height.roundToInt().coerceIn(0, constraints.maxHeight)
                    val placeable = measurable.measure(Constraints.fixed(targetWidth, targetHeight))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        if (triggerBounds != Rect.Zero) {
                            placeable.placeRelative(
                                x = triggerBounds.left.roundToInt(),
                                y = triggerBounds.top.roundToInt(),
                            )
                        }
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                elevated(renderEntry.onDismiss)
            }
        }
    }
}

private class PopoverEntryHolder(
    var entry: ActivePopoverEntry? = null,
)

internal fun <K : Any> Modifier.popoverPressSlide(
    key: Any?,
    haptic: HapticFeedback,
    getTriggerBounds: () -> Rect,
    getOptionBounds: () -> Map<K, Rect>,
    getIsExpanded: () -> Boolean,
    getGestureState: () -> PopoverGestureState<K>,
    setGestureState: (PopoverGestureState<K>) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    onSelectKey: (K) -> Unit,
): Modifier = pointerInput(key) {
    val touchSlop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(
            requireUnconsumed = false,
            pass = PointerEventPass.Initial,
        )
        val wasOpen = getIsExpanded()
        val downPos = down.position
        setGestureState(PopoverGestureState.Pressed(wasOpen = wasOpen))
        if (!wasOpen) {
            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            onExpandedChange(true)
        }

        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id }
                    ?: event.changes.firstOrNull()
                    ?: break

                if (!change.pressed) {
                    when (val finalState = getGestureState()) {
                        is PopoverGestureState.Sliding -> {
                            val target = finalState.hovered
                            if (target != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                onSelectKey(target)
                            }
                            onExpandedChange(false)
                        }
                        is PopoverGestureState.Pressed -> {
                            if (finalState.wasOpen) {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onExpandedChange(false)
                            }
                        }
                        PopoverGestureState.Idle -> Unit
                    }
                    change.consume()
                    break
                }

                val distance = hypot(
                    (change.position.x - downPos.x).toDouble(),
                    (change.position.y - downPos.y).toDouble(),
                ).toFloat()
                if (getGestureState() is PopoverGestureState.Pressed && distance > touchSlop) {
                    setGestureState(PopoverGestureState.Sliding(hovered = null))
                }

                val slidingState = getGestureState() as? PopoverGestureState.Sliding<K>
                if (slidingState != null) {
                    change.consume()
                    val triggerBounds = getTriggerBounds()
                    val pointerInRoot = Offset(
                        x = triggerBounds.left + change.position.x,
                        y = triggerBounds.top + change.position.y,
                    )
                    val hit = getOptionBounds().entries.firstOrNull { (_, rect) ->
                        rect.contains(pointerInRoot)
                    }?.key
                    if (hit != slidingState.hovered) {
                        if (hit != null) {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                        setGestureState(PopoverGestureState.Sliding(hovered = hit))
                    }
                }
            }
        } finally {
            setGestureState(PopoverGestureState.Idle)
        }
    }
}
