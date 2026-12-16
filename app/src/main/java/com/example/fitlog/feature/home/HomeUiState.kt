package com.example.fitlog.feature.home

import androidx.compose.runtime.Immutable
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.TrainingFocus

@Immutable
sealed interface HomeGroupKey {
    data object ThisWeek : HomeGroupKey

    data object LastWeek : HomeGroupKey

    @Immutable
    data class Month(
        val year: Int,
        val month: Int,
        val showYear: Boolean,
    ) : HomeGroupKey
}

@Immutable
sealed interface HomeDiaryTitle {
    @Immutable
    data class Template(val name: String) : HomeDiaryTitle

    @Immutable
    data class Focus(val focus: TrainingFocus) : HomeDiaryTitle

    data object RestDay : HomeDiaryTitle

    data object DailyNote : HomeDiaryTitle
}

@Immutable
sealed interface HomeDiaryBadge {
    @Immutable
    data class ExerciseCount(val count: Int) : HomeDiaryBadge

    data object RestDay : HomeDiaryBadge

    data object None : HomeDiaryBadge
}

@Immutable
data class HomeDiaryItem(
    val date: DiaryDate,
    val title: HomeDiaryTitle,
    val badge: HomeDiaryBadge,
    val isToday: Boolean,
)

@Immutable
data class HomeDiarySection(
    val key: HomeGroupKey,
    val items: List<HomeDiaryItem>,
)

@Immutable
sealed interface HomeError {
    data object Generic : HomeError

    @Immutable
    data class Message(val text: String) : HomeError
}

@Immutable
sealed interface HomeLoadState {
    data object Loading : HomeLoadState

    @Immutable
    data class Error(val error: HomeError) : HomeLoadState

    @Immutable
    data class Ready(val sections: List<HomeDiarySection>) : HomeLoadState
}

@Immutable
sealed interface HomeOverlay {
    data object None : HomeOverlay

    @Immutable
    data class ConfirmDelete(
        val item: HomeDiaryItem,
        val isSubmitting: Boolean = false,
    ) : HomeOverlay
}

@Immutable
data class HomeUiState(
    val loadState: HomeLoadState = HomeLoadState.Loading,
    val overlay: HomeOverlay = HomeOverlay.None,
    val error: HomeError? = null,
)

sealed interface HomeAction {
    data class OpenDiary(val date: DiaryDate) : HomeAction
    data object OpenToday : HomeAction
    data object OpenCalendar : HomeAction
    data object OpenSearch : HomeAction
    data class RequestDelete(val item: HomeDiaryItem) : HomeAction
    data object ConfirmDelete : HomeAction
    data object DismissOverlay : HomeAction
    data object RetryLoad : HomeAction
    data object ClearError : HomeAction
}
