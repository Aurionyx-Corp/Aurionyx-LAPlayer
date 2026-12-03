package com.example.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.theme.LocalLiquidColors

/**
 * Liquid Glass Interactive Surface:
 * Reacts to touch and drag events by smoothly moving a liquid specular radial gradient
 * and refracting light with spring physics, while bypassing extra root passes on Lite tier.
 */
@Composable
fun LiquidInteractiveGlassLayer(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    sheenAlpha: Float = 0.18f,
    content: @Composable BoxScope.() -> Unit
) {
    val perfProfile = LocalPerformanceProfile.current
    val effectiveEnabled = enabled && perfProfile.enableInteractiveSheen

    if (!effectiveEnabled) {
        Box(modifier = modifier.fillMaxSize(), content = content)
        return
    }

    val colors = LocalLiquidColors.current
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    var rawTouchX by remember { mutableFloatStateOf(0f) }
    var rawTouchY by remember { mutableFloatStateOf(0f) }
    var isTouching by remember { mutableStateOf(false) }

    LaunchedEffect(containerSize) {
        if (containerSize.width > 0 && containerSize.height > 0 && rawTouchX == 0f && rawTouchY == 0f) {
            rawTouchX = containerSize.width * 0.5f
            rawTouchY = containerSize.height * 0.35f
        }
    }

    val smoothXState = animateFloatAsState(
        targetValue = rawTouchX,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "liquid_glass_x"
    )
    val smoothYState = animateFloatAsState(
        targetValue = rawTouchY,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "liquid_glass_y"
    )
    val pressIntensityState = animateFloatAsState(
        targetValue = if (isTouching) 1.0f else 0.45f,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
        label = "liquid_glass_depression"
    )

    val pointerModifier = Modifier
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = { offset ->
                    rawTouchX = offset.x
                    rawTouchY = offset.y
                    isTouching = true
                    tryAwaitRelease()
                    isTouching = false
                }
            )
        }
        .pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { offset ->
                    rawTouchX = offset.x
                    rawTouchY = offset.y
                    isTouching = true
                },
                onDragEnd = { isTouching = false },
                onDragCancel = { isTouching = false },
                onDrag = { change, _ ->
                    rawTouchX = change.position.x
                    rawTouchY = change.position.y
                    isTouching = true
                }
            )
        }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .then(pointerModifier)
            .graphicsLayer {
                val w = containerSize.width
                val h = containerSize.height
                if (w > 0 && h > 0) {
                    translationX = (((smoothXState.value - w * 0.5f) / w) * 12f) * 0.3f
                    translationY = (((smoothYState.value - h * 0.5f) / h) * 12f) * 0.3f
                }
            }
            .drawWithContent {
                drawContent()

                val smoothX = smoothXState.value
                val smoothY = smoothYState.value
                val pressIntensity = pressIntensityState.value
                val radius = (size.minDimension * (0.45f + pressIntensity * 0.25f)).coerceAtLeast(180f)
                val centerOffset = Offset(smoothX, smoothY)

                val highlightColor = if (colors.isDark) {
                    Color.White.copy(alpha = sheenAlpha * pressIntensity)
                } else {
                    Color.White.copy(alpha = (sheenAlpha + 0.12f) * pressIntensity)
                }
                val auraTint = colors.accentCyan.copy(alpha = 0.08f * pressIntensity)

                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(highlightColor, auraTint, Color.Transparent),
                        center = centerOffset,
                        radius = radius
                    )
                )

                if (pressIntensity > 0.6f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to Color.Transparent,
                                0.4f to colors.accentCyan.copy(alpha = 0.05f * (pressIntensity - 0.5f)),
                                0.8f to Color.White.copy(alpha = 0.08f * (pressIntensity - 0.5f)),
                                1.0f to Color.Transparent
                            ),
                            center = centerOffset,
                            radius = radius * 0.7f
                        )
                    )
                }
            }
    ) {
        content()
    }
}
