package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.geometry.Offset
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.domain.model.CameraCutoutPosition
import com.example.domain.model.Track
import com.example.presentation.components.DynamicDropOverlay
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.screens.PinLockScreen
import com.example.presentation.theme.LiquidGlassTheme
import com.example.presentation.viewmodel.PlayerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PinLockAndDropUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleTrack = Track(
        id = "track-lock-1",
        title = "Midnight Silver",
        artist = "LAPlayer Studio",
        album = "HarmonyOS 7",
        durationMs = 240_000L,
        uri = "content://media/external/audio/1"
    )

    @Test
    fun `pin lock screen displays mini player card and handles transport actions`() {
        composeTestRule.mainClock.autoAdvance = false

        var toggledPlayPause = false
        var skippedNext = false

        val uiState = PlayerUiState(
            currentTrack = sampleTrack,
            isPlaying = false,
            currentPositionMs = 45_000L,
            durationMs = 240_000L,
            language = AppLanguage.ENGLISH,
            theme = AppTheme.DEEP_OCEAN,
            pinLockEnabled = true,
            biometricLockEnabled = true
        )

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                PinLockScreen(
                    uiState = uiState,
                    strings = LocalizedStrings.get(AppLanguage.ENGLISH),
                    onVerifyPin = { _, callback -> callback(true) },
                    onPinLockoutUntil = {},
                    onTogglePlayPause = { toggledPlayPause = true },
                    onNextTrack = { skippedNext = true },
                    onUnlocked = {}
                )
            }
        }

        composeTestRule.mainClock.advanceTimeBy(120L)

        composeTestRule.onNodeWithTag("pin_lock_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lock_mini_player_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("lock_mini_play_pause").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("lock_mini_next").assertIsDisplayed().performClick()

        composeTestRule.mainClock.advanceTimeBy(50L)

        assertTrue(toggledPlayPause)
        assertTrue(skippedNext)
    }

    @Test
    fun `dynamic drop expands on tap and invokes transport callbacks`() {
        composeTestRule.mainClock.autoAdvance = false

        var expandedCallbackValue: Boolean? = null
        var playPauseClicks = 0
        var nextClicks = 0
        var previousClicks = 0
        var volumeDelta = 0f

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.OBSIDIAN) {
                DynamicDropOverlay(
                    currentTrack = sampleTrack,
                    isPlaying = true,
                    cameraPosition = CameraCutoutPosition.CENTER,
                    volume = 0.5f,
                    onTogglePlayPause = { playPauseClicks++ },
                    onPlayNext = { nextClicks++ },
                    onPlayPrevious = { previousClicks++ },
                    onVolumeDelta = {
                        volumeDelta += it
                        (0.5f + volumeDelta).coerceIn(0f, 1f)
                    },
                    onOpenFullPlayer = {},
                    onExpandedChanged = { expandedCallbackValue = it },
                    strings = LocalizedStrings.get(AppLanguage.ENGLISH)
                )
            }
        }

        composeTestRule.mainClock.advanceTimeBy(100L)

        val drop = composeTestRule.onNodeWithTag("dynamic_drop_widget").assertIsDisplayed()
        drop.performTouchInput {
            swipeLeft(
                start = Offset(size.width * 0.9f, size.height / 2f),
                end = Offset(size.width * 0.1f, size.height / 2f)
            )
        }
        drop.performTouchInput {
            swipeRight(
                start = Offset(size.width * 0.1f, size.height / 2f),
                end = Offset(size.width * 0.9f, size.height / 2f)
            )
        }
        drop.performTouchInput {
            swipeUp(
                start = Offset(size.width / 2f, size.height * 0.9f),
                end = Offset(size.width / 2f, size.height * 0.1f)
            )
        }
        composeTestRule.mainClock.advanceTimeBy(100L)

        assertEquals(1, nextClicks)
        assertEquals(1, previousClicks)
        assertTrue(volumeDelta > 0f)
        composeTestRule.onNodeWithTag("dynamic_drop_volume_hud").assertIsDisplayed()

        drop.performClick()
        composeTestRule.mainClock.advanceTimeBy(600L)

        assertEquals(true, expandedCallbackValue)
        composeTestRule.onNodeWithTag("dynamic_drop_play_pause_btn").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("dynamic_drop_next_btn").assertIsDisplayed().performClick()

        composeTestRule.mainClock.advanceTimeBy(50L)

        assertEquals(1, playPauseClicks)
        assertEquals(2, nextClicks)
    }
}
