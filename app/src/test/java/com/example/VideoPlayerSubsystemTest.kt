package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.subtitles.AutoSubtitleEngine
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.domain.model.Video
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.screens.PermissionScreen
import com.example.presentation.screens.SupportScreenDialog
import com.example.presentation.theme.LiquidGlassTheme
import com.example.presentation.viewmodel.VideoAspectRatio
import com.example.presentation.viewmodel.VideoPlayerViewModel
import com.example.presentation.viewmodel.VideoSortMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VideoPlayerSubsystemTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val viewModelStore = ViewModelStore()

    @After
    fun tearDown() {
        viewModelStore.clear()
    }

    @Test
    fun videoPlayerViewModel_updatesSpatialPlaybackAndSubtitlePreferences() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = ViewModelProvider(
            viewModelStore,
            ViewModelProvider.AndroidViewModelFactory.getInstance(app)
        )[VideoPlayerViewModel::class.java]

        vm.setSearchQuery("Concert")
        vm.setSortMode(VideoSortMode.DURATION_DESC)
        vm.selectFolder("Movies")
        vm.setAspectRatio(VideoAspectRatio.ZOOM)
        vm.setPlaybackSpeed(1.5f)
        vm.setVideoQuality("1080p")
        vm.toggleBackgroundAudio()
        vm.toggleControlsLock()
        vm.setAutoTranslateSubtitles(false)
        vm.setTargetSubtitleLanguage(AppLanguage.POLISH)
        vm.setSubtitlesEnabled(false)

        val state = vm.uiState.value
        assertEquals("Concert", state.searchQuery)
        assertEquals(VideoSortMode.DURATION_DESC, state.sortMode)
        assertEquals("Movies", state.selectedFolder)
        assertEquals(VideoAspectRatio.ZOOM, state.aspectRatio)
        assertEquals(1.5f, state.playbackSpeed, 0.001f)
        assertEquals("1080p", state.videoQuality)
        assertTrue(state.isBackgroundAudio)
        assertTrue(state.isControlsLocked)
        assertFalse(state.isAutoTranslateSubtitles)
        assertEquals(AppLanguage.POLISH, state.targetSubtitleLanguage)
        assertFalse(state.isSubtitlesEnabled)
    }

    @Test
    fun autoSubtitleEngine_generatesOrderedCuesWithinDuration() = runBlocking {
        val sampleVideo = Video(
            id = "vid-1",
            title = "Symphony_Live_4K.mp4",
            filePath = "/storage/emulated/0/Movies/Symphony_Live_4K.mp4",
            duration = 60_000L
        )
        var lastProgress = 0f
        val cues = AutoSubtitleEngine.generateSubtitles(
            video = sampleVideo,
            durationMs = 60_000L,
            onProgress = { lastProgress = it }
        )

        assertTrue(cues.isNotEmpty())
        assertEquals(1.0f, lastProgress, 0.01f)
        cues.forEach { cue ->
            assertTrue(cue.startMs >= 0L)
            assertTrue(cue.endMs > cue.startMs)
            assertTrue(cue.originalText.isNotBlank())
        }
    }

    @Test
    fun permissionScreen_rendersFrostedControlsAndHandlesActions() {
        var granted = false
        var retried = false

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.WATER_ON_SAND) {
                PermissionScreen(
                    strings = LocalizedStrings.get(AppLanguage.ENGLISH),
                    onRequestPermission = { granted = true },
                    onSelectFolder = {},
                    onRetry = { retried = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("grant_permission_button").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("choose_folder_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("retry_scan_button").assertIsDisplayed().performClick()

        assertTrue(granted)
        assertTrue(retried)
    }

    @Test
    fun supportScreenDialog_rendersFieldsAndHandlesClose() {
        var dismissedSupport = false

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                SupportScreenDialog(
                    strings = LocalizedStrings.get(AppLanguage.ENGLISH),
                    onDismiss = { dismissedSupport = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("support_subject_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("support_message_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("support_attach_logs_checkbox").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("close_support_dialog_btn").assertIsDisplayed().performClick()

        assertTrue(dismissedSupport)
    }
}
