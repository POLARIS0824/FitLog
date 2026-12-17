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
    val weeklyGoalDays: Int = DEFAULT_WEEKLY_GOAL_DAYS,
) {
    companion object {
        const val DEFAULT_WEEKLY_GOAL_DAYS = 5
        const val MIN_WEEKLY_GOAL_DAYS = 1
        const val MAX_WEEKLY_GOAL_DAYS = 7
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
            val rawDays = prefs[KEY_WEEKLY_GOAL_DAYS] ?: AnalysisPreferences.DEFAULT_WEEKLY_GOAL_DAYS
            AnalysisPreferences(
                weeklyGoalDays = rawDays.coerceIn(
                    AnalysisPreferences.MIN_WEEKLY_GOAL_DAYS,
                    AnalysisPreferences.MAX_WEEKLY_GOAL_DAYS,
                ),
            )
        }

    suspend fun setWeeklyGoalDays(days: Int) {
        val coerced = days.coerceIn(
            AnalysisPreferences.MIN_WEEKLY_GOAL_DAYS,
            AnalysisPreferences.MAX_WEEKLY_GOAL_DAYS,
        )
        context.analysisPreferencesDataStore.edit { prefs ->
            prefs[KEY_WEEKLY_GOAL_DAYS] = coerced
        }
    }

    companion object {
        private val KEY_WEEKLY_GOAL_DAYS = intPreferencesKey("weekly_goal_days")
    }
}
