package com.example.fitlog.core.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import com.example.fitlog.core.ui.theme.FitLogColors
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTokens
import kotlin.random.Random

private const val LightGlowIntensity = 0.84f
private const val DarkGlowIntensity = 0.78f
private const val LightGlowFloor = 0.0f
private const val DarkGlowFloor = 0.0f
private const val TimeWrapSeconds = 10_000f

@Composable
fun Modifier.fitLogIridescentGlow(): Modifier {
    val colors = FitLogTokens.colors
    val dark = FitLogTokens.isDark
    val reducedMotion = FitLogMotion.isReduced
    val inspection = LocalInspectionMode.current

    return if (!inspection && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        withShaderGlow(
            colors = colors,
            dark = dark,
            reducedMotion = reducedMotion,
        )
    } else {
        val base = colors.aiGlowBase
        val strength = if (dark) DarkGlowIntensity else LightGlowIntensity
        val low = colors.aiGlowLow
        val mid = colors.aiGlowMid
        val high = colors.aiGlowHigh
        if (dark) {
            drawWithCache {
                val wash = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to base,
                        0.28f to lerp(base, low, strength * 0.16f),
                        0.68f to lerp(base, mid, strength * 0.46f),
                        1f to lerp(base, high, strength * 0.62f),
                    ),
                )
                onDrawBehind {
                    drawRect(brush = wash)
                }
            }
        } else {
            drawWithCache {
                val wash = Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to base,
                        0.26f to lerp(base, high, strength * 0.18f),
                        0.66f to lerp(base, high, strength * 0.62f),
                        1f to lerp(base, mid, strength * 0.82f),
                    ),
                )
                onDrawBehind {
                    drawRect(brush = wash)
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun Modifier.withShaderGlow(
    colors: FitLogColors,
    dark: Boolean,
    reducedMotion: Boolean,
): Modifier {
    val shaderSource = if (dark) IridescentDarkGlowShaderSource else IridescentGlowShaderSource
    val shader = remember(shaderSource) { RuntimeShader(shaderSource) }
    val brush = remember(shader) { ShaderBrush(shader) }
    val seed = remember { Random.nextFloat() * 120f + 7.3f }
    val timeState = rememberOrganicGlowTime(seed = seed, reducedMotion = reducedMotion)
    val base = colors.aiGlowBase
    val low = colors.aiGlowLow
    val mid = colors.aiGlowMid
    val high = colors.aiGlowHigh
    val intensity = if (dark) DarkGlowIntensity else LightGlowIntensity
    val floor = if (dark) DarkGlowFloor else LightGlowFloor

    return drawWithCache {
        shader.setFloatUniform("uSize", size.width, size.height)
        shader.setFloatUniform("uBase", base.red, base.green, base.blue)
        shader.setFloatUniform("uLow", low.red, low.green, low.blue)
        shader.setFloatUniform("uMid", mid.red, mid.green, mid.blue)
        shader.setFloatUniform("uHigh", high.red, high.green, high.blue)
        shader.setFloatUniform("uIntensity", intensity)
        shader.setFloatUniform("uFloor", floor)
        onDrawBehind {
            shader.setFloatUniform("uTime", timeState.value)
            drawRect(brush = brush)
        }
    }
}

@Composable
private fun rememberOrganicGlowTime(
    seed: Float,
    reducedMotion: Boolean,
): State<Float> {
    val time = remember(seed) { mutableFloatStateOf(seed) }
    LaunchedEffect(seed, reducedMotion) {
        if (reducedMotion) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) * 1e-9f).coerceIn(0f, 0.05f)
                    time.floatValue = (time.floatValue + dt) % TimeWrapSeconds
                }
                lastNanos = frameNanos
            }
        }
    }
    return time
}

