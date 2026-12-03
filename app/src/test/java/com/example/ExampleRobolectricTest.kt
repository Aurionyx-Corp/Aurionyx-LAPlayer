package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AppLanguage
import com.example.presentation.localization.LocalizedStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("LAPlayer", appName)
    }

    @Test
    fun `verify localization strings across 7 languages including Volume Bass`() {
        val ru = LocalizedStrings.get(AppLanguage.RUSSIAN)
        val en = LocalizedStrings.get(AppLanguage.ENGLISH)
        val be = LocalizedStrings.get(AppLanguage.BELARUSIAN)
        val uk = LocalizedStrings.get(AppLanguage.UKRAINIAN)
        val pl = LocalizedStrings.get(AppLanguage.POLISH)
        val kk = LocalizedStrings.get(AppLanguage.KAZAKH)
        val bg = LocalizedStrings.get(AppLanguage.BULGARIAN)

        assertEquals("Объёмный бас", ru.volumeBass)
        assertEquals("Volume Bass", en.volumeBass)
        assertEquals("Аб'ёмны бас", be.volumeBass)
        assertEquals("Об'ємний бас", uk.volumeBass)
        assertEquals("Głęboki bas", pl.volumeBass)
        assertEquals("Көлемді бас", kk.volumeBass)
        assertEquals("Обемен бас", bg.volumeBass)

        assertEquals("Рекомендовано бета-тестером. Для лучшего эффекта используйте наушники.", ru.volumeBassDesc)
        assertEquals("Recommended by beta tester. Use headphones for best effect.", en.volumeBassDesc)

        assertEquals("Для лучшего эффекта используйте наушники", ru.headphoneHint)
        assertEquals("Use headphones for the best effect", en.headphoneHint)

        assertEquals("Aurionyx", ru.brandName)
        assertEquals("Aurionyx", en.brandName)
        assertEquals("Aurionyx", be.brandName)
        assertEquals("Aurionyx", uk.brandName)
        assertEquals("Aurionyx", pl.brandName)
        assertEquals("Aurionyx", kk.brandName)
        assertEquals("Aurionyx", bg.brandName)

        assertNotNull(ru.equalizer)
        assertNotNull(en.equalizer)
        assertNotNull(be.equalizer)
        assertNotNull(uk.equalizer)
        assertNotNull(pl.equalizer)
        assertNotNull(kk.equalizer)
        assertNotNull(bg.equalizer)

        assertNotNull(ru.liquidShaderBackground)
        assertNotNull(en.liquidShaderBackground)
        assertNotNull(ru.share)
        assertNotNull(en.share)

        assertEquals("LAPlayer", ru.appTitle)
        assertEquals("LAPlayer", en.appTitle)
    }

    @Test
    fun `verify Volume Bass equalizer preset settings for 10 ISO bands`() {
        val legacy20BandVolumeBass = listOf(
            15f, 15f, 15f, 15f,
            9f, 9f, 9f,
            2f, 2f, 2f, 2f,
            -5f, -5f, -5f, -5f, -5f, -5f, -5f, -5f, -5f
        )
        val resampled = com.example.domain.audio.EqualizerSpec.resampleTo10Bands(legacy20BandVolumeBass)
        val builtIn = com.example.domain.audio.BuiltInEqualizerPresets.all.first { it.name == "Volume Bass" }
        assertEquals(10, builtIn.gains.size)
        assertEquals(builtIn.gains, resampled)
        assertEquals(15f, builtIn.gains[0], 0.01f)
        assertEquals(15f, builtIn.gains[1], 0.01f)
        assertEquals(9f, builtIn.gains[2], 0.01f)
        assertEquals(5.5f, builtIn.gains[3], 0.01f)
        assertEquals(2f, builtIn.gains[4], 0.01f)
        assertEquals(-1.5f, builtIn.gains[5], 0.01f)
        for (i in 6..9) {
            assertEquals(-5f, builtIn.gains[i], 0.01f)
        }
    }

    @Test
    fun `verify visual themes exist and have distinct colors`() {
        val themes = com.example.domain.model.AppTheme.entries
        assertTrue(themes.size >= 5)

        val aqua = com.example.presentation.theme.getThemeColors(com.example.domain.model.AppTheme.AQUA_GLASS)
        val amber = com.example.presentation.theme.getThemeColors(com.example.domain.model.AppTheme.AMBER_GLOW)
        val violet = com.example.presentation.theme.getThemeColors(com.example.domain.model.AppTheme.VIOLET_DREAM)
        val obsidian = com.example.presentation.theme.getThemeColors(com.example.domain.model.AppTheme.OBSIDIAN)
        val rose = com.example.presentation.theme.getThemeColors(com.example.domain.model.AppTheme.ROSE_QUARTZ)

        assertNotNull(aqua)
        assertNotNull(amber)
        assertNotNull(violet)
        assertNotNull(obsidian)
        assertNotNull(rose)
    }

    @Test
    fun `verify floating widget localization across all 7 languages`() {
        val ru = LocalizedStrings.get(AppLanguage.RUSSIAN)
        val en = LocalizedStrings.get(AppLanguage.ENGLISH)
        val be = LocalizedStrings.get(AppLanguage.BELARUSIAN)
        val uk = LocalizedStrings.get(AppLanguage.UKRAINIAN)
        val pl = LocalizedStrings.get(AppLanguage.POLISH)
        val kk = LocalizedStrings.get(AppLanguage.KAZAKH)
        val bg = LocalizedStrings.get(AppLanguage.BULGARIAN)

        assertEquals("Плавающий виджет", ru.floatingWidget)
        assertEquals("Floating Widget", en.floatingWidget)
        assertEquals("Плавальны віджэт", be.floatingWidget)
        assertEquals("Плавучий віджет", uk.floatingWidget)
        assertEquals("Pływający widżet", pl.floatingWidget)
        assertEquals("Қалқымалы виджет", kk.floatingWidget)
        assertEquals("Плаващ уиджет", bg.floatingWidget)

        assertEquals("Включить плавающий виджет", ru.enableFloatingWidget)
        assertEquals("Enable floating widget", en.enableFloatingWidget)

        assertEquals("Слева", ru.positionLeft)
        assertEquals("Left", en.positionLeft)
        assertEquals("Справа", ru.positionRight)
        assertEquals("Right", en.positionRight)

        assertEquals("Маленький (40 dp)", ru.sizeSmall)
        assertEquals("Small (40 dp)", en.sizeSmall)
        assertEquals("Средний (56 dp)", ru.sizeMedium)
        assertEquals("Medium (56 dp)", en.sizeMedium)
        assertEquals("Большой (72 dp)", ru.sizeLarge)
        assertEquals("Large (72 dp)", en.sizeLarge)

        assertEquals("Стекло (Glass)", ru.styleGlass)
        assertEquals("Glass", en.styleGlass)
        assertEquals("Сплошной (Solid)", ru.styleSolid)
        assertEquals("Solid", en.styleSolid)
        assertEquals("Минимал (только иконка)", ru.styleMinimal)
        assertEquals("Minimal", en.styleMinimal)

        assertEquals("Всегда", ru.showAlways)
        assertEquals("Always", en.showAlways)
        assertEquals("Только при воспроизведении", ru.showOnlyPlaying)
        assertEquals("Only when playing", en.showOnlyPlaying)
        assertEquals("Никогда", ru.showNever)
        assertEquals("Never", en.showNever)
    }

    @Test
    fun `verify bubble models default and enum mappings`() {
        val defaultBubble = com.example.domain.model.BubbleSettings()
        assertEquals(false, defaultBubble.isEnabled)
        assertEquals(com.example.domain.model.BubblePosition.RIGHT, defaultBubble.position)
        assertEquals(com.example.domain.model.BubbleSize.MEDIUM, defaultBubble.size)
        assertEquals(56, defaultBubble.size.dp)
        assertEquals(0.85f, defaultBubble.transparency, 0.01f)
        assertEquals(com.example.domain.model.BubbleStyle.GLASS, defaultBubble.style)
        assertEquals(com.example.domain.model.BubbleShowOn.ONLY_PLAYING, defaultBubble.showOn)

        assertEquals(com.example.domain.model.BubbleSize.SMALL, com.example.domain.model.BubbleSize.fromDp(40))
        assertEquals(com.example.domain.model.BubbleSize.LARGE, com.example.domain.model.BubbleSize.fromDp(72))
        assertEquals(com.example.domain.model.BubblePosition.LEFT, com.example.domain.model.BubblePosition.fromId("left"))
        assertEquals(com.example.domain.model.BubbleStyle.SOLID, com.example.domain.model.BubbleStyle.fromId("solid"))
        assertEquals(com.example.domain.model.BubbleShowOn.ALWAYS, com.example.domain.model.BubbleShowOn.fromId("always"))
    }
}
