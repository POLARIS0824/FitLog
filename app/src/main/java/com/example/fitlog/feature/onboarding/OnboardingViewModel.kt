package com.example.fitlog.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.ExerciseDefinition
import com.example.fitlog.core.model.ExerciseId
import com.example.fitlog.core.model.TrainingTemplate
import com.example.fitlog.core.model.TrainingTemplateId
import com.example.fitlog.core.model.WeightMode
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.vault.AnalysisPreferencesStore
import com.example.fitlog.core.vault.AppPreferencesStore
import com.example.fitlog.core.vault.AppThemeMode
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.PresetCatalogLoader
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultProblem
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.core.vault.VaultStorageAccess
import com.example.fitlog.feature.today.api.EntryField
import com.example.fitlog.feature.vault.api.VaultSetupError
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val vaults: VaultRepository,
    private val catalogStore: ExerciseCatalogStore,
    private val templateStore: TrainingTemplateStore,
    private val storage: VaultStorageAccess? = null,
    private val appPreferences: AppPreferencesStore? = null,
    private val analysisPreferences: AnalysisPreferencesStore? = null,
    presets: List<TrainingTemplate> = TrainingTemplateStore.PRESET_TEMPLATES,
    initialSelectedIds: Set<TrainingTemplateId> = PresetCatalogLoader.defaultStarterTemplates
        .mapTo(LinkedHashSet()) { it.id },
    exerciseCatalog: List<ExerciseDefinition> = PresetCatalogLoader.exercises,
) : ViewModel() {
    private val defaultStarterIds: Set<TrainingTemplateId> =
        initialSelectedIds.intersect(presets.mapTo(HashSet()) { it.id })

    private var targetDirectory: File? = storage?.defaultVaultDirectory()

    private val _uiState = MutableStateFlow(
        run {
            val readyVault = (vaults.status.value as? VaultStatus.Ready)?.vault
            val startedReady = readyVault != null
            val initialDir = readyVault?.let { File(it.rootPath) } ?: targetDirectory
            targetDirectory = initialDir
            val displayPath = when {
                initialDir != null && storage != null -> storage.relativeDisplayPath(initialDir)
                initialDir != null -> initialDir.path
                else -> "/${VaultStorageAccess.DEFAULT_VAULT_RELATIVE_PATH}"
            }
            val exercisesByTemplate = presets.associate { template ->
                template.id to template.exerciseIds.toSet()
            }
            OnboardingUiState(
                step = if (startedReady) OnboardingStep.SelectTemplates else OnboardingStep.Welcome,
                startedWithReadyVault = startedReady,
                hasStoragePermission = storage?.hasAccess() == true,
                targetDisplayPath = displayPath,
                isVaultConnected = startedReady,
                presets = presets,
                selectedIds = defaultStarterIds,
                selectedExercisesByTemplate = exercisesByTemplate,
                activeTemplateTabId = presets.firstOrNull { it.id in defaultStarterIds }?.id,
                exerciseCatalog = exerciseCatalog,
            )
        },
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        if (appPreferences != null || analysisPreferences != null) {
            viewModelScope.launch {
                val appPrefs = appPreferences?.preferences?.first()
                val analysisPrefs = analysisPreferences?.preferences?.first()
                _uiState.update { state ->
                    var next = state
                    if (appPrefs != null) {
                        next = next.copy(
                            themeMode = appPrefs.themeMode,
                            defaultWeightUnit = appPrefs.defaultWeightUnit,
                            sandbox = next.sandbox.withWeightUnit(appPrefs.defaultWeightUnit),
                        )
                    }
                    if (analysisPrefs != null) {
                        next = next.copy(weeklyTargetSets = analysisPrefs.weeklyTargetSets)
                    }
                    next
                }
            }
        }
    }

    fun refreshStoragePermission() {
        val granted = storage?.hasAccess() == true
        _uiState.update { state ->
            if (state.hasStoragePermission == granted) {
                state
            } else {
                state.copy(
                    hasStoragePermission = granted,
                    vaultError = if (granted) null else state.vaultError,
                )
            }
        }
    }

    fun nextStep() {
        val current = _uiState.value
        if (current.isSaving || current.completed) return
        when (current.step) {
            OnboardingStep.Welcome -> _uiState.update {
                it.copy(step = OnboardingStep.KeyboardDemo)
            }
            OnboardingStep.KeyboardDemo -> _uiState.update {
                it.copy(
                    step = OnboardingStep.MarkdownPreview,
                    sandbox = it.sandbox.copy(isExercisePickerOpen = false),
                )
            }
            OnboardingStep.MarkdownPreview -> _uiState.update {
                it.copy(
                    step = when {
                        !it.isVaultConnected -> OnboardingStep.VaultConnect
                        it.vaultHasExistingTemplates -> OnboardingStep.Preferences
                        else -> OnboardingStep.SelectTemplates
                    },
                )
            }
            OnboardingStep.VaultConnect -> connectVaultAndAdvance()
            OnboardingStep.SelectTemplates -> {
                if (current.selectedIds.isEmpty()) return
                _uiState.update { state ->
                    val nextTab = state.activeTemplateTabId?.takeIf { it in state.selectedIds }
                        ?: state.selectedTemplatesInOrder.firstOrNull()?.id
                    state.copy(
                        step = OnboardingStep.ConfirmExercises,
                        activeTemplateTabId = nextTab,
                    )
                }
            }
            OnboardingStep.ConfirmExercises -> _uiState.update {
                it.copy(step = OnboardingStep.Preferences)
            }
            OnboardingStep.Preferences -> confirm()
        }
    }

    fun previousStep() {
        val current = _uiState.value
        if (current.isSaving || current.isConnectingVault || current.completed) return
        val target = when (current.step) {
            OnboardingStep.Welcome -> return
            OnboardingStep.KeyboardDemo -> OnboardingStep.Welcome
            OnboardingStep.MarkdownPreview -> OnboardingStep.KeyboardDemo
            OnboardingStep.VaultConnect -> OnboardingStep.MarkdownPreview
            OnboardingStep.SelectTemplates -> OnboardingStep.VaultConnect
            OnboardingStep.ConfirmExercises -> OnboardingStep.SelectTemplates
            OnboardingStep.Preferences -> {
                if (current.vaultHasExistingTemplates) {
                    OnboardingStep.VaultConnect
                } else {
                    OnboardingStep.ConfirmExercises
                }
            }
        }
        _uiState.update { state ->
            state.copy(
                step = target,
                vaultError = null,
                error = false,
                sandbox = state.sandbox.copy(isExercisePickerOpen = false),
            )
        }
    }

    fun skipCurrentPhase() {
        val current = _uiState.value
        if (current.isSaving || current.isConnectingVault || current.completed) return
        when (current.step) {
            OnboardingStep.Welcome,
            OnboardingStep.KeyboardDemo,
            OnboardingStep.MarkdownPreview,
            -> _uiState.update { state ->
                state.copy(
                    step = when {
                        !state.isVaultConnected -> OnboardingStep.VaultConnect
                        state.vaultHasExistingTemplates -> OnboardingStep.Preferences
                        else -> OnboardingStep.SelectTemplates
                    },
                    sandbox = state.sandbox.copy(isExercisePickerOpen = false),
                )
            }
            OnboardingStep.SelectTemplates,
            OnboardingStep.ConfirmExercises,
            -> _uiState.update { state ->
                val ensuredSelected = state.selectedIds.ifEmpty { defaultStarterIds }
                state.copy(
                    selectedIds = ensuredSelected,
                    step = OnboardingStep.Preferences,
                )
            }
            OnboardingStep.VaultConnect,
            OnboardingStep.Preferences,
            -> Unit
        }
    }

    fun advanceKeyboardTour() {
        _uiState.update { state ->
            val next = state.tourStep.nextOrNull()
            if (next != null) {
                state.copy(tourStep = next)
            } else {
                state.copy(isTourActive = false)
            }
        }
    }

    fun dismissKeyboardTour() {
        _uiState.update { it.copy(isTourActive = false) }
    }

    fun restartKeyboardTour() {
        _uiState.update { it.copy(tourStep = KeyboardTourStep.StepWeight, isTourActive = true) }
    }

    fun onSandboxSelectExercise(localId: String) {
        _uiState.update { it.copy(sandbox = it.sandbox.selectExercise(localId)) }
    }

    fun onSandboxSelectGroup(localId: String, groupIndex: Int) {
        _uiState.update { it.copy(sandbox = it.sandbox.selectGroup(localId, groupIndex)) }
    }

    fun onSandboxRemoveGroup(localId: String, groupIndex: Int) {
        _uiState.update { it.copy(sandbox = it.sandbox.removeGroup(localId, groupIndex)) }
    }

    fun onSandboxSetExercisePickerOpen(open: Boolean) {
        _uiState.update { it.copy(sandbox = it.sandbox.copy(isExercisePickerOpen = open)) }
    }

    fun onSandboxSwitchExercise(definition: ExerciseDefinition) {
        _uiState.update { it.copy(sandbox = it.sandbox.switchActiveExercise(definition)) }
    }

    fun onSandboxSelectLoadMode(mode: WeightMode) {
        _uiState.update { it.copy(sandbox = it.sandbox.selectLoadMode(mode)) }
    }

    fun onSandboxFocusField(field: EntryField) {
        _uiState.update { it.copy(sandbox = it.sandbox.focusField(field)) }
    }

    fun onSandboxAddSetGroup() {
        _uiState.update { it.copy(sandbox = it.sandbox.addSetGroup()) }
    }

    fun onSandboxInputDigit(digit: Char) {
        _uiState.update { it.copy(sandbox = it.sandbox.inputDigit(digit)) }
    }

    fun onSandboxInputDecimal() {
        _uiState.update { it.copy(sandbox = it.sandbox.inputDecimal()) }
    }

    fun onSandboxBackspace() {
        _uiState.update { it.copy(sandbox = it.sandbox.backspace()) }
    }

    fun onSandboxClearField() {
        _uiState.update { it.copy(sandbox = it.sandbox.clearField()) }
    }

    fun onSandboxStepField(direction: Int) {
        _uiState.update { it.copy(sandbox = it.sandbox.stepField(direction)) }
    }

    fun onSandboxFinish() {
        _uiState.update { it.copy(sandbox = it.sandbox.finishActiveCycle()) }
    }

    fun onFolderPicked(directory: File) {
        targetDirectory = directory
        val displayPath = storage?.relativeDisplayPath(directory) ?: directory.path
        val currentReadyPath = (vaults.status.value as? VaultStatus.Ready)?.vault?.rootPath
        val pickedCanonical = runCatching { directory.canonicalPath }.getOrDefault(directory.path)
        val sameAsConnected = currentReadyPath != null && pickedCanonical == currentReadyPath
        _uiState.update {
            it.copy(
                targetDisplayPath = displayPath,
                hasStoragePermission = storage?.hasAccess() == true,
                isVaultConnected = it.isVaultConnected && sameAsConnected,
                vaultHasExistingTemplates = it.vaultHasExistingTemplates && sameAsConnected,
                vaultError = null,
            )
        }
    }

    fun onPermissionResult(granted: Boolean, missingError: VaultSetupError) {
        if (!granted) {
            _uiState.update {
                it.copy(
                    hasStoragePermission = false,
                    vaultError = missingError,
                )
            }
            return
        }
        _uiState.update { it.copy(hasStoragePermission = true, vaultError = null) }
        connectVaultAndAdvance()
    }

    fun showVaultError(error: VaultSetupError) {
        _uiState.update { it.copy(vaultError = error) }
    }

    fun clearVaultError() {
        _uiState.update { it.copy(vaultError = null) }
    }

    fun connectVaultAndAdvance() {
        val current = _uiState.value
        if (current.isConnectingVault || current.isSaving || current.completed) return
        val dir = targetDirectory ?: storage?.defaultVaultDirectory()
        if (dir == null) {
            _uiState.update { it.copy(vaultError = VaultSetupError.NOT_MOUNTED) }
            return
        }
        _uiState.update { it.copy(isConnectingVault = true, vaultError = null) }
        viewModelScope.launch {
            try {
                val problem = vaults.connect(dir, createIfMissing = true)
                if (problem != null) {
                    _uiState.update {
                        it.copy(
                            isConnectingVault = false,
                            hasStoragePermission = storage?.hasAccess() == true,
                            vaultError = problem.toSetupError(),
                        )
                    }
                    return@launch
                }
                val vault = (vaults.status.value as? VaultStatus.Ready)?.vault
                    ?: vaults.requireCurrentVault()
                val hasExisting = templateStore.hasSavedTemplates(vault)
                _uiState.update { state ->
                    state.copy(
                        isConnectingVault = false,
                        hasStoragePermission = true,
                        isVaultConnected = true,
                        vaultHasExistingTemplates = hasExisting,
                        vaultError = null,
                        step = if (hasExisting) {
                            OnboardingStep.Preferences
                        } else {
                            OnboardingStep.SelectTemplates
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                _uiState.update {
                    it.copy(
                        isConnectingVault = false,
                        vaultError = VaultSetupError.GENERIC,
                    )
                }
            } catch (_: Throwable) {
                _uiState.update {
                    it.copy(
                        isConnectingVault = false,
                        vaultError = VaultSetupError.GENERIC,
                    )
                }
            }
        }
    }

    fun togglePreset(id: TrainingTemplateId) {
        _uiState.update { state ->
            if (state.isSaving || state.completed) return@update state
            val updated = if (id in state.selectedIds) {
                state.selectedIds - id
            } else {
                state.selectedIds + id
            }
            val nextTab = state.activeTemplateTabId?.takeIf { it in updated }
                ?: state.presets.firstOrNull { it.id in updated }?.id
            state.copy(
                selectedIds = updated,
                activeTemplateTabId = nextTab,
                error = false,
            )
        }
    }

    fun selectTemplateTab(id: TrainingTemplateId) {
        _uiState.update { state ->
            if (id !in state.selectedIds) return@update state
            state.copy(activeTemplateTabId = id)
        }
    }

    fun toggleExercise(templateId: TrainingTemplateId, exerciseId: ExerciseId) {
        _uiState.update { state ->
            if (state.isSaving || state.completed) return@update state
            val currentSet = state.selectedExercisesByTemplate[templateId]
                ?: state.presets.firstOrNull { it.id == templateId }?.exerciseIds?.toSet()
                ?: emptySet()
            val updatedSet = if (exerciseId in currentSet) {
                currentSet - exerciseId
            } else {
                currentSet + exerciseId
            }
            state.copy(
                selectedExercisesByTemplate = state.selectedExercisesByTemplate + (templateId to updatedSet),
                error = false,
            )
        }
    }

    fun setExerciseWeightMode(exerciseId: ExerciseId, mode: WeightMode) {
        _uiState.update { state ->
            if (state.isSaving || state.completed) return@update state
            state.copy(
                weightModeOverrides = state.weightModeOverrides + (exerciseId to mode),
                error = false,
            )
        }
    }

    fun selectThemeMode(mode: AppThemeMode) {
        _uiState.update { it.copy(themeMode = mode) }
        appPreferences?.let { store ->
            viewModelScope.launch {
                runCatching { store.setThemeMode(mode) }
            }
        }
    }

    fun selectDefaultWeightUnit(unit: WeightUnit) {
        _uiState.update { state ->
            state.copy(
                defaultWeightUnit = unit,
                sandbox = state.sandbox.withWeightUnit(unit),
            )
        }
        appPreferences?.let { store ->
            viewModelScope.launch {
                runCatching { store.setDefaultWeightUnit(unit) }
            }
        }
    }

    fun selectWeeklyTargetSets(sets: Int) {
        val coerced = sets.coerceIn(
            com.example.fitlog.core.vault.AnalysisPreferences.MIN_WEEKLY_TARGET_SETS,
            com.example.fitlog.core.vault.AnalysisPreferences.MAX_WEEKLY_TARGET_SETS,
        )
        _uiState.update { it.copy(weeklyTargetSets = coerced) }
        analysisPreferences?.let { store ->
            viewModelScope.launch {
                runCatching { store.setWeeklyTargetSets(coerced) }
            }
        }
    }

    fun confirm() {
        val snapshot = _uiState.value
        if (!snapshot.canConfirm || snapshot.completed) return
        val vault = (vaults.status.value as? VaultStatus.Ready)?.vault
        if (vault == null) {
            _uiState.update { it.copy(error = true) }
            return
        }
        val selectedTemplates = if (snapshot.vaultHasExistingTemplates) {
            emptyList()
        } else {
            snapshot.presets
                .filter { it.id in snapshot.selectedIds }
                .map { preset ->
                    val chosenIds = snapshot.selectedExercisesByTemplate[preset.id]
                    if (chosenIds != null) {
                        preset.copy(exerciseIds = preset.exerciseIds.filter { it in chosenIds })
                    } else {
                        preset
                    }
                }
        }
        if (!snapshot.vaultHasExistingTemplates && selectedTemplates.isEmpty()) return

        _uiState.update { it.copy(isSaving = true, error = false) }
        viewModelScope.launch {
            try {
                if (!snapshot.vaultHasExistingTemplates) {
                    catalogStore.ensureInitialized(vault)
                    snapshot.weightModeOverrides.forEach { (exerciseId, mode) ->
                        catalogStore.updateDefaultBasis(vault, exerciseId, mode.toWeightBasis())
                    }
                    templateStore.save(vault, selectedTemplates)
                }
                appPreferences?.setThemeMode(snapshot.themeMode)
                appPreferences?.setDefaultWeightUnit(snapshot.defaultWeightUnit)
                analysisPreferences?.setWeeklyTargetSets(snapshot.weeklyTargetSets)
                _uiState.update { it.copy(isSaving = false, completed = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                _uiState.update { it.copy(isSaving = false, error = true) }
            }
        }
    }

    private fun VaultProblem.toSetupError(): VaultSetupError = when (this) {
        VaultProblem.NoPermission -> if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            VaultSetupError.PERMISSION_ALL_FILES
        } else {
            VaultSetupError.PERMISSION_STORAGE
        }
        VaultProblem.NotMounted -> VaultSetupError.NOT_MOUNTED
        VaultProblem.Missing -> VaultSetupError.MISSING
        VaultProblem.NotReadWritable -> VaultSetupError.NOT_READ_WRITABLE
        VaultProblem.OutsidePrimaryStorage -> VaultSetupError.OUTSIDE_PRIMARY_STORAGE
    }

    companion object {
        fun factory(
            vaults: VaultRepository,
            catalogStore: ExerciseCatalogStore,
            templateStore: TrainingTemplateStore,
            storage: VaultStorageAccess? = null,
            appPreferences: AppPreferencesStore? = null,
            analysisPreferences: AnalysisPreferencesStore? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                OnboardingViewModel(
                    vaults = vaults,
                    catalogStore = catalogStore,
                    templateStore = templateStore,
                    storage = storage,
                    appPreferences = appPreferences,
                    analysisPreferences = analysisPreferences,
                )
            }
        }
    }
}
