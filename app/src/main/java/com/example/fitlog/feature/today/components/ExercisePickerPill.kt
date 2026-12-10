package com.example.fitlog.feature.today.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorPosition
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import kotlin.math.hypot

private const val MaxSuggestedExercises = 5
private val PillClosedCornerRadius = 20.dp
private val PillOpenCornerRadius = 12.dp

@Composable
internal fun ExercisePickerPill(
    activeExercise: ExerciseEntry,
    isPickerOpen: Boolean,
    suggestedExercises: List<ExerciseDefinition>,
    onSetPickerOpen: (Boolean) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onOpenCustomExerciseDialog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current
    val triggerView = LocalView.current

    val displayedSuggestions = remember(suggestedExercises) {
        suggestedExercises.take(MaxSuggestedExercises)
    }

    var triggerBoundsInWindow by remember { mutableStateOf(Rect.Zero) }
    var isPressSliding by remember { mutableStateOf(false) }
    var hoveredOptionIndex by remember { mutableStateOf<Int?>(null) }
    val optionScreenBounds = remember { mutableStateMapOf<Int, Rect>() }

    val latestPickerOpen by rememberUpdatedState(isPickerOpen)
    val latestSuggested by rememberUpdatedState(displayedSuggestions)
    val latestOnSetPickerOpen by rememberUpdatedState(onSetPickerOpen)
    val latestOnSelectExercise by rememberUpdatedState(onSelectExercise)
    val latestOnOpenCustomDialog by rememberUpdatedState(onOpenCustomExerciseDialog)

    LaunchedEffect(isPickerOpen, displayedSuggestions) {
        if (!isPickerOpen) {
            optionScreenBounds.clear()
            hoveredOptionIndex = null
        } else {
            val maxValidIndex = displayedSuggestions.size
            optionScreenBounds.keys.filter { it > maxValidIndex }.forEach { optionScreenBounds.remove(it) }
        }
    }

    val triggerCorner by animateDpAsState(
        targetValue = if (isPickerOpen || isPressSliding) {
            PillOpenCornerRadius
        } else {
            PillClosedCornerRadius
        },
        animationSpec = motion.fastSpatialSpec(),
        label = "exercise_pill_corner",
    )
    val triggerBg by animateColorAsState(
        targetValue = if (isPickerOpen) {
            scheme.primaryContainer
        } else {
            FitLogTokens.colors.card
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "exercise_pill_bg",
    )
    val triggerFg by animateColorAsState(
        targetValue = if (isPickerOpen) {
            scheme.onPrimaryContainer
        } else {
            scheme.onSurface
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "exercise_pill_fg",
    )
    val triggerIconTint by animateColorAsState(
        targetValue = if (isPickerOpen) {
            scheme.onPrimaryContainer
        } else {
            scheme.primary
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "exercise_pill_icon_tint",
    )

    Box(modifier = modifier) {
        Row(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .widthIn(max = 180.dp)
                .clip(RoundedCornerShape(triggerCorner))
                .background(triggerBg)
                .onGloballyPositioned { coords ->
                    triggerBoundsInWindow = coords.boundsInWindow()
                }
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val wasOpen = latestPickerOpen
                        val downPos = down.position
                        var movedOutsideSlop = false
                        isPressSliding = true
                        hoveredOptionIndex = null
                        if (!wasOpen) {
                            latestOnSetPickerOpen(true)
                        }

                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break

                                if (!change.pressed) {
                                    val finalHover = hoveredOptionIndex
                                    val suggestions = latestSuggested
                                    when {
                                        finalHover != null && finalHover in suggestions.indices -> {
                                            latestOnSelectExercise(suggestions[finalHover])
                                            latestOnSetPickerOpen(false)
                                        }
                                        finalHover == suggestions.size -> {
                                            latestOnSetPickerOpen(false)
                                            latestOnOpenCustomDialog()
                                        }
                                        movedOutsideSlop -> {
                                            latestOnSetPickerOpen(false)
                                        }
                                        wasOpen -> {
                                            latestOnSetPickerOpen(false)
                                        }
                                        else -> {
                                            // Quick tap when closed: keep popup open for tap selection.
                                        }
                                    }
                                    break
                                }

                                val distance = hypot(
                                    (change.position.x - downPos.x).toDouble(),
                                    (change.position.y - downPos.y).toDouble(),
                                ).toFloat()
                                if (distance > touchSlop) {
                                    movedOutsideSlop = true
                                }

                                if (movedOutsideSlop) {
                                    val windowLoc = IntArray(2)
                                    triggerView.getLocationOnScreen(windowLoc)
                                    val pointerScreen = Offset(
                                        x = windowLoc[0] + triggerBoundsInWindow.left + change.position.x,
                                        y = windowLoc[1] + triggerBoundsInWindow.top + change.position.y,
                                    )
                                    val hit = optionScreenBounds.entries.firstOrNull { (_, rect) ->
                                        rect.contains(pointerScreen)
                                    }?.key
                                    if (hit != hoveredOptionIndex) {
                                        hoveredOptionIndex = hit
                                        if (hit != null) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                }
                            }
                        } finally {
                            isPressSliding = false
                            hoveredOptionIndex = null
                        }
                    }
                }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = activeExercise.canonicalName,
                style = MaterialTheme.typography.titleMedium,
                color = triggerFg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                painter = painterResource(R.drawable.unfold_more_24px),
                contentDescription = "选择动作",
                tint = triggerIconTint,
                modifier = Modifier.size(16.dp),
            )
        }

        DropdownMenuPopup(
            expanded = isPickerOpen,
            onDismissRequest = {
                if (!isPressSliding) {
                    onSetPickerOpen(false)
                }
            },
            popupPositionProvider = MenuDefaults.rememberDropdownMenuPopupPositionProvider(
                dropdownMenuAnchorPosition = MenuAnchorPosition.Above,
                offset = DpOffset(0.dp, (-6).dp),
            ),
            properties = PopupProperties(
                focusable = !isPressSliding,
                dismissOnBackPress = true,
                dismissOnClickOutside = !isPressSliding,
            ),
        ) {
            ExercisePickerMenu(
                suggestedExercises = displayedSuggestions,
                activeExerciseId = activeExercise.exerciseId.value,
                hoveredOptionIndex = hoveredOptionIndex,
                onOptionBoundsChanged = { idx, rect ->
                    optionScreenBounds[idx] = rect
                },
                onSelectExercise = { def ->
                    onSelectExercise(def)
                    onSetPickerOpen(false)
                },
                onOpenCustomExerciseDialog = {
                    onSetPickerOpen(false)
                    onOpenCustomExerciseDialog()
                },
            )
        }
    }
}

