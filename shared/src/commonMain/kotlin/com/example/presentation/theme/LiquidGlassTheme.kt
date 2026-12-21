package com.example.presentation.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.presentation.platform.ApplyPlatformSystemBars
import com.example.shared.resources.Res
import com.example.shared.resources.jetbrains_mono
import com.example.shared.resources.manrope
import org.jetbrains.compose.resources.Font

val LocalManropeFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.SansSerif }
val LocalLiquidMonoFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.Monospace }

@Composable
fun rememberManropeFontFamily(): FontFamily {
    val fNormal = Font(Res.font.manrope, FontWeight.Normal)
    val fMedium = Font(Res.font.manrope, FontWeight.Medium)
    val fSemiBold = Font(Res.font.manrope, FontWeight.SemiBold)
    val fBold = Font(Res.font.manrope, FontWeight.Bold)
    val fExtraBold = Font(Res.font.manrope, FontWeight.ExtraBold)
    return remember(fNormal, fMedium, fSemiBold, fBold, fExtraBold) {
        FontFamily(fNormal, fMedium, fSemiBold, fBold, fExtraBold)
    }
}

@Composable
fun rememberLiquidMonoFontFamily(): FontFamily {
    val fNormal = Font(Res.font.jetbrains_mono, FontWeight.Normal)
    val fMedium = Font(Res.font.jetbrains_mono, FontWeight.Medium)
    val fBold = Font(Res.font.jetbrains_mono, FontWeight.Bold)
    return remember(fNormal, fMedium, fBold) {
        FontFamily(fNormal, fMedium, fBold)
    }
}

fun buildAppTypography(manropeFamily: FontFamily): Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = manropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = manropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontFamily = manropeFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = manropeFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = manropeFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = manropeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = manropeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = manropeFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = manropeFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = manropeFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = manropeFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

data class ThemeColors(
    val primary: Color,
    val secondary: Color,
    val accent: Color,
    val background: Color,
    val surface: Color,
    val glassColor: Color,
    val glowColor: Color,
    val onPrimary: Color,
    val onBackground: Color,
    val textSecondaryColor: Color? = null,
    val textTertiaryColor: Color? = null,
    val isDark: Boolean
)

data class LiquidColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceGlass: Color,
    val surfaceGlassBorder: Color,
    val surfaceCard: Color,
    val primaryGradient: Brush,
    val accentCyan: Color,
    val accentViolet: Color,
    val accentPink: Color,
    val accentAmber: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val glassBorder: BorderStroke,
    val glowBorder: BorderStroke,
    val bottomBarGlass: Color,
    val visualizerColor: Color,
    val primary: Color = accentCyan,
    val secondary: Color = accentViolet,
    val accent: Color = accentViolet,
    val glassColor: Color = surfaceGlass,
    val glowColor: Color = accentCyan
)

val LocalLiquidColors = staticCompositionLocalOf<LiquidColors> {
    error("No LiquidColors provided")
}

object LiquidSprings {
    const val LIQUID_DAMPING = 0.8f

