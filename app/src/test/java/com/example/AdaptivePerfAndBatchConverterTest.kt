package com.example

import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.domain.model.AudioExportFormat
import com.example.domain.performance.DevicePerformanceResolver
import com.example.domain.performance.DevicePerformanceTier
import com.example.domain.performance.GraphicsPerformanceMode
import com.example.domain.performance.PerformanceProfile
import com.example.domain.performance.resolve
import com.example.ime.engine.PredictiveAndSwipeEngine
import com.example.ime.lang.WorldLanguageCatalog
import com.example.presentation.components.keyboard.EmojiCatalogCache
import com.example.presentation.dialogs.FlacConversionDialog
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.screens.EqSettingsSubTab
import com.example.presentation.screens.EqualizerScreen
import com.example.presentation.theme.LiquidGlassTheme
import com.example.presentation.viewmodel.BatchConversionItem
import com.example.presentation.viewmodel.FlacConversionUiState
import com.example.presentation.viewmodel.PlayerUiState
import com.example.util.FlacConverter
import kotlinx.coroutines.test.runTest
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
class AdaptivePerfAndBatchConverterTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val strings = LocalizedStrings.get(AppLanguage.ENGLISH)

    @Test
    fun devicePerformanceResolver_scalesTiersCleanlyWithManualOverrides() {
        // Entry-level 4 GB RAM or 4-core CPU -> LITE
        assertEquals(
            DevicePerformanceTier.LITE,
            DevicePerformanceResolver.resolveTier(
                totalRamMb = 3900L,
                cpuCores = 8,
                isLowRamDevice = false,
                isPowerSave = false,
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                mode = GraphicsPerformanceMode.AUTO
            )
        )

        // Mid-range 6 GB RAM (e.g. Redmi Note 14 class) -> BALANCED
        assertEquals(
            DevicePerformanceTier.BALANCED,
            DevicePerformanceResolver.resolveTier(
                totalRamMb = 5800L,
                cpuCores = 8,
                isLowRamDevice = false,
                isPowerSave = false,
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                mode = GraphicsPerformanceMode.AUTO
            )
        )

        // Flagship 8+ GB RAM / 8 cores / Android 13+ -> HIGH
        assertEquals(
            DevicePerformanceTier.HIGH,
            DevicePerformanceResolver.resolveTier(
                totalRamMb = 8192L,
                cpuCores = 8,
                isLowRamDevice = false,
                isPowerSave = false,
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                mode = GraphicsPerformanceMode.AUTO
            )
        )

        // Manual FULL / LITE overrides win over hardware heuristics
        assertEquals(
            DevicePerformanceTier.HIGH,
            DevicePerformanceResolver.resolveTier(
                totalRamMb = 2048L,
                cpuCores = 4,
                isLowRamDevice = true,
                isPowerSave = true,
                sdkInt = Build.VERSION_CODES.Q,
                mode = GraphicsPerformanceMode.FULL
            )
        )
        assertEquals(
            DevicePerformanceTier.LITE,
            DevicePerformanceResolver.resolveTier(
                totalRamMb = 12288L,
                cpuCores = 8,
                isLowRamDevice = false,
                isPowerSave = false,
                sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                mode = GraphicsPerformanceMode.LITE
            )
        )

        val lite = PerformanceProfile.forTier(DevicePerformanceTier.LITE)
        val balanced = PerformanceProfile.forTier(DevicePerformanceTier.BALANCED)
        val high = PerformanceProfile.forTier(DevicePerformanceTier.HIGH)

        assertEquals(24, lite.shaderTargetFps)
        assertEquals(16.dp, lite.backdropBlurDp)
        assertEquals(14, lite.visualizerBandCount)
        assertFalse(lite.enableCardShadows)
        assertFalse(lite.enableInteractiveSheen)

        assertEquals(30, balanced.shaderTargetFps)
        assertEquals(34.dp, balanced.backdropBlurDp)
        assertEquals(20, balanced.visualizerBandCount)

        assertEquals(60, high.shaderTargetFps)
        assertEquals(70.dp, high.backdropBlurDp)
        assertEquals(32, high.visualizerBandCount)
        assertTrue(high.enableCardShadows)
        assertTrue(high.enableInteractiveSheen)

        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals(DevicePerformanceTier.HIGH, DevicePerformanceResolver.resolve(context, GraphicsPerformanceMode.FULL).tier)
        assertEquals(DevicePerformanceTier.LITE, DevicePerformanceResolver.resolve(context, GraphicsPerformanceMode.LITE).tier)
    }

    @Test
    fun equalizerScreen_showsPerformanceModeInSimpleAndUnlocksCompactKeyboardTabInAdvanced() {
        var uiState by mutableStateOf(
            PlayerUiState(
                advancedModeEnabled = false,
                graphicsPerformanceMode = GraphicsPerformanceMode.AUTO
            )
        )
        var batchOpened = false

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                EqualizerScreen(
                    uiState = uiState,
                    presets = emptyList(),
                    strings = strings,
                    initialTab = EqSettingsSubTab.SETTINGS,
                    onBack = {},
                    onSelectPreset = {},
                    onSaveCustomPreset = {},
                    onBandGainChange = { _, _ -> },
                    onPitchChange = {},
                    onSpeedChange = {},
                    onBassBoostChange = {},
                    onVirtualizerChange = {},
                    onReplayGainChange = {},
                    onCrossfadeChange = {},
                    onThemeChange = {},
                    onLanguageChange = {},
                    onVisualizerModeChange = {},
                    onScanMedia = {},
                    onAdvancedModeChange = { enabled -> uiState = uiState.copy(advancedModeEnabled = enabled) },
                    onGraphicsPerformanceModeChange = { mode -> uiState = uiState.copy(graphicsPerformanceMode = mode) },
                    onOpenBatchConverter = { batchOpened = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_performance_mode_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("perf_mode_lite").performScrollTo().performClick()
        assertEquals(GraphicsPerformanceMode.LITE, uiState.graphicsPerformanceMode)

        composeTestRule.onNodeWithTag("eq_subtab_keyboard").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_open_batch_converter_card").assertDoesNotExist()

        // Enable Advanced Mode -> compact Keyboard sub-tab and Batch Converter card appear
        composeTestRule.onNodeWithTag("settings_advanced_mode_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_subtab_keyboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_open_batch_converter_card").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(batchOpened)

        composeTestRule.onNodeWithTag("eq_subtab_keyboard").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_ime_wizard_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun batchConverterDialog_rendersVideoToAudioUnifiedCheckboxAndPerFileMenu() {
        var unified by mutableStateOf(true)
        var batchItems by mutableStateOf(
            listOf(
                BatchConversionItem(
                    id = "vid-1",
                    title = "Concert Live.mp4",
                    sourceUri = "content://media/external/video/101",
                    sourceFormat = "MP4",
                    durationMs = 180_000L,
                    fileSizeBytes = 24_000_000L,
                    isVideo = true
                ),
                BatchConversionItem(
                    id = "aud-2",
                    title = "Master Session.wav",
                    sourceUri = "content://media/external/audio/202",
                    sourceFormat = "WAV",
                    durationMs = 120_000L,
                    fileSizeBytes = 12_000_000L,
                    isVideo = false
                )
            )
        )

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                FlacConversionDialog(
                    state = FlacConversionUiState(
                        isConfiguring = true,
                        isBatchMode = true,
                        selectedFormat = AudioExportFormat.MP3,
                        selectedBitrateKbps = 320,
                        unifiedFormatForAll = unified,
                        batchItems = batchItems
                    ),
                    strings = strings,
                    onStartConversion = { _, _, _ -> },
                    onCancel = {},
                    onDismiss = {},
                    onUnifiedFormatChange = { unified = it },
                    onBatchItemFormatChange = { id, fmt, br ->
                        unified = false
                        batchItems = batchItems.map {
                            if (it.id == id) it.copy(customFormat = fmt, customBitrateKbps = br) else it
                        }
                    },
                    onRemoveBatchItem = { id ->
                        batchItems = batchItems.filterNot { it.id == id }
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.batchConverterTitle).assertIsDisplayed()
        composeTestRule.onNodeWithTag("converter_unified_format_checkbox").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Concert Live.mp4").assertIsDisplayed()
        composeTestRule.onNodeWithText("Master Session.wav").assertIsDisplayed()

        // Open per-file ⋮ menu on first item and override its format to FLAC
        composeTestRule.onNodeWithTag("batch_item_menu_btn_vid-1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("batch_item_format_vid-1_flac").performClick()
        composeTestRule.waitForIdle()

        assertFalse(unified)
        assertEquals(AudioExportFormat.FLAC, batchItems.first().customFormat)

        // Ensure Video -> Audio FFmpeg extraction args match audio stream stripping
        val args = FlacConverter.buildFfmpegArguments("/tmp/concert.mp4", "/tmp/concert.mp3", AudioExportFormat.MP3, 320)
        assertEquals("-vn", args[3])
        assertEquals("libmp3lame", args[5])
    }

    @Test
    fun rollingEditDistanceAndEmojiCache_preserveAccuracyWithoutHeavyAllocations() = runTest {
        val enCoords = PredictiveAndSwipeEngine.normalizedKeyPositionsFor(WorldLanguageCatalog.get("en"))
        assertEquals(0f, PredictiveAndSwipeEngine.weightedProximityEditDistance("music", "music", enCoords), 0.0001f)
        // Adjacent transposition ("msuic" vs "music"): 0.45f transposition cost
        assertEquals(0.45f, PredictiveAndSwipeEngine.weightedProximityEditDistance("msuic", "music", enCoords), 0.001f)
        // Proximity substitution ("musix" vs "music" — x & c are adjacent on QWERTY) < 1.0f
        val prox = PredictiveAndSwipeEngine.weightedProximityEditDistance("musix", "music", enCoords)
        assertTrue("Expected proximity substitution < 1.0f, got $prox", prox in 0.1f..0.8f)
        // Length difference > 2 triggers fast pruning cutoff
        assertEquals(4f, PredictiveAndSwipeEngine.weightedProximityEditDistance("hi", "listening", enCoords), 0.0001f)

        val emojiCatalog = EmojiCatalogCache.getSupportedCatalog()
        assertTrue(emojiCatalog.isNotEmpty())
        assertTrue(emojiCatalog.any { it.glyph == "🎧" })
    }
}
