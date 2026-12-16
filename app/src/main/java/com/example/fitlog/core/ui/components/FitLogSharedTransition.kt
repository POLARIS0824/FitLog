package com.example.fitlog.core.ui.components

import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.ContentScale
import androidx.navigation3.ui.LocalNavAnimatedContentScope

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalFitLogSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

object FitLogSharedKeys {
    @Immutable
    data class DiaryTitle(val dateIso: String)

    @Immutable
    data class DiaryDate(val dateIso: String)
}

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.fitLogSharedTextBounds(key: Any): Modifier = composed {
    val sharedScope = LocalFitLogSharedTransitionScope.current ?: return@composed this
    val animatedScope = LocalNavAnimatedContentScope.current
    val motion = MaterialTheme.motionScheme
    val boundsTransform = BoundsTransform { _, _ -> motion.defaultSpatialSpec() }

    with(sharedScope) {
        this@composed.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = animatedScope,
            enter = fadeIn(motion.defaultEffectsSpec()),
            exit = fadeOut(motion.fastEffectsSpec()),
            boundsTransform = boundsTransform,
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                contentScale = ContentScale.Fit,
                alignment = Alignment.CenterStart,
            ),
        )
    }
}
