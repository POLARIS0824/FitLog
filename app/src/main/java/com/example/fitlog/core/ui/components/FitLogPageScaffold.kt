package com.example.fitlog.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens

val PageMaxWidth = 640.dp

private val CompactWidthLimit = 600.dp

@Composable
fun isCompactWindow(): Boolean {
    val width = LocalWindowInfo.current.containerSize.width
    return with(LocalDensity.current) { width.toDp() } < CompactWidthLimit
}

@Composable
fun pageMargin(): Dp = if (isCompactWindow()) 16.dp else 24.dp

@Composable
fun FitLogPageScaffold(
    topBar: @Composable () -> Unit,
    isScrolled: Boolean,
    modifier: Modifier = Modifier,
    bottomOverlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val topBarBlurRadius = rememberTopBarBlurRadius(isScrolled = isScrolled)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = FitLogTokens.colors.paperBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = topBar,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clearFocusOnOutsideTap(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = PageMaxWidth)
                    .fillMaxSize()
                    .consumeWindowInsets(innerPadding)
                    .fitLogTopBarProgressiveBlur(
                        topBarHeight = innerPadding.calculateTopPadding(),
                        blurRadius = topBarBlurRadius,
                    ),
            ) {
                content(innerPadding)
            }
            if (bottomOverlay != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = PageMaxWidth)
                        .fillMaxWidth(),
                    content = bottomOverlay,
                )
            }
        }
    }
}

@Preview(name = "FitLogPageScaffold - 页面骨架", showBackground = true, widthDp = 390, heightDp = 640)
@Composable
private fun FitLogPageScaffoldPreview() {
    FitLogTheme {
        FitLogPageScaffold(
            topBar = {
                FitLogTopBar(
                    title = "模板管理",
                    navigationIcon = { FitLogBackButton(onClick = {}) },
                )
            },
            isScrolled = false,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .padding(innerPadding)
                    .padding(horizontal = pageMargin()),
            ) {
                FitLogCard {
                    Text(
                        text = "胸肌与三头",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
    }
}
