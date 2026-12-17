package com.example.fitlog.feature.calendar

import androidx.compose.runtime.Immutable
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.TrainingFocus
import java.time.YearMonth

@Immutable
sealed interface CalendarError {
    data object Generic : CalendarError

    @Immutable
    data class Message(val text: String) : CalendarError
}

@Immutable
sealed interface CalendarLoadState {
    data object Loading : CalendarLoadState

    @Immutable
    data class Error(val error: CalendarError) : CalendarLoadState

    @Immutable
    data class Ready(
        val month: CalendarMonth,
        val pages: CalendarMonthPages,
    ) : CalendarLoadState
}

@Immutable
data class CalendarPreview(
    val date: DiaryDate,
    val focus: TrainingFocus?,
    val templateName: String?,
    val exercises: List<ExerciseEntry>,
)

@Immutable
sealed interface CalendarPreviewState {
    data object None : CalendarPreviewState

    @Immutable
    data class Loading(
        val date: DiaryDate,
        val previous: CalendarPreview?,
    ) : CalendarPreviewState

    @Immutable
    data class Ready(val preview: CalendarPreview) : CalendarPreviewState

    @Immutable
    data class Error(
        val date: DiaryDate,
        val error: CalendarError,
    ) : CalendarPreviewState
}

@Immutable
data class CalendarUiState(
    val loadState: CalendarLoadState = CalendarLoadState.Loading,
    val error: CalendarError? = null,
    val previewState: CalendarPreviewState = CalendarPreviewState.None,
)

sealed interface CalendarAction {
    data class SelectDay(val date: DiaryDate) : CalendarAction
    data class GoToMonth(val yearMonth: YearMonth) : CalendarAction
    data object RetryLoad : CalendarAction
    data object RetryPreview : CalendarAction
    data object ClearError : CalendarAction
}
