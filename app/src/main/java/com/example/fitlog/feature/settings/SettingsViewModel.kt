package com.example.fitlog.feature.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.fitlog.core.model.WeightUnit
import com.example.fitlog.core.vault.AnalysisPreferencesStore
import com.example.fitlog.core.vault.AppPreferences
import com.example.fitlog.core.vault.AppPreferencesStore
import com.example.fitlog.core.vault.AppThemeMode
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStatus
import com.example.fitlog.core.vault.VaultUnmatchedCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModel(
    private val vaults: VaultRepository,
    private val templateStore: TrainingTemplateStore,
    private val catalogStore: ExerciseCatalogStore,
    private val unmatchedCache: VaultUnmatchedCache,
    private val appPreferences: AppPreferencesStore,
    private val analysisPreferences: AnalysisPreferencesStore,
) : ViewModel() {

    private val overlay = MutableStateFlow<SettingsOverlay>(SettingsOverlay.None)
    private val languageOption = MutableStateFlow(readCurrentLanguageOption())

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            language = languageOption.value,
        ),
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        val vaultMetaFlow = vaults.status.flatMapLatest { status ->
            val ready = (status as? VaultStatus.Ready)?.vault
            if (ready == null) {
                flowOf(VaultMeta())
            } else {
                combine(
                    templateStore.observe(ready).catch { emit(emptyList()) },
                    catalogStore.observe(ready).catch { emit(emptyList()) },
                    unmatchedCache.observeInvalidations(ready).onStart { emit(Unit) },
                ) { templates, catalog, _ ->
                    val report = unmatchedCache.get(ready)
                    val unmatched = (report?.unmatchedExercises?.size ?: 0) + (report?.unmatchedFocusTags?.size ?: 0)
                    VaultMeta(
                        vaultName = ready.name,
                        vaultPath = ready.rootPath,
                        templateCount = templates.size,
                        exerciseCount = catalog.size,
                        unmatchedCount = unmatched,
                    )
                }
            }
        }

        viewModelScope.launch {
            combine(
                vaultMetaFlow,
                appPreferences.preferences.catch { emit(AppPreferences()) },
                analysisPreferences.preferences,
                languageOption,
                overlay,
            ) { meta, appPrefs, analysisPrefs, lang, currentOverlay ->
                SettingsUiState(
                    vaultName = meta.vaultName,
                    vaultPath = meta.vaultPath,
                    templateCount = meta.templateCount,
                    exerciseCount = meta.exerciseCount,
                    unmatchedCount = meta.unmatchedCount,
                    themeMode = appPrefs.themeMode,
                    language = lang,
                    defaultWeightUnit = appPrefs.defaultWeightUnit,
                    weeklyTargetSets = analysisPrefs.weeklyTargetSets,
                    overlay = currentOverlay,
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun refreshLanguage() {
        languageOption.value = readCurrentLanguageOption()
    }

    fun onAction(action: SettingsAction) {
        when (action) {
            SettingsAction.OpenTemplates,
            SettingsAction.OpenVaultSetup,
            -> Unit
            SettingsAction.OpenThemeSheet -> {
                overlay.value = SettingsOverlay.ThemeSheet
            }
            SettingsAction.OpenLanguageSheet -> {
                overlay.value = SettingsOverlay.LanguageSheet
            }
            SettingsAction.OpenWeeklyTargetSheet -> {
                overlay.value = SettingsOverlay.WeeklyTargetSheet
            }
            SettingsAction.DismissOverlay -> {
                overlay.value = SettingsOverlay.None
            }
            is SettingsAction.SelectThemeMode -> {
                overlay.value = SettingsOverlay.None
                viewModelScope.launch {
                    runSafely { appPreferences.setThemeMode(action.mode) }
                }
            }
            is SettingsAction.SelectLanguage -> {
                overlay.value = SettingsOverlay.None
                languageOption.value = action.language
                val locales = if (action.language.languageTag == null) {
                    LocaleListCompat.getEmptyLocaleList()
                } else {
                    LocaleListCompat.forLanguageTags(action.language.languageTag)
                }
                AppCompatDelegate.setApplicationLocales(locales)
            }
            is SettingsAction.SelectDefaultWeightUnit -> {
                viewModelScope.launch {
                    runSafely { appPreferences.setDefaultWeightUnit(action.unit) }
                }
            }
            is SettingsAction.SaveWeeklyTargetSets -> {
                overlay.value = SettingsOverlay.None
                viewModelScope.launch {
                    runSafely { analysisPreferences.setWeeklyTargetSets(action.sets) }
                }
            }
        }
    }

    private suspend inline fun runSafely(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    private fun readCurrentLanguageOption(): AppLanguageOption {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return AppLanguageOption.SYSTEM
        val tag = locales.toLanguageTags().lowercase()
        return when {
            tag.startsWith("zh") -> AppLanguageOption.ZH_CN
            tag.startsWith("en") -> AppLanguageOption.EN
            else -> AppLanguageOption.SYSTEM
        }
    }

    private data class VaultMeta(
        val vaultName: String? = null,
        val vaultPath: String? = null,
        val templateCount: Int? = null,
        val exerciseCount: Int? = null,
        val unmatchedCount: Int = 0,
    )

    companion object {
        fun factory(
            vaults: VaultRepository,
            templateStore: TrainingTemplateStore,
            catalogStore: ExerciseCatalogStore,
            unmatchedCache: VaultUnmatchedCache,
            appPreferences: AppPreferencesStore,
            analysisPreferences: AnalysisPreferencesStore,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                SettingsViewModel(
                    vaults = vaults,
                    templateStore = templateStore,
                    catalogStore = catalogStore,
                    unmatchedCache = unmatchedCache,
                    appPreferences = appPreferences,
                    analysisPreferences = analysisPreferences,
                )
            }
        }
    }
}
