package com.example.fitlog.core.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private val lightPrimaryPalette = fitLogPrimaryPalette(primaryLight, surfaceLight, dark = false)
private val darkPrimaryPalette = fitLogPrimaryPalette(primaryDark, surfaceDark, dark = true)

private val lightScheme: ColorScheme = lightColorScheme(
    primary = primaryLight,
    onPrimary = Color.White,
    primaryContainer = lightPrimaryPalette.primarySoft,
    onPrimaryContainer = lightPrimaryPalette.onPrimarySoft,
    inversePrimary = lightPrimaryPalette.primarySoft,
    secondary = inkSubLight,
    onSecondary = Color.White,
    secondaryContainer = stoneLight,
    onSecondaryContainer = inkLight,
    tertiary = primaryLight,
    onTertiary = Color.White,
    tertiaryContainer = lightPrimaryPalette.primarySoft,
    onTertiaryContainer = lightPrimaryPalette.onPrimarySoft,
    background = paperBgLight,
    onBackground = inkLight,
    surface = paperBgLight,
    onSurface = inkLight,
    surfaceVariant = keyMutedLight,
    onSurfaceVariant = inkSubLight,
    surfaceTint = primaryLight,
    inverseSurface = inkLight,
    inverseOnSurface = paperBgLight,
    error = errorLight,
    onError = Color.White,
    errorContainer = errorContainerLight,
    onErrorContainer = onErrorContainerLight,
    outline = inkMutedLight,
    outlineVariant = borderLight,
    scrim = Color.Black,
    surfaceBright = paperBgLight,
    surfaceContainerLowest = surfaceLight,
    surfaceContainerLow = dockLight,
    surfaceContainer = stoneLight,
    surfaceContainerHigh = keyMutedLight,
    surfaceContainerHighest = keyMutedLight,
    surfaceDim = borderLight,
)

private val darkScheme: ColorScheme = darkColorScheme(
    primary = primaryDark,
    onPrimary = onPrimaryDark,
    primaryContainer = darkPrimaryPalette.primarySoft,
    onPrimaryContainer = darkPrimaryPalette.onPrimarySoft,
    inversePrimary = primaryLight,
    secondary = inkSubDark,
    onSecondary = paperBgDark,
    secondaryContainer = stoneDark,
    onSecondaryContainer = inkDark,
    tertiary = primaryDark,
    onTertiary = onPrimaryDark,
    tertiaryContainer = darkPrimaryPalette.primarySoft,
    onTertiaryContainer = darkPrimaryPalette.onPrimarySoft,
    background = paperBgDark,
    onBackground = inkDark,
    surface = paperBgDark,
    onSurface = inkDark,
    surfaceVariant = keyMutedDark,
    onSurfaceVariant = inkSubDark,
    surfaceTint = primaryDark,
    inverseSurface = inkDark,
    inverseOnSurface = paperBgDark,
    error = errorDark,
    onError = Color.White,
    errorContainer = errorContainerDark,
    onErrorContainer = onErrorContainerDark,
    outline = inkMutedDark,
    outlineVariant = borderDark,
    scrim = Color.Black,
    surfaceBright = keyMutedDark,
    surfaceContainerLowest = surfaceDark,
    surfaceDim = paperBgDark,
    surfaceContainerLow = dockDark,
    surfaceContainer = stoneDark,
    surfaceContainerHigh = keyMutedDark,
    surfaceContainerHighest = keyMutedDark,
)

@Immutable
data class FitLogColors(
    val paperBg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val dock: Color,
    val stone: Color,
    val keyMuted: Color,
    val primary: Color,
    val primarySoft: Color,
    val chartScaleLow: Color,
    val caution: Color,
    val cautionBar: Color,
    val cautionSoft: Color,
    val onCautionSoft: Color,
    val aiGlowBase: Color,
    val aiGlowLow: Color,
    val aiGlowMid: Color,
    val aiGlowHigh: Color,
    val ink: Color,
    val inkSub: Color,
    val inkMuted: Color,
    val border: Color,
    val shadow: Color,
)

