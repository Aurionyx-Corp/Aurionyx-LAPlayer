package com.example.presentation.components

import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ShaderBrush
import com.example.domain.model.AppTheme
import com.example.domain.performance.DevicePerformanceTier
import com.example.domain.performance.LocalPerformanceProfile

private const val TAG = "AgslLiquidShader"

private const val LIQUID_AGSL_SRC = """
    uniform float2 u_resolution;
    uniform float u_time;
    uniform float4 u_color_base;
    uniform float4 u_color_primary;
    uniform float4 u_color_secondary;
    uniform float4 u_color_accent;
    uniform float4 u_color_sheen;
    uniform float u_intensity;
    uniform float u_speed;

    half4 main(float2 fragCoord) {
        float minDim = min(u_resolution.x, u_resolution.y);
        float2 p = (fragCoord * 2.0 - u_resolution) / minDim;

        float t = u_time * u_speed;

        float2 q = p;
        q.x += 0.38 * sin(1.8 * p.y + t * 0.75 + 0.6);
        q.y += 0.38 * cos(1.6 * p.x + t * 0.65 + 1.2);

        float2 r = q;
        r.x += 0.28 * sin(2.3 * q.y + t * 1.10 + 2.0);
        r.y += 0.28 * cos(2.1 * q.x + t * 0.95 + 3.2);

        float wave1 = sin(r.x * 2.4 + r.y * 1.7 + t * 1.15);
        float wave2 = cos(length(r) * 2.1 - t * 0.85);
        float wave3 = sin((r.x - r.y) * 1.9 + t * 0.90);

        float fluid = 0.5 + 0.25 * wave1 + 0.15 * wave2 + 0.10 * wave3;

        float edge = abs(wave1 - wave2);
        float caustic = pow(clamp(1.0 - edge * 2.2, 0.0, 1.0), 3.0) * 0.35;

        float2 orb1 = float2(sin(t * 0.45) * 0.55, cos(t * 0.35) * 0.70);
        float2 orb2 = float2(cos(t * 0.55) * 0.65, sin(t * 0.60) * 0.55);
        float d1 = length(p - orb1);
        float d2 = length(p - orb2);
        float orbGlow = 0.18 / (d1 * d1 + 0.25) + 0.16 / (d2 * d2 + 0.25);

        float blendField = clamp(fluid * 0.65 + orbGlow * 0.35, 0.0, 1.0) * u_intensity;

        float3 baseCol = u_color_base.rgb;
        float3 primaryCol = u_color_primary.rgb;
        float3 secondaryCol = u_color_secondary.rgb;
        float3 accentCol = u_color_accent.rgb;
        float3 sheenCol = u_color_sheen.rgb;

        float3 col = mix(baseCol, primaryCol, clamp(blendField * 1.3, 0.0, 1.0));
        col = mix(col, secondaryCol, clamp((blendField - 0.30) * 1.6, 0.0, 1.0));
        col = mix(col, accentCol, clamp((wave2 * 0.5 + 0.5) * 0.35 * u_intensity, 0.0, 0.5));

        col += sheenCol * (caustic * u_intensity * 1.4);

        return half4(half3(col), 1.0);
    }
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
internal fun AgslLiquidShader(
    theme: AppTheme,
    isPlaying: Boolean,
    intensityMultiplier: Float,
    modifier: Modifier = Modifier
) {
    var shaderInitError by remember { mutableStateOf(false) }

    val runtimeShader = remember {
        try {
            RuntimeShader(LIQUID_AGSL_SRC)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to compile AGSL shader: ${e.message}", e)
            shaderInitError = true
            null
        }
    }

    if (shaderInitError || runtimeShader == null) {
        CanvasLiquidFallback(
            theme = theme,
            isPlaying = isPlaying,
            intensityMultiplier = intensityMultiplier,
            modifier = modifier
        )
        return
    }

    val perfProfile = LocalPerformanceProfile.current
    val targetSpeed = if (isPlaying) 1.15f else if (perfProfile.tier == DevicePerformanceTier.HIGH) 0.25f else 0f
    val speed by animateFloatAsState(
        targetValue = targetSpeed,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "agsl_speed"
    )
    val currentSpeed by rememberUpdatedState(speed)
    val frameIntervalNanos by rememberUpdatedState(perfProfile.shaderFrameIntervalNanos)

    val animTimeState = remember { mutableFloatStateOf(1.2f) }
    LaunchedEffect(isPlaying, perfProfile.tier) {
        var lastTickNanos = 0L
        while (true) {
            var settled = false
            withFrameNanos { frameNanos ->
                if (lastTickNanos == 0L) {
                    lastTickNanos = frameNanos
                    return@withFrameNanos
                }
                val elapsed = frameNanos - lastTickNanos
                if (elapsed < frameIntervalNanos) return@withFrameNanos
                val dt = (elapsed.coerceIn(0L, 120_000_000L)) / 1_000_000_000f
                lastTickNanos = frameNanos
                val sp = currentSpeed
                if (sp <= 0.01f && !isPlaying) {
                    settled = true
                } else {
                    animTimeState.floatValue = (animTimeState.floatValue + dt * 1.75f * sp) % 62.83185f
                }
            }
            if (settled) break
        }
    }

    val shaderBrush = remember(runtimeShader) {
        object : ShaderBrush() {
            override fun createShader(size: Size): Shader {
                runtimeShader.setFloatUniform("u_resolution", size.width, size.height)
                return runtimeShader
            }
        }
    }

    val palette = remember(theme) { liquidPaletteForTheme(theme, agslScale = true) }
    val (baseColor, primaryColor, secondaryColor, accentColor, sheenColor, baseIntensity) = palette
    val effectiveIntensity = baseIntensity * intensityMultiplier

    Canvas(modifier = modifier.fillMaxSize()) {
        try {
            runtimeShader.setFloatUniform("u_resolution", size.width, size.height)
            runtimeShader.setFloatUniform("u_time", animTimeState.floatValue)
            runtimeShader.setFloatUniform("u_speed", 1.0f)
            runtimeShader.setFloatUniform("u_intensity", effectiveIntensity)

            runtimeShader.setFloatUniform("u_color_base", baseColor.red, baseColor.green, baseColor.blue, 1.0f)
            runtimeShader.setFloatUniform("u_color_primary", primaryColor.red, primaryColor.green, primaryColor.blue, 1.0f)
            runtimeShader.setFloatUniform("u_color_secondary", secondaryColor.red, secondaryColor.green, secondaryColor.blue, 1.0f)
            runtimeShader.setFloatUniform("u_color_accent", accentColor.red, accentColor.green, accentColor.blue, 1.0f)
            runtimeShader.setFloatUniform("u_color_sheen", sheenColor.red, sheenColor.green, sheenColor.blue, 1.0f)

            drawRect(brush = shaderBrush)
        } catch (e: Exception) {
            Log.e(TAG, "Shader draw execution error: ${e.message}")
        }
    }
}
