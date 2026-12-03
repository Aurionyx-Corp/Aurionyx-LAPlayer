package com.example.presentation.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.example.domain.model.AppTheme

@Composable
internal expect fun EnsurePlatformResourceContext()

@Composable
internal expect fun ApplyPlatformSystemBars(isDark: Boolean)

@Composable
internal expect fun PlatformLiquidShaderBackground(
    theme: AppTheme,
    isPlaying: Boolean,
    intensityMultiplier: Float,
    modifier: Modifier
)

internal expect fun Modifier.platformHighTierDockBlur(enabled: Boolean): Modifier

internal expect fun platformHasEmojiGlyph(glyph: String): Boolean

@Composable
internal expect fun PlatformAsyncArtwork(
    model: String,
    contentDescription: String?,
    decodeSizePx: Int,
    contentScale: ContentScale,
    modifier: Modifier
)

@Composable
internal expect fun PlatformResourceArtwork(
    resId: Int,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier
)

@Composable
internal expect fun rememberPlatformKeyClickFeedback(): () -> Unit

internal expect fun Modifier.platformStatusBarsPadding(): Modifier

internal expect fun Modifier.platformNavigationBarsPadding(): Modifier

internal expect fun platformIsTestRuntime(): Boolean
