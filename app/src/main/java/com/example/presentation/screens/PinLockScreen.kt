package com.example.presentation.screens

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.example.data.security.BiometricAuthHelper
import com.example.domain.model.AppLanguage
import com.example.domain.model.BiometricAuthMode
import com.example.domain.model.FingerprintSensorPlacement
import com.example.domain.model.LockoutCharacterStage
import com.example.presentation.components.MorphingPlayPauseIcon
import com.example.presentation.components.harmonyElasticPress
import com.example.presentation.localization.AppStrings
import com.example.presentation.viewmodel.PlayerUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

private data class TouchLiquidRipple(
    val id: Long,
    val origin: Offset,
    val progress: Animatable<Float, AnimationVector1D> = Animatable(0f)
)

private data class GlassDropletSpec(
    val normX: Float,
    val normY: Float,
    val radius: Float,
    val angleBias: Float
)

private data class DustMoteSpec(
    val baseNormX: Float,
    val baseNormY: Float,
    val radiusDp: Float,
    val riseSpeed: Float,
    val driftAmpNorm: Float,
    val phaseOffset: Float,
    val peakAlpha: Float
)

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

// HarmonyOS 7 Spatial Lock Screen Palette (deep charcoal + cool silver-mist, zero harsh neon)
private val LockBgBase = Color(0xFF07080B)
private val LockSilverAccent = Color(0xFF9EBCD1)
private val LockMistPrimary = Color(0xFFF3F6FA)
private val LockMistSecondary = Color(0xFFBDC7D4)
private val LockFrostIce = Color(0xFFB9DCEB)
private val LockWarnSand = Color(0xFFE0C89B)

