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
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Video
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors

@Composable
fun CassettePlayerView(
    video: Video?,
    isPlaying: Boolean,
    progressFraction: Float, // 0f to 1f
    isCassetteMode: Boolean,
    onToggleCassetteMode: () -> Unit,
    strings: AppStrings? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit // Video surface when not in cassette mode
) {
    val liquidColors = LocalLiquidColors.current
    val perfProfile = LocalPerformanceProfile.current

    val transition = updateTransition(targetState = isCassetteMode, label = "cassette_transition")
    val cassetteScale by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow) },
        label = "cassette_scale"
    ) { if (it) 1f else 0.95f }

    val targetAngularSpeed by animateFloatAsState(
        targetValue = if (isPlaying && isCassetteMode) 150f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "cassette_reel_speed"
    )
    val latestSpeed by rememberUpdatedState(targetAngularSpeed)
    val currentRotationState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isCassetteMode, isPlaying) {
        if (!isCassetteMode) return@LaunchedEffect
        if (!isPlaying && latestSpeed <= 0.05f) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            var settled = false
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos).coerceIn(0L, 100_000_000L)) / 1_000_000_000f
                    val sp = latestSpeed
                    if (sp > 0.05f) {
                        currentRotationState.floatValue = (currentRotationState.floatValue + sp * dt) % 360f
                    } else if (!isPlaying) {
                        settled = true
                    }
                }
                lastNanos = frameNanos
            }
            if (settled) break
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleCassetteMode
            ),
        contentAlignment = Alignment.Center
    ) {
        if (!isCassetteMode) {
            Box(modifier = Modifier.fillMaxSize()) {
                content()
            }
        } else {
            val shadowMod = if (perfProfile.enableCardShadows) {
                Modifier.shadow(16.dp, RoundedCornerShape(28.dp), ambientColor = liquidColors.primary.copy(alpha = 0.25f), spotColor = liquidColors.glowColor.copy(alpha = 0.25f))
            } else Modifier
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = cassetteScale
                        scaleY = cassetteScale
                    }
                    .padding(12.dp)
                    .then(shadowMod)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                liquidColors.surface.copy(alpha = 0.85f),
                                Color(0xFF161622).copy(alpha = 0.92f),
                                liquidColors.surface.copy(alpha = 0.85f)
                            )
                        )
                    )
                    .border(1.5.dp, liquidColors.primary.copy(alpha = 0.35f), RoundedCornerShape(28.dp))
            ) {
                // Outer Screws in corners
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val screwRadius = 4.dp.toPx()
                    val margin = 16.dp.toPx()
                    val screws = listOf(
                        Offset(margin, margin),
                        Offset(size.width - margin, margin),
                        Offset(margin, size.height - margin),
                        Offset(size.width - margin, size.height - margin),
                        Offset(size.width / 2f, margin * 0.8f)
                    )
                    for (pos in screws) {
                        drawCircle(color = Color(0xFF70707D), radius = screwRadius, center = pos)
                        drawCircle(color = Color(0xFF282830), radius = screwRadius * 0.5f, center = pos)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Cassette Top Label (Sticker)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(liquidColors.primary.copy(alpha = 0.25f), liquidColors.secondary.copy(alpha = 0.25f))
                                )
                            )
                            .border(1.dp, liquidColors.primary.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "A  AURIONYX C-90",
                                color = liquidColors.primary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = video?.title ?: (strings?.noVideoSelected ?: "No Video Selected"),
                                color = liquidColors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false).padding(horizontal = 8.dp)
                            )
                            Text(
                                text = "STEREO",
                                color = liquidColors.accent,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Cassette Transparent Window with Dual Spools & Tape
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF0C0C12).copy(alpha = 0.85f))
                            .border(1.5.dp, Color(0xFF383848), RoundedCornerShape(12.dp))
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Tape spools and bridge
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left Reel (Supplies tape - shrinks with progress)
                            val leftSpoolSize = (52 - (progressFraction * 14)).coerceIn(38f, 52f).dp
                            Box(
                                modifier = Modifier
                                    .size(leftSpoolSize)
                                    .clip(CircleShape)
                                    .background(Color(0xFF382318)) // Magnetic tape color
                                    .border(2.dp, Color(0xFF553525), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                // White gear wheel with 6 teeth
                                ReelSpokeWheel(
                                    rotationState = currentRotationState,
                                    color = liquidColors.primary
                                )
                            }

                            // Center Ruler / Tape Guide Lines
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "100  50   0",
                                    color = Color(0xFF7B7B88),
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    repeat(5) {
                                        Box(
                                            modifier = Modifier
                                                .width(1.5.dp)
                                                .height(8.dp)
                                                .background(Color(0xFF6C6C7C))
                                        )
                                    }
                                }
                            }

                            // Right Reel (Takes up tape - grows with progress)
                            val rightSpoolSize = (38 + (progressFraction * 14)).coerceIn(38f, 52f).dp
                            Box(
                                modifier = Modifier
                                    .size(rightSpoolSize)
                                    .clip(CircleShape)
                                    .background(Color(0xFF382318))
                                    .border(2.dp, Color(0xFF553525), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                ReelSpokeWheel(
                                    rotationState = currentRotationState,
                                    color = liquidColors.primary
                                )
                            }
                        }
                    }

                    // Cassette Bottom Magnetic Read Area
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(28.dp)
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                            .background(Color(0xFF1F1F2B))
                            .border(1.dp, Color(0xFF404052), RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF5A5A6C)))
                            Box(modifier = Modifier.width(28.dp).height(8.dp).background(Color(0xFF0F0F14)))
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF5A5A6C)))
                        }
                    }
                }

                // Small spinning cassette at bottom
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .border(1.dp, liquidColors.primary.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(liquidColors.primary)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationZ = currentRotationState.floatValue }
                        ) {
                            drawLine(
                                color = Color.White,
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                    }
                    Text(
                        text = strings?.tapeDeckPlaying ?: "Tape Deck Playing",
                        color = liquidColors.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(liquidColors.primary)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer { rotationZ = currentRotationState.floatValue }
                        ) {
                            drawLine(
                                color = Color.White,
                                start = Offset(0f, size.height / 2f),
                                end = Offset(size.width, size.height / 2f),
                                strokeWidth = 1.dp.toPx()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReelSpokeWheel(
    rotationState: State<Float>,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .size(32.dp)
            .graphicsLayer { rotationZ = rotationState.value }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f

        // White plastic hub
        drawCircle(
            color = Color(0xFFE8E8EE),
            radius = radius,
            center = center
        )

        // Center axle cutout
        drawCircle(
            color = Color(0xFF14141A),
            radius = radius * 0.42f,
            center = center
        )

        // 6 drive gear teeth around the hole
        val teethCount = 6
        for (i in 0 until teethCount) {
            val angle = i * (360f / teethCount)
            rotate(degrees = angle, pivot = center) {
                drawRect(
                    color = color,
                    topLeft = Offset(center.x - 2.dp.toPx(), center.y - radius * 0.42f - 2.dp.toPx()),
                    size = Size(4.dp.toPx(), 4.dp.toPx())
                )
            }
        }
    }
}
