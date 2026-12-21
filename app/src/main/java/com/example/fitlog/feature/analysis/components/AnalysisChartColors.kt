package com.example.fitlog.feature.analysis.components

import androidx.compose.ui.graphics.Color
import com.example.fitlog.core.ui.theme.FitLogColors
import com.example.fitlog.core.ui.theme.fitLogChartColor

internal data class MuscleStimulusTrackPalette(
    val lowTrack: Color,
    val sweetTrack: Color,
    val highTrack: Color,
)

internal data class WeeklyLoadWavePalette(
    val targetLine: Color,
    val currentWeekLabel: Color,
    val defaultLabel: Color,
)

internal data class RepRangePalette(
    val strength: Color,
    val hypertrophy: Color,
    val endurance: Color,
)

internal fun muscleStimulusTrackPalette(colors: FitLogColors): MuscleStimulusTrackPalette =
    MuscleStimulusTrackPalette(
        lowTrack = colors.stone,
        sweetTrack = colors.primarySoft,
        highTrack = colors.stone,
    )

internal fun muscleStimulusBarColor(
    effectiveSets: Int,
    isWarning: Boolean,
    colors: FitLogColors,
): Color {
    if (isWarning) return colors.cautionBar
    val fraction = ((effectiveSets - 6).toFloat() / 12f).coerceIn(0.18f, 1f)
    return fitLogChartColor(
        low = colors.chartScaleLow,
        primary = colors.primary,
        fraction = fraction,
    )
}

internal fun weeklyLoadWavePalette(colors: FitLogColors): WeeklyLoadWavePalette =
    WeeklyLoadWavePalette(
        targetLine = colors.primary.copy(alpha = 0.72f),
        currentWeekLabel = colors.primary,
        defaultLabel = colors.inkSub,
    )

internal fun weeklyLoadBarColor(
    effectiveSets: Int,
    targetSets: Int,
    colors: FitLogColors,
): Color {
    val safeTarget = targetSets.coerceAtLeast(1).toFloat()
    val ratio = effectiveSets.toFloat() / safeTarget
    val fraction = if (ratio < 1f) {
        (ratio * 0.30f).coerceIn(0f, 0.30f)
    } else {
        val excess = ((ratio - 1f) / 0.35f).coerceIn(0f, 1f)
        0.48f + excess * 0.52f
    }
    return fitLogChartColor(
        low = colors.chartScaleLow,
        primary = colors.primary,
        fraction = fraction,
    )
}

internal fun repRangePalette(colors: FitLogColors): RepRangePalette =
    RepRangePalette(
        strength = colors.ink,
        hypertrophy = colors.primary,
        endurance = colors.inkMuted,
    )
