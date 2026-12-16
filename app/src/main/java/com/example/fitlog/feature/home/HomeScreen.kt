package com.example.fitlog.feature.home

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.TrainingFocus
import com.example.fitlog.core.ui.components.FitLogConfirmDialog
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.format.formatDisplayDate
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.feature.home.components.HomeDiarySectionBlock
import com.example.fitlog.feature.home.components.HomeEmptyCard
import com.example.fitlog.feature.home.components.HomeTopBar

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onOpenDiary: (DiaryDate) -> Unit,
    onOpenToday: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshIfNeeded()
    }

    val onAction: (HomeAction) -> Unit = remember(viewModel, onOpenDiary, onOpenToday) {
        { action ->
            when (action) {
                is HomeAction.OpenDiary -> onOpenDiary(action.date)
                HomeAction.OpenToday -> onOpenToday()
                HomeAction.OpenCalendar -> Unit
                HomeAction.OpenSearch -> Unit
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
    val listState = rememberLazyListState()
    val isScrolled by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    FitLogPageScaffold(
        modifier = modifier,
        topBar = {
            HomeTopBar(
                onOpenCalendar = { onAction(HomeAction.OpenCalendar) },
                onOpenSearch = { onAction(HomeAction.OpenSearch) },
            )
        },
        isScrolled = isScrolled,
        bottomOverlay = {
            if (state.loadState is HomeLoadState.Ready) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(end = pageMargin(), bottom = 20.dp),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    FilledIconButton(
                        onClick = { onAction(HomeAction.OpenToday) },
                        shape = CircleShape,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = FitLogTokens.colors.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .size(56.dp)
                            .fitLogShadow(
                                level = FitLogShadow.PrimaryBlue,
                                shape = CircleShape,
                            ),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.add_24px),
                            contentDescription = stringResource(R.string.home_cd_new_log),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        when (val loadState = state.loadState) {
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
                                onOpenDiary = { item -> onAction(HomeAction.OpenDiary(item.date)) },
                                onRequestDelete = { item -> onAction(HomeAction.RequestDelete(item)) },
                            )
                        }
                    }
                }
            }
        }
    }

    when (val overlay = state.overlay) {
        HomeOverlay.None -> Unit
        is HomeOverlay.ConfirmDelete -> {
            val dateText = formatDisplayDate(overlay.item.date)
            FitLogConfirmDialog(
                title = stringResource(R.string.home_confirm_delete_title),
                message = stringResource(R.string.home_confirm_delete_message, dateText),
                confirmLabel = stringResource(R.string.common_delete),
                dismissLabel = stringResource(R.string.common_cancel),
                isDestructive = true,
                confirmEnabled = !overlay.isSubmitting,
                dismissEnabled = !overlay.isSubmitting,
                onConfirm = { onAction(HomeAction.ConfirmDelete) },
                onDismiss = {
                    if (!overlay.isSubmitting) {
                        onAction(HomeAction.DismissOverlay)
                    }
                },
            )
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
            HomeDiaryItem(
                date = DiaryDate("2026-12-10"),
                title = HomeDiaryTitle.Focus(TrainingFocus.CHEST_TRICEPS),
                badge = HomeDiaryBadge.ExerciseCount(5),
                isToday = true,
            ),
            HomeDiaryItem(
                date = DiaryDate("2026-12-08"),
                title = HomeDiaryTitle.Focus(TrainingFocus.BACK_BICEPS),
                badge = HomeDiaryBadge.ExerciseCount(5),
                isToday = false,
            ),
            HomeDiaryItem(
                date = DiaryDate("2026-12-07"),
                title = HomeDiaryTitle.RestDay,
                badge = HomeDiaryBadge.RestDay,
                isToday = false,
            ),
        ),
    ),
    HomeDiarySection(
        key = HomeGroupKey.LastWeek,
        items = listOf(
            HomeDiaryItem(
                date = DiaryDate("2026-12-05"),
                title = HomeDiaryTitle.Focus(TrainingFocus.LEGS_CORE),
                badge = HomeDiaryBadge.ExerciseCount(4),
                isToday = false,
            ),
            HomeDiaryItem(
                date = DiaryDate("2026-12-03"),
                title = HomeDiaryTitle.Template("肩部推举日"),
                badge = HomeDiaryBadge.ExerciseCount(4),
                isToday = false,
            ),
            HomeDiaryItem(
                date = DiaryDate("2026-12-01"),
                title = HomeDiaryTitle.Focus(TrainingFocus.CHEST_TRICEPS),
                badge = HomeDiaryBadge.ExerciseCount(4),
                isToday = false,
            ),
        ),
    ),
)

@Preview(name = "HomeScreen - 浅色", showBackground = true, widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
private fun HomeScreenLightPreview() {
    FitLogTheme {
        HomeScreen(
            state = HomeUiState(loadState = HomeLoadState.Ready(PreviewSections)),
            onAction = {},
        )
    }
}

@Preview(
    name = "HomeScreen - 深色",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HomeScreenDarkPreview() {
    FitLogTheme(darkTheme = true) {
        HomeScreen(
            state = HomeUiState(loadState = HomeLoadState.Ready(PreviewSections)),
            onAction = {},
        )
    }
}
