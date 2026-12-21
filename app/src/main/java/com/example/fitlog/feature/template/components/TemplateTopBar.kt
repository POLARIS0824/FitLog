package com.example.fitlog.feature.template.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.fitlog.R
import com.example.fitlog.core.ui.components.FitLogBackButton
import com.example.fitlog.core.ui.components.FitLogFloatingIconButton
import com.example.fitlog.core.ui.components.FitLogTopBar
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTokens

@Composable
fun TemplateTopBar(
    title: String,
    isReordering: Boolean,
    showSortAction: Boolean,
    onBack: () -> Unit,
    onToggleReordering: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val colors = FitLogTokens.colors
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current

    FitLogTopBar(
        title = title,
        modifier = modifier,
        navigationIcon = { FitLogBackButton(onClick = onBack) },
        actions = when {
            showSortAction -> {
                {
                    FitLogFloatingIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onToggleReordering()
                        },
                    ) {
                        val reducedMotion = FitLogMotion.isReduced
                        val enterSpec = FitLogMotion.t3EnterSpec<Float>()
                        val exitSpec = FitLogMotion.t3ExitSpec<Float>()
                        AnimatedContent(
                            targetState = isReordering,
                            transitionSpec = {
                                if (reducedMotion) {
                                    fadeIn(enterSpec).togetherWith(fadeOut(exitSpec))
                                } else {
                                    (fadeIn(enterSpec) + scaleIn(enterSpec, initialScale = 0.85f))
                                        .togetherWith(fadeOut(exitSpec) + scaleOut(exitSpec, targetScale = 0.85f))
                                }
                            },
                            label = "template_sort_icon",
                        ) { reordering ->
                            if (reordering) {
                                Icon(
                                    painter = painterResource(R.drawable.check_24px),
                                    contentDescription = stringResource(R.string.template_cd_sort_done),
                                    tint = scheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.swap_vert_24px),
                                    contentDescription = stringResource(R.string.template_cd_sort),
                                    tint = colors.ink,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
            trailingAction != null -> {
                { trailingAction() }
            }
            else -> null
        },
    )
}
