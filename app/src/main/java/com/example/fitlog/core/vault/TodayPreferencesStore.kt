package com.example.fitlog.core.vault

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.todayPreferencesDataStore by preferencesDataStore(name = "fitlog_today_preferences")

data class TodayPreferences(
    val isMoodBarEnabled: Boolean = true,
    val persistentMoodLabels: List<String> = TodayPreferencesStore.DEFAULT_MOOD_LABELS,
)

class TodayPreferencesStore(
    private val context: Context,
) {
    val preferences: Flow<TodayPreferences> = context.todayPreferencesDataStore.data.map { prefs ->
        val enabled = prefs[KEY_MOOD_BAR_ENABLED] ?: true
        val rawLabels = prefs[KEY_MOOD_LABELS]
        val parsed = rawLabels
            ?.split(DELIMITER)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.take(SLOT_COUNT)
            .orEmpty()
        val labels = if (parsed.size == SLOT_COUNT) parsed else DEFAULT_MOOD_LABELS
        TodayPreferences(
            isMoodBarEnabled = enabled,
            persistentMoodLabels = labels,
        )
    }

    suspend fun setMoodBarEnabled(enabled: Boolean) {
        context.todayPreferencesDataStore.edit { prefs ->
            prefs[KEY_MOOD_BAR_ENABLED] = enabled
        }
    }

    suspend fun setPersistentMoodLabels(labels: List<String>) {
        val sanitized = List(SLOT_COUNT) { idx ->
            labels.getOrNull(idx)?.trim().orEmpty().ifEmpty { DEFAULT_MOOD_LABELS[idx] }
        }
        context.todayPreferencesDataStore.edit { prefs ->
            prefs[KEY_MOOD_LABELS] = sanitized.joinToString(DELIMITER)
        }
    }

    companion object {
        const val SLOT_COUNT = 3
        private const val DELIMITER = "\u001F"

        private val KEY_MOOD_BAR_ENABLED = booleanPreferencesKey("mood_bar_enabled")
        private val KEY_MOOD_LABELS = stringPreferencesKey("persistent_mood_labels")

        val DEFAULT_MOOD_LABELS: List<String> = listOf("状态很好", "平平淡淡", "有点疲惫")

        val PRESET_MOOD_TRIPLETS: List<List<String>> = listOf(
            listOf("状态很好", "平平淡淡", "有点疲惫"),
            listOf("精力充沛", "心平气和", "需要恢复"),
            listOf("开心满足", "随遇而安", "轻微压力"),
        )
    }
}
