package com.example.fitlog.feature.today.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogCardActionRow
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.DiaryTransitionSource
import com.example.fitlog.core.ui.components.FitLogInactiveCapsulesSummary
import com.example.fitlog.core.ui.components.FitLogRollingNumberText
import com.example.fitlog.core.ui.components.FitLogSharedKeys
import com.example.fitlog.core.ui.components.SwipeToDeleteRow
import com.example.fitlog.core.ui.components.fitLogLeadingAccentBar
import com.example.fitlog.core.ui.components.fitLogSharedContainerBounds
import com.example.fitlog.core.ui.components.fitLogSharedTextBounds
import com.example.fitlog.core.ui.format.aggregateDisplayCapsules
import com.example.fitlog.core.ui.format.formatLoadLabel
import com.example.fitlog.core.ui.format.formatSetsRepsLabel
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular

private const val PillPressedScale = 0.95f

@Composable
fun ExerciseDatabaseCard(
    exercises: List<ExerciseEntry>,
    activeExerciseId: String?,
    activeGroupIndex: Int,
    onSelectExercise: (String) -> Unit,
    onSelectGroup: (String, Int) -> Unit,
    onRemoveGroup: (String, Int) -> Unit,
    onDeleteExercise: (String) -> Unit,
    onAddExercise: () -> Unit,
    modifier: Modifier = Modifier,
    activeExerciseModifier: Modifier = Modifier,
    addButtonModifier: Modifier = Modifier,
    sharedTransitionDate: DiaryDate? = null,
    sharedTransitionSource: DiaryTransitionSource = DiaryTransitionSource.Home,
    swipeEnabled: Boolean = true,
    showAddRow: Boolean = true,
) {
    FitLogCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            exercises.forEachIndexed { index, entry ->
                key(entry.localId) {
                    val isActive = entry.localId == activeExerciseId
                    val deleteDescription = stringResource(
                        R.string.today_cd_delete_exercise,
                        entry.canonicalName,
                    )
                    val nameModifier = if (sharedTransitionDate != null) {
                        Modifier.fitLogSharedTextBounds(
                            FitLogSharedKeys.ExerciseName(
                                dateIso = sharedTransitionDate.iso,
                                index = index,
                                source = sharedTransitionSource,
                            ),
                        )
                    } else {
                        Modifier
                    }
                    val capsuleModifier = if (sharedTransitionDate != null) {
                        Modifier.fitLogSharedContainerBounds(
                            key = FitLogSharedKeys.ExerciseCapsule(
                                dateIso = sharedTransitionDate.iso,
                                index = index,
                                source = sharedTransitionSource,
                            ),
                            shape = CircleShape,
                        )
                    } else {
                        Modifier
                    }

                    SwipeToDeleteRow(
                        deleteDescription = deleteDescription,
                        onDelete = { onDeleteExercise(entry.localId) },
                        enabled = swipeEnabled,
                        modifier = if (isActive) activeExerciseModifier else Modifier,
                    ) {
                        ExerciseRowContent(
                            entry = entry,
                            isActive = isActive,
                            activeGroupIndex = if (isActive) activeGroupIndex else -1,
                            onSelectExercise = { onSelectExercise(entry.localId) },
                            onSelectGroup = { groupIndex -> onSelectGroup(entry.localId, groupIndex) },
                            onRemoveGroup = { groupIndex -> onRemoveGroup(entry.localId, groupIndex) },
                            nameModifier = nameModifier,
                            capsuleModifier = capsuleModifier,
                        )
                    }

                    if (showAddRow || index < exercises.lastIndex) {
                        FitLogDivider()
                    }
                }
            }

            if (showAddRow) {
                FitLogCardActionRow(
                    label = stringResource(R.string.today_add_exercise),
                    onClick = onAddExercise,
                    modifier = addButtonModifier,
                )
            }
        }
    }
}

