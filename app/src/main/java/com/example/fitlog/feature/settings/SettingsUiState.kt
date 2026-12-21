package com.example.fitlog.feature.settings

import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.vault.AnalysisPreferences
import com.example.fitlog.core.vault.AppThemeMode

enum class AppLanguageOption(val languageTag: String?) {
    SYSTEM(null),
    ZH_CN("zh-CN"),
    EN("en"),
}

sealed interface SettingsOverlay {
    data object None : SettingsOverlay
    data object ThemeSheet : SettingsOverlay
    data object LanguageSheet : SettingsOverlay
    data object WeeklyTargetSheet : SettingsOverlay
}

sealed interface SettingsAction {
    data object OpenTemplates : SettingsAction
    data object OpenVaultSetup : SettingsAction
    data object OpenThemeSheet : SettingsAction
    data object OpenLanguageSheet : SettingsAction
    data object OpenWeeklyTargetSheet : SettingsAction
    data object DismissOverlay : SettingsAction
    data class SelectThemeMode(val mode: AppThemeMode) : SettingsAction
    data class SelectLanguage(val language: AppLanguageOption) : SettingsAction
    data class SelectDefaultWeightUnit(val unit: WeightUnit) : SettingsAction
    data class SaveWeeklyTargetSets(val sets: Int) : SettingsAction
}

data class SettingsUiState(
    val vaultName: String? = null,
    val vaultPath: String? = null,
    val templateCount: Int? = null,
    val exerciseCount: Int? = null,
    val unmatchedCount: Int = 0,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val language: AppLanguageOption = AppLanguageOption.SYSTEM,
    val defaultWeightUnit: WeightUnit = WeightUnit.KG,
    val weeklyTargetSets: Int = AnalysisPreferences.DEFAULT_WEEKLY_TARGET_SETS,
    val overlay: SettingsOverlay = SettingsOverlay.None,
)
