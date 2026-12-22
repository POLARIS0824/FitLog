package com.example.fitlog.feature.home

import androidx.compose.runtime.Immutable
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.SetGroup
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
data class HighlightRange(
    val start: Int,
    val end: Int,
)

@Immutable
data class HomeSearchExerciseRow(
    val name: String,
    val nameHighlights: List<HighlightRange>,
    val groups: List<SetGroup>,
)

@Immutable
sealed interface HomeSearchDetail {
    @Immutable
    data class MatchedExercises(
        val exercises: List<HomeSearchExerciseRow>,
    ) : HomeSearchDetail

    @Immutable
    data class NoteExcerpt(
        val excerpt: String,
        val highlights: List<HighlightRange>,
    ) : HomeSearchDetail

    @Immutable
    data class FocusPreview(
        val exercises: List<HomeSearchExerciseRow>,
    ) : HomeSearchDetail

    data object DateOnly : HomeSearchDetail
}

@Immutable
data class HomeSearchResultItem(
    val record: DiaryRecordItem,
    val titleText: String,
    val titleHighlights: List<HighlightRange>,
    val dateText: String,
    val dateHighlights: List<HighlightRange>,
    val detail: HomeSearchDetail,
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
    val isSearchExpanded: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<HomeSearchResultItem> = emptyList(),
)

sealed interface HomeAction {
    data class OpenDiary(val date: DiaryDate) : HomeAction
    data object OpenToday : HomeAction
    data object OpenCalendar : HomeAction
    data object OpenSearch : HomeAction
    data object CloseSearch : HomeAction
    data class SearchQueryChanged(val query: String) : HomeAction
    data object ClearSearchQuery : HomeAction
    data object RetryLoad : HomeAction
    data object ClearError : HomeAction
}
