package com.example.fitlog.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.example.fitlog.R

private const val HEADING_WIDTH = 90f
private const val TEXT_WIDTH = 100f
private const val HEADING_ROUND = 80f
private const val TEXT_ROUND = 0f
private const val HERO_TITLE_WEIGHT = 750

internal const val TABULAR_FIGURES = "\"tnum\" 1"

val TextStyle.tabular: TextStyle
    get() = copy(fontFeatureSettings = TABULAR_FIGURES)

private fun TextStyle.fitLogFlex(heading: Boolean = false): TextStyle {
    val weight = fontWeight?.weight ?: 400

    fun flexFont(axisWeight: Int, style: FontStyle, italic: Boolean): Font = Font(
        resId = R.font.google_sans_flex,
        weight = FontWeight(axisWeight),
        style = style,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(axisWeight),
            FontVariation.width(if (heading) HEADING_WIDTH else TEXT_WIDTH),
            FontVariation.opticalSizing(fontSize),
            FontVariation.Setting("ROND", if (heading) HEADING_ROUND else TEXT_ROUND),
            FontVariation.Setting("slnt", if (italic) -10f else 0f),
        ),
    )

    val weights = listOf(weight, 400, 500, 600, 700).distinct()
    val fonts = buildList {
        for (axisWeight in weights) {
            add(flexFont(axisWeight, FontStyle.Normal, italic = false))
            add(flexFont(axisWeight, FontStyle.Italic, italic = true))
        }
    }
    return copy(fontFamily = FontFamily(*fonts.toTypedArray()))
}

@Composable
fun rememberFitLogTypography(): Typography = remember {
    val base = Typography()
    base.copy(
        displayLarge = base.displayLarge.fitLogFlex(heading = true),
        displayMedium = base.displayMedium.fitLogFlex(heading = true),
        displaySmall = base.displaySmall.fitLogFlex(heading = true),
        headlineLarge = base.headlineLarge.fitLogFlex(heading = true),
        headlineMedium = base.headlineMedium.fitLogFlex(heading = true),
        headlineSmall = base.headlineSmall.fitLogFlex(heading = true),
        titleLarge = base.titleLarge.fitLogFlex(),
        titleMedium = base.titleMedium.fitLogFlex(),
        titleSmall = base.titleSmall.fitLogFlex(),
        bodyLarge = base.bodyLarge.fitLogFlex(),
        bodyMedium = base.bodyMedium.fitLogFlex(),
        bodySmall = base.bodySmall.fitLogFlex(),
        labelLarge = base.labelLarge.fitLogFlex(),
        labelMedium = base.labelMedium.fitLogFlex(),
        labelSmall = base.labelSmall.fitLogFlex(),
        displayLargeEmphasized = base.displayLargeEmphasized.fitLogFlex(heading = true),
        displayMediumEmphasized = base.displayMediumEmphasized.fitLogFlex(heading = true),
        displaySmallEmphasized = base.displaySmallEmphasized.fitLogFlex(heading = true),
        headlineLargeEmphasized = base.headlineLargeEmphasized
            .copy(fontWeight = FontWeight(HERO_TITLE_WEIGHT))
            .fitLogFlex(heading = true),
        headlineMediumEmphasized = base.headlineMediumEmphasized.fitLogFlex(heading = true),
        headlineSmallEmphasized = base.headlineSmallEmphasized.fitLogFlex(heading = true),
        titleLargeEmphasized = base.titleLargeEmphasized.fitLogFlex(),
        titleMediumEmphasized = base.titleMediumEmphasized.fitLogFlex(),
        titleSmallEmphasized = base.titleSmallEmphasized.fitLogFlex(),
        bodyLargeEmphasized = base.bodyLargeEmphasized.fitLogFlex(),
        bodyMediumEmphasized = base.bodyMediumEmphasized.fitLogFlex(),
        bodySmallEmphasized = base.bodySmallEmphasized.fitLogFlex(),
        labelLargeEmphasized = base.labelLargeEmphasized.fitLogFlex(),
        labelMediumEmphasized = base.labelMediumEmphasized.fitLogFlex(),
        labelSmallEmphasized = base.labelSmallEmphasized.fitLogFlex(),
    )
}
