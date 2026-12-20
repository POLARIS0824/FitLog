package com.example.fitlog.core.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import com.example.fitlog.core.ui.theme.FitLogColors
import com.example.fitlog.core.ui.theme.FitLogMotion
import com.example.fitlog.core.ui.theme.FitLogTokens
import kotlin.math.PI

private const val GlowCycleMillis = 20_000
private const val LightGlowIntensity = 0.70f
private const val DarkGlowIntensity = 0.68f
private const val LightGlowFloor = 0.12f
private const val DarkGlowFloor = 0.0f
private val TwoPi = (PI * 2.0).toFloat()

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
            drawBehind {
                drawRect(color = base)
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to lerp(base, high, strength * 0.80f),
                            0.45f to lerp(base, mid, strength * 0.70f),
                            1f to base,
                        ),
                        center = Offset(size.width * 0.72f, size.height * 0.32f),
                        radius = maxOf(size.width, size.height) * 0.78f,
                    ),
                )
            }
        } else {
            drawBehind {
                drawRect(color = base)
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0f to lerp(base, low, strength * 0.72f),
                            0.55f to lerp(base, mid, strength * 0.58f),
                            1f to lerp(base, high, strength * 0.48f),
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                )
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
    val phase = rememberGlowPhase(reducedMotion)
    val base = colors.aiGlowBase
    val low = colors.aiGlowLow
    val mid = colors.aiGlowMid
    val high = colors.aiGlowHigh
    val intensity = if (dark) DarkGlowIntensity else LightGlowIntensity
    val floor = if (dark) DarkGlowFloor else LightGlowFloor

    return drawBehind {
        val currentPhase = phase?.value ?: 0f
        shader.setFloatUniform("uPhase", currentPhase)
        shader.setFloatUniform("uSize", size.width, size.height)
        shader.setFloatUniform("uBase", base.red, base.green, base.blue)
        shader.setFloatUniform("uLow", low.red, low.green, low.blue)
        shader.setFloatUniform("uMid", mid.red, mid.green, mid.blue)
        shader.setFloatUniform("uHigh", high.red, high.green, high.blue)
        shader.setFloatUniform("uIntensity", intensity)
        shader.setFloatUniform("uFloor", floor)
        drawRect(brush = brush)
    }
}

@Composable
private fun rememberGlowPhase(reducedMotion: Boolean): State<Float>? {
    if (reducedMotion) {
        return null
    }
    val transition = rememberInfiniteTransition(label = "iridescentGlow")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = TwoPi,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = GlowCycleMillis,
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "iridescentGlowPhase",
    )
}

private const val IridescentGlowShaderSource = """
uniform float uPhase;
uniform float2 uSize;
uniform float3 uBase;
uniform float3 uLow;
uniform float3 uMid;
uniform float3 uHigh;
uniform float uIntensity;
uniform float uFloor;

half4 main(float2 fragCoord) {
    float ph = uPhase;
    float aspect = uSize.x / max(uSize.y, 1.0);
    float2 uv = fragCoord / uSize;
    float2 p = float2(uv.x * aspect, uv.y);
    float2 wp = p + 0.10 * float2(
        sin(p.y * 3.5 + ph + 0.7),
        cos(p.x * 1.6 - ph + 1.1)
    );
    float2 cLow = float2(
        aspect * (0.26 + 0.22 * sin(ph + 0.6) + 0.08 * sin(2.0 * ph + 2.0)),
        0.28 + 0.24 * cos(ph + 1.1) + 0.10 * sin(2.0 * ph + 0.3)
    );
    float2 cMid = float2(
        aspect * (0.58 + 0.24 * cos(ph + 0.2) + 0.09 * sin(2.0 * ph + 1.4)),
        0.42 + 0.26 * sin(ph + 2.4) + 0.10 * cos(2.0 * ph + 0.7)
    );
    float2 cHigh = float2(
        aspect * (0.82 + 0.20 * sin(ph + 2.8) + 0.08 * cos(2.0 * ph + 0.9)),
        0.62 + 0.25 * sin(ph + 0.8) + 0.08 * sin(2.0 * ph + 2.2)
    );
    float rLow = 0.72 + 0.12 * sin(ph + 0.4) + 0.06 * sin(2.0 * ph + 1.7);
    float rMid = 0.64 + 0.12 * cos(ph + 1.3) + 0.05 * sin(2.0 * ph + 0.5);
    float rHigh = 0.60 + 0.11 * sin(ph + 2.1) + 0.06 * cos(2.0 * ph + 1.0);
    float wLow = exp(-dot(wp - cLow, wp - cLow) / (rLow * rLow));
    float wMid = exp(-dot(wp - cMid, wp - cMid) / (rMid * rMid));
    float wHigh = exp(-dot(wp - cHigh, wp - cHigh) / (rHigh * rHigh));
    float sum = wLow + wMid + wHigh + 0.0001;
    float3 tint = (uLow * wLow + uMid * wMid + uHigh * wHigh) / sum;
    float presenceMask = 1.0 - exp(-sum * 1.05);
    float presence = uFloor + (1.0 - uFloor) * presenceMask;
    float3 col = mix(uBase, tint, presence * uIntensity * 0.92);
    return half4(half3(col), 1.0);
}
"""

private const val IridescentDarkGlowShaderSource = """
uniform float uPhase;
uniform float2 uSize;
uniform float3 uBase;
uniform float3 uLow;
uniform float3 uMid;
uniform float3 uHigh;
uniform float uIntensity;
uniform float uFloor;

half4 main(float2 fragCoord) {
    float ph = uPhase;
    float aspect = uSize.x / max(uSize.y, 1.0);
    float2 uv = fragCoord / uSize;
    float2 p = float2(uv.x * aspect, uv.y);
    float2 wp = p + float2(
        0.22 * sin(p.y * 3.1 + ph + 0.4) + 0.08 * sin(p.y * 5.7 - 2.0 * ph),
        0.18 * cos(p.x * 1.4 - ph + 0.7) + 0.06 * sin(p.x * 2.6 + 2.0 * ph)
    );
    float2 c = float2(
        aspect * (0.5 + 0.42 * sin(ph + 0.6) + 0.12 * sin(2.0 * ph + 1.9)),
        0.5 + 0.40 * cos(ph + 1.2) + 0.10 * sin(2.0 * ph + 0.4)
    );
    float rx = 1.85 + 0.25 * sin(ph + 0.3) + 0.12 * sin(2.0 * ph + 1.2);
    float ry = 1.35 + 0.20 * cos(ph + 1.0) + 0.10 * sin(2.0 * ph + 0.8);
    float2 d = (wp - c) * float2(1.0 / rx, 1.0 / ry);
    float g = exp(-dot(d, d) * 1.35);
    float3 tint = mix(uLow, uMid, smoothstep(0.10, 0.70, g));
    tint = mix(tint, uHigh, smoothstep(0.55, 0.98, g) * 0.40);
    float presence = uFloor + (1.0 - uFloor) * smoothstep(0.03, 0.92, g);
    float3 col = mix(uBase, tint, presence * uIntensity * 0.95);
    return half4(half3(col), 1.0);
}
"""
