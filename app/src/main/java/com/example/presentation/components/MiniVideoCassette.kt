package com.example.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Video
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors

@Composable
fun MiniVideoCassette(
    video: Video?,
    isPlaying: Boolean,
    progressFraction: Float,
    strings: AppStrings? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val liquidColors = LocalLiquidColors.current

    val targetAngularSpeed by animateFloatAsState(
        targetValue = if (isPlaying) 163f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "mini_cassette_speed"
    )
    val latestSpeed by rememberUpdatedState(targetAngularSpeed)
    var currentAngle by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos).coerceIn(0L, 100_000_000L)) / 1_000_000_000f
                    if (latestSpeed > 0.05f) {
                        currentAngle = (currentAngle + latestSpeed * dt) % 360f
                    }
                }
                lastNanos = frameNanos
            }
        }
    }

    val cardModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .height(58.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    } else {
        modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
            .height(58.dp)
    }

    LiquidGlassCard(
        modifier = cardModifier,
        shape = RoundedCornerShape(24.dp),
        border = liquidColors.glassBorder,
        backgroundColor = if (liquidColors.isDark) Color(0xD90E1322) else Color(0xF0FFFFFF),
        elevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left Mini Spool (Decreasing tape size)
            val leftSpoolDp = (28 - (progressFraction * 8)).coerceIn(20f, 28f).dp
            Box(
                modifier = Modifier
                    .size(leftSpoolDp)
                    .clip(CircleShape)
                    .background(Color(0xFF321E14))
                    .border(1.dp, Color(0xFF5D3B2B), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                MiniReelGear(angle = currentAngle, tint = liquidColors.primary)
            }

            Spacer(Modifier.width(8.dp))

            // Center Cassette Label with Video Title
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                liquidColors.surfaceCard.copy(alpha = 0.5f),
                                liquidColors.surfaceGlass.copy(alpha = 0.3f),
                                liquidColors.surfaceCard.copy(alpha = 0.5f)
                            )
                        )
                    )
                    .border(1.dp, liquidColors.primary.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "📼 AURIONYX C-60",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        color = liquidColors.primary,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = if (isPlaying) (strings?.playingLabel ?: "PLAYING") else (strings?.pausedLabel ?: "PAUSED"),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPlaying) liquidColors.accentCyan else liquidColors.textTertiary
                    )
                }
                
                Text(
                    text = video?.title ?: (strings?.noVideoLoaded ?: "No Video Loaded"),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = liquidColors.textPrimary,
                        fontSize = 11.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            // Right Mini Spool (Increasing tape size)
            val rightSpoolDp = (20 + (progressFraction * 8)).coerceIn(20f, 28f).dp
            Box(
                modifier = Modifier
                    .size(rightSpoolDp)
                    .clip(CircleShape)
                    .background(Color(0xFF321E14))
                    .border(1.dp, Color(0xFF5D3B2B), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                MiniReelGear(angle = currentAngle, tint = liquidColors.primary)
            }
        }
    }
}

@Composable
private fun MiniReelGear(
    angle: Float,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(18.dp)
            .rotate(angle)
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f

        // White plastic spool center
        drawCircle(
            color = Color(0xFFE8E8F0),
            radius = radius,
            center = center
        )

        // Center cutout
        drawCircle(
            color = Color(0xFF101018),
            radius = radius * 0.45f,
            center = center
        )

        // 6 Gear teeth
        val teeth = 6
        for (i in 0 until teeth) {
            val rot = i * (360f / teeth)
            rotate(rot, pivot = center) {
                drawRect(
                    color = tint,
                    topLeft = Offset(center.x - 1.5.dp.toPx(), center.y - radius * 0.45f - 1.5.dp.toPx()),
                    size = Size(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }
    }
}
