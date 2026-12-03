package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.domain.model.RadioStation
import com.example.domain.model.UserProfile
import com.example.presentation.components.CulturalBackgroundWatermark
import com.example.presentation.components.HarmonyKeyboardHost
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.screens.RadioScreen
import com.example.presentation.screens.ThemePickerDialog
import com.example.presentation.theme.LiquidGlassTheme
import com.example.presentation.theme.LocalCulturalStyle
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RadioAndCulturalThemeUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun radioScreen_rendersStationsAndAddsCustomStationUrl() {
        val stations = listOf(
            RadioStation(
                id = 101L,
                name = "Aurionyx Ambient FM",
                streamUrl = "https://stream.example.com/ambient.mp3",
                genre = "Ambient",
                country = "Global",
                bitrate = "192 kbps",
                isFavorite = true
            ),
            RadioStation(
                id = 102L,
                name = "Classic Vinyl HLS",
                streamUrl = "https://stream.example.com/classic/index.m3u8",
                genre = "Classical",
                country = "UK",
                bitrate = "256 kbps",
                isFavorite = false
            )
        )

        var playedStation: RadioStation? = null
        var addedName = ""
        var addedUrl = ""

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                HarmonyKeyboardHost(appLanguage = AppLanguage.ENGLISH) {
                    RadioScreen(
                        stations = stations,
                        currentTrack = null,
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = null,
                        strings = LocalizedStrings.get(AppLanguage.ENGLISH),
                        userProfile = UserProfile(displayName = "Listener"),
                        onPlayStation = { playedStation = it },
                        onAddAndPlayStation = { name, url ->
                            addedName = name
                            addedUrl = url
                        },
                        onToggleFavorite = {},
                        onDeleteStation = {},
                        onTogglePlayPause = {},
                        onOpenFullPlayer = {},
                        onOpenDrawer = {},
                        onOpenProfile = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("radio_screen_root").assertIsDisplayed()
        composeTestRule.onNodeWithTag("radio_station_card_101").assertIsDisplayed().performClick()
        assertEquals(101L, playedStation?.id)

        // Open custom radio station form and submit a new URL
        composeTestRule.onNodeWithTag("radio_add_url_btn").performClick()
        composeTestRule.onNodeWithTag("radio_name_input").performTextInput("LoFi Stream")
        composeTestRule.onNodeWithTag("radio_url_input").performTextInput("http://radio.example.org/live.aac")
        composeTestRule.onNodeWithTag("radio_play_save_btn").performClick()

        assertEquals("LoFi Stream", addedName)
        assertEquals("http://radio.example.org/live.aac", addedUrl)
    }

    @Test
    fun allEightCulturalThemes_renderWatermarksAndSelectInThemePicker() {
        val culturalThemes = AppTheme.entries.filter { it.culturalLanguage != null }
        assertEquals(8, culturalThemes.size)

        var activeTheme by mutableStateOf(AppTheme.CULTURAL_RUSSIA)
        var pickedTheme: AppTheme? = null

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = activeTheme) {
                Box(modifier = Modifier.fillMaxSize()) {
                    CulturalBackgroundWatermark(
                        style = LocalCulturalStyle.current,
                        isDark = true
                    )
                    ThemePickerDialog(
                        currentTheme = activeTheme,
                        strings = LocalizedStrings.get(AppLanguage.ENGLISH),
                        onThemeSelected = {
                            pickedTheme = it
                            activeTheme = it
                        },
                        onDismiss = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("theme_picker_dialog").assertIsDisplayed()

        // Verify all 8 cultural theme cards render cleanly and update selection
        culturalThemes.forEach { theme ->
            composeTestRule.onNode(hasScrollAction())
                .performScrollToNode(hasTestTag("theme_card_${theme.id}"))
            composeTestRule.onNodeWithTag("theme_card_${theme.id}")
                .assertIsDisplayed()
                .performClick()
            composeTestRule.waitForIdle()
            assertEquals(theme, pickedTheme)
            assertEquals(theme, activeTheme)
        }
    }
}