private val lightAiGlow = fitLogAiGlowPalette(primaryLight, dark = false)
private val darkAiGlow = fitLogAiGlowPalette(primaryDark, dark = true)

private val lightCustomColors = FitLogColors(
    paperBg = paperBgLight,
    surface = surfaceLight,
    surfaceElevated = surfaceLight,
    dock = dockLight,
    stone = stoneLight,
    keyMuted = keyMutedLight,
    primary = primaryLight,
    primarySoft = lightPrimaryPalette.primarySoft,
    chartScaleLow = lightPrimaryPalette.chartScaleLow,
    caution = cautionLight,
    cautionBar = cautionBarLight,
    cautionSoft = cautionSoftLight,
    onCautionSoft = onCautionSoftLight,
    aiGlowBase = lightAiGlow.base,
    aiGlowLow = lightAiGlow.low,
    aiGlowMid = lightAiGlow.mid,
    aiGlowHigh = lightAiGlow.high,
    ink = inkLight,
    inkSub = inkSubLight,
    inkMuted = inkMutedLight,
    border = borderLight,
    shadow = shadowLight,
)

private val darkCustomColors = FitLogColors(
    paperBg = paperBgDark,
    surface = surfaceDark,
    surfaceElevated = surfaceElevatedDark,
    dock = dockDark,
    stone = stoneDark,
    keyMuted = keyMutedDark,
    primary = primaryDark,
    primarySoft = darkPrimaryPalette.primarySoft,
    chartScaleLow = darkPrimaryPalette.chartScaleLow,
    caution = cautionDark,
    cautionBar = cautionBarDark,
    cautionSoft = cautionSoftDark,
    onCautionSoft = onCautionSoftDark,
    aiGlowBase = darkAiGlow.base,
    aiGlowLow = darkAiGlow.low,
    aiGlowMid = darkAiGlow.mid,
    aiGlowHigh = darkAiGlow.high,
    ink = inkDark,
    inkSub = inkSubDark,
    inkMuted = inkMutedDark,
    border = borderDark,
    shadow = shadowDark,
)

internal val FitLogShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

internal val LocalFitLogColors = staticCompositionLocalOf { lightCustomColors }
internal val LocalFitLogShadows = staticCompositionLocalOf { fitLogShadowsFor(darkTheme = false) }
internal val LocalFitLogDarkTheme = staticCompositionLocalOf { false }

val MaterialTheme.fitLogColors: FitLogColors
    @Composable @ReadOnlyComposable get() = LocalFitLogColors.current

private const val ScrimStrength = 0.16f

object FitLogTokens {
    val colors: FitLogColors
        @Composable @ReadOnlyComposable get() = LocalFitLogColors.current

    val shadows: FitLogShadows
        @Composable @ReadOnlyComposable get() = LocalFitLogShadows.current

    val isDark: Boolean
        @Composable @ReadOnlyComposable get() = LocalFitLogDarkTheme.current

    val scrim: Color
        @Composable @ReadOnlyComposable get() = if (isDark) {
            scrimDark
        } else {
            colors.ink.copy(alpha = ScrimStrength)
        }
}

@Composable
fun FitLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) darkScheme else lightScheme
    val typography = rememberFitLogTypography()
    val colors = if (darkTheme) darkCustomColors else lightCustomColors
    val shadows = remember(darkTheme, colors.primary) { fitLogShadowsFor(darkTheme, colors.primary) }
    val context = LocalContext.current
    var reducedMotion by remember(context) { mutableStateOf(isSystemAnimationDisabled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        reducedMotion = isSystemAnimationDisabled(context)
    }

    CompositionLocalProvider(
        LocalFitLogColors provides colors,
        LocalFitLogShadows provides shadows,
        LocalFitLogDarkTheme provides darkTheme,
        LocalFitLogReducedMotion provides reducedMotion,
        LocalContentColor provides colorScheme.onBackground,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            shapes = FitLogShapes,
            typography = typography,
            motionScheme = MotionScheme.expressive(),
            content = content,
        )
    }
}
