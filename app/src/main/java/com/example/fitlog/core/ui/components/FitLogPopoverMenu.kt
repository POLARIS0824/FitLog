package com.example.fitlog.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.ui.theme.fitLogSurfaceBorder

enum class FitLogPopoverItemTone {
    Default,
    Accent,
    Danger,
}

private class RectHolder(
    var value: Rect = Rect.Zero,
)

@Stable
class FitLogPopoverMenuScope<K : Any> internal constructor(
    private val host: FitLogPopoverHostState?,
    val hoveredKey: K?,
    private val optionBounds: HashMap<K, Rect>,
) {
    fun isHovered(key: K): Boolean = hoveredKey == key

    fun Modifier.popoverOption(key: K): Modifier = onPlaced { coords ->
        if (host != null) {
            optionBounds[key] = host.boundsInRoot(coords)
        }
    }
}

@Composable
fun <K : Any> FitLogPopoverAnchor(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    placement: FitLogPopoverPlacement,
    onSelectKey: (K) -> Unit,
    trigger: @Composable (Modifier) -> Unit,
    elevatedTrigger: (@Composable (onDismiss: () -> Unit) -> Unit)? = null,
    modifier: Modifier = Modifier,
    menuWidth: Dp = 220.dp,
    menuMaxHeight: Dp = 340.dp,
    menuGap: Dp = 4.dp,
    menuContent: @Composable FitLogPopoverMenuScope<K>.() -> Unit,
) {
    val host = LocalFitLogPopoverHost.current
    val haptic = LocalHapticFeedback.current
    val anchorId = remember { Any() }
    val triggerBoundsHolder = remember { RectHolder() }
    var gestureState by remember { mutableStateOf<PopoverGestureState<K>>(PopoverGestureState.Idle) }
    val optionBounds = remember { HashMap<K, Rect>() }

    val latestExpanded by rememberUpdatedState(expanded)
    val latestOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val latestOnSelectKey by rememberUpdatedState(onSelectKey)
    val latestMenuContent by rememberUpdatedState(menuContent)
    val latestElevatedTrigger by rememberUpdatedState(elevatedTrigger)

    SideEffect(host, anchorId, expanded, placement, menuGap, menuWidth, menuMaxHeight) {
        if (expanded) {
            host?.show(
                ActivePopoverEntry(
                    id = anchorId,
                    placement = placement,
                    menuGap = menuGap,
                    getTriggerBounds = { triggerBoundsHolder.value },
                    onDismiss = { latestOnExpandedChange(false) },
                    menuContent = {
                        val hoveredKey = (gestureState as? PopoverGestureState.Sliding<K>)?.hovered
                        val scope = FitLogPopoverMenuScope(
                            host = host,
                            hoveredKey = hoveredKey,
                            optionBounds = optionBounds,
                        )
                        FitLogPopoverMenuSurface(
                            width = menuWidth,
                            maxHeight = menuMaxHeight,
                        ) {
                            latestMenuContent(scope)
                        }
                    },
                    elevatedTrigger = latestElevatedTrigger?.let { elevated ->
                        { onDismiss -> elevated(onDismiss) }
                    },
                ),
            )
        } else {
            optionBounds.clear()
            host?.hide(anchorId)
        }
    }

    DisposableEffect(host, anchorId) {
        onDispose {
            optionBounds.clear()
            host?.hide(anchorId)
        }
    }

    val anchorModifier = modifier
        .graphicsLayer {
            alpha = if (expanded && placement is FitLogPopoverPlacement.MorphOverEnd) 0f else 1f
        }
        .onPlaced { coords ->
            if (host != null) {
                triggerBoundsHolder.value = host.boundsInRoot(coords)
            }
        }
        .popoverPressSlide(
            key = host,
            haptic = haptic,
            getTriggerBounds = { triggerBoundsHolder.value },
            getOptionBounds = { optionBounds },
            getIsExpanded = { latestExpanded },
            getGestureState = { gestureState },
            setGestureState = { gestureState = it },
            onExpandedChange = { latestOnExpandedChange(it) },
            onSelectKey = { latestOnSelectKey(it) },
        )

    trigger(anchorModifier)
}

@Composable
fun FitLogPopoverMenuSurface(
    width: Dp = 220.dp,
    maxHeight: Dp = 340.dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FitLogTokens.colors
    val menuShape = MaterialTheme.shapes.large

    Surface(
        shape = menuShape,
        color = colors.surface,
        border = fitLogSurfaceBorder(),
        shadowElevation = 0.dp,
        modifier = modifier
            .width(width)
            .fitLogShadow(level = FitLogShadow.Popover, shape = menuShape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            content = content,
        )
    }
}

@Composable
fun <K : Any> FitLogPopoverMenuScope<K>.FitLogPopoverMenuItem(
    key: K,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    tone: FitLogPopoverItemTone = FitLogPopoverItemTone.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val itemShape = MaterialTheme.shapes.medium
    val hovered = isHovered(key)

    val textColor = when (tone) {
        FitLogPopoverItemTone.Default -> colors.ink
        FitLogPopoverItemTone.Accent -> scheme.onPrimaryContainer
        FitLogPopoverItemTone.Danger -> scheme.error
    }
    val fontWeight = when {
        selected || tone == FitLogPopoverItemTone.Accent -> FontWeight.SemiBold
        else -> FontWeight.Medium
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .heightIn(min = 40.dp)
            .clip(itemShape)
            .background(if (hovered) colors.stone else Color.Transparent)
            .then(
                if (selected) {
                    Modifier.semantics {
                        role = Role.RadioButton
                        this.selected = true
                    }
                } else {
                    Modifier
                },
            )
            .clickable(onClick = onClick)
            .popoverOption(key)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides textColor) {
                leadingIcon()
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = fontWeight),
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.check_24px),
                contentDescription = null,
                tint = scheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Preview(name = "FitLogPopoverMenu - 弹出菜单", showBackground = true)
@Composable
private fun FitLogPopoverMenuPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            Box(modifier = Modifier.padding(24.dp)) {
                val scope = remember {
                    FitLogPopoverMenuScope<String>(
                        host = null,
                        hoveredKey = "incline",
                        optionBounds = HashMap(),
                    )
                }
                FitLogPopoverMenuSurface(width = 220.dp) {
                    with(scope) {
                        FitLogPopoverMenuItem(
                            key = "flat",
                            label = "平板杠铃卧推",
                            selected = true,
                            onClick = {},
                        )
                        FitLogPopoverMenuItem(
                            key = "incline",
                            label = "上斜哑铃卧推",
                            onClick = {},
                        )
                        FitLogDivider(modifier = Modifier.padding(vertical = 4.dp))
                        FitLogPopoverMenuItem(
                            key = "delete",
                            label = "删除今日记录",
                            tone = FitLogPopoverItemTone.Danger,
                            onClick = {},
                        )
                    }
                }
            }
        }
    }
}
