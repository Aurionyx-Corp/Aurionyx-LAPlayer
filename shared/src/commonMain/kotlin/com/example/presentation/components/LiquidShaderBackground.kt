package com.example.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.example.domain.model.AppTheme
import com.example.domain.performance.DevicePerformanceTier
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.platform.PlatformLiquidShaderBackground
import kotlin.math.cos
import kotlin.math.sin

/**
 * Premium Liquid Glass Dynamic Background:
 * Delegates to AGSL RuntimeShader on Android 13+, and uses the procedural Compose Canvas
 * fluid shader across Android < 13 and Windows Desktop.
 */
@Composable
fun LiquidShaderBackground(
    theme: AppTheme,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    intensityMultiplier: Float = 1.0f
) {
    PlatformLiquidShaderBackground(
        theme = theme,
        isPlaying = isPlaying,
        intensityMultiplier = intensityMultiplier,
        modifier = modifier
    )
}

internal data class LiquidThemePalette(
    val baseColor: Color,
    val primaryColor: Color,
    val secondaryColor: Color,
    val accentColor: Color,
    val sheenColor: Color,
    val intensity: Float
)

internal fun liquidPaletteForTheme(theme: AppTheme, agslScale: Boolean = false): LiquidThemePalette =
    when (theme) {
        AppTheme.WATER_ON_SAND -> LiquidThemePalette(
            baseColor = Color(0xFFE8D5B7),
            primaryColor = Color(0xFF5BA8A0),
            secondaryColor = Color(0xFF7FC4BC),
            accentColor = Color(0xFF8FD5CE),
            sheenColor = Color(0xFFFAF6F0),
            intensity = if (agslScale) 0.50f else 0.45f
        )
        AppTheme.DEEP_OCEAN -> LiquidThemePalette(
            // Ocean Glass: deep-water base, turquoise caustics, and restrained bioluminescent highlights.
            baseColor = Color(0xFF061B2B),
            primaryColor = Color(0xFF0B5876),
            secondaryColor = Color(0xFF1596AE),
            accentColor = Color(0xFF55D5D9),
            sheenColor = Color(0xFFB8F3F0),
            intensity = if (agslScale) 0.42f else 0.38f
        )
        AppTheme.COFFEE_CREAM -> LiquidThemePalette(
            baseColor = Color(0xFFF5EFE6),
            primaryColor = Color(0xFF6F4E37),
            secondaryColor = Color(0xFFC8A97E),
            accentColor = Color(0xFF8B5A2B),
            sheenColor = Color(0xFFEDE0D4),
            intensity = if (agslScale) 0.45f else 0.40f
        )
        AppTheme.WINE_ROSE -> LiquidThemePalette(
            baseColor = Color(0xFFF7EEF0),
            primaryColor = Color(0xFF722F37),
            secondaryColor = Color(0xFFD4A5A5),
            accentColor = Color(0xFF9E4750),
            sheenColor = Color(0xFFFAEAED),
            intensity = if (agslScale) 0.45f else 0.40f
        )
        AppTheme.MINT_WATER -> LiquidThemePalette(
            baseColor = Color(0xFFF0F7F4),
            primaryColor = Color(0xFF5FB49C),
            secondaryColor = Color(0xFFA3D9C5),
            accentColor = Color(0xFF70C1B3),
            sheenColor = Color(0xFFE2F3EE),
            intensity = if (agslScale) 0.45f else 0.40f
        )
        AppTheme.SUNSET_LIQUID -> LiquidThemePalette(
            baseColor = Color(0xFFFBF0E5),
            primaryColor = Color(0xFFC97B63),
            secondaryColor = Color(0xFFE8A87C),
            accentColor = Color(0xFFD9826C),
            sheenColor = Color(0xFFFDE8DB),
            intensity = if (agslScale) 0.45f else 0.40f
        )
        AppTheme.COSMIC_FLUID -> LiquidThemePalette(
            baseColor = Color(0xFF14101F),
            primaryColor = Color(0xFF3D2C5C),
            secondaryColor = Color(0xFF7B5EA7),
            accentColor = Color(0xFF9370DB),
            sheenColor = Color(0xFFD8BFD8),
            intensity = if (agslScale) 0.55f else 0.50f
        )
        AppTheme.AQUA_GLASS -> LiquidThemePalette(
            baseColor = Color(0xFF0A1018),
            primaryColor = Color(0xFF4A8C9C),
            secondaryColor = Color(0xFF6B6596),
            accentColor = Color(0xFF569AA8),
            sheenColor = Color(0xFF8AB5C2),
            intensity = if (agslScale) 0.42f else 0.40f
        )
        AppTheme.AMBER_GLOW -> LiquidThemePalette(
            baseColor = Color(0xFF140D07),
            primaryColor = Color(0xFFAD743B),
            secondaryColor = Color(0xFFB8964B),
            accentColor = Color(0xFF9E5734),
            sheenColor = Color(0xFFD4B98A),
            intensity = if (agslScale) 0.42f else 0.40f
        )
        AppTheme.VIOLET_DREAM -> LiquidThemePalette(
            baseColor = Color(0xFF100B18),
            primaryColor = Color(0xFF8470AB),
            secondaryColor = Color(0xFFA65B76),
            accentColor = Color(0xFF725F9E),
            sheenColor = Color(0xFFB9A8CC),
            intensity = if (agslScale) 0.42f else 0.40f
        )
        AppTheme.OBSIDIAN -> LiquidThemePalette(
            baseColor = Color(0xFF07080A),
            primaryColor = Color(0xFF39424E),
            secondaryColor = Color(0xFF4A7B88),
            accentColor = Color(0xFF232A34),
            sheenColor = Color(0xFF647080),
            intensity = if (agslScale) 0.36f else 0.34f
        )
        AppTheme.ROSE_QUARTZ -> LiquidThemePalette(
            baseColor = Color(0xFF140B0F),
            primaryColor = Color(0xFFAB6375),
            secondaryColor = Color(0xFFC48F9B),
            accentColor = Color(0xFF9E5063),
            sheenColor = Color(0xFFD4ACB6),
            intensity = if (agslScale) 0.40f else 0.38f
        )
        AppTheme.NEON_PULSE -> LiquidThemePalette(
            baseColor = Color(0xFF0C0914),
            primaryColor = Color(0xFF4D9488),
            secondaryColor = Color(0xFFA35476),
            accentColor = Color(0xFF735699),
            sheenColor = Color(0xFFB8C4CC),
            intensity = if (agslScale) 0.42f else 0.40f
        )
        AppTheme.FOREST_NIGHT -> LiquidThemePalette(
            baseColor = Color(0xFF08120C),
            primaryColor = Color(0xFF41856A),
            secondaryColor = Color(0xFF337059),
            accentColor = Color(0xFF5A9C7F),
            sheenColor = Color(0xFF9AC2B0),
            intensity = if (agslScale) 0.42f else 0.40f
        )
        AppTheme.SUNSET_GLOW -> LiquidThemePalette(
            baseColor = Color(0xFF150C0E),
            primaryColor = Color(0xFFB0664D),
            secondaryColor = Color(0xFFBA844E),
            accentColor = Color(0xFFA3526A),
            sheenColor = Color(0xFFD6B4A8),
            intensity = if (agslScale) 0.42f else 0.40f
        )
        AppTheme.ARCTIC_ICE -> LiquidThemePalette(
            baseColor = Color(0xFF091018),
            primaryColor = Color(0xFF588DA6),
            secondaryColor = Color(0xFF757EAD),
            accentColor = Color(0xFF447896),
            sheenColor = Color(0xFFB4CEDC),
            intensity = if (agslScale) 0.42f else 0.40f
        )
        AppTheme.ROYAL_GOLD -> LiquidThemePalette(
            baseColor = Color(0xFF131009),
            primaryColor = Color(0xFFB38E42),
            secondaryColor = Color(0xFFA3894B),
            accentColor = Color(0xFFAA7438),
            sheenColor = Color(0xFFD6CCA8),
            intensity = if (agslScale) 0.42f else 0.40f
        )
        AppTheme.CULTURAL_RUSSIA -> LiquidThemePalette(
            baseColor = Color(0xFF0C1522),
            primaryColor = Color(0xFF3E6491),
            secondaryColor = Color(0xFF6B8FB8),
            accentColor = Color(0xFF8AA8CC),
            sheenColor = Color(0xFFDDE7F2),
            intensity = if (agslScale) 0.44f else 0.42f
        )
        AppTheme.CULTURAL_BELARUS -> LiquidThemePalette(
            baseColor = Color(0xFFF1EDE4),
            primaryColor = Color(0xFF9E4848),
            secondaryColor = Color(0xFFC98A82),
            accentColor = Color(0xFFB3635D),
            sheenColor = Color(0xFFFAF7F1),
            intensity = if (agslScale) 0.40f else 0.38f
        )
        AppTheme.CULTURAL_UKRAINE -> LiquidThemePalette(
            baseColor = Color(0xFF0B1624),
            primaryColor = Color(0xFF3A6791),
            secondaryColor = Color(0xFFB59648),
            accentColor = Color(0xFF5482AB),
            sheenColor = Color(0xFFE6DFCC),
            intensity = if (agslScale) 0.44f else 0.42f
        )
        AppTheme.CULTURAL_ENGLAND -> LiquidThemePalette(
            baseColor = Color(0xFF0C141F),
            primaryColor = Color(0xFF20354F),
            secondaryColor = Color(0xFFAD914E),
            accentColor = Color(0xFF47607D),
            sheenColor = Color(0xFFD8CEB4),
            intensity = if (agslScale) 0.40f else 0.38f
        )
        AppTheme.CULTURAL_POLAND -> LiquidThemePalette(
            baseColor = Color(0xFF16110D),
            primaryColor = Color(0xFFA87638),
            secondaryColor = Color(0xFF94424E),
            accentColor = Color(0xFFC2995E),
            sheenColor = Color(0xFFE0CCB4),
            intensity = if (agslScale) 0.42f else 0.40f
        )
        AppTheme.CULTURAL_KAZAKHSTAN -> LiquidThemePalette(
            baseColor = Color(0xFF0A1717),
            primaryColor = Color(0xFF33756E),
            secondaryColor = Color(0xFFAC8C42),
            accentColor = Color(0xFF4E948C),
            sheenColor = Color(0xFFD4E3DF),
            intensity = if (agslScale) 0.44f else 0.42f
        )
        AppTheme.CULTURAL_BULGARIA -> LiquidThemePalette(
            baseColor = Color(0xFF160E14),
            primaryColor = Color(0xFF965470),
            secondaryColor = Color(0xFF447D64),
            accentColor = Color(0xFFB3748E),
            sheenColor = Color(0xFFE3D8DE),
            intensity = if (agslScale) 0.42f else 0.40f
        )
        AppTheme.CULTURAL_CHINA -> LiquidThemePalette(
            baseColor = Color(0xFF160B0C),
            primaryColor = Color(0xFF8C3636),
            secondaryColor = Color(0xFFB58A42),
            accentColor = Color(0xFFAC504A),
            sheenColor = Color(0xFFE0CBA6),
            intensity = if (agslScale) 0.44f else 0.42f
        )
        else -> LiquidThemePalette(
            baseColor = Color(0xFF0A1018),
            primaryColor = Color(0xFF4A8C9C),
            secondaryColor = Color(0xFF6B6596),
            accentColor = Color(0xFF569AA8),
            sheenColor = Color(0xFF8AB5C2),
            intensity = if (agslScale) 0.42f else 0.40f
        )
    }

