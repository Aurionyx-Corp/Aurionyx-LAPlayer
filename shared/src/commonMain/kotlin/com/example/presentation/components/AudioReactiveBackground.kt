package com.example.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.domain.engine.VisualizerState
import com.example.domain.model.AppTheme
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.theme.LocalLiquidColors
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.cos
import kotlin.math.sin

/**
 * Audio-Reactive Background Layer:
 * - Option A: Smooth liquid waveform lines oscillating with real-time audio PCM.
 * - Option B: Radial beat pulse & glow effect expanding on bass spikes.
 * - Option C: Glass-sheen frequency spectrum bars rising with FFT frequency bands.
 */
@Composable
fun AudioReactiveBackground(
    visualizerStateFlow: StateFlow<VisualizerState>,
    isPlaying: Boolean,
    theme: AppTheme,
    modifier: Modifier = Modifier,
    enableWaveform: Boolean = true,
    enableBeatPulse: Boolean = true,
    enableSpectrum: Boolean = true
) {
    if (!isPlaying) return
    val visualizerState by visualizerStateFlow.collectAsState()
    AudioReactiveBackground(
        visualizerState = visualizerState,
        isPlaying = isPlaying,
        theme = theme,
        modifier = modifier,
        enableWaveform = enableWaveform,
        enableBeatPulse = enableBeatPulse,
        enableSpectrum = enableSpectrum
    )
}

@Composable
fun AudioReactiveBackground(
    visualizerState: VisualizerState,
    isPlaying: Boolean,
    theme: AppTheme,
    modifier: Modifier = Modifier,
    enableWaveform: Boolean = true,
    enableBeatPulse: Boolean = true,
    enableSpectrum: Boolean = true
) {
    val colors = LocalLiquidColors.current
    val perfProfile = LocalPerformanceProfile.current

    val animatedPulse by animateFloatAsState(
        targetValue = if (isPlaying) visualizerState.beatPulse else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "beat_pulse_spring"
    )

    val ambientPhaseState = remember { mutableFloatStateOf(0f) }
    val frameIntervalNanos by rememberUpdatedState(perfProfile.shaderFrameIntervalNanos)
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastTickNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastTickNanos == 0L) {
                    lastTickNanos = frameNanos
                    return@withFrameNanos
                }
                val elapsed = frameNanos - lastTickNanos
                if (elapsed < frameIntervalNanos) return@withFrameNanos
                val dt = (elapsed.coerceIn(0L, 120_000_000L)) / 1_000_000_000f
                lastTickNanos = frameNanos
                ambientPhaseState.floatValue = (ambientPhaseState.floatValue + dt * (6.283185f / 8f)) % 6.283185f
            }
        }
    }

    val wavePath1 = remember { Path() }
    val wavePath2 = remember { Path() }
    val waveBrush1 = remember(colors.accentCyan, colors.accentViolet) {
        Brush.horizontalGradient(
            colors = listOf(
                colors.accentCyan.copy(alpha = 0.1f),
                colors.accentCyan.copy(alpha = 0.65f),
                colors.accentViolet.copy(alpha = 0.8f),
                colors.accentCyan.copy(alpha = 0.65f),
                colors.accentCyan.copy(alpha = 0.1f)
            )
        )
    }
    val waveBrush2 = remember(colors.accentPink, colors.accentViolet) {
        Brush.horizontalGradient(
            colors = listOf(
                colors.accentPink.copy(alpha = 0.1f),
                colors.accentPink.copy(alpha = 0.55f),
                colors.accentViolet.copy(alpha = 0.6f),
                colors.accentPink.copy(alpha = 0.55f),
                colors.accentPink.copy(alpha = 0.1f)
            )
        )
    }
    val spectrumBarBrush = remember(colors.accentCyan, colors.accentViolet) {
        Brush.verticalGradient(
            colors = listOf(
                colors.accentCyan.copy(alpha = 0.78f),
                colors.accentViolet.copy(alpha = 0.25f)
            )
        )
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val width = size.width
        val height = size.height
        if (width <= 0 || height <= 0) return@Canvas
        val phase = ambientPhaseState.floatValue

        if (enableBeatPulse && animatedPulse > 0.02f) {
            drawBeatGlow(
                center = Offset(width * 0.5f, height * 0.45f),
                radius = (width * 0.65f) * (0.75f + animatedPulse * 0.55f),
                pulse = animatedPulse,
                primaryColor = colors.accentCyan,
                secondaryColor = colors.accentViolet
            )
        }

        if (enableWaveform && isPlaying) {
            drawLiquidWaveforms(
                path1 = wavePath1,
                path2 = wavePath2,
                brush1 = waveBrush1,
                brush2 = waveBrush2,
                waveform = visualizerState.waveform,
                width = width,
                height = height,
                pulse = animatedPulse,
                phase = phase
            )
        }

        if (enableSpectrum && isPlaying) {
            drawFloatingSpectrum(
                bands = visualizerState.fftBands,
                maxDisplayBands = perfProfile.visualizerBandCount.coerceIn(12, 24),
                barBrush = spectrumBarBrush,
                width = width,
                height = height,
                pulse = animatedPulse
            )
        }
    }
}

