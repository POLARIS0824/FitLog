package com.example.fitlog.feature.settings

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitlog.R
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.ui.components.FitLogCard
import com.example.fitlog.core.ui.components.FitLogDivider
import com.example.fitlog.core.ui.components.FitLogDocumentTitle
import com.example.fitlog.core.ui.components.FitLogInputHelperRow
import com.example.fitlog.core.ui.components.FitLogModalBottomSheet
import com.example.fitlog.core.ui.components.FitLogPageScaffold
import com.example.fitlog.core.ui.components.FitLogPill
import com.example.fitlog.core.ui.components.FitLogPillTone
import com.example.fitlog.core.ui.components.FitLogSectionHeader
import com.example.fitlog.core.ui.components.FitLogSegmentedControl
import com.example.fitlog.core.ui.components.FitLogSheetOptionRow
import com.example.fitlog.core.ui.components.FitLogTextField
import com.example.fitlog.core.ui.components.FitLogTopBar
import com.example.fitlog.core.ui.components.pageMargin
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.ui.theme.tabular
import com.example.fitlog.core.vault.AnalysisPreferences
import com.example.fitlog.core.vault.AppThemeMode

private val WeeklyTargetPresets = listOf(30, 40, 50, 60, 80)

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    onOpenTemplates: () -> Unit,
    onOpenVaultSetup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshLanguage()
    }

    val onAction: (SettingsAction) -> Unit = remember(viewModel, onOpenTemplates, onOpenVaultSetup) {
        { action ->
            when (action) {
                SettingsAction.OpenTemplates -> onOpenTemplates()
                SettingsAction.OpenVaultSetup -> onOpenVaultSetup()
                else -> viewModel.onAction(action)
            }
        }
    }

    SettingsScreen(
        state = state,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onAction: (SettingsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val isScrolled by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val horizontalMargin = pageMargin()

    FitLogPageScaffold(
        modifier = modifier,
        topBar = {
            FitLogTopBar(title = "")
        },
        isScrolled = isScrolled,
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding(),
                bottom = navBarBottom + 96.dp,
            ),
        ) {
            item(key = "settings_title") {
                FitLogDocumentTitle(
                    text = stringResource(R.string.settings_title),
                )
            }

            item(key = "settings_section_training") {
                SettingsSectionBlock(
                    title = stringResource(R.string.settings_section_training),
                    horizontalMargin = horizontalMargin,
                ) {
                    val templateMeta = if (state.templateCount != null && state.exerciseCount != null) {
                        stringResource(
                            R.string.settings_templates_summary,
                            state.templateCount,
                            state.exerciseCount,
                        )
                    } else {
                        null
                    }
                    SettingsNavigationRow(
                        title = stringResource(R.string.template_manage_title),
                        subtitle = templateMeta,
                        badge = state.unmatchedCount.takeIf { it > 0 }?.toString(),
                        onClick = { onAction(SettingsAction.OpenTemplates) },
                    )
                    FitLogDivider()
                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_vault_title),
                        subtitle = state.vaultName ?: stringResource(R.string.settings_vault_not_connected),
                        onClick = { onAction(SettingsAction.OpenVaultSetup) },
                    )
                }
            }

            item(key = "settings_section_appearance") {
                SettingsSectionBlock(
                    title = stringResource(R.string.settings_section_appearance),
                    horizontalMargin = horizontalMargin,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_theme_title),
                        trailingValue = themeModeLabel(state.themeMode),
                        onClick = { onAction(SettingsAction.OpenThemeSheet) },
                    )
                    FitLogDivider()
                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_language_title),
                        trailingValue = languageLabel(state.language),
                        onClick = { onAction(SettingsAction.OpenLanguageSheet) },
                    )
                }
            }

            item(key = "settings_section_preferences") {
                SettingsSectionBlock(
                    title = stringResource(R.string.settings_section_preferences),
                    horizontalMargin = horizontalMargin,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    SettingsUnitRow(
                        selectedUnit = state.defaultWeightUnit,
                        onSelectUnit = { onAction(SettingsAction.SelectDefaultWeightUnit(it)) },
                    )
                    FitLogDivider()
                    SettingsNavigationRow(
                        title = stringResource(R.string.settings_weekly_target_title),
                        trailingValue = stringResource(
                            R.string.analysis_muscle_sets_count,
                            state.weeklyTargetSets,
                        ),
                        trailingTabular = true,
                        onClick = { onAction(SettingsAction.OpenWeeklyTargetSheet) },
                    )
                }
            }

            item(key = "settings_section_about") {
                SettingsSectionBlock(
                    title = stringResource(R.string.settings_section_about),
                    horizontalMargin = horizontalMargin,
                    modifier = Modifier.padding(top = 8.dp),
                ) {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val versionName = remember(context) {
                        runCatching {
                            context.packageManager.getPackageInfo(context.packageName, 0).versionName
                        }.getOrNull().orEmpty().ifBlank { "2.0" }
                    }
                    SettingsInfoRow(
                        title = stringResource(R.string.settings_version_title),
                        value = versionName,
                        tabularValue = true,
                    )
                    FitLogDivider()
                    SettingsInfoRow(
                        title = stringResource(R.string.settings_storage_title),
                        value = stringResource(R.string.settings_storage_value),
                    )
                }
            }
        }
    }

    when (state.overlay) {
        SettingsOverlay.None -> Unit
        SettingsOverlay.ThemeSheet -> {
            SettingsThemeSheet(
                selected = state.themeMode,
                onSelect = { onAction(SettingsAction.SelectThemeMode(it)) },
                onDismiss = { onAction(SettingsAction.DismissOverlay) },
            )
        }
        SettingsOverlay.LanguageSheet -> {
            SettingsLanguageSheet(
                selected = state.language,
                onSelect = { onAction(SettingsAction.SelectLanguage(it)) },
                onDismiss = { onAction(SettingsAction.DismissOverlay) },
            )
        }
        SettingsOverlay.WeeklyTargetSheet -> {
            SettingsWeeklyTargetSheet(
                currentSets = state.weeklyTargetSets,
                onSave = { onAction(SettingsAction.SaveWeeklyTargetSets(it)) },
                onDismiss = { onAction(SettingsAction.DismissOverlay) },
            )
        }
    }
}