@Composable
private fun ExerciseRowContent(
    entry: ExerciseEntry,
    isActive: Boolean,
    activeGroupIndex: Int,
    onSelectExercise: () -> Unit,
    onSelectGroup: (Int) -> Unit,
    onRemoveGroup: (Int) -> Unit,
    nameModifier: Modifier = Modifier,
    capsuleModifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val displayCapsules = remember(entry.groups) { aggregateDisplayCapsules(entry.groups) }
    val activeTransition = updateTransition(
        targetState = isActive,
        label = "exercise_row_active",
    )

    val indicatorScaleY = activeTransition.animateFloat(
        transitionSpec = { FitLogMotion.t2FloatSpec() },
        label = "active_indicator_scale",
    ) { active -> if (active) 1f else 0f }

    val indicatorAlpha = activeTransition.animateFloat(
        transitionSpec = { FitLogMotion.t3EnterSpec() },
        label = "active_indicator_alpha",
    ) { active -> if (active) 1f else 0f }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .fitLogLeadingAccentBar(
                color = colors.primary,
                alpha = { indicatorAlpha.value },
                scaleY = { indicatorScaleY.value },
            )
            .toggleable(
                value = isActive,
                onValueChange = { onSelectExercise() },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = entry.canonicalName,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .then(nameModifier),
            )

            activeTransition.AnimatedVisibility(
                visible = { active -> !active && displayCapsules.isNotEmpty() },
                enter = fadeIn(FitLogMotion.t3EnterSpec()),
                exit = fadeOut(FitLogMotion.t3ExitSpec()),
            ) {
                if (displayCapsules.isNotEmpty()) {
                    FitLogInactiveCapsulesSummary(
                        displayCapsules = displayCapsules,
                        primaryCapsuleModifier = capsuleModifier,
                    )
                }
            }
        }

        activeTransition.AnimatedVisibility(
            visible = { active -> active },
            enter = fadeIn(FitLogMotion.t2EnterSpec()) +
                expandVertically(FitLogMotion.t2SizeSpec()),
            exit = fadeOut(FitLogMotion.t2ExitSpec()) +
                shrinkVertically(FitLogMotion.t2SizeSpec()),
        ) {
            FlowRow(
                modifier = Modifier.padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                entry.groups.forEachIndexed { groupIndex, group ->
                    SetGroupPill(
                        group = group,
                        isSelected = groupIndex == activeGroupIndex,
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
private fun SetGroupPill(
    group: SetGroup,
    isSelected: Boolean,
    canDelete: Boolean,
    onClick: () -> Unit,
    onLongPressDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale = animateFloatAsState(
        targetValue = if (isPressed) PillPressedScale else 1f,
        animationSpec = FitLogMotion.t3EnterSpec(),
        label = "set_group_pill_press_scale",
    )

    val selectionTransition = updateTransition(
        targetState = isSelected,
        label = "set_group_pill_selection",
    )
    val backgroundColor = selectionTransition.animateColor(
        transitionSpec = { FitLogMotion.t3EnterSpec() },
        label = "set_group_pill_bg",
    ) { selected -> if (selected) colors.primarySoft else colors.stone }
    val loadColor = selectionTransition.animateColor(
        transitionSpec = { FitLogMotion.t3EnterSpec() },
        label = "set_group_pill_load_color",
    ) { selected -> if (selected) scheme.onPrimaryContainer else colors.ink }
    val repsColor = selectionTransition.animateColor(
        transitionSpec = { FitLogMotion.t3EnterSpec() },
        label = "set_group_pill_reps_color",
    ) { selected -> if (selected) scheme.onPrimaryContainer else colors.inkSub }

    val loadLabel = formatLoadLabel(group.load)
    val setsRepsLabel = formatSetsRepsLabel(group)
    val labelStyle = MaterialTheme.typography.labelMedium.tabular
    val deleteLabel = if (canDelete) stringResource(R.string.common_delete) else null

    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .graphicsLayer {
                val scale = pressScale.value
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .drawBehind { drawRect(backgroundColor.value) }
            .semantics { selected = isSelected }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
                onLongClickLabel = deleteLabel,
                onLongClick = if (canDelete) onLongPressDelete else null,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (loadLabel.isNotEmpty()) {
            FitLogRollingNumberText(
                text = loadLabel,
                style = labelStyle.copy(fontWeight = FontWeight.SemiBold),
                color = { loadColor.value },
            )
        }
        FitLogRollingNumberText(
            text = setsRepsLabel,
            style = labelStyle.copy(fontWeight = FontWeight.Normal),
            color = { repsColor.value },
        )
    }
}

@Preview(name = "动作卡片 - 浅色阅读态", showBackground = true, locale = "zh-rCN")
@Composable
private fun ExerciseDatabaseCardReadingPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            ExerciseDatabaseCard(
                exercises = sampleExercises(),
                activeExerciseId = null,
                activeGroupIndex = 0,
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

@Preview(name = "动作卡片 - 浅色编辑态", showBackground = true, locale = "zh-rCN")
@Composable
private fun ExerciseDatabaseCardPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            ExerciseDatabaseCard(
                exercises = sampleExercises(),
                activeExerciseId = "ex-3",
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

@Preview(
    name = "动作卡片 - 暗色编辑态",
    showBackground = true,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun ExerciseDatabaseCardDarkPreview() {
    FitLogTheme(darkTheme = true) {
        Surface(color = FitLogTokens.colors.paperBg) {
            ExerciseDatabaseCard(
                exercises = sampleExercises(),
                activeExerciseId = "ex-3",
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

private fun sampleExercises(): List<ExerciseEntry> = listOf(
    ExerciseEntry(
        localId = "ex-1",
        exerciseId = ExerciseId("barbell_flat_bench_press"),
        canonicalName = "平板杠铃卧推",
        groups = listOf(
            SetGroup(
                load = Load.Weighted(
                    amount = 60.0,
                    unit = WeightUnit.KG,
                    basis = WeightBasis.TOTAL,
                ),
                sets = 4,
                reps = RepsSpec.Uniform(8),
            ),
        ),
    ),
    ExerciseEntry(
        localId = "ex-2",
        exerciseId = ExerciseId("incline_dumbbell_press"),
        canonicalName = "上斜哑铃卧推",
        groups = listOf(
            SetGroup(
                load = Load.Weighted(
                    amount = 22.5,
                    unit = WeightUnit.KG,
                    basis = WeightBasis.PER_SIDE,
                ),
                sets = 2,
                reps = RepsSpec.Uniform(8),
            ),
            SetGroup(
                load = Load.Weighted(
                    amount = 22.5,
                    unit = WeightUnit.KG,
                    basis = WeightBasis.PER_SIDE,
                ),
                sets = 2,
                reps = RepsSpec.Uniform(7),
            ),
        ),
    ),
    ExerciseEntry(
        localId = "ex-3",
        exerciseId = ExerciseId("triceps_pushdown"),
        canonicalName = "绳索下压",
        groups = listOf(
            SetGroup(
                load = Load.Weighted(
                    amount = 20.0,
                    unit = WeightUnit.KG,
                    basis = WeightBasis.TOTAL,
                ),
                sets = 2,
                reps = RepsSpec.Uniform(8),
            ),
            SetGroup(
                load = Load.Weighted(
                    amount = 25.0,
                    unit = WeightUnit.KG,
                    basis = WeightBasis.TOTAL,
                ),
                sets = 2,
                reps = RepsSpec.Uniform(6),
            ),
        ),
    ),
    ExerciseEntry(
        localId = "ex-4",
        exerciseId = ExerciseId("seated_row_wide"),
        canonicalName = "坐姿器械划船（宽握）",
        groups = listOf(
            SetGroup(
                load = Load.Weighted(
                    amount = 40.0,
                    unit = WeightUnit.KG,
                    basis = WeightBasis.TOTAL,
                ),
                sets = 3,
                reps = RepsSpec.Uniform(10),
            ),
            SetGroup(
                load = Load.Weighted(
                    amount = 45.0,
                    unit = WeightUnit.KG,
                    basis = WeightBasis.TOTAL,
                ),
                sets = 2,
                reps = RepsSpec.Uniform(8),
            ),
            SetGroup(
                load = Load.Weighted(
                    amount = 50.0,
                    unit = WeightUnit.KG,
                    basis = WeightBasis.TOTAL,
                ),
                sets = 1,
                reps = RepsSpec.Uniform(6),
            ),
        ),
    ),
)
