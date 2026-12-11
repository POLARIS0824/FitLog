package com.example.fitlog.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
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
