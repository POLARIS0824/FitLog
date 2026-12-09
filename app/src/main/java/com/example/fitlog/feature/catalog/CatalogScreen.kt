@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.example.fitlog.feature.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.WeightBasis
import com.example.fitlog.core.ui.components.ErrorBanner
import com.example.fitlog.core.ui.components.ErrorBannerAction
import com.example.fitlog.core.ui.components.LoadingPage
import com.example.fitlog.core.ui.components.MessagePage
import com.example.fitlog.core.ui.components.PageMaxWidth
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

@Composable
fun CatalogRoute(
    viewModel: CatalogViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    CatalogScreen(
        uiState = uiState,
        onBack = onBack,
        onQueryChange = viewModel::onQueryChange,
        onRetry = viewModel::retry,
        onAddClick = viewModel::openNewEditor,
        onExerciseClick = viewModel::openEditEditor,
        onDismissEditor = viewModel::dismissEditor,
        onEditorNameChange = viewModel::onEditorNameChange,
        onEditorAliasesChange = viewModel::onEditorAliasesChange,
        onEditorBasisChange = viewModel::onEditorBasisChange,
        onSaveEditor = viewModel::saveEditor,
        onDeleteEditing = viewModel::deleteEditing,
        modifier = modifier,
    )
}

@Composable
fun CatalogScreen(
    uiState: CatalogUiState,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onAddClick: () -> Unit,
    onExerciseClick: (ExerciseDefinition) -> Unit,
    onDismissEditor: () -> Unit,
    onEditorNameChange: (String) -> Unit,
    onEditorAliasesChange: (String) -> Unit,
    onEditorBasisChange: (WeightBasis) -> Unit,
    onSaveEditor: () -> Unit,
    onDeleteEditing: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(listState)
    val motion = MaterialTheme.motionScheme
    val margin = pageMargin()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = FitLogTokens.colors.page,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.catalog_title),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = FitLogTokens.colors.page,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddClick,
            ) {
                Icon(
                    painter = painterResource(R.drawable.add_24px),
                    contentDescription = stringResource(R.string.catalog_add_action),
                )
            }
        },
    ) { innerPadding ->
        when {
            uiState.isLoading && uiState.exercises.isEmpty() -> {
                LoadingPage(modifier = Modifier.padding(innerPadding))
            }
            uiState.errorMessage != null && uiState.exercises.isEmpty() -> {
                MessagePage(
                    title = stringResource(R.string.catalog_title),
                    supportingText = uiState.errorMessage.takeIf { it.isNotBlank() },
                    isError = true,
                    actionLabel = stringResource(R.string.home_retry),
                    onAction = onRetry,
                    modifier = Modifier.padding(innerPadding),
                )
            }
            else -> {
                val filtered = uiState.filteredExercises
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                        .consumeWindowInsets(innerPadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    OutlinedTextField(
                        value = uiState.query,
                        onValueChange = onQueryChange,
                        modifier = Modifier
                            .widthIn(max = PageMaxWidth)
                            .fillMaxWidth()
                            .padding(horizontal = margin, vertical = 8.dp),
                        singleLine = true,
                        shape = MaterialTheme.shapes.extraLarge,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.exercise_search_placeholder),
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.search_24px),
                                contentDescription = null,
                            )
                        },
                        trailingIcon = {
                            if (uiState.query.isNotEmpty()) {
                                IconButton(
                                    onClick = { onQueryChange("") },
                                    shapes = IconButtonDefaults.shapes(),
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.close_24px),
                                        contentDescription = stringResource(R.string.catalog_cancel),
                                    )
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = FitLogTokens.colors.searchField,
                            unfocusedContainerColor = FitLogTokens.colors.searchField,
                            disabledContainerColor = FitLogTokens.colors.searchField,
                        ),
                    )

                    if (filtered.isEmpty()) {
                        MessagePage(
                            title = stringResource(R.string.catalog_empty),
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = innerPadding.calculateBottomPadding()),
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .widthIn(max = PageMaxWidth)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(
                                start = margin,
                                end = margin,
                                top = 4.dp,
                                bottom = innerPadding.calculateBottomPadding() + 88.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (uiState.errorMessage != null) {
                                item(key = "error") {
                                    ErrorBanner(
                                        message = uiState.errorMessage.ifBlank {
                                            stringResource(R.string.catalog_title)
                                        },
                                        actions = {
                                            ErrorBannerAction(
                                                label = stringResource(R.string.home_retry),
                                                onClick = onRetry,
                                            )
                                        },
                                    )
                                }
                            }
                            items(
                                items = filtered,
                                key = { it.id.value },
                                contentType = { "exercise-item" },
                            ) { exercise ->
                                ExerciseCatalogCard(
                                    exercise = exercise,
                                    onClick = { onExerciseClick(exercise) },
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

    val editor = uiState.editor
    if (editor != null) {
        CatalogEditorSheet(
            editor = editor,
            isSaving = uiState.isSaving,
            onDismiss = onDismissEditor,
            onNameChange = onEditorNameChange,
            onAliasesChange = onEditorAliasesChange,
            onBasisChange = onEditorBasisChange,
            onSave = onSaveEditor,
            onDelete = onDeleteEditing,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseCatalogCard(
    exercise: ExerciseDefinition,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.largeIncreased,
        colors = CardDefaults.cardColors(containerColor = FitLogTokens.colors.card),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = exercise.canonicalName,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        text = weightBasisLabel(exercise.defaultBasis),
                        style = FitLogTokens.type.cardMeta,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            if (exercise.aliases.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    exercise.aliases.forEach { alias ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = FitLogTokens.colors.cardInset,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ) {
                            Text(
                                text = alias,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogEditorSheet(
    editor: CatalogEditorState,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onNameChange: (String) -> Unit,
    onAliasesChange: (String) -> Unit,
    onBasisChange: (WeightBasis) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = FitLogTokens.colors.sheet,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = if (editor.isEditingExisting) {
                    editor.canonicalName.ifBlank { stringResource(R.string.catalog_title) }
                } else {
                    stringResource(R.string.catalog_add_action)
                },
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            OutlinedTextField(
                value = editor.canonicalName,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSaving,
                singleLine = true,
                label = { Text(stringResource(R.string.catalog_name_label)) },
            )

            OutlinedTextField(
                value = editor.aliasesInput,
                onValueChange = onAliasesChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSaving,
                minLines = 2,
                maxLines = 4,
                label = { Text(stringResource(R.string.catalog_aliases_label)) },
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.catalog_default_basis),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WeightBasis.entries.forEach { basis ->
                        FilterChip(
                            selected = editor.defaultBasis == basis,
                            onClick = { onBasisChange(basis) },
                            enabled = !isSaving,
                            label = {
                                Text(
                                    text = weightBasisLabel(basis),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (editor.isEditingExisting) {
                    TextButton(
                        onClick = onDelete,
                        enabled = !isSaving,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Text(stringResource(R.string.catalog_delete))
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                ) {
                    Text(stringResource(R.string.catalog_cancel))
                }
                Button(
                    onClick = onSave,
                    enabled = editor.canSave && !isSaving,
                ) {
                    Text(stringResource(R.string.catalog_save))
                }
            }
        }
    }
}

@Composable
private fun weightBasisLabel(basis: WeightBasis): String = when (basis) {
    WeightBasis.TOTAL -> stringResource(R.string.exercise_load_total)
    WeightBasis.PER_SIDE -> stringResource(R.string.exercise_load_per_side)
    WeightBasis.BODYWEIGHT -> stringResource(R.string.exercise_load_bodyweight)
    WeightBasis.ADDED -> stringResource(R.string.exercise_load_added)
    WeightBasis.ASSISTED -> stringResource(R.string.exercise_load_assisted)
}

@Preview(showBackground = true)
@Composable
private fun CatalogListPreview() {
    FitLogTheme(dynamicColor = false) {
        CatalogScreen(
            uiState = CatalogUiState(
                isLoading = false,
                exercises = listOf(
                    ExerciseDefinition(
                        id = ExerciseId("dumbbell_flat_bench_press"),
                        canonicalName = "哑铃平板卧推",
                        aliases = listOf("平板哑铃卧推", "哑铃卧推", "平板卧推"),
                        defaultBasis = WeightBasis.PER_SIDE,
                    ),
                    ExerciseDefinition(
                        id = ExerciseId("bodyweight_pull_up"),
                        canonicalName = "自重引体向上",
                        aliases = listOf("引体向上", "正手引体向上"),
                        defaultBasis = WeightBasis.BODYWEIGHT,
                    ),
                ),
            ),
            onBack = {},
            onQueryChange = {},
            onRetry = {},
            onAddClick = {},
            onExerciseClick = {},
            onDismissEditor = {},
            onEditorNameChange = {},
            onEditorAliasesChange = {},
            onEditorBasisChange = {},
            onSaveEditor = {},
            onDeleteEditing = {},
        )
    }
}
