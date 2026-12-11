package com.example.fitlog.feature.today.components

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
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
private const val DismissReopenGuardMs = 200L
private val PillClosedCornerRadius = 20.dp
private val PillOpenCornerRadius = 12.dp

private sealed interface PickerTarget {
    data class Suggestion(val index: Int) : PickerTarget
    data object Custom : PickerTarget
}

private sealed interface PillGestureState {
    data object Idle : PillGestureState
    data class Pressed(val wasOpen: Boolean) : PillGestureState
    data class Sliding(val hovered: PickerTarget? = null) : PillGestureState
}

private class PillPointerTrackers {
    var triggerBoundsInWindow: Rect = Rect.Zero
    var lastDismissUptimeMs: Long = 0L
    val optionScreenBounds: HashMap<PickerTarget, Rect> = HashMap()
    val windowLocation: IntArray = IntArray(2)
}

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
    val haptic = LocalHapticFeedback.current
    val triggerView = LocalView.current

    val displayedSuggestions = remember(suggestedExercises) {
        suggestedExercises.take(MaxSuggestedExercises)
    }

    val trackers = remember { PillPointerTrackers() }
    var gestureState by remember { mutableStateOf<PillGestureState>(PillGestureState.Idle) }

    val isPressSliding = gestureState !is PillGestureState.Idle
    val hoveredTarget = (gestureState as? PillGestureState.Sliding)?.hovered

    val latestPickerOpen by rememberUpdatedState(isPickerOpen)
    val latestSuggested by rememberUpdatedState(displayedSuggestions)
    val latestOnSetPickerOpen by rememberUpdatedState(onSetPickerOpen)
    val latestOnSelectExercise by rememberUpdatedState(onSelectExercise)
    val latestOnOpenCustomDialog by rememberUpdatedState(onOpenCustomExerciseDialog)

    SideEffect(isPickerOpen, displayedSuggestions) {
        if (!isPickerOpen) {
            trackers.optionScreenBounds.clear()
            if (gestureState is PillGestureState.Sliding) {
                gestureState = PillGestureState.Idle
            }
        } else {
            trackers.optionScreenBounds.keys.retainAll { target ->
                target !is PickerTarget.Suggestion || target.index in displayedSuggestions.indices
            }
        }
    }

    Box(modifier = modifier) {
        val pickerActionDescription = stringResource(R.string.exercise_picker_cd)
        ExercisePickerTrigger(
            canonicalName = activeExercise.canonicalName,
            isPickerOpen = isPickerOpen,
            isPressSliding = isPressSliding,
            pickerActionDescription = pickerActionDescription,
            onTogglePicker = {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                latestOnSetPickerOpen(!latestPickerOpen)
            },
            onTriggerBoundsChanged = { bounds ->
                trackers.triggerBoundsInWindow = bounds
            },
            gestureModifier = Modifier.pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (
                        !latestPickerOpen &&
                        SystemClock.uptimeMillis() - trackers.lastDismissUptimeMs < DismissReopenGuardMs
                    ) {
                        down.consume()
                        return@awaitEachGesture
                    }
                    val wasOpen = latestPickerOpen
                    val downPos = down.position
                    gestureState = PillGestureState.Pressed(wasOpen = wasOpen)
                    if (!wasOpen) {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        latestOnSetPickerOpen(true)
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: event.changes.firstOrNull()
                                ?: break

                            if (!change.pressed) {
                                when (val finalState = gestureState) {
                                    is PillGestureState.Sliding -> when (val target = finalState.hovered) {
                                        is PickerTarget.Suggestion -> {
                                            val def = latestSuggested.getOrNull(target.index)
                                            if (def != null) {
                                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                                latestOnSelectExercise(def)
                                            }
                                            latestOnSetPickerOpen(false)
                                        }
                                        PickerTarget.Custom -> {
                                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            latestOnSetPickerOpen(false)
                                            latestOnOpenCustomDialog()
                                        }
                                        null -> latestOnSetPickerOpen(false)
                                    }
                                    is PillGestureState.Pressed -> {
                                        if (finalState.wasOpen) {
                                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            latestOnSetPickerOpen(false)
                                        }
                                    }
                                    PillGestureState.Idle -> Unit
                                }
                                change.consume()
                                break
                            }

                            val distance = hypot(
                                (change.position.x - downPos.x).toDouble(),
                                (change.position.y - downPos.y).toDouble(),
                            ).toFloat()
                            if (gestureState is PillGestureState.Pressed && distance > touchSlop) {
                                gestureState = PillGestureState.Sliding(hovered = null)
                            }

                            val slidingState = gestureState as? PillGestureState.Sliding
                            if (slidingState != null) {
                                change.consume()
                                val windowLoc = trackers.windowLocation
                                triggerView.getLocationOnScreen(windowLoc)
                                val pointerScreen = Offset(
                                    x = windowLoc[0] + trackers.triggerBoundsInWindow.left + change.position.x,
                                    y = windowLoc[1] + trackers.triggerBoundsInWindow.top + change.position.y,
                                )
                                val hit = trackers.optionScreenBounds.entries.firstOrNull { (_, rect) ->
                                    rect.contains(pointerScreen)
                                }?.key
                                if (hit != slidingState.hovered) {
                                    gestureState = PillGestureState.Sliding(hovered = hit)
                                    if (hit != null) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                        }
                    } finally {
                        gestureState = PillGestureState.Idle
                    }
                }
            },
        )

        DropdownMenuPopup(
            expanded = isPickerOpen,
            onDismissRequest = {
                if (!isPressSliding) {
                    trackers.lastDismissUptimeMs = SystemClock.uptimeMillis()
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
                hoveredTarget = hoveredTarget,
                onOptionBoundsChanged = { target, rect ->
                    trackers.optionScreenBounds[target] = rect
                },
                onSelectExercise = { def ->
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onSelectExercise(def)
                    onSetPickerOpen(false)
                },
                onOpenCustomExerciseDialog = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSetPickerOpen(false)
                    onOpenCustomExerciseDialog()
                },
            )
        }
    }
}

