package com.example.fitlog.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

@Composable
fun CalendarRoute(
    viewModel: CalendarViewModel,
    onJumpToday: () -> Unit,
    onOpenDay: (String) -> Unit,
    onOpenCatalog: () -> Unit,
    onChangeVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CalendarScreen(
        uiState = uiState,
        onRefreshClick = viewModel::refresh,
        onJumpToday = onJumpToday,
        onOpenDay = onOpenDay,
        onOpenCatalog = onOpenCatalog,
        onChangeVault = onChangeVault,
        modifier = modifier,
    )
}

@Composable
fun CalendarScreen(
    uiState: CalendarUiState,
    onRefreshClick: () -> Unit,
    onJumpToday: () -> Unit,
    onOpenDay: (String) -> Unit,
    onOpenCatalog: () -> Unit,
    onChangeVault: () -> Unit,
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
                            text = stringResource(R.string.calendar_title),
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
                        onClick = onOpenCatalog,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.settings_24px),
                            contentDescription = stringResource(R.string.today_open_catalog),
                        )
                    }
                    IconButton(
                        onClick = onChangeVault,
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
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .consumeWindowInsets(innerPadding),
        ) {
            when {
                uiState.isLoading && uiState.months.isEmpty() -> {
                    LoadingPage(
                        modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
                    )
                }
                uiState.errorMessage != null && uiState.months.isEmpty() -> {
                    MessagePage(
                        title = stringResource(R.string.home_error_title),
                        supportingText = uiState.errorMessage.takeIf { it.isNotBlank() },
                        isError = true,
                        actionLabel = stringResource(R.string.home_retry),
                        onAction = onRefreshClick,
                        modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (uiState.isRefreshing) {
                            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        WeekdayHeaderRow(
                            modifier = Modifier
                                .widthIn(max = PageMaxWidth)
                                .fillMaxWidth()
                                .padding(horizontal = pageMargin(), vertical = 8.dp),
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = PageMaxWidth)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(
                                start = pageMargin(),
                                end = pageMargin(),
                                top = 16.dp,
                                bottom = innerPadding.calculateBottomPadding() + 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(28.dp),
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
                            items(
                                items = uiState.months,
                                key = { it.key },
                                contentType = { "calendar-month" },
                            ) { monthSection ->
                                CalendarMonthBlock(
                                    section = monthSection,
                                    onOpenDay = onOpenDay,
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

            JumpTodayPill(
                onClick = onJumpToday,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = innerPadding.calculateBottomPadding() + 20.dp),
            )
        }
    }
}

@Composable
private fun WeekdayHeaderRow(
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val weekdayLabels = remember(locale) {
        WEEKDAYS_SUNDAY_FIRST.map { dayOfWeek ->
            dayOfWeek.getDisplayName(JavaTextStyle.SHORT, locale)
        }
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(TILE_SPACING),
    ) {
        weekdayLabels.forEach { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Clip,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CalendarMonthBlock(
    section: CalendarMonthSection,
    onOpenDay: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.getDefault()
    val monthTitle = remember(section.yearMonth, locale) {
        formatMonthHeading(section.yearMonth, locale)
    }
    val gridRows = remember(section) {
        val slots = buildList<CalendarDayCell?> {
            repeat(section.leadingEmptySlots) { add(null) }
            addAll(section.days)
            val remainder = size % DAYS_PER_WEEK
            if (remainder != 0) {
                repeat(DAYS_PER_WEEK - remainder) { add(null) }
            }
        }
        slots.chunked(DAYS_PER_WEEK)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = monthTitle,
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.calendar_month_summary, section.recordedCount),
                style = FitLogTokens.type.count,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(TILE_SPACING),
        ) {
            gridRows.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(TILE_SPACING),
                ) {
                    week.forEach { cell ->
                        if (cell == null) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                            )
                        } else {
                            CalendarDayTile(
                                cell = cell,
                                onClick = { onOpenDay(cell.dateIso) },
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayTile(
    cell: CalendarDayCell,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val containerColor = if (cell.hasEntry) {
        when (cell.tone) {
            CalendarTileTone.PRIMARY -> scheme.primaryContainer
            CalendarTileTone.SECONDARY -> scheme.secondaryContainer
            CalendarTileTone.TERTIARY -> scheme.tertiaryContainer
        }
    } else {
        Color.Transparent
    }
    val contentColor = if (cell.hasEntry) {
        when (cell.tone) {
            CalendarTileTone.PRIMARY -> scheme.onPrimaryContainer
            CalendarTileTone.SECONDARY -> scheme.onSecondaryContainer
            CalendarTileTone.TERTIARY -> scheme.onTertiaryContainer
        }
    } else {
        scheme.onSurfaceVariant.copy(alpha = if (cell.isFuture) 0.38f else 0.72f)
    }
    val border = when {
        cell.isToday && cell.hasEntry -> BorderStroke(2.dp, scheme.primary)
        cell.isToday -> BorderStroke(2.dp, scheme.primary)
        !cell.hasEntry -> BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.55f))
        else -> null
    }
    val tileShape = MaterialTheme.shapes.medium
    val daySemantics = Modifier.semantics {
        contentDescription = cell.dateIso
    }

    if (cell.hasEntry) {
        Surface(
            onClick = onClick,
            modifier = modifier.then(daySemantics),
            shape = tileShape,
            color = containerColor,
            contentColor = contentColor,
            border = border,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = cell.dayOfMonth.toString(),
                    style = FitLogTokens.type.count,
                    maxLines = 1,
                )
            }
        }
    } else {
        Surface(
            modifier = modifier.then(daySemantics),
            shape = tileShape,
            color = containerColor,
            contentColor = contentColor,
            border = border,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = cell.dayOfMonth.toString(),
                    style = FitLogTokens.type.cardMeta,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun JumpTodayPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shadowElevation = 4.dp,
        tonalElevation = 2.dp,
    ) {
        Text(
            text = "${stringResource(R.string.calendar_jump_today)} ↓",
            style = MaterialTheme.typography.labelLargeEmphasized,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            maxLines = 1,
        )
    }
}

private fun formatMonthHeading(yearMonth: YearMonth, locale: Locale): String {
    val pattern = if (locale.language == Locale.CHINESE.language) {
        "yyyy年M月"
    } else {
        "MMMM yyyy"
    }
    return yearMonth.format(DateTimeFormatter.ofPattern(pattern, locale))
}

private const val DAYS_PER_WEEK = 7
private val TILE_SPACING = 8.dp
private val WEEKDAYS_SUNDAY_FIRST = listOf(
    DayOfWeek.SUNDAY,
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
)

@Preview(showBackground = true)
@Composable
private fun CalendarScreenPreview() {
    val today = LocalDate.of(2026, 4, 15)
    val sampleEntries = listOf(
        DiaryFileEntry(
            date = DiaryDate("2026-04-15"),
            fileName = "2026-04-15.md",
            absolutePath = "/vault/2026-04-15.md",
            lastModifiedMillis = 0L,
            sizeBytes = 256L,
            preview = "哑铃平板卧推",
        ),
        DiaryFileEntry(
            date = DiaryDate("2026-04-12"),
            fileName = "2026-04-12.md",
            absolutePath = "/vault/2026-04-12.md",
            lastModifiedMillis = 0L,
            sizeBytes = 198L,
            preview = "深蹲",
        ),
        DiaryFileEntry(
            date = DiaryDate("2026-04-08"),
            fileName = "2026-04-08.md",
            absolutePath = "/vault/2026-04-08.md",
            lastModifiedMillis = 0L,
            sizeBytes = 140L,
            preview = "引体向上",
        ),
        DiaryFileEntry(
            date = DiaryDate("2026-03-29"),
            fileName = "2026-03-29.md",
            absolutePath = "/vault/2026-03-29.md",
            lastModifiedMillis = 0L,
            sizeBytes = 120L,
            preview = "慢跑 5km",
        ),
    )
    FitLogTheme(dynamicColor = false) {
        CalendarScreen(
            uiState = CalendarUiState(
                vaultName = "FitLog",
                isLoading = false,
                months = buildCalendarMonths(sampleEntries, today = today),
                totalRecordedDays = sampleEntries.size,
            ),
            onRefreshClick = {},
            onJumpToday = {},
            onOpenDay = {},
            onOpenCatalog = {},
            onChangeVault = {},
        )
    }
}