private const val OrganicNoiseFunctions = """
float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float noise2(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

float fbm2(float2 p) {
    float v = 0.0;
    float a = 0.55;
    float2x2 rot = float2x2(0.80, -0.60, 0.60, 0.80);
    for (int i = 0; i < 3; i++) {
        v += a * noise2(p);
        p = rot * p * 1.92 + float2(17.1, 31.7);
        a *= 0.48;
    }
    return v;
}
"""

private const val IridescentGlowShaderSource = """
uniform float uTime;
uniform float2 uSize;
uniform float3 uBase;
uniform float3 uLow;
uniform float3 uMid;
uniform float3 uHigh;
uniform float uIntensity;
uniform float uFloor;
$OrganicNoiseFunctions
half4 main(float2 fragCoord) {
    float t = uTime * 0.32;
    float2 uv = fragCoord / max(uSize, float2(1.0));

    float n1 = fbm2(float2(uv.x * 1.15 + t * 0.14, uv.y * 0.55 - t * 0.08)) - 0.5;
    float n2 = fbm2(float2(uv.x * 0.75 - t * 0.11 + 5.7, uv.y * 0.45 + t * 0.06 + 2.3)) - 0.5;

    float horizonWave =
        sin(uv.x * 2.5 + t * 0.52) * 0.075 +
        sin(uv.x * 1.6 - t * 0.37 + 1.8) * 0.055 +
        n1 * 0.11;

    float wash = smoothstep(0.06, 1.06, uv.y + horizonWave);
    float washCurve = mix(wash * wash, wash, 0.34);

    float lateralPhase =
        0.5 + 0.5 * sin(uv.x * 2.1 - t * 0.41 + n2 * 1.6);
    float lateral = mix(0.82, 1.08, lateralPhase);

    float flow = clamp(washCurve * lateral, 0.0, 1.0);

    float bandMid = smoothstep(0.28, 0.86, flow);
    float bandLow = smoothstep(0.66, 1.0, flow);
    float3 tint = mix(uHigh, uMid, bandMid);
    tint = mix(tint, uLow, bandLow * 0.24);

    float presence = uFloor + (1.0 - uFloor) * flow;
    float3 col = mix(uBase, tint, presence * uIntensity);
    return half4(half3(col), 1.0);
}
"""

private const val IridescentDarkGlowShaderSource = """
uniform float uTime;
uniform float2 uSize;
uniform float3 uBase;
uniform float3 uLow;
uniform float3 uMid;
uniform float3 uHigh;
uniform float uIntensity;
uniform float uFloor;
$OrganicNoiseFunctions
half4 main(float2 fragCoord) {
    float t = uTime * 0.28;
    float2 uv = fragCoord / max(uSize, float2(1.0));

    float n1 = fbm2(float2(uv.x * 1.10 + t * 0.12, uv.y * 0.52 - t * 0.07)) - 0.5;
    float n2 = fbm2(float2(uv.x * 0.70 - t * 0.10 + 4.9, uv.y * 0.42 + t * 0.05 + 1.9)) - 0.5;

    float horizonWave =
        sin(uv.x * 2.4 + t * 0.46) * 0.070 +
        sin(uv.x * 1.5 - t * 0.33 + 1.6) * 0.050 +
        n1 * 0.10;

    float wash = smoothstep(0.08, 1.06, uv.y + horizonWave);
    float washCurve = mix(wash * wash, wash, 0.30);

    float lateralPhase =
        0.5 + 0.5 * sin(uv.x * 2.0 - t * 0.36 + n2 * 1.5);
    float lateral = mix(0.80, 1.08, lateralPhase);

    float flow = clamp(washCurve * lateral, 0.0, 1.0);

    float3 tint = mix(uLow, uMid, smoothstep(0.24, 0.80, flow));
    tint = mix(tint, uHigh, smoothstep(0.64, 1.0, flow) * 0.38);

    float presence = uFloor + (1.0 - uFloor) * flow;
    float3 col = mix(uBase, tint, presence * uIntensity * 0.90);
    return half4(half3(col), 1.0);
}
"""
