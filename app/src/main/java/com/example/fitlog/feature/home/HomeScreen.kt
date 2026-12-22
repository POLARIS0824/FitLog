package com.example.fitlog.feature.home

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.Load
import com.example.fitlog.core.model.RepsSpec
import com.example.fitlog.core.model.SetGroup
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.model.DiaryRecordBadge
import com.example.fitlog.core.ui.model.DiaryRecordItem
import com.example.fitlog.core.ui.model.DiaryRecordTitle
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.feature.home.components.HomeDiarySectionBlock
import com.example.fitlog.feature.home.components.HomeEmptyCard
import com.example.fitlog.feature.home.components.HomeSearchEmptyCard
import com.example.fitlog.feature.home.components.HomeSearchResultCard
import com.example.fitlog.feature.home.components.HomeTopBar

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onOpenDiary: (DiaryDate) -> Unit,
    onOpenToday: () -> Unit,
    onOpenCalendar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshIfNeeded()
    }

    val onAction: (HomeAction) -> Unit = remember(viewModel, onOpenDiary, onOpenToday, onOpenCalendar) {
        { action ->
            when (action) {
                is HomeAction.OpenDiary -> onOpenDiary(action.date)
                HomeAction.OpenToday -> onOpenToday()
                HomeAction.OpenCalendar -> onOpenCalendar()
                else -> viewModel.onAction(action)
            }
        }
    }

    HomeScreen(
        state = state,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
private fun HomeScreen(
    state: HomeUiState,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isShowingSearchResults = state.isSearchExpanded && state.searchQuery.isNotBlank()
    val listState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val isScrolled by remember(listState, searchListState, isShowingSearchResults) {
        derivedStateOf {
            val activeState = if (isShowingSearchResults) searchListState else listState
            activeState.firstVisibleItemIndex > 0 || activeState.firstVisibleItemScrollOffset > 0
        }
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BackHandler(enabled = state.isSearchExpanded) {
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        onAction(HomeAction.CloseSearch)
    }

    FitLogPageScaffold(
        modifier = modifier,
        topBar = {
            HomeTopBar(
                isSearchExpanded = state.isSearchExpanded,
                searchQuery = state.searchQuery,
                onOpenCalendar = { onAction(HomeAction.OpenCalendar) },
                onOpenSearch = { onAction(HomeAction.OpenSearch) },
                onCloseSearch = { onAction(HomeAction.CloseSearch) },
                onSearchQueryChange = { onAction(HomeAction.SearchQueryChanged(it)) },
                onClearSearchQuery = { onAction(HomeAction.ClearSearchQuery) },
            )
        },
        isScrolled = isScrolled,
    ) { innerPadding ->
        val enterSpec = FitLogMotion.t3EnterSpec<Float>()
        val exitSpec = FitLogMotion.t3ExitSpec<Float>()
        AnimatedContent(
            targetState = state.loadState,
            contentKey = { it::class },
            transitionSpec = { fadeIn(enterSpec) togetherWith fadeOut(exitSpec) },
            label = "home_load_state",
        ) { loadState ->
            when (loadState) {
                HomeLoadState.Loading -> {
                    FitLogLoadingPage(
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                    )
                }
                is HomeLoadState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding())
                            .padding(horizontal = pageMargin(), vertical = 16.dp)
                            .navigationBarsPadding(),
                    ) {
                        FitLogErrorBanner(
                            message = loadState.error.displayMessage(),
                            actions = {
                                FitLogErrorBannerAction(
                                    label = stringResource(R.string.common_retry),
                                    onClick = { onAction(HomeAction.RetryLoad) },
                                )
                            },
                        )
                    }
                }
                is HomeLoadState.Ready -> {
                    AnimatedContent(
                        targetState = isShowingSearchResults,
                        transitionSpec = { fadeIn(enterSpec) togetherWith fadeOut(exitSpec) },
                        label = "home_search_content",
                    ) { showingSearch ->
                        if (showingSearch) {
                            LazyColumn(
                                state = searchListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    top = innerPadding.calculateTopPadding() + 4.dp,
                                    bottom = navBarBottom + 96.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (state.searchResults.isEmpty()) {
                                    item(key = "home_search_empty") {
                                        HomeSearchEmptyCard()
                                    }
                                } else {
                                    items(
                                        items = state.searchResults,
                                        key = { result -> "search_${result.record.date.iso}" },
                                    ) { result ->
                                        HomeSearchResultCard(
                                            item = result,
                                            onClick = {
                                                focusManager.clearFocus(force = true)
                                                keyboardController?.hide()
                                                onAction(HomeAction.OpenDiary(result.record.date))
                                            },
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    top = innerPadding.calculateTopPadding(),
                                    bottom = navBarBottom + 96.dp,
                                ),
                            ) {
                                state.error?.let { error ->
                                    item(key = "home_error_banner") {
                                        FitLogErrorBanner(
                                            message = error.displayMessage(),
                                            modifier = Modifier.padding(
                                                horizontal = pageMargin(),
                                                vertical = 4.dp,
                                            ),
                                            actions = {
                                                FitLogErrorBannerAction(
                                                    label = stringResource(R.string.common_dismiss),
                                                    onClick = { onAction(HomeAction.ClearError) },
                                                )
                                            },
                                        )
                                    }
                                }

                                item(key = "home_title") {
                                    FitLogDocumentTitle(
                                        text = stringResource(R.string.home_title),
                                    )
                                }

                                if (loadState.sections.isEmpty()) {
                                    item(key = "home_empty") {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        HomeEmptyCard(
                                            onStartToday = { onAction(HomeAction.OpenToday) },
                                        )
                                    }
                                } else {
                                    items(
                                        items = loadState.sections,
                                        key = { section -> section.key.stableKey() },
                                    ) { section ->
                                        HomeDiarySectionBlock(
                                            section = section,
                                            onOpenDiary = { item ->
                                                focusManager.clearFocus(force = true)
                                                keyboardController?.hide()
                                                onAction(HomeAction.OpenDiary(item.date))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeError.displayMessage(): String = when (this) {
    HomeError.Generic -> stringResource(R.string.home_error_generic)
    is HomeError.Message -> text
}

private fun HomeGroupKey.stableKey(): String = when (this) {
    HomeGroupKey.ThisWeek -> "this_week"
    HomeGroupKey.LastWeek -> "last_week"
    is HomeGroupKey.Month -> "month_${year}_$month"
}

private val PreviewSections = listOf(
    HomeDiarySection(
        key = HomeGroupKey.ThisWeek,
        items = listOf(
            DiaryRecordItem(
                date = DiaryDate("2026-12-10"),
                title = DiaryRecordTitle.Focus(TrainingFocus.CHEST_TRICEPS),
                badge = DiaryRecordBadge.ExerciseCount(5),
                isToday = true,
            ),
            DiaryRecordItem(
                date = DiaryDate("2026-12-08"),
                title = DiaryRecordTitle.Focus(TrainingFocus.BACK_BICEPS),
                badge = DiaryRecordBadge.ExerciseCount(5),
                isToday = false,
            ),
            DiaryRecordItem(
                date = DiaryDate("2026-12-07"),
                title = DiaryRecordTitle.RestDay,
                badge = DiaryRecordBadge.RestDay,
                isToday = false,
            ),
        ),
    ),
    HomeDiarySection(
        key = HomeGroupKey.LastWeek,
        items = listOf(
            DiaryRecordItem(
                date = DiaryDate("2026-12-05"),
                title = DiaryRecordTitle.Focus(TrainingFocus.LEGS_CORE),
                badge = DiaryRecordBadge.ExerciseCount(4),
                isToday = false,
            ),
            DiaryRecordItem(
                date = DiaryDate("2026-12-03"),
                title = DiaryRecordTitle.Template("肩部推举日"),
                badge = DiaryRecordBadge.ExerciseCount(4),
                isToday = false,
            ),
            DiaryRecordItem(
                date = DiaryDate("2026-12-01"),
                title = DiaryRecordTitle.Focus(TrainingFocus.CHEST_TRICEPS),
                badge = DiaryRecordBadge.ExerciseCount(4),
                isToday = false,
            ),
        ),
    ),
)

private val PreviewSearchResultsZh = listOf(
    HomeSearchResultItem(
        record = DiaryRecordItem(
            date = DiaryDate("2026-12-10"),
            title = DiaryRecordTitle.Focus(TrainingFocus.CHEST_TRICEPS),
            badge = DiaryRecordBadge.ExerciseCount(5),
            isToday = true,
        ),
        titleText = "胸肌与三头",
        titleHighlights = emptyList(),
        dateText = "12月10日 周四",
        dateHighlights = emptyList(),
        detail = HomeSearchDetail.MatchedExercises(
            exercises = listOf(
                HomeSearchExerciseRow(
                    name = "平板杠铃卧推",
                    nameHighlights = listOf(HighlightRange(4, 6)),
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(60.0, WeightUnit.KG, WeightBasis.TOTAL),
                            reps = RepsSpec.Uniform(8),
                            sets = 4,
                        ),
                    ),
                ),
                HomeSearchExerciseRow(
                    name = "上斜哑铃卧推",
                    nameHighlights = listOf(HighlightRange(4, 6)),
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(22.5, WeightUnit.KG, WeightBasis.PER_SIDE),
                            reps = RepsSpec.Uniform(8),
                            sets = 2,
                        ),
                        SetGroup(
                            load = Load.Weighted(22.5, WeightUnit.KG, WeightBasis.PER_SIDE),
                            reps = RepsSpec.Uniform(7),
                            sets = 2,
                        ),
                    ),
                ),
            ),
        ),
    ),
    HomeSearchResultItem(
        record = DiaryRecordItem(
            date = DiaryDate("2026-12-09"),
            title = DiaryRecordTitle.Focus(TrainingFocus.CHEST_TRICEPS),
            badge = DiaryRecordBadge.ExerciseCount(5),
            isToday = false,
        ),
        titleText = "胸肌与三头",
        titleHighlights = emptyList(),
        dateText = "12月9日 周三",
        dateHighlights = emptyList(),
        detail = HomeSearchDetail.NoteExcerpt(
            excerpt = "今天左肩膀前束有点紧，上斜哑铃稍微降了点重量，下次热身多做几组肩外旋…",
            highlights = listOf(HighlightRange(3, 5)),
        ),
    ),
    HomeSearchResultItem(
        record = DiaryRecordItem(
            date = DiaryDate("2026-12-08"),
            title = DiaryRecordTitle.Focus(TrainingFocus.BACK_BICEPS),
            badge = DiaryRecordBadge.ExerciseCount(5),
            isToday = false,
        ),
        titleText = "背部与二头",
        titleHighlights = listOf(HighlightRange(0, 2)),
        dateText = "12月8日 周二",
        dateHighlights = emptyList(),
        detail = HomeSearchDetail.FocusPreview(
            exercises = listOf(
                HomeSearchExerciseRow(
                    name = "引体向上",
                    nameHighlights = emptyList(),
                    groups = listOf(
                        SetGroup(
                            load = Load.Bodyweight,
                            reps = RepsSpec.Uniform(8),
                            sets = 4,
                        ),
                    ),
                ),
                HomeSearchExerciseRow(
                    name = "俯身杠铃划船",
                    nameHighlights = emptyList(),
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(65.0, WeightUnit.KG, WeightBasis.TOTAL),
                            reps = RepsSpec.Uniform(8),
                            sets = 4,
                        ),
                    ),
                ),
            ),
        ),
    ),
    HomeSearchResultItem(
        record = DiaryRecordItem(
            date = DiaryDate("2026-12-07"),
            title = DiaryRecordTitle.RestDay,
            badge = DiaryRecordBadge.RestDay,
            isToday = false,
        ),
        titleText = "休息与恢复日",
        titleHighlights = emptyList(),
        dateText = "12月7日 周一",
        dateHighlights = listOf(HighlightRange(0, 5)),
        detail = HomeSearchDetail.DateOnly,
    ),
)

private val PreviewSearchResultsEn = listOf(
    HomeSearchResultItem(
        record = DiaryRecordItem(
            date = DiaryDate("2026-12-10"),
            title = DiaryRecordTitle.Focus(TrainingFocus.CHEST_TRICEPS),
            badge = DiaryRecordBadge.ExerciseCount(5),
            isToday = true,
        ),
        titleText = "Chest & Triceps",
        titleHighlights = emptyList(),
        dateText = "Thu, Dec 10",
        dateHighlights = emptyList(),
        detail = HomeSearchDetail.MatchedExercises(
            exercises = listOf(
                HomeSearchExerciseRow(
                    name = "Flat Barbell Bench Press",
                    nameHighlights = listOf(HighlightRange(13, 18)),
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(60.0, WeightUnit.KG, WeightBasis.TOTAL),
                            reps = RepsSpec.Uniform(8),
                            sets = 4,
                        ),
                    ),
                ),
                HomeSearchExerciseRow(
                    name = "Incline Dumbbell Bench Press",
                    nameHighlights = listOf(HighlightRange(17, 22)),
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(22.5, WeightUnit.KG, WeightBasis.PER_SIDE),
                            reps = RepsSpec.Uniform(8),
                            sets = 2,
                        ),
                        SetGroup(
                            load = Load.Weighted(22.5, WeightUnit.KG, WeightBasis.PER_SIDE),
                            reps = RepsSpec.Uniform(7),
                            sets = 2,
                        ),
                    ),
                ),
            ),
        ),
    ),
    HomeSearchResultItem(
        record = DiaryRecordItem(
            date = DiaryDate("2026-12-09"),
            title = DiaryRecordTitle.Focus(TrainingFocus.CHEST_TRICEPS),
            badge = DiaryRecordBadge.ExerciseCount(5),
            isToday = false,
        ),
        titleText = "Chest & Triceps",
        titleHighlights = emptyList(),
        dateText = "Wed, Dec 9",
        dateHighlights = emptyList(),
        detail = HomeSearchDetail.NoteExcerpt(
            excerpt = "Left shoulder felt a bit tight today, lowered incline dumbbell weight slightly…",
            highlights = listOf(HighlightRange(5, 13)),
        ),
    ),
    HomeSearchResultItem(
        record = DiaryRecordItem(
            date = DiaryDate("2026-12-08"),
            title = DiaryRecordTitle.Focus(TrainingFocus.BACK_BICEPS),
            badge = DiaryRecordBadge.ExerciseCount(5),
            isToday = false,
        ),
        titleText = "Back & Biceps",
        titleHighlights = listOf(HighlightRange(0, 4)),
        dateText = "Tue, Dec 8",
        dateHighlights = emptyList(),
        detail = HomeSearchDetail.FocusPreview(
            exercises = listOf(
                HomeSearchExerciseRow(
                    name = "Pull-Up",
                    nameHighlights = emptyList(),
                    groups = listOf(
                        SetGroup(
                            load = Load.Bodyweight,
                            reps = RepsSpec.Uniform(8),
                            sets = 4,
                        ),
                    ),
                ),
                HomeSearchExerciseRow(
                    name = "Barbell Bent-Over Row",
                    nameHighlights = emptyList(),
                    groups = listOf(
                        SetGroup(
                            load = Load.Weighted(65.0, WeightUnit.KG, WeightBasis.TOTAL),
                            reps = RepsSpec.Uniform(8),
                            sets = 4,
                        ),
                    ),
                ),
            ),
        ),
    ),
    HomeSearchResultItem(
        record = DiaryRecordItem(
            date = DiaryDate("2026-12-07"),
            title = DiaryRecordTitle.RestDay,
            badge = DiaryRecordBadge.RestDay,
            isToday = false,
        ),
        titleText = "Rest & Recovery",
        titleHighlights = emptyList(),
        dateText = "Mon, Dec 7",
        dateHighlights = listOf(HighlightRange(5, 10)),
        detail = HomeSearchDetail.DateOnly,
    ),
)

@Preview(name = "HomeScreen - 浅色", showBackground = true, widthDp = 412, heightDp = 844, locale = "zh-rCN")
@Composable
private fun HomeScreenLightPreview() {
    FitLogTheme {
        HomeScreen(
            state = HomeUiState(loadState = HomeLoadState.Ready(PreviewSections)),
            onAction = {},
        )
    }
}

@Preview(name = "HomeScreen - 搜索展开空态", showBackground = true, widthDp = 412, heightDp = 844, locale = "zh-rCN")
@Composable
private fun HomeScreenSearchExpandedPreview() {
    FitLogTheme {
        HomeScreen(
            state = HomeUiState(
                loadState = HomeLoadState.Ready(PreviewSections),
                isSearchExpanded = true,
                searchQuery = "",
            ),
            onAction = {},
        )
    }
}

@Preview(name = "HomeScreen - 搜索结果浅色", showBackground = true, widthDp = 412, heightDp = 920, locale = "zh-rCN")
@Composable
private fun HomeScreenSearchResultsLightPreview() {
    FitLogTheme {
        HomeScreen(
            state = HomeUiState(
                loadState = HomeLoadState.Ready(PreviewSections),
                isSearchExpanded = true,
                searchQuery = "卧推",
                searchResults = PreviewSearchResultsZh,
            ),
            onAction = {},
        )
    }
}

@Preview(
    name = "HomeScreen - 搜索结果深色",
    showBackground = true,
    widthDp = 412,
    heightDp = 920,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HomeScreenSearchResultsDarkPreview() {
    FitLogTheme(darkTheme = true) {
        HomeScreen(
            state = HomeUiState(
                loadState = HomeLoadState.Ready(PreviewSections),
                isSearchExpanded = true,
                searchQuery = "卧推",
                searchResults = PreviewSearchResultsZh,
            ),
            onAction = {},
        )
    }
}

@Preview(name = "HomeScreen - Search Compact EN", showBackground = true, widthDp = 360, heightDp = 920)
@Composable
private fun HomeScreenSearchCompactEnPreview() {
    FitLogTheme {
        HomeScreen(
            state = HomeUiState(
                loadState = HomeLoadState.Ready(PreviewSections),
                isSearchExpanded = true,
                searchQuery = "Bench",
                searchResults = PreviewSearchResultsEn,
            ),
            onAction = {},
        )
    }
}
