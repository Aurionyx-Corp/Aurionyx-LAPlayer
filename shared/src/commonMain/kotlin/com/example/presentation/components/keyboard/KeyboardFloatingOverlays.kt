package com.example.presentation.components.keyboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.performance.DevicePerformanceTier
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.theme.LocalLiquidColors
import kotlin.math.roundToInt

data class KeyPetalState(
    val label: String,
    val anchorCenter: Offset,
    val keySize: IntSize
)

data class DiacriticPopupState(
    val baseKey: String,
    val options: List<String>,
    val anchorCenter: Offset,
    val highlightedIndex: Int = 0
)

/**
 * Apple iOS + Huawei Celia inspired frosted glass key-preview petal popping cleanly
 * above the pressed keycap on an 8dp spatial grid.
 */
@Composable
fun FloatingKeyPetalOverlay(
    petalState: KeyPetalState?,
    containerWidthPx: Int,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val perfProfile = LocalPerformanceProfile.current
    val density = LocalDensity.current
    val borderColor = Color.White.copy(alpha = if (colors.isDark) 0.16f else 0.42f)
    val petalBg = if (colors.isDark) Color(0xF51A2234) else Color(0xFCFFFFFF)

    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = petalState != null,
            enter = scaleIn(
                initialScale = 0.78f,
                animationSpec = spring(0.8f, Spring.StiffnessMediumLow)
            ) + fadeIn(spring(0.8f, Spring.StiffnessMediumLow)),
            exit = scaleOut(
                targetScale = 0.82f,
                animationSpec = spring(0.8f, Spring.StiffnessMediumLow)
            ) + fadeOut(spring(0.8f, Spring.StiffnessMediumLow))
        ) {
            if (petalState != null) {
                val widthPx = with(density) { 48.dp.roundToPx() }
                val heightPx = with(density) { 56.dp.roundToPx() }
                val rawX = (petalState.anchorCenter.x - widthPx / 2f).roundToInt()
                val clampedX = rawX.coerceIn(8, (containerWidthPx - widthPx - 8).coerceAtLeast(8))
                val yOffset = (petalState.anchorCenter.y - (petalState.keySize.height / 2f) - heightPx - with(density) { 8.dp.toPx() })
                    .roundToInt()
                    .coerceAtLeast(0)

                Box(
                    modifier = Modifier
                        .offset { IntOffset(clampedX, yOffset) }
                        .size(width = 48.dp, height = 56.dp)
                        .then(
                            if (perfProfile.enableCardShadows) {
                                Modifier.shadow(16.dp, RoundedCornerShape(16.dp))
                            } else {
                                Modifier
                            }
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(petalBg)
                        .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(16.dp))
                        .testTag("keyboard_key_petal"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = petalState.label,
                        color = colors.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Long-press diacritic / alternate glyph / top-row digit mini-popup selectable
 * by sliding horizontally or tapping an option.
 */
@Composable
fun DiacriticPopupOverlay(
    popupState: DiacriticPopupState?,
    containerWidthPx: Int,
    onSelectOption: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val perfProfile = LocalPerformanceProfile.current
    val density = LocalDensity.current
    val borderColor = Color.White.copy(alpha = if (colors.isDark) 0.16f else 0.42f)
    val popupBg = if (colors.isDark) Color(0xF6141C2B) else Color(0xFCF8FAFF)

    Box(modifier = modifier) {
        AnimatedVisibility(
            visible = popupState != null && popupState.options.isNotEmpty(),
            enter = scaleIn(
                initialScale = 0.85f,
                animationSpec = spring(0.8f, Spring.StiffnessMediumLow)
            ) + fadeIn(spring(0.8f, Spring.StiffnessMediumLow)),
            exit = scaleOut(
                targetScale = 0.85f,
                animationSpec = spring(0.8f, Spring.StiffnessMediumLow)
            ) + fadeOut(spring(0.8f, Spring.StiffnessMediumLow))
        ) {
            if (popupState != null) {
                val itemWidthPx = with(density) { 40.dp.roundToPx() }
                val totalWidthPx = (popupState.options.size * itemWidthPx) + with(density) { 16.dp.roundToPx() }
                val popupHeightPx = with(density) { 56.dp.roundToPx() }
                val rawX = (popupState.anchorCenter.x - totalWidthPx / 2f).roundToInt()
                val clampedX = rawX.coerceIn(8, (containerWidthPx - totalWidthPx - 8).coerceAtLeast(8))
                val yOffset = (popupState.anchorCenter.y - popupHeightPx - with(density) { 32.dp.toPx() })
                    .roundToInt()
                    .coerceAtLeast(0)

                Row(
                    modifier = Modifier
                        .offset { IntOffset(clampedX, yOffset) }
                        .height(48.dp)
                        .widthIn(min = 48.dp)
                        .then(
                            if (perfProfile.enableCardShadows) {
                                Modifier.shadow(20.dp, RoundedCornerShape(16.dp))
                            } else {
                                Modifier
                            }
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(popupBg)
                        .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(16.dp))
                        .padding(horizontal = 8.dp)
                        .testTag("keyboard_diacritic_popup"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    popupState.options.forEachIndexed { idx, option ->
                        val isSelected = idx == popupState.highlightedIndex
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSelected) colors.primary.copy(alpha = 0.28f) else Color.Transparent
                                )
                                .clickable { onSelectOption(option) }
                                .testTag("keyboard_diacritic_option_$option"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option,
                                color = if (isSelected) colors.primary else colors.textPrimary,
                                fontSize = 18.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Luminous Liquid Glass swipe trail drawn across the keyboard grid during Glide typing.
 */
@Composable
fun GlideTrailCanvasOverlay(
    points: List<Offset>,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val perfProfile = LocalPerformanceProfile.current
    val alphaAnim by animateFloatAsState(
        targetValue = if (isActive && points.size >= 2) 1f else 0f,
        animationSpec = spring(0.8f, Spring.StiffnessMediumLow),
        label = "glide_trail_alpha"
    )

    if (alphaAnim <= 0.01f || points.size < 2) return

    val reusablePath = remember { Path() }
    Canvas(modifier = modifier) {
        reusablePath.reset()
        reusablePath.apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) / 2f
                val midY = (prev.y + curr.y) / 2f
                quadraticTo(prev.x, prev.y, midX, midY)
            }
            lineTo(points.last().x, points.last().y)
        }

        val brush = Brush.linearGradient(
            colors = listOf(
                colors.accentCyan.copy(alpha = 0.14f * alphaAnim),
                colors.primary.copy(alpha = 0.58f * alphaAnim),
                colors.accentCyan.copy(alpha = 0.88f * alphaAnim)
            ),
            start = points.first(),
            end = points.last()
        )

        if (perfProfile.tier != DevicePerformanceTier.LITE) {
            drawPath(
                path = reusablePath,
                brush = brush,
                style = Stroke(
                    width = 14.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
        drawPath(
            path = reusablePath,
            color = if (perfProfile.tier == DevicePerformanceTier.LITE) {
                colors.primary.copy(alpha = 0.78f * alphaAnim)
            } else {
                Color.White.copy(alpha = 0.76f * alphaAnim)
            },
            style = Stroke(
                width = 5.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
