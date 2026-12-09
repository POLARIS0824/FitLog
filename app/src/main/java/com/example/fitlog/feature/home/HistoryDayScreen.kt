package com.example.fitlog.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.LoadingPage
import com.example.fitlog.core.ui.components.MessagePage
import com.example.fitlog.core.ui.components.PageMaxWidth
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryDayRoute(
    viewModel: HistoryDayViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HistoryDayScreen(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::retry,
        onClearReviewError = viewModel::clearReviewError,
        onAppendReview = viewModel::appendReview,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryDayScreen(
    uiState: HistoryDayUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onClearReviewError: () -> Unit,
    onAppendReview: (String, () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showReviewSheet by rememberSaveable { mutableStateOf(false) }
    var reviewDraft by rememberSaveable { mutableStateOf("") }
    val locale = Locale.getDefault()
    val formattedHeader = remember(uiState.dateIso, locale) {
        formatHistoryDateHeader(uiState.dateIso, locale)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = FitLogTokens.colors.noteCanvas,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.arrow_back_24px),
                            contentDescription = stringResource(R.string.history_back),
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = formattedHeader,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (formattedHeader != uiState.dateIso) {
                            Text(
                                text = uiState.dateIso,
                                style = FitLogTokens.type.cardMeta,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = FitLogTokens.colors.noteCanvas,
                    scrolledContainerColor = FitLogTokens.colors.noteCanvas,
                ),
            )
        },
    ) { innerPadding ->
        val ambientGradient = Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f),
            ),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .consumeWindowInsets(innerPadding),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(200.dp)
                    .background(ambientGradient),
            )

            when {
                uiState.isLoading && uiState.content.isEmpty() -> {
                    LoadingPage(
                        modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
                    )
                }
                uiState.errorMessage != null && uiState.content.isEmpty() -> {
                    MessagePage(
                        title = stringResource(R.string.home_error_title),
                        supportingText = uiState.errorMessage.takeIf { it.isNotBlank() },
                        isError = true,
                        actionLabel = stringResource(R.string.home_retry),
                        onAction = onRetry,
                        modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding()),
                    )
                }
                uiState.content.isBlank() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                start = pageMargin(),
                                end = pageMargin(),
                                bottom = innerPadding.calculateBottomPadding() + 96.dp,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.history_empty_content),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        SelectionContainer {
                            Text(
                                text = uiState.content.trimEnd(),
                                style = FitLogTokens.type.noteBody,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .widthIn(max = PageMaxWidth)
                                    .fillMaxWidth()
                                    .padding(
                                        start = pageMargin() + 4.dp,
                                        end = pageMargin() + 4.dp,
                                        top = 12.dp,
                                        bottom = innerPadding.calculateBottomPadding() + 104.dp,
                                    ),
                            )
                        }
                    }
                }
            }

            if (uiState.errorMessage == null) {
                AddReviewPill(
                    onClick = {
                        onClearReviewError()
                        showReviewSheet = true
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = innerPadding.calculateBottomPadding() + 20.dp),
                )
            }
        }
    }

    if (showReviewSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = {
                if (!uiState.isAppendingReview) {
                    showReviewSheet = false
                }
            },
            sheetState = sheetState,
            containerColor = FitLogTokens.colors.sheet,
        ) {
            ReviewSheetContent(
                draft = reviewDraft,
                onDraftChange = { reviewDraft = it },
                isSaving = uiState.isAppendingReview,
                errorMessage = uiState.reviewErrorMessage,
                onSave = {
                    onAppendReview(reviewDraft) {
                        reviewDraft = ""
                        showReviewSheet = false
                    }
                },
            )
        }
    }
}

@Composable
private fun AddReviewPill(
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
            text = stringResource(R.string.history_add_review),
            style = MaterialTheme.typography.labelLargeEmphasized,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun ReviewSheetContent(
    draft: String,
    onDraftChange: (String) -> Unit,
    isSaving: Boolean,
    errorMessage: String?,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.history_add_review),
            style = MaterialTheme.typography.titleMediumEmphasized,
            color = MaterialTheme.colorScheme.onSurface,
        )
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = !isSaving,
            minLines = 3,
            maxLines = 6,
            placeholder = {
                Text(
                    text = stringResource(R.string.history_review_placeholder),
                    style = MaterialTheme.typography.bodyLarge,
                )
            },
            textStyle = FitLogTokens.type.noteBody,
            shape = MaterialTheme.shapes.large,
        )
        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
        ) {
            Button(
                onClick = onSave,
                enabled = draft.isNotBlank() && !isSaving,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(text = stringResource(R.string.history_review_save))
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

private fun formatHistoryDateHeader(dateIso: String, locale: Locale): String {
    val date = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
    val pattern = if (locale.language == Locale.CHINESE.language) {
        "yyyy年M月d日 · E"
    } else {
        "EEE, MMM d, yyyy"
    }
    return date.format(DateTimeFormatter.ofPattern(pattern, locale))
}

@Preview(showBackground = true)
@Composable
private fun HistoryDayPreview() {
    FitLogTheme(dynamicColor = false) {
        HistoryDayScreen(
            uiState = HistoryDayUiState(
                dateIso = "2026-04-12",
                isLoading = false,
                fileExists = true,
                content = """
                    ---
                    tags:
                      - 胸与三头
                    ---

                    - 今天状态不错，肩部热身很充分。
                    - **哑铃平板卧推**：单边 22.5kg 4×10
                    - **双杠臂屈伸**：4×12
                    - 回顾（2026-04-15）：第二天胸肌酸痛感刚好，下次可以尝试 25kg。
                """.trimIndent(),
            ),
            onBack = {},
            onRetry = {},
            onClearReviewError = {},
            onAppendReview = { _, _ -> },
        )
    }
}
