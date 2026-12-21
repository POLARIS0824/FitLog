package com.example.fitlog.feature.analysis.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import com.example.fitlog.core.analysis.ProfileArchiveTabStats
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.feature.analysis.AnalysisInfoTopic

fun LazyListScope.profileArchiveSectionItems(
    profileArchive: ProfileArchiveTabStats,
    onOpenExerciseHistory: (String) -> Unit,
    onOpenExerciseLibrary: () -> Unit,
    onOpenMonthlyTonnageArchive: () -> Unit,
    onOpenMetricInfo: (AnalysisInfoTopic) -> Unit,
) {
    item(key = "profile_training_rhythm_card", contentType = "training_rhythm") {
        TrainingRhythmCard(
            stats = profileArchive.trainingRhythm,
            onInfoClick = { onOpenMetricInfo(AnalysisInfoTopic.TRAINING_RHYTHM) },
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "profile_rep_range_card", contentType = "rep_range_profile") {
        RepRangeProfileCard(
            stats = profileArchive.repRangeProfile,
            onInfoClick = { onOpenMetricInfo(AnalysisInfoTopic.REP_RANGE_PROFILE) },
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "profile_recent_pr_card", contentType = "recent_prs") {
        RecentPrsCard(
            items = profileArchive.recentPrs,
            onOpenExerciseHistory = onOpenExerciseHistory,
            onInfoClick = { onOpenMetricInfo(AnalysisInfoTopic.RECENT_PRS) },
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }

    item(key = "profile_archive_entries_card", contentType = "archive_entries") {
        ArchivesCard(
            totalExerciseCount = profileArchive.totalExerciseCount,
            currentMonthTonnage = profileArchive.currentMonthTonnage,
            currentMonthTonnageDeltaPercent = profileArchive.currentMonthTonnageDeltaPercent,
            onOpenExerciseLibrary = onOpenExerciseLibrary,
            onOpenMonthlyTonnageArchive = onOpenMonthlyTonnageArchive,
            modifier = Modifier.padding(horizontal = pageMargin()),
        )
    }
}
