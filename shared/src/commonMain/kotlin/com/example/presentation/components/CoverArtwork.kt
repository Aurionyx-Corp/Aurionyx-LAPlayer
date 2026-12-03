package com.example.presentation.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.Track
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.platform.EnsurePlatformResourceContext
import com.example.presentation.platform.PlatformAsyncArtwork
import com.example.presentation.platform.PlatformResourceArtwork
import com.example.presentation.theme.LocalLiquidColors
import com.example.shared.resources.Res
import com.example.shared.resources.laplayer_logo
import org.jetbrains.compose.resources.painterResource

@Composable
fun CoverArtwork(
    track: Track?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevation: Dp = 12.dp,
    showGlassGloss: Boolean = true,
    isRotatingVinyl: Boolean = false,
    isPlaying: Boolean = false,
    isDownloading: Boolean = false,
    decodeSizePx: Int = 512
) {
    EnsurePlatformResourceContext()
    val colors = LocalLiquidColors.current
    val perfProfile = LocalPerformanceProfile.current

    val targetAngularVelocity by animateFloatAsState(
        targetValue = if (isRotatingVinyl && isPlaying) 20f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "cover_vinyl_velocity"
    )
    val latestVelocity by rememberUpdatedState(targetAngularVelocity)
    val currentRotationState = remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isRotatingVinyl, isPlaying) {
        if (!isRotatingVinyl) {
            currentRotationState.floatValue = 0f
            return@LaunchedEffect
        }
        if (!isPlaying && latestVelocity <= 0.05f) {
            return@LaunchedEffect
        }
        var lastNanos = 0L
        while (true) {
            var settled = false
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos).coerceIn(0L, 100_000_000L)) / 1_000_000_000f
                    val vel = latestVelocity
                    if (vel > 0.05f) {
                        currentRotationState.floatValue = (currentRotationState.floatValue + vel * dt) % 360f
                    } else if (!isPlaying) {
                        settled = true
                    }
                }
                lastNanos = frameNanos
            }
            if (settled) break
        }
    }
    val finalShape = if (isRotatingVinyl) CircleShape else shape

    val shadowModifier = if (perfProfile.enableCardShadows && elevation > 0.dp) {
        Modifier.shadow(
            elevation = elevation,
            shape = finalShape,
            spotColor = colors.accentCyan.copy(alpha = 0.22f),
            ambientColor = colors.accentViolet.copy(alpha = 0.16f)
        )
    } else Modifier

    Box(
        modifier = modifier
            .then(shadowModifier)
            .clip(finalShape)
            .border(colors.glassBorder, finalShape)
            .graphicsLayer {
                if (isRotatingVinyl) {
                    rotationZ = currentRotationState.floatValue
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val artRes = track?.albumArtRes
        val artUri = track?.albumArtUri
        when {
            artRes != null -> {
                PlatformResourceArtwork(
                    resId = artRes,
                    contentDescription = track.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            !artUri.isNullOrEmpty() -> {
                PlatformAsyncArtwork(
                    model = artUri,
                    contentDescription = track.title,
                    decodeSizePx = decodeSizePx,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Image(
                    painter = painterResource(Res.drawable.laplayer_logo),
                    contentDescription = track?.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }

        if (isDownloading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(36.dp),
                    color = colors.accentCyan,
                    strokeWidth = 3.dp
                )
            }
        }

        if (isRotatingVinyl) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.background)
                    .border(2.dp, Color.White.copy(alpha = 0.6f), CircleShape)
            )
        }

        if (showGlassGloss) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val gloss = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.05f),
                                Color.Transparent
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(size.width * 0.7f, size.height * 0.7f)
                        )
                        onDrawBehind {
                            drawRect(brush = gloss)
                        }
                    }
            )
        }
    }
}
