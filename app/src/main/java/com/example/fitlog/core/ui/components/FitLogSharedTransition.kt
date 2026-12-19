package com.example.fitlog.core.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.example.fitlog.core.ui.theme.FitLogMotion

@OptIn(ExperimentalSharedTransitionApi::class)
val LocalFitLogSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

enum class DiaryTransitionSource {
    Home,
    Calendar,
}

enum class SharedBoundsTier {
    T1CrossPage,
    T2InPage,
}

object FitLogSharedKeys {
    @Immutable
    data class DiaryTitle(
        val dateIso: String,
        val source: DiaryTransitionSource,
    )

    @Immutable
    data class DiaryCard(
        val dateIso: String,
        val source: DiaryTransitionSource,
    )

    @Immutable
    data class DiaryDateText(
        val dateIso: String,
        val source: DiaryTransitionSource,
    )

    @Immutable
    data class ExerciseName(
        val dateIso: String,
        val index: Int,
        val source: DiaryTransitionSource,
    )

    @Immutable
    data class ExerciseCapsule(
        val dateIso: String,
        val index: Int,
        val source: DiaryTransitionSource,
    )

    @Immutable
    data class TemplateCard(
        val templateId: String,
    )

    @Immutable
    data class TemplateTitle(
        val templateId: String,
    )
}

val LocalFitLogNavAnimatedContentScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.fitLogSharedContainerBounds(
    key: Any,
    shape: Shape,
    tier: SharedBoundsTier = SharedBoundsTier.T1CrossPage,
): Modifier = composed {
    val sharedScope = LocalFitLogSharedTransitionScope.current ?: return@composed this
    val animatedScope = LocalFitLogNavAnimatedContentScope.current ?: return@composed this
    sharedScope.sharedContainerBounds(
        modifier = this@composed,
        key = key,
        shape = shape,
        animatedVisibilityScope = animatedScope,
        tier = tier,
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.fitLogSharedContainerBounds(
    key: Any,
    shape: Shape,
    animatedVisibilityScope: AnimatedVisibilityScope,
    tier: SharedBoundsTier = SharedBoundsTier.T2InPage,
): Modifier = composed {
    val sharedScope = LocalFitLogSharedTransitionScope.current ?: return@composed this
    sharedScope.sharedContainerBounds(
        modifier = this@composed,
        key = key,
        shape = shape,
        animatedVisibilityScope = animatedVisibilityScope,
        tier = tier,
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.fitLogSharedTextBounds(
    key: Any,
    tier: SharedBoundsTier = SharedBoundsTier.T1CrossPage,
): Modifier = composed {
    val sharedScope = LocalFitLogSharedTransitionScope.current ?: return@composed this
    val animatedScope = LocalFitLogNavAnimatedContentScope.current ?: return@composed this
    sharedScope.sharedTextBounds(
        modifier = this@composed,
        key = key,
        animatedVisibilityScope = animatedScope,
        tier = tier,
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.fitLogSharedTextBounds(
    key: Any,
    animatedVisibilityScope: AnimatedVisibilityScope,
    tier: SharedBoundsTier = SharedBoundsTier.T2InPage,
): Modifier = composed {
    val sharedScope = LocalFitLogSharedTransitionScope.current ?: return@composed this
    sharedScope.sharedTextBounds(
        modifier = this@composed,
        key = key,
        animatedVisibilityScope = animatedVisibilityScope,
        tier = tier,
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.fitLogSharedSecondaryEnterExit(
    delayMillis: Int = FitLogMotion.T1SecondaryDelayMillis,
): Modifier = composed {
    LocalFitLogSharedTransitionScope.current ?: return@composed this
    val animatedScope = LocalFitLogNavAnimatedContentScope.current ?: return@composed this
    val reduced = FitLogMotion.isReduced
    with(animatedScope) {
        this@composed.animateEnterExit(
            enter = FitLogMotion.secondaryEnter(reduced = reduced, delayMillis = delayMillis),
            exit = FitLogMotion.secondaryExit(reduced = reduced),
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.sharedContainerBounds(
    modifier: Modifier,
    key: Any,
    shape: Shape,
    animatedVisibilityScope: AnimatedVisibilityScope,
    tier: SharedBoundsTier,
): Modifier {
    val boundsSpec = when (tier) {
        SharedBoundsTier.T1CrossPage -> FitLogMotion.t1BoundsSpec()
        SharedBoundsTier.T2InPage -> FitLogMotion.t2BoundsSpec()
    }
    val boundsTransform = BoundsTransform { _, _ -> boundsSpec }

    return modifier.sharedBounds(
        sharedContentState = rememberSharedContentState(key = key),
        animatedVisibilityScope = animatedVisibilityScope,
        enter = fadeIn(FitLogMotion.t2EnterSpec()),
        exit = fadeOut(FitLogMotion.t3ExitSpec()),
        boundsTransform = boundsTransform,
        resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
        clipInOverlayDuringTransition = OverlayClip(shape),
    )
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope.sharedTextBounds(
    modifier: Modifier,
    key: Any,
    animatedVisibilityScope: AnimatedVisibilityScope,
    tier: SharedBoundsTier,
): Modifier {
    val boundsSpec = when (tier) {
        SharedBoundsTier.T1CrossPage -> FitLogMotion.t1BoundsSpec()
        SharedBoundsTier.T2InPage -> FitLogMotion.t2BoundsSpec()
    }
    val boundsTransform = BoundsTransform { _, _ -> boundsSpec }

    return modifier.sharedBounds(
        sharedContentState = rememberSharedContentState(key = key),
        animatedVisibilityScope = animatedVisibilityScope,
        enter = fadeIn(FitLogMotion.t2EnterSpec()),
        exit = fadeOut(FitLogMotion.t3ExitSpec()),
        boundsTransform = boundsTransform,
        resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterStart,
        ),
    )
}
