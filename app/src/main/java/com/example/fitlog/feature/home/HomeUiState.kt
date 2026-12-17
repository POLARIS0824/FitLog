package com.example.fitlog.feature.home

import androidx.compose.runtime.Immutable
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.ui.model.DiaryRecordItem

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
data class HomeDiarySection(
    val key: HomeGroupKey,
    val items: List<DiaryRecordItem>,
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
data class HomeUiState(
    val loadState: HomeLoadState = HomeLoadState.Loading,
    val error: HomeError? = null,
)

sealed interface HomeAction {
    data class OpenDiary(val date: DiaryDate) : HomeAction
    data object OpenToday : HomeAction
    data object OpenCalendar : HomeAction
    data object OpenSearch : HomeAction
    data object RetryLoad : HomeAction
    data object ClearError : HomeAction
}
