package com.example

import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.data.translate.OfflineTranslator
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.presentation.components.HarmonyTypewriterText
import com.example.presentation.components.streamTypewriterCharacters
import com.example.presentation.theme.LiquidGlassTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineTranslationAndTypewriterTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun offlineTranslator_maps7MlKitLanguagesAndFlagsKazakhUnsupported() {
        val supported = listOf(
            AppLanguage.RUSSIAN,
            AppLanguage.BELARUSIAN,
            AppLanguage.UKRAINIAN,
            AppLanguage.ENGLISH,
            AppLanguage.POLISH,
            AppLanguage.BULGARIAN,
            AppLanguage.CHINESE
        )
        supported.forEach { lang ->
            assertTrue(
                "Expected ${lang.code} to have ML Kit code",
                OfflineTranslator.toMlKitLanguageCode(lang) != null
            )
        }
        assertNull(OfflineTranslator.toMlKitLanguageCode(AppLanguage.KAZAKH))
        assertTrue(OfflineTranslator.isTranslationPairSupported(AppLanguage.ENGLISH, AppLanguage.POLISH))
        assertFalse(OfflineTranslator.isTranslationPairSupported(AppLanguage.ENGLISH, AppLanguage.KAZAKH))
        assertEquals(
            AppLanguage.KAZAKH,
            OfflineTranslator.firstUnsupportedLanguage(AppLanguage.ENGLISH, AppLanguage.KAZAKH)
        )
    }

    @Test
    fun streamTypewriterCharacters_streamsAllCharactersInOrder() = runTest {
        val out = StringBuilder()
        streamTypewriterCharacters("Audio 4.0", charDelayMs = 24L) { ch ->
            out.append(ch)
        }
        assertEquals("Audio 4.0", out.toString())
    }

    @Test
    fun harmonyTypewriterText_revealsProgressivelyBetween24msAndFullCompletion() {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.WATER_ON_SAND) {
                HarmonyTypewriterText(
                    text = "Hello",
                    enabled = true,
                    charDelayMs = 24L,
                    modifier = Modifier.testTag("typewriter_sample")
                )
            }
        }

        // Initially 0 characters revealed
        composeTestRule.mainClock.advanceTimeBy(10L)
        composeTestRule.onNodeWithTag("typewriter_sample").assertTextEquals("")

        // After 50ms (~2 chars at 24ms/char), partially revealed ("He")
        composeTestRule.mainClock.advanceTimeBy(45L)
        composeTestRule.onNodeWithTag("typewriter_sample").assertTextEquals("He")

        // Advance past total duration + spring settle -> full string revealed
        composeTestRule.mainClock.advanceTimeBy(400L)
        composeTestRule.onNodeWithTag("typewriter_sample").assertTextEquals("Hello")
    }

    @Test
    fun offlineTranslator_localGlossaryTranslatesEnRuKkZhCleanly() = runTest {
        val ruExact = OfflineTranslator.translateWithLocalFallback(
            text = "music",
            source = AppLanguage.ENGLISH,
            target = AppLanguage.RUSSIAN
        )
        assertEquals("музыка" to false, ruExact)

        val kkExact = OfflineTranslator.translateWithLocalFallback(
            text = "thank you",
            source = AppLanguage.ENGLISH,
            target = AppLanguage.KAZAKH
        )
        assertEquals("рахмет" to false, kkExact)

        val zhPhrase = OfflineTranslator.translateWithLocalFallback(
            text = "good music!",
            source = AppLanguage.ENGLISH,
            target = AppLanguage.CHINESE
        )
        assertNotNullCompat(zhPhrase)
        assertTrue(zhPhrase!!.first.contains("好"))
        assertTrue(zhPhrase.first.contains("音乐"))
        assertFalse(zhPhrase.second)

        val partial = OfflineTranslator.translateWithLocalFallback(
            text = "hello aurora",
            source = AppLanguage.ENGLISH,
            target = AppLanguage.RUSSIAN
        )
        assertEquals("привет aurora" to true, partial)

        val outcome = OfflineTranslator.translate(
            text = "music",
            source = AppLanguage.ENGLISH,
            target = AppLanguage.KAZAKH
        )
        assertTrue(outcome is com.example.data.translate.TranslationOutcome.OfflineFallback)
    }

    private fun assertNotNullCompat(value: Any?) {
        assertTrue("Expected non-null value", value != null)
    }
}
