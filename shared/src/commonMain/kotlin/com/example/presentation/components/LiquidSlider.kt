package com.example.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.presentation.theme.LiquidSprings
import com.example.presentation.theme.LocalCulturalStyle
import com.example.presentation.theme.LocalLiquidColors

@Composable
fun LiquidSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    trackHeight: Dp = 8.dp,
    thumbRadius: Dp = 10.dp,
    activeBrush: Brush? = null,
    inactiveColor: Color? = null,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val colors = LocalLiquidColors.current
    val culturalStyle = LocalCulturalStyle.current
    val density = LocalDensity.current
    var isDragging by remember { mutableStateOf(false) }

    val normalizedValue = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start))
        .coerceIn(0f, 1f)

    val animatedValue by animateFloatAsState(
        targetValue = normalizedValue,
        animationSpec = if (isDragging) LiquidSprings.snappy() else LiquidSprings.fluid(),
        label = "liquid_slider_anim"
    )

    val brush = activeBrush ?: culturalStyle.progressTrackBrush
    val trackInactive = inactiveColor ?: (if (colors.isDark) Color(0x33FFFFFF) else Color(0x22000000))

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(valueRange) {
                detectTapGestures(
                    onPress = { offset ->
                        val trackWidth = size.width.toFloat()
                        if (trackWidth > 0) {
                            val newNorm = (offset.x / trackWidth).coerceIn(0f, 1f)
                            val actualVal = valueRange.start + newNorm * (valueRange.endInclusive - valueRange.start)
                            onValueChange(actualVal)
                            onValueChangeFinished?.invoke()
                        }
                    }
                )
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = {
                        isDragging = false
                        onValueChangeFinished?.invoke()
                    },
                    onDragCancel = {
                        isDragging = false
                        onValueChangeFinished?.invoke()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val trackWidth = size.width.toFloat()
                        if (trackWidth > 0) {
                            val newNorm = (change.position.x / trackWidth).coerceIn(0f, 1f)
                            val actualVal = valueRange.start + newNorm * (valueRange.endInclusive - valueRange.start)
                            onValueChange(actualVal)
                        }
                    }
                )
            }
    ) {
        val trackHeightPx = with(density) { trackHeight.toPx() }
        val thumbRadiusPx = with(density) { thumbRadius.toPx() }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val centerY = height / 2f
            val cornerRadius = CornerRadius(trackHeightPx / 2f, trackHeightPx / 2f)

            drawRoundRect(
                color = trackInactive,
                topLeft = Offset(0f, centerY - trackHeightPx / 2f),
                size = Size(width, trackHeightPx),
                cornerRadius = cornerRadius
            )

            val activeWidth = width * animatedValue
            if (activeWidth > 0) {
                drawRoundRect(
                    color = culturalStyle.progressGlowColor.copy(alpha = if (isDragging) 0.42f else 0.26f),
                    topLeft = Offset(0f, centerY - (trackHeightPx * 1.6f) / 2f),
                    size = Size(activeWidth, trackHeightPx * 1.6f),
                    cornerRadius = CornerRadius(trackHeightPx, trackHeightPx)
                )

                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(0f, centerY - trackHeightPx / 2f),
                    size = Size(activeWidth, trackHeightPx),
                    cornerRadius = cornerRadius
                )
            }

            val thumbCenterX = (width * animatedValue).coerceIn(thumbRadiusPx * 0.4f, (width - thumbRadiusPx * 0.4f).coerceAtLeast(thumbRadiusPx * 0.4f))
            val currentThumbR = if (isDragging) thumbRadiusPx * 1.25f else thumbRadiusPx

            drawCircle(
                color = culturalStyle.progressGlowColor.copy(alpha = if (isDragging) 0.45f else 0.24f),
                radius = currentThumbR + 6.dp.toPx(),
                center = Offset(thumbCenterX, centerY)
            )

            drawCircle(
                color = culturalStyle.sliderThumbOuter,
                radius = currentThumbR,
                center = Offset(thumbCenterX, centerY)
            )

            drawCircle(
                color = culturalStyle.sliderThumbInner,
                radius = (currentThumbR - 2.6.dp.toPx()).coerceAtLeast(2f),
                center = Offset(thumbCenterX, centerY)
            )
        }
    }
}
