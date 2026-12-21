package com.example.fitlog.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTheme
import com.example.fitlog.core.ui.theme.FitLogTokens
import kotlinx.coroutines.delay

private const val DelayedFeedbackMillis = 300L

@Composable
fun rememberDelayedVisibility(
    active: Boolean,
    delayMillis: Long = DelayedFeedbackMillis,
): Boolean {
    val inspecting = LocalInspectionMode.current
    var elapsed by remember(active) { mutableStateOf(false) }
    if (active && !inspecting) {
        LaunchedEffect(delayMillis) {
            delay(delayMillis)
            elapsed = true
        }
    }
    return active && (inspecting || elapsed)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FitLogLoadingIndicator(
    loading: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = LoadingIndicatorDefaults.ContainerHeight,
    color: Color = LoadingIndicatorDefaults.indicatorColor,
    delayMillis: Long = DelayedFeedbackMillis,
) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        val visible = if (delayMillis <= 0L) loading else rememberDelayedVisibility(loading, delayMillis)
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(FitLogMotion.t2EnterSpec()),
            exit = fadeOut(FitLogMotion.t3ExitSpec()),
        ) {
            LoadingIndicator(modifier = Modifier.size(size), color = color)
        }
    }
}

@Composable
fun FitLogLoadingPage(
    modifier: Modifier = Modifier,
    loading: Boolean = true,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        FitLogLoadingIndicator(loading = loading)
    }
}

@Preview(name = "FitLogLoadingIndicator - 加载中", showBackground = true)
@Composable
private fun FitLogLoadingIndicatorPreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            Box(Modifier.padding(16.dp)) {
                FitLogLoadingIndicator(loading = true)
            }
        }
    }
}

@Preview(name = "FitLogLoadingPage - 加载页", showBackground = true, widthDp = 390, heightDp = 480)
@Composable
private fun FitLogLoadingPagePreview() {
    FitLogTheme {
        Surface(color = FitLogTokens.colors.paperBg) {
            FitLogLoadingPage()
        }
    }
}
