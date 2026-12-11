@file:OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.example.fitlog.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.fitlog.core.ui.theme.FitLogTheme

@Composable
fun DelayedLoadingIndicator(
    loading: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = LoadingIndicatorDefaults.ContainerHeight,
    color: Color = LoadingIndicatorDefaults.indicatorColor,
) {
    val motion = MaterialTheme.motionScheme
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = rememberDelayedVisibility(loading),
            enter = fadeIn(motion.defaultEffectsSpec()),
            exit = fadeOut(motion.fastEffectsSpec()),
        ) {
            LoadingIndicator(modifier = Modifier.size(size), color = color)
        }
    }
}

@Preview(name = "DelayedLoadingIndicator - 加载中", showBackground = true)
@Composable
private fun DelayedLoadingIndicatorPreviewLight() {
    FitLogTheme(dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Box(Modifier.padding(16.dp)) {
                DelayedLoadingIndicator(loading = true)
            }
        }
    }
}

@Preview(name = "DelayedLoadingIndicator - 深色", showBackground = true)
@Composable
private fun DelayedLoadingIndicatorPreviewDark() {
    FitLogTheme(darkTheme = true, dynamicColor = false) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Box(Modifier.padding(16.dp)) {
                DelayedLoadingIndicator(loading = true)
            }
        }
    }
}
