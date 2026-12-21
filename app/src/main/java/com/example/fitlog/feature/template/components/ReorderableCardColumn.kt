package com.example.fitlog.feature.template.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogCardActionRow
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTokens
import kotlinx.coroutines.delay

@Composable
fun <T> ReorderableTemplateCard(
    items: List<T>,
    itemKey: (T) -> Any,
    isReordering: Boolean,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit,
    onCommitReorder: () -> Unit,
    actionLabel: String,
    onActionClick: () -> Unit,
    emptyText: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    rowContent: @Composable (item: T, isReordering: Boolean, dragHandle: @Composable () -> Unit) -> Unit,
) {
    val colors = FitLogTokens.colors
    val haptic = LocalHapticFeedback.current

    var draggedKey by remember { mutableStateOf<Any?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val itemHeights = remember { HashMap<Any, Int>() }

    val latestItems by rememberUpdatedState(items)
    val latestOnMove by rememberUpdatedState(onMove)
    val latestOnCommit by rememberUpdatedState(onCommitReorder)

    SideEffect(isReordering) {
        if (!isReordering) {
            draggedKey = null
            dragOffsetY = 0f
        }
    }

    FitLogCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (items.isEmpty() && emptyText != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                ) {
                    emptyText()
                }
            } else {
                items.forEachIndexed { index, item ->
                    val currentKey = itemKey(item)
                    key(currentKey) {
                        val isDragged = draggedKey == currentKey
                        val rowModifier = Modifier
                            .fillMaxWidth()
                            .zIndex(if (isDragged) 1f else 0f)
                            .onSizeChanged { itemHeights[currentKey] = it.height }
                            .graphicsLayer {
                                translationY = if (isDragged) dragOffsetY else 0f
                                scaleX = if (isDragged) 1.015f else 1f
                                scaleY = if (isDragged) 1.015f else 1f
                            }
                            .background(if (isDragged) colors.surface else colors.surface)
                            .then(
                                if (isReordering) {
                                    Modifier.pointerInput(currentKey) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggedKey = currentKey
                                                dragOffsetY = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDragEnd = {
                                                draggedKey = null
                                                dragOffsetY = 0f
                                                latestOnCommit()
                                            },
                                            onDragCancel = {
                                                draggedKey = null
                                                dragOffsetY = 0f
                                                latestOnCommit()
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount.y
                                                val list = latestItems
                                                val currentIndex = list.indexOfFirst { itemKey(it) == currentKey }
                                                if (currentIndex < 0) return@detectDragGestures

                                                if (dragOffsetY > 0f && currentIndex < list.lastIndex) {
                                                    val nextKey = itemKey(list[currentIndex + 1])
                                                    val nextHeight = (itemHeights[nextKey] ?: 120).toFloat()
                                                    if (dragOffsetY > nextHeight * 0.5f) {
                                                        latestOnMove(currentIndex, currentIndex + 1)
                                                        dragOffsetY -= nextHeight
                                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                    }
                                                } else if (dragOffsetY < 0f && currentIndex > 0) {
                                                    val prevKey = itemKey(list[currentIndex - 1])
                                                    val prevHeight = (itemHeights[prevKey] ?: 120).toFloat()
                                                    if (-dragOffsetY > prevHeight * 0.5f) {
                                                        latestOnMove(currentIndex, currentIndex - 1)
                                                        dragOffsetY += prevHeight
                                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                    }
                                                }
                                            },
                                        )
                                    }
                                } else {
                                    Modifier
                                },
                            )

                        Box(modifier = rowModifier) {
                            rowContent(item, isReordering) {
                                StaggeredDragHandle(
                                    visible = isReordering,
                                    index = index,
                                )
                            }
                        }

                        if (index < items.lastIndex) {
                            FitLogDivider()
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !isReordering,
                enter = fadeIn(FitLogMotion.t2EnterSpec()) + expandVertically(FitLogMotion.t2SizeSpec()),
                exit = fadeOut(FitLogMotion.t2ExitSpec()) + shrinkVertically(FitLogMotion.t2SizeSpec()),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (items.isNotEmpty() || emptyText != null) {
                        FitLogDivider()
                    }
                    FitLogCardActionRow(
                        label = actionLabel,
                        onClick = onActionClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun StaggeredDragHandle(
    visible: Boolean,
    index: Int,
) {
    val colors = FitLogTokens.colors
    val reducedMotion = FitLogMotion.isReduced
    val currentIndex by rememberUpdatedState(index)
    var shown by remember { mutableStateOf(false) }

    LaunchedEffect(visible, reducedMotion) {
        if (visible) {
            if (!reducedMotion) {
                delay((currentIndex.coerceAtMost(8) * FitLogMotion.T1SecondaryDelayMillis).toLong())
            }
            shown = true
        } else {
            shown = false
        }
    }

    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(FitLogMotion.t3EnterSpec()) + expandHorizontally(FitLogMotion.t2SizeSpec()),
        exit = fadeOut(FitLogMotion.t3ExitSpec()) + shrinkHorizontally(FitLogMotion.t2SizeSpec()),
    ) {
        Row(
            modifier = Modifier.padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.drag_indicator_24px),
                contentDescription = stringResource(R.string.template_cd_drag_handle),
                tint = colors.inkMuted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
