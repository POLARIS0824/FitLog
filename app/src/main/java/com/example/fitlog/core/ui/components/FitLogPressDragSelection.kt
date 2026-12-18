package com.example.fitlog.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

internal data class FitLogDragGeometry(
    val firstSlotCenter: Float,
    val slotStep: Float,
) {
    fun indexAt(x: Float, itemCount: Int): Int =
        ((x - firstSlotCenter) / slotStep).roundToInt().coerceIn(0, itemCount - 1)

    fun progressAt(x: Float, itemCount: Int): Float =
        ((x - firstSlotCenter) / slotStep).coerceIn(0f, (itemCount - 1).toFloat())
}

internal suspend fun PointerInputScope.fitLogPressDragSelection(
    itemCount: Int,
    geometry: (IntSize) -> FitLogDragGeometry?,
    selectedIndex: () -> Int,
    onPressStart: () -> Unit,
    onSelectIndex: (Int, Boolean) -> Unit,
    indicator: Animatable<Float, AnimationVector1D>,
    animationSpec: FiniteAnimationSpec<Float>,
    onDraggingChange: (Boolean) -> Unit,
    haptic: HapticFeedback,
) {
    if (itemCount <= 0) return
    coroutineScope {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val slots = geometry(size) ?: return@awaitEachGesture
            onPressStart()
            launch { indicator.stop() }
            var isDragging = false
            var lastHoveredIndex = slots.indexAt(down.position.x, itemCount)
            var settledTargetIndex = selectedIndex().coerceIn(0, itemCount - 1)
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                        ?: event.changes.firstOrNull()
                        ?: break

                    if (!change.pressed) {
                        val targetIndex = slots.indexAt(change.position.x, itemCount)
                        settledTargetIndex = targetIndex
                        if (targetIndex != selectedIndex()) {
                            if (!isDragging) {
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            }
                            onSelectIndex(targetIndex, isDragging)
                        }
                        change.consume()
                        break
                    }

                    if (!isDragging && abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) {
                        isDragging = true
                        onDraggingChange(true)
                    }

                    if (isDragging) {
                        change.consume()
                        launch { indicator.snapTo(slots.progressAt(change.position.x, itemCount)) }
                        val hoveredIndex = slots.indexAt(change.position.x, itemCount)
                        settledTargetIndex = hoveredIndex
                        if (hoveredIndex != lastHoveredIndex) {
                            lastHoveredIndex = hoveredIndex
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        }
                    }
                }
            } finally {
                onDraggingChange(false)
                launch {
                    indicator.animateTo(
                        targetValue = settledTargetIndex.toFloat(),
                        animationSpec = animationSpec,
                    )
                }
            }
        }
    }
}
