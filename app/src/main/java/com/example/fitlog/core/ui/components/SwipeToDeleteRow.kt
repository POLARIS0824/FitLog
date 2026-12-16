package com.example.fitlog.core.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop

private val SwipeRevealDistance = 80.dp
private const val SwipeDismissThresholdFraction = 0.35f
private const val TrashMinScale = 0.72f
private const val TrashLidMaxAngle = -20f
private const val TrashLidStartProgress = 0.2f

@Composable
fun SwipeToDeleteRow(
    deleteDescription: String,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        Box(modifier = modifier.fillMaxWidth()) {
            content()
        }
        return
    }

    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val revealPx = with(density) { SwipeRevealDistance.toPx() }

    val dismissState = rememberSwipeToDismissBoxState(
        positionalThreshold = { totalDistance -> totalDistance * SwipeDismissThresholdFraction },
    )

    LaunchedEffect(dismissState) {
        snapshotFlow {
            dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
        }
            .distinctUntilChanged()
            .drop(1)
            .collect { armed ->
                if (armed) {
                    haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                }
            }
    }

    val isSwiping by remember(dismissState) {
        derivedStateOf {
            dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
        }
    }

    val revealProgressProvider: () -> Float = remember(dismissState, revealPx) {
        {
            val offset = runCatching { dismissState.requireOffset() }.getOrDefault(0f)
            if (revealPx <= 0f) 0f else (-offset / revealPx).coerceIn(0f, 1f)
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        onDismiss = { direction ->
            if (direction == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(label = deleteDescription) {
                        onDelete()
                        true
                    },
                )
            },
        backgroundContent = {
            if (isSwiping) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(scheme.error)
                        .padding(end = 28.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    SwipeTrashIcon(
                        progressProvider = revealProgressProvider,
                        tint = scheme.onError,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        },
        content = {
            content()
        },
    )
}

@Composable
private fun SwipeTrashIcon(
    progressProvider: () -> Float,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val bodyPath = remember { Path() }
    val handlePath = remember { Path() }

    Canvas(
        modifier = modifier.graphicsLayer {
            val progress = progressProvider()
            val scale = lerp(TrashMinScale, 1f, progress)
            scaleX = scale
            scaleY = scale
            alpha = (progress * 1.4f).coerceIn(0f, 1f)
        },
    ) {
        val progress = progressProvider()
        val lidProgress = ((progress - TrashLidStartProgress) / (1f - TrashLidStartProgress))
            .coerceIn(0f, 1f)
        val unit = size.minDimension / 24f
        val stroke = Stroke(
            width = 2f * unit,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        bodyPath.rewind()
        bodyPath.moveTo(6.5f * unit, 9f * unit)
        bodyPath.lineTo(6.5f * unit, 18.2f * unit)
        bodyPath.quadraticTo(6.5f * unit, 20.2f * unit, 8.5f * unit, 20.2f * unit)
        bodyPath.lineTo(15.5f * unit, 20.2f * unit)
        bodyPath.quadraticTo(17.5f * unit, 20.2f * unit, 17.5f * unit, 18.2f * unit)
        bodyPath.lineTo(17.5f * unit, 9f * unit)
        drawPath(path = bodyPath, color = tint, style = stroke)

        drawLine(
            color = tint,
            start = Offset(10f * unit, 12f * unit),
            end = Offset(10f * unit, 17f * unit),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = tint,
            start = Offset(14f * unit, 12f * unit),
            end = Offset(14f * unit, 17f * unit),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )

        val lidPivot = Offset(5.5f * unit, 7.2f * unit)
        translate(top = -1.2f * unit * lidProgress) {
            rotate(degrees = TrashLidMaxAngle * lidProgress, pivot = lidPivot) {
                drawLine(
                    color = tint,
                    start = Offset(4.8f * unit, 7.2f * unit),
                    end = Offset(19.2f * unit, 7.2f * unit),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
                handlePath.rewind()
                handlePath.moveTo(9.5f * unit, 7.2f * unit)
                handlePath.lineTo(9.5f * unit, 5.3f * unit)
                handlePath.quadraticTo(9.5f * unit, 4.5f * unit, 10.3f * unit, 4.5f * unit)
                handlePath.lineTo(13.7f * unit, 4.5f * unit)
                handlePath.quadraticTo(14.5f * unit, 4.5f * unit, 14.5f * unit, 5.3f * unit)
                handlePath.lineTo(14.5f * unit, 7.2f * unit)
                drawPath(path = handlePath, color = tint, style = stroke)
            }
        }
    }
}
