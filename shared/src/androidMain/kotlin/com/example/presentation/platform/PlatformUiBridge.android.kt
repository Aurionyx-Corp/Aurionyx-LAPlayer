package com.example.presentation.platform

import android.app.Activity
import android.content.Context
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.Shader
import android.media.AudioManager
import android.os.Build
import android.view.SoundEffectConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.core.graphics.PaintCompat
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.domain.model.AppTheme
import com.example.presentation.components.AgslLiquidShader
import com.example.presentation.components.CanvasLiquidFallback
import com.example.shared.resources.Res
import com.example.shared.resources.laplayer_logo
import org.jetbrains.compose.resources.painterResource as cmpPainterResource

@Composable
internal actual fun EnsurePlatformResourceContext() {
    val context = LocalContext.current
    remember(context) {
        ensureAndroidResourceContext(context)
        true
    }
}

private fun ensureAndroidResourceContext(context: Context) {
    runCatching {
        val clazz = Class.forName("org.jetbrains.compose.resources.AndroidContextProvider")
        val field = clazz.getDeclaredField("ANDROID_CONTEXT")
        field.isAccessible = true
        if (field.get(null) == null) {
            field.set(null, context.applicationContext ?: context)
        }
    }
}

@Composable
internal actual fun ApplyPlatformSystemBars(isDark: Boolean) {
    EnsurePlatformResourceContext()
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
            }
        }
    }
}

@Composable
internal actual fun PlatformLiquidShaderBackground(
    theme: AppTheme,
    isPlaying: Boolean,
    intensityMultiplier: Float,
    modifier: Modifier
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AgslLiquidShader(
            theme = theme,
            isPlaying = isPlaying,
            intensityMultiplier = intensityMultiplier,
            modifier = modifier
        )
    } else {
        CanvasLiquidFallback(
            theme = theme,
            isPlaying = isPlaying,
            intensityMultiplier = intensityMultiplier,
            modifier = modifier
        )
    }
}

internal actual fun Modifier.platformHighTierDockBlur(enabled: Boolean): Modifier {
    if (!enabled || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    return try {
        this.graphicsLayer {
            renderEffect = RenderEffect.createBlurEffect(
                32f,
                32f,
                Shader.TileMode.CLAMP
            ).asComposeRenderEffect()
        }
    } catch (_: Throwable) {
        this
    }
}

private val glyphProbePaint by lazy { Paint() }

internal actual fun platformHasEmojiGlyph(glyph: String): Boolean {
    return runCatching { PaintCompat.hasGlyph(glyphProbePaint, glyph) }.getOrDefault(true)
}

@Composable
internal actual fun PlatformAsyncArtwork(
    model: String,
    contentDescription: String?,
    decodeSizePx: Int,
    contentScale: ContentScale,
    modifier: Modifier
) {
    EnsurePlatformResourceContext()
    val context = LocalContext.current
    val request = remember(model, decodeSizePx) {
        ImageRequest.Builder(context)
            .data(model)
            .size(decodeSizePx)
            .crossfade(true)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale,
        error = cmpPainterResource(Res.drawable.laplayer_logo)
    )
}

@Composable
internal actual fun PlatformResourceArtwork(
    resId: Int,
    contentDescription: String?,
    contentScale: ContentScale,
    modifier: Modifier
) {
    Image(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale
    )
}

@Composable
internal actual fun rememberPlatformKeyClickFeedback(): () -> Unit {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    return remember(audioManager) {
        {
            runCatching { audioManager?.playSoundEffect(SoundEffectConstants.CLICK, 0.35f) }
        }
    }
}

internal actual fun Modifier.platformStatusBarsPadding(): Modifier = this.statusBarsPadding()

internal actual fun Modifier.platformNavigationBarsPadding(): Modifier = this.navigationBarsPadding()

private val isRobolectricJvm: Boolean by lazy {
    runCatching { Class.forName("org.robolectric.Robolectric") }.isSuccess
}

internal actual fun platformIsTestRuntime(): Boolean = isRobolectricJvm
