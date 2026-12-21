package com.example.fitlog.core.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

internal data class FitLogAiGlowPalette(
    val base: Color,
    val low: Color,
    val mid: Color,
    val high: Color,
)

internal fun fitLogAiGlowPalette(
    primary: Color,
    dark: Boolean,
): FitLogAiGlowPalette {
    val primaryLch = rgbToOklch(primary.red, primary.green, primary.blue)
    val hue = if (primaryLch.chroma < 0.02f) 255f else primaryLch.hue
    return if (dark) {
        FitLogAiGlowPalette(
            base = oklchToColor(0.085f, 0.010f, hue),
            low = oklchToColor(0.26f, 0.090f, hue - 2f),
            mid = oklchToColor(0.38f, 0.125f, hue),
            high = oklchToColor(0.50f, 0.135f, hue + 3f),
        )
    } else {
        FitLogAiGlowPalette(
            base = oklchToColor(0.996f, 0.003f, hue),
            low = oklchToColor(0.76f, 0.115f, hue - 4f),
            mid = oklchToColor(0.86f, 0.080f, hue - 7f),
            high = oklchToColor(0.95f, 0.032f, hue - 10f),
        )
    }
}

internal data class Oklch(
    val lightness: Float,
    val chroma: Float,
    val hue: Float,
)

internal fun rgbToOklch(
    red: Float,
    green: Float,
    blue: Float,
): Oklch {
    val linearRed = srgbToLinear(red)
    val linearGreen = srgbToLinear(green)
    val linearBlue = srgbToLinear(blue)

    val l = 0.4122214708f * linearRed + 0.5363325363f * linearGreen + 0.0514459929f * linearBlue
    val m = 0.2119034982f * linearRed + 0.6806995451f * linearGreen + 0.1073969566f * linearBlue
    val s = 0.0883024619f * linearRed + 0.2817188376f * linearGreen + 0.6299787005f * linearBlue

    val lRoot = cbrt(l)
    val mRoot = cbrt(m)
    val sRoot = cbrt(s)

    val lightness = 0.2104542553f * lRoot + 0.7936177850f * mRoot - 0.0040720468f * sRoot
    val a = 1.9779984951f * lRoot - 2.4285922050f * mRoot + 0.4505937099f * sRoot
    val b = 0.0259040371f * lRoot + 0.7827717662f * mRoot - 0.8086757660f * sRoot
    val chroma = hypot(a, b)
    val hue = ((atan2(b, a) * 180f / Math.PI.toFloat()) + 360f) % 360f
    return Oklch(lightness, chroma, hue)
}

internal fun oklchToColor(
    lightness: Float,
    chroma: Float,
    hue: Float,
): Color {
    var low = 0f
    var high = chroma
    if (!isInGamut(oklchToLinearRgb(lightness, chroma, hue))) {
        repeat(16) {
            val mid = (low + high) / 2f
            if (isInGamut(oklchToLinearRgb(lightness, mid, hue))) {
                low = mid
            } else {
                high = mid
            }
        }
        return linearRgbToColor(oklchToLinearRgb(lightness, low, hue))
    }
    return linearRgbToColor(oklchToLinearRgb(lightness, chroma, hue))
}

private fun oklchToLinearRgb(
    lightness: Float,
    chroma: Float,
    hue: Float,
): FloatArray {
    val radians = hue * Math.PI.toFloat() / 180f
    val a = chroma * cos(radians)
    val b = chroma * sin(radians)

    val lRoot = lightness + 0.3963377774f * a + 0.2158037573f * b
    val mRoot = lightness - 0.1055613458f * a - 0.0638541728f * b
    val sRoot = lightness - 0.0894841775f * a - 1.2914855480f * b

    val l = lRoot * lRoot * lRoot
    val m = mRoot * mRoot * mRoot
    val s = sRoot * sRoot * sRoot

    return floatArrayOf(
        4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s,
        -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s,
        -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s,
    )
}

private fun linearRgbToColor(linearRgb: FloatArray): Color = Color(
    red = linearToSrgb(linearRgb[0]).coerceIn(0f, 1f),
    green = linearToSrgb(linearRgb[1]).coerceIn(0f, 1f),
    blue = linearToSrgb(linearRgb[2]).coerceIn(0f, 1f),
)

private fun isInGamut(linearRgb: FloatArray): Boolean =
    linearRgb.all { it in -0.0001f..1.0001f }

private fun srgbToLinear(value: Float): Float =
    if (value <= 0.04045f) value / 12.92f else ((value + 0.055f) / 1.055f).pow(2.4f)

private fun linearToSrgb(value: Float): Float =
    if (value <= 0.0031308f) value * 12.92f else 1.055f * value.pow(1f / 2.4f) - 0.055f

private fun cbrt(value: Float): Float =
    if (value >= 0f) value.pow(1f / 3f) else -((-value).pow(1f / 3f))
