package com.example.fitlog.feature.template.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.MuscleGroup
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogFloatingPill
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.components.FitLogPopoverAnchor
import com.example.fitlog.core.ui.components.FitLogPopoverMenuItem
import com.example.fitlog.core.ui.components.FitLogPopoverPlacement
import com.example.fitlog.core.ui.components.FitLogSearchField
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.core.vault.VaultUnmatchedReport
import com.example.fitlog.feature.template.ExerciseLibraryFilter

internal fun muscleGroupLabelRes(group: MuscleGroup): Int = when (group) {
    MuscleGroup.CHEST -> R.string.muscle_group_chest
    MuscleGroup.BACK -> R.string.muscle_group_back
    MuscleGroup.SHOULDERS -> R.string.muscle_group_shoulders
    MuscleGroup.BICEPS -> R.string.muscle_group_biceps
    MuscleGroup.TRICEPS -> R.string.muscle_group_triceps
    MuscleGroup.LEGS -> R.string.muscle_group_legs
    MuscleGroup.GLUTES -> R.string.muscle_group_glutes
    MuscleGroup.CORE -> R.string.muscle_group_core
    MuscleGroup.CARDIO -> R.string.muscle_group_cardio
}

@Composable
fun UnmatchedInboxTopBarButton(
    unmatchedReport: VaultUnmatchedReport?,
    isScanning: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val pendingCount = unmatchedReport?.let {
        it.unmatchedExercises.size + it.unmatchedFocusTags.size
    } ?: 0

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        FitLogFloatingIconButton(
            onClick = onClick,
            enabled = !isScanning,
        ) {
            Icon(
                painter = painterResource(R.drawable.inbox_24px),
                contentDescription = stringResource(R.string.exercise_library_scan_title),
                tint = if (isScanning) colors.inkMuted else colors.ink,
                modifier = Modifier.size(20.dp),
            )
        }
        if (pendingCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-2).dp, y = 2.dp)
                    .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                    .clip(CircleShape)
                    .background(colors.primary)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (pendingCount > 99) "99+" else pendingCount.toString(),
                    style = MaterialTheme.typography.labelSmall.tabular.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun ExerciseLibrarySection(
    allExercises: List<ExerciseDefinition>,
    exercises: List<ExerciseDefinition>,
    templates: List<TrainingTemplate>,
    searchQuery: String,
    activeFilter: ExerciseLibraryFilter,
    presetExerciseIds: Set<ExerciseId>,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (ExerciseLibraryFilter) -> Unit,
    onSelectExercise: (ExerciseId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val availableMuscles = remember(allExercises) {
        val present = allExercises.mapNotNullTo(HashSet()) { it.primaryMuscle }
        MuscleGroup.entries.filter { it in present }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FitLogSearchField(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = stringResource(R.string.exercise_library_search_hint),
        )

        ExerciseLibraryToolbar(
            activeFilter = activeFilter,
            availableMuscles = availableMuscles,
            templates = templates,
            resultCount = exercises.size,
            onSelectFilter = onSelectFilter,
        )

        FitLogCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (exercises.isEmpty()) {
                    Text(
                        text = stringResource(R.string.exercise_library_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSub,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 24.dp),
                    )
                } else {
                    exercises.forEachIndexed { index, exercise ->
                        if (index > 0) {
                            FitLogDivider()
                        }
                        ExerciseLibraryRow(
                            exercise = exercise,
                            isCustom = exercise.id !in presetExerciseIds,
                            onClick = { onSelectExercise(exercise.id) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseLibraryToolbar(
    activeFilter: ExerciseLibraryFilter,
    availableMuscles: List<MuscleGroup>,
    templates: List<TrainingTemplate>,
    resultCount: Int,
    onSelectFilter: (ExerciseLibraryFilter) -> Unit,
) {
    val colors = FitLogTokens.colors
    var filterExpanded by remember { mutableStateOf(false) }

    val filterLabel = when (activeFilter) {
        ExerciseLibraryFilter.All -> stringResource(R.string.exercise_library_filter_all)
        ExerciseLibraryFilter.Custom -> stringResource(R.string.exercise_library_filter_custom)
        ExerciseLibraryFilter.Unused -> stringResource(R.string.exercise_library_filter_unused)
        is ExerciseLibraryFilter.Muscle -> stringResource(muscleGroupLabelRes(activeFilter.group))
        is ExerciseLibraryFilter.Template -> templates.firstOrNull { it.id == activeFilter.templateId }?.name
            ?: stringResource(R.string.exercise_library_filter_all)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            FitLogPopoverAnchor<ExerciseLibraryFilter>(
                expanded = filterExpanded,
                onExpandedChange = { filterExpanded = it },
                placement = FitLogPopoverPlacement.BelowStart,
                menuWidth = 216.dp,
                menuMaxHeight = 340.dp,
                onSelectKey = { selected ->
                    filterExpanded = false
                    onSelectFilter(selected)
                },
                trigger = { anchorModifier ->
                    FilterTriggerPill(
                        label = filterLabel,
                        modifier = anchorModifier,
                    )
                },
                elevatedTrigger = { onDismiss ->
                    FilterTriggerPill(
                        label = filterLabel,
                        modifier = Modifier.clickable(role = Role.Button, onClick = onDismiss),
                    )
                },
            ) {
                PopoverGroupHeader(text = stringResource(R.string.exercise_library_filter_group_scope))
                FitLogPopoverMenuItem(
                    key = ExerciseLibraryFilter.All,
                    label = stringResource(R.string.exercise_library_filter_all),
                    selected = activeFilter == ExerciseLibraryFilter.All,
                    onClick = {
                        filterExpanded = false
                        onSelectFilter(ExerciseLibraryFilter.All)
                    },
                )
                FitLogPopoverMenuItem(
                    key = ExerciseLibraryFilter.Custom,
                    label = stringResource(R.string.exercise_library_filter_custom),
                    selected = activeFilter == ExerciseLibraryFilter.Custom,
                    onClick = {
                        filterExpanded = false
                        onSelectFilter(ExerciseLibraryFilter.Custom)
                    },
                )
                FitLogPopoverMenuItem(
                    key = ExerciseLibraryFilter.Unused,
                    label = stringResource(R.string.exercise_library_filter_unused),
                    selected = activeFilter == ExerciseLibraryFilter.Unused,
                    onClick = {
                        filterExpanded = false
                        onSelectFilter(ExerciseLibraryFilter.Unused)
                    },
                )

                if (availableMuscles.isNotEmpty()) {
                    FitLogDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    PopoverGroupHeader(text = stringResource(R.string.exercise_library_filter_group_muscle))
                    availableMuscles.forEach { group ->
                        val option = ExerciseLibraryFilter.Muscle(group)
                        FitLogPopoverMenuItem(
                            key = option,
                            label = stringResource(muscleGroupLabelRes(group)),
                            selected = activeFilter == option,
                            onClick = {
                                filterExpanded = false
                                onSelectFilter(option)
                            },
                        )
                    }
                }

                if (templates.isNotEmpty()) {
                    FitLogDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    PopoverGroupHeader(text = stringResource(R.string.exercise_library_filter_group_template))
                    templates.forEach { template ->
                        val option = ExerciseLibraryFilter.Template(template.id)
                        FitLogPopoverMenuItem(
                            key = option,
                            label = template.name,
                            selected = activeFilter == option,
                            onClick = {
                                filterExpanded = false
                                onSelectFilter(option)
                            },
                        )
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.focus_exercise_count, resultCount),
            style = MaterialTheme.typography.labelMedium.tabular,
            color = colors.inkMuted,
            maxLines = 1,
            modifier = Modifier.padding(end = 4.dp),
        )
    }
}

@Composable
private fun FilterTriggerPill(
    label: String,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    FitLogFloatingPill(
        modifier = modifier,
        containerColor = colors.surface,
        contentColor = colors.ink,
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 36.dp)
                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                painter = painterResource(R.drawable.keyboard_arrow_down_24px),
                contentDescription = null,
                tint = colors.inkSub,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun PopoverGroupHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = FitLogTokens.colors.inkMuted,
        maxLines = 1,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun ExerciseLibraryRow(
    exercise: ExerciseDefinition,
    isCustom: Boolean,
    onClick: () -> Unit,
) {
    val colors = FitLogTokens.colors
    val muscle = exercise.primaryMuscle

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = exercise.canonicalName,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        when {
            muscle != null -> FitLogPill(text = stringResource(muscleGroupLabelRes(muscle)))
            isCustom -> FitLogPill(
                text = stringResource(R.string.exercise_library_custom_badge),
                tone = FitLogPillTone.Accent,
            )
        }
        Icon(
            painter = painterResource(R.drawable.chevron_right_24px),
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}
