package com.example

import com.example.data.audio.Biquad10BandDspProcessor
import com.example.data.audio.JavaSoundFallbackAudioEngine
import com.example.domain.audio.EqualizerSpec
import com.example.domain.model.Track
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DesktopDspAndGaplessTest {

    @Test
    fun `biquad 10-band eq and preamp cleanly shape signal energy without clipping`() {
        val sampleRate = 44_100f
        val processorBoost = Biquad10BandDspProcessor(sampleRate)
        val processorCut = Biquad10BandDspProcessor(sampleRate)

        val gainsBoost = MutableList(EqualizerSpec.BAND_COUNT) { 0f }.apply {
            this[5] = 12f // +12 dB at 1 kHz
        }
        val gainsCut = MutableList(EqualizerSpec.BAND_COUNT) { 0f }.apply {
            this[5] = -12f // -12 dB at 1 kHz
        }

        processorBoost.updateParameters(gains10 = gainsBoost, preampDb = 4f, bassBoostPercent = 0, clarityMode = false, volume = 1f)
        processorCut.updateParameters(gains10 = gainsCut, preampDb = -6f, bassBoostPercent = 0, clarityMode = false, volume = 1f)

        val sampleCount = 4096
        val bufBoost = FloatArray(sampleCount) { i -> (0.25 * sin(2.0 * PI * 1000.0 * i / sampleRate)).toFloat() }
        val bufCut = bufBoost.copyOf()

        processorBoost.processInterleavedFloatSamples(bufBoost, channels = 1)
        processorCut.processInterleavedFloatSamples(bufCut, channels = 1)

        val rmsBoost = sqrt(bufBoost.drop(512).map { it * it }.average())
        val rmsCut = sqrt(bufCut.drop(512).map { it * it }.average())

        assertTrue(rmsBoost > rmsCut * 2.5, "1 kHz boost ($rmsBoost) should significantly exceed cut ($rmsCut)")
        assertTrue(bufBoost.all { it in -1f..1f }, "Soft limiter must keep samples within [-1, 1]")
    }

    @Test
    fun `fallback audio engine enforces 10-band eq preamp bounds and gapless state transitions`() = runBlocking {
        val tempDir = Files.createTempDirectory("laplayer_wav_gapless_")
        try {
            val wav1 = writeShortSineWav(tempDir.resolve("track1.wav").toFile(), 120, 440.0)
            val wav2 = writeShortSineWav(tempDir.resolve("track2.wav").toFile(), 120, 660.0)

            val engine = JavaSoundFallbackAudioEngine()
            engine.setEqualizerGains(List(20) { 10f })
            engine.setPreampDb(24f) // Should clamp cleanly to +15 dB
            engine.setGaplessEnabled(true)

            assertEquals(EqualizerSpec.BAND_COUNT, engine.equalizerBands.value.size)
            assertEquals(EqualizerSpec.MAX_PREAMP_DB, engine.preampDb.value)

            val tracks = listOf(
                Track("t1", "Sine 1", "Test", "Album", 120L, wav1.toURI().toString(), format = "WAV"),
                Track("t2", "Sine 2", "Test", "Album", 120L, wav2.toURI().toString(), format = "WAV")
            )
            engine.setQueue(tracks, startIndex = 0, playImmediately = true)
            delay(350L)

            assertTrue(engine.state.value.gaplessEnabled)
            assertEquals(null, engine.state.value.errorMessage)
            engine.release()
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    private fun writeShortSineWav(outFile: File, durationMs: Int, freqHz: Double): File {
        val sampleRate = 22_050f
        val totalFrames = ((sampleRate * durationMs) / 1000f).toInt().coerceAtLeast(256)
        val pcm = ByteArray(totalFrames * 2)
        for (i in 0 until totalFrames) {
            val s = (sin(2.0 * PI * freqHz * i / sampleRate) * 10_000).toInt().toShort()
            pcm[i * 2] = (s.toInt() and 0xFF).toByte()
            pcm[i * 2 + 1] = ((s.toInt() ushr 8) and 0xFF).toByte()
        }
        val format = AudioFormat(sampleRate, 16, 1, true, false)
        ByteArrayInputStream(pcm).use { bais ->
            AudioInputStream(bais, format, totalFrames.toLong()).use { ais ->
                AudioSystem.write(ais, AudioFileFormat.Type.WAVE, outFile)
            }
        }
        return outFile
    }
}