    fun <T> bouncy() = spring<T>(
        dampingRatio = LIQUID_DAMPING,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> fluid() = spring<T>(
        dampingRatio = LIQUID_DAMPING,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> snappy() = spring<T>(
        dampingRatio = LIQUID_DAMPING,
        stiffness = Spring.StiffnessMediumLow
    )
}

fun getThemeColors(theme: AppTheme, isDarkPreferred: Boolean = false): ThemeColors = when (theme) {
    AppTheme.WATER_ON_SAND -> if (isDarkPreferred) {
        ThemeColors(
            primary = Color(0xFF5D9690),
            secondary = Color(0xFF83B0AA),
            accent = Color(0xFF83B0AA),
            background = Color(0xFF151E1C),
            surface = Color(0x14FFFFFF),
            glassColor = Color(0x225D9690),
            glowColor = Color(0xFF5D9690),
            onPrimary = Color(0xFF0E1514),
            onBackground = Color(0xFFE6ECEA),
            textSecondaryColor = Color(0xFF93A6A2),
            isDark = true
        )
    } else {
        ThemeColors(
            primary = Color(0xFF4F8C85),
            secondary = Color(0xFF74A8A1),
            accent = Color(0xFF74A8A1),
            background = Color(0xFFF2ECE2),
            surface = Color(0x99FFFFFF),
            glassColor = Color(0x2A4F8C85),
            glowColor = Color(0xFF4F8C85),
            onPrimary = Color.White,
            onBackground = Color(0xFF382D24),
            textSecondaryColor = Color(0xFF7E7165),
            textTertiaryColor = Color(0xFF9E9185),
            isDark = false
        )
    }
    AppTheme.DEEP_OCEAN -> ThemeColors(
        // Ocean Glass: abyss navy, ocean-blue glass, and clear aqua interaction accents.
        primary = Color(0xFF087F9B),
        secondary = Color(0xFF36B8C8),
        accent = Color(0xFF63D9DE),
        background = Color(0xFF061B2B),
        surface = Color(0xFF0B2A3D),
        glassColor = Color(0x3036B8C8),
        glowColor = Color(0xFF36C5D8),
        onPrimary = Color(0xFFF2FCFF),
        onBackground = Color(0xFFE7F7FA),
        textSecondaryColor = Color(0xFFA0C5D1),
        textTertiaryColor = Color(0xFF78A7B8),
        isDark = true
    )
    AppTheme.COFFEE_CREAM -> ThemeColors(
        primary = Color(0xFF6B4F3B),
        secondary = Color(0xFFB59B78),
        accent = Color(0xFFB59B78),
        background = Color(0xFFF2ECE4),
        surface = Color(0x99FFFFFF),
        glassColor = Color(0x28B59B78),
        glowColor = Color(0xFF6B4F3B),
        onPrimary = Color.White,
        onBackground = Color(0xFF362417),
        textSecondaryColor = Color(0xFF786455),
        textTertiaryColor = Color(0xFF9C8B7E),
        isDark = false
    )
    AppTheme.WINE_ROSE -> ThemeColors(
        primary = Color(0xFF703840),
        secondary = Color(0xFFBA9196),
        accent = Color(0xFFBA9196),
        background = Color(0xFFF4ECEE),
        surface = Color(0x99FFFFFF),
        glassColor = Color(0x28BA9196),
        glowColor = Color(0xFF703840),
        onPrimary = Color.White,
        onBackground = Color(0xFF361A1E),
        textSecondaryColor = Color(0xFF7D585E),
        textTertiaryColor = Color(0xFFA08489),
        isDark = false
    )
    AppTheme.MINT_WATER -> ThemeColors(
        primary = Color(0xFF518F7D),
        secondary = Color(0xFF8AB5A7),
        accent = Color(0xFF8AB5A7),
        background = Color(0xFFEEF4F1),
        surface = Color(0x99FFFFFF),
        glassColor = Color(0x288AB5A7),
        glowColor = Color(0xFF518F7D),
        onPrimary = Color.White,
        onBackground = Color(0xFF1F3831),
        textSecondaryColor = Color(0xFF5B7870),
        textTertiaryColor = Color(0xFF889E97),
        isDark = false
    )
    AppTheme.SUNSET_LIQUID -> ThemeColors(
        primary = Color(0xFFA86C58),
        secondary = Color(0xFFC79573),
        accent = Color(0xFFC79573),
        background = Color(0xFFF6EDE5),
        surface = Color(0x99FFFFFF),
        glassColor = Color(0x28C79573),
        glowColor = Color(0xFFA86C58),
        onPrimary = Color.White,
        onBackground = Color(0xFF38231C),
        textSecondaryColor = Color(0xFF825D52),
        textTertiaryColor = Color(0xFFA6857C),
        isDark = false
    )
    AppTheme.COSMIC_FLUID -> ThemeColors(
        primary = Color(0xFF564775),
        secondary = Color(0xFF7C6B9E),
        accent = Color(0xFF7C6B9E),
        background = Color(0xFF120F1B),
        surface = Color(0xFF1E192B),
        glassColor = Color(0x287C6B9E),
        glowColor = Color(0xFF7C6B9E),
        onPrimary = Color.White,
        onBackground = Color(0xFFECE7F2),
        textSecondaryColor = Color(0xFFA89BB8),
        isDark = true
    )
    AppTheme.CULTURAL_RUSSIA -> ThemeColors(
        primary = Color(0xFF537AA8),
        secondary = Color(0xFF8BA9CC),
        accent = Color(0xFFAEC4DF),
        background = Color(0xFF0C1522),
        surface = Color(0xFF152235),
        glassColor = Color(0x2A537AA8),
        glowColor = Color(0xFF537AA8),
        onPrimary = Color(0xFFF3F6FA),
        onBackground = Color(0xFFEAF0F7),
        textSecondaryColor = Color(0xFF9FB4CC),
        isDark = true
    )
    AppTheme.CULTURAL_BELARUS -> ThemeColors(
        primary = Color(0xFF9E4444),
        secondary = Color(0xFFC27A74),
        accent = Color(0xFF7D3535),
        background = Color(0xFFF3EFE8),
        surface = Color(0x9EFFFFFF),
        glassColor = Color(0x249E4444),
        glowColor = Color(0xFF9E4444),
        onPrimary = Color(0xFFFAF7F2),
        onBackground = Color(0xFF2D211E),
        textSecondaryColor = Color(0xFF6F5D59),
        textTertiaryColor = Color(0xFF94837E),
        isDark = false
    )
    AppTheme.CULTURAL_UKRAINE -> ThemeColors(
        primary = Color(0xFF4B7BA6),
        secondary = Color(0xFFC7A858),
        accent = Color(0xFFC7A858),
        background = Color(0xFF0B1624),
        surface = Color(0xFF142438),
        glassColor = Color(0x284B7BA6),
        glowColor = Color(0xFFC7A858),
        onPrimary = Color(0xFFF4F6F9),
        onBackground = Color(0xFFEBEFF5),
        textSecondaryColor = Color(0xFFA0B3C7),
        isDark = true
    )
    AppTheme.CULTURAL_ENGLAND -> ThemeColors(
        primary = Color(0xFFB39752),
        secondary = Color(0xFF5F7A96),
        accent = Color(0xFFCBB682),
        background = Color(0xFF0C141F),
        surface = Color(0xFF142030),
        glassColor = Color(0x2C1B2D44),
        glowColor = Color(0xFFB39752),
        onPrimary = Color(0xFF10151C),
        onBackground = Color(0xFFEDEAE2),
        textSecondaryColor = Color(0xFF9BA6B2),
        isDark = true
    )
    AppTheme.CULTURAL_POLAND -> ThemeColors(
        primary = Color(0xFFB88440),
        secondary = Color(0xFFA14954),
        accent = Color(0xFFCFA76E),
        background = Color(0xFF16110D),
        surface = Color(0xFF241B15),
        glassColor = Color(0x28B88440),
        glowColor = Color(0xFFB88440),
        onPrimary = Color(0xFF150F0A),
        onBackground = Color(0xFFF3ECE4),
        textSecondaryColor = Color(0xFFB3A190),
        isDark = true
    )
    AppTheme.CULTURAL_KAZAKHSTAN -> ThemeColors(
        primary = Color(0xFF458C84),
        secondary = Color(0xFFB59448),
        accent = Color(0xFFC9AE6D),
        background = Color(0xFF0A1717),
        surface = Color(0xFF122625),
        glassColor = Color(0x2A458C84),
        glowColor = Color(0xFF458C84),
        onPrimary = Color(0xFFF2F7F6),
        onBackground = Color(0xFFE6F0EE),
        textSecondaryColor = Color(0xFF93ACA8),
        isDark = true
    )
    AppTheme.CULTURAL_BULGARIA -> ThemeColors(
        primary = Color(0xFFA86481),
        secondary = Color(0xFF4F8E73),
        accent = Color(0xFF70A88E),
        background = Color(0xFF160E14),
        surface = Color(0xFF231720),
        glassColor = Color(0x28A86481),
        glowColor = Color(0xFFA86481),
        onPrimary = Color(0xFFF9F3F6),
        onBackground = Color(0xFFF2EAF0),
        textSecondaryColor = Color(0xFFB098A6),
        isDark = true
    )
    AppTheme.CULTURAL_CHINA -> ThemeColors(
        primary = Color(0xFFA84A4A),
        secondary = Color(0xFFC29548),
        accent = Color(0xFFD6B87A),
        background = Color(0xFF160B0C),
        surface = Color(0xFF241315),
        glassColor = Color(0x2EA84A4A),
        glowColor = Color(0xFFC29548),
        onPrimary = Color(0xFFFAF3EE),
        onBackground = Color(0xFFF5ECE6),
        textSecondaryColor = Color(0xFFB59A92),
        isDark = true
    )
    AppTheme.AQUA_GLASS -> ThemeColors(
        primary = Color(0xFF4A8F9E),
        secondary = Color(0xFF6873A6),
        accent = Color(0xFF6873A6),
        background = Color(0xFF0A141E),
        surface = Color(0xFF11202E),
        glassColor = Color(0x264A8F9E),
        glowColor = Color(0xFF4A8F9E),
        onPrimary = Color(0xFFF2F7FA),
        onBackground = Color(0xFFE6EEF4),
        textSecondaryColor = Color(0xFF8FA7B8),
        isDark = true
    )
    AppTheme.AMBER_GLOW -> ThemeColors(
        primary = Color(0xFFB87B3A),
        secondary = Color(0xFFC2A65C),
        accent = Color(0xFFC2A65C),
        background = Color(0xFF14100B),
        surface = Color(0xFF211A12),
        glassColor = Color(0x26B87B3A),
        glowColor = Color(0xFFB87B3A),
        onPrimary = Color(0xFF120E09),
        onBackground = Color(0xFFF4EDE1),
        textSecondaryColor = Color(0xFFB0A08A),
        isDark = true
    )
    AppTheme.VIOLET_DREAM -> ThemeColors(
        primary = Color(0xFF84639C),
        secondary = Color(0xFFA65B7A),
        accent = Color(0xFFA65B7A),
        background = Color(0xFF120C1A),
        surface = Color(0xFF1E152B),
        glassColor = Color(0x2684639C),
        glowColor = Color(0xFF84639C),
        onPrimary = Color(0xFFF6F1FA),
        onBackground = Color(0xFFEFEAF4),
        textSecondaryColor = Color(0xFFA898B5),
        isDark = true
    )
    AppTheme.OBSIDIAN -> ThemeColors(
        primary = Color(0xFF4C8E6A),
        secondary = Color(0xFF47877D),
        accent = Color(0xFF47877D),
        background = Color(0xFF060809),
        surface = Color(0xFF101514),
        glassColor = Color(0x244C8E6A),
        glowColor = Color(0xFF4C8E6A),
        onPrimary = Color(0xFFF2F7F4),
        onBackground = Color(0xFFEDF2EF),
        textSecondaryColor = Color(0xFF8E9E95),
        isDark = true
    )
    AppTheme.ROSE_QUARTZ -> ThemeColors(
        primary = Color(0xFFB3667D),
        secondary = Color(0xFFC48B92),
        accent = Color(0xFFC48B92),
        background = Color(0xFFF8F2F3),
        surface = Color(0xFFFFFFFF),
        glassColor = Color(0x2CB3667D),
        glowColor = Color(0xFFB3667D),
        onPrimary = Color.White,
        onBackground = Color(0xFF2D1B22),
        textSecondaryColor = Color(0xFF7D5D66),
        isDark = false
    )
    AppTheme.NEON_PULSE -> ThemeColors(
        primary = Color(0xFF9A589C),
        secondary = Color(0xFF4D8F96),
        accent = Color(0xFF4D8F96),
        background = Color(0xFF0E0914),
        surface = Color(0xFF191224),
        glassColor = Color(0x269A589C),
        glowColor = Color(0xFF4D8F96),
        onPrimary = Color.White,
        onBackground = Color(0xFFF0EAF4),
        textSecondaryColor = Color(0xFFA498B0),
        isDark = true
    )
    AppTheme.FOREST_NIGHT -> ThemeColors(
        primary = Color(0xFF3E755B),
        secondary = Color(0xFF5F997B),
        accent = Color(0xFF78AB8E),
        background = Color(0xFF081410),
        surface = Color(0xFF142B22),
        glassColor = Color(0x265F997B),
        glowColor = Color(0xFF5F997B),
        onPrimary = Color.White,
        onBackground = Color(0xFFE6EFEA),
        textSecondaryColor = Color(0xFF8EA89A),
        isDark = true
    )
    AppTheme.SUNSET_GLOW -> ThemeColors(
        primary = Color(0xFFB86A4D),
        secondary = Color(0xFFC48850),
        accent = Color(0xFFC89B54),
        background = Color(0xFF160E0B),
        surface = Color(0xFF261813),
        glassColor = Color(0x26B86A4D),
        glowColor = Color(0xFFB86A4D),
        onPrimary = Color.White,
        onBackground = Color(0xFFF6EDE6),
        textSecondaryColor = Color(0xFFB39B8F),
        isDark = true
    )
    AppTheme.ARCTIC_ICE -> ThemeColors(
        primary = Color(0xFF5E99A8),
        secondary = Color(0xFF7CB0BF),
        accent = Color(0xFFC8DFE6),
        background = Color(0xFF0B151D),
        surface = Color(0xFF142430),
        glassColor = Color(0x265E99A8),
        glowColor = Color(0xFF7CB0BF),
        onPrimary = Color(0xFF07131A),
        onBackground = Color(0xFFE4EFF4),
        textSecondaryColor = Color(0xFF91AAB8),
        isDark = true
    )
    AppTheme.ROYAL_GOLD -> ThemeColors(
        primary = Color(0xFFB89B4D),
        secondary = Color(0xFFCFC096),
        accent = Color(0xFFD6BC74),
        background = Color(0xFF100F17),
        surface = Color(0xFF1B1A28),
        glassColor = Color(0x26B89B4D),
        glowColor = Color(0xFFB89B4D),
        onPrimary = Color(0xFF120E04),
        onBackground = Color(0xFFF5F2E6),
        textSecondaryColor = Color(0xFFA8A396),
        isDark = true
    )
    AppTheme.ADAPTIVE -> ThemeColors(
        primary = Color(0xFF4F8C85),
        secondary = Color(0xFF74A8A1),
        accent = Color(0xFF74A8A1),
        background = Color(0xFFF2ECE2),
        surface = Color(0x99FFFFFF),
        glassColor = Color(0x2A4F8C85),
        glowColor = Color(0xFF4F8C85),
        onPrimary = Color.White,
        onBackground = Color(0xFF382D24),
        isDark = false
    )
}

fun ThemeColors.toLiquidColors(culturalStyle: CulturalStyle? = null): LiquidColors {
    val effPrimary = if (culturalStyle != null) lerp(primary, culturalStyle.primaryAccent, 0.42f) else primary
    val effSecondary = if (culturalStyle != null) lerp(secondary, culturalStyle.secondaryAccent, 0.40f) else secondary
    val effAccent = if (culturalStyle != null) lerp(accent, culturalStyle.secondaryAccent, 0.40f) else accent

    val textPrimary = onBackground
    val textSecondary = textSecondaryColor ?: (if (isDark) onBackground.copy(alpha = 0.70f) else onBackground.copy(alpha = 0.64f))
    val textTertiary = textTertiaryColor ?: (if (isDark) onBackground.copy(alpha = 0.45f) else onBackground.copy(alpha = 0.42f))

    val baseSurfaceGlass = if (isDark) surface.copy(alpha = 0.56f) else Color(0xCCFFFFFF)
    val surfaceGlass = if (culturalStyle != null) {
        lerp(baseSurfaceGlass, culturalStyle.glassTint.copy(alpha = if (isDark) 0.58f else 0.78f), 0.34f)
    } else {
        baseSurfaceGlass
    }
    val surfaceGlassBorder = if (isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        lerp(Color.White.copy(alpha = 0.78f), effPrimary.copy(alpha = 0.28f), 0.32f)
    }
    val baseCard = if (isDark) surface.copy(alpha = 0.42f) else Color(0xDAFFFFFF)
    val surfaceCard = if (culturalStyle != null) {
        lerp(baseCard, culturalStyle.glassTint.copy(alpha = if (isDark) 0.48f else 0.70f), 0.26f)
    } else {
        baseCard
    }
    val glassBorder = BorderStroke(1.dp, surfaceGlassBorder)
    val glowBorder = BorderStroke(
        1.dp,
        lerp(
            surfaceGlassBorder,
            effPrimary.copy(alpha = if (isDark) 0.55f else 0.48f),
            0.38f
        )
    )
    val bottomBarGlass = background.copy(alpha = 0.92f)

    return LiquidColors(
        isDark = isDark,
        background = background,
        surface = surface,
        surfaceGlass = surfaceGlass,
        surfaceGlassBorder = surfaceGlassBorder,
        surfaceCard = surfaceCard,
        primaryGradient = culturalStyle?.playButtonBrush ?: Brush.linearGradient(listOf(effPrimary, effAccent)),
        accentCyan = effPrimary,
        accentViolet = effAccent,
        accentPink = effSecondary,
        accentAmber = effPrimary,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        textTertiary = textTertiary,
        glassBorder = glassBorder,
        glowBorder = glowBorder,
        bottomBarGlass = bottomBarGlass,
        visualizerColor = effPrimary,
        primary = effPrimary,
        secondary = effSecondary,
        accent = effAccent,
        glassColor = culturalStyle?.glassTint ?: glassColor,
        glowColor = culturalStyle?.glowColor ?: glowColor
    )
}

@Composable
fun LiquidGlassTheme(
    appTheme: AppTheme = AppTheme.WATER_ON_SAND,
    language: AppLanguage = AppLanguage.RUSSIAN,
    adaptiveColors: ThemeColors? = null,
    isDarkPreferred: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val targetColors = if (appTheme == AppTheme.ADAPTIVE && adaptiveColors != null) {
        adaptiveColors
    } else {
        getThemeColors(appTheme, isDarkPreferred)
    }

    val animPrimary by animateColorAsState(
        targetValue = targetColors.primary,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "animPrimary"
    )
    val animSecondary by animateColorAsState(
        targetValue = targetColors.secondary,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "animSecondary"
    )
    val animAccent by animateColorAsState(
        targetValue = targetColors.accent,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "animAccent"
    )
    val animBackground by animateColorAsState(
        targetValue = targetColors.background,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "animBackground"
    )
    val animSurface by animateColorAsState(
        targetValue = targetColors.surface,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "animSurface"
    )

    val effectiveCulturalLanguage = appTheme.culturalLanguage ?: language
    val culturalStyle = getCulturalStyle(effectiveCulturalLanguage, targetColors.isDark)
    val themeColors = targetColors.copy(
        primary = animPrimary,
        secondary = animSecondary,
        accent = animAccent,
        background = animBackground,
        surface = animSurface,
        glassColor = animPrimary.copy(alpha = if (targetColors.isDark) 0.18f else 0.32f),
        glowColor = animPrimary
    )
    val liquidColors = themeColors.toLiquidColors(culturalStyle)

    ApplyPlatformSystemBars(isDark = liquidColors.isDark)

    val materialColorScheme = if (liquidColors.isDark) {
        darkColorScheme(
            primary = liquidColors.primary,
            secondary = liquidColors.secondary,
            tertiary = liquidColors.accent,
            background = liquidColors.background,
            surface = liquidColors.surface,
            onPrimary = themeColors.onPrimary,
            onSecondary = Color.White,
            onBackground = liquidColors.textPrimary,
            onSurface = liquidColors.textPrimary
        )
    } else {
        lightColorScheme(
            primary = liquidColors.primary,
            secondary = liquidColors.secondary,
            tertiary = liquidColors.accent,
            background = liquidColors.background,
            surface = liquidColors.surface,
            onPrimary = themeColors.onPrimary,
            onSecondary = Color.White,
            onBackground = liquidColors.textPrimary,
            onSurface = liquidColors.textPrimary
        )
    }

    val manropeFontFamily = rememberManropeFontFamily()
    val liquidMonoFontFamily = rememberLiquidMonoFontFamily()
    val typography = remember(manropeFontFamily) { buildAppTypography(manropeFontFamily) }

    CompositionLocalProvider(
        LocalLiquidColors provides liquidColors,
        LocalCulturalStyle provides culturalStyle,
        LocalManropeFontFamily provides manropeFontFamily,
        LocalLiquidMonoFontFamily provides liquidMonoFontFamily
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = typography,
            content = content
        )
    }
}
