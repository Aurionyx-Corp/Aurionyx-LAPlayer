package com.example.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.presentation.theme.LocalLiquidColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

@Composable
fun MorphingPlayPauseIcon(
    isPlaying: Boolean,
    tint: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier.size(28.dp)
) {
    val morph by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "play_pause_path_morph"
    )

    val leftPath = remember { Path() }
    val rightPath = remember { Path() }

    Canvas(
        modifier = modifier.then(
            if (contentDescription != null) {
                Modifier.semantics { this.contentDescription = contentDescription }
            } else Modifier
        )
    ) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val p = morph.coerceIn(0f, 1f)
        val cornerRadius = min(w, h) * (0.06f + 0.045f * p)

        val playLeftX = w * 0.23f
        val playMidX = w * 0.525f
        val playRightX = w * 0.84f
        val playTopY = h * 0.16f
        val playBotY = h * 0.84f
        val playMidTopY = h * 0.335f
        val playMidBotY = h * 0.665f
        val playTipY = h * 0.50f

        val barTop = h * 0.18f
        val barBot = h * 0.82f
        val leftBarX0 = w * 0.21f
        val leftBarX1 = w * 0.42f
        val rightBarX0 = w * 0.58f
        val rightBarX1 = w * 0.79f

        val l0 = lerpOffset(Offset(playLeftX, playTopY), Offset(leftBarX0, barTop), p)
        val l1 = lerpOffset(Offset(playMidX, playMidTopY), Offset(leftBarX1, barTop), p)
        val l2 = lerpOffset(Offset(playMidX, playMidBotY), Offset(leftBarX1, barBot), p)
        val l3 = lerpOffset(Offset(playLeftX, playBotY), Offset(leftBarX0, barBot), p)

        val r0 = lerpOffset(Offset(playMidX, playMidTopY), Offset(rightBarX0, barTop), p)
        val r1 = lerpOffset(Offset(playRightX, playTipY - 0.015f * h), Offset(rightBarX1, barTop), p)
        val r2 = lerpOffset(Offset(playRightX, playTipY + 0.015f * h), Offset(rightBarX1, barBot), p)
        val r3 = lerpOffset(Offset(playMidX, playMidBotY), Offset(rightBarX0, barBot), p)

        leftPath.reset()
        leftPath.addRoundedQuad(l0, l1, l2, l3, cornerRadius)
        rightPath.reset()
        rightPath.addRoundedQuad(r0, r1, r2, r3, cornerRadius)

        drawPath(path = leftPath, color = tint)
        drawPath(path = rightPath, color = tint)
    }
}

private fun lerpOffset(a: Offset, b: Offset, t: Float): Offset = Offset(
    x = a.x + (b.x - a.x) * t,
    y = a.y + (b.y - a.y) * t
)

private fun Path.addRoundedQuad(
    p0: Offset,
    p1: Offset,
    p2: Offset,
    p3: Offset,
    radius: Float
) {
    val pts = arrayOf(p0, p1, p2, p3)
    for (i in 0 until 4) {
        val prev = pts[(i + 3) % 4]
        val curr = pts[i]
        val next = pts[(i + 1) % 4]

        val dPrev = hypot(curr.x - prev.x, curr.y - prev.y).coerceAtLeast(0.001f)
        val dNext = hypot(next.x - curr.x, next.y - curr.y).coerceAtLeast(0.001f)

        val rPrev = min(radius, dPrev * 0.42f)
        val rNext = min(radius, dNext * 0.42f)

        val entry = Offset(
            x = curr.x - (curr.x - prev.x) * (rPrev / dPrev),
            y = curr.y - (curr.y - prev.y) * (rPrev / dPrev)
        )
        val exit = Offset(
            x = curr.x + (next.x - curr.x) * (rNext / dNext),
            y = curr.y + (next.y - curr.y) * (rNext / dNext)
        )

        if (i == 0) {
            moveTo(entry.x, entry.y)
        } else {
            lineTo(entry.x, entry.y)
        }
        quadraticTo(curr.x, curr.y, exit.x, exit.y)
    }
    close()
}

fun Modifier.harmonyOverscrollStretch(
    glowColor: Color? = null,
    maxStretchPx: Float = 150f
): Modifier = composed {
    val colors = LocalLiquidColors.current
    val effectiveGlow = glowColor ?: colors.accentCyan
    val overscrollState = remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val glowStops = remember(effectiveGlow, colors.primary) {
        arrayOf(effectiveGlow, colors.primary, Color.Transparent)
    }

    val nestedScrollConnection = remember(maxStretchPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val cur = overscrollState.floatValue
                if (source == NestedScrollSource.UserInput && cur != 0f) {
                    val pullingBackTop = cur > 0f && available.y < 0f
                    val pullingBackBottom = cur < 0f && available.y > 0f
                    if (pullingBackTop || pullingBackBottom) {
                        settleJob?.cancel()
                        val delta = available.y * 0.65f
                        val next = if (cur > 0f) (cur + delta).coerceAtLeast(0f) else (cur + delta).coerceAtMost(0f)
                        val consumedY = (next - cur) / 0.65f
                        overscrollState.floatValue = next
                        return Offset(0f, consumedY)
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 0.5f) {
                    settleJob?.cancel()
                    val cur = overscrollState.floatValue
                    val resistance = (1f - (abs(cur) / maxStretchPx).coerceIn(0f, 0.88f)) * 0.45f
                    overscrollState.floatValue = (cur + available.y * resistance).coerceIn(-maxStretchPx, maxStretchPx)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (abs(overscrollState.floatValue) > 0.5f) {
                    settleJob?.cancel()
                    settleJob = coroutineScope.launch {
                        animate(
                            initialValue = overscrollState.floatValue,
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.8f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { value, _ ->
                            overscrollState.floatValue = value
                        }
                    }
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val current = overscrollState.floatValue
                if (abs(current) > 0.5f || abs(available.y) > 60f) {
                    settleJob?.cancel()
                    settleJob = coroutineScope.launch {
                        val kick = (available.y * 0.015f).coerceIn(-36f, 36f)
                        val startVal = if (abs(current) < 4f && abs(kick) > 4f) kick else current
                        animate(
                            initialValue = startVal,
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = 0.8f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { value, _ ->
                            overscrollState.floatValue = value
                        }
                    }
                }
                return Velocity.Zero
            }
        }
    }

    this
        .nestedScroll(nestedScrollConnection)
        .graphicsLayer {
            val cur = overscrollState.floatValue
            val fraction = (abs(cur) / maxStretchPx).coerceIn(0f, 1f)
            scaleY = 1f + fraction * 0.045f
            translationY = cur * 0.12f
            transformOrigin = TransformOrigin(0.5f, if (cur >= 0f) 0f else 1f)
        }
        .drawWithContent {
            drawContent()
            val cur = overscrollState.floatValue
            val fraction = (abs(cur) / maxStretchPx).coerceIn(0f, 1f)
            if (fraction > 0.015f) {
                val glowHeight = size.height * (0.08f + fraction * 0.14f)
                val centerY = if (cur > 0f) 0f else size.height
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowStops[0].copy(alpha = fraction * 0.34f),
                            glowStops[1].copy(alpha = fraction * 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, centerY),
                        radius = maxOf(size.width * 0.75f, glowHeight * 2.2f)
                    )
                )
            }
        }
}
