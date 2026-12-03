package com.example.presentation.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Intelligent color extraction from album art using AndroidX Palette.
 * Dynamically computes primary, secondary, accent, background, and surface
 * tones to craft an adaptive Liquid Glass theme.
 */
object AdaptiveColorExtractor {

    suspend fun extractFromUri(context: Context, uriString: String?): ThemeColors? {
        if (uriString.isNullOrBlank()) return null
        return withContext(Dispatchers.IO) {
            try {
                val loader = ImageLoader(context)
                val request = ImageRequest.Builder(context)
                    .data(uriString)
                    .allowHardware(false) // Required for AndroidX Palette software access
                    .size(256, 256)
                    .build()
                val result = loader.execute(request)
                if (result is SuccessResult) {
                    val bitmap = (result.drawable as? BitmapDrawable)?.bitmap
                    if (bitmap != null) {
                        return@withContext extractFromBitmap(bitmap)
                    }
                }
                null
            } catch (e: Exception) {
                null
            }
        }
    }

    fun extractFromBitmap(bitmap: Bitmap): ThemeColors {
        val palette = Palette.from(bitmap)
            .maximumColorCount(24)
            .generate()

        val vibrant = palette.vibrantSwatch
        val dominant = palette.dominantSwatch
        val lightVibrant = palette.lightVibrantSwatch
        val darkVibrant = palette.darkVibrantSwatch
        val muted = palette.mutedSwatch

        val primaryInt = vibrant?.rgb ?: dominant?.rgb ?: 0xFF00D4FF.toInt()
        val secondaryInt = lightVibrant?.rgb ?: muted?.rgb ?: 0xFF7B61FF.toInt()
        val accentInt = darkVibrant?.rgb ?: vibrant?.rgb ?: 0xFFFF6B9D.toInt()

        val primary = Color(primaryInt)
        val secondary = Color(secondaryInt)
        val accent = Color(accentInt)

        // Generate deep atmospheric dark background tinted with the dominant tone
        val baseR = primary.red
        val baseG = primary.green
        val baseB = primary.blue

        val bgR = (baseR * 0.10f).coerceIn(0.03f, 0.09f)
        val bgG = (baseG * 0.10f).coerceIn(0.04f, 0.10f)
        val bgB = (baseB * 0.12f).coerceIn(0.06f, 0.14f)
        val background = Color(red = bgR, green = bgG, blue = bgB, alpha = 1f)

        val surface = Color(
            red = (bgR * 1.6f).coerceIn(0.07f, 0.16f),
            green = (bgG * 1.6f).coerceIn(0.08f, 0.18f),
            blue = (bgB * 1.6f).coerceIn(0.10f, 0.22f),
            alpha = 1f
        )

        return ThemeColors(
            primary = primary,
            secondary = secondary,
            accent = accent,
            background = background,
            surface = surface,
            glassColor = primary.copy(alpha = 0.22f),
            glowColor = primary,
            onPrimary = Color.White,
            onBackground = Color(0xFFF4F9FF),
            isDark = true
        )
    }
}
