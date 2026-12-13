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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular

private const val PillPressedScale = 0.95f
private val InactiveCapsuleMaxWidth = 160.dp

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
) {
    FitLogCard(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            exercises.forEach { entry ->
                key(entry.localId) {
                    val isActive = entry.localId == activeExerciseId
                    val deleteDescription = stringResource(
                        R.string.today_cd_delete_exercise,
                        entry.canonicalName,
                    )

                    SwipeToDeleteRow(
                        deleteDescription = deleteDescription,
                        onDelete = { onDeleteExercise(entry.localId) },
                        modifier = if (isActive) activeExerciseModifier else Modifier,
                    ) {
                        ExerciseRowContent(
                            entry = entry,
                            isActive = isActive,
                            activeGroupIndex = if (isActive) activeGroupIndex else -1,
                            onSelectExercise = { onSelectExercise(entry.localId) },
                            onSelectGroup = { groupIndex -> onSelectGroup(entry.localId, groupIndex) },
                            onRemoveGroup = { groupIndex -> onRemoveGroup(entry.localId, groupIndex) },
                        )
                    }

                    FitLogDivider()
                }
            }

            AddExerciseRow(
                onClick = onAddExercise,
                modifier = addButtonModifier,
            )
        }
    }
}

@Composable
private fun AddExerciseRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentColor = MaterialTheme.colorScheme.onPrimaryContainer

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.add_24px),
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(R.string.today_add_exercise),
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
            ),
            color = accentColor,
        )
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
) {
    val colors = FitLogTokens.colors
    val motion = MaterialTheme.motionScheme
    val displayCapsules = remember(entry.groups) { aggregateDisplayCapsules(entry.groups) }
    val indicatorPath = remember { Path() }
    val activeTransition = updateTransition(
        targetState = isActive,
        label = "exercise_row_active",
    )

    val indicatorScaleY = activeTransition.animateFloat(
        transitionSpec = { motion.defaultSpatialSpec() },
        label = "active_indicator_scale",
    ) { active -> if (active) 1f else 0f }

    val indicatorAlpha = activeTransition.animateFloat(
        transitionSpec = { motion.defaultEffectsSpec() },
        label = "active_indicator_alpha",
    ) { active -> if (active) 1f else 0f }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .drawWithContent {
                drawContent()
                val alpha = indicatorAlpha.value.coerceIn(0f, 1f)
                val scaleY = indicatorScaleY.value.coerceIn(0f, 1f)
                if (alpha > 0f && scaleY > 0f) {
                    val barWidth = 3.dp.toPx()
                    val verticalInset = 12.dp.toPx()
                    val baseHeight = (size.height - verticalInset * 2f).coerceAtLeast(0f)
                    val barHeight = baseHeight * scaleY
                    val top = (size.height - barHeight) / 2f
                    val corner = CornerRadius(2.dp.toPx())
                    indicatorPath.reset()
                    indicatorPath.addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = top,
                            right = barWidth,
                            bottom = top + barHeight,
                            topRightCornerRadius = corner,
                            bottomRightCornerRadius = corner,
                        ),
                    )
                    drawPath(
                        path = indicatorPath,
                        color = colors.primary,
                        alpha = alpha,
                    )
                }
            }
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
                modifier = Modifier.weight(1f),
            )

            activeTransition.AnimatedVisibility(
                visible = { active -> !active && displayCapsules.isNotEmpty() },
                enter = fadeIn(motion.defaultEffectsSpec()),
                exit = fadeOut(motion.fastEffectsSpec()),
            ) {
                if (displayCapsules.isNotEmpty()) {
                    InactiveCapsulesSummary(displayCapsules = displayCapsules)
                }
            }
        }

        activeTransition.AnimatedVisibility(
            visible = { active -> active },
            enter = fadeIn(motion.defaultEffectsSpec()) +
                expandVertically(motion.defaultSpatialSpec()),
            exit = fadeOut(motion.fastEffectsSpec()) +
                shrinkVertically(motion.defaultSpatialSpec()),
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
private fun InactiveCapsulesSummary(
    displayCapsules: List<List<SetGroup>>,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val primaryCapsule = displayCapsules.first()
    val overflowCount = displayCapsules.size - 1
    val capsuleText = formatSameLoadCapsule(
        groups = primaryCapsule,
        loadColor = colors.ink,
        repsColor = colors.inkSub,
    )

    if (overflowCount > 0) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InactivePrimaryCapsule(text = capsuleText)
            Text(
                text = stringResource(R.string.exercise_capsule_more_groups, overflowCount),
                style = MaterialTheme.typography.labelSmall.tabular,
                color = scheme.onPrimaryContainer,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .background(colors.primarySoft, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    } else {
        InactivePrimaryCapsule(text = capsuleText)
    }
}

@Composable
private fun InactivePrimaryCapsule(
    text: AnnotatedString,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.tabular,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        softWrap = false,
        modifier = Modifier
            .widthIn(max = InactiveCapsuleMaxWidth)
            .background(FitLogTokens.colors.stone, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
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
    val motion = MaterialTheme.motionScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale = animateFloatAsState(
        targetValue = if (isPressed) PillPressedScale else 1f,
        animationSpec = motion.fastSpatialSpec(),
        label = "set_group_pill_press_scale",
    )

    val selectionTransition = updateTransition(
        targetState = isSelected,
        label = "set_group_pill_selection",
    )
    val backgroundColor = selectionTransition.animateColor(
        transitionSpec = { motion.defaultEffectsSpec() },
        label = "set_group_pill_bg",
    ) { selected -> if (selected) colors.primarySoft else colors.stone }
    val loadColor = selectionTransition.animateColor(
        transitionSpec = { motion.defaultEffectsSpec() },
        label = "set_group_pill_load_color",
    ) { selected -> if (selected) scheme.onPrimaryContainer else colors.ink }
    val repsColor = selectionTransition.animateColor(
        transitionSpec = { motion.defaultEffectsSpec() },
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
            BasicText(
                text = loadLabel,
                style = labelStyle.copy(fontWeight = FontWeight.SemiBold),
                color = { loadColor.value },
                maxLines = 1,
                softWrap = false,
            )
        }
        BasicText(
            text = setsRepsLabel,
            style = labelStyle.copy(fontWeight = FontWeight.Normal),
            color = { repsColor.value },
            maxLines = 1,
            softWrap = false,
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