private fun DrawScope.drawBeatGlow(
    center: Offset,
    radius: Float,
    pulse: Float,
    primaryColor: Color,
    secondaryColor: Color
) {
    val alpha = (pulse * 0.38f).coerceIn(0f, 0.45f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                primaryColor.copy(alpha = alpha),
                secondaryColor.copy(alpha = alpha * 0.5f),
                Color.Transparent
            ),
            center = center,
            radius = radius
        ),
        radius = radius,
        center = center
    )
}

private fun DrawScope.drawLiquidWaveforms(
    path1: Path,
    path2: Path,
    brush1: Brush,
    brush2: Brush,
    waveform: FloatArray,
    width: Float,
    height: Float,
    pulse: Float,
    phase: Float
) {
    val centerY = height * 0.52f
    val waveHeight = (height * 0.12f) * (0.8f + pulse * 0.7f)
    val pointsCount = waveform.size
    if (pointsCount < 2) return

    path1.reset()
    path2.reset()

    val stepX = width / (pointsCount - 1)

    for (i in 0 until pointsCount) {
        val x = i * stepX
        val rawAmp = waveform[i]
        val ambient = sin(phase + (i / pointsCount.toFloat()) * 3.14f) * 0.2f
        val y = centerY + (rawAmp + ambient) * waveHeight

        if (i == 0) {
            path1.moveTo(x, y)
        } else {
            val prevX = (i - 1) * stepX
            val prevAmp = waveform[i - 1]
            val prevAmbient = sin(phase + ((i - 1) / pointsCount.toFloat()) * 3.14f) * 0.2f
            val prevY = centerY + (prevAmp + prevAmbient) * waveHeight
            path1.quadraticTo(prevX, prevY, (prevX + x) * 0.5f, (prevY + y) * 0.5f)
        }
    }

    for (i in 0 until pointsCount) {
        val x = i * stepX
        val rawAmp = waveform[i]
        val ambient = cos(phase * 1.2f + (i / pointsCount.toFloat()) * 3.14f) * 0.18f
        val y = centerY - (rawAmp + ambient) * waveHeight * 0.85f

        if (i == 0) {
            path2.moveTo(x, y)
        } else {
            val prevX = (i - 1) * stepX
            val prevAmp = waveform[i - 1]
            val prevAmbient = cos(phase * 1.2f + ((i - 1) / pointsCount.toFloat()) * 3.14f) * 0.18f
            val prevY = centerY - (prevAmp + prevAmbient) * waveHeight * 0.85f
            path2.quadraticTo(prevX, prevY, (prevX + x) * 0.5f, (prevY + y) * 0.5f)
        }
    }

    drawPath(
        path = path1,
        brush = brush1,
        style = Stroke(
            width = 3.5f + pulse * 2.0f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    drawPath(
        path = path2,
        brush = brush2,
        style = Stroke(
            width = 2.5f + pulse * 1.5f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}

private fun DrawScope.drawFloatingSpectrum(
    bands: FloatArray,
    maxDisplayBands: Int,
    barBrush: Brush,
    width: Float,
    height: Float,
    pulse: Float
) {
    val count = bands.size.coerceAtMost(maxDisplayBands)
    if (count == 0) return

    val bottomY = height * 0.88f
    val maxBarHeight = height * 0.16f
    val availableWidth = width * 0.86f
    val startX = (width - availableWidth) / 2f
    val totalSpacing = availableWidth * 0.35f
    val barWidth = (availableWidth - totalSpacing) / count
    val spacing = totalSpacing / (count - 1).coerceAtLeast(1)

    for (i in 0 until count) {
        val srcIdx = ((i.toFloat() / count) * bands.size).toInt().coerceIn(0, bands.size - 1)
        val magnitude = bands[srcIdx].coerceIn(0.04f, 1.0f)
        val barHeight = (magnitude * maxBarHeight) * (0.85f + pulse * 0.3f)
        val x = startX + i * (barWidth + spacing)
        val topY = bottomY - barHeight

        drawRoundRect(
            brush = barBrush,
            topLeft = Offset(x, topY),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            alpha = (0.55f + magnitude * 0.45f).coerceIn(0.25f, 1f)
        )
    }
}
