package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import com.example.presentation.theme.ThemeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream

object ColorExtractor {

    suspend fun extractColorsFromUri(context: Context, uriString: String?): ThemeColors? = withContext(Dispatchers.IO) {
        if (uriString.isNullOrBlank()) return@withContext null
        try {
            val uri = Uri.parse(uriString)
            val stream: InputStream? = if (uri.scheme == "content" || uri.scheme == "file") {
                context.contentResolver.openInputStream(uri)
            } else {
                null
            }

            val bitmap = stream?.use {
                val options = BitmapFactory.Options().apply {
                    inSampleSize = 2 // downsample for fast palette generation
                }
                BitmapFactory.decodeStream(it, null, options)
            } ?: return@withContext null

            extractFromBitmap(bitmap)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun extractFromBitmap(bitmap: Bitmap): ThemeColors {
        val palette = Palette.from(bitmap)
            .maximumColorCount(16)
            .generate()

        val dominant = palette.dominantSwatch
        val vibrant = palette.vibrantSwatch ?: palette.lightVibrantSwatch ?: dominant
        val secondarySwatch = palette.mutedSwatch ?: palette.darkVibrantSwatch ?: dominant

        val primaryInt = vibrant?.rgb ?: dominant?.rgb ?: 0xFF00D4FF.toInt()
        val secondaryInt = secondarySwatch?.rgb ?: 0xFF7B61FF.toInt()
        val accentInt = (palette.lightVibrantSwatch ?: vibrant)?.rgb ?: primaryInt

        // Generate deep rich dark background from dominant hue
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(primaryInt, hsv)
        hsv[1] = (hsv[1] * 0.75f).coerceIn(0.2f, 0.8f) // saturated
        hsv[2] = 0.08f // very dark background
        val bgInt = android.graphics.Color.HSVToColor(hsv)

        hsv[2] = 0.15f // slightly lighter surface
        val surfaceInt = android.graphics.Color.HSVToColor(hsv)

        val primaryColor = Color(primaryInt)
        val secondaryColor = Color(secondaryInt)
        val accentColor = Color(accentInt)

        return ThemeColors(
            primary = primaryColor,
            secondary = secondaryColor,
            accent = accentColor,
            background = Color(bgInt),
            surface = Color(surfaceInt),
            glassColor = primaryColor.copy(alpha = 0.22f),
            glowColor = primaryColor,
            onPrimary = Color.White,
            onBackground = Color(0xFFF0F9FF),
            isDark = true
        )
    }
}
