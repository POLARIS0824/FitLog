package com.example.fitlog.feature.today.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

private val MoodButtonHeight = 32.dp
private val MoodChipGap = 4.dp
private val MoodBarGap = 4.dp
private val MoodChipPressedRadius = 12.dp
private val MoodChipRestRadius = 16.dp

private val MoodSlotIcons = listOf(
    R.drawable.wb_sunny_24px,
    R.drawable.coffee_24px,
    R.drawable.bedtime_24px,
)

@Composable
internal fun MoodBar(
    labels: List<String>,
    selectedMood: String?,
    onToggleMood: (String) -> Unit,
    onOpenCustomMoodDialog: () -> Unit,
    onDisableMoodBar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val moodGroupCd = stringResource(R.string.today_cd_mood_group)
    val moodSettingsCd = stringResource(R.string.today_cd_mood_settings)
    var menuExpanded by remember { mutableStateOf(value = false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(MoodBarGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SingleRowMoodChipsLayout(
            gap = MoodChipGap,
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = moodGroupCd },
        ) {
            labels.forEachIndexed { index, label ->
                MoodChip(
                    label = label,
                    iconRes = MoodSlotIcons[index % MoodSlotIcons.size],
                    selected = selectedMood == label,
                    onClick = { onToggleMood(label) },
                )
            }
        }

        Box {
            Surface(
                modifier = Modifier
                    .size(MoodButtonHeight)
                    .clip(CircleShape)
                    .toggleable(
                        value = menuExpanded,
                        onValueChange = { menuExpanded = it },
                        role = Role.Button,
                    )
                    .semantics {
                        contentDescription = moodSettingsCd
                        stateDescription = if (menuExpanded) "Expanded" else "Collapsed"
                    },
                shape = CircleShape,
                color = if (menuExpanded) scheme.primaryContainer else Color.Transparent,
                contentColor = if (menuExpanded) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.more_vert_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            MoodOptionsMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                onOpenCustomMood = {
                    menuExpanded = false
                    onOpenCustomMoodDialog()
                },
                onDisableMoodBar = {
                    menuExpanded = false
                    onDisableMoodBar()
                },
            )
        }
    }
}

@Composable
private fun MoodChip(
    label: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val containerColorState = animateColorAsState(
        targetValue = if (selected) scheme.tertiaryContainer else scheme.surfaceContainerLow,
        animationSpec = motion.fastEffectsSpec(),
        label = "mood_chip_container",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
        animationSpec = motion.fastEffectsSpec(),
        label = "mood_chip_content",
    )
    val cornerRadiusState = animateDpAsState(
        targetValue = if (isPressed) MoodChipPressedRadius else MoodChipRestRadius,
        animationSpec = motion.fastSpatialSpec(),
        label = "mood_chip_radius",
    )

    Surface(
        modifier = modifier
            .heightIn(min = MoodButtonHeight)
            .graphicsLayer {
                clip = true
                shape = RoundedCornerShape(cornerRadiusState.value)
            }
            .drawBehind {
                drawRect(containerColorState.value)
            }
            .toggleable(
                value = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onValueChange = { onClick() },
            ),
        shape = RectangleShape,
        color = Color.Transparent,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SingleRowMoodChipsLayout(
    gap: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Layout(
        content = content,
        modifier = modifier,
    ) { measurables, constraints ->
        if (measurables.isEmpty()) {
            return@Layout layout(constraints.minWidth, constraints.minHeight) {}
        }

        val count = measurables.size
        val gapPx = gap.roundToPx()
        val totalGapPx = gapPx * (count - 1)
        val hasBoundedWidth = constraints.hasBoundedWidth

        val placeables = if (!hasBoundedWidth) {
            val childConstraints = constraints.copy(minWidth = 0)
            measurables.map { it.measure(childConstraints) }
        } else {
            val availableWidth = (constraints.maxWidth - totalGapPx).coerceAtLeast(0)
            val intrinsicHeights = constraints.maxHeight
            val desiredWidths = IntArray(count) { idx ->
                measurables[idx].maxIntrinsicWidth(intrinsicHeights)
            }
            val totalDesired = desiredWidths.sum()
            if (totalDesired <= availableWidth) {
                val childConstraints = constraints.copy(minWidth = 0, maxWidth = availableWidth)
                measurables.map { it.measure(childConstraints) }
            } else {
                val allocated = allocateSingleRowWidths(desiredWidths, availableWidth)
                measurables.mapIndexed { idx, measurable ->
                    measurable.measure(
                        Constraints(
                            minWidth = 0,
                            maxWidth = allocated[idx].coerceAtLeast(0),
                            minHeight = constraints.minHeight,
                            maxHeight = constraints.maxHeight,
                        ),
                    )
                }
            }
        }

        val layoutWidth = if (hasBoundedWidth) {
            constraints.maxWidth
        } else {
            (placeables.sumOf { it.width } + totalGapPx).coerceAtLeast(constraints.minWidth)
        }
        val layoutHeight = (placeables.maxOfOrNull { it.height } ?: 0).coerceAtLeast(constraints.minHeight)

        layout(layoutWidth, layoutHeight) {
            var x = 0
            placeables.forEach { placeable ->
                val y = (layoutHeight - placeable.height) / 2
                placeable.placeRelative(x, y)
                x += placeable.width + gapPx
            }
        }
    }
}

internal fun allocateSingleRowWidths(desired: IntArray, budget: Int): IntArray {
    val n = desired.size
    if (n == 0) return IntArray(0)
    val safeBudget = budget.coerceAtLeast(0)
    if (desired.sum() <= safeBudget) return desired.copyOf()

    val result = IntArray(n)
    val settled = BooleanArray(n)
    var remainingBudget = safeBudget
    var remainingCount = n

    while (remainingCount > 0) {
        val share = remainingBudget / remainingCount
        var anySettledThisPass = false
        for (i in 0 until n) {
            if (!settled[i] && desired[i] <= share) {
                result[i] = desired[i]
                settled[i] = true
                remainingBudget -= desired[i]
                remainingCount--
                anySettledThisPass = true
            }
        }
        if (!anySettledThisPass) {
            val base = remainingBudget / remainingCount
            var extra = remainingBudget % remainingCount
            for (i in 0 until n) {
                if (!settled[i]) {
                    result[i] = base + if (extra > 0) {
                        extra--
                        1
                    } else {
                        0
                    }
                }
            }
            break
        }
    }
    return result
}

@Composable
private fun MoodOptionsMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onOpenCustomMood: () -> Unit,
    onDisableMoodBar: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme

    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        popupPositionProvider = MenuDefaults.rememberDropdownMenuPopupPositionProvider(
            dropdownMenuAnchorPosition = MenuAnchorPosition.Below,
            offset = DpOffset(0.dp, 8.dp),
        ),
    ) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index = 0, count = 1),
            containerColor = FitLogTokens.colors.noteCanvas,
            modifier = Modifier
                .widthIn(min = 192.dp)
                .width(IntrinsicSize.Max),
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.today_mood_settings),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                onClick = onOpenCustomMood,
                shape = MenuDefaults.itemShape(index = 0, count = 2).shape,
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.tune_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                colors = MenuDefaults.itemColors(
                    textColor = scheme.onSurface,
                    leadingIconColor = scheme.primary,
                ),
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = stringResource(R.string.today_mood_disable),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                onClick = onDisableMoodBar,
                shape = MenuDefaults.itemShape(index = 1, count = 2).shape,
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.visibility_off_24px),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                colors = MenuDefaults.itemColors(
                    textColor = scheme.onSurfaceVariant,
                    leadingIconColor = scheme.onSurfaceVariant,
                ),
            )
        }
    }
}

