package com.example.fitlog.feature.calendar.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.ui.components.DiaryTransitionSource
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogInactiveCapsulesSummary
import com.example.fitlog.core.ui.components.FitLogSharedKeys
import com.example.fitlog.core.ui.components.fitLogSharedContainerBounds
import com.example.fitlog.core.ui.components.fitLogSharedTextBounds
import com.example.fitlog.core.ui.format.aggregateDisplayCapsules
import com.example.fitlog.core.ui.format.formatDisplayDate
import com.example.fitlog.core.ui.format.formatTrainingTitle
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.feature.calendar.CalendarPreview

@Immutable
data class CalendarPreviewDisplay(
    val preview: CalendarPreview,
    val isLoading: Boolean,
)

@Composable
fun CalendarPreviewTransition(
    display: CalendarPreviewDisplay,
    onOpenRecord: (DiaryDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduced = FitLogMotion.isReduced
    val sizeSpec = FitLogMotion.t2SizeSpec()
    val preview = display.preview

    FitLogCard(
        onClick = { onOpenRecord(preview.date) },
        enabled = !display.isLoading,
        modifier = modifier.fitLogSharedContainerBounds(
            key = FitLogSharedKeys.DiaryCard(
                dateIso = preview.date.iso,
                source = DiaryTransitionSource.Calendar,
            ),
            shape = MaterialTheme.shapes.large,
        ),
    ) {
        AnimatedContent(
            targetState = preview,
            contentKey = { it.date },
            transitionSpec = {
                FitLogMotion.directionalContentTransform(
                    forward = targetState.date.iso > initialState.date.iso,
                    reduced = reduced,
                    slideFraction = 6,
                ).using(
                    SizeTransform(clip = true) { _, _ -> sizeSpec },
                )
            },
            label = "calendar_preview",
        ) { targetPreview ->
            CalendarPreviewContent(preview = targetPreview)
        }
    }
}

@Composable
private fun CalendarPreviewContent(
    preview: CalendarPreview,
) {
    val colors = FitLogTokens.colors
    val dateIso = preview.date.iso

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = formatTrainingTitle(preview.focus, preview.templateName),
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fitLogSharedTextBounds(
                        FitLogSharedKeys.DiaryTitle(
                            dateIso = dateIso,
                            source = DiaryTransitionSource.Calendar,
                        ),
                    ),
                )
                Text(
                    text = formatDisplayDate(preview.date),
                    style = MaterialTheme.typography.labelMedium.tabular,
                    color = colors.inkSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fitLogSharedTextBounds(
                        FitLogSharedKeys.DiaryDateText(
                            dateIso = dateIso,
                            source = DiaryTransitionSource.Calendar,
                        ),
                    ),
                )
            }
            Icon(
                painter = painterResource(R.drawable.chevron_right_24px),
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size(18.dp),
            )
        }

        if (preview.exercises.isNotEmpty()) {
            FitLogDivider()

            preview.exercises.forEachIndexed { index, entry ->
                val displayCapsules = remember(entry.groups) {
                    aggregateDisplayCapsules(entry.groups)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = entry.canonicalName,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = FontWeight.Medium,
                        ),
                        color = colors.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .fitLogSharedTextBounds(
                                FitLogSharedKeys.ExerciseName(
                                    dateIso = dateIso,
                                    index = index,
                                    source = DiaryTransitionSource.Calendar,
                                ),
                            ),
                    )
                    if (displayCapsules.isNotEmpty()) {
                        FitLogInactiveCapsulesSummary(
                            displayCapsules = displayCapsules,
                            primaryCapsuleModifier = Modifier.fitLogSharedContainerBounds(
                                key = FitLogSharedKeys.ExerciseCapsule(
                                    dateIso = dateIso,
                                    index = index,
                                    source = DiaryTransitionSource.Calendar,
                                ),
                                shape = CircleShape,
                            ),
                        )
                    }
                }
                if (index < preview.exercises.lastIndex) {
                    FitLogDivider()
                }
            }
        }
    }
}
