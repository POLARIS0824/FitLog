package com.example.fitlog.core.ui.model

import androidx.compose.runtime.Immutable
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiarySummary
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.findByTag

@Immutable
sealed interface DiaryRecordTitle {
    @Immutable
    data class Template(val name: String) : DiaryRecordTitle

    @Immutable
    data class Focus(val focus: TrainingFocus) : DiaryRecordTitle

    data object RestDay : DiaryRecordTitle

    data object DailyNote : DiaryRecordTitle
}

@Immutable
sealed interface DiaryRecordBadge {
    @Immutable
    data class ExerciseCount(val count: Int) : DiaryRecordBadge

    data object RestDay : DiaryRecordBadge

    data object None : DiaryRecordBadge
}

@Immutable
data class DiaryRecordItem(
    val date: DiaryDate,
    val title: DiaryRecordTitle,
    val badge: DiaryRecordBadge,
    val isToday: Boolean,
)

fun DiarySummary.toDiaryRecordItem(
    templates: List<TrainingTemplate>,
    isToday: Boolean,
): DiaryRecordItem {
    val resolvedTitle = when {
        isRestDay -> DiaryRecordTitle.RestDay
        focus != null -> {
            val matched = templates.findByTag(focus.tag)
            if (matched != null) {
                DiaryRecordTitle.Template(matched.name)
            } else {
                DiaryRecordTitle.Focus(focus)
            }
        }
        else -> DiaryRecordTitle.DailyNote
    }

    val resolvedBadge = when {
        isRestDay -> DiaryRecordBadge.RestDay
        exerciseCount > 0 -> DiaryRecordBadge.ExerciseCount(exerciseCount)
        else -> DiaryRecordBadge.None
    }

    return DiaryRecordItem(
        date = date,
        title = resolvedTitle,
        badge = resolvedBadge,
        isToday = isToday,
    )
}