@Composable
private fun ExercisePickerMenu(
    suggestedExercises: List<ExerciseDefinition>,
    activeExerciseId: String,
    hoveredOptionIndex: Int?,
    onOptionBoundsChanged: (Int, Rect) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onOpenCustomExerciseDialog: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val popupView = LocalView.current
    val hasSuggestions = suggestedExercises.isNotEmpty()
    val groupCount = if (hasSuggestions) 2 else 1

    if (hasSuggestions) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index = 0, count = groupCount),
            containerColor = FitLogTokens.colors.noteCanvas,
            modifier = Modifier.width(224.dp),
        ) {
            suggestedExercises.forEachIndexed { index, definition ->
                val isCurrent = definition.id.value == activeExerciseId
                val isHighlighted = if (hoveredOptionIndex != null) {
                    hoveredOptionIndex == index
                } else {
                    isCurrent
                }

                SelectableDropdownMenuItem(
                    selected = isHighlighted,
                    onClick = { onSelectExercise(definition) },
                    text = {
                        Text(
                            text = definition.canonicalName,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    shapes = MenuDefaults.itemShape(
                        index = index,
                        count = suggestedExercises.size,
                    ),
                    trailingContent = if (isCurrent || hoveredOptionIndex == index) {
                        {
                            Icon(
                                painter = painterResource(R.drawable.check_24px),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    } else {
                        null
                    },
                    colors = MenuDefaults.selectableItemColors(
                        containerColor = FitLogTokens.colors.noteCanvas,
                        textColor = scheme.onSurface,
                        trailingContentColor = scheme.onSurface,
                        selectedContainerColor = scheme.tertiaryContainer,
                        selectedTextColor = scheme.onTertiaryContainer,
                        selectedTrailingContentColor = scheme.onTertiaryContainer,
                    ),
                    modifier = Modifier.onGloballyPositioned { coords ->
                        val loc = IntArray(2)
                        popupView.getLocationOnScreen(loc)
                        val win = coords.boundsInWindow()
                        onOptionBoundsChanged(
                            index,
                            win.translate(loc[0].toFloat(), loc[1].toFloat()),
                        )
                    },
                )
            }
        }

        Spacer(modifier = Modifier.height(MenuDefaults.GroupSpacing))
    }

    val customIndex = suggestedExercises.size
    val isCustomHovered = hoveredOptionIndex == customIndex
    val customGroupIndex = if (hasSuggestions) 1 else 0

    DropdownMenuGroup(
        shapes = MenuDefaults.groupShape(index = customGroupIndex, count = groupCount),
        containerColor = FitLogTokens.colors.noteCanvas,
        modifier = Modifier.width(224.dp),
    ) {
        SelectableDropdownMenuItem(
            selected = isCustomHovered,
            onClick = onOpenCustomExerciseDialog,
            text = {
                Text(
                    text = "自定义",
                    style = MaterialTheme.typography.labelLarge,
                )
            },
            shapes = MenuDefaults.itemShape(index = 0, count = 1),
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.keyboard_24px),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            },
            colors = MenuDefaults.selectableItemColors(
                containerColor = FitLogTokens.colors.noteCanvas,
                textColor = scheme.onSurface,
                leadingIconColor = scheme.onSurfaceVariant,
                selectedContainerColor = scheme.tertiaryContainer,
                selectedTextColor = scheme.onTertiaryContainer,
                selectedLeadingIconColor = scheme.onTertiaryContainer,
            ),
            modifier = Modifier.onGloballyPositioned { coords ->
                val loc = IntArray(2)
                popupView.getLocationOnScreen(loc)
                val win = coords.boundsInWindow()
                onOptionBoundsChanged(
                    customIndex,
                    win.translate(loc[0].toFloat(), loc[1].toFloat()),
                )
            },
        )
    }
}

@Preview(name = "动作选择胶囊", showBackground = true)
@Composable
private fun ExercisePickerPillPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            ExercisePickerPill(
                activeExercise = ExerciseEntry(
                    localId = "ex-1",
                    exerciseId = ExerciseId("dumbbell_flat_bench_press"),
                    canonicalName = "哑铃平板卧推",
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(22.5, basis = WeightBasis.PER_SIDE),
                            sets = 4,
                            reps = RepsSpec.Uniform(10),
                        ),
                    ),
                ),
                isPickerOpen = false,
                suggestedExercises = listOf(
                    ExerciseDefinition(
                        id = ExerciseId("dumbbell_flat_bench_press"),
                        canonicalName = "哑铃平板卧推",
                        defaultBasis = WeightBasis.PER_SIDE,
                    ),
                    ExerciseDefinition(
                        id = ExerciseId("incline_dumbbell_press"),
                        canonicalName = "上斜哑铃卧推",
                        defaultBasis = WeightBasis.PER_SIDE,
                    ),
                ),
                onSetPickerOpen = {},
                onSelectExercise = {},
                onOpenCustomExerciseDialog = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
