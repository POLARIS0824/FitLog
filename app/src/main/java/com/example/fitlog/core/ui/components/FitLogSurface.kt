package com.example.fitlog.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogShadow
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.fitLogShadow
import com.example.fitlog.core.ui.theme.fitLogSurfaceBorder

@Composable
fun FitLogCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = FitLogTokens.colors.surface,
    contentColor: Color = FitLogTokens.colors.ink,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .fitLogShadow(level = FitLogShadow.Card, shape = shape),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = fitLogSurfaceBorder(),
        content = content,
    )
}

@Composable
fun FitLogCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = FitLogTokens.colors.surface,
    contentColor: Color = FitLogTokens.colors.ink,
    content: @Composable () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .fitLogShadow(level = FitLogShadow.Card, shape = shape),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = fitLogSurfaceBorder(),
        content = content,
    )
}

@Composable
fun FitLogCardActionRow(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = {
        Icon(
            painter = painterResource(R.drawable.add_24px),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(18.dp),
        )
    },
) {
    val accentColor = MaterialTheme.colorScheme.onPrimaryContainer

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingIcon?.invoke()
        Text(
            text = label,
            style = MaterialTheme.typography.labelLargeEmphasized,
            color = accentColor,
        )
    }
}

@Composable
fun FitLogFloatingPill(
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape,
    containerColor: Color = FitLogTokens.colors.surface,
    contentColor: Color = FitLogTokens.colors.ink,
    border: BorderStroke? = fitLogSurfaceBorder(),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fitLogShadow(level = FitLogShadow.FloatingPill, shape = shape),
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        border = border,
        content = content,
    )
}

@Composable
fun FitLogFloatingIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shadow: FitLogShadow = FitLogShadow.FloatingPill,
    colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(
        containerColor = FitLogTokens.colors.surface,
        contentColor = FitLogTokens.colors.ink,
    ),
    content: @Composable () -> Unit,
) {
    val border = fitLogSurfaceBorder()
    Box(
        modifier = modifier.minimumInteractiveComponentSize(),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
            FilledIconButton(
                onClick = onClick,
                enabled = enabled,
                shape = CircleShape,
                colors = colors,
                modifier = Modifier
                    .size(IconButtonDefaults.smallContainerSize())
                    .fitLogShadow(level = shadow, shape = CircleShape)
                    .then(if (border != null) Modifier.border(border, CircleShape) else Modifier),
                content = content,
            )
        }
    }
}

@Composable
fun FitLogDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = FitLogTokens.colors.border,
    )
}

fun Modifier.fitLogLeadingAccentBar(
    color: Color,
    alpha: () -> Float = { 1f },
    scaleY: () -> Float = { 1f },
    barWidth: Dp = 3.dp,
    verticalInset: Dp = 12.dp,
    cornerRadius: Dp = 2.dp,
): Modifier {
    val path = Path()
    return drawWithContent {
        drawContent()
        val resolvedAlpha = alpha().coerceIn(0f, 1f)
        val resolvedScaleY = scaleY().coerceIn(0f, 1f)
        if (resolvedAlpha > 0f && resolvedScaleY > 0f) {
            val widthPx = barWidth.toPx()
            val insetPx = verticalInset.toPx()
            val baseHeight = (size.height - insetPx * 2f).coerceAtLeast(0f)
            val barHeight = baseHeight * resolvedScaleY
            val top = (size.height - barHeight) / 2f
            val corner = CornerRadius(cornerRadius.toPx())
            path.rewind()
            path.addRoundRect(
                RoundRect(
                    left = 0f,
                    top = top,
                    right = widthPx,
                    bottom = top + barHeight,
                    topRightCornerRadius = corner,
                    bottomRightCornerRadius = corner,
                ),
            )
            drawPath(
                path = path,
                color = color,
                alpha = resolvedAlpha,
            )
        }
    }
}

@Preview(name = "FitLogSurface - 基础原语", showBackground = true)
@Composable
private fun FitLogSurfacePreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FitLogFloatingIconButton(onClick = {}) {
                        Icon(
                            painter = painterResource(R.drawable.chevron_left_24px),
                            contentDescription = null,
                        )
                    }
                    FitLogFloatingPill(modifier = Modifier.height(40.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.tune_24px),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text("全部部位", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    FitLogFloatingIconButton(onClick = {}) {
                        Icon(
                            painter = painterResource(R.drawable.more_horiz_24px),
                            contentDescription = null,
                        )
                    }
                }
                FitLogCard {
                    Column {
                        Text(
                            text = "平板杠铃卧推",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                        FitLogDivider()
                        Text(
                            text = "上斜哑铃卧推",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                        FitLogDivider()
                        FitLogCardActionRow(
                            label = "添加动作",
                            onClick = {},
                        )
                    }
                }
            }
        }
    }
}
