package com.example.presentation.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.consume
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.CameraCutoutPosition
import com.example.domain.model.Track
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

private data class LiquidDroplet(
    val id: Long,
    val startXOffset: Float, // relative to drop center
    val progress: Animatable<Float, AnimationVector1D> = Animatable(0f),
    val sizePx: Float,
    val maxFallDistancePx: Float
)

@Composable
fun DynamicDropOverlay(
    currentTrack: Track?,
    isPlaying: Boolean,
    cameraPosition: CameraCutoutPosition,
    adaptiveColor: Color? = null,
    volume: Float = 0.85f,
    onTogglePlayPause: () -> Unit,
    onPlayNext: () -> Unit,
    onPlayPrevious: () -> Unit,
    onVolumeDelta: (Float) -> Float = { (volume + it).coerceIn(0f, 1f) },
    onOpenFullPlayer: () -> Unit,
    onExpandedChanged: (Boolean) -> Unit = {},
    strings: AppStrings? = null,
    modifier: Modifier = Modifier
) {
    if (currentTrack == null) return

    val colors = LocalLiquidColors.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    var isExpanded by remember { mutableStateOf(false) }
    var displayedVolume by remember(volume) { mutableFloatStateOf(volume.coerceIn(0f, 1f)) }
    var isVolumeHudVisible by remember { mutableStateOf(false) }
    var volumeHudTick by remember { mutableIntStateOf(0) }

    // Auto-collapse after 5 seconds of inactivity when expanded
    LaunchedEffect(isExpanded) {
        if (isExpanded) {
            delay(5000L)
            isExpanded = false
            onExpandedChanged(false)
        }
    }

    // HarmonyOS 7 Spatial Physics: buoyant bubble inflation + 0.8f StiffnessMediumLow springs
    val targetWidth = if (isExpanded) 336.dp else 48.dp
    val targetHeight = if (isExpanded) 72.dp else 40.dp
    val targetCornerRadius = if (isExpanded) 32.dp else 24.dp

    val animatedWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "drop_w"
    )
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "drop_h"
    )
    val animatedRadius by animateDpAsState(
        targetValue = targetCornerRadius,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "drop_r"
    )
    val bubbleContentScale by animateFloatAsState(
        targetValue = if (isExpanded) 1f else 0.88f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "drop_bubble_inflate"
    )

    // Titanium liquid metal drag stretch, squash & center-snap physics
    val mercuryStretchX = remember { Animatable(1f) }
    val mercurySquashY = remember { Animatable(1f) }
    val mercuryTiltDeg = remember { Animatable(0f) }
    val mercurySheenShift = remember { Animatable(0f) }

    // Deeper spatial backdrop blur effect for API 31+
    val blurEffect = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                android.graphics.RenderEffect.createBlurEffect(
                    32f,
                    32f,
                    android.graphics.Shader.TileMode.CLAMP
                ).asComposeRenderEffect()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
    }

    LaunchedEffect(volume) {
        if (!isVolumeHudVisible) displayedVolume = volume.coerceIn(0f, 1f)
    }

    LaunchedEffect(volumeHudTick) {
        if (isVolumeHudVisible) {
            delay(1000L)
            isVolumeHudVisible = false
        }
    }

    // Droplet detachment particles system (only moving part when collapsed)
    val droplets = remember { mutableStateListOf<LiquidDroplet>() }

    LaunchedEffect(isPlaying, isExpanded) {
        if (!isPlaying || isExpanded) {
            droplets.clear()
            return@LaunchedEffect
        }
        var nextId = 0L
        while (isActive) {
            delay(Random.nextLong(2000L, 3400L))
            if (!isExpanded && isPlaying) {
                val droplet = LiquidDroplet(
                    id = nextId++,
                    startXOffset = Random.nextFloat() * 6f - 3f,
                    sizePx = Random.nextFloat() * 3f + 4f,
                    maxFallDistancePx = Random.nextFloat() * 35f + 45f
                )
                droplets.add(droplet)
                // Animate droplet falling with low-stiffness spring physics (zero linear tween)
                droplet.progress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessVeryLow)
                )
                droplets.remove(droplet)
            }
        }
    }

    val titaniumHighlight = Color(0xFFF2F5FA)
    val titaniumLight = Color(0xFFC4CCD9)
    val titaniumMid = Color(0xFF6B7484)
    val mutedAdaptiveTint = adaptiveColor?.let { lerp(titaniumMid, it, 0.24f) } ?: titaniumLight

    Box(
        modifier = modifier.wrapContentSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Falling micro-droplets Canvas - kept constantly in layout to eliminate layout re-measurement jitter
        Canvas(
            modifier = Modifier
                .width(animatedWidth)
                .height(if (isExpanded) animatedHeight else (animatedHeight + 48.dp))
        ) {
            if (!isExpanded && droplets.isNotEmpty()) {
                val centerX = size.width / 2f
                val bottomY = animatedHeight.toPx()

                droplets.forEach { droplet ->
                    val p = droplet.progress.value
                    if (p > 0f && p < 1f) {
                        val currentY = bottomY + (p * droplet.maxFallDistancePx)
                        val alpha = (1f - p).coerceIn(0f, 0.80f)
                        val radius = (droplet.sizePx * (1f - p * 0.45f)).coerceAtLeast(1.5f)

                        // Titanium silver ambient halo
                        drawCircle(
                            color = mutedAdaptiveTint.copy(alpha = alpha * 0.26f),
                            radius = radius * 1.65f,
                            center = Offset(centerX + droplet.startXOffset, currentY)
                        )
                        // Titanium liquid-metal droplet core
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    titaniumHighlight.copy(alpha = alpha),
                                    titaniumLight.copy(alpha = alpha * 0.88f),
                                    Color(0xFF28303D).copy(alpha = alpha * 0.72f)
                                ),
                                center = Offset(centerX + droplet.startXOffset - radius * 0.25f, currentY - radius * 0.25f),
                                radius = radius
                            ),
                            radius = radius,
                            center = Offset(centerX + droplet.startXOffset, currentY)
                        )
                    }
                }
            }
        }

        // Titanium Silver Liquid Metal Gradient with Muted Adaptive Tint
        val mercuryBackgroundBrush = Brush.linearGradient(
            colors = if (isExpanded) {
                listOf(
                    titaniumHighlight.copy(alpha = 0.20f),
                    mutedAdaptiveTint.copy(alpha = 0.24f),
                    Color(0xFF1F2633).copy(alpha = 0.78f),
                    Color(0xFF10141D).copy(alpha = 0.88f)
                )
            } else {
                listOf(
                    titaniumHighlight.copy(alpha = 0.28f),
                    mutedAdaptiveTint.copy(alpha = 0.28f),
                    Color(0xFF1C222D).copy(alpha = 0.84f),
                    Color(0xFF0D1017).copy(alpha = 0.92f)
                )
            },
            start = Offset.Zero,
            end = Offset(320f, 180f)
        )

        val dropInteraction = remember { MutableInteractionSource() }

        // Main Dynamic Drop Body (Titanium Silver Liquid Metal)
        Box(
            modifier = Modifier
                .width(animatedWidth)
                .height(animatedHeight)
                .graphicsLayer {
                    scaleX = mercuryStretchX.value
                    scaleY = mercurySquashY.value
                    rotationZ = mercuryTiltDeg.value
                }
                .harmonyElasticPress(interactionSource = dropInteraction, enabled = true, pressedScale = 0.95f)
                .shadow(
                    elevation = if (isExpanded) 16.dp else 8.dp,
                    shape = RoundedCornerShape(animatedRadius),
                    ambientColor = Color.Black.copy(alpha = 0.45f),
                    spotColor = Color.Black.copy(alpha = 0.65f)
                )
                .clip(RoundedCornerShape(animatedRadius))
                .then(
                    if (!isExpanded) {
                        Modifier.pointerInput(isExpanded, density) {
                            var totalX = 0f
                            var totalY = 0f
                            var gestureAxis = 0
                            val swipeThresholdPx = 16f * density

                            detectDragGestures(
                                onDragStart = {
                                    totalX = 0f
                                    totalY = 0f
                                    gestureAxis = 0
                                },
                                onDragEnd = {
                                    when {
                                        gestureAxis == 1 && totalX >= swipeThresholdPx -> onPlayPrevious()
                                        gestureAxis == 1 && totalX <= -swipeThresholdPx -> onPlayNext()
                                    }
                                    coroutineScope.launch {
                                        launch {
                                            mercuryStretchX.animateTo(
                                                1f,
                                                spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                        launch {
                                            mercurySquashY.animateTo(
                                                1f,
                                                spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                        launch {
                                            mercuryTiltDeg.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                        launch {
                                            mercurySheenShift.animateTo(
                                                0f,
                                                spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                    }
                                },
                                onDragCancel = {
                                    coroutineScope.launch {
                                        mercuryStretchX.animateTo(1f)
                                        mercurySquashY.animateTo(1f)
                                        mercuryTiltDeg.animateTo(0f)
                                        mercurySheenShift.animateTo(0f)
                                    }
                                }
                            ) { change, dragAmount ->
                                change.consume()
                                totalX += dragAmount.x
                                totalY += dragAmount.y

                                if (gestureAxis == 0 && maxOf(abs(totalX), abs(totalY)) >= swipeThresholdPx / 2f) {
                                    gestureAxis = if (abs(totalX) > abs(totalY)) 1 else 2
                                }

                                if (gestureAxis == 2) {
                                    val volumeDelta = (-dragAmount.y / density * 0.0035f)
                                    if (volumeDelta != 0f) {
                                        displayedVolume = onVolumeDelta(volumeDelta).coerceIn(0f, 1f)
                                        isVolumeHudVisible = true
                                        volumeHudTick += 1
                                    }
                                    val squash = if (dragAmount.y < 0f) 0.92f else 1.08f
                                    coroutineScope.launch {
                                        mercurySquashY.snapTo(squash)
                                    }
                                } else if (gestureAxis == 1) {
                                    val stretchX = 1f + (abs(dragAmount.x) / 14f).coerceIn(0f, 0.36f)
                                    coroutineScope.launch {
                                        mercuryStretchX.snapTo(stretchX)
                                        mercurySquashY.snapTo(1f / sqrt(stretchX))
                                        mercuryTiltDeg.snapTo((dragAmount.x * 0.55f).coerceIn(-12f, 12f))
                                        mercurySheenShift.snapTo((dragAmount.x / 24f).coerceIn(-1f, 1f))
                                    }
                                }
                            }
                        }
                    } else Modifier
                )
                .clickable(
                    interactionSource = dropInteraction,
                    indication = null
                ) {
                    isExpanded = !isExpanded
                    onExpandedChanged(isExpanded)
                }
                .background(mercuryBackgroundBrush)
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(animatedRadius)
                )
                .testTag("dynamic_drop_widget"),
            contentAlignment = Alignment.Center
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurEffect != null) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(RoundedCornerShape(animatedRadius))
                        .graphicsLayer {
                            renderEffect = blurEffect
                        }
                        .background(titaniumLight.copy(alpha = 0.05f))
                )
            }

            // Specular Liquid-Metal Titanium Sheen & Anisotropic Reflection (shifts during drag)
            Canvas(modifier = Modifier.matchParentSize()) {
                val highlightW = size.width * if (isExpanded) 0.68f else 0.58f
                val highlightH = 2.dp.toPx()
                val shiftPx = mercurySheenShift.value * (size.width * 0.16f)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color.White.copy(alpha = 0f),
                            titaniumHighlight.copy(alpha = 0.72f),
                            mutedAdaptiveTint.copy(alpha = 0.36f),
                            Color.White.copy(alpha = 0f)
                        )
                    ),
                    topLeft = Offset(((size.width - highlightW) / 2f + shiftPx).coerceIn(0f, (size.width - highlightW).coerceAtLeast(0f)), 2.dp.toPx()),
                    size = Size(highlightW, highlightH),
                    cornerRadius = CornerRadius(highlightH / 2f, highlightH / 2f)
                )

                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            titaniumHighlight.copy(alpha = 0.18f),
                            mutedAdaptiveTint.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * (0.35f + mercurySheenShift.value * 0.18f), size.height * 0.28f),
                        radius = size.width * 0.72f
                    ),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(animatedRadius.toPx(), animatedRadius.toPx())
                )
            }

            if (!isExpanded) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = strings?.playingLabel ?: "Playing",
                        tint = titaniumHighlight,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                // 2. EXPANDED STATE: Bubble-inflated Mini-Player Controls
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = bubbleContentScale
                            scaleY = bubbleContentScale
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Album Art Thumbnail (Clickable to open full player)
                    val artInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .harmonyElasticPress(interactionSource = artInteraction, pressedScale = 0.95f)
                            .clip(CircleShape)
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                            .clickable(
                                interactionSource = artInteraction,
                                indication = null
                            ) {
                                onOpenFullPlayer()
                            }
                            .testTag("dynamic_drop_art_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        CoverArtwork(
                            track = currentTrack,
                            modifier = Modifier.fillMaxSize(),
                            shape = CircleShape,
                            showGlassGloss = false,
                            isRotatingVinyl = isPlaying,
                            isPlaying = isPlaying
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Title & Artist Info (Clickable to open full player)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .harmonyElasticPress(pressedScale = 0.95f)
                            .clickable { onOpenFullPlayer() },
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = currentTrack.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = titaniumHighlight
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentTrack.artist,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = titaniumLight.copy(alpha = 0.78f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Media Controls with 0.95f elastic compression
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val prevInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = onPlayPrevious,
                            interactionSource = prevInteraction,
                            modifier = Modifier
                                .size(36.dp)
                                .harmonyElasticPress(interactionSource = prevInteraction, pressedScale = 0.95f)
                                .testTag("dynamic_drop_prev_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipPrevious,
                                contentDescription = strings?.previousLabel ?: "Previous",
                                tint = titaniumHighlight.copy(alpha = 0.92f),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        val playInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .harmonyElasticPress(interactionSource = playInteraction, pressedScale = 0.95f)
                                .shadow(6.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.45f), spotColor = Color.Black)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(titaniumHighlight, titaniumLight)
                                    )
                                )
                                .clickable(
                                    interactionSource = playInteraction,
                                    indication = null
                                ) { onTogglePlayPause() }
                                .testTag("dynamic_drop_play_pause_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            MorphingPlayPauseIcon(
                                isPlaying = isPlaying,
                                tint = Color(0xFF0E121A),
                                contentDescription = if (isPlaying) (strings?.pauseLabel ?: "Pause") else (strings?.playLabel ?: "Play"),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        val nextInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = onPlayNext,
                            interactionSource = nextInteraction,
                            modifier = Modifier
                                .size(36.dp)
                                .harmonyElasticPress(interactionSource = nextInteraction, pressedScale = 0.95f)
                                .testTag("dynamic_drop_next_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = strings?.nextLabel ?: "Next",
                                tint = titaniumHighlight.copy(alpha = 0.92f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = isVolumeHudVisible && !isExpanded,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = animatedHeight + 4.dp)
                ) {
                    Text(
                        text = "${(displayedVolume * 100).roundToInt()}%",
                        color = titaniumHighlight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xDD10141D))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("dynamic_drop_volume_hud")
                    )
                }
            }
        }
    }
}
