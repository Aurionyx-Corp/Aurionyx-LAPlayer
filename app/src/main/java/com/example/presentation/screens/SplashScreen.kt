package com.example.presentation.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SplashScreen(
    strings: AppStrings,
    initStepMessage: String,
    progress: Float,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current

    var logoVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        logoVisible = true
    }

    val logoAlpha by animateFloatAsState(
        targetValue = if (logoVisible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "splash_logo_alpha"
    )

    val logoScale by animateFloatAsState(
        targetValue = if (logoVisible) 1f else 0.9f,
        animationSpec = spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "splash_logo_scale"
    )

    // Spring-driven organic ambient glow (no LinearEasing)
    val glowScaleAnim = remember { Animatable(0.92f) }
    val glowAlphaAnim = remember { Animatable(0.28f) }
    LaunchedEffect(Unit) {
        var expanded = true
        while (isActive) {
            launch {
                glowScaleAnim.animateTo(
                    targetValue = if (expanded) 1.12f else 0.94f,
                    animationSpec = spring(
                        dampingRatio = 0.85f,
                        stiffness = Spring.StiffnessVeryLow
                    )
                )
            }
            glowAlphaAnim.animateTo(
                targetValue = if (expanded) 0.72f else 0.34f,
                animationSpec = spring(
                    dampingRatio = 0.85f,
                    stiffness = Spring.StiffnessVeryLow
                )
            )
            expanded = !expanded
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = 0.8f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "splash_progress_spring"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentAlignment = Alignment.Center
    ) {
        // Ambient background glowing orbs (muted atmospheric aura)
        Box(
            modifier = Modifier
                .size(288.dp)
                .scale(glowScaleAnim.value)
                .blur(84.dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            colors.primary.copy(alpha = 0.28f * glowAlphaAnim.value * logoAlpha),
                            colors.secondary.copy(alpha = 0.18f * glowAlphaAnim.value * logoAlpha),
                            Color.Transparent
                        )
                    ),
                    CircleShape
                )
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(32.dp)
        ) {
            // Aurionyx Liquid Icon Orb + Brand Reveal (0.9f -> 1.0f spring fade + soft glow)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = logoAlpha
                    scaleX = logoScale
                    scaleY = logoScale
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    // Inner soft spatial halo behind logo orb
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .blur(26.dp)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        colors.primary.copy(alpha = 0.24f * glowAlphaAnim.value),
                                        colors.secondary.copy(alpha = 0.12f * glowAlphaAnim.value),
                                        Color.Transparent
                                    )
                                ),
                                CircleShape
                            )
                    )

                    LiquidGlassCard(
                        modifier = Modifier
                            .size(112.dp)
                            .clip(CircleShape),
                        shape = CircleShape,
                        backgroundColor = colors.surfaceGlass.copy(alpha = 0.72f),
                        border = colors.glassBorder
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_liquid_audio_logo),
                                contentDescription = strings.appTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = strings.brandName.uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 4.sp,
                        color = colors.primary
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = strings.appTitle,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = colors.textPrimary,
                        letterSpacing = 0.5.sp
                    )
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Initialization progress bar & status text
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                backgroundColor = colors.surfaceGlass,
                border = colors.glassBorder
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = colors.primary,
                        trackColor = if (colors.isDark) Color(0x33FFFFFF) else Color(0x22000000)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = initStepMessage,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = colors.textSecondary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    )
                }
            }
        }
    }
}
