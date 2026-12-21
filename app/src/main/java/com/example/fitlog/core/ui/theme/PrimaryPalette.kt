package com.example.fitlog.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

internal data class FitLogPrimaryPalette(
    val primarySoft: Color,
    val onPrimarySoft: Color,
    val chartScaleLow: Color,
)

internal fun fitLogPrimaryPalette(
    primary: Color,
    surface: Color,
    dark: Boolean,
): FitLogPrimaryPalette {
    val primaryLch = rgbToOklch(primary.red, primary.green, primary.blue)
    val hue = if (primaryLch.chroma < 0.02f) 255f else primaryLch.hue
    val primarySoft = if (dark) {
        lerp(surface, primary, 0.20f)
    } else {
        lerp(surface, primary, 0.09f)
    }
    val onPrimarySoft = if (dark) {
        oklchToColor(
            lightness = primaryLch.lightness.coerceAtLeast(0.83f),
            chroma = primaryLch.chroma.coerceAtMost(0.085f),
            hue = hue,
        )
    } else {
        oklchToColor(
            lightness = primaryLch.lightness.coerceAtMost(0.46f),
            chroma = primaryLch.chroma.coerceAtMost(0.15f),
            hue = hue,
        )
    }
    val chartScaleLow = if (dark) {
        lerp(surface, primary, 0.24f)
    } else {
        lerp(surface, primary, 0.20f)
    }
    return FitLogPrimaryPalette(
        primarySoft = primarySoft,
        onPrimarySoft = onPrimarySoft,
        chartScaleLow = chartScaleLow,
    )
}

fun fitLogChartColor(
    low: Color,
    primary: Color,
    fraction: Float,
): Color = lerp(low, primary, fraction.coerceIn(0f, 1f))
