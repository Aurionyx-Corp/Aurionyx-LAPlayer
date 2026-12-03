package com.example.domain.audio

import com.example.domain.model.AudioExportFormat
import com.example.domain.model.Track
import com.example.util.FfmpegArgumentBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EqualizerSpecTest {

    @Test
    fun bandSpecMatchesTenIsoFrequencies() {
        assertEquals(10, EqualizerSpec.BAND_COUNT)
        assertEquals(
            listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000),
            EqualizerSpec.BAND_FREQUENCIES_HZ
        )
        assertEquals(10, EqualizerSpec.BAND_LABELS.size)
        assertEquals(10, EqualizerSpec.flatGains().size)
        assertTrue(EqualizerSpec.flatGains().all { it == 0f })
    }

    @Test
    fun builtInPresetsAreAllNormalizedToTenBandsWithinSafeBounds() {
        assertTrue(BuiltInEqualizerPresets.all.isNotEmpty())
        BuiltInEqualizerPresets.all.forEach { preset ->
            assertEquals(10, preset.gains.size, "Preset ${preset.name} must have 10 bands")
            preset.gains.forEach { g ->
                assertTrue(
                    g in EqualizerSpec.MIN_GAIN_DB..EqualizerSpec.MAX_GAIN_DB,
                    "Gain $g in ${preset.name} out of ±15 dB range"
                )
            }
        }
    }

    @Test
    fun resampleToTenBandsHandlesLegacyTwentyBandsAndClamping() {
        val legacy20 = List(20) { idx -> if (idx < 4) 24f else -18f }
        val resampled = EqualizerSpec.resampleTo10Bands(legacy20)
        assertEquals(10, resampled.size)
        assertEquals(15f, resampled[0])
        assertEquals(15f, resampled[1])
        assertEquals(-15f, resampled[2])
        assertEquals(-15f, resampled[9])
    }

    @Test
    fun clampPreampGuardsNaNAndBounds() {
        assertEquals(0f, EqualizerSpec.clampPreamp(Float.NaN))
        assertEquals(15f, EqualizerSpec.clampPreamp(42f))
        assertEquals(-15f, EqualizerSpec.clampPreamp(-99f))
        assertEquals(-3.5f, EqualizerSpec.clampPreamp(-3.5f))
    }

    @Test
    fun ffmpegArgumentBuilderBuildsExpectedCliAndParsesDuration() {
        val track = Track(
            id = "t1",
            title = "Lossless Test",
            artist = "Artist",
            album = "Album",
            durationMs = 180_000L,
            uri = "/music/demo.wav",
            format = "wav"
        )
        assertEquals("wav", FfmpegArgumentBuilder.resolveCleanExtension(track.uri, track.format))
        val args = FfmpegArgumentBuilder.buildArguments("/music/demo.wav", "/music/demo.flac", AudioExportFormat.FLAC, 320)
        assertEquals(listOf("-y", "-i", "/music/demo.wav", "-vn", "-c:a", "flac", "/music/demo.flac"), args.toList())
        assertEquals(5_200L, FfmpegArgumentBuilder.parseDurationMsFromLog("Duration: 00:00:05.20, start: 0.0"))
        assertNull(FfmpegArgumentBuilder.parseDurationMsFromLog("frame=120 fps=0.0"))
    }
}
