package com.example.fitlog.core.vault

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.analysisPreferencesDataStore by preferencesDataStore(name = "fitlog_analysis_preferences")

data class AnalysisPreferences(
    val weeklyTargetSets: Int = DEFAULT_WEEKLY_TARGET_SETS,
) {
    companion object {
        const val DEFAULT_WEEKLY_TARGET_SETS = 50
        const val MIN_WEEKLY_TARGET_SETS = 10
        const val MAX_WEEKLY_TARGET_SETS = 200
    }
}

class AnalysisPreferencesStore(
    private val context: Context,
) {
    val preferences: Flow<AnalysisPreferences> = context.analysisPreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val rawSets = prefs[KEY_WEEKLY_TARGET_SETS] ?: AnalysisPreferences.DEFAULT_WEEKLY_TARGET_SETS
            AnalysisPreferences(
                weeklyTargetSets = rawSets.coerceIn(
                    AnalysisPreferences.MIN_WEEKLY_TARGET_SETS,
                    AnalysisPreferences.MAX_WEEKLY_TARGET_SETS,
                ),
            )
        }

    suspend fun setWeeklyTargetSets(sets: Int) {
        val coerced = sets.coerceIn(
            AnalysisPreferences.MIN_WEEKLY_TARGET_SETS,
            AnalysisPreferences.MAX_WEEKLY_TARGET_SETS,
        )
        context.analysisPreferencesDataStore.edit { prefs ->
            prefs[KEY_WEEKLY_TARGET_SETS] = coerced
        }
    }

    companion object {
        private val KEY_WEEKLY_TARGET_SETS = intPreferencesKey("weekly_target_sets")
    }
}
