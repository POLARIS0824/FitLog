package com.example.fitlog.core.vault

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.fitlog.R
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.todayPreferencesDataStore by preferencesDataStore(name = "fitlog_today_preferences")

data class TodayPreferences(
    val isMoodBarEnabled: Boolean = true,
    val persistentMoodLabels: List<String> = emptyList(),
)

class TodayPreferencesStore(
    private val context: Context,
) {
    private val appContext: Context = context.applicationContext ?: context

    val preferences: Flow<TodayPreferences> = appContext.todayPreferencesDataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs ->
            val enabled = prefs[KEY_MOOD_BAR_ENABLED] ?: true
            val rawLabels = prefs[KEY_MOOD_LABELS]
            val parsed = rawLabels
                ?.split(DELIMITER)
                ?.map(::sanitizeMoodLabel)
                ?.filter { it.isNotEmpty() }
                ?.take(SLOT_COUNT)
                .orEmpty()
            val labels = if (parsed.size == SLOT_COUNT) parsed else emptyList()
            TodayPreferences(
                isMoodBarEnabled = enabled,
                persistentMoodLabels = labels,
            )
        }

    fun defaultMoodLabels(): List<String> =
        context.resources.getStringArray(R.array.mood_preset_1).toList()

    suspend fun setMoodBarEnabled(enabled: Boolean) {
        appContext.todayPreferencesDataStore.edit { prefs ->
            prefs[KEY_MOOD_BAR_ENABLED] = enabled
        }
    }

    suspend fun setPersistentMoodLabels(labels: List<String>) {
        val defaults = defaultMoodLabels()
        val sanitized = List(SLOT_COUNT) { idx ->
            sanitizeMoodLabel(labels.getOrNull(idx).orEmpty()).ifEmpty { defaults[idx] }
        }
        appContext.todayPreferencesDataStore.edit { prefs ->
            prefs[KEY_MOOD_LABELS] = sanitized.joinToString(DELIMITER)
        }
    }

    companion object {
        const val SLOT_COUNT = 3
        const val MAX_LABEL_LENGTH = 16
        private const val DELIMITER = "\u001F"
        private val WHITESPACE_REGEX = Regex("\\s+")

        fun sanitizeMoodLabel(raw: String): String =
            raw.replace(WHITESPACE_REGEX, " ").trim().take(MAX_LABEL_LENGTH)

        private val KEY_MOOD_BAR_ENABLED = booleanPreferencesKey("mood_bar_enabled")
        private val KEY_MOOD_LABELS = stringPreferencesKey("persistent_mood_labels")
    }
}
