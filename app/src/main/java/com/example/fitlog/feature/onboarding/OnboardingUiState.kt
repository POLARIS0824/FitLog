package com.example.fitlog.feature.onboarding

import androidx.compose.runtime.Immutable
import com.example.fitlog.core.model.DiaryDate
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseEntry
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.vault.AnalysisPreferences
import com.example.fitlog.core.vault.AppThemeMode
import com.example.fitlog.feature.today.api.EntryField
import com.example.fitlog.feature.vault.api.VaultSetupError

enum class OnboardingStep {
    Welcome,
    KeyboardDemo,
    MarkdownPreview,
    VaultConnect,
    SelectTemplates,
    ConfirmExercises,
    Preferences,
    ;

    val stepNumber: Int
        get() = ordinal + 1

    val showSkip: Boolean
        get() = this != VaultConnect && this != Preferences

    val showBack: Boolean
        get() = this != Welcome
}

enum class KeyboardTourStep {
    StepWeight,
    Digits,
    FieldSwitch,
    AddGroup,
    LoadMode,
    ExerciseSwitcher,
    FinishKey,
    ;

    val stepNumber: Int
        get() = ordinal + 1

    fun nextOrNull(): KeyboardTourStep? = entries.getOrNull(ordinal + 1)
}

@Immutable
data class OnboardingSandboxState(
    val focusLabel: String = "胸肌与三头",
    val demoDate: DiaryDate = DiaryDate("2026-12-14"),
    val exercises: List<ExerciseEntry> = defaultSandboxExercises(WeightUnit.KG),
    val activeExerciseId: String = SANDBOX_BENCH_LOCAL_ID,
    val activeGroupIndex: Int = 1,
    val activeField: EntryField = EntryField.WEIGHT,
    val fieldInputBuffer: String = "",
    val isExercisePickerOpen: Boolean = false,
    val suggestedExercises: List<ExerciseDefinition> = defaultSandboxSuggestions(),
    val defaultUnit: WeightUnit = WeightUnit.KG,
) {
    val activeExercise: ExerciseEntry
        get() = exercises.firstOrNull { it.localId == activeExerciseId } ?: exercises.first()

    val safeActiveGroupIndex: Int
        get() = activeGroupIndex.coerceIn(0, activeExercise.groups.lastIndex.coerceAtLeast(0))

    val activeGroup
        get() = activeExercise.groups[safeActiveGroupIndex]

    val activeLoadMode: WeightMode
        get() = WeightMode.fromLoad(activeGroup.load)
}

@Immutable
data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.Welcome,
    val startedWithReadyVault: Boolean = false,
    val tourStep: KeyboardTourStep = KeyboardTourStep.StepWeight,
    val isTourActive: Boolean = true,
    val sandbox: OnboardingSandboxState = OnboardingSandboxState(),
    val hasStoragePermission: Boolean = false,
    val targetDisplayPath: String = "/Documents/FitLog",
    val isVaultConnected: Boolean = false,
    val vaultHasExistingTemplates: Boolean = false,
    val isConnectingVault: Boolean = false,
    val vaultError: VaultSetupError? = null,
    val presets: List<TrainingTemplate> = emptyList(),
    val selectedIds: Set<TrainingTemplateId> = emptySet(),
    val selectedExercisesByTemplate: Map<TrainingTemplateId, Set<ExerciseId>> = emptyMap(),
    val activeTemplateTabId: TrainingTemplateId? = null,
    val exerciseCatalog: List<ExerciseDefinition> = emptyList(),
    val weightModeOverrides: Map<ExerciseId, WeightMode> = emptyMap(),
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val defaultWeightUnit: WeightUnit = WeightUnit.KG,
    val weeklyTargetSets: Int = AnalysisPreferences.DEFAULT_WEEKLY_TARGET_SETS,
    val isSaving: Boolean = false,
    val error: Boolean = false,
    val completed: Boolean = false,
) {
    val canConfirm: Boolean
        get() = (vaultHasExistingTemplates || selectedIds.isNotEmpty()) && !isSaving

    val canGoBack: Boolean
        get() = when (step) {
            OnboardingStep.Welcome -> false
            OnboardingStep.SelectTemplates -> !startedWithReadyVault
            else -> true
        }

    val selectedTemplatesInOrder: List<TrainingTemplate>
        get() = presets.filter { it.id in selectedIds }

    val resolvedActiveTemplateTabId: TrainingTemplateId?
        get() = activeTemplateTabId?.takeIf { it in selectedIds }
            ?: selectedTemplatesInOrder.firstOrNull()?.id

    val activeTemplateForExerciseStep: TrainingTemplate?
        get() = resolvedActiveTemplateTabId?.let { tabId ->
            presets.firstOrNull { it.id == tabId }
        }

    val canAdvanceCurrentStep: Boolean
        get() = when (step) {
            OnboardingStep.VaultConnect -> !isConnectingVault
            OnboardingStep.SelectTemplates -> selectedIds.isNotEmpty()
            OnboardingStep.Preferences -> canConfirm
            else -> true
        }
}
