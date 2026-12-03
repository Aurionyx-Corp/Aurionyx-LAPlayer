package com.example.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.performance.DevicePerformanceTier
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.theme.LocalCulturalStyle
import com.example.presentation.theme.LocalLiquidColors

fun Modifier.harmonyElasticPress(
    interactionSource: MutableInteractionSource? = null,
    enabled: Boolean = true,
    pressedScale: Float = 0.95f
): Modifier = composed {
    val isPressed = if (interactionSource != null) {
        val sourcePressed by interactionSource.collectIsPressedAsState()
        sourcePressed
    } else {
        var pointerPressed by remember { mutableStateOf(false) }
        val trackerModifier = Modifier.pointerInput(enabled) {
            if (!enabled) {
                pointerPressed = false
                return@pointerInput
            }
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pointerPressed = true
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.none { it.pressed }) {
                            break
                        }
                    }
                } finally {
                    pointerPressed = false
                }
            }
        }
        val scale by animateFloatAsState(
            targetValue = if (enabled && pointerPressed) pressedScale else 1f,
            animationSpec = spring(
                dampingRatio = 0.8f,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "harmony_elastic_press"
        )
        return@composed this
            .then(trackerModifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    }

    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "harmony_elastic_press_source"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    border: BorderStroke? = null,
    backgroundColor: Color? = null,
    elevation: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalLiquidColors.current
    val culturalStyle = LocalCulturalStyle.current
    val perfProfile = LocalPerformanceProfile.current
    val effectiveBg = backgroundColor ?: colors.surfaceGlass
    val effectiveBorder = border ?: colors.glassBorder
    val interactionSource = remember { MutableInteractionSource() }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true, color = Color.White.copy(alpha = 0.28f)),
            onClick = onClick
        )
    } else Modifier

    val pressModifier = if (onClick != null) {
        Modifier.harmonyElasticPress(interactionSource = interactionSource, enabled = true)
    } else Modifier

    val shadowModifier = if (perfProfile.enableCardShadows && elevation > 0.dp) {
        Modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (colors.isDark) 0.38f else 0.10f),
            spotColor = Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.14f)
        )
    } else Modifier

    val isLiteTier = perfProfile.tier == DevicePerformanceTier.LITE
    val showMotif = perfProfile.enableWatermarkDetail

    Box(
        modifier = modifier
            .then(pressModifier)
            .then(shadowModifier)
            .clip(shape)
            .background(effectiveBg)
            .border(effectiveBorder, shape)
            .drawWithCache {
                val glowWashBrush = if (!isLiteTier) {
                    Brush.radialGradient(
                        colors = listOf(
                            culturalStyle.glowColor.copy(alpha = if (colors.isDark) 0.045f else 0.04f),
                            Color.White.copy(alpha = if (colors.isDark) 0.025f else 0.03f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.22f, 0f),
                        radius = size.maxDimension * 0.85f
                    )
                } else null

                val specularBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.24f),
                        Color.White.copy(alpha = if (colors.isDark) 0.02f else 0.08f),
                        Color.Transparent
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(0f, size.height * 0.32f)
                )

                onDrawBehind {
                    if (showMotif) {
                        drawCulturalCardMotif(culturalStyle, colors.isDark)
                    }
                    glowWashBrush?.let { drawRect(brush = it) }
                    drawRect(brush = specularBrush)
                }
            }
            .then(clickableModifier),
        content = content
    )
}
