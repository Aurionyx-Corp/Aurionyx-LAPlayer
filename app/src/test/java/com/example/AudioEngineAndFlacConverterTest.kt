package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.engine.LiquidAudioEngine
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.domain.model.AudioExportFormat
import com.example.domain.model.Track
import com.example.presentation.dialogs.FlacConversionDialog
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.theme.LiquidGlassTheme
import com.example.presentation.viewmodel.FlacConversionUiState
import com.example.util.FlacConverter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AudioEngineAndFlacConverterTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun crossfadeEnvelope_respectsRadioShortTracksAndRampWindow() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = LiquidAudioEngine.getInstance(context)

        // Radio streams never fade out
        assertEquals(
            1.0f,
            engine.computeCrossfadeEnvelope(
                positionMs = 179_000L,
                durationMs = 180_000L,
                crossfadeSec = 5,
                isRadioStream = true
            ),
            0.0001f
        )

        // Disabled crossfade returns unity
        assertEquals(
            1.0f,
            engine.computeCrossfadeEnvelope(
                positionMs = 179_000L,
                durationMs = 180_000L,
                crossfadeSec = 0,
                isRadioStream = false
            ),
            0.0001f
        )

        // Very short track (duration <= window + 1500ms) skips fade
        assertEquals(
            1.0f,
            engine.computeCrossfadeEnvelope(
                positionMs = 4_000L,
                durationMs = 6_000L,
                crossfadeSec = 5,
                isRadioStream = false
            ),
            0.0001f
        )

        // Before fade window -> 1.0f
        assertEquals(
            1.0f,
            engine.computeCrossfadeEnvelope(
                positionMs = 100_000L,
                durationMs = 180_000L,
                crossfadeSec = 4,
                isRadioStream = false
            ),
            0.0001f
        )

        // Midpoint of 4s window (2000ms remaining / 4000ms = 0.5f)
        assertEquals(
            0.5f,
            engine.computeCrossfadeEnvelope(
                positionMs = 178_000L,
                durationMs = 180_000L,
                crossfadeSec = 4,
                isRadioStream = false
            ),
            0.01f
        )

        // End of track clamps smoothly at 0.10f floor
        assertEquals(
            0.10f,
            engine.computeCrossfadeEnvelope(
                positionMs = 179_950L,
                durationMs = 180_000L,
                crossfadeSec = 4,
                isRadioStream = false
            ),
            0.0001f
        )
    }

    @Test
    fun flacConverter_resolveCleanExtension_handlesUriFormatAndFallback() {
        val uriTrack = Track(
            id = "1",
            title = "Lossless",
            artist = "Artist",
            album = "Album",
            durationMs = 120_000L,
            uri = "file:///storage/emulated/0/Music/master_track.FLAC",
            format = "MP3"
        )
        assertEquals("flac", FlacConverter.resolveCleanExtension(uriTrack))

        val formatFallbackTrack = Track(
            id = "2",
            title = "Stream",
            artist = "Artist",
            album = "Album",
            durationMs = 120_000L,
            uri = "content://media/external/audio/media/42",
            format = "M4A"
        )
        assertEquals("m4a", FlacConverter.resolveCleanExtension(formatFallbackTrack))

        val genericFallbackTrack = Track(
            id = "3",
            title = "Unknown",
            artist = "Artist",
            album = "Album",
            durationMs = 120_000L,
            uri = "content://media/external/audio/media/99",
            format = ""
        )
        assertEquals("audio", FlacConverter.resolveCleanExtension(genericFallbackTrack))
    }

    @Test
    fun flacConverter_buildFfmpegArguments_producesExactCodecAndClampedBitrateArgs() {
        assertArrayEquals(
            arrayOf("-y", "-i", "/tmp/in.wav", "-vn", "-c:a", "flac", "/tmp/out.flac"),
            FlacConverter.buildFfmpegArguments("/tmp/in.wav", "/tmp/out.flac", AudioExportFormat.FLAC, 320)
        )

        assertArrayEquals(
            arrayOf("-y", "-i", "/tmp/in.flac", "-vn", "-c:a", "libmp3lame", "-b:a", "320k", "/tmp/out.mp3"),
            FlacConverter.buildFfmpegArguments("/tmp/in.flac", "/tmp/out.mp3", AudioExportFormat.MP3, 512)
        )

        assertArrayEquals(
            arrayOf("-y", "-i", "/tmp/in.mp3", "-vn", "-c:a", "pcm_s16le", "/tmp/out.wav"),
            FlacConverter.buildFfmpegArguments("/tmp/in.mp3", "/tmp/out.wav", AudioExportFormat.WAV, 192)
        )

        assertArrayEquals(
            arrayOf("-y", "-i", "/tmp/in.flac", "-vn", "-c:a", "aac", "-b:a", "96k", "/tmp/out.m4a"),
            FlacConverter.buildFfmpegArguments("/tmp/in.flac", "/tmp/out.m4a", AudioExportFormat.M4A, 32)
        )

        assertArrayEquals(
            arrayOf("-y", "-i", "/tmp/in.wav", "-vn", "-c:a", "libvorbis", "-b:a", "256k", "/tmp/out.ogg"),
            FlacConverter.buildFfmpegArguments("/tmp/in.wav", "/tmp/out.ogg", AudioExportFormat.OGG, 256)
        )
    }

    @Test
    fun flacConverter_parseDurationMsFromLog_parsesFfmpegDurationLines() {
        assertEquals(
            225_500L,
            FlacConverter.parseDurationMsFromLog("  Duration: 00:03:45.50, start: 0.000000, bitrate: 1411 kb/s")
        )
        assertEquals(
            5_200L,
            FlacConverter.parseDurationMsFromLog("Duration: 00:00:05.2")
        )
        assertEquals(
            3_600_125L,
            FlacConverter.parseDurationMsFromLog("Duration: 01:00:00.125")
        )
        assertNull(FlacConverter.parseDurationMsFromLog("frame= 120 fps=0.0 size=1024kB"))
    }

    @Test
    fun flacConversionDialog_selectsFormatBitrateAndTriggersConversion() {
        val sampleTrack = Track(
            id = "conv-1",
            title = "Studio Master",
            artist = "LAPlayer Brass",
            album = "Reference",
            durationMs = 198_000L,
            uri = "content://media/external/audio/11",
            format = "WAV",
            bitrate = 1411,
            sampleRate = 48000
        )

        var chosenFormat: AudioExportFormat? = null
        var chosenBitrate = -1
        var chosenDeleteOriginal = false

        val configState = FlacConversionUiState(
            track = sampleTrack,
            isConfiguring = true,
            selectedFormat = AudioExportFormat.FLAC,
            selectedBitrateKbps = 320,
            deleteOriginal = false,
            trackTitle = sampleTrack.title
        )

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                FlacConversionDialog(
                    state = configState,
                    strings = LocalizedStrings.get(AppLanguage.ENGLISH),
                    onStartConversion = { format, bitrate, deleteOrig ->
                        chosenFormat = format
                        chosenBitrate = bitrate
                        chosenDeleteOriginal = deleteOrig
                    },
                    onCancel = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("flac_conversion_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("converter_format_mp3").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("converter_bitrate_256").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("converter_delete_original_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("converter_start_btn").performScrollTo().performClick()

        assertEquals(AudioExportFormat.MP3, chosenFormat)
        assertEquals(256, chosenBitrate)
        assertTrue(chosenDeleteOriginal)
    }
}
