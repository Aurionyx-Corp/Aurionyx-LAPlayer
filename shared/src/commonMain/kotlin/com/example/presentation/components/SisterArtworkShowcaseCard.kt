package com.example.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.performance.DevicePerformanceTier
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.localization.AppStrings
import com.example.presentation.platform.EnsurePlatformResourceContext
import com.example.presentation.theme.LocalLiquidColors
import com.example.shared.resources.Res
import com.example.shared.resources.laplayer_cover
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.painterResource

const val STUDIO_COVER_EDITION_LABEL = "LAPlayer Studio"

@Composable
fun LaPlayerCoverShowcase(
    strings: AppStrings,
    versionName: String,
    modifier: Modifier = Modifier,
    artworkSize: Dp = 176.dp,
    showInteractiveHint: Boolean = true
) {
    EnsurePlatformResourceContext()
    val colors = LocalLiquidColors.current
    val perfProfile = LocalPerformanceProfile.current
    val enableParallax = perfProfile.tier != DevicePerformanceTier.LITE
    val enableSheen = perfProfile.enableInteractiveSheen

    var targetTiltX by remember { mutableFloatStateOf(0f) }
    var targetTiltY by remember { mutableFloatStateOf(0f) }
    var isPressed by remember { mutableStateOf(false) }

    val smoothTiltX by animateFloatAsState(
        targetValue = if (enableParallax) targetTiltX else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "cover_tilt_x"
    )
    val smoothTiltY by animateFloatAsState(
        targetValue = if (enableParallax) targetTiltY else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "cover_tilt_y"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "cover_press_scale"
    )

    val sheenProgress = remember { Animatable(-0.4f) }
    LaunchedEffect(enableSheen, perfProfile.tier) {
        if (!enableSheen) {
            sheenProgress.snapTo(-0.4f)
            return@LaunchedEffect
        }
        val durationMs = if (perfProfile.tier == DevicePerformanceTier.HIGH) 1400 else 1700
        val pauseMs = if (perfProfile.tier == DevicePerformanceTier.HIGH) 2400L else 3600L
        while (isActive) {
            sheenProgress.snapTo(-0.4f)
            sheenProgress.animateTo(
                targetValue = 1.4f,
                animationSpec = tween(durationMillis = durationMs)
            )
            delay(pauseMs)
        }
    }

    val maxShiftPx = when (perfProfile.tier) {
        DevicePerformanceTier.HIGH -> 18f
        DevicePerformanceTier.BALANCED -> 9f
        DevicePerformanceTier.LITE -> 0f
    }
    val maxRotateDeg = when (perfProfile.tier) {
        DevicePerformanceTier.HIGH -> 5.5f
        DevicePerformanceTier.BALANCED -> 2.5f
        DevicePerformanceTier.LITE -> 0f
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(artworkSize)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                    if (enableParallax) {
                        rotationY = smoothTiltX * maxRotateDeg
                        rotationX = -smoothTiltY * maxRotateDeg
                        cameraDistance = 14f * density
                    }
                }
                .clip(RoundedCornerShape(28.dp))
                .border(1.5.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(28.dp))
                .pointerInput(enableParallax) {
                    detectTapGestures(
                        onPress = { offset ->
                            isPressed = true
                            if (enableParallax && size.width > 0 && size.height > 0) {
                                targetTiltX = (((offset.x / size.width) - 0.5f) * 2f).coerceIn(-1f, 1f)
                                targetTiltY = (((offset.y / size.height) - 0.5f) * 2f).coerceIn(-1f, 1f)
                            }
                            tryAwaitRelease()
                            isPressed = false
                            targetTiltX = 0f
                            targetTiltY = 0f
                        }
                    )
                }
                .pointerInput(enableParallax) {
                    if (!enableParallax) return@pointerInput
                    detectDragGestures(
                        onDragStart = { isPressed = true },
                        onDragEnd = {
                            isPressed = false
                            targetTiltX = 0f
                            targetTiltY = 0f
                        },
                        onDragCancel = {
                            isPressed = false
                            targetTiltX = 0f
                            targetTiltY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val nx = (targetTiltX + dragAmount.x / (size.width.coerceAtLeast(1) * 0.4f))
                                .coerceIn(-1f, 1f)
                            val ny = (targetTiltY + dragAmount.y / (size.height.coerceAtLeast(1) * 0.4f))
                                .coerceIn(-1f, 1f)
                            targetTiltX = nx
                            targetTiltY = ny
                        }
                    )
                }
                .testTag("about_sister_cover_artwork"),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(Res.drawable.laplayer_cover),
                contentDescription = strings.coverArtistSisterCredit,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (enableParallax) {
                            scaleX = 1.07f
                            scaleY = 1.07f
                            translationX = -smoothTiltX * (maxShiftPx * 0.65f)
                            translationY = -smoothTiltY * (maxShiftPx * 0.65f)
                        }
                    }
            )

            if (enableSheen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val centerX = size.width * (0.5f + smoothTiltX * 0.25f)
                            val centerY = size.height * (0.4f + smoothTiltY * 0.25f)
                            val softGloss = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.14f),
                                    Color.Transparent
                                ),
                                center = Offset(centerX, centerY),
                                radius = size.minDimension * 0.62f
                            )
                            onDrawBehind {
                                drawRect(brush = softGloss)
                            }
                        }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val titleBrush = if (enableSheen) {
            val p = sheenProgress.value
            Brush.linearGradient(
                colorStops = arrayOf(
                    (p - 0.25f).coerceIn(0f, 1f) to colors.textPrimary,
                    p.coerceIn(0f, 1f) to colors.accentCyan,
                    (p + 0.25f).coerceIn(0f, 1f) to colors.textPrimary
                )
            )
        } else {
            Brush.linearGradient(listOf(colors.textPrimary, colors.textPrimary))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = strings.appTitle,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    brush = titleBrush,
                    fontSize = 22.sp
                )
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.primary.copy(alpha = 0.16f))
                    .border(1.dp, colors.primary.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = "v$versionName",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                )
            }
        }

        if (showInteractiveHint && enableParallax) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.interactiveArtworkHint,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = colors.textTertiary,
                    fontSize = 11.sp
                )
            )
        }
    }
}

@Composable
fun SisterAuthorCreditBadge(
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(18.dp))
            .testTag("about_sister_author_badge"),
        shape = RoundedCornerShape(18.dp),
        backgroundColor = colors.primary.copy(alpha = 0.10f),
        border = colors.glowBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.secondary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Brush,
                            contentDescription = null,
                            tint = colors.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = strings.coverArtistRoleLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.textTertiary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = strings.coverArtistSisterCredit,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = colors.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.coverArtistOpenHint,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.accentCyan,
                                fontSize = 11.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
        }
    }
}
