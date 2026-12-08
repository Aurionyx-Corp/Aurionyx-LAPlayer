package com.example.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Track
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LiquidSprings
import com.example.presentation.theme.LocalLiquidColors

@Composable
fun LiquidMiniPlayer(
    currentTrack: Track?,
    isPlaying: Boolean,
    progressMs: Long,
    durationMs: Long,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onClick: () -> Unit,
    strings: AppStrings? = null,
    modifier: Modifier = Modifier
) {
    if (currentTrack == null) return

    val colors = LocalLiquidColors.current
    val progress = when {
        currentTrack.isRadioStream -> if (isPlaying) 1f else 0.35f
        durationMs > 0 -> (progressMs.toFloat() / durationMs).coerceIn(0f, 1f)
        else -> 0f
    }

    val playScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.95f,
        animationSpec = LiquidSprings.bouncy(),
        label = "play_scale_anim"
    )

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
             .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("mini_player_card"),
        shape = RoundedCornerShape(22.dp),
        elevation = 8.dp,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.28f)
        ),
        backgroundColor = if (colors.isDark) Color(0xB80E131D) else Color(0xCCFFFFFF),
        onClick = onClick
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mini Artwork
                CoverArtwork(
                    track = currentTrack,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    shape = RoundedCornerShape(14.dp),
                    elevation = 2.dp,
                    showGlassGloss = true,
                    isRotatingVinyl = false,
                    isPlaying = isPlaying
                )

                Spacer(modifier = Modifier.width(10.dp))

                // Title & Artist
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = currentTrack.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            fontSize = 15.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentTrack.artist,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Controls with HarmonyOS 7 0.95f elastic tap compression & 48dp touch targets
                val prevInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onPrevious,
                    interactionSource = prevInteraction,
                    modifier = Modifier
                        .size(44.dp)
                        .harmonyElasticPress(interactionSource = prevInteraction, pressedScale = 0.95f)
                        .testTag("mini_previous_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = strings?.previousLabel ?: "Previous",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                val playInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onPlayPause,
                    interactionSource = playInteraction,
                    modifier = Modifier
                        .size(48.dp)
                        .scale(playScale)
                        .harmonyElasticPress(interactionSource = playInteraction, pressedScale = 0.95f)
                        .clip(CircleShape)
                        .background(colors.primary)
                        .testTag("mini_play_pause_btn")
                ) {
                    MorphingPlayPauseIcon(
                        isPlaying = isPlaying,
                        tint = Color.White,
                        contentDescription = if (isPlaying) (strings?.pauseLabel ?: "Pause") else (strings?.playLabel ?: "Play"),
                        modifier = Modifier.size(24.dp)
                    )
                }

                val nextInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onNext,
                    interactionSource = nextInteraction,
                    modifier = Modifier
                        .size(48.dp)
                        .harmonyElasticPress(interactionSource = nextInteraction, pressedScale = 0.95f)
                        .testTag("mini_next_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = strings?.nextLabel ?: "Next",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Bottom Spring-Smoothed Progress Line
            val animatedProgress by animateFloatAsState(
                targetValue = progress,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = 0.8f,
                    stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                ),
                label = "mini_player_progress"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.5.dp)
                    .background(if (colors.isDark) Color(0x22FFFFFF) else Color(0x18000000))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                listOf(colors.primary, colors.secondary)
                            )
                        )
                )
            }
        }
    }
}
