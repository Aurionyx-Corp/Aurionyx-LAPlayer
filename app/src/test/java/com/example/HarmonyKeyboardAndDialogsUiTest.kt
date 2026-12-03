package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.example.domain.model.AppDestination
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.domain.model.Track
import com.example.domain.model.UserProfile
import com.example.presentation.components.HarmonyInAppKeyboardOverlay
import com.example.presentation.components.HarmonyKeyboardController
import com.example.presentation.components.HarmonyKeyboardHost
import com.example.presentation.components.HarmonyKeyboardTextFieldScope
import com.example.presentation.components.KeyboardLayoutMode
import com.example.presentation.components.LiquidDrawerContent
import com.example.presentation.components.defaultKeyboardLayoutFor
import com.example.presentation.components.harmonyKeyboardField
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.screens.CreatePlaylistDialog
import com.example.presentation.screens.DeleteTrackConfirmDialog
import com.example.presentation.screens.SleepTimerDialog
import com.example.presentation.screens.TagEditorDialog
import com.example.presentation.theme.LiquidGlassTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HarmonyKeyboardAndDialogsUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val strings = LocalizedStrings.get(AppLanguage.ENGLISH)

    private val sampleTrack = Track(
        id = "tag-track-1",
        title = "Old Title",
        artist = "Old Artist",
        album = "Old Album",
        durationMs = 180_000L,
        uri = "content://media/external/audio/10"
    )

    @Test
    fun harmonyInAppKeyboard_opensOnFocusTypesEditsCyclesLayoutsAndCompletes() {
        var currentText by mutableStateOf("")
        var doneInvoked = false
        val controller = HarmonyKeyboardController(defaultKeyboardLayoutFor(AppLanguage.ENGLISH))

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.WATER_ON_SAND) {
                HarmonyKeyboardHost(
                    appLanguage = AppLanguage.ENGLISH,
                    controller = controller
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        HarmonyKeyboardTextFieldScope {
                            OutlinedTextField(
                                value = currentText,
                                onValueChange = { currentText = it },
                                label = { Text("Search") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopCenter)
                                    .harmonyKeyboardField(
                                        fieldKey = "test_search",
                                        value = currentText,
                                        onValueChange = { currentText = it },
                                        actionLabel = "Search",
                                        onDone = { doneInvoked = true }
                                    )
                                    .testTag("kb_target_input")
                            )
                        }

                        HarmonyInAppKeyboardOverlay(
                            controller = controller,
                            strings = strings,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }

        // Focus field to slide up keyboard
        composeTestRule.onNodeWithTag("kb_target_input").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("harmony_in_app_keyboard").assertIsDisplayed()

        // Enable shift -> type H, then lowercase i + space + a
        composeTestRule.onNodeWithTag("keyboard_shift_btn").performClick()
        composeTestRule.onNodeWithTag("keyboard_key_H").performClick()
        composeTestRule.onNodeWithTag("keyboard_key_i").performClick()
        composeTestRule.onNodeWithTag("keyboard_space_btn").performClick()
        composeTestRule.onNodeWithTag("keyboard_key_a").performClick()
        assertEquals("Hi a", currentText)

        // Backspace uses pointerInput touch down
        composeTestRule.onNodeWithTag("keyboard_backspace_btn").performTouchInput { click() }
        composeTestRule.waitForIdle()
        assertEquals("Hi ", currentText)

        // Switch symbols mode and verify digit '1' types cleanly
        composeTestRule.onNodeWithTag("keyboard_symbols_btn").performClick()
        composeTestRule.onNodeWithTag("keyboard_key_1").performClick()
        assertEquals("Hi 1", currentText)

        // Return to letters and switch layout (EN -> PL -> RU)
        composeTestRule.onNodeWithTag("keyboard_symbols_btn").performClick()
        composeTestRule.onNodeWithTag("keyboard_layout_switch_btn").performClick()
        assertEquals(KeyboardLayoutMode.PL, controller.layoutMode)
        composeTestRule.onNodeWithTag("keyboard_layout_switch_btn").performClick()
        assertEquals(KeyboardLayoutMode.RU, controller.layoutMode)

        // Complete via Done button
        composeTestRule.onNodeWithTag("keyboard_done_btn").performClick()
        composeTestRule.waitForIdle()
        assertTrue(doneInvoked)
        assertTrue(!controller.isVisible)
    }

    @Test
    fun navigationDrawer_invokesDestinationAndSectionCallbacks() {
        var navigatedDest: AppDestination? = null
        var openedRadio = false
        var openedVinyl = false
        var closedDrawer = false

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                LiquidDrawerContent(
                    currentDestination = AppDestination.LIBRARY,
                    userProfile = UserProfile(displayName = "Audio Enthusiast"),
                    strings = strings,
                    onNavigateToDestination = { navigatedDest = it },
                    onOpenPlaylists = {},
                    onOpenRadio = { openedRadio = true },
                    onOpenVinylMode = { openedVinyl = true },
                    onOpenProfile = {},
                    onOpenAbout = {},
                    onCloseDrawer = { closedDrawer = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("liquid_navigation_drawer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("drawer_nav_video").performScrollTo().performClick()
        assertEquals(AppDestination.VIDEO, navigatedDest)

        composeTestRule.onNodeWithTag("drawer_nav_radio").performScrollTo().performClick()
        assertTrue(openedRadio)

        composeTestRule.onNodeWithTag("drawer_nav_vinyl").performScrollTo().performClick()
        assertTrue(openedVinyl)
        assertTrue(closedDrawer)
    }

    @Test
    fun secondaryDialogs_tagEditorDeletePlaylistAndSleepTimerWorkCleanly() {
        var savedTitle = ""
        var deletedConfirmed = false
        var startedTimerMinutes = -1
        var createdPlaylistName = ""
        var step by mutableStateOf(0)

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.OBSIDIAN) {
                when (step) {
                    0 -> TagEditorDialog(
                        track = sampleTrack,
                        strings = strings,
                        appLanguage = AppLanguage.ENGLISH,
                        onDismiss = {},
                        onSave = { title, _, _, _, _, _ -> savedTitle = title },
                        onSelectCustomArtwork = {}
                    )
                    1 -> DeleteTrackConfirmDialog(
                        track = sampleTrack,
                        strings = strings,
                        onDismiss = {},
                        onConfirmDelete = { deletedConfirmed = true }
                    )
                    2 -> SleepTimerDialog(
                        currentMinutesLeft = null,
                        strings = strings,
                        onDismiss = {},
                        onStartTimer = { mins, _, _ -> startedTimerMinutes = mins },
                        onCancelTimer = {}
                    )
                    else -> CreatePlaylistDialog(
                        strings = strings,
                        onDismiss = {},
                        onCreate = { name, _ -> createdPlaylistName = name }
                    )
                }
            }
        }

        // Step 0: Tag Editor
        composeTestRule.onNodeWithTag("tag_title_input").performTextReplacement("Remastered Silk")
        composeTestRule.onNodeWithTag("tag_save_btn").performScrollTo().performClick()
        assertEquals("Remastered Silk", savedTitle)

        // Step 1: Delete Track Confirmation
        step = 1
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_delete_btn").performClick()
        assertTrue(deletedConfirmed)

        // Step 2: Sleep Timer
        step = 2
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sleep_timer_start_btn").performScrollTo().performClick()
        assertEquals(30, startedTimerMinutes)

        // Step 3: Create Playlist
        step = 3
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playlist_name_input").performTextReplacement("Late Night Drive")
        composeTestRule.onNodeWithText(strings.create).performClick()
        assertEquals("Late Night Drive", createdPlaylistName)
    }
}
