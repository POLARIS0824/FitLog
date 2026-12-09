package com.example.fitlog.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class FitLogColors(
    val page: Color,
    val noteCanvas: Color,
    val card: Color,
    val cardInset: Color,
    val sheet: Color,
    val searchField: Color,
)

@Immutable
data class FitLogTypography(
    val heroTitle: TextStyle,
    val count: TextStyle,
    val cardMeta: TextStyle,
    val notePreview: FitLogPreviewTypography,
    val noteBody: TextStyle,
    val noteHeadings: FitLogNoteHeadings,
    val noteCode: TextStyle,
    val sentenceScaffold: TextStyle,
    val sentenceSlot: TextStyle,
)

@Immutable
data class FitLogNoteHeadings(
    val h1: TextStyle,
    val h2: TextStyle,
    val h3: TextStyle,
    val h4: TextStyle,
    val h5: TextStyle,
    val h6: TextStyle,
)

@Immutable
data class FitLogPreviewTypography(
    val body: TextStyle,
    val headings: FitLogNoteHeadings,
    val code: TextStyle,
)

fun fitLogColors(scheme: ColorScheme): FitLogColors {
    val dark = scheme.surface.luminance() < 0.5f
    val raised = if (dark) scheme.surfaceContainerHigh else scheme.surface
    return FitLogColors(
        page = if (dark) scheme.surface else scheme.surfaceContainer,
        noteCanvas = scheme.surface,
        card = raised,
        cardInset = if (dark) scheme.surfaceContainerHighest else scheme.surfaceContainer,
        sheet = if (dark) scheme.surfaceContainerLow else scheme.surfaceContainer,
        searchField = raised,
    )
}

fun fitLogTypography(base: Typography): FitLogTypography = FitLogTypography(
    heroTitle = base.headlineLargeEmphasized.copy(fontWeight = FontWeight(BRAND_HERO_WEIGHT)),
    count = base.labelMediumEmphasized.copy(fontFeatureSettings = TABULAR_FIGURES),
    cardMeta = base.labelMedium.copy(fontFeatureSettings = TABULAR_FIGURES),
    notePreview = FitLogPreviewTypography(
        body = base.bodyLarge,
        headings = FitLogNoteHeadings(
            h1 = base.titleMediumEmphasized,
            h2 = base.bodyLargeEmphasized,
            h3 = base.bodyLargeEmphasized,
            h4 = base.bodyMediumEmphasized,
            h5 = base.bodyMediumEmphasized,
            h6 = base.bodySmall,
        ),
        code = base.bodyMedium.copy(fontFamily = FitLogCodeFontFamily),
    ),
    noteBody = base.bodyLarge.copy(
        lineHeight = BODY_LINE_HEIGHT.sp,
        letterSpacing = BODY_LETTER_SPACING.sp,
    ),
    noteHeadings = FitLogNoteHeadings(
        h1 = base.headlineMediumEmphasized,
        h2 = base.headlineSmallEmphasized,
        h3 = base.titleLargeEmphasized,
        h4 = base.titleMediumEmphasized,
        h5 = base.titleSmallEmphasized,
        h6 = base.titleSmall,
    ),
    noteCode = base.bodyMedium.copy(fontFamily = FitLogCodeFontFamily, lineHeight = BODY_LINE_HEIGHT.sp),
    sentenceScaffold = base.headlineSmall.copy(lineHeight = SENTENCE_LINE_HEIGHT.sp),
    sentenceSlot = base.headlineSmallEmphasized.copy(lineHeight = SENTENCE_LINE_HEIGHT.sp),
)

internal const val TABULAR_FIGURES = "\"tnum\" 1"

private const val BRAND_HERO_WEIGHT = 750

internal const val BODY_LINE_HEIGHT = 27
private const val BODY_LETTER_SPACING = 0.15f
private const val SENTENCE_LINE_HEIGHT = 36

internal val LocalFitLogColors = staticCompositionLocalOf { fitLogColors(lightColorScheme()) }
internal val LocalFitLogTypography = staticCompositionLocalOf { fitLogTypography(Typography()) }

object FitLogTokens {
    val colors: FitLogColors
        @Composable @ReadOnlyComposable get() = LocalFitLogColors.current

    val type: FitLogTypography
        @Composable @ReadOnlyComposable get() = LocalFitLogTypography.current
}
