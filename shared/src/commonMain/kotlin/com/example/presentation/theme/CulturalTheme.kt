package com.example.presentation.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppLanguage

data class CulturalStyle(
    val language: AppLanguage,
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val glassTint: Color,
    val frostHighlight: Color,
    val glowColor: Color,
    val playButtonBrush: Brush,
    val progressTrackBrush: Brush,
    val progressGlowColor: Color,
    val sliderThumbOuter: Color,
    val sliderThumbInner: Color,
    val currentTrackBorder: BorderStroke?,
    val motifTintPrimary: Color,
    val motifTintSecondary: Color
)

val LocalCulturalStyle = staticCompositionLocalOf {
    getCulturalStyle(AppLanguage.RUSSIAN, isDark = false)
}

fun getCulturalStyle(language: AppLanguage, isDark: Boolean): CulturalStyle {
    return when (language) {
        AppLanguage.RUSSIAN -> {
            // Matte Gzhel porcelain: muted Delft cobalt + porcelain mist
            val cobalt = if (isDark) Color(0xFF5D7EA8) else Color(0xFF2D4E7E)
            val skyFrost = if (isDark) Color(0xFF9CB4D4) else Color(0xFF6B8CB8)
            val frost = Color(0xFFECEFF4)
            CulturalStyle(
                language = language,
                primaryAccent = cobalt,
                secondaryAccent = skyFrost,
                glassTint = if (isDark) Color(0x331B3258) else Color(0x286B8CB8),
                frostHighlight = frost.copy(alpha = if (isDark) 0.14f else 0.44f),
                glowColor = cobalt,
                playButtonBrush = Brush.linearGradient(listOf(cobalt, skyFrost)),
                progressTrackBrush = Brush.horizontalGradient(listOf(cobalt, skyFrost)),
                progressGlowColor = cobalt,
                sliderThumbOuter = frost,
                sliderThumbInner = cobalt,
                currentTrackBorder = null,
                motifTintPrimary = cobalt,
                motifTintSecondary = frost
            )
        }

        AppLanguage.BELARUSIAN -> {
            // Matte Rushnyk embroidery: madder crimson & unbleached flaxen linen
            val rushnykRed = Color(0xFFA64242)
            val linenWhite = Color(0xFFF0EDE6)
            val warmMadder = Color(0xFFBA6565)
            CulturalStyle(
                language = language,
                primaryAccent = if (isDark) warmMadder else rushnykRed,
                secondaryAccent = linenWhite,
                glassTint = if (isDark) Color(0x30521B1B) else Color(0x1FA64242),
                frostHighlight = linenWhite.copy(alpha = if (isDark) 0.12f else 0.42f),
                glowColor = rushnykRed,
                playButtonBrush = Brush.linearGradient(listOf(rushnykRed, warmMadder)),
                progressTrackBrush = Brush.horizontalGradient(listOf(rushnykRed, Color(0xFFC47A7A))),
                progressGlowColor = rushnykRed,
                sliderThumbOuter = linenWhite,
                sliderThumbInner = rushnykRed,
                currentTrackBorder = BorderStroke(
                    width = 0.85.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            rushnykRed.copy(alpha = 0.45f),
                            linenWhite.copy(alpha = 0.35f),
                            rushnykRed.copy(alpha = 0.45f)
                        )
                    )
                ),
                motifTintPrimary = rushnykRed,
                motifTintSecondary = linenWhite
            )
        }

        AppLanguage.UKRAINIAN -> {
            // Matte Petrykivka: muted cerulean + ochre sunflower
            val azureBlue = if (isDark) Color(0xFF4F7FA8) else Color(0xFF2D5B85)
            val ochreYellow = Color(0xFFC9AA5B)
            CulturalStyle(
                language = language,
                primaryAccent = azureBlue,
                secondaryAccent = ochreYellow,
                glassTint = if (isDark) Color(0x301B3C5E) else Color(0x202D5B85),
                frostHighlight = ochreYellow.copy(alpha = if (isDark) 0.12f else 0.20f),
                glowColor = azureBlue,
                playButtonBrush = Brush.linearGradient(listOf(ochreYellow, azureBlue)),
                progressTrackBrush = Brush.horizontalGradient(listOf(ochreYellow, azureBlue)),
                progressGlowColor = azureBlue,
                sliderThumbOuter = Color(0xFFF5F3ED),
                sliderThumbInner = azureBlue,
                currentTrackBorder = null,
                motifTintPrimary = azureBlue,
                motifTintSecondary = ochreYellow
            )
        }

        AppLanguage.ENGLISH -> {
            // Classic British Noir: deep Savile navy & brushed antique brass
            val britishNavy = if (isDark) Color(0xFF2C425E) else Color(0xFF1A2D45)
            val antiqueGold = Color(0xFFB59A54)
            val champagneGold = Color(0xFFCCBA84)
            CulturalStyle(
                language = language,
                primaryAccent = antiqueGold,
                secondaryAccent = if (isDark) Color(0xFF6A839E) else britishNavy,
                glassTint = if (isDark) Color(0x45121F32) else Color(0x281A2D45),
                frostHighlight = antiqueGold.copy(alpha = if (isDark) 0.10f else 0.16f),
                glowColor = antiqueGold,
                playButtonBrush = Brush.linearGradient(listOf(antiqueGold, champagneGold)),
                progressTrackBrush = Brush.horizontalGradient(listOf(britishNavy, antiqueGold)),
                progressGlowColor = antiqueGold,
                sliderThumbOuter = champagneGold,
                sliderThumbInner = britishNavy,
                currentTrackBorder = null,
                motifTintPrimary = britishNavy,
                motifTintSecondary = antiqueGold
            )
        }

        AppLanguage.POLISH -> {
            // Matte Baltic cognac amber & muted carmine
            val balticAmber = Color(0xFFC28E42)
            val warmHoney = Color(0xFFA67432)
            val polishCrimson = Color(0xFFA33E4D)
            val pureWhite = Color(0xFFF4F1EC)
            CulturalStyle(
                language = language,
                primaryAccent = balticAmber,
                secondaryAccent = polishCrimson,
                glassTint = if (isDark) Color(0x2E4A3210) else Color(0x1DC28E42),
                frostHighlight = pureWhite.copy(alpha = if (isDark) 0.12f else 0.36f),
                glowColor = balticAmber,
                playButtonBrush = Brush.linearGradient(listOf(balticAmber, warmHoney)),
                progressTrackBrush = Brush.horizontalGradient(listOf(warmHoney, balticAmber, Color(0xFFD1AF71))),
                progressGlowColor = balticAmber,
                sliderThumbOuter = pureWhite,
                sliderThumbInner = polishCrimson,
                currentTrackBorder = null,
                motifTintPrimary = balticAmber,
                motifTintSecondary = polishCrimson
            )
        }

        AppLanguage.KAZAKH -> {
            // Matte Steppe mineral turquoise & brushed gold
            val steppeTurquoise = if (isDark) Color(0xFF478E87) else Color(0xFF2B6E68)
            val steppeGold = Color(0xFFB89646)
            CulturalStyle(
                language = language,
                primaryAccent = steppeTurquoise,
                secondaryAccent = steppeGold,
                glassTint = if (isDark) Color(0x30143D3A) else Color(0x20478E87),
                frostHighlight = steppeGold.copy(alpha = if (isDark) 0.12f else 0.18f),
                glowColor = steppeTurquoise,
                playButtonBrush = Brush.linearGradient(listOf(steppeTurquoise, steppeGold)),
                progressTrackBrush = Brush.horizontalGradient(listOf(steppeTurquoise, steppeGold)),
                progressGlowColor = steppeTurquoise,
                sliderThumbOuter = Color(0xFFF3F5F2),
                sliderThumbInner = steppeGold,
                currentTrackBorder = null,
                motifTintPrimary = steppeTurquoise,
                motifTintSecondary = steppeGold
            )
        }

        AppLanguage.BULGARIAN -> {
            // Matte Damask Rose & Sage Valley + subtle Martenitsa silk threads
            val bulgarianRose = if (isDark) Color(0xFFB36888) else Color(0xFF914867)
            val valleyGreen = if (isDark) Color(0xFF529478) else Color(0xFF367358)
            val martenitsaRed = Color(0xFFA84255)
            val martenitsaWhite = Color(0xFFF2EFEA)
            CulturalStyle(
                language = language,
                primaryAccent = bulgarianRose,
                secondaryAccent = valleyGreen,
                glassTint = if (isDark) Color(0x2E472033) else Color(0x1EB36888),
                frostHighlight = valleyGreen.copy(alpha = if (isDark) 0.12f else 0.18f),
                glowColor = bulgarianRose,
                playButtonBrush = Brush.linearGradient(listOf(bulgarianRose, valleyGreen)),
                progressTrackBrush = Brush.horizontalGradient(listOf(bulgarianRose, valleyGreen)),
                progressGlowColor = bulgarianRose,
                sliderThumbOuter = martenitsaWhite,
                sliderThumbInner = martenitsaRed,
                currentTrackBorder = null,
                motifTintPrimary = martenitsaRed,
                motifTintSecondary = martenitsaWhite
            )
        }

        AppLanguage.CHINESE -> {
            // Matte Cinnabar Lacquer & Brushed Bronze Gold
            val imperialRed = if (isDark) Color(0xFFB54E4E) else Color(0xFF8F3333)
            val deepVermilion = Color(0xFF752626)
            val imperialGold = Color(0xFFC29548)
            val softGold = Color(0xFFD6B87A)
            CulturalStyle(
                language = language,
                primaryAccent = imperialRed,
                secondaryAccent = imperialGold,
                glassTint = if (isDark) Color(0x36521818) else Color(0x208F3333),
                frostHighlight = imperialGold.copy(alpha = if (isDark) 0.12f else 0.18f),
                glowColor = imperialRed,
                playButtonBrush = Brush.linearGradient(listOf(deepVermilion, imperialRed, imperialGold)),
                progressTrackBrush = Brush.horizontalGradient(listOf(imperialRed, imperialGold, softGold)),
                progressGlowColor = imperialRed,
                sliderThumbOuter = softGold,
                sliderThumbInner = deepVermilion,
                currentTrackBorder = null,
                motifTintPrimary = imperialGold,
                motifTintSecondary = imperialRed
            )
        }
    }
}
