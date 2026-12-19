package com.example.fitlog.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.fitlog.R
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

private val SwipeRevealDistance = 80.dp
private const val SwipeDismissThresholdFraction = 0.35f
private const val TrashMinScale = 0.72f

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
    val scope = rememberCoroutineScope()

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

    LaunchedEffect(dismissState.settledValue) {
        if (dismissState.settledValue == SwipeToDismissBoxValue.EndToStart) {
            dismissState.reset()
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
                scope.launch { dismissState.reset() }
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
    Icon(
        painter = painterResource(R.drawable.delete_24px),
        contentDescription = null,
        tint = tint,
        modifier = modifier.graphicsLayer {
            val progress = progressProvider()
            val scale = lerp(TrashMinScale, 1f, progress)
            scaleX = scale
            scaleY = scale
            alpha = (progress * 1.4f).coerceIn(0f, 1f)
        },
    )
}
