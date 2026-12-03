package com.example.presentation.platform

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.example.domain.model.AppTheme
import com.example.presentation.components.CanvasLiquidFallback
import com.example.shared.resources.Res
import com.example.shared.resources.laplayer_logo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource
import java.io.File
import java.net.URI
import org.jetbrains.skia.Image as SkiaImage

@Composable
internal actual fun EnsurePlatformResourceContext() = Unit

@Composable
internal actual fun ApplyPlatformSystemBars(isDark: Boolean) = Unit

@Composable
internal actual fun PlatformLiquidShaderBackground(
    theme: AppTheme,
    isPlaying: Boolean,
    intensityMultiplier: Float,
    modifier: Modifier
) {
    CanvasLiquidFallback(
        theme = theme,
        isPlaying = isPlaying,
        intensityMultiplier = intensityMultiplier,
        modifier = modifier
    )
}

internal actual fun Modifier.platformHighTierDockBlur(enabled: Boolean): Modifier = this

internal actual fun platformHasEmojiGlyph(glyph: String): Boolean = true

@Composable
internal actual fun PlatformAsyncArtwork(
    model: String,
    contentDescription: String?,
    decodeSizePx: Int,
    contentScale: ContentScale,
    modifier: Modifier
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = model) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val file = when {
                    model.startsWith("file://", ignoreCase = true) -> File(URI(model))
                    else -> File(model)
                }
                if (!file.exists() || !file.isFile) return@runCatching null
                val bytes = file.readBytes()
                if (bytes.isEmpty()) return@runCatching null
                SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
            }.getOrNull()
        }
    }

    val loaded = bitmap
    if (loaded != null) {
        Image(
            bitmap = loaded,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        Image(
            painter = painterResource(Res.drawable.laplayer_logo),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale
        )
    }
}

@Composable
internal actual fun PlatformResourceArtwork(
    resId: Int,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier
) {
    Image(
        painter = painterResource(Res.drawable.laplayer_logo),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale
    )
}

@Composable
internal actual fun rememberPlatformKeyClickFeedback(): () -> Unit = {}

internal actual fun Modifier.platformStatusBarsPadding(): Modifier = this

internal actual fun Modifier.platformNavigationBarsPadding(): Modifier = this

internal actual fun platformIsTestRuntime(): Boolean = false
