package com.example.fitlog.core.ui.theme

import androidx.compose.material3.ColorScheme

internal fun presetScheme(preset: ThemePreset, dark: Boolean): ColorScheme =
    (if (dark) PresetDarkSchemes else PresetLightSchemes)[preset]
        ?: if (dark) FitLogDarkColors else FitLogLightColors
