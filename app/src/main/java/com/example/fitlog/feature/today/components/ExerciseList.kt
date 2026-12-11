package com.example.fitlog.feature.today.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.markdown.DiaryMarkdownFormatter
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.TABULAR_FIGURES
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val OuterCardRadius = 20.dp
private val InnerCardRadius = 6.dp
private val SwipeDeleteActionWidth = 80.dp
private val SwipeRevealOffset = 84.dp

@Composable
fun ExerciseList(
    exercises: List<ExerciseEntry>,
    activeExerciseId: String?,
    activeGroupIndex: Int,
    onSelectExercise: (String) -> Unit,
    onSelectGroup: (String, Int) -> Unit,
    onRemoveGroup: (String, Int) -> Unit,
    onDeleteExercise: (String) -> Unit,
    onAddExercise: () -> Unit,
    modifier: Modifier = Modifier,
    activeRowModifier: Modifier = Modifier,
    addButtonModifier: Modifier = Modifier,
    revealedExerciseId: String? = null,
    onRevealedExerciseIdChange: (String?) -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        exercises.forEachIndexed { index, entry ->
            key(entry.localId) {
                val isActive = entry.localId == activeExerciseId
                val isRevealed = revealedExerciseId == entry.localId

                SwipeableExerciseRow(
                    entry = entry,
                    index = index,
                    isActive = isActive,
                    activeGroupIndex = activeGroupIndex,
                    isRevealed = isRevealed,
                    onRevealChanged = { open ->
                        onRevealedExerciseIdChange(if (open) entry.localId else null)
                    },
                    onSelectExercise = {
                        if (revealedExerciseId != null) {
                            onRevealedExerciseIdChange(null)
                        } else {
                            onSelectExercise(entry.localId)
                        }
                    },
                    onSelectGroup = { groupIndex ->
                        if (revealedExerciseId != null) {
                            onRevealedExerciseIdChange(null)
                        } else {
                            onSelectGroup(entry.localId, groupIndex)
                        }
                    },
                    onRemoveGroup = { groupIndex ->
                        onRemoveGroup(entry.localId, groupIndex)
                    },
                    onDeleteExercise = {
                        onRevealedExerciseIdChange(null)
                        onDeleteExercise(entry.localId)
                    },
                    modifier = if (isActive) activeRowModifier else Modifier,
                )
            }
        }

        AddExerciseButton(
            isEmpty = exercises.isEmpty(),
            onClick = {
                onRevealedExerciseIdChange(null)
                onAddExercise()
            },
            modifier = addButtonModifier,
        )
    }
}

