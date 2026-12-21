package com.example.fitlog.feature.today.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogPopoverAnchor
import com.example.fitlog.core.ui.components.FitLogPopoverHost
import com.example.fitlog.core.ui.components.FitLogPopoverItemTone
import com.example.fitlog.core.ui.components.FitLogPopoverMenuItem
import com.example.fitlog.core.ui.components.FitLogPopoverPlacement
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow

private sealed interface PickerTarget {
    data class Suggestion(val index: Int) : PickerTarget
    data object OtherExercises : PickerTarget
}

@Composable
internal fun ExercisePickerPill(
    activeExercise: ExerciseEntry,
    isPickerOpen: Boolean,
    suggestedExercises: List<ExerciseDefinition>,
    onSetPickerOpen: (Boolean) -> Unit,
    onSelectExercise: (ExerciseDefinition) -> Unit,
    onSelectOtherExercises: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current

    FitLogPopoverAnchor<PickerTarget>(
        expanded = isPickerOpen,
        onExpandedChange = onSetPickerOpen,
        placement = FitLogPopoverPlacement.AboveStart,
        menuWidth = 240.dp,
        menuMaxHeight = 340.dp,
        menuGap = 4.dp,
        onSelectKey = { target ->
            when (target) {
                is PickerTarget.Suggestion -> {
                    val def = suggestedExercises.getOrNull(target.index)
                    if (def != null) {
                        onSelectExercise(def)
                    }
                }
                PickerTarget.OtherExercises -> onSelectOtherExercises()
            }
        },
        trigger = { anchorModifier ->
            ExercisePickerTrigger(
                canonicalName = activeExercise.canonicalName,
                isHighlighted = false,
                pickerActionDescription = stringResource(R.string.exercise_picker_cd),
                onTogglePicker = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onSetPickerOpen(!isPickerOpen)
                },
                modifier = anchorModifier,
            )
        },
        elevatedTrigger = { onDismiss ->
            ExercisePickerTrigger(
                canonicalName = activeExercise.canonicalName,
                isHighlighted = true,
                pickerActionDescription = stringResource(R.string.exercise_picker_cd),
                onTogglePicker = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onDismiss()
                },
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onDismiss()
                },
            )
        },
        modifier = modifier,
    ) {
        suggestedExercises.forEachIndexed { index, definition ->
            val target = PickerTarget.Suggestion(index)
            val isCurrent = definition.id.value == activeExercise.exerciseId.value
            FitLogPopoverMenuItem(
                key = target,
                label = definition.canonicalName,
                selected = isCurrent,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    onSelectExercise(definition)
                    onSetPickerOpen(false)
                },
            )
        }

        if (suggestedExercises.isNotEmpty()) {
            FitLogDivider(modifier = Modifier.padding(vertical = 4.dp))
        }

        FitLogPopoverMenuItem(
            key = PickerTarget.OtherExercises,
            label = stringResource(R.string.exercise_picker_other_exercises),
            tone = FitLogPopoverItemTone.Accent,
            leadingIcon = {
                Icon(
                    painter = painterResource(R.drawable.tune_24px),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            },
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onSetPickerOpen(false)
                onSelectOtherExercises()
            },
        )
    }
}

@Composable
private fun ExercisePickerTrigger(
    canonicalName: String,
    isHighlighted: Boolean,
    pickerActionDescription: String,
    onTogglePicker: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = FitLogTokens.colors

    val triggerBg = animateColorAsState(
        targetValue = if (isHighlighted) colors.surfaceElevated else colors.keyMuted,
        animationSpec = if (isHighlighted) FitLogMotion.t3EnterSpec() else FitLogMotion.t3ExitSpec(),
        label = "exercise_pill_bg",
    )

    Box(
        modifier = modifier
            .height(KeyboardHeaderControlHeight)
            .widthIn(max = 180.dp)
            .then(
                if (isHighlighted) {
                    Modifier.fitLogShadow(FitLogShadow.TactileKey, CircleShape)
                } else {
                    Modifier
                },
            )
            .clip(CircleShape)
            .drawBehind { drawRect(triggerBg.value) }
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.DropdownList, onClick = onClick)
                } else {
                    Modifier.semantics(mergeDescendants = true) {
                        role = Role.DropdownList
                        onClick(label = pickerActionDescription) {
                            onTogglePicker()
                            true
                        }
                    }
                },
            )
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = canonicalName,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun sampleSuggestedExercises(): List<ExerciseDefinition> = listOf(
    ExerciseDefinition(
        id = ExerciseId("flat_bench_press"),
        canonicalName = "平板杠铃卧推",
        defaultBasis = WeightBasis.TOTAL,
    ),
    ExerciseDefinition(
        id = ExerciseId("incline_dumbbell_press"),
        canonicalName = "上斜哑铃卧推",
        defaultBasis = WeightBasis.PER_SIDE,
    ),
    ExerciseDefinition(
        id = ExerciseId("cable_pushdown"),
        canonicalName = "绳索下压",
        defaultBasis = WeightBasis.TOTAL,
    ),
    ExerciseDefinition(
        id = ExerciseId("seated_cable_row"),
        canonicalName = "坐姿器械划船（宽握）",
        defaultBasis = WeightBasis.TOTAL,
    ),
    ExerciseDefinition(
        id = ExerciseId("parallel_bar_dip"),
        canonicalName = "双杠臂屈伸",
        defaultBasis = WeightBasis.BODYWEIGHT,
    ),
)

@Preview(name = "动作选择胶囊", showBackground = true)
@Composable
private fun ExercisePickerPillPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.dock) {
            ExercisePickerPill(
                activeExercise = ExerciseEntry(
                    localId = "ex-1",
                    exerciseId = ExerciseId("cable_pushdown"),
                    canonicalName = "绳索下压",
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(25.0, basis = WeightBasis.TOTAL),
                            sets = 2,
                            reps = RepsSpec.Uniform(6),
                        ),
                    ),
                ),
                isPickerOpen = false,
                suggestedExercises = sampleSuggestedExercises(),
                onSetPickerOpen = {},
                onSelectExercise = {},
                onSelectOtherExercises = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Preview(name = "动作选择展开态", showBackground = true, widthDp = 390, heightDp = 640)
@Composable
private fun ExercisePickerExpandedPreview() {
    val activeExercise = ExerciseEntry(
        localId = "ex-1",
        exerciseId = ExerciseId("cable_pushdown"),
        canonicalName = "绳索下压",
        groups = listOf(
            SetGroup(
                load = Load.Weighted(25.0, basis = WeightBasis.TOTAL),
                sets = 2,
                reps = RepsSpec.Uniform(6),
            ),
        ),
    )
    val suggestions = sampleSuggestedExercises()
    FitLogTheme {
        FitLogPopoverHost(modifier = Modifier.background(FitLogTokens.colors.paperBg)) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(FitLogTokens.colors.dock)
                    .padding(14.dp),
            ) {
                ExercisePickerPill(
                    activeExercise = activeExercise,
                    isPickerOpen = true,
                    suggestedExercises = suggestions,
                    onSetPickerOpen = {},
                    onSelectExercise = {},
                    onSelectOtherExercises = {},
                )
            }
        }
    }
}
