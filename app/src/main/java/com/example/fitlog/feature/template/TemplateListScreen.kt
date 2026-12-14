package com.example.fitlog.feature.template

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogErrorBanner
import com.example.fitlog.core.ui.components.FitLogErrorBannerAction
import com.example.fitlog.core.ui.components.FitLogLoadingPage
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.feature.template.components.ReorderableTemplateCard
import com.example.fitlog.feature.template.components.TemplateNameSheet
import com.example.fitlog.feature.template.components.TemplateTopBar

@Composable
fun TemplateListRoute(
    viewModel: TemplateListViewModel,
    onBack: () -> Unit,
    onOpenTemplate: (TrainingTemplateId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onAction: (TemplateListAction) -> Unit = remember(viewModel, onBack, onOpenTemplate) {
        { action ->
            when (action) {
                TemplateListAction.Back -> onBack()
                is TemplateListAction.OpenTemplate -> onOpenTemplate(action.templateId)
                else -> viewModel.onAction(action)
            }
        }
    }

    TemplateListScreen(
        state = state,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
private fun TemplateListScreen(
    state: TemplateListUiState,
    onAction: (TemplateListAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FitLogTokens.colors
    val scrollState = rememberScrollState()
    val isScrolled by remember(scrollState) {
        derivedStateOf { scrollState.value > 0 }
    }

    BackHandler(enabled = state.isReordering) {
        onAction(TemplateListAction.ToggleReordering)
    }

    FitLogPageScaffold(
        modifier = modifier,
        isScrolled = isScrolled,
        topBar = {
            TemplateTopBar(
                title = stringResource(R.string.template_manage_title),
                isReordering = state.isReordering,
                showSortAction = !state.isLoading && state.templates.size > 1,
                onBack = { onAction(TemplateListAction.Back) },
                onToggleReordering = { onAction(TemplateListAction.ToggleReordering) },
            )
        },
    ) { innerPadding ->
        if (state.isLoading) {
            FitLogLoadingPage(
                modifier = Modifier.padding(top = innerPadding.calculateTopPadding()),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(top = innerPadding.calculateTopPadding())
                    .navigationBarsPadding()
                    .padding(bottom = 32.dp),
            ) {
                state.error?.let { error ->
                    val message = when (error) {
                        TemplateError.Generic -> stringResource(R.string.template_error_generic)
                        is TemplateError.DuplicateName -> stringResource(R.string.template_error_duplicate_name, error.name)
                        is TemplateError.Message -> error.text
                    }
                    FitLogErrorBanner(
                        message = message,
                        modifier = Modifier.padding(horizontal = pageMargin(), vertical = 4.dp),
                        actions = {
                            FitLogErrorBannerAction(
                                label = stringResource(R.string.common_dismiss),
                                onClick = { onAction(TemplateListAction.ClearError) },
                            )
                        },
                    )
                }

                FitLogDocumentTitle(
                    text = stringResource(R.string.template_section_focuses),
                )

                ReorderableTemplateCard(
                    items = state.templates,
                    itemKey = { it.id.value },
                    isReordering = state.isReordering,
                    onMove = { from, to -> onAction(TemplateListAction.MoveTemplate(from, to)) },
                    onCommitReorder = { onAction(TemplateListAction.CommitReorder) },
                    actionLabel = stringResource(R.string.template_create_action),
                    onActionClick = { onAction(TemplateListAction.OpenCreateSheet) },
                    emptyText = {
                        Text(
                            text = stringResource(R.string.template_empty_focuses),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkSub,
                        )
                    },
                    modifier = Modifier.padding(horizontal = pageMargin()),
                ) { template, reordering, dragHandle ->
                    TemplateListRow(
                        template = template,
                        isReordering = reordering,
                        dragHandle = dragHandle,
                        onClick = { onAction(TemplateListAction.OpenTemplate(template.id)) },
                    )
                }
            }
        }
    }

    when (state.overlay) {
        TemplateListOverlay.None -> Unit
        TemplateListOverlay.CreateTemplate -> TemplateNameSheet(
            title = stringResource(R.string.template_create_sheet_title),
            initialName = "",
            confirmLabel = stringResource(R.string.template_create_action),
            suggestions = state.filteredTemplates,
            onQueryChange = { onAction(TemplateListAction.UpdateSearchQuery(it)) },
            onSelectExisting = { templateId ->
                onAction(TemplateListAction.DismissOverlay)
                onAction(TemplateListAction.OpenTemplate(templateId))
            },
            onConfirm = { onAction(TemplateListAction.CreateTemplate(it)) },
            onDismiss = { onAction(TemplateListAction.DismissOverlay) },
        )
    }
}

@Composable
private fun TemplateListRow(
    template: TrainingTemplate,
    isReordering: Boolean,
    dragHandle: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    val colors = FitLogTokens.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(
                if (!isReordering) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dragHandle()
        Text(
            text = template.name,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp),
        ) {
            FitLogPill(
                text = stringResource(R.string.focus_exercise_count, template.exerciseIds.size),
            )
            if (!isReordering) {
                Icon(
                    painter = painterResource(R.drawable.chevron_right_24px),
                    contentDescription = null,
                    tint = colors.inkMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Preview(name = "模板管理 - 浅色", showBackground = true, widthDp = 390, heightDp = 760, locale = "zh-rCN")
@Composable
private fun TemplateListLightPreview() {
    FitLogTheme {
        TemplateListScreen(
            state = TemplateListUiState(
                isLoading = false,
                templates = samplePreviewTemplates(),
            ),
            onAction = {},
        )
    }
}

@Preview(
    name = "模板管理 - 深色排序态",
    showBackground = true,
    widthDp = 390,
    heightDp = 760,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun TemplateListDarkReorderingPreview() {
    FitLogTheme(darkTheme = true) {
        TemplateListScreen(
            state = TemplateListUiState(
                isLoading = false,
                templates = samplePreviewTemplates(),
                isReordering = true,
            ),
            onAction = {},
        )
    }
}

private fun samplePreviewTemplates(): List<TrainingTemplate> = listOf(
    TrainingTemplate(
        id = TrainingTemplateId("preset_chest_triceps"),
        name = "胸肌与三头",
        exerciseIds = List(4) { ExerciseId("chest_$it") },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_back_biceps"),
        name = "背部与二头",
        exerciseIds = List(4) { ExerciseId("back_$it") },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_legs_core"),
        name = "腿部与核心",
        exerciseIds = List(5) { ExerciseId("legs_$it") },
    ),
    TrainingTemplate(
        id = TrainingTemplateId("preset_shoulders"),
        name = "肩部推举",
        exerciseIds = List(4) { ExerciseId("shoulder_$it") },
    ),
)
