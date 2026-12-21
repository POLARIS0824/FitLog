package com.example.fitlog.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import kotlin.math.roundToInt

@Composable
fun <T> FitLogSegmentedControl(
    items: List<T>,
    selectedItem: T?,
    onSelectItem: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    itemContentDescription: (@Composable (T) -> String)? = null,
    groupContentDescription: String? = null,
    height: Dp = 36.dp,
    containerColor: Color = FitLogTokens.colors.stone,
) {
    if (items.isEmpty()) return

    val colors = FitLogTokens.colors
    val indicatorSpec by rememberUpdatedState(FitLogMotion.t2FloatSpec())
    val haptic = LocalHapticFeedback.current
    val rawSelectedIndex = if (selectedItem == null) -1 else items.indexOf(selectedItem)
    val hasSelection = rawSelectedIndex >= 0
    val indicatorIndex = remember { Animatable(rawSelectedIndex.coerceAtLeast(0).toFloat()) }
    var isDraggingIndicator by remember { mutableStateOf(false) }
    var hadSelection by remember { mutableStateOf(hasSelection) }
    val showIndicator = hasSelection || isDraggingIndicator
    val indicatorAlpha by animateFloatAsState(
        targetValue = if (showIndicator) 1f else 0f,
        animationSpec = if (showIndicator) FitLogMotion.t3EnterSpec() else FitLogMotion.t3ExitSpec(),
        label = "segmented_control_indicator_alpha",
    )
    val activeVisualIndex by remember(items.size, showIndicator) {
        derivedStateOf {
            if (!showIndicator) {
                -1
            } else {
                indicatorIndex.value.roundToInt().coerceIn(0, items.lastIndex)
            }
        }
    }
    val currentSelectedIndex by rememberUpdatedState(rawSelectedIndex)
    val currentOnSelectItem by rememberUpdatedState(onSelectItem)

    LaunchedEffect(rawSelectedIndex, isDraggingIndicator) {
        if (rawSelectedIndex >= 0 && !isDraggingIndicator) {
            if (hadSelection) {
                indicatorIndex.animateTo(
                    targetValue = rawSelectedIndex.toFloat(),
                    animationSpec = indicatorSpec,
                )
            } else {
                indicatorIndex.snapTo(rawSelectedIndex.toFloat())
            }
        }
        hadSelection = rawSelectedIndex >= 0
    }

    Box(
        modifier = modifier
            .height(height)
            .background(containerColor, CircleShape)
            .padding(3.dp)
            .then(
                if (groupContentDescription != null) {
                    Modifier.semantics { contentDescription = groupContentDescription }
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val slotWidth = (constraints.maxWidth.toFloat() / items.size).roundToInt()
                    val placeable = measurable.measure(
                        Constraints.fixed(slotWidth, constraints.maxHeight),
                    )
                    val offsetX = (constraints.maxWidth.toFloat() / items.size * indicatorIndex.value).roundToInt()
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.placeRelative(offsetX, 0)
                    }
                }
                .graphicsLayer { alpha = indicatorAlpha }
                .fitLogShadow(level = FitLogShadow.TactileKey, shape = CircleShape)
                .background(colors.surfaceElevated, CircleShape),
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .selectableGroup()
                .pointerInput(items) {
                    fitLogPressDragSelection(
                        itemCount = items.size,
                        geometry = { size ->
                            val slotWidth = size.width.toFloat() / items.size
                            if (slotWidth <= 0f) {
                                null
                            } else {
                                FitLogDragGeometry(
                                    firstSlotCenter = slotWidth / 2f,
                                    slotStep = slotWidth,
                                )
                            }
                        },
                        selectedIndex = { currentSelectedIndex },
                        onPressStart = {},
                        onSelectIndex = { index, _ -> currentOnSelectItem(items[index]) },
                        indicator = indicatorIndex,
                        animationSpec = indicatorSpec,
                        onDraggingChange = { isDraggingIndicator = it },
                        haptic = haptic,
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = index == activeVisualIndex
                val text = label(item)
                val fullLabel = itemContentDescription?.invoke(item) ?: text
                val textColor = animateColorAsState(
                    targetValue = if (isSelected) colors.ink else colors.inkSub,
                    animationSpec = FitLogMotion.t3EnterSpec(),
                    label = "segmented_control_text_color",
                )

                BasicText(
                    text = text,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                    ),
                    color = { textColor.value },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .semantics {
                            role = Role.Tab
                            selected = item == selectedItem
                            contentDescription = fullLabel
                            onClick(label = fullLabel) {
                                onSelectItem(item)
                                true
                            }
                        }
                        .wrapContentHeight(Alignment.CenterVertically),
                )
            }
        }
    }
}

@Preview(name = "FitLogSegmentedControl - 分段切换", showBackground = true)
@Composable
private fun FitLogSegmentedControlPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            FitLogSegmentedControl(
                items = listOf("训练概览", "动作库"),
                selectedItem = "训练概览",
                onSelectItem = {},
                label = { it },
                modifier = Modifier
                    .padding(16.dp)
                    .width(180.dp),
            )
        }
    }
}
