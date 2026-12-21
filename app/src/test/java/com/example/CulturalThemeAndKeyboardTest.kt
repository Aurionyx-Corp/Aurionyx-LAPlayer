package com.example

import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.presentation.components.KeyboardLayoutMode
import com.example.presentation.components.defaultKeyboardLayoutFor
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.screens.getLocalizedDesc
import com.example.presentation.screens.getLocalizedName
import com.example.presentation.theme.getThemeColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CulturalThemeAndKeyboardTest {

    @Test
    fun oceanGlass_isStableDefaultIdentityWithDeepOceanAccessiblePalette() {
        assertEquals("deep_ocean", AppTheme.DEEP_OCEAN.id)
        assertEquals("Ocean Glass", AppTheme.DEEP_OCEAN.displayName)

        val colors = getThemeColors(AppTheme.DEEP_OCEAN)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF061B2B), colors.background)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF0B2A3D), colors.surface)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFE7F7FA), colors.onBackground)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF63D9DE), colors.accent)
    }

    @Test
    fun eightCulturalThemes_mapOneToOneAcrossAllAppLanguagesWithDistinctPalettes() {
        val culturalThemes = AppTheme.entries.filter { it.culturalLanguage != null }
        assertEquals(8, culturalThemes.size)

        val coveredLanguages = culturalThemes.mapNotNull { it.culturalLanguage }.toSet()
        assertEquals(AppLanguage.entries.toSet(), coveredLanguages)

        val primaryColors = culturalThemes.map { getThemeColors(it).primary }.toSet()
        assertEquals(8, primaryColors.size)

        val bgColors = culturalThemes.map { getThemeColors(it).background }.toSet()
        assertEquals(8, bgColors.size)
    }

    @Test
    fun localizedStrings_populateAllNewCulturalAudioAndKeyboardLabelsForEightLanguages() {
        val culturalThemes = AppTheme.entries.filter { it.culturalLanguage != null }

        AppLanguage.entries.forEach { language ->
            val strings = LocalizedStrings.get(language)
            assertTrue(strings.themeSectionCultural.isNotBlank())
            assertTrue(strings.themeSectionSignature.isNotBlank())
            assertTrue(strings.float32EngineTitle.isNotBlank())
            assertTrue(strings.float32EngineDesc.isNotBlank())
            assertTrue(strings.studioDrcTitle.isNotBlank())
            assertTrue(strings.studioDrcDesc.isNotBlank())
            assertTrue(strings.keyboardLayoutSwitchHint.isNotBlank())
            assertTrue(strings.brightness.isNotBlank())
            assertTrue(strings.volumeText.isNotBlank())

            culturalThemes.forEach { theme ->
                val name = theme.getLocalizedName(strings)
                val desc = theme.getLocalizedDesc(strings)
                assertTrue("Blank theme name for ${theme.name} in ${language.code}", name.isNotBlank())
                assertTrue("Blank theme desc for ${theme.name} in ${language.code}", desc.isNotBlank())
            }
        }
    }

    @Test
    fun inAppKeyboard_matchesAppLanguageAndCyclesAllSevenLayoutsCleanly() {
        assertEquals(KeyboardLayoutMode.RU, defaultKeyboardLayoutFor(AppLanguage.RUSSIAN))
        assertEquals(KeyboardLayoutMode.BE, defaultKeyboardLayoutFor(AppLanguage.BELARUSIAN))
        assertEquals(KeyboardLayoutMode.UK, defaultKeyboardLayoutFor(AppLanguage.UKRAINIAN))
        assertEquals(KeyboardLayoutMode.PL, defaultKeyboardLayoutFor(AppLanguage.POLISH))
        assertEquals(KeyboardLayoutMode.KK, defaultKeyboardLayoutFor(AppLanguage.KAZAKH))
        assertEquals(KeyboardLayoutMode.BG, defaultKeyboardLayoutFor(AppLanguage.BULGARIAN))
        assertEquals(KeyboardLayoutMode.EN, defaultKeyboardLayoutFor(AppLanguage.ENGLISH))
        assertEquals(KeyboardLayoutMode.EN, defaultKeyboardLayoutFor(AppLanguage.CHINESE))

        val visited = mutableListOf<KeyboardLayoutMode>()
        var mode = KeyboardLayoutMode.EN
        repeat(KeyboardLayoutMode.entries.size) {
            visited += mode
            mode = mode.next()
        }
        assertEquals(KeyboardLayoutMode.entries.toSet(), visited.toSet())
        assertNotNull(mode)
        assertEquals(KeyboardLayoutMode.EN, mode)
    }
}
