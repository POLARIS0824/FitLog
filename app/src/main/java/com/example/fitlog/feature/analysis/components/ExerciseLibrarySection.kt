package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.analysis.ExerciseLibraryItem
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.components.FitLogSearchField
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.format.formatMonthDay
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.analysis.MuscleFilter
import com.example.fitlog.feature.analysis.formatBestSetPill
import com.example.fitlog.feature.analysis.formatKgValue
import com.example.fitlog.feature.analysis.formatMuscleFilterLabel
import com.example.fitlog.feature.analysis.formatSetsSummary

fun LazyListScope.exerciseLibraryItems(
    searchQuery: String,
    availableFilters: List<MuscleFilter>,
    selectedFilter: MuscleFilter,
    exercises: List<ExerciseLibraryItem>,
    totalExerciseCount: Int,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (MuscleFilter) -> Unit,
    onOpenExerciseHistory: (String) -> Unit,
) {
    item(key = "library_search") {
        FitLogSearchField(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = stringResource(R.string.analysis_library_search_hint),
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    if (availableFilters.isNotEmpty()) {
        item(key = "library_filters") {
            MuscleFilterTabBar(
                filters = availableFilters,
                selectedFilter = selectedFilter,
                onSelectFilter = onSelectFilter,
                modifier = Modifier.padding(horizontal = pageMargin()),
            )
        }
    }

    item(key = "library_exercises_card") {
        ExerciseLibraryCard(
            exercises = exercises,
            totalExerciseCount = totalExerciseCount,
            onOpenExerciseHistory = onOpenExerciseHistory,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }
}

@Composable
private fun MuscleFilterTabBar(
    filters: List<MuscleFilter>,
    selectedFilter: MuscleFilter,
    onSelectFilter: (MuscleFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val indicatorColor = colors.primary

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            filters.forEach { filter ->
                val isSelected = filter == selectedFilter
                Text(
                    text = formatMuscleFilterLabel(filter),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (isSelected) colors.ink else colors.inkSub,
                    maxLines = 1,
                    modifier = Modifier
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSelectFilter(filter) },
                        )
                        .drawBehind {
                            if (isSelected) {
                                val strokePx = 2.dp.toPx()
                                drawLine(
                                    color = indicatorColor,
                                    start = Offset(0f, size.height - strokePx / 2f),
                                    end = Offset(size.width, size.height - strokePx / 2f),
                                    strokeWidth = strokePx,
                                )
                            }
                        }
                        .padding(top = 6.dp, bottom = 10.dp),
                )
            }
        }
        FitLogDivider()
    }
}

@Composable
private fun ExerciseLibraryCard(
    exercises: List<ExerciseLibraryItem>,
    totalExerciseCount: Int,
    onOpenExerciseHistory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors

    FitLogCard(modifier = modifier) {
        if (exercises.isEmpty()) {
            val emptyRes = if (totalExerciseCount == 0) {
                R.string.analysis_library_empty
            } else {
                R.string.analysis_library_empty_search
            }
            Text(
                text = stringResource(emptyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp),
            )
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                exercises.forEachIndexed { index, item ->
                    if (index > 0) {
                        FitLogDivider()
                    }
                    ExerciseLibraryRow(
                        item = item,
                        onClick = { onOpenExerciseHistory(item.exerciseKey) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseLibraryRow(
    item: ExerciseLibraryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val subtitle = formatExerciseLibrarySubtitle(item)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        item.bestPr?.let { bestPr ->
            FitLogPill(
                text = formatBestSetPill(bestPr),
                tone = if (item.isRecentPr) FitLogPillTone.Accent else FitLogPillTone.Neutral,
            )
        }
    }
}

@Composable
private fun formatExerciseLibrarySubtitle(item: ExerciseLibraryItem): String {
    val weightKg = item.lastDisplayWeightKg
    val setsText = formatSetsSummary(item.lastSetsSummary)
    return when (item.lastBasis) {
        WeightBasis.TOTAL -> {
            val value = if (weightKg != null && weightKg > 0.0) {
                formatKgValue(weightKg)
            } else {
                setsText
            }
            val lastPart = stringResource(R.string.analysis_library_last_prefix, value)
            val datePart = formatMonthDay(item.lastDate)
            "$lastPart · $datePart"
        }
        WeightBasis.PER_SIDE -> {
            val basis = stringResource(R.string.analysis_basis_per_side)
            val value = if (weightKg != null && weightKg > 0.0) {
                formatKgValue(weightKg)
            } else {
                setsText
            }
            "$basis · ${stringResource(R.string.analysis_library_last_prefix, value)}"
        }
        WeightBasis.BODYWEIGHT -> {
            val basis = stringResource(R.string.analysis_basis_bodyweight)
            "$basis · ${stringResource(R.string.analysis_library_last_prefix, setsText)}"
        }
        WeightBasis.ADDED -> {
            val basis = stringResource(R.string.analysis_basis_bodyweight)
            val value = if (weightKg != null && weightKg > 0.0) {
                "+${formatKgValue(weightKg)}"
            } else {
                setsText
            }
            "$basis · ${stringResource(R.string.analysis_library_last_prefix, value)}"
        }
        WeightBasis.ASSISTED -> {
            val basis = stringResource(R.string.analysis_basis_assisted)
            val value = if (weightKg != null && weightKg > 0.0) {
                "-${formatKgValue(weightKg)}"
            } else {
                setsText
            }
            "$basis · ${stringResource(R.string.analysis_library_last_prefix, value)}"
        }
    }
}
