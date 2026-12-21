package com.example.fitlog.core.vault

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.fitlog.core.model.WeightUnit
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.appPreferencesDataStore by preferencesDataStore(name = "fitlog_app_preferences")

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class AppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val defaultWeightUnit: WeightUnit = WeightUnit.KG,
)

class AppPreferencesStore(
    context: Context,
) {
    private val appContext: Context = context.applicationContext ?: context

    val preferences: Flow<AppPreferences> = appContext.appPreferencesDataStore.data
        .catch { error ->
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs ->
            val theme = prefs[KEY_THEME_MODE]
                ?.let { raw -> AppThemeMode.entries.firstOrNull { it.name == raw } }
                ?: AppThemeMode.SYSTEM
            val unit = prefs[KEY_DEFAULT_WEIGHT_UNIT]
                ?.let { raw -> WeightUnit.entries.firstOrNull { it.name == raw } }
                ?: WeightUnit.KG
            AppPreferences(
                themeMode = theme,
                defaultWeightUnit = unit,
            )
        }

    suspend fun setThemeMode(mode: AppThemeMode) {
        appContext.appPreferencesDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setDefaultWeightUnit(unit: WeightUnit) {
        appContext.appPreferencesDataStore.edit { prefs ->
            prefs[KEY_DEFAULT_WEIGHT_UNIT] = unit.name
        }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DEFAULT_WEIGHT_UNIT = stringPreferencesKey("default_weight_unit")
    }
}
