package com.example.fitlog.core.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

@Composable
fun FitLogBrandIcon(
    modifier: Modifier = Modifier,
    showStackedPaper: Boolean = true,
) {
    val colors = FitLogTokens.colors
    val isDark = FitLogTokens.isDark

    Box(
        modifier = modifier.drawWithCache {
            val side = size.minDimension
            val cardFraction = if (showStackedPaper) 0.78f else 0.96f
            val cardSize = side * cardFraction
            val left = (size.width - cardSize) / 2f
            val top = (size.height - cardSize) / 2f
            val radius = cardSize * 0.223f
            val cornerRadius = CornerRadius(radius, radius)

            val frontRect = Rect(left, top, left + cardSize, top + cardSize)
            val frontClipPath = Path().apply {
                addRoundRect(RoundRect(frontRect, cornerRadius))
            }

            val backColor = if (isDark) colors.dock else colors.paperBg
            val shadowColor = if (isDark) colors.shadow.copy(alpha = 0.24f) else colors.ink.copy(alpha = 0.08f)
            val borderStroke = Stroke(width = (cardSize * 0.012f).coerceAtLeast(1f))

            fun px(f: Float) = left + cardSize * f
            fun py(f: Float) = top + cardSize * f
            fun ps(f: Float) = cardSize * f

            val spinePath = Path().apply {
                val spineR = CornerRadius(ps(0.022f), ps(0.022f))
                addRoundRect(
                    RoundRect(
                        left = px(0f),
                        top = py(0.205f),
                        right = px(0.060f),
                        bottom = py(0.795f),
                        topRightCornerRadius = spineR,
                        bottomRightCornerRadius = spineR,
                    ),
                )
            }

            val outerR = CornerRadius(ps(0.022f), ps(0.022f))
            val innerR = CornerRadius(ps(0.025f), ps(0.025f))
            val barR = CornerRadius(ps(0.010f), ps(0.010f))
            val lineR = CornerRadius(ps(0.010f), ps(0.010f))

            onDrawBehind {
                if (showStackedPaper) {
                    rotate(degrees = 9f, pivot = Offset(left + cardSize * 0.51f, top + cardSize * 0.51f)) {
                        drawRoundRect(
                            color = shadowColor,
                            topLeft = Offset(left + ps(0.008f), top + ps(0.022f)),
                            size = Size(cardSize, cardSize),
                            cornerRadius = cornerRadius,
                        )
                        drawRoundRect(
                            color = backColor,
                            topLeft = Offset(left + ps(0.006f), top + ps(0.008f)),
                            size = Size(cardSize, cardSize),
                            cornerRadius = cornerRadius,
                        )
                        drawRoundRect(
                            color = colors.border,
                            topLeft = Offset(left + ps(0.006f), top + ps(0.008f)),
                            size = Size(cardSize, cardSize),
                            cornerRadius = cornerRadius,
                            style = borderStroke,
                        )
                    }
                }

                drawRoundRect(
                    color = shadowColor,
                    topLeft = Offset(left, top + ps(0.022f)),
                    size = Size(cardSize, cardSize),
                    cornerRadius = cornerRadius,
                )

                drawRoundRect(
                    color = colors.surface,
                    topLeft = Offset(left, top),
                    size = Size(cardSize, cardSize),
                    cornerRadius = cornerRadius,
                )

                clipPath(frontClipPath) {
                    drawPath(path = spinePath, color = colors.primary)
                }

                if (isDark) {
                    drawRoundRect(
                        color = colors.border,
                        topLeft = Offset(left, top),
                        size = Size(cardSize, cardSize),
                        cornerRadius = cornerRadius,
                        style = borderStroke,
                    )
                }

                drawRoundRect(
                    color = colors.ink,
                    topLeft = Offset(px(0.202f), py(0.375f)),
                    size = Size(ps(0.070f), ps(0.250f)),
                    cornerRadius = outerR,
                )
                drawRoundRect(
                    color = colors.ink,
                    topLeft = Offset(px(0.300f), py(0.313f)),
                    size = Size(ps(0.075f), ps(0.374f)),
                    cornerRadius = innerR,
                )
                drawRoundRect(
                    color = colors.ink,
                    topLeft = Offset(px(0.403f), py(0.461f)),
                    size = Size(ps(0.230f), ps(0.078f)),
                    cornerRadius = barR,
                )
                drawRoundRect(
                    color = colors.ink,
                    topLeft = Offset(px(0.661f), py(0.313f)),
                    size = Size(ps(0.075f), ps(0.374f)),
                    cornerRadius = innerR,
                )
                drawRoundRect(
                    color = colors.ink,
                    topLeft = Offset(px(0.764f), py(0.375f)),
                    size = Size(ps(0.070f), ps(0.250f)),
                    cornerRadius = outerR,
                )

                drawRoundRect(
                    color = colors.keyMuted,
                    topLeft = Offset(px(0.202f), py(0.796f)),
                    size = Size(ps(0.632f), ps(0.021f)),
                    cornerRadius = lineR,
                )
                drawRoundRect(
                    color = colors.keyMuted,
                    topLeft = Offset(px(0.202f), py(0.879f)),
                    size = Size(ps(0.632f), ps(0.021f)),
                    cornerRadius = lineR,
                )
            }
        },
    )
}

@Composable
private fun AdaptiveIconMaskPreviewBox(
    label: String,
    shape: androidx.compose.ui.graphics.Shape,
    monochrome: Boolean = false,
) {
    val colors = FitLogTokens.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(shape)
                .background(if (monochrome) colors.primarySoft else colors.dock),
            contentAlignment = Alignment.Center,
        ) {
            if (monochrome) {
                Icon(
                    painter = painterResource(R.drawable.ic_launcher_monochrome),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.requiredSize(108.dp),
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.ic_launcher_background),
                    contentDescription = null,
                    modifier = Modifier.requiredSize(108.dp),
                )
                Image(
                    painter = painterResource(R.drawable.ic_launcher_foreground),
                    contentDescription = null,
                    modifier = Modifier.requiredSize(108.dp),
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkSub,
        )
    }
}

@Preview(name = "BrandIcon - Light Showcase", showBackground = true, widthDp = 390, heightDp = 360)
@Composable
private fun FitLogBrandIconLightPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FitLogBrandIcon(modifier = Modifier.size(120.dp))
                    Image(
                        painter = painterResource(R.drawable.ic_splash_logo),
                        contentDescription = null,
                        modifier = Modifier.size(120.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    AdaptiveIconMaskPreviewBox("Circle", CircleShape)
                    AdaptiveIconMaskPreviewBox("Squircle", RoundedCornerShape(22.dp))
                    AdaptiveIconMaskPreviewBox("Square", RoundedCornerShape(14.dp))
                    AdaptiveIconMaskPreviewBox("Themed", CircleShape, monochrome = true)
                }
            }
        }
    }
}

@Preview(
    name = "BrandIcon - Dark Showcase",
    showBackground = true,
    widthDp = 390,
    heightDp = 240,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun FitLogBrandIconDarkPreview() {
    FitLogTheme(darkTheme = true) {
        Surface(color = FitLogTokens.colors.paperBg) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FitLogBrandIcon(modifier = Modifier.size(120.dp))
                Image(
                    painter = painterResource(R.drawable.ic_splash_logo),
                    contentDescription = null,
                    modifier = Modifier.size(120.dp),
                )
                AdaptiveIconMaskPreviewBox("Themed", CircleShape, monochrome = true)
            }
        }
    }
}
