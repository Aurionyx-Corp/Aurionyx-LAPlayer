package com.example

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.example.data.engine.SoftwareNoiseReductionProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sin

class AudioDspProcessorTest {

    @Test
    fun computeSoftKneeDrcGain_unityBelowKneeAndAttenuatesAboveThreshold() {
        val processor = SoftwareNoiseReductionProcessor()

        // -26 dBFS -> well below -14 dBFS threshold (-17 dBFS soft knee start)
        val quietGain = processor.computeSoftKneeDrcGain(0.05f)
        assertEquals(1.0f, quietGain, 0.0005f)

        // ~0 dBFS -> strongly above -14 dBFS threshold -> attenuated
        val hotGain = processor.computeSoftKneeDrcGain(0.95f)
        assertTrue("Expected DRC gain < 0.75 at 0 dBFS, got $hotGain", hotGain < 0.75f)
        assertTrue("Expected positive DRC gain, got $hotGain", hotGain > 0.15f)
    }

    @Test
    fun applySoftCeiling_clampsExtremePeaksBelowZeroPointThreeDbfs() {
        val processor = SoftwareNoiseReductionProcessor()
        val ceiling = 0.96605f

        assertEquals(0.42f, processor.applySoftCeiling(0.42f), 0.0001f)
        assertEquals(0f, processor.applySoftCeiling(Float.NaN), 0.0001f)

        val limitedPositive = processor.applySoftCeiling(2.8f)
        val limitedNegative = processor.applySoftCeiling(-3.2f)
        assertTrue(limitedPositive in 0.85f..ceiling)
        assertTrue(limitedNegative in -ceiling..-0.85f)
    }

    @Test
    fun processor_pcmFloatPipelineOutputsFiniteNonClippingAudio() {
        val processor = SoftwareNoiseReductionProcessor().apply {
            float32Enabled = true
            studioDrcEnabled = true
            intensity = 0.25f
            clarityBypass = false
        }

        val format = AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT)
        val configured = processor.configure(format)
        assertEquals(C.ENCODING_PCM_FLOAT, configured.encoding)
        processor.flush()

        val frames = 1024
        val input = ByteBuffer.allocateDirect(frames * 2 * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val sample = (0.98 * sin(2.0 * Math.PI * 440.0 * i / 48000.0)).toFloat()
            input.putFloat(sample)
            input.putFloat(sample * 0.9f)
        }
        input.flip()

        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.nativeOrder())
        assertEquals(frames * 2 * 4, output.remaining())

        var maxPeak = 0f
        while (output.hasRemaining()) {
            val s = output.float
            assertTrue("Expected finite output sample, got $s", s.isFinite())
            assertTrue("Expected sample within [-1.0, 1.0], got $s", abs(s) <= 1.0f)
            if (abs(s) > maxPeak) maxPeak = abs(s)
        }
        assertTrue("Expected audible non-silent processed output, got peak $maxPeak", maxPeak > 0.2f)
    }

    @Test
    fun processor_float32AndStudioDrcWithoutNrHasZeroLatencyAndSoftCeiling() {
        val processor = SoftwareNoiseReductionProcessor().apply {
            float32Enabled = true
            studioDrcEnabled = true
            intensity = 0.0f
            clarityBypass = false
        }

        val format = AudioProcessor.AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT)
        processor.configure(format)
        processor.flush()

        val frames = 256
        val input = ByteBuffer.allocateDirect(frames * 2 * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val sample = (0.95 * sin(2.0 * Math.PI * 1000.0 * i / 48000.0)).toFloat()
            input.putFloat(sample)
            input.putFloat(sample)
        }
        input.flip()

        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.nativeOrder())
        assertEquals(frames * 2 * 4, output.remaining())

        var maxPeak = 0f
        while (output.hasRemaining()) {
            val s = output.float
            assertTrue(s.isFinite())
            assertTrue(abs(s) <= 0.9661f)
            if (abs(s) > maxPeak) maxPeak = abs(s)
        }
        assertTrue("Expected immediate non-silent DRC output, got peak $maxPeak", maxPeak > 0.4f)
    }

    @Test
    fun processor_clarityBypass_preservesPcm16BitPassthroughExactly() {
        val processor = SoftwareNoiseReductionProcessor().apply {
            float32Enabled = true
            studioDrcEnabled = true
            intensity = 0.8f
            clarityBypass = true
        }

        val format = AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush()

        val frames = 128
        val expected = ShortArray(frames * 2) { idx ->
            ((idx % 37) * 512 - 9000).toShort()
        }
        val input = ByteBuffer.allocateDirect(expected.size * 2).order(ByteOrder.nativeOrder())
        expected.forEach { input.putShort(it) }
        input.flip()

        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.nativeOrder())
        assertEquals(expected.size * 2, output.remaining())

        for (i in expected.indices) {
            assertEquals("Sample mismatch at index $i during Clarity bypass", expected[i], output.short)
        }
    }
}
