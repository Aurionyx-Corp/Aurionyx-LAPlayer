package com.example.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.domain.model.VisualizerMode
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.theme.LocalLiquidColors
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private const val MAX_VISUALIZER_BANDS = 32

@Composable
fun LiquidVisualizerView(
    amplitudes: List<Float>,
    isPlaying: Boolean,
    mode: VisualizerMode,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val perfProfile = LocalPerformanceProfile.current
    val effectiveBands = perfProfile.visualizerBandCount.coerceIn(12, MAX_VISUALIZER_BANDS)

    val dampedBands = remember { FloatArray(MAX_VISUALIZER_BANDS) { 0.06f } }
    val bandVelocities = remember { FloatArray(MAX_VISUALIZER_BANDS) { 0f } }
    val targetBands = remember { FloatArray(MAX_VISUALIZER_BANDS) { 0.06f } }
    var drawTick by remember { mutableIntStateOf(0) }
    var phase by remember { mutableFloatStateOf(0f) }
    var phaseSpeed by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(amplitudes, isPlaying, effectiveBands) {
        for (i in 0 until MAX_VISUALIZER_BANDS) {
            targetBands[i] = if (isPlaying && amplitudes.isNotEmpty()) {
                val mappedIdx = ((i.toFloat() / MAX_VISUALIZER_BANDS) * amplitudes.size)
                    .toInt()
                    .coerceIn(0, amplitudes.size - 1)
                amplitudes[mappedIdx].coerceIn(0.06f, 1.0f)
            } else {
                0.06f
            }
        }
    }

    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestIntervalNanos by rememberUpdatedState(perfProfile.shaderFrameIntervalNanos)

    LaunchedEffect(isPlaying) {
        var lastTickNanos = 0L
        while (isActive) {
            var settled = false
            withFrameNanos { frameNanos ->
                if (lastTickNanos == 0L) {
                    lastTickNanos = frameNanos
                    return@withFrameNanos
                }
                val elapsed = frameNanos - lastTickNanos
                if (elapsed < latestIntervalNanos) return@withFrameNanos
                val dt = (elapsed / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastTickNanos = frameNanos

                val playing = latestIsPlaying
                val targetRate = if (playing) 2.6f else 0f
                phaseSpeed += (targetRate - phaseSpeed) * (dt * 4.5f).coerceIn(0f, 1f)
                phase = (phase + phaseSpeed * dt) % (2f * PI.toFloat())

                val stiffness = 120f
                val damping = 16f
                var maxMotion = abs(phaseSpeed)
                for (i in 0 until MAX_VISUALIZER_BANDS) {
                    val disp = targetBands[i] - dampedBands[i]
                    val accel = disp * stiffness - bandVelocities[i] * damping
                    bandVelocities[i] += accel * dt
                    dampedBands[i] = (dampedBands[i] + bandVelocities[i] * dt).coerceIn(0.05f, 1.0f)
                    val motion = abs(disp) + abs(bandVelocities[i]) * 0.1f
                    if (motion > maxMotion) maxMotion = motion
                }

                drawTick = drawTick + 1
                if (!playing && maxMotion < 0.008f) {
                    for (i in 0 until MAX_VISUALIZER_BANDS) {
                        dampedBands[i] = 0.06f
                        bandVelocities[i] = 0f
                    }
                    phaseSpeed = 0f
                    settled = true
                }
            }
            if (settled) break
        }
    }

    val wavePath = remember { Path() }
    val fillPath = remember { Path() }
    val waveFillBrush = remember(colors.accentCyan, colors.accentViolet) {
        Brush.verticalGradient(
            colors = listOf(
                colors.accentCyan.copy(alpha = 0.38f),
                colors.accentViolet.copy(alpha = 0.16f),
                Color.Transparent
            )
        )
    }
    val waveStrokeBrush = remember(colors.accentCyan, colors.accentViolet, colors.accentPink) {
        Brush.horizontalGradient(
            listOf(colors.accentCyan, colors.accentViolet, colors.accentPink)
        )
    }
    val barGradientColors = remember(colors.accentPink, colors.accentViolet, colors.accentCyan) {
        listOf(colors.accentPink, colors.accentViolet, colors.accentCyan)
    }
    val barHighlightBrush = remember(colors.accentCyan, colors.accentViolet, colors.accentPink) {
        Brush.verticalGradient(colors = barGradientColors)
    }
    val auraInnerColors = remember(colors.accentCyan) {
        listOf(colors.accentCyan.copy(alpha = 0.25f), Color.Transparent)
    }
    val raySolidColor = remember(colors.accentCyan, colors.accentViolet) {
        colors.accentCyan.copy(alpha = 0.85f)
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        @Suppress("UNUSED_VARIABLE")
        val frameGuard = drawTick
        val width = size.width
        val height = size.height
        if (width <= 0 || height <= 0) return@Canvas

        when (mode) {
            VisualizerMode.LIQUID_WAVE -> {
                wavePath.reset()
                fillPath.reset()
                val points = effectiveBands
                val step = width / (points - 1).coerceAtLeast(1)

                fillPath.moveTo(0f, height)
                var prevX = 0f
                var prevY = 0f

                for (i in 0 until points) {
                    val x = i * step
                    val bandIdx = ((i.toFloat() / points) * MAX_VISUALIZER_BANDS)
                        .toInt()
                        .coerceIn(0, MAX_VISUALIZER_BANDS - 1)
                    val amp = dampedBands[bandIdx]
                    val waveOffset = sin(phase + (i * 0.35f)) * (height * 0.14f * amp)
                    val y = (height * 0.56f) - (height * 0.42f * amp) + waveOffset

                    if (i == 0) {
                        wavePath.moveTo(x, y)
                        fillPath.lineTo(x, y)
                    } else {
                        val midX = (prevX + x) * 0.5f
                        val midY = (prevY + y) * 0.5f
                        wavePath.quadraticTo(prevX, prevY, midX, midY)
                        fillPath.quadraticTo(prevX, prevY, midX, midY)
                    }
                    prevX = x
                    prevY = y
                }
                wavePath.lineTo(prevX, prevY)
                fillPath.lineTo(prevX, prevY)
                fillPath.lineTo(width, height)
                fillPath.close()

                drawPath(path = fillPath, brush = waveFillBrush)
                drawPath(path = wavePath, brush = waveStrokeBrush, style = Stroke(width = 3.5f))
            }

            VisualizerMode.NEON_BARS -> {
                val barCount = amplitudes.size.coerceIn(12, effectiveBands)
                val spacing = 4.5f
                val totalSpacing = spacing * (barCount - 1)
                val barWidth = ((width - totalSpacing) / barCount).coerceAtLeast(2.5f)

                for (i in 0 until barCount) {
                    val bandIdx = ((i.toFloat() / barCount) * MAX_VISUALIZER_BANDS)
                        .toInt()
                        .coerceIn(0, MAX_VISUALIZER_BANDS - 1)
                    val amp = dampedBands[bandIdx].coerceIn(0.05f, 1.0f)
                    val barHeight = (height * 0.86f * amp).coerceAtLeast(4f)
                    val left = i * (barWidth + spacing)
                    val top = height - barHeight

                    drawRoundRect(
                        brush = barHighlightBrush,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )

                    val capHeight = 3.5f
                    val capTop = (top - 5f).coerceAtLeast(0f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.88f),
                        topLeft = Offset(left, capTop),
                        size = Size(barWidth, capHeight),
                        cornerRadius = CornerRadius(capHeight / 2f, capHeight / 2f)
                    )
                }
            }

            VisualizerMode.RADIAL_AURA -> {
                val centerX = width / 2f
                val centerY = height / 2f
                val baseRadius = (minOf(width, height) * 0.28f)
                val rayCount = effectiveBands.coerceIn(14, 28)

                for (i in 0 until rayCount) {
                    val angle = (i.toFloat() / rayCount) * 2f * PI.toFloat() + phase
                    val ampIdx = (i.toFloat() / rayCount * MAX_VISUALIZER_BANDS)
                        .toInt()
                        .coerceIn(0, MAX_VISUALIZER_BANDS - 1)
                    val amp = dampedBands[ampIdx]

                    val rayLength = baseRadius * 0.65f * amp
                    val startX = centerX + cos(angle) * baseRadius
                    val startY = centerY + sin(angle) * baseRadius
                    val endX = centerX + cos(angle) * (baseRadius + rayLength)
                    val endY = centerY + sin(angle) * (baseRadius + rayLength)

                    drawLine(
                        color = raySolidColor,
                        start = Offset(startX, startY),
                        end = Offset(endX, endY),
                        strokeWidth = 4f
                    )
                }

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = auraInnerColors,
                        center = Offset(centerX, centerY),
                        radius = baseRadius.coerceAtLeast(4f)
                    ),
                    radius = baseRadius,
                    center = Offset(centerX, centerY)
                )
            }
        }
    }
}
