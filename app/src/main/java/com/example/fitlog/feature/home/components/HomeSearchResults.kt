package com.example.fitlog.feature.home.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.ui.components.DiaryTransitionSource
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogSharedKeys
import com.example.fitlog.core.ui.components.fitLogLeadingAccentBar
import com.example.fitlog.core.ui.components.fitLogSharedContainerBounds
import com.example.fitlog.core.ui.components.fitLogSharedTextBounds
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.format.aggregateDisplayCapsules
import com.example.fitlog.core.ui.format.formatLoadLabel
import com.example.fitlog.core.ui.format.formatSetsRepsLabel
import com.example.fitlog.core.ui.model.DiaryRecordBadge
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.home.HighlightRange
import com.example.fitlog.feature.home.HomeSearchDetail
import com.example.fitlog.feature.home.HomeSearchExerciseRow
import com.example.fitlog.feature.home.HomeSearchResultItem

@Composable
fun HomeSearchResultCard(
    item: HomeSearchResultItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val highlightBg = colors.primarySoft
    val highlightFg = MaterialTheme.colorScheme.onPrimaryContainer
    val dateIso = item.record.date.iso

    FitLogCard(
        modifier = modifier
            .padding(horizontal = pageMargin())
            .fitLogSharedContainerBounds(
                key = FitLogSharedKeys.DiaryCard(dateIso, DiaryTransitionSource.Home),
                shape = MaterialTheme.shapes.large,
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (item.record.isToday) {
                            Modifier.fitLogLeadingAccentBar(color = colors.primary)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = buildHighlightedText(
                            text = item.titleText,
                            ranges = item.titleHighlights,
                            highlightBg = highlightBg,
                            highlightFg = highlightFg,
                        ),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fitLogSharedTextBounds(
                            FitLogSharedKeys.DiaryTitle(dateIso, DiaryTransitionSource.Home),
                        ),
                    )
                    Text(
                        text = buildHighlightedText(
                            text = item.dateText,
                            ranges = item.dateHighlights,
                            highlightBg = highlightBg,
                            highlightFg = highlightFg,
                        ),
                        style = MaterialTheme.typography.labelMedium.tabular,
                        color = colors.inkSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                when (val badge = item.record.badge) {
                    is DiaryRecordBadge.ExerciseCount -> {
                        FitLogPill(
                            text = stringResource(R.string.home_badge_exercises, badge.count),
                        )
                    }
                    DiaryRecordBadge.RestDay -> {
                        FitLogPill(
                            text = stringResource(R.string.home_badge_rest_day),
                        )
                    }
                    DiaryRecordBadge.None -> Unit
                }
            }

            when (val detail = item.detail) {
                is HomeSearchDetail.MatchedExercises -> {
                    if (detail.exercises.isNotEmpty()) {
                        FitLogDivider()
                        SearchExerciseList(
                            exercises = detail.exercises,
                            highlightBg = highlightBg,
                            highlightFg = highlightFg,
                        )
                    }
                }
                is HomeSearchDetail.FocusPreview -> {
                    if (detail.exercises.isNotEmpty()) {
                        FitLogDivider()
                        SearchExerciseList(
                            exercises = detail.exercises,
                            highlightBg = highlightBg,
                            highlightFg = highlightFg,
                        )
                    }
                }
                is HomeSearchDetail.NoteExcerpt -> {
                    FitLogDivider()
                    val quoted = stringResource(R.string.home_search_quote_format, detail.excerpt)
                    val offset = quoted.indexOf(detail.excerpt).coerceAtLeast(0)
                    val shiftedRanges = detail.highlights.map { range ->
                        HighlightRange(
                            start = range.start + offset,
                            end = range.end + offset,
                        )
                    }
                    Text(
                        text = buildHighlightedText(
                            text = quoted,
                            ranges = shiftedRanges,
                            highlightBg = highlightBg,
                            highlightFg = highlightFg,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkSub,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
                HomeSearchDetail.DateOnly -> Unit
            }
        }
    }
}

@Composable
private fun SearchExerciseList(
    exercises: List<HomeSearchExerciseRow>,
    highlightBg: Color,
    highlightFg: Color,
) {
    val colors = FitLogTokens.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        exercises.forEach { exercise ->
            val summary = formatCompactExerciseGroups(exercise.groups)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = buildHighlightedText(
                        text = exercise.name,
                        ranges = exercise.nameHighlights,
                        highlightBg = highlightBg,
                        highlightFg = highlightFg,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (summary.isNotEmpty()) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelMedium.tabular,
                        color = colors.inkSub,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun HomeSearchEmptyCard(
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    FitLogCard(
        modifier = modifier.padding(horizontal = pageMargin()),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(colors.primarySoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.search_24px),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.home_search_empty_title),
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = colors.ink,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.home_search_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSub,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun formatCompactExerciseGroups(groups: List<SetGroup>): String {
    val buckets = aggregateDisplayCapsules(groups)
    if (buckets.isEmpty()) return ""
    val parts = ArrayList<String>(buckets.size)
    for (bucket in buckets) {
        val loadLabel = formatLoadLabel(bucket.first().load)
        val repsParts = ArrayList<String>(bucket.size)
        for (group in bucket) {
            repsParts.add(formatSetsRepsLabel(group))
        }
        val repsSummary = repsParts.joinToString("+")
        parts.add(if (loadLabel.isNotEmpty()) "$loadLabel $repsSummary" else repsSummary)
    }
    return parts.joinToString(" · ")
}

private fun buildHighlightedText(
    text: String,
    ranges: List<HighlightRange>,
    highlightBg: Color,
    highlightFg: Color,
): AnnotatedString {
    if (ranges.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        val style = SpanStyle(
            background = highlightBg,
            color = highlightFg,
            fontWeight = FontWeight.SemiBold,
        )
        for (range in ranges) {
            val start = range.start.coerceIn(0, text.length)
            val end = range.end.coerceIn(start, text.length)
            if (start < end) {
                addStyle(style = style, start = start, end = end)
            }
        }
    }
}
