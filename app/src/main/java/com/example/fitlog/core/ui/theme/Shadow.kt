package com.example.fitlog.core.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp

enum class FitLogShadow {
    TactileKey,
    Card,
    FloatingPill,
    BottomSheet,
    Popover,
    PrimaryBlue,
}

@Immutable
data class FitLogShadowLayer(
    val radius: Dp,
    val offsetY: Dp,
    val color: Color,
    val spread: Dp = 0.dp,
)

@Immutable
data class FitLogShadows(
    val tactileKey: List<FitLogShadowLayer>,
    val card: List<FitLogShadowLayer>,
    val floatingPill: List<FitLogShadowLayer>,
    val bottomSheet: List<FitLogShadowLayer>,
    val popover: List<FitLogShadowLayer>,
    val primaryBlue: List<FitLogShadowLayer>,
) {
    fun layersFor(level: FitLogShadow): List<FitLogShadowLayer> = when (level) {
        FitLogShadow.TactileKey -> tactileKey
        FitLogShadow.Card -> card
        FitLogShadow.FloatingPill -> floatingPill
        FitLogShadow.BottomSheet -> bottomSheet
        FitLogShadow.Popover -> popover
        FitLogShadow.PrimaryBlue -> primaryBlue
    }
}

private fun lightFitLogShadows(primary: Color) = FitLogShadows(
    tactileKey = listOf(
        FitLogShadowLayer(radius = 0.dp, offsetY = 1.dp, color = inkLight.copy(alpha = 0.11f)),
        FitLogShadowLayer(radius = 2.dp, offsetY = 1.dp, color = inkLight.copy(alpha = 0.04f)),
    ),
    card = listOf(
        FitLogShadowLayer(radius = 12.dp, offsetY = 2.dp, color = inkLight.copy(alpha = 0.05f)),
        FitLogShadowLayer(radius = 2.dp, offsetY = 1.dp, color = inkLight.copy(alpha = 0.03f)),
    ),
    floatingPill = listOf(
        FitLogShadowLayer(radius = 10.dp, offsetY = 2.dp, color = inkLight.copy(alpha = 0.07f)),
        FitLogShadowLayer(radius = 2.dp, offsetY = 1.dp, color = inkLight.copy(alpha = 0.04f)),
    ),
    bottomSheet = listOf(
        FitLogShadowLayer(radius = 28.dp, offsetY = (-8).dp, color = inkLight.copy(alpha = 0.08f)),
    ),
    popover = listOf(
        FitLogShadowLayer(radius = 24.dp, offsetY = 8.dp, color = inkLight.copy(alpha = 0.16f)),
        FitLogShadowLayer(radius = 6.dp, offsetY = 2.dp, color = inkLight.copy(alpha = 0.06f)),
    ),
    primaryBlue = listOf(
        FitLogShadowLayer(radius = 10.dp, offsetY = 3.dp, color = primary.copy(alpha = 0.24f)),
    ),
)

private fun darkFitLogShadows(primary: Color) = FitLogShadows(
    tactileKey = listOf(
        FitLogShadowLayer(radius = 0.dp, offsetY = 1.dp, color = Color.Black.copy(alpha = 0.35f)),
    ),
    card = listOf(
        FitLogShadowLayer(radius = 8.dp, offsetY = 2.dp, color = Color.Black.copy(alpha = 0.24f)),
    ),
    floatingPill = listOf(
        FitLogShadowLayer(radius = 8.dp, offsetY = 2.dp, color = Color.Black.copy(alpha = 0.28f)),
    ),
    bottomSheet = listOf(
        FitLogShadowLayer(radius = 24.dp, offsetY = (-6).dp, color = Color.Black.copy(alpha = 0.45f)),
    ),
    popover = listOf(
        FitLogShadowLayer(radius = 20.dp, offsetY = 6.dp, color = Color.Black.copy(alpha = 0.50f)),
    ),
    primaryBlue = listOf(
        FitLogShadowLayer(radius = 10.dp, offsetY = 3.dp, color = primary.copy(alpha = 0.30f)),
    ),
)

internal fun fitLogShadowsFor(
    darkTheme: Boolean,
    primary: Color = if (darkTheme) primaryDark else primaryLight,
): FitLogShadows =
    if (darkTheme) darkFitLogShadows(primary) else lightFitLogShadows(primary)

fun Modifier.fitLogShadow(
    level: FitLogShadow,
    shape: Shape,
): Modifier = composed {
    val layers = FitLogTokens.shadows.layersFor(level)
    layers.fold(this) { acc, layer ->
        acc.dropShadow(
            shape = shape,
            shadow = Shadow(
                radius = layer.radius,
                spread = layer.spread,
                color = layer.color,
                offset = DpOffset(x = 0.dp, y = layer.offsetY),
            ),
        )
    }
}

@Composable
@ReadOnlyComposable
fun fitLogSurfaceBorder(): BorderStroke? =
    if (FitLogTokens.isDark) BorderStroke(1.dp, FitLogTokens.colors.border) else null
