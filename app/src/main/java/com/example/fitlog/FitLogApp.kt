package com.example.fitlog

import android.app.Application
import com.example.fitlog.core.index.VaultWorkoutIndex
import com.example.fitlog.core.vault.AnalysisPreferencesStore
import com.example.fitlog.core.vault.DiaryFileStore
import com.example.fitlog.core.vault.ExerciseCatalogStore
import com.example.fitlog.core.vault.TodayPreferencesStore
import com.example.fitlog.core.vault.TrainingTemplateStore
import com.example.fitlog.core.vault.VaultRepository
import com.example.fitlog.core.vault.VaultStorageAccess
import com.example.fitlog.core.vault.VaultUnmatchedCache
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class FitLogApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val vaultStorage by lazy { VaultStorageAccess(this) }
    val vaults by lazy { VaultRepository(this, vaultStorage, appScope) }
    val diaryFiles by lazy { DiaryFileStore() }
    val exerciseCatalog by lazy { ExerciseCatalogStore() }
    val trainingTemplates by lazy { TrainingTemplateStore() }
    val todayPreferences by lazy { TodayPreferencesStore(this) }
    val analysisPreferences by lazy { AnalysisPreferencesStore(this) }
    val workoutIndex by lazy { VaultWorkoutIndex(this, diaryFiles, appScope) }
    val unmatchedCache by lazy {
        VaultUnmatchedCache(diaryFiles, appScope, exerciseCatalog, trainingTemplates)
    }
}
