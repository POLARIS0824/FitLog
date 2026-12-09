package com.example.fitlog.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.DiaryFileEntry
import com.example.fitlog.core.ui.components.ErrorBanner
import com.example.fitlog.core.ui.components.ErrorBannerAction
import com.example.fitlog.core.ui.components.LoadingPage
import com.example.fitlog.core.ui.components.MessagePage
import com.example.fitlog.core.ui.components.PageMaxWidth
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onChangeVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HomeScreen(
        uiState = uiState,
        onRefreshClick = viewModel::refresh,
        onChangeVaultClick = onChangeVault,
        modifier = modifier,
    )
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onRefreshClick: () -> Unit,
    onChangeVaultClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(listState)
    val motion = MaterialTheme.motionScheme

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = FitLogTokens.colors.page,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.home_title),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (uiState.vaultName.isNotBlank()) {
                            Text(
                                text = uiState.vaultName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefreshClick,
                        enabled = !uiState.isLoading && !uiState.isRefreshing,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.refresh_24px),
                            contentDescription = stringResource(R.string.home_refresh),
                        )
                    }
                    IconButton(
                        onClick = onChangeVaultClick,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.folder_open_24px),
                            contentDescription = stringResource(R.string.home_change_vault),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = FitLogTokens.colors.page,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        when {
            uiState.isLoading && uiState.diaries.isEmpty() -> {
                LoadingPage(modifier = Modifier.padding(innerPadding))
            }
            uiState.errorMessage != null && uiState.diaries.isEmpty() -> {
                MessagePage(
                    title = stringResource(R.string.home_error_title),
                    supportingText = uiState.errorMessage.takeIf { it.isNotBlank() },
                    isError = true,
                    actionLabel = stringResource(R.string.home_retry),
                    onAction = onRefreshClick,
                    modifier = Modifier.padding(innerPadding),
                )
            }
            uiState.diaries.isEmpty() -> {
                MessagePage(
                    title = stringResource(R.string.home_empty_title),
                    supportingText = stringResource(R.string.home_empty_body),
                    actionLabel = stringResource(R.string.home_refresh),
                    onAction = onRefreshClick,
                    modifier = Modifier.padding(innerPadding),
                )
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                        .consumeWindowInsets(innerPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (uiState.isRefreshing) {
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = PageMaxWidth)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = pageMargin(),
                            end = pageMargin(),
                            top = 8.dp,
                            bottom = innerPadding.calculateBottomPadding() + 16.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (uiState.errorMessage != null) {
                            item(key = "error") {
                                ErrorBanner(
                                    message = uiState.errorMessage.ifBlank {
                                        stringResource(R.string.home_error_title)
                                    },
                                    actions = {
                                        ErrorBannerAction(
                                            label = stringResource(R.string.home_retry),
                                            onClick = onRefreshClick,
                                        )
                                    },
                                )
                            }
                        }
                        item(key = "count") {
                            Text(
                                text = stringResource(R.string.home_diary_count, uiState.diaries.size),
                                style = FitLogTokens.type.count,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        }
                        items(
                            items = uiState.diaries,
                            key = { it.date.iso },
                            contentType = { "diary-entry" },
                        ) { entry ->
                            DiaryEntryCard(
                                entry = entry,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = motion.defaultEffectsSpec(),
                                    placementSpec = motion.defaultSpatialSpec(),
                                    fadeOutSpec = motion.fastEffectsSpec(),
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiaryEntryCard(
    entry: DiaryFileEntry,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        colors = CardDefaults.cardColors(containerColor = FitLogTokens.colors.card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry.date.iso,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = entry.fileName,
                    style = FitLogTokens.type.cardMeta,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (entry.preview.isNotBlank()) {
                Text(
                    text = entry.preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeEmptyPreview() {
    FitLogTheme(dynamicColor = false) {
        HomeScreen(
            uiState = HomeUiState(
                vaultName = "FitLog",
                isLoading = false,
            ),
            onRefreshClick = {},
            onChangeVaultClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeListPreview() {
    FitLogTheme(dynamicColor = false) {
        HomeScreen(
            uiState = HomeUiState(
                vaultName = "FitLog",
                isLoading = false,
                diaries = listOf(
                    DiaryFileEntry(
                        date = DiaryDate("2026-04-12"),
                        fileName = "2026-04-12.md",
                        absolutePath = "/storage/emulated/0/FitLog/2026-04-12.md",
                        lastModifiedMillis = 0L,
                        sizeBytes = 256L,
                        preview = "哑铃平板卧推 22.5kg x 10 x 4，哑铃上斜卧推 20kg x 10 x 3",
                    ),
                    DiaryFileEntry(
                        date = DiaryDate("2026-04-10"),
                        fileName = "2026-04-10.md",
                        absolutePath = "/storage/emulated/0/FitLog/2026-04-10.md",
                        lastModifiedMillis = 0L,
                        sizeBytes = 198L,
                        preview = "自重引体向上 8 x 4，高位下拉 55kg x 12 x 4",
                    ),
                ),
            ),
            onRefreshClick = {},
            onChangeVaultClick = {},
        )
    }
}