@Composable
private fun ExercisePickerTrigger(
    canonicalName: String,
    isPickerOpen: Boolean,
    isPressSliding: Boolean,
    pickerActionDescription: String,
    onTogglePicker: () -> Unit,
    onTriggerBoundsChanged: (Rect) -> Unit,
    gestureModifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val isDark = scheme.surface.luminance() < 0.5f
    val closedContainerColor = if (isDark) scheme.surfaceContainerHigh else scheme.surfaceContainerLowest

    val triggerCornerState = animateDpAsState(
        targetValue = if (isPickerOpen || isPressSliding) {
            PillOpenCornerRadius
        } else {
            PillClosedCornerRadius
        },
        animationSpec = motion.fastSpatialSpec(),
        label = "exercise_pill_corner",
    )
    val triggerBgState = animateColorAsState(
        targetValue = if (isPickerOpen) {
            scheme.primaryContainer
        } else {
            closedContainerColor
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
            scheme.onSurfaceVariant
        },
        animationSpec = motion.fastEffectsSpec(),
        label = "exercise_pill_icon_tint",
    )

    Row(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .widthIn(max = 180.dp)
            .graphicsLayer {
                clip = true
                shape = RoundedCornerShape(triggerCornerState.value)
            }
            .drawBehind {
                drawRect(triggerBgState.value)
            }
            .semantics(mergeDescendants = true) {
                role = Role.DropdownList
                onClick(label = pickerActionDescription) {
                    onTogglePicker()
                    true
                }
            }
            .onPlaced { coords ->
                onTriggerBoundsChanged(coords.boundsInWindow())
            }
            .then(gestureModifier)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = canonicalName,
            style = MaterialTheme.typography.titleMedium,
            color = triggerFg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(
            painter = painterResource(R.drawable.unfold_more_24px),
            contentDescription = pickerActionDescription,
            tint = triggerIconTint,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ExercisePickerMenu(
    suggestedExercises: List<ExerciseDefinition>,
    activeExerciseId: String,
    hoveredTarget: PickerTarget?,
    onOptionBoundsChanged: (PickerTarget, Rect) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onOpenCustomExerciseDialog: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val popupView = LocalView.current
    val popupWindowLocation = remember { IntArray(2) }
    val hasSuggestions = suggestedExercises.isNotEmpty()
    val groupCount = if (hasSuggestions) 2 else 1

    if (hasSuggestions) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(index = 0, count = groupCount),
            containerColor = FitLogTokens.colors.noteCanvas,
            modifier = Modifier.width(224.dp),
        ) {
            suggestedExercises.forEachIndexed { index, definition ->
                val target = PickerTarget.Suggestion(index)
                val isCurrent = definition.id.value == activeExerciseId
                val isHighlighted = if (hoveredTarget != null) {
                    hoveredTarget == target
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
                    trailingContent = if (isCurrent || hoveredTarget == target) {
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
                    modifier = Modifier.onPlaced { coords ->
                        popupView.getLocationOnScreen(popupWindowLocation)
                        val win = coords.boundsInWindow()
                        onOptionBoundsChanged(
                            target,
                            win.translate(popupWindowLocation[0].toFloat(), popupWindowLocation[1].toFloat()),
                        )
                    },
                )
            }
        }

        Spacer(modifier = Modifier.height(MenuDefaults.GroupSpacing))
    }

    val isCustomHovered = hoveredTarget == PickerTarget.Custom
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
                    text = stringResource(R.string.common_custom),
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
            modifier = Modifier.onPlaced { coords ->
                popupView.getLocationOnScreen(popupWindowLocation)
                val win = coords.boundsInWindow()
                onOptionBoundsChanged(
                    PickerTarget.Custom,
                    win.translate(popupWindowLocation[0].toFloat(), popupWindowLocation[1].toFloat()),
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
