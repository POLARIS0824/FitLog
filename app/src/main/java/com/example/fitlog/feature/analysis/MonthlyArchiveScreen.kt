package com.example.fitlog.feature.analysis

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.analysis.MonthlyTonnageItem
import com.example.fitlog.core.ui.components.FitLogBackButton
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.components.FitLogTopBar
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.format.formatMonthLabel
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular

@Composable
fun MonthlyArchiveRoute(
    viewModel: MonthlyArchiveViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshIfNeeded()
    }

    MonthlyArchiveScreen(
        state = state,
        onBack = onBack,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@Composable
fun MonthlyArchiveScreen(
    state: MonthlyArchiveUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val isScrolled by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val colors = FitLogTokens.colors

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
            MonthlyArchiveLoadState.Loading -> {
                FitLogLoadingPage(
                    modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
                )
            }
            is MonthlyArchiveLoadState.Error -> {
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
                                onClick = onRetry,
                            )
                        },
                    )
                }
            }
            is MonthlyArchiveLoadState.Ready -> {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding(),
                        bottom = navBarBottom + 32.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = "archive_page_header") {
                        FitLogDocumentTitle(
                            text = stringResource(R.string.analysis_archive_tonnage_title),
                        )
                    }

                    item(key = "archive_months_card") {
                        FitLogCard(modifier = Modifier.padding(horizontal = pageMargin())) {
                            if (loadState.months.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.analysis_archive_tonnage_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.inkMuted,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 24.dp),
                                )
                            } else {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    loadState.months.forEachIndexed { index, item ->
                                        if (index > 0) {
                                            FitLogDivider()
                                        }
                                        MonthlyTonnageRow(
                                            item = item,
                                            isLatest = index == 0,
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
private fun MonthlyTonnageRow(
    item: MonthlyTonnageItem,
    isLatest: Boolean,
) {
    val colors = FitLogTokens.colors
    val monthTitle = stringResource(
        R.string.calendar_month_title,
        item.yearMonth.year,
        formatMonthLabel(item.yearMonth.monthValue),
    )
    val (volumeText, isTon) = formatVolumeTonsOrKg(item.totalVolumeKg)
    val unit = stringResource(
        if (isTon) R.string.analysis_metric_volume_unit_ton else R.string.analysis_metric_volume_unit_kg,
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = monthTitle,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    R.string.analysis_archive_tonnage_meta,
                    item.trainingDays,
                    item.totalEffectiveSets,
                    item.prBreakthroughCount,
                ),
                style = MaterialTheme.typography.bodySmall.tabular,
                color = colors.inkSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        FitLogPill(
            text = "$volumeText $unit",
            tone = if (isLatest) FitLogPillTone.Accent else FitLogPillTone.Neutral,
        )
    }
}
