package com.example.fitlog.feature.today.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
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
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val OuterCardRadius = 20.dp
private val InnerCardRadius = 6.dp
private val ActiveCapsuleRadius = 10.dp
private val InactiveCapsuleRadius = 20.dp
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
) {
    val scheme = MaterialTheme.colorScheme
    var revealedExerciseId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(exercises) {
        if (revealedExerciseId != null && exercises.none { it.localId == revealedExerciseId }) {
            revealedExerciseId = null
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (exercises.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                exercises.forEachIndexed { index, entry ->
                    key(entry.localId) {
                        val isActive = entry.localId == activeExerciseId
                        val isRevealed = revealedExerciseId == entry.localId

                        SwipeableExerciseRow(
                            entry = entry,
                            index = index,
                            total = exercises.size,
                            isActive = isActive,
                            activeGroupIndex = activeGroupIndex,
                            isRevealed = isRevealed,
                            onRevealChanged = { open ->
                                revealedExerciseId = if (open) entry.localId else null
                            },
                            onSelectExercise = {
                                if (revealedExerciseId != null) {
                                    revealedExerciseId = null
                                } else {
                                    onSelectExercise(entry.localId)
                                }
                            },
                            onSelectGroup = { groupIndex ->
                                if (revealedExerciseId != null) {
                                    revealedExerciseId = null
                                } else {
                                    onSelectGroup(entry.localId, groupIndex)
                                }
                            },
                            onRemoveGroup = { groupIndex ->
                                onRemoveGroup(entry.localId, groupIndex)
                            },
                            onDeleteExercise = {
                                revealedExerciseId = null
                                onDeleteExercise(entry.localId)
                            },
                        )
                    }
                }
            }
        }

        FilledTonalButton(
            onClick = {
                revealedExerciseId = null
                onAddExercise()
            },
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = scheme.secondaryContainer,
                contentColor = scheme.onSecondaryContainer,
            ),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.add_24px),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "添加动作",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun SwipeableExerciseRow(
    entry: ExerciseEntry,
    index: Int,
    total: Int,
    isActive: Boolean,
    activeGroupIndex: Int,
    isRevealed: Boolean,
    onRevealChanged: (Boolean) -> Unit,
    onSelectExercise: () -> Unit,
    onSelectGroup: (Int) -> Unit,
    onRemoveGroup: (Int) -> Unit,
    onDeleteExercise: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val revealPx = with(density) { SwipeRevealOffset.toPx() }
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    val targetTopRadius = if (isActive || total <= 1 || index == 0) {
        OuterCardRadius
    } else {
        InnerCardRadius
    }
    val targetBottomRadius = if (isActive || total <= 1 || index == total - 1) {
        OuterCardRadius
    } else {
        InnerCardRadius
    }
    val topRadius by animateDpAsState(
        targetValue = targetTopRadius,
        animationSpec = motion.fastSpatialSpec(),
        label = "exercise_row_top_radius",
    )
    val bottomRadius by animateDpAsState(
        targetValue = targetBottomRadius,
        animationSpec = motion.fastSpatialSpec(),
        label = "exercise_row_bottom_radius",
    )
    val rowShape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius,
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

    val containerColor by animateColorAsState(
        targetValue = if (isActive) {
            scheme.primaryContainer
        } else {
            FitLogTokens.colors.card
        },
        animationSpec = motion.defaultEffectsSpec(),
        label = "exercise_row_container",
    )
    val titleColor by animateColorAsState(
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
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(rowShape),
    ) {
        FilledTonalButton(
            onClick = onDeleteExercise,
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
                .semantics { contentDescription = "删除 ${entry.canonicalName}" },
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
                    text = "删除",
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .clip(rowShape)
                .background(containerColor)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = draggableState,
                    onDragStopped = { velocity ->
                        val shouldReveal = offsetX.value < -revealPx * 0.45f || velocity < -600f
                        onRevealChanged(shouldReveal)
                        scope.launch {
                            offsetX.animateTo(
                                targetValue = if (shouldReveal) -revealPx else 0f,
                                animationSpec = motion.defaultSpatialSpec(),
                            )
                        }
                    },
                )
                .clickable(onClick = onSelectExercise)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = entry.canonicalName,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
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

@OptIn(ExperimentalFoundationApi::class)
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

    val cornerRadius by animateDpAsState(
        targetValue = if (isGroupActive) ActiveCapsuleRadius else InactiveCapsuleRadius,
        animationSpec = motion.fastSpatialSpec(),
        label = "set_group_capsule_radius",
    )
    val backgroundColor by animateColorAsState(
        targetValue = when {
            isGroupActive -> scheme.primary
            isRowActive -> FitLogTokens.colors.noteCanvas
            else -> FitLogTokens.colors.cardInset
        },
        animationSpec = motion.defaultEffectsSpec(),
        label = "set_group_capsule_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = when {
            isGroupActive -> scheme.onPrimary
            isRowActive -> scheme.onPrimaryContainer
            else -> scheme.onSurface
        },
        animationSpec = motion.defaultEffectsSpec(),
        label = "set_group_capsule_fg",
    )

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(backgroundColor)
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
        Text(
            text = DiaryMarkdownFormatter.formatSetGroupCapsule(group),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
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
