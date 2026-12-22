package com.example.fitlog.core.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

internal val LocalFitLogReducedMotion = staticCompositionLocalOf { false }

internal fun isSystemAnimationDisabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
}.getOrDefault(false)

object FitLogMotion {
    const val T1SecondaryDelayMillis = 28
    const val T2EnterMillis = 300
    const val T2ExitMillis = 240
    const val T3EnterMillis = 180
    const val T3ExitMillis = 140
    const val ReducedFadeMillis = 60

    val T1BoundsSpring: FiniteAnimationSpec<Rect> = spring(
        dampingRatio = 0.88f,
        stiffness = Spring.StiffnessMediumLow,
    )

    val T2SizeSpring: FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    val T2OffsetSpring: FiniteAnimationSpec<IntOffset> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    val T2FloatSpring: FiniteAnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    val T2BoundsSpring: FiniteAnimationSpec<Rect> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    fun <T> t2Spring(): FiniteAnimationSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    fun <T> t2EnterTween(delayMillis: Int = 0): FiniteAnimationSpec<T> = tween(
        durationMillis = T2EnterMillis,
        delayMillis = delayMillis,
        easing = FastOutSlowInEasing,
    )

    fun <T> t2ExitTween(): FiniteAnimationSpec<T> = tween(
        durationMillis = T2ExitMillis,
        easing = FastOutSlowInEasing,
    )

    fun <T> t3EnterTween(delayMillis: Int = 0): FiniteAnimationSpec<T> = tween(
        durationMillis = T3EnterMillis,
        delayMillis = delayMillis,
        easing = FastOutSlowInEasing,
    )

    fun <T> t3ExitTween(): FiniteAnimationSpec<T> = tween(
        durationMillis = T3ExitMillis,
        easing = FastOutSlowInEasing,
    )

    fun <T> reducedFadeTween(): FiniteAnimationSpec<T> = tween(
        durationMillis = ReducedFadeMillis,
        easing = FastOutSlowInEasing,
    )

    val isReduced: Boolean
        @Composable @ReadOnlyComposable get() = LocalFitLogReducedMotion.current

    @Composable
    @ReadOnlyComposable
    fun t1BoundsSpec(): FiniteAnimationSpec<Rect> =
        if (isReduced) snap() else T1BoundsSpring

    @Composable
    @ReadOnlyComposable
    fun t2SizeSpec(): FiniteAnimationSpec<IntSize> =
        if (isReduced) snap() else T2SizeSpring

    @Composable
    @ReadOnlyComposable
    fun t2OffsetSpec(): FiniteAnimationSpec<IntOffset> =
        if (isReduced) snap() else T2OffsetSpring

    @Composable
    @ReadOnlyComposable
    fun t2FloatSpec(): FiniteAnimationSpec<Float> =
        if (isReduced) snap() else T2FloatSpring

    @Composable
    @ReadOnlyComposable
    fun t2BoundsSpec(): FiniteAnimationSpec<Rect> =
        if (isReduced) snap() else T2BoundsSpring

    @Composable
    @ReadOnlyComposable
    fun <T> t2SpringSpec(): FiniteAnimationSpec<T> =
        if (isReduced) snap() else t2Spring()

    @Composable
    @ReadOnlyComposable
    fun <T> t2EnterSpec(delayMillis: Int = 0): FiniteAnimationSpec<T> =
        if (isReduced) reducedFadeTween() else t2EnterTween(delayMillis)

    @Composable
    @ReadOnlyComposable
    fun <T> t2ExitSpec(): FiniteAnimationSpec<T> =
        if (isReduced) reducedFadeTween() else t2ExitTween()

    @Composable
    @ReadOnlyComposable
    fun <T> t3EnterSpec(delayMillis: Int = 0): FiniteAnimationSpec<T> =
        if (isReduced) reducedFadeTween() else t3EnterTween(delayMillis)

    @Composable
    @ReadOnlyComposable
    fun <T> t3ExitSpec(): FiniteAnimationSpec<T> =
        if (isReduced) reducedFadeTween() else t3ExitTween()

    fun secondaryEnter(
        reduced: Boolean,
        delayMillis: Int = T1SecondaryDelayMillis,
    ): EnterTransition = if (reduced) {
        fadeIn(reducedFadeTween())
    } else {
        fadeIn(
            tween(
                durationMillis = T2ExitMillis,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing,
            ),
        ) + slideInVertically(
            animationSpec = tween(
                durationMillis = T2EnterMillis,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing,
            ),
            initialOffsetY = { it / 10 },
        )
    }

    fun secondaryExit(reduced: Boolean): ExitTransition = if (reduced) {
        fadeOut(reducedFadeTween())
    } else {
        fadeOut(t3ExitTween())
    }

    fun directionalContentTransform(
        forward: Boolean,
        reduced: Boolean,
        slideFraction: Int = 4,
    ): ContentTransform {
        if (reduced) {
            return fadeIn(reducedFadeTween()) togetherWith fadeOut(reducedFadeTween())
        }
        val enter = slideInHorizontally(
            animationSpec = t2EnterTween(),
            initialOffsetX = { fullWidth ->
                val delta = fullWidth / slideFraction
                if (forward) delta else -delta
            },
        ) + fadeIn(t2EnterTween())
        val exit = slideOutHorizontally(
            animationSpec = t2ExitTween(),
            targetOffsetX = { fullWidth ->
                val delta = fullWidth / slideFraction
                if (forward) -delta else delta
            },
        ) + fadeOut(t2ExitTween())
        return enter togetherWith exit
    }

    val SearchMorphEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    const val SearchMorphMillis = 320
    const val SearchIconTintMillis = 220
    const val SearchInputEnterDelayMillis = 80
    const val SearchInputEnterMillis = 180
    const val SearchInputExitMillis = 100
    const val SearchCalendarMillis = 220
    const val SearchCloseEnterDelayMillis = 70
    const val SearchCloseEnterMillis = 260
    const val SearchCloseExitMillis = 140

    fun <T> searchMorphSpec(reduced: Boolean): FiniteAnimationSpec<T> =
        if (reduced) snap() else tween(durationMillis = SearchMorphMillis, easing = SearchMorphEasing)

    fun <T> searchIconTintSpec(reduced: Boolean): FiniteAnimationSpec<T> =
        if (reduced) snap() else tween(durationMillis = SearchIconTintMillis, easing = SearchMorphEasing)

    fun <T> searchInputSpec(expanding: Boolean, reduced: Boolean): FiniteAnimationSpec<T> = when {
        reduced -> snap()
        expanding -> tween(
            durationMillis = SearchInputEnterMillis,
            delayMillis = SearchInputEnterDelayMillis,
            easing = SearchMorphEasing,
        )
        else -> tween(
            durationMillis = SearchInputExitMillis,
            easing = FastOutLinearInEasing,
        )
    }

    fun <T> searchCalendarSpec(reduced: Boolean): FiniteAnimationSpec<T> =
        if (reduced) snap() else tween(durationMillis = SearchCalendarMillis, easing = SearchMorphEasing)

    fun <T> searchCloseSpec(expanding: Boolean, reduced: Boolean): FiniteAnimationSpec<T> = when {
        reduced -> snap()
        expanding -> tween(
            durationMillis = SearchCloseEnterMillis,
            delayMillis = SearchCloseEnterDelayMillis,
            easing = SearchMorphEasing,
        )
        else -> tween(
            durationMillis = SearchCloseExitMillis,
            easing = FastOutLinearInEasing,
        )
    }
}
