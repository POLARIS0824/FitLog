package com.example.fitlog.feature.analysis

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogBackButton
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.FitLogTopBar
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.feature.analysis.components.exerciseLibraryItems

@Composable
fun ExerciseLibraryRoute(
    viewModel: ExerciseLibraryViewModel,
    onBack: () -> Unit,
    onOpenExerciseHistory: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshIfNeeded()
    }

    val onAction: (ExerciseLibraryAction) -> Unit = remember(viewModel, onOpenExerciseHistory) {
        { action ->
            when (action) {
                is ExerciseLibraryAction.OpenExerciseHistory -> onOpenExerciseHistory(action.exerciseKey)
                else -> viewModel.onAction(action)
            }
        }
    }

    ExerciseLibraryScreen(
        state = state,
        onBack = onBack,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
fun ExerciseLibraryScreen(
    state: ExerciseLibraryUiState,
    onBack: () -> Unit,
    onAction: (ExerciseLibraryAction) -> Unit,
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
            FitLogTopBar(
                title = "",
                navigationIcon = { FitLogBackButton(onClick = onBack) },
            )
        },
        isScrolled = isScrolled,
    ) { innerPadding ->
        when (val loadState = state.loadState) {
            ExerciseLibraryLoadState.Loading -> {
                FitLogLoadingPage(
                    modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                )
            }
            is ExerciseLibraryLoadState.Error -> {
                val errorMessage = when (val error = loadState.error) {
                    AnalysisError.Generic -> stringResource(R.string.analysis_error_generic)
                    is AnalysisError.Message -> error.text
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                        .padding(horizontal = pageMargin(), vertical = 16.dp)
                        .navigationBarsPadding(),
                ) {
                    FitLogErrorBanner(
                        message = errorMessage,
                        actions = {
                            FitLogErrorBannerAction(
                                label = stringResource(R.string.common_retry),
                                onClick = { onAction(ExerciseLibraryAction.RetryLoad) },
                            )
                        },
                    )
                }
            }
            is ExerciseLibraryLoadState.Ready -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding(),
                        bottom = navBarBottom + 32.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "library_page_header") {
                        FitLogDocumentTitle(
                            text = stringResource(R.string.analysis_archive_library_title),
                        )
                    }
                    exerciseLibraryItems(
                        searchQuery = state.searchQuery,
                        availableFilters = loadState.availableFilters,
                        selectedFilter = state.selectedFilter,
                        exercises = loadState.filteredExercises,
                        totalExerciseCount = loadState.totalExerciseCount,
                        onSearchQueryChange = { onAction(ExerciseLibraryAction.UpdateSearchQuery(it)) },
                        onSelectFilter = { onAction(ExerciseLibraryAction.SelectMuscleFilter(it)) },
                        onOpenExerciseHistory = { onAction(ExerciseLibraryAction.OpenExerciseHistory(it)) },
                    )
                }
            }
        }
    }
}