/**
 * Procedural Compose Canvas Liquid Shader:
 * Renders multiple floating fluid poles, undulating wave paths, and specular light.
 */
@Composable
internal fun CanvasLiquidFallback(
    theme: AppTheme,
    isPlaying: Boolean,
    intensityMultiplier: Float,
    modifier: Modifier = Modifier
) {
    val perfProfile = LocalPerformanceProfile.current
    val targetSpeed = if (isPlaying) 1.15f else if (perfProfile.tier == DevicePerformanceTier.HIGH) 0.25f else 0f
    val speed by animateFloatAsState(
        targetValue = targetSpeed,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "canvas_speed"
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
                    animTimeState.floatValue = (animTimeState.floatValue + dt * 2.0f * sp) % 62.83185f
                }
            }
            if (settled) break
        }
    }

    val palette = remember(theme) { liquidPaletteForTheme(theme, agslScale = false) }
    val (baseColor, primaryColor, secondaryColor, accentColor, sheenColor, baseIntensity) = palette

    val alphaMultiplier = baseIntensity * intensityMultiplier
    val reusableWavePath = remember { Path() }
    val isLiteTier = perfProfile.tier == DevicePerformanceTier.LITE

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val minDim = minOf(w, h)
        val t = animTimeState.floatValue

        drawRect(color = baseColor)

        val orb1Center = Offset(
            x = w * (0.32f + 0.22f * sin(t * 0.45f)),
            y = h * (0.28f + 0.18f * cos(t * 0.35f))
        )
        val orb1Radius = (minDim * 0.70f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primaryColor.copy(alpha = 0.45f * alphaMultiplier),
                    primaryColor.copy(alpha = 0.18f * alphaMultiplier),
                    Color.Transparent
                ),
                center = orb1Center,
                radius = orb1Radius
            ),
            center = orb1Center,
            radius = orb1Radius
        )

        val orb2Center = Offset(
            x = w * (0.68f + 0.20f * cos(t * 0.40f)),
            y = h * (0.72f + 0.16f * sin(t * 0.50f))
        )
        val orb2Radius = (minDim * 0.75f).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryColor.copy(alpha = 0.40f * alphaMultiplier),
                    secondaryColor.copy(alpha = 0.15f * alphaMultiplier),
                    Color.Transparent
                ),
                center = orb2Center,
                radius = orb2Radius
            ),
            center = orb2Center,
            radius = orb2Radius
        )

        if (!isLiteTier) {
            val orb3Center = Offset(
                x = w * (0.50f + 0.24f * sin(t * 0.55f)),
                y = h * (0.48f + 0.20f * cos(t * 0.60f))
            )
            val orb3Radius = (minDim * 0.55f).coerceAtLeast(1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.30f * alphaMultiplier),
                        Color.Transparent
                    ),
                    center = orb3Center,
                    radius = orb3Radius
                ),
                center = orb3Center,
                radius = orb3Radius
            )
        }

        drawLiquidWave(
            path = reusableWavePath,
            w = w,
            h = h,
            time = t,
            baseY = h * 0.42f,
            amplitude = 40f,
            frequency = 0.004f,
            color = primaryColor.copy(alpha = 0.18f * alphaMultiplier),
            stepPx = if (isLiteTier) 36f else 20f
        )

        if (!isLiteTier) {
            drawLiquidWave(
                path = reusableWavePath,
                w = w,
                h = h,
                time = t + 2.0f,
                baseY = h * 0.62f,
                amplitude = 35f,
                frequency = 0.005f,
                color = secondaryColor.copy(alpha = 0.15f * alphaMultiplier),
                stepPx = 20f
            )
        }

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    sheenColor.copy(alpha = 0.10f * alphaMultiplier),
                    Color.Transparent
                ),
                startY = 0f,
                endY = h * 0.35f
            )
        )
    }
}

private fun DrawScope.drawLiquidWave(
    path: Path,
    w: Float,
    h: Float,
    time: Float,
    baseY: Float,
    amplitude: Float,
    frequency: Float,
    color: Color,
    stepPx: Float = 20f
) {
    path.reset()
    path.moveTo(0f, baseY)
    var x = 0f
    while (x <= w + stepPx) {
        val y = baseY + amplitude * sin(x * frequency + time) + (amplitude * 0.5f) * cos(x * frequency * 1.5f + time * 0.8f)
        path.lineTo(x, y)
        x += stepPx
    }
    path.lineTo(w, h)
    path.lineTo(0f, h)
    path.close()

    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(
                color,
                color.copy(alpha = 0.03f),
                Color.Transparent
            ),
            startY = baseY - amplitude,
            endY = baseY + amplitude * 3f
        )
    )
}
