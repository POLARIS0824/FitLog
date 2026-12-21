package com.example.fitlog.core.ui.components

import android.content.res.Configuration
import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.blur.BlurRadiusSpec
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import com.example.fitlog.core.ui.theme.tabular

object FitLogTopBarDefaults {
    val windowInsets: WindowInsets
        @Composable
        get() = WindowInsets.safeDrawing
            .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

    val ProgressiveBlurRadius: Dp = 14.dp
}

fun Modifier.fitLogTopBarFade(color: Color): Modifier =
    if (color == Color.Unspecified || color.alpha == 0f) {
        this
    } else {
        drawWithCache {
            val supportsProgressiveBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            val topAlpha = if (supportsProgressiveBlur) 0.72f else 1.0f
            val midAlpha = if (supportsProgressiveBlur) 0.42f else 0.88f
            val brush = Brush.verticalGradient(
                0.0f to color.copy(alpha = topAlpha),
                0.62f to color.copy(alpha = midAlpha),
                1.0f to color.copy(alpha = 0f),
            )
            onDrawBehind {
                drawRect(brush = brush)
            }
        }
    }

@Composable
fun rememberTopBarBlurRadius(
    isScrolled: Boolean,
    maxRadius: Dp = FitLogTopBarDefaults.ProgressiveBlurRadius,
): State<Dp> = animateDpAsState(
    targetValue = if (isScrolled) maxRadius else 0.dp,
    animationSpec = if (isScrolled) FitLogMotion.t3EnterSpec() else FitLogMotion.t3ExitSpec(),
    label = "top_bar_progressive_blur_radius",
)

fun Modifier.fitLogTopBarProgressiveBlur(
    topBarHeight: Dp,
    blurRadius: State<Dp>,
): Modifier = blur {
    val radius = blurRadius.value
    edgeTreatment = BlurredEdgeTreatment.Unbounded
    blurRadiusSpec = if (radius > 0.dp && topBarHeight > 0.dp) {
        BlurRadiusSpec.linearGradient(
            start = DpOffset.Zero,
            end = DpOffset(0.dp, topBarHeight),
            startRadius = radius,
            endRadius = 0.dp,
        )
    } else {
        BlurRadiusSpec.uniform(0.dp)
    }
}

@Composable
fun FitLogTopBar(
    title: String,
    modifier: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    titleStyle: TextStyle = MaterialTheme.typography.titleSmall.tabular,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
    windowInsets: WindowInsets = FitLogTopBarDefaults.windowInsets,
    fadeColor: Color = FitLogTokens.colors.paperBg,
) {
    val colors = FitLogTokens.colors
    val margin = pageMargin()
    val startPadding = if (navigationIcon != null) (margin - 4.dp).coerceAtLeast(0.dp) else margin
    val endPadding = if (actions != null) (margin - 4.dp).coerceAtLeast(0.dp) else margin

    Box(
        modifier = modifier
            .fillMaxWidth()
            .fitLogTopBarFade(fadeColor)
            .windowInsetsPadding(windowInsets),
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = PageMaxWidth)
                .fillMaxWidth()
                .padding(
                    start = startPadding,
                    end = endPadding,
                    top = 8.dp,
                    bottom = 12.dp,
                )
                .heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            navigationIcon?.invoke()
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (title.isNotEmpty()) {
                    Text(
                        text = title,
                        style = titleStyle,
                        color = colors.inkSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = titleModifier.semantics { heading() },
                    )
                }
            }
            actions?.invoke(this)
        }
    }
}

@Composable
fun FitLogBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FitLogFloatingIconButton(
        onClick = onClick,
        modifier = modifier,
    ) {
        Icon(
            painter = painterResource(R.drawable.chevron_left_24px),
            contentDescription = stringResource(R.string.common_back),
            modifier = Modifier.size(22.dp),
        )
    }
}

@Preview(name = "FitLogTopBar - 浅色滚动叠层", showBackground = true, widthDp = 390)
@Composable
private fun FitLogTopBarLightPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            Box {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 42.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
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
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
                FitLogTopBar(
                    title = "12月10日 周四",
                    navigationIcon = { FitLogBackButton(onClick = {}) },
                    actions = {
                        FitLogFloatingIconButton(onClick = {}) {
                            Icon(
                                painter = painterResource(R.drawable.more_horiz_24px),
                                contentDescription = null,
                            )
                        }
                    },
                )
            }
        }
    }
}

@Preview(
    name = "FitLogTopBar - 深色",
    showBackground = true,
    widthDp = 390,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun FitLogTopBarDarkPreview() {
    FitLogTheme(darkTheme = true) {
        Surface(color = FitLogTokens.colors.paperBg) {
            Box {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 42.dp, bottom = 24.dp),
                ) {
                    FitLogCard {
                        Column {
                            Text(
                                text = "胸肌与三头",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            )
                            FitLogDivider()
                            Text(
                                text = "背部与二头",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            )
                        }
                    }
                }
                FitLogTopBar(
                    title = "模板管理",
                    navigationIcon = { FitLogBackButton(onClick = {}) },
                    actions = {
                        FitLogFloatingIconButton(onClick = {}) {
                            Icon(
                                painter = painterResource(R.drawable.more_horiz_24px),
                                contentDescription = null,
                            )
                        }
                    },
                )
            }
        }
    }
}