@Composable
private fun AddExerciseButton(
    isEmpty: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val addTopRadius = animateDpAsState(
        targetValue = if (isEmpty) OuterCardRadius else InnerCardRadius,
        animationSpec = motion.fastSpatialSpec(),
        label = "add_exercise_row_top_radius",
    )

    FilledTonalButton(
        onClick = onClick,
        shapes = ButtonDefaults.shapes(
            shape = RectangleShape,
            pressedShape = RoundedCornerShape(InnerCardRadius),
        ),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = scheme.secondaryContainer.copy(alpha = 0.7f),
            contentColor = scheme.onSecondaryContainer,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .graphicsLayer {
                clip = true
                shape = RoundedCornerShape(
                    topStart = addTopRadius.value,
                    topEnd = addTopRadius.value,
                    bottomStart = OuterCardRadius,
                    bottomEnd = OuterCardRadius,
                )
            },
    ) {
        Icon(
            painter = painterResource(R.drawable.add_24px),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.today_add_exercise),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun SwipeableExerciseRow(
    entry: ExerciseEntry,
    index: Int,
    isActive: Boolean,
    activeGroupIndex: Int,
    isRevealed: Boolean,
    onRevealChanged: (Boolean) -> Unit,
    onSelectExercise: () -> Unit,
    onSelectGroup: (Int) -> Unit,
    onRemoveGroup: (Int) -> Unit,
    onDeleteExercise: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val revealPx = with(density) { SwipeRevealOffset.toPx() }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val targetTopRadius = if (index == 0) {
        OuterCardRadius
    } else {
        InnerCardRadius
    }
    val topRadius = animateDpAsState(
        targetValue = targetTopRadius,
        animationSpec = motion.fastSpatialSpec(),
        label = "exercise_row_top_radius",
    )

    LaunchedEffect(isRevealed, revealPx) {
        val target = if (isRevealed) -revealPx else 0f
        if (offsetX.value != target) {
            offsetX.animateTo(
                targetValue = target,
                animationSpec = motion.defaultSpatialSpec(),
            )
        }
    }

    val containerColor = animateColorAsState(
        targetValue = if (isActive) {
            scheme.primaryContainer
        } else {
            FitLogTokens.colors.card
        },
        animationSpec = motion.defaultEffectsSpec(),
        label = "exercise_row_container",
    )
    val titleColor = animateColorAsState(
        targetValue = if (isActive) {
            scheme.onPrimaryContainer
        } else {
            scheme.onSurface
        },
        animationSpec = motion.defaultEffectsSpec(),
        label = "exercise_row_title",
    )

    val draggableState = rememberDraggableState { delta ->
        scope.launch {
            val next = (offsetX.value + delta).coerceIn(-revealPx, 0f)
            offsetX.snapTo(next)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .graphicsLayer {
                clip = true
                shape = RoundedCornerShape(
                    topStart = topRadius.value,
                    topEnd = topRadius.value,
                    bottomStart = InnerCardRadius,
                    bottomEnd = InnerCardRadius,
                )
            },
    ) {
        val deleteDescription = stringResource(R.string.today_cd_delete_exercise, entry.canonicalName)
        FilledTonalButton(
            onClick = onDeleteExercise,
            enabled = isRevealed,
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = scheme.errorContainer,
                contentColor = scheme.onErrorContainer,
            ),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(SwipeDeleteActionWidth)
                .fillMaxHeight()
                .then(
                    if (isRevealed) {
                        Modifier.semantics { contentDescription = deleteDescription }
                    } else {
                        Modifier.clearAndSetSemantics {}
                    },
                ),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.delete_24px),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.common_delete),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .graphicsLayer {
                    clip = true
                    shape = RoundedCornerShape(
                        topStart = topRadius.value,
                        topEnd = topRadius.value,
                        bottomStart = InnerCardRadius,
                        bottomEnd = InnerCardRadius,
                    )
                }
                .drawBehind { drawRect(containerColor.value) }
                .semantics {
                    customActions = listOf(
                        CustomAccessibilityAction(label = deleteDescription) {
                            onDeleteExercise()
                            true
                        },
                    )
                }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = draggableState,
                    onDragStopped = { velocity ->
                        val shouldReveal = offsetX.value < -revealPx * 0.45f || velocity < -600f
                        if (shouldReveal != isRevealed) {
                            onRevealChanged(shouldReveal)
                        } else {
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = if (shouldReveal) -revealPx else 0f,
                                    animationSpec = motion.defaultSpatialSpec(),
                                )
                            }
                        }
                    },
                )
                .clickable(onClick = onSelectExercise)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BasicText(
                text = entry.canonicalName,
                style = MaterialTheme.typography.titleMedium,
                color = { titleColor.value },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                entry.groups.forEachIndexed { groupIndex, group ->
                    SetGroupCapsule(
                        group = group,
                        isRowActive = isActive,
                        isGroupActive = isActive && groupIndex == activeGroupIndex,
                        canDelete = entry.groups.size > 1,
                        onClick = { onSelectGroup(groupIndex) },
                        onLongPressDelete = { onRemoveGroup(groupIndex) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SetGroupCapsule(
    group: SetGroup,
    isRowActive: Boolean,
    isGroupActive: Boolean,
    canDelete: Boolean,
    onClick: () -> Unit,
    onLongPressDelete: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val haptic = LocalHapticFeedback.current

    val backgroundColor = animateColorAsState(
        targetValue = when {
            isGroupActive -> scheme.secondary
            isRowActive -> FitLogTokens.colors.noteCanvas.copy(alpha = 0.65f)
            else -> FitLogTokens.colors.cardInset
        },
        animationSpec = motion.defaultEffectsSpec(),
        label = "set_group_capsule_bg",
    )
    val contentColor = animateColorAsState(
        targetValue = when {
            isGroupActive -> scheme.onSecondary
            isRowActive -> scheme.onPrimaryContainer
            else -> scheme.onSurface
        },
        animationSpec = motion.defaultEffectsSpec(),
        label = "set_group_capsule_fg",
    )

    Box(
        modifier = Modifier
            .clip(CircleShape)
            .drawBehind { drawRect(backgroundColor.value) }
            .combinedClickable(
                onClick = onClick,
                onLongClick = if (canDelete) {
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressDelete()
                    }
                } else {
                    null
                },
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = formatSetGroupCapsule(group),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TABULAR_FIGURES),
            color = { contentColor.value },
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun formatSetGroupCapsule(group: SetGroup): String {
    val loadPrefix = when (val load = group.load) {
        Load.Bodyweight -> stringResource(R.string.exercise_load_bodyweight_short)
        is Load.Weighted -> {
            val unitSuffix = stringResource(
                when (load.unit) {
                    WeightUnit.KG -> R.string.exercise_unit_kg
                    WeightUnit.LB -> R.string.exercise_unit_lb
                },
            )
            val weightText = stringResource(
                R.string.exercise_capsule_weight,
                DiaryMarkdownFormatter.formatNumber(load.amount),
                unitSuffix,
            )
            when (load.basis) {
                WeightBasis.TOTAL -> weightText
                WeightBasis.PER_SIDE -> stringResource(R.string.exercise_capsule_per_side, weightText)
                WeightBasis.ADDED, WeightBasis.BODYWEIGHT -> {
                    if (load.amount <= 0.0) {
                        stringResource(R.string.exercise_load_bodyweight_short)
                    } else {
                        stringResource(R.string.exercise_capsule_added_bw, weightText)
                    }
                }
                WeightBasis.ASSISTED -> stringResource(R.string.exercise_capsule_assisted, weightText)
            }
        }
    }
    val repsCountText = when (val reps = group.reps) {
        is RepsSpec.Uniform -> reps.reps.toString()
        is RepsSpec.PerSet -> reps.counts.joinToString("/")
    }
    val repsPart = stringResource(R.string.exercise_capsule_reps_sets, repsCountText, group.sets)
    return if (loadPrefix.isEmpty()) {
        repsPart
    } else {
        stringResource(R.string.exercise_capsule_format, loadPrefix, repsPart)
    }
}

@Preview(showBackground = true)
@Composable
private fun ExerciseListPreview() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = FitLogTokens.colors.page) {
            ExerciseList(
                exercises = listOf(
                    ExerciseEntry(
                        localId = "ex-1",
                        exerciseId = ExerciseId("dumbbell_flat_bench_press"),
                        canonicalName = "哑铃平板卧推",
                        groups = listOf(
                            SetGroup(
                                load = Load.Weighted(
                                    amount = 20.0,
                                    unit = WeightUnit.KG,
                                    basis = WeightBasis.PER_SIDE,
                                ),
                                sets = 4,
                                reps = RepsSpec.Uniform(10),
                            ),
                            SetGroup(
                                load = Load.Weighted(
                                    amount = 22.5,
                                    unit = WeightUnit.KG,
                                    basis = WeightBasis.PER_SIDE,
                                ),
                                sets = 2,
                                reps = RepsSpec.PerSet(listOf(8, 7)),
                            ),
                        ),
                    ),
                    ExerciseEntry(
                        localId = "ex-2",
                        exerciseId = ExerciseId("incline_barbell_bench_press"),
                        canonicalName = "上斜杠铃卧推",
                        groups = listOf(
                            SetGroup(
                                load = Load.Weighted(
                                    amount = 60.0,
                                    unit = WeightUnit.KG,
                                    basis = WeightBasis.TOTAL,
                                ),
                                sets = 3,
                                reps = RepsSpec.Uniform(10),
                            ),
                        ),
                    ),
                    ExerciseEntry(
                        localId = "ex-3",
                        exerciseId = ExerciseId("parallel_bar_dip"),
                        canonicalName = "双杠臂屈伸",
                        groups = listOf(
                            SetGroup(
                                load = Load.Bodyweight,
                                sets = 4,
                                reps = RepsSpec.Uniform(12),
                            ),
                        ),
                    ),
                ),
                activeExerciseId = "ex-1",
                activeGroupIndex = 1,
                onSelectExercise = {},
                onSelectGroup = { _, _ -> },
                onRemoveGroup = { _, _ -> },
                onDeleteExercise = {},
                onAddExercise = {},
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}