@Preview(name = "心情栏 - 英文", showBackground = true, widthDp = 360)
@Composable
private fun MoodBarEnglishPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            Surface(
                color = FitLogTokens.colors.card,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                val defaults = stringArrayResource(R.array.mood_preset_1).toList()
                MoodBar(
                    labels = defaults,
                    selectedMood = defaults.first(),
                    onToggleMood = {},
                    onOpenCustomMoodDialog = {},
                    onDisableMoodBar = {},
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

@Preview(name = "心情栏 - 中文窄屏", showBackground = true, widthDp = 360, locale = "zh-rCN")
@Composable
private fun MoodBarChineseNarrowPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            Surface(
                color = FitLogTokens.colors.card,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                val defaults = stringArrayResource(R.array.mood_preset_1).toList()
                MoodBar(
                    labels = defaults,
                    selectedMood = defaults.first(),
                    onToggleMood = {},
                    onOpenCustomMoodDialog = {},
                    onDisableMoodBar = {},
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}

@Preview(name = "心情栏 - 自定义超长文案", showBackground = true, widthDp = 360, locale = "zh-rCN")
@Composable
private fun MoodBarLongCustomPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            Surface(
                color = FitLogTokens.colors.card,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                val custom = listOf("今天超级无敌开心", "一般", "超级无敌累到不行")
                MoodBar(
                    labels = custom,
                    selectedMood = custom.first(),
                    onToggleMood = {},
                    onOpenCustomMoodDialog = {},
                    onDisableMoodBar = {},
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}
