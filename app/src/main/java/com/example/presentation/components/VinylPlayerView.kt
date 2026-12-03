package com.example.presentation.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.domain.model.Track
import com.example.domain.performance.DevicePerformanceTier
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalCulturalStyle
import com.example.presentation.theme.LocalLiquidColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Interactive, floating physics-based vinyl turntable for LAPlayer 3.0.
 * - Zero box/card wrapper in Vinyl mode: floats directly on the blurred background with soft drop shadow
 * - Obsidian multi-grooved LP disc with 44 concentric micro-grooves + deadwax run-out band
 * - Interactive DJ circular scratching on the vinyl disc to seek forward/backward
 * - Draggable tonearm / needle (left = seek backward, right = seek forward)
 * - Dual rotating curved glossy reflection shimmer
 * - Framed album center label with brushed metallic clamp & brass spindle pin
 * - Realistic curved brushed-metal S-tonearm with counterweight, gimbal, angled headshell & needle
 */
@Composable
fun VinylPlayerView(
    track: Track?,
    isPlaying: Boolean,
    isVinylMode: Boolean,
    onToggleVinylMode: () -> Unit,
    currentPositionMs: Long = 0L,
    durationMs: Long = 0L,
    onSeek: (Long) -> Unit = {},
    strings: AppStrings? = null,
    modifier: Modifier = Modifier,
    positionMsProvider: (() -> Long)? = null
) {
    val liquidColors = LocalLiquidColors.current
    val culturalStyle = LocalCulturalStyle.current
    val perfProfile = LocalPerformanceProfile.current
    val context = LocalContext.current

    val coroutineScope = rememberCoroutineScope()

    // Physics-based continuous angle & velocity with inertia (read in draw/graphicsLayer only)
    val currentAngleState = remember { mutableFloatStateOf(0f) }
    val angularSpeedState = remember { mutableFloatStateOf(0f) } // degrees per second
    var isUserScrubbing by remember { mutableStateOf(false) }
    var isTonearmHeld by remember { mutableStateOf(false) }
    var scrubPreviewMs by remember { mutableLongStateOf(0L) }
    var turntableSize by remember { mutableStateOf(IntSize.Zero) }
    val tonearmMomentumAnim = remember { Animatable(0f) }
    var coastJob by remember { mutableStateOf<Job?>(null) }

    val latestPositionMs by rememberUpdatedState(positionMsProvider?.invoke() ?: currentPositionMs)
    val latestDurationMs by rememberUpdatedState(durationMs)
    val latestOnSeek by rememberUpdatedState(onSeek)

    val targetSpeed = if (isPlaying && isVinylMode && !isUserScrubbing) 168f else 0f // ~28-33 RPM smooth visual speed

    // Platter motor spin-up from 0 -> full speed with rotational inertia and clean idle stop
    LaunchedEffect(isPlaying, isVinylMode, isUserScrubbing) {
        if ((!isPlaying || !isVinylMode) && (isUserScrubbing || angularSpeedState.floatValue <= 0.05f)) {
            return@LaunchedEffect
        }
        var lastTimeNanos = 0L
        while (isActive) {
            var settled = false
            withFrameNanos { frameTimeNanos ->
                if (lastTimeNanos != 0L && !isUserScrubbing) {
                    val dt = ((frameTimeNanos - lastTimeNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    var speed = angularSpeedState.floatValue
                    if (isPlaying && isVinylMode) {
                        speed += (targetSpeed - speed) * (dt * 2.15f)
                    } else {
                        speed *= (1f - (dt * 1.45f)).coerceIn(0f, 1f)
                        if (speed < 0.35f) {
                            speed = 0f
                            settled = true
                        }
                    }
                    angularSpeedState.floatValue = speed
                    if (speed > 0f) {
                        currentAngleState.floatValue = (currentAngleState.floatValue + (speed * dt)) % 360f
                    }
                }
                lastTimeNanos = frameTimeNanos
            }
            if (settled) break
        }
    }

    // Physical needle-drop bounce impulse when Play starts in Vinyl mode
    val tonearmDropBounce = remember { Animatable(0f) }
    var wasPlayingVinyl by remember { mutableStateOf(isPlaying && isVinylMode) }
    LaunchedEffect(isPlaying, isVinylMode) {
        val activeNow = isPlaying && isVinylMode
        if (activeNow && !wasPlayingVinyl) {
            tonearmDropBounce.snapTo(-2.6f)
            tonearmDropBounce.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.46f,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        wasPlayingVinyl = activeNow
    }

    // Tonearm cueing: resting off-disc (-14°) -> tracks groove dynamically (15° outer -> 33° inner)
    val effectivePosMs = if (isUserScrubbing) scrubPreviewMs else (positionMsProvider?.invoke() ?: currentPositionMs)
    val progressFraction = if (durationMs > 0L) {
        (effectivePosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val tonearmTargetAngle = if (isVinylMode && (isPlaying || isUserScrubbing)) {
        15f + progressFraction * 18f
    } else {
        -14f
    }

    // Physical mass lag behind finger while dragging the weighted tonearm
    var tonearmDragLagTarget by remember { mutableFloatStateOf(0f) }
    val tonearmDragLag by animateFloatAsState(
        targetValue = if (isTonearmHeld) tonearmDragLagTarget else 0f,
        animationSpec = spring(
            dampingRatio = if (isTonearmHeld) 0.72f else 0.68f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tonearm_drag_lag"
    )

    // Weighted physical tonearm pivot with viscous drag inertia & damped spring snap
    val tonearmAngleBase by animateFloatAsState(
        targetValue = tonearmTargetAngle + if (isTonearmHeld) tonearmDragLag else 0f,
        animationSpec = spring(
            dampingRatio = when {
                isTonearmHeld -> 0.72f
                isPlaying && isVinylMode -> 0.64f
                else -> 0.8f
            },
            stiffness = if (isTonearmHeld) Spring.StiffnessLow else Spring.StiffnessMediumLow
        ),
        label = "tonearm_angle"
    )
    val tonearmAngle = tonearmAngleBase + tonearmDropBounce.value

    // Physical lift-on-grab and damped groove seating (0f = parked, 0.42f = held in hand, 1f = seated)
    val tonearmTargetElevation = when {
        !isVinylMode -> 0f
        isTonearmHeld -> 0.42f
        isPlaying || isUserScrubbing -> 1f
        else -> 0f
    }
    val tonearmElevationBase by animateFloatAsState(
        targetValue = tonearmTargetElevation,
        animationSpec = spring(
            dampingRatio = if (isPlaying) 0.56f else 0.8f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tonearm_elevation"
    )
    val tonearmElevation = (tonearmElevationBase - tonearmDropBounce.value * 0.08f).coerceIn(0f, 1.15f)

    // Smooth cross-transition between Cover Mode and Vinyl Mode (HarmonyOS 7 springs)
    val transition = updateTransition(targetState = isVinylMode, label = "vinyl_transition")

    val coverScale by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow) },
        label = "cover_scale"
    ) { if (it) 0.74f else 1f }

    val coverAlpha by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow) },
        label = "cover_alpha"
    ) { if (it) 0f else 1f }

    val vinylScale by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow) },
        label = "vinyl_scale"
    ) { if (it) 1f else 0.84f }

    val vinylAlpha by transition.animateFloat(
        transitionSpec = { spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow) },
        label = "vinyl_alpha"
    ) { if (it) 1f else 0f }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { turntableSize = it },
        contentAlignment = Alignment.Center
    ) {
        // --- FLOATING PREMIUM VINYL MODE (NO WHITE BOX / CARD) ---
        if (vinylAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .scale(vinylScale)
                    .alpha(vinylAlpha)
                    .testTag("vinyl_disc_scratch_surface")
                    .pointerInput(isVinylMode) {
                        if (!isVinylMode) return@pointerInput
                        var lastAngleRad = 0.0
                        var accumulatedPosMs = 0L
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                coastJob?.cancel()
                                isTonearmHeld = false
                                isUserScrubbing = true
                                accumulatedPosMs = latestPositionMs
                                scrubPreviewMs = accumulatedPosMs
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                lastAngleRad = atan2(
                                    (startOffset.y - cy).toDouble(),
                                    (startOffset.x - cx).toDouble()
                                )
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val cx = size.width / 2f
                                val cy = size.height / 2f
                                val newAngleRad = atan2(
                                    (change.position.y - cy).toDouble(),
                                    (change.position.x - cx).toDouble()
                                )
                                var deltaRad = newAngleRad - lastAngleRad
                                while (deltaRad > PI) deltaRad -= 2.0 * PI
                                while (deltaRad < -PI) deltaRad += 2.0 * PI
                                lastAngleRad = newAngleRad

                                val deltaDeg = Math.toDegrees(deltaRad).toFloat()
                                currentAngleState.floatValue = ((currentAngleState.floatValue + deltaDeg) % 360f + 360f) % 360f

                                val maxDur = latestDurationMs.coerceAtLeast(1L)
                                val msPerRevolution = maxOf(16_000.0, maxDur * 0.14)
                                val deltaMs = ((deltaRad / (2.0 * PI)) * msPerRevolution).toLong()
                                accumulatedPosMs = (accumulatedPosMs + deltaMs).coerceIn(0L, maxDur)
                                scrubPreviewMs = accumulatedPosMs
                                latestOnSeek(accumulatedPosMs)
                            },
                            onDragEnd = { isUserScrubbing = false },
                            onDragCancel = { isUserScrubbing = false }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val wPx = size.width.roundToInt().coerceAtLeast(1)
                            val hPx = size.height.roundToInt().coerceAtLeast(1)
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val maxRadius = size.minDimension / 2f
                            val platterRadius = maxRadius * 0.91f
                            val vinylRadius = platterRadius * 0.93f
                            val glowColor = culturalStyle.glowColor
                            val grooveCount = if (perfProfile.tier == DevicePerformanceTier.LITE) 22 else 44

                            // Bake static obsidian vinyl disc, alloy platter & 44 grooves once per layout size
                            val discBitmap = ImageBitmap(wPx, hPx, ImageBitmapConfig.Argb8888)
                            val canvasDrawScope = CanvasDrawScope()
                            canvasDrawScope.draw(
                                density = this,
                                layoutDirection = layoutDirection,
                                canvas = ComposeCanvas(discBitmap),
                                size = size
                            ) {
                                // 1. Subtle Radial Ambient Drop Shadow
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.Black.copy(alpha = 0.65f),
                                            Color.Black.copy(alpha = 0.35f),
                                            glowColor.copy(alpha = 0.14f),
                                            Color.Transparent
                                        ),
                                        center = Offset(center.x, center.y + 8.dp.toPx()),
                                        radius = maxRadius
                                    ),
                                    radius = maxRadius,
                                    center = Offset(center.x, center.y + 8.dp.toPx())
                                )

                                // 2. Slim Brushed Dark-Alloy Platter Rim
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(Color(0xFF2B2B34), Color(0xFF191920), Color(0xFF0E0E14)),
                                        center = center,
                                        radius = platterRadius
                                    ),
                                    radius = platterRadius,
                                    center = center
                                )
                                drawCircle(
                                    brush = Brush.sweepGradient(
                                        listOf(
                                            Color(0xFF7B7B8A),
                                            Color(0xFF32323D),
                                            Color(0xFFA0A0B0),
                                            Color(0xFF282832),
                                            Color(0xFF7B7B8A)
                                        ),
                                        center = center
                                    ),
                                    radius = platterRadius,
                                    center = center,
                                    style = Stroke(width = 1.6.dp.toPx())
                                )

                                // 3. Obsidian 180g Vinyl Record Disc
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFF17171D),
                                            Color(0xFF0B0B0F),
                                            Color(0xFF050508),
                                            Color(0xFF121218)
                                        ),
                                        center = center,
                                        radius = vinylRadius
                                    ),
                                    radius = vinylRadius,
                                    center = center
                                )
                                drawCircle(
                                    color = Color(0xFF2E2E39),
                                    radius = vinylRadius - 1.dp.toPx(),
                                    center = center,
                                    style = Stroke(width = 2.dp.toPx())
                                )

                                // 4. Dense Concentric Micro-Grooves + Deadwax Run-out Zone
                                val deadWaxOuter = vinylRadius * 0.455f
                                val grooveStart = vinylRadius * 0.465f
                                val grooveEnd = vinylRadius * 0.955f
                                val step = (grooveEnd - grooveStart) / grooveCount
                                drawCircle(color = Color(0xFF16161D), radius = deadWaxOuter, center = center)
                                drawCircle(
                                    color = Color(0xFF3E3E4D).copy(alpha = 0.55f),
                                    radius = vinylRadius * 0.43f,
                                    center = center,
                                    style = Stroke(width = 0.9.dp.toPx())
                                )
                                val gapStroke = Stroke(width = 1.15.dp.toPx())
                                val evenStroke = Stroke(width = 0.55.dp.toPx())
                                for (i in 0 until grooveCount) {
                                    val r = grooveStart + i * step
                                    val isTrackGap = (i % 7 == 0)
                                    val grooveColor = when {
                                        isTrackGap -> Color(0xFF484858).copy(alpha = 0.52f)
                                        i % 2 == 0 -> Color(0xFF2C2C38).copy(alpha = 0.46f)
                                        else -> Color(0xFF1F1F28).copy(alpha = 0.35f)
                                    }
                                    drawCircle(
                                        color = grooveColor,
                                        radius = r,
                                        center = center,
                                        style = if (isTrackGap) gapStroke else evenStroke
                                    )
                                }

                                // Fixed curved studio glass reflection arc
                                val arcPadding = vinylRadius * 0.14f
                                val arcSize = Size((vinylRadius - arcPadding) * 2f, (vinylRadius - arcPadding) * 2f)
                                val arcTopLeft = Offset(center.x - (vinylRadius - arcPadding), center.y - (vinylRadius - arcPadding))
                                drawArc(
                                    brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.28f), Color.Transparent)),
                                    startAngle = 205f,
                                    sweepAngle = 58f,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                                )
                                drawArc(
                                    brush = Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.18f))),
                                    startAngle = 25f,
                                    sweepAngle = 48f,
                                    useCenter = false,
                                    topLeft = arcTopLeft,
                                    size = arcSize,
                                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }

                            // Precompute strobe coordinates & shimmer sweep brush once
                            val dotCount = if (perfProfile.tier == DevicePerformanceTier.LITE) 36 else 60
                            val strobeR = platterRadius * 0.972f
                            val strobeDots = Array(dotCount) { i ->
                                val rad = Math.toRadians(i * (360.0 / dotCount))
                                Offset(
                                    (center.x + strobeR * cos(rad)).toFloat(),
                                    (center.y + strobeR * sin(rad)).toFloat()
                                )
                            }
                            val strobeDotRadius = 1.15.dp.toPx()
                            val evenDotColor = Color(0xFFD6D6E2).copy(alpha = 0.72f)
                            val oddDotColor = Color(0xFF8C8C9B).copy(alpha = 0.45f)
                            val shimmerBrush = Brush.sweepGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.14f),
                                    Color(0xFFE6ECFF).copy(alpha = 0.22f),
                                    Color.White.copy(alpha = 0.08f),
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.White.copy(alpha = 0.14f),
                                    glowColor.copy(alpha = 0.10f),
                                    Color.Transparent,
                                    Color.Transparent
                                ),
                                center = center
                            )

                            onDrawBehind {
                                drawImage(
                                    image = discBitmap,
                                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                                )
                                val angle = currentAngleState.floatValue
                                rotate(degrees = angle, pivot = center) {
                                    for (i in strobeDots.indices) {
                                        drawCircle(
                                            color = if (i % 2 == 0) evenDotColor else oddDotColor,
                                            radius = strobeDotRadius,
                                            center = strobeDots[i]
                                        )
                                    }
                                }
                                rotate(degrees = angle * 0.55f, pivot = center) {
                                    drawCircle(
                                        brush = shimmerBrush,
                                        radius = vinylRadius * 0.97f,
                                        center = center
                                    )
                                }
                            }
                        }
                )

                // 6. Framed Vinyl Center Label (Rotates Smoothly on GPU Layer without recomposition)
                val labelShadowMod = if (perfProfile.enableCardShadows) {
                    Modifier.shadow(10.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
                } else Modifier
                Box(
                    modifier = Modifier
                        .fillMaxSize(0.35f)
                        .graphicsLayer { rotationZ = currentAngleState.floatValue }
                        .then(labelShadowMod)
                        .clip(CircleShape)
                        .background(liquidColors.surface)
                        .border(2.5.dp, Color(0xFFD6B56E).copy(alpha = 0.72f), CircleShape)
                        .padding(3.dp)
                        .clip(CircleShape)
                        .border(1.dp, Color(0xFF282832), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!track?.albumArtUri.isNullOrBlank()) {
                        Image(
                            painter = rememberAsyncImagePainter(
                                ImageRequest.Builder(context)
                                    .data(track?.albumArtUri)
                                    .size(256)
                                    .crossfade(true)
                                    .build()
                            ),
                            contentDescription = strings?.vinylLabel ?: "Vinyl Label",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = rememberAsyncImagePainter(
                                ImageRequest.Builder(context)
                                    .data(com.example.R.drawable.ic_liquid_audio_logo)
                                    .size(256)
                                    .build()
                            ),
                            contentDescription = strings?.vinylLabel ?: "Vinyl Label",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    // Glossy print sheen on center label
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.22f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.25f)
                                    )
                                )
                            )
                    )

                    // Center Metallic Record Clamp & Brass Spindle Pin
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(Color(0xFFF2F2FA), Color(0xFF8C8C9A), Color(0xFF25252E))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color(0xFFFFE588), Color(0xFFB8861E), Color(0xFF4F3809))
                                    )
                                )
                                .border(0.8.dp, Color.White.copy(alpha = 0.75f), CircleShape)
                        )
                    }
                }

                // 7. Realistic Curved Metallic Tonearm Assembly (Floating Over Disc Corner)
                val tonearmShadowPath = remember { Path() }
                val tonearmShaftPath = remember { Path() }
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val pivotX = size.width * 0.875f
                    val pivotY = size.height * 0.145f
                    val armSpan = size.width * 0.56f

                    // Gimbal Mount Base Shadow
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent),
                            center = Offset(pivotX, pivotY + 6.dp.toPx()),
                            radius = 27.dp.toPx()
                        ),
                        radius = 27.dp.toPx(),
                        center = Offset(pivotX, pivotY + 6.dp.toPx())
                    )

                    // Gimbal Outer Bezel Ring
                    drawCircle(
                        brush = Brush.linearGradient(
                            listOf(Color(0xFFF0F0FA), Color(0xFF9898A6), Color(0xFF30303A)),
                            start = Offset(pivotX - 20.dp.toPx(), pivotY - 20.dp.toPx()),
                            end = Offset(pivotX + 20.dp.toPx(), pivotY + 20.dp.toPx())
                        ),
                        radius = 20.dp.toPx(),
                        center = Offset(pivotX, pivotY)
                    )
                    drawCircle(
                        color = Color(0xFF1D1D24),
                        radius = 13.5.dp.toPx(),
                        center = Offset(pivotX, pivotY)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFFDADAE6), Color(0xFF6B6B78)),
                            center = Offset(pivotX, pivotY),
                            radius = 7.dp.toPx()
                        ),
                        radius = 7.dp.toPx(),
                        center = Offset(pivotX, pivotY)
                    )
                    // Anti-skate indicator dot
                    drawCircle(
                        color = culturalStyle.primaryAccent,
                        radius = 2.dp.toPx(),
                        center = Offset(pivotX - 9.dp.toPx(), pivotY - 5.dp.toPx())
                    )

                    // Tonearm Rest Cradle
                    val restX = pivotX - 7.dp.toPx()
                    val restY = pivotY + 38.dp.toPx()
                    drawCircle(
                        color = Color(0xFF525260),
                        radius = 4.dp.toPx(),
                        center = Offset(restX, restY)
                    )

                    // Articulated Rotating S-Curved Tonearm
                    rotate(degrees = tonearmAngle, pivot = Offset(pivotX, pivotY)) {
                        val endX = pivotX - armSpan * 0.72f
                        val endY = pivotY + armSpan * 0.79f
                        val c1X = pivotX - armSpan * 0.16f
                        val c1Y = pivotY + armSpan * 0.34f
                        val c2X = pivotX - armSpan * 0.36f
                        val c2Y = pivotY + armSpan * 0.65f

                        // Brushed Rear Counterweight Cylinder
                        val cwX = pivotX + 14.dp.toPx()
                        val cwY = pivotY - 13.dp.toPx()
                        rotate(degrees = -42f, pivot = Offset(cwX, cwY)) {
                            // Counterweight shadow
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.42f),
                                topLeft = Offset(cwX - 10.dp.toPx(), cwY - 5.dp.toPx()),
                                size = Size(20.dp.toPx(), 15.dp.toPx()),
                                cornerRadius = CornerRadius(3.5.dp.toPx())
                            )
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    listOf(Color(0xFFF4F4FC), Color(0xFFA0A0B0), Color(0xFF3E3E48)),
                                    startY = cwY - 7.5.dp.toPx(),
                                    endY = cwY + 7.5.dp.toPx()
                                ),
                                topLeft = Offset(cwX - 10.dp.toPx(), cwY - 7.5.dp.toPx()),
                                size = Size(20.dp.toPx(), 15.dp.toPx()),
                                cornerRadius = CornerRadius(3.5.dp.toPx())
                            )
                            // Tracking force gauge ring
                            drawLine(
                                color = Color(0xFF1F1F26),
                                start = Offset(cwX - 2.dp.toPx(), cwY - 7.5.dp.toPx()),
                                end = Offset(cwX - 2.dp.toPx(), cwY + 7.5.dp.toPx()),
                                strokeWidth = 2.dp.toPx()
                            )
                        }

                        // Shadow offset reacts to needle elevation (closer when seated on vinyl)
                        val shadowDy = (8f - (tonearmElevation * 4.5f)).dp.toPx()
                        val shadowDx = (3f - (tonearmElevation * 1.5f)).dp.toPx()

                        tonearmShadowPath.reset()
                        tonearmShadowPath.moveTo(pivotX + shadowDx, pivotY + shadowDy)
                        tonearmShadowPath.cubicTo(
                            c1X + shadowDx, c1Y + shadowDy,
                            c2X + shadowDx, c2Y + shadowDy,
                            endX + shadowDx, endY + shadowDy
                        )
                        drawPath(
                            path = tonearmShadowPath,
                            color = Color.Black.copy(alpha = 0.40f),
                            style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                        )

                        // Metallic Curved S-Arm Shaft
                        tonearmShaftPath.reset()
                        tonearmShaftPath.moveTo(pivotX, pivotY)
                        tonearmShaftPath.cubicTo(c1X, c1Y, c2X, c2Y, endX, endY)
                        // Dark base bevel under tube
                        drawPath(
                            path = tonearmShaftPath,
                            color = Color(0xFF3A3A46),
                            style = Stroke(width = 5.6.dp.toPx(), cap = StrokeCap.Round)
                        )
                        // Brushed steel gradient body
                        drawPath(
                            path = tonearmShaftPath,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFF8F8FF),
                                    Color(0xFFC2C2CE),
                                    Color(0xFF7D7D8C),
                                    Color(0xFFDADAE6)
                                ),
                                start = Offset(pivotX, pivotY),
                                end = Offset(endX, endY)
                            ),
                            style = Stroke(width = 4.4.dp.toPx(), cap = StrokeCap.Round)
                        )
                        // Crisp specular highlight ridge along the tube
                        drawPath(
                            path = tonearmShaftPath,
                            color = Color.White.copy(alpha = 0.55f),
                            style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
                        )

                        // Angled Matte-Black & Chrome Headshell
                        rotate(degrees = 26f, pivot = Offset(endX, endY)) {
                            // Headshell shadow
                            drawRoundRect(
                                color = Color.Black.copy(alpha = 0.45f),
                                topLeft = Offset(endX - 13.dp.toPx() + shadowDx * 0.6f, endY - 5.dp.toPx() + shadowDy * 0.6f),
                                size = Size(24.dp.toPx(), 13.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            // Finger lift lever
                            drawLine(
                                color = Color(0xFFE0E0EC),
                                start = Offset(endX - 4.dp.toPx(), endY - 5.dp.toPx()),
                                end = Offset(endX - 12.dp.toPx(), endY - 12.dp.toPx()),
                                strokeWidth = 1.8.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            // Cartridge / Headshell body
                            drawRoundRect(
                                brush = Brush.linearGradient(
                                    listOf(Color(0xFF2B2B34), Color(0xFF14141A)),
                                    start = Offset(endX - 13.dp.toPx(), endY - 5.dp.toPx()),
                                    end = Offset(endX + 11.dp.toPx(), endY + 8.dp.toPx())
                                ),
                                topLeft = Offset(endX - 13.dp.toPx(), endY - 5.dp.toPx()),
                                size = Size(24.dp.toPx(), 13.dp.toPx()),
                                cornerRadius = CornerRadius(3.dp.toPx())
                            )
                            // Gold cartridge badge pins
                            drawCircle(
                                color = Color(0xFFFFD54F),
                                radius = 1.7.dp.toPx(),
                                center = Offset(endX + 4.dp.toPx(), endY + 1.5.dp.toPx())
                            )

                            // Tapered Brass Cantilever & Precision Diamond Stylus Needle
                            val needleBase = Offset(endX - 10.dp.toPx(), endY + 5.dp.toPx())
                            val needleTip = Offset(endX - 16.dp.toPx(), endY + 11.dp.toPx())
                            drawLine(
                                color = Color(0xFFE2E2EC),
                                start = needleBase,
                                end = needleTip,
                                strokeWidth = 1.4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = Color(0xFFFFF8E1),
                                radius = 1.5.dp.toPx(),
                                center = needleTip
                            )

                            // Pin-point Optical Groove Glow when actively playing or scrubbing
                            if ((isPlaying || isUserScrubbing) && tonearmElevation > 0.55f) {
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(culturalStyle.glowColor.copy(alpha = 0.85f), Color.Transparent),
                                        center = needleTip,
                                        radius = 7.dp.toPx()
                                    ),
                                    radius = 7.dp.toPx(),
                                    center = needleTip
                                )
                            }
                        }
                    }
                }

                // 8. Interactive Tonearm & Needle Drag Handle (Left = backward, Right = forward)
                if (isVinylMode && turntableSize.width > 0 && turntableSize.height > 0) {
                    val w = turntableSize.width.toFloat()
                    val h = turntableSize.height.toFloat()
                    val pivotX = w * 0.875f
                    val pivotY = h * 0.145f
                    val armSpan = w * 0.56f
                    val dx0 = -armSpan * 0.72f
                    val dy0 = armSpan * 0.79f
                    val rad = Math.toRadians(tonearmAngle.toDouble())
                    val needleX = (pivotX + (dx0 * cos(rad) - dy0 * sin(rad))).toFloat()
                    val needleY = (pivotY + (dx0 * sin(rad) + dy0 * cos(rad))).toFloat()

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset {
                                val halfHandle = 52.dp.toPx()
                                IntOffset(
                                    (needleX - halfHandle).roundToInt().coerceIn(0, (turntableSize.width - 104).coerceAtLeast(0)),
                                    (needleY - halfHandle).roundToInt().coerceIn(0, (turntableSize.height - 104).coerceAtLeast(0))
                                )
                            }
                            .size(104.dp)
                            .testTag("vinyl_needle_drag_handle")
                            .pointerInput(isVinylMode) {
                                if (!isVinylMode) return@pointerInput
                                val velocityTracker = VelocityTracker()
                                var accumulatedPosMs = 0L
                                detectDragGestures(
                                    onDragStart = {
                                        coastJob?.cancel()
                                        velocityTracker.resetTracking()
                                        tonearmDragLagTarget = 0f
                                        isTonearmHeld = true
                                        isUserScrubbing = true
                                        accumulatedPosMs = latestPositionMs
                                        scrubPreviewMs = accumulatedPosMs
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                                        // Trailing rotational inertia: tonearm slightly lags behind fast finger movement
                                        val lagImpulse = (-dragAmount.x * 0.24f).coerceIn(-6.5f, 6.5f)
                                        tonearmDragLagTarget = (tonearmDragLagTarget * 0.55f + lagImpulse * 0.45f)
                                            .coerceIn(-6.5f, 6.5f)
                                        val maxDur = latestDurationMs.coerceAtLeast(1L)
                                        val spanPx = (turntableSize.width * 0.56f).coerceAtLeast(140f)
                                        val deltaMs = ((dragAmount.x / spanPx) * maxDur.toDouble()).toLong()
                                        accumulatedPosMs = (accumulatedPosMs + deltaMs).coerceIn(0L, maxDur)
                                        scrubPreviewMs = accumulatedPosMs
                                        latestOnSeek(accumulatedPosMs)
                                    },
                                    onDragEnd = {
                                        tonearmDragLagTarget = 0f
                                        isTonearmHeld = false
                                        coroutineScope.launch {
                                            tonearmDropBounce.snapTo(-1.8f)
                                            tonearmDropBounce.animateTo(
                                                targetValue = 0f,
                                                animationSpec = spring(
                                                    dampingRatio = 0.62f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                )
                                            )
                                        }
                                        val vx = velocityTracker.calculateVelocity().x.coerceIn(-2400f, 2400f)
                                        val maxDur = latestDurationMs.coerceAtLeast(1L)
                                        val spanPx = (turntableSize.width * 0.56f).coerceAtLeast(140f)
                                        if (abs(vx) > 90f && maxDur > 1L) {
                                            coastJob?.cancel()
                                            coastJob = coroutineScope.launch {
                                                var prevX = 0f
                                                tonearmMomentumAnim.snapTo(0f)
                                                try {
                                                    tonearmMomentumAnim.animateDecay(
                                                        initialVelocity = vx * 0.35f,
                                                        animationSpec = exponentialDecay(frictionMultiplier = 2.8f)
                                                    ) {
                                                        val stepDx = value - prevX
                                                        prevX = value
                                                        val deltaMs = ((stepDx / spanPx) * maxDur.toDouble()).toLong()
                                                        if (deltaMs != 0L) {
                                                            accumulatedPosMs = (accumulatedPosMs + deltaMs).coerceIn(0L, maxDur)
                                                            scrubPreviewMs = accumulatedPosMs
                                                            latestOnSeek(accumulatedPosMs)
                                                        }
                                                    }
                                                } finally {
                                                    isUserScrubbing = false
                                                }
                                            }
                                        } else {
                                            isUserScrubbing = false
                                        }
                                    },
                                    onDragCancel = {
                                        tonearmDragLagTarget = 0f
                                        isTonearmHeld = false
                                        isUserScrubbing = false
                                    }
                                )
                            }
                    )
                }

                // 9. Live Scrubbing Time HUD Pill
                AnimatedVisibility(
                    visible = isVinylMode && isUserScrubbing,
                    enter = fadeIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
                    exit = fadeOut(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .shadow(12.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.45f))
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${formatVinylTime(scrubPreviewMs)} / ${formatVinylTime(durationMs)}",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // --- COVER ART MODE (HarmonyOS 7 Spatial 30dp Surface + Combined Tilt & Touch Parallax) ---
        if (coverAlpha > 0f) {
            var tiltParallaxX by remember { mutableFloatStateOf(0f) }
            var tiltParallaxY by remember { mutableFloatStateOf(0f) }
            val touchParallaxX = remember { Animatable(0f) }
            val touchParallaxY = remember { Animatable(0f) }

            // Device tilt parallax sensor listener (skipped on LITE tier to save CPU/sensor wakeups)
            DisposableEffect(context, isVinylMode, perfProfile.tier) {
                if (isVinylMode || perfProfile.tier == DevicePerformanceTier.LITE) {
                    onDispose {}
                } else {
                    val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
                    val rotSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

                    if (sensorManager == null || rotSensor == null) {
                        onDispose {}
                    } else {
                        var baseRoll: Float? = null
                        var basePitch: Float? = null
                        val rotationMatrix = FloatArray(9)
                        val orientation = FloatArray(3)
                        val listener = object : SensorEventListener {
                            override fun onSensorChanged(event: SensorEvent) {
                                val (rawRoll, rawPitch) = when (event.sensor.type) {
                                    Sensor.TYPE_ROTATION_VECTOR -> {
                                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                                        SensorManager.getOrientation(rotationMatrix, orientation)
                                        orientation[2] to orientation[1]
                                    }
                                    else -> {
                                        val gx = (event.values.getOrNull(0) ?: 0f) / SensorManager.GRAVITY_EARTH
                                        val gy = (event.values.getOrNull(1) ?: 0f) / SensorManager.GRAVITY_EARTH
                                        (-gx * 0.65f) to (gy * 0.65f)
                                    }
                                }
                                if (baseRoll == null) baseRoll = rawRoll
                                if (basePitch == null) basePitch = rawPitch

                                val targetX = ((rawRoll - (baseRoll ?: rawRoll)) * 2.2f).coerceIn(-1f, 1f)
                                val targetY = ((rawPitch - (basePitch ?: rawPitch)) * 2.2f).coerceIn(-1f, 1f)
                                // Low-pass smooth drift
                                tiltParallaxX += (targetX - tiltParallaxX) * 0.14f
                                tiltParallaxY += (targetY - tiltParallaxY) * 0.14f
                            }

                            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                        }
                        sensorManager.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
                        onDispose {
                            sensorManager.unregisterListener(listener)
                        }
                    }
                }
            }

            val smoothTiltX by animateFloatAsState(
                targetValue = if (perfProfile.tier == DevicePerformanceTier.LITE) 0f else tiltParallaxX,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                label = "cover_tilt_x"
            )
            val smoothTiltY by animateFloatAsState(
                targetValue = if (perfProfile.tier == DevicePerformanceTier.LITE) 0f else tiltParallaxY,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                label = "cover_tilt_y"
            )

            val combinedParallaxX = (smoothTiltX * 0.65f + touchParallaxX.value * 0.85f).coerceIn(-1.25f, 1.25f)
            val combinedParallaxY = (smoothTiltY * 0.65f + touchParallaxY.value * 0.85f).coerceIn(-1.25f, 1.25f)

            val coverShadowMod = if (perfProfile.enableCardShadows) {
                Modifier.shadow(
                    elevation = 24.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = Color.Black.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.42f)
                )
            } else Modifier

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .scale(coverScale)
                    .alpha(coverAlpha)
                    .pointerInput(isVinylMode) {
                        if (isVinylMode) return@pointerInput
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val cx = (size.width / 2f).coerceAtLeast(1f)
                            val cy = (size.height / 2f).coerceAtLeast(1f)
                            val downNormX = ((down.position.x - cx) / cx).coerceIn(-1f, 1f)
                            val downNormY = ((down.position.y - cy) / cy).coerceAtLeast(-1f).coerceIn(-1f, 1f)
                            coroutineScope.launch {
                                touchParallaxX.animateTo(downNormX * 0.55f, spring(0.8f, Spring.StiffnessMediumLow))
                                touchParallaxY.animateTo(downNormY * 0.55f, spring(0.8f, Spring.StiffnessMediumLow))
                            }
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val nx = ((change.position.x - cx) / cx).coerceIn(-1f, 1f)
                                    val ny = ((change.position.y - cy) / cy).coerceIn(-1f, 1f)
                                    coroutineScope.launch {
                                        touchParallaxX.snapTo(nx)
                                        touchParallaxY.snapTo(ny)
                                    }
                                }
                            } finally {
                                coroutineScope.launch {
                                    launch {
                                        touchParallaxX.animateTo(0f, spring(0.8f, Spring.StiffnessMediumLow))
                                    }
                                    launch {
                                        touchParallaxY.animateTo(0f, spring(0.8f, Spring.StiffnessMediumLow))
                                    }
                                }
                            }
                        }
                    }
                    .graphicsLayer {
                        rotationY = combinedParallaxX * 7.5f
                        rotationX = -combinedParallaxY * 7.5f
                        cameraDistance = 14f * density
                    }
                    .then(coverShadowMod)
                    .clip(RoundedCornerShape(28.dp))
                    .background(liquidColors.surfaceGlass)
                    .border(
                        1.dp,
                        Color.White.copy(alpha = if (liquidColors.isDark) 0.10f else 0.24f),
                        RoundedCornerShape(28.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.07f
                            scaleY = 1.07f
                            translationX = combinedParallaxX * 14.dp.toPx()
                            translationY = combinedParallaxY * 14.dp.toPx()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (!track?.albumArtUri.isNullOrBlank()) {
                        Image(
                            painter = rememberAsyncImagePainter(
                                ImageRequest.Builder(context)
                                    .data(track?.albumArtUri)
                                    .size(720)
                                    .crossfade(true)
                                    .build()
                            ),
                            contentDescription = strings?.albumArtLabel ?: "Album Art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = rememberAsyncImagePainter(
                                ImageRequest.Builder(context)
                                    .data(com.example.R.drawable.ic_liquid_audio_logo)
                                    .size(512)
                                    .build()
                            ),
                            contentDescription = strings?.albumArtLabel ?: "Album Art",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Dynamic Spatial Specular Sheen shifting counter to Cover Art Parallax
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sheenCenter = Offset(
                        x = size.width * (0.5f - combinedParallaxX * 0.28f),
                        y = size.height * (0.28f - combinedParallaxY * 0.24f)
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.Transparent
                            ),
                            center = sheenCenter,
                            radius = size.maxDimension * 0.68f
                        )
                    )
                }
            }
        }
    }
}

private fun formatVinylTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