@Composable
private fun SettingsSectionBlock(
    title: String,
    horizontalMargin: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        FitLogSectionHeader(text = title)
        FitLogCard(
            modifier = Modifier.padding(horizontal = horizontalMargin),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsNavigationRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingValue: String? = null,
    trailingTabular: Boolean = false,
    badge: String? = null,
) {
    val colors = FitLogTokens.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = colors.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (badge != null) {
            FitLogPill(
                text = badge,
                tone = FitLogPillTone.Accent,
                compact = true,
            )
        }
        if (trailingValue != null) {
            Text(
                text = trailingValue,
                style = if (trailingTabular) {
                    MaterialTheme.typography.bodyMedium.tabular
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                color = colors.inkSub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            painter = painterResource(R.drawable.chevron_right_24px),
            contentDescription = null,
            tint = colors.inkMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun SettingsUnitRow(
    selectedUnit: WeightUnit,
    onSelectUnit: (WeightUnit) -> Unit,
) {
    val colors = FitLogTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_weight_unit_title),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        FitLogSegmentedControl(
            items = WeightUnit.entries,
            selectedItem = selectedUnit,
            onSelectItem = onSelectUnit,
            label = { unit ->
                stringResource(
                    when (unit) {
                        WeightUnit.KG -> R.string.exercise_unit_kg
                        WeightUnit.LB -> R.string.exercise_unit_lb
                    },
                )
            },
            height = 34.dp,
            modifier = Modifier.width(120.dp),
        )
    }
}

@Composable
private fun SettingsInfoRow(
    title: String,
    value: String,
    tabularValue: Boolean = false,
) {
    val colors = FitLogTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = colors.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = if (tabularValue) {
                MaterialTheme.typography.bodyMedium.tabular
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = colors.inkSub,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsThemeSheet(
    selected: AppThemeMode,
    onSelect: (AppThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    FitLogModalBottomSheet(
        title = stringResource(R.string.settings_theme_title),
        onDismissRequest = onDismiss,
    ) {
        FitLogCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppThemeMode.entries.forEachIndexed { index, mode ->
                    if (index > 0) {
                        FitLogDivider()
                    }
                    FitLogSheetOptionRow(
                        label = themeModeLabel(mode),
                        selected = mode == selected,
                        onClick = { onSelect(mode) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsLanguageSheet(
    selected: AppLanguageOption,
    onSelect: (AppLanguageOption) -> Unit,
    onDismiss: () -> Unit,
) {
    FitLogModalBottomSheet(
        title = stringResource(R.string.settings_language_title),
        onDismissRequest = onDismiss,
    ) {
        FitLogCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppLanguageOption.entries.forEachIndexed { index, option ->
                    if (index > 0) {
                        FitLogDivider()
                    }
                    FitLogSheetOptionRow(
                        label = languageLabel(option),
                        selected = option == selected,
                        onClick = { onSelect(option) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsWeeklyTargetSheet(
    currentSets: Int,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val textFieldState = rememberTextFieldState(initialText = currentSets.toString())
    val inputText = textFieldState.text.toString().trim()
    val parsed = inputText.toIntOrNull()
    val isValid = parsed != null &&
        parsed in AnalysisPreferences.MIN_WEEKLY_TARGET_SETS..AnalysisPreferences.MAX_WEEKLY_TARGET_SETS
    val errorText = if (inputText.isNotEmpty() && !isValid) {
        stringResource(
            R.string.settings_weekly_target_range_error,
            AnalysisPreferences.MIN_WEEKLY_TARGET_SETS,
            AnalysisPreferences.MAX_WEEKLY_TARGET_SETS,
        )
    } else {
        null
    }

    FitLogModalBottomSheet(
        title = stringResource(R.string.settings_weekly_target_title),
        onDismissRequest = onDismiss,
        footer = {
            Button(
                onClick = {
                    parsed?.takeIf {
                        it in AnalysisPreferences.MIN_WEEKLY_TARGET_SETS..AnalysisPreferences.MAX_WEEKLY_TARGET_SETS
                    }?.let(onSave)
                },
                enabled = isValid,
                shapes = ButtonDefaults.shapes(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = FitLogTokens.colors.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .fitLogShadow(FitLogShadow.PrimaryBlue, CircleShape),
            ) {
                Text(
                    text = stringResource(R.string.common_save),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        },
    ) {
        FitLogTextField(
            state = textFieldState,
            placeholder = stringResource(
                R.string.settings_weekly_target_hint,
                AnalysisPreferences.MIN_WEEKLY_TARGET_SETS,
                AnalysisPreferences.MAX_WEEKLY_TARGET_SETS,
            ),
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
            onDone = {
                parsed?.takeIf {
                    it in AnalysisPreferences.MIN_WEEKLY_TARGET_SETS..AnalysisPreferences.MAX_WEEKLY_TARGET_SETS
                }?.let(onSave)
            },
        )
        FitLogInputHelperRow(
            normalizedLength = inputText.length,
            maxLength = 3,
            errorMessage = errorText,
        )
        Spacer(modifier = Modifier.height(12.dp))
        FitLogCard {
            Column(modifier = Modifier.fillMaxWidth()) {
                WeeklyTargetPresets.forEachIndexed { index, preset ->
                    if (index > 0) {
                        FitLogDivider()
                    }
                    FitLogSheetOptionRow(
                        label = stringResource(R.string.analysis_muscle_sets_count, preset),
                        selected = parsed == preset,
                        onClick = { onSave(preset) },
                    )
                }
            }
        }
    }
}

@Composable
private fun themeModeLabel(mode: AppThemeMode): String = stringResource(
    when (mode) {
        AppThemeMode.SYSTEM -> R.string.settings_option_system
        AppThemeMode.LIGHT -> R.string.settings_theme_light
        AppThemeMode.DARK -> R.string.settings_theme_dark
    },
)

@Composable
private fun languageLabel(option: AppLanguageOption): String = stringResource(
    when (option) {
        AppLanguageOption.SYSTEM -> R.string.settings_option_system
        AppLanguageOption.ZH_CN -> R.string.settings_language_zh
        AppLanguageOption.EN -> R.string.settings_language_en
    },
)

@Preview(name = "SettingsScreen - 浅色", showBackground = true, widthDp = 390, heightDp = 844, locale = "zh-rCN")
@Composable
private fun SettingsScreenLightPreview() {
    FitLogTheme {
        SettingsScreen(
            state = SettingsUiState(
                vaultName = "POLARIS",
                templateCount = 5,
                exerciseCount = 42,
                unmatchedCount = 3,
                themeMode = AppThemeMode.SYSTEM,
                language = AppLanguageOption.ZH_CN,
                defaultWeightUnit = WeightUnit.KG,
                weeklyTargetSets = 50,
            ),
            onAction = {},
        )
    }
}

@Preview(
    name = "SettingsScreen - 深色",
    showBackground = true,
    widthDp = 390,
    heightDp = 844,
    locale = "zh-rCN",
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun SettingsScreenDarkPreview() {
    FitLogTheme(darkTheme = true) {
        SettingsScreen(
            state = SettingsUiState(
                vaultName = "POLARIS",
                templateCount = 5,
                exerciseCount = 42,
                unmatchedCount = 3,
                themeMode = AppThemeMode.DARK,
                language = AppLanguageOption.ZH_CN,
                defaultWeightUnit = WeightUnit.KG,
                weeklyTargetSets = 50,
            ),
            onAction = {},
        )
    }
}