@Composable
fun PinLockScreen(
    uiState: PlayerUiState,
    strings: AppStrings,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit,
    onPinLockoutUntil: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onUnlocked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fragmentActivity = remember(context) { context.findFragmentActivity() }
    val biometricAvailable = remember(context) { BiometricAuthHelper.isBiometricAvailable(context) }

    var enteredPin by remember { mutableStateOf("") }
    var bioFailures by remember { mutableIntStateOf(0) }
    var pinFailures by remember { mutableIntStateOf(0) }
    var bioStage by remember { mutableStateOf(LockoutCharacterStage.NONE) }
    var pinStage by remember { mutableStateOf(LockoutCharacterStage.NONE) }
    var forcePinEntry by remember { mutableStateOf(false) }

    var isUnlockAnimating by remember { mutableStateOf(false) }
    var unlockTriggerIsPinOrFace by remember { mutableStateOf(false) }
    var welcomeVisible by remember { mutableStateOf(false) }

    // Persistable 30s lockout countdown
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lockoutRemainingSec = ((uiState.pinLockoutUntilMs - nowMs) / 1000L).coerceAtLeast(0L).toInt()
    val isLockedOut = lockoutRemainingSec > 0

    LaunchedEffect(uiState.pinLockoutUntilMs) {
        if (uiState.pinLockoutUntilMs > System.currentTimeMillis()) {
            pinStage = LockoutCharacterStage.FROZEN_3
            while (System.currentTimeMillis() < uiState.pinLockoutUntilMs) {
                nowMs = System.currentTimeMillis()
                delay(250L)
            }
            nowMs = System.currentTimeMillis()
            if (pinStage == LockoutCharacterStage.FROZEN_3) {
                pinStage = LockoutCharacterStage.NONE
                pinFailures = 0
                onPinLockoutUntil(0L)
            }
        }
    }

    // Live clock & date ticker
    var clockTime by remember { mutableStateOf("") }
    var clockDate by remember { mutableStateOf("") }
    LaunchedEffect(uiState.language) {
        val locale = when (uiState.language) {
            AppLanguage.ENGLISH -> Locale.ENGLISH
            AppLanguage.POLISH -> Locale("pl")
            AppLanguage.UKRAINIAN -> Locale("uk")
            AppLanguage.BELARUSIAN -> Locale("be")
            AppLanguage.KAZAKH -> Locale("kk")
            AppLanguage.BULGARIAN -> Locale("bg")
            AppLanguage.CHINESE -> Locale.CHINESE
            AppLanguage.RUSSIAN -> Locale("ru")
        }
        val timeFmt = SimpleDateFormat("HH:mm", locale)
        val dateFmt = SimpleDateFormat("EEEE, d MMMM", locale)
        while (true) {
            val d = Date()
            clockTime = timeFmt.format(d)
            clockDate = dateFmt.format(d).replaceFirstChar { it.uppercase(locale) }
            delay(1000L)
        }
    }

    val activeStage = when {
        isLockedOut || pinStage == LockoutCharacterStage.FROZEN_3 -> LockoutCharacterStage.FROZEN_3
        pinStage == LockoutCharacterStage.FROST_2 || bioStage == LockoutCharacterStage.FROST_2 -> LockoutCharacterStage.FROST_2
        pinStage == LockoutCharacterStage.WARNING_1 || bioStage == LockoutCharacterStage.WARNING_1 -> LockoutCharacterStage.WARNING_1
        bioStage == LockoutCharacterStage.FROZEN_3 -> LockoutCharacterStage.FROZEN_3
        else -> LockoutCharacterStage.NONE
    }

    val triggerUnlockSequence: (Boolean) -> Unit = { isPinOrFace ->
        if (!isUnlockAnimating) {
            unlockTriggerIsPinOrFace = isPinOrFace
            isUnlockAnimating = true
            welcomeVisible = true
        }
    }

    // HarmonyOS 7 Spatial Unlock Spring: dampingRatio = 0.8f, stiffness = StiffnessMediumLow
    val unlockProgress by animateFloatAsState(
        targetValue = if (isUnlockAnimating) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMediumLow),
        label = "harmony_lock_unlock_progress"
    )

    LaunchedEffect(isUnlockAnimating) {
        if (isUnlockAnimating) {
            delay(420L)
            onUnlocked()
        }
    }

    // Physical spring wobble on wrong PIN / failed biometric
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(pinFailures, bioFailures) {
        if (pinFailures > 0 || bioFailures > 0) {
            shakeOffset.snapTo(20f)
            shakeOffset.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.36f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    // Subtle organic ambient breathing phase & floating silver dust clock
    var wavePhase by remember { mutableFloatStateOf(0f) }
    var dustTimeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(activeStage, isLockedOut) {
        val radPerSec = when (activeStage) {
            LockoutCharacterStage.FROZEN_3 -> 0.20f
            LockoutCharacterStage.FROST_2 -> 0.38f
            LockoutCharacterStage.WARNING_1 -> 0.58f
            else -> 0.78f
        }
        var lastNanos = 0L
        while (isActive) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                    wavePhase = (wavePhase + radPerSec * dt) % (2f * PI.toFloat())
                    dustTimeSec += dt * (if (isLockedOut) 0.25f else 1f)
                }
                lastNanos = frameNanos
            }
        }
    }

    val launchBiometricPrompt: () -> Unit = {
        if (fragmentActivity != null && biometricAvailable && !isLockedOut && !isUnlockAnimating) {
            BiometricAuthHelper.authenticate(
                activity = fragmentActivity,
                title = strings.lockScreenBiometricTitle,
                subtitle = strings.lockScreenBiometricSubtitle,
                negativeButtonText = strings.lockScreenUsePinBtn,
                preferredMode = uiState.biometricMode,
                onSuccess = {
                    triggerUnlockSequence(
                        uiState.biometricMode == BiometricAuthMode.FACE ||
                            uiState.sensorPlacement == FingerprintSensorPlacement.FACE
                    )
                },
                onFailure = {
                    bioFailures++
                    when {
                        bioFailures == 1 -> bioStage = LockoutCharacterStage.WARNING_1
                        bioFailures == 2 -> bioStage = LockoutCharacterStage.FROST_2
                        bioFailures >= 3 -> {
                            bioStage = LockoutCharacterStage.FROZEN_3
                            forcePinEntry = true
                        }
                    }
                },
                onSwitchToPin = {
                    forcePinEntry = true
                }
            )
        } else {
            forcePinEntry = true
        }
    }

    // Auto-launch BiometricPrompt once on cold lock screen if enabled
    var autoPrompted by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.biometricLockEnabled, biometricAvailable, isLockedOut) {
        if (uiState.biometricLockEnabled && biometricAvailable && !forcePinEntry && !isLockedOut && !autoPrompted && fragmentActivity != null) {
            autoPrompted = true
            delay(240L)
            launchBiometricPrompt()
        }
    }

    val showBiometricMainPanel = uiState.biometricLockEnabled && biometricAvailable && !forcePinEntry && !isLockedOut

    // Ultra-thin 64sp clock in upper middle (64sp in biometric mode, compact 48sp when keypad expands)
    val clockSizeSp by animateFloatAsState(
        targetValue = if (showBiometricMainPanel) 64f else 48f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "lock_clock_size"
    )
    val dateSizeSp by animateFloatAsState(
        targetValue = if (showBiometricMainPanel) 16f else 14f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "lock_date_size"
    )

    val handleDigitTap: (Int) -> Unit = { digit ->
        if (!isLockedOut && !isUnlockAnimating && enteredPin.length < 4) {
            val updated = enteredPin + digit.toString()
            enteredPin = updated
            if (updated.length == 4) {
                onVerifyPin(updated) { matched ->
                    if (matched) {
                        triggerUnlockSequence(true)
                    } else {
                        enteredPin = ""
                        pinFailures++
                        when {
                            pinFailures == 1 -> pinStage = LockoutCharacterStage.WARNING_1
                            pinFailures == 2 -> pinStage = LockoutCharacterStage.FROST_2
                            else -> {
                                pinStage = LockoutCharacterStage.FROZEN_3
                                val lockUntil = System.currentTimeMillis() + 30_000L
                                onPinLockoutUntil(lockUntil)
                                nowMs = System.currentTimeMillis()
                            }
                        }
                    }
                }
            }
        }
    }

    val frostFractionTarget = when (activeStage) {
        LockoutCharacterStage.NONE -> 0f
        LockoutCharacterStage.WARNING_1 -> 0.14f
        LockoutCharacterStage.FROST_2 -> 0.62f
        LockoutCharacterStage.FROZEN_3 -> 1f
    }
    val animatedFrost by animateFloatAsState(
        targetValue = frostFractionTarget,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "spatial_frost_fraction"
    )

    val waveBlurEffect = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                android.graphics.RenderEffect.createBlurEffect(
                    64f,
                    64f,
                    android.graphics.Shader.TileMode.CLAMP
                ).asComposeRenderEffect()
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
    }

    val touchRipples = remember { mutableStateListOf<TouchLiquidRipple>() }
    val rippleScope = rememberCoroutineScope()
    val ambientDroplets = remember {
        listOf(
            GlassDropletSpec(0.14f, 0.16f, 5.5f, 0.2f),
            GlassDropletSpec(0.84f, 0.14f, 6.2f, -0.3f),
            GlassDropletSpec(0.28f, 0.24f, 4.5f, 0.4f),
            GlassDropletSpec(0.70f, 0.22f, 5.0f, 0.1f),
            GlassDropletSpec(0.10f, 0.42f, 6.5f, -0.2f),
            GlassDropletSpec(0.90f, 0.39f, 5.8f, 0.35f),
            GlassDropletSpec(0.22f, 0.56f, 4.8f, 0.15f),
            GlassDropletSpec(0.78f, 0.54f, 6.0f, -0.25f),
            GlassDropletSpec(0.48f, 0.12f, 5.0f, 0.0f),
            GlassDropletSpec(0.15f, 0.72f, 6.2f, 0.12f),
            GlassDropletSpec(0.86f, 0.70f, 5.5f, -0.18f),
            GlassDropletSpec(0.49f, 0.90f, 5.2f, 0.22f)
        )
    }

    val dustMotes = remember {
        List(28) { idx ->
            val f = idx / 28f
            DustMoteSpec(
                baseNormX = ((idx * 37 + 13) % 100) / 100f,
                baseNormY = ((idx * 61 + 7) % 100) / 100f,
                radiusDp = 1.2f + (idx % 5) * 0.48f,
                riseSpeed = 0.014f + (idx % 4) * 0.005f,
                driftAmpNorm = 0.018f + (idx % 3) * 0.008f,
                phaseOffset = f * 2f * PI.toFloat(),
                peakAlpha = 0.24f + (idx % 4) * 0.11f
            )
        }
    }

    val currentTrack = uiState.currentTrack
    // Background blur smoothly sharpens from 60.dp down to 0.dp as unlockProgress goes 0f -> 1f
    val dynamicArtBlurDp = ((1f - unlockProgress) * 60f).coerceAtLeast(0f).dp
    val scrimAlphaFactor = (1f - unlockProgress * 0.72f).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LockBgBase)
            .pointerInput(Unit) {
                var nextRippleId = 0L
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val ripple = TouchLiquidRipple(id = nextRippleId++, origin = down.position)
                    touchRipples.add(ripple)
                    if (touchRipples.size > 10) {
                        touchRipples.removeAt(0)
                    }
                    rippleScope.launch {
                        try {
                            ripple.progress.animateTo(
                                targetValue = 1f,
                                animationSpec = spring(
                                    dampingRatio = 0.8f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        } finally {
                            touchRipples.remove(ripple)
                        }
                    }
                }
            }
            .testTag("pin_lock_screen")
    ) {
        // Z-PLANE 0: Deep Blurred Album Art Background (smoothly sharpens on unlock)
        val lockBgArtRes = currentTrack?.albumArtRes
        if (lockBgArtRes != null) {
            Image(
                painter = painterResource(id = lockBgArtRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1.06f - unlockProgress * 0.06f
                        scaleX = s
                        scaleY = s
                    }
                    .then(if (dynamicArtBlurDp > 0.5.dp) Modifier.blur(dynamicArtBlurDp) else Modifier)
                    .alpha((0.68f + unlockProgress * 0.28f).coerceIn(0f, 1f))
            )
        } else if (!currentTrack?.albumArtUri.isNullOrBlank()) {
            AsyncImage(
                model = currentTrack?.albumArtUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1.06f - unlockProgress * 0.06f
                        scaleX = s
                        scaleY = s
                    }
                    .then(if (dynamicArtBlurDp > 0.5.dp) Modifier.blur(dynamicArtBlurDp) else Modifier)
                    .alpha((0.68f + unlockProgress * 0.28f).coerceIn(0f, 1f))
            )
        }

        // Deep charcoal dark overlay scrim over album art
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = scrimAlphaFactor }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xC207090D),
                            Color(0xA60B0F17),
                            Color(0xE005070A)
                        )
                    )
                )
        )

        // Z-PLANE 1: Subtle Atmospheric Depth Pools (soft, non-neon)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = (1f - unlockProgress).coerceIn(0f, 1f) }
                .then(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && waveBlurEffect != null) {
                        Modifier.graphicsLayer { renderEffect = waveBlurEffect }
                    } else Modifier
                )
        ) {
            val w = size.width
            val h = size.height
            val phase = wavePhase
            val mistPool = LockSilverAccent.copy(alpha = 0.11f)
            val deepSlatePool = Color(0xFF3E5066).copy(alpha = 0.14f)

            val orb1 = Offset(w * (0.28f + 0.10f * sin(phase * 0.6f)), h * (0.24f + 0.06f * cos(phase * 0.5f)))
            drawCircle(
                brush = Brush.radialGradient(listOf(mistPool, Color.Transparent), center = orb1, radius = w * 0.72f),
                radius = w * 0.72f,
                center = orb1
            )

            val orb2 = Offset(w * (0.72f + 0.09f * cos(phase * 0.5f)), h * (0.64f + 0.08f * sin(phase * 0.4f)))
            drawCircle(
                brush = Brush.radialGradient(listOf(deepSlatePool, Color.Transparent), center = orb2, radius = w * 0.78f),
                radius = w * 0.78f,
                center = orb2
            )
        }

        // Z-PLANE 2: Foreground HarmonyOS 7 Lock UI (evaporates & slides up gracefully on unlock)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 520.dp)
                .align(Alignment.Center)
                .graphicsLayer {
                    alpha = (1f - unlockProgress * 1.15f).coerceIn(0f, 1f)
                    translationY = -unlockProgress * 64.dp.toPx()
                    val s = 1f + unlockProgress * 0.03f
                    scaleX = s
                    scaleY = s
                }
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimal HarmonyOS Top Lock Status Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = if (activeStage == LockoutCharacterStage.FROZEN_3) Icons.Default.AcUnit else Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (activeStage == LockoutCharacterStage.FROZEN_3) LockFrostIce else LockSilverAccent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.lockScreenSubtitle,
                    color = LockMistSecondary.copy(alpha = 0.9f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.0.sp
                )
            }

            if (showBiometricMainPanel) {
                Spacer(modifier = Modifier.weight(0.28f))
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Massive Ultra-Thin 64sp Sans-Serif Clock + Crisp Date with Soft Glowing Shadow
            val displayClockText = clockTime.ifBlank { "12:00" }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    translationY = -unlockProgress * 84.dp.toPx()
                    alpha = (1f - unlockProgress * 1.25f).coerceIn(0f, 1f)
                    val clockScale = 1f - unlockProgress * 0.04f
                    scaleX = clockScale
                    scaleY = clockScale
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    // Ambient luminous silver glow behind thin digits
                    Text(
                        text = displayClockText,
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontFeatureSettings = "tnum",
                            shadow = Shadow(
                                color = LockSilverAccent.copy(alpha = 0.52f),
                                offset = Offset.Zero,
                                blurRadius = 34f
                            )
                        ),
                        color = LockSilverAccent.copy(alpha = 0.34f),
                        fontSize = clockSizeSp.sp,
                        fontWeight = FontWeight.Thin,
                        letterSpacing = (-1.5).sp,
                        lineHeight = (clockSizeSp * 1.02f).sp,
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                    Text(
                        text = displayClockText,
                        style = TextStyle(
                            fontFamily = FontFamily.SansSerif,
                            fontFeatureSettings = "tnum",
                            shadow = Shadow(
                                color = Color.Black.copy(alpha = 0.65f),
                                offset = Offset(0f, 4f),
                                blurRadius = 22f
                            )
                        ),
                        color = LockMistPrimary,
                        fontSize = clockSizeSp.sp,
                        fontWeight = FontWeight.Thin,
                        letterSpacing = (-1.5).sp,
                        lineHeight = (clockSizeSp * 1.02f).sp
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = clockDate,
                    style = TextStyle(
                        fontFamily = FontFamily.SansSerif,
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.62f),
                            offset = Offset(0f, 2f),
                            blurRadius = 14f
                        )
                    ),
                    color = LockMistSecondary.copy(alpha = 0.88f),
                    fontSize = dateSizeSp.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.4.sp
                )
            }

            if (showBiometricMainPanel) {
                Spacer(modifier = Modifier.weight(0.42f))
            } else {
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Status / Lockout / Evaporation Welcome Message
            val statusMessage: String? = when {
                welcomeVisible -> strings.lockScreenWelcomeBack
                isLockedOut -> strings.pinStage3LockoutFormat.format(lockoutRemainingSec)
                forcePinEntry && bioStage == LockoutCharacterStage.FROZEN_3 -> strings.bioStage3FallbackPin
                !showBiometricMainPanel && pinStage == LockoutCharacterStage.FROST_2 -> strings.pinStage2Frost
                !showBiometricMainPanel && pinStage == LockoutCharacterStage.WARNING_1 -> strings.pinStage1Quip
                showBiometricMainPanel && bioStage == LockoutCharacterStage.FROST_2 -> strings.bioStage2Frost
                showBiometricMainPanel && bioStage == LockoutCharacterStage.WARNING_1 -> strings.bioStage1Quip
                else -> null
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 40.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = statusMessage != null,
                    enter = fadeIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) +
                        scaleIn(
                            initialScale = 0.95f,
                            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
                        ),
                    exit = fadeOut(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
                ) {
                    Text(
                        text = statusMessage.orEmpty(),
                        color = when {
                            welcomeVisible -> LockMistPrimary
                            activeStage == LockoutCharacterStage.FROZEN_3 || activeStage == LockoutCharacterStage.FROST_2 -> LockFrostIce
                            else -> LockWarnSand
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0x88141922))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(24.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("lock_status_banner")
                    )
                }
            }

            // Auth Section: Breathing Biometric Spatial Orb OR Compact PIN Pad
            AnimatedContent(
                targetState = showBiometricMainPanel,
                transitionSpec = {
                    fadeIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) togetherWith
                        fadeOut(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
                },
                label = "lock_auth_mode_switch"
            ) { isBiometricView ->
                if (isBiometricView) {
                    val orbBreath = 0.5f + 0.5f * sin(wavePhase * 1.5f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        val iconVec = when (uiState.biometricMode) {
                            BiometricAuthMode.FACE -> Icons.Default.Face
                            BiometricAuthMode.FINGERPRINT -> Icons.Default.Fingerprint
                            BiometricAuthMode.AUTO -> if (uiState.sensorPlacement == FingerprintSensorPlacement.FACE) {
                                Icons.Default.Face
                            } else {
                                Icons.Default.Fingerprint
                            }
                        }

                        val orbInteraction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier.size(104.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Breathing glowing outer halo
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val haloRadius = (size.minDimension * 0.5f) * (0.86f + orbBreath * 0.14f)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            LockSilverAccent.copy(alpha = 0.16f + orbBreath * 0.14f),
                                            LockSilverAccent.copy(alpha = 0.05f),
                                            Color.Transparent
                                        ),
                                        center = center,
                                        radius = haloRadius
                                    ),
                                    radius = haloRadius,
                                    center = center
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.06f + orbBreath * 0.10f),
                                    radius = 44.dp.toPx() * (0.98f + orbBreath * 0.06f),
                                    center = center,
                                    style = Stroke(width = 1.dp.toPx())
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(80.dp)
                                    .graphicsLayer {
                                        translationX = shakeOffset.value
                                        val s = 1f + orbBreath * 0.03f
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .harmonyElasticPress(interactionSource = orbInteraction, pressedScale = 0.95f)
                                    .shadow(
                                        elevation = 16.dp,
                                        shape = CircleShape,
                                        ambientColor = Color.Black.copy(alpha = 0.45f),
                                        spotColor = Color.Black.copy(alpha = 0.55f)
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color(0x99202736),
                                                Color(0xAD11151E)
                                            )
                                        )
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (bioStage == LockoutCharacterStage.FROST_2) {
                                            LockFrostIce.copy(alpha = 0.55f)
                                        } else {
                                            Color.White.copy(alpha = 0.10f)
                                        },
                                        shape = CircleShape
                                    )
                                    .clickable(
                                        interactionSource = orbInteraction,
                                        indication = null
                                    ) { launchBiometricPrompt() }
                                    .testTag("lock_biometric_orb"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = iconVec,
                                    contentDescription = strings.lockScreenTapBiometric,
                                    tint = LockMistPrimary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.lockScreenTapBiometric,
                            color = LockMistSecondary.copy(alpha = 0.88f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        val usePinInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = { forcePinEntry = true },
                            interactionSource = usePinInteraction,
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color(0x66161B24)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .harmonyElasticPress(interactionSource = usePinInteraction, pressedScale = 0.95f)
                                .testTag("lock_use_pin_btn")
                        ) {
                            Icon(Icons.Default.Dialpad, contentDescription = null, tint = LockSilverAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.lockScreenUsePinBtn, color = LockMistPrimary, fontWeight = FontWeight.Medium)
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer { translationX = shakeOffset.value }
                    ) {
                        Text(
                            text = strings.enterPinPrompt,
                            color = LockMistSecondary.copy(alpha = 0.88f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        // 4 Spatial Glass PIN Dots
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 0 until 4) {
                                val filled = i < enteredPin.length
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isLockedOut -> LockFrostIce.copy(alpha = 0.35f)
                                                filled -> LockMistPrimary
                                                else -> Color.White.copy(alpha = 0.12f)
                                            }
                                        )
                                        .border(
                                            1.dp,
                                            if (pinStage == LockoutCharacterStage.FROST_2 || isLockedOut) LockFrostIce else Color.White.copy(alpha = 0.24f),
                                            CircleShape
                                        )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        val rows = listOf(
                            listOf(1, 2, 3),
                            listOf(4, 5, 6),
                            listOf(7, 8, 9)
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            rows.forEach { rowDigits ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    rowDigits.forEach { digit ->
                                        PinKeypadDigitButton(
                                            digit = digit,
                                            isFrozen = isLockedOut,
                                            isFrosted = pinStage == LockoutCharacterStage.FROST_2,
                                            onClick = { handleDigitTap(digit) }
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(24.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (uiState.biometricLockEnabled && biometricAvailable && bioStage != LockoutCharacterStage.FROZEN_3) {
                                    val pinBioInteraction = remember { MutableInteractionSource() }
                                    IconButton(
                                        onClick = {
                                            forcePinEntry = false
                                            launchBiometricPrompt()
                                        },
                                        enabled = !isLockedOut,
                                        interactionSource = pinBioInteraction,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .harmonyElasticPress(
                                                interactionSource = pinBioInteraction,
                                                enabled = !isLockedOut,
                                                pressedScale = 0.95f
                                            )
                                            .clip(CircleShape)
                                            .background(Color(0x73181D27))
                                            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                            .testTag("lock_pin_biometric_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.biometricMode == BiometricAuthMode.FACE) Icons.Default.Face else Icons.Default.Fingerprint,
                                            contentDescription = strings.lockScreenTapBiometric,
                                            tint = if (isLockedOut) Color.White.copy(alpha = 0.3f) else LockSilverAccent,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.size(64.dp))
                                }

                                PinKeypadDigitButton(
                                    digit = 0,
                                    isFrozen = isLockedOut,
                                    isFrosted = pinStage == LockoutCharacterStage.FROST_2,
                                    onClick = { handleDigitTap(0) }
                                )

                                val backspaceInteraction = remember { MutableInteractionSource() }
                                IconButton(
                                    onClick = {
                                        if (!isLockedOut && enteredPin.isNotEmpty()) {
                                            enteredPin = enteredPin.dropLast(1)
                                        }
                                    },
                                    enabled = !isLockedOut,
                                    interactionSource = backspaceInteraction,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .harmonyElasticPress(
                                            interactionSource = backspaceInteraction,
                                            enabled = !isLockedOut,
                                            pressedScale = 0.95f
                                        )
                                        .clip(CircleShape)
                                        .background(Color(0x73181D27))
                                        .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
                                        .testTag("lock_pin_backspace")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = strings.keyboardBackspaceLabel,
                                        tint = if (isLockedOut) Color.White.copy(alpha = 0.3f) else LockMistPrimary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f, fill = true).defaultMinSize(minHeight = 16.dp))

            // BOTTOM DOCKED: Flagship 28dp Deep Glass Mini-Player (slides up + fades on unlock)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationY = -unlockProgress * 56.dp.toPx()
                        alpha = (1f - unlockProgress * 1.35f).coerceIn(0f, 1f)
                        val miniScale = 1f - unlockProgress * 0.05f
                        scaleX = miniScale
                        scaleY = miniScale
                    }
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = Color.Black.copy(alpha = 0.45f),
                        spotColor = Color.Black.copy(alpha = 0.65f)
                    )
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xBD1A1F2B),
                                Color(0xCC11141C)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .padding(16.dp)
                    .testTag("lock_mini_player_card")
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .shadow(8.dp, RoundedCornerShape(16.dp), spotColor = Color.Black.copy(alpha = 0.5f))
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF1F2531))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            val pillArtRes = currentTrack?.albumArtRes
                            when {
                                pillArtRes != null -> {
                                    Image(
                                        painter = painterResource(id = pillArtRes),
                                        contentDescription = currentTrack.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                !currentTrack?.albumArtUri.isNullOrBlank() -> {
                                    AsyncImage(
                                        model = currentTrack?.albumArtUri,
                                        contentDescription = currentTrack?.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> {
                                    Image(
                                        painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_liquid_audio_logo),
                                        contentDescription = currentTrack?.title ?: strings.appTitle,
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentTrack?.title ?: strings.lockScreenMiniPlayerEmpty,
                                color = LockMistPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = currentTrack?.artist ?: "LAPlayer",
                                color = LockMistSecondary.copy(alpha = 0.72f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        val miniPlayInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = onTogglePlayPause,
                            interactionSource = miniPlayInteraction,
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(interactionSource = miniPlayInteraction, pressedScale = 0.95f)
                                .clip(CircleShape)
                                .background(LockMistPrimary)
                                .testTag("lock_mini_play_pause")
                        ) {
                            MorphingPlayPauseIcon(
                                isPlaying = uiState.isPlaying,
                                tint = LockBgBase,
                                contentDescription = if (uiState.isPlaying) strings.pauseLabel else strings.playLabel,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        val miniNextInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = onNextTrack,
                            interactionSource = miniNextInteraction,
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(interactionSource = miniNextInteraction, pressedScale = 0.95f)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.10f))
                                .testTag("lock_mini_next")
                        ) {
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = strings.nextLabel,
                                tint = LockMistPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    if (currentTrack != null && uiState.durationMs > 0L) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val progress = (uiState.currentPositionMs.toFloat() / uiState.durationMs.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = LockMistPrimary.copy(alpha = 0.9f),
                            trackColor = Color.White.copy(alpha = 0.14f)
                        )
                    }
                }
            }
        }

        // Z-PLANE 2.8: Edge-inward Blurred Frost Creep Overlay on Lockout Failures
        if (animatedFrost > 0.03f && !isUnlockAnimating) {
            val edgeFrostBlur = remember(animatedFrost) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        val r = (14f + animatedFrost * 24f).coerceAtLeast(1f)
                        android.graphics.RenderEffect.createBlurEffect(
                            r,
                            r,
                            android.graphics.Shader.TileMode.CLAMP
                        ).asComposeRenderEffect()
                    } catch (_: Throwable) {
                        null
                    }
                } else null
            }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && edgeFrostBlur != null) {
                            Modifier.graphicsLayer { renderEffect = edgeFrostBlur }
                        } else Modifier
                    )
            ) {
                val w = size.width
                val h = size.height
                val clearStop = (0.76f - animatedFrost * 0.44f).coerceIn(0.24f, 0.76f)
                drawRect(
                    brush = Brush.radialGradient(
                        0f to Color.Transparent,
                        clearStop to Color.Transparent,
                        ((clearStop + 0.94f) * 0.5f) to LockFrostIce.copy(alpha = animatedFrost * 0.24f),
                        1f to LockMistPrimary.copy(alpha = animatedFrost * 0.44f),
                        center = Offset(w * 0.5f, h * 0.52f),
                        radius = maxOf(w, h) * 0.74f
                    )
                )
            }
        }

        // Z-PLANE 3: Floating Silver Dust Motes + Touch Liquid Ripples + Outward Evaporating Droplets
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            // Floating silver dust motes ("like dust in the light")
            val dustGlobalAlpha = (1f - unlockProgress * 1.3f).coerceIn(0f, 1f)
            if (dustGlobalAlpha > 0.01f) {
                dustMotes.forEach { mote ->
                    val cycleY = (mote.baseNormY - dustTimeSec * mote.riseSpeed).let { raw ->
                        ((raw % 1f) + 1f) % 1f
                    }
                    val swayX = sin(dustTimeSec * 0.65f + mote.phaseOffset) * mote.driftAmpNorm
                    val pos = Offset(
                        x = ((mote.baseNormX + swayX).coerceIn(0.02f, 0.98f)) * w,
                        y = (cycleY - unlockProgress * 0.16f) * h
                    )
                    val twinkle = 0.45f + 0.55f * sin(dustTimeSec * 1.4f + mote.phaseOffset * 1.7f)
                    val a = mote.peakAlpha * twinkle * dustGlobalAlpha
                    val r = mote.radiusDp.dp.toPx()
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                LockMistPrimary.copy(alpha = a),
                                LockSilverAccent.copy(alpha = a * 0.45f),
                                Color.Transparent
                            ),
                            center = pos,
                            radius = r * 2.4f
                        ),
                        radius = r * 2.4f,
                        center = pos
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = a * 0.85f),
                        radius = r * 0.55f,
                        center = pos
                    )
                }
            }

            touchRipples.forEach { ripple ->
                val rp = ripple.progress.value.coerceIn(0f, 1f)
                if (rp < 0.99f) {
                    val rippleAlpha = (1f - rp).pow(1.4f)
                    val radius = (18.dp.toPx() + rp * 185.dp.toPx()).coerceAtLeast(10f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                LockSilverAccent.copy(alpha = rippleAlpha * 0.16f),
                                LockMistPrimary.copy(alpha = rippleAlpha * 0.22f),
                                Color.Transparent
                            ),
                            center = ripple.origin,
                            radius = radius
                        ),
                        radius = radius,
                        center = ripple.origin
                    )
                    drawCircle(
                        color = LockMistPrimary.copy(alpha = rippleAlpha * 0.34f),
                        radius = radius * 0.86f,
                        center = ripple.origin,
                        style = Stroke(width = (2.dp.toPx() * (1f - rp * 0.6f)).coerceAtLeast(0.8f))
                    )
                }
            }

            // Glass droplets drift & evaporate cleanly outward on unlock
            val dropletMistAlpha = if (isUnlockAnimating) {
                (1f - unlockProgress).coerceIn(0f, 1f).pow(1.2f)
            } else {
                0.22f
            }
            if (dropletMistAlpha > 0.01f) {
                val center = Offset(w * 0.5f, h * 0.5f)
                ambientDroplets.forEach { spec ->
                    val basePos = Offset(w * spec.normX, h * spec.normY)
                    val dirX = basePos.x - center.x
                    val dirY = basePos.y - center.y
                    val len = hypot(dirX, dirY).coerceAtLeast(1f)
                    val nx = dirX / len
                    val ny = dirY / len
                    val drift = if (isUnlockAnimating) unlockProgress * maxOf(w, h) * 0.36f else 0f
                    val pos = Offset(
                        x = basePos.x + nx * drift + cos(spec.angleBias) * drift * 0.12f,
                        y = basePos.y + ny * drift + sin(spec.angleBias) * drift * 0.12f
                    )
                    val r = spec.radius.dp.toPx() * (if (isUnlockAnimating) (1f + unlockProgress * 1.5f) else 1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                LockMistPrimary.copy(alpha = dropletMistAlpha * if (isUnlockAnimating) 0.42f else 0.24f),
                                LockSilverAccent.copy(alpha = dropletMistAlpha * 0.15f),
                                Color.Transparent
                            ),
                            center = pos,
                            radius = r * 1.8f
                        ),
                        radius = r * 1.8f,
                        center = pos
                    )
                }
            }

            // Crystalline frost shards on failed attempts
            if (animatedFrost > 0.06f && !isUnlockAnimating) {
                val crystalAlpha = (animatedFrost * 0.65f).coerceIn(0f, 0.75f)
                val shardCount = if (activeStage == LockoutCharacterStage.FROZEN_3) 14 else 8
                for (i in 0 until shardCount) {
                    val angle = (i.toFloat() / shardCount) * 2f * PI.toFloat() + 0.18f
                    val perp = angle + (PI.toFloat() / 2f)
                    val rimDist = minOf(w, h) * 0.56f
                    val tipDist = rimDist - (85f + animatedFrost * 140f)
                    val baseCenter = Offset(w * 0.5f + cos(angle) * rimDist, h * 0.5f + sin(angle) * rimDist * 1.18f)
                    val tip = Offset(w * 0.5f + cos(angle) * tipDist, h * 0.5f + sin(angle) * tipDist * 1.18f)
                    val halfBase = 32f + animatedFrost * 26f
                    val shardPath = Path().apply {
                        moveTo(baseCenter.x + cos(perp) * halfBase, baseCenter.y + sin(perp) * halfBase)
                        lineTo(baseCenter.x - cos(perp) * halfBase, baseCenter.y - sin(perp) * halfBase)
                        lineTo(tip.x, tip.y)
                        close()
                    }
                    drawPath(
                        path = shardPath,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                LockMistPrimary.copy(alpha = crystalAlpha * 0.36f),
                                LockFrostIce.copy(alpha = crystalAlpha * 0.15f),
                                Color.Transparent
                            ),
                            start = baseCenter,
                            end = tip
                        )
                    )
                    drawPath(
                        path = shardPath,
                        color = LockMistPrimary.copy(alpha = crystalAlpha * 0.34f),
                        style = Stroke(width = 0.9.dp.toPx())
                    )
                }

                val branchCount = if (activeStage == LockoutCharacterStage.FROZEN_3) 18 else 10
                for (i in 0 until branchCount) {
                    val angle = (i.toFloat() / branchCount) * 2f * PI.toFloat()
                    val edgeR = minOf(w, h) * 0.48f
                    val start = Offset(
                        w * 0.5f + cos(angle) * edgeR * 1.06f,
                        h * 0.5f + sin(angle) * edgeR * 1.26f
                    )
                    val len = 64f + animatedFrost * 108f
                    val end = Offset(start.x - cos(angle) * len, start.y - sin(angle) * len)
                    drawLine(
                        color = LockMistPrimary.copy(alpha = crystalAlpha * 0.70f),
                        start = start,
                        end = end,
                        strokeWidth = 1.6f,
                        cap = StrokeCap.Round
                    )
                    val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f)
                    val forkLen = len * 0.36f
                    for (sign in listOf(-1f, 1f)) {
                        val fAngle = angle + sign * 0.58f
                        val forkEnd = Offset(mid.x - cos(fAngle) * forkLen, mid.y - sin(fAngle) * forkLen)
                        drawLine(
                            color = LockMistPrimary.copy(alpha = crystalAlpha * 0.50f),
                            start = mid,
                            end = forkEnd,
                            strokeWidth = 1.1f,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            // Soft unlock evaporation halo
            if (isUnlockAnimating) {
                val p = unlockProgress
                val origin = when {
                    unlockTriggerIsPinOrFace || forcePinEntry -> Offset(w * 0.5f, h * 0.46f)
                    uiState.sensorPlacement == FingerprintSensorPlacement.SIDE -> Offset(w * 0.98f, h * 0.44f)
                    uiState.sensorPlacement == FingerprintSensorPlacement.REAR -> Offset(w * 0.5f, h * 0.5f)
                    else -> Offset(w * 0.5f, h * 0.72f)
                }
                val maxR = maxOf(w, h) * 1.12f
                for (ring in 0..1) {
                    val rp = (p - ring * 0.12f).coerceIn(0f, 1f)
                    if (rp > 0f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    LockSilverAccent.copy(alpha = (1f - rp) * 0.16f),
                                    LockMistPrimary.copy(alpha = (1f - rp) * 0.18f),
                                    Color.Transparent
                                ),
                                center = origin,
                                radius = (rp * maxR + 24f).coerceAtLeast(10f)
                            ),
                            radius = rp * maxR + 24f,
                            center = origin
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinKeypadDigitButton(
    digit: Int,
    isFrozen: Boolean,
    isFrosted: Boolean,
    onClick: () -> Unit
) {
    val bgAlpha = when {
        isFrozen -> 0.05f
        isFrosted -> 0.16f
        else -> 0.10f
    }
    val borderColor = when {
        isFrozen -> LockFrostIce.copy(alpha = 0.28f)
        isFrosted -> LockFrostIce.copy(alpha = 0.52f)
        else -> Color.White.copy(alpha = 0.16f)
    }
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(64.dp)
            .harmonyElasticPress(
                interactionSource = interactionSource,
                enabled = !isFrozen,
                pressedScale = 0.95f
            )
            .alpha(if (isFrozen) 0.45f else 1f)
            .shadow(
                elevation = if (isFrozen) 0.dp else 8.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.45f)
            )
            .clip(CircleShape)
            .background(
                if (isFrosted || isFrozen) LockFrostIce.copy(alpha = bgAlpha)
                else Color(0x99171B24)
            )
            .border(
                1.dp,
                if (isFrosted || isFrozen) borderColor else Color.White.copy(alpha = 0.10f),
                CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = LockSilverAccent),
                enabled = !isFrozen,
                onClick = onClick
            )
            .testTag("lock_pin_digit_$digit"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = digit.toString(),
            color = if (isFrozen) LockFrostIce else LockMistPrimary,
            fontFamily = FontFamily.SansSerif,
            fontSize = 24.sp,
            fontWeight = FontWeight.Light
        )
    }
}
