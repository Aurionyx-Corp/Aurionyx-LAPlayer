package com.example.data.audio

import com.example.domain.audio.EqualizerSpec
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure JVM 10-band ISO peaking biquad EQ + Preamp + Bass Boost + soft limiter.
 * Drives JavaSoundFallbackAudioEngine with the exact same EqualizerSpec curve as libVLC and Media3.
 */
class Biquad10BandDspProcessor(
    sampleRateHz: Float = 44_100f
) {
    private data class BiquadCoeffs(
        val b0: Float,
        val b1: Float,
        val b2: Float,
        val a1: Float,
        val a2: Float
    )

    private class ChannelFilterState {
        val z1 = FloatArray(EqualizerSpec.BAND_COUNT)
        val z2 = FloatArray(EqualizerSpec.BAND_COUNT)

        fun reset() {
            z1.fill(0f)
            z2.fill(0f)
        }
    }

    @Volatile
    private var sampleRate = sampleRateHz.coerceIn(8_000f, 192_000f)

    @Volatile
    private var gains10: List<Float> = EqualizerSpec.flatGains()

    @Volatile
    private var preampDb: Float = 0f

    @Volatile
    private var bassBoostPercent: Int = 0

    @Volatile
    private var clarityMode: Boolean = false

    @Volatile
    private var volume: Float = 0.85f

    @Volatile
    private var coeffs: Array<BiquadCoeffs> = computeAllCoeffs()

    private val leftState = ChannelFilterState()
    private val rightState = ChannelFilterState()

    fun setSampleRate(hz: Float) {
        val safe = hz.coerceIn(8_000f, 192_000f)
        if (abs(safe - sampleRate) > 1f) {
            sampleRate = safe
            coeffs = computeAllCoeffs()
            leftState.reset()
            rightState.reset()
        }
    }

    fun updateParameters(
        gains10: List<Float> = this.gains10,
        preampDb: Float = this.preampDb,
        bassBoostPercent: Int = this.bassBoostPercent,
        clarityMode: Boolean = this.clarityMode,
        volume: Float = this.volume
    ) {
        this.gains10 = EqualizerSpec.resampleTo10Bands(gains10)
        this.preampDb = EqualizerSpec.clampPreamp(preampDb)
        this.bassBoostPercent = bassBoostPercent.coerceIn(0, 100)
        this.clarityMode = clarityMode
        this.volume = volume.coerceIn(0f, 1f)
        this.coeffs = computeAllCoeffs()
    }

    fun resetFilters() {
        leftState.reset()
        rightState.reset()
    }

    private fun effectiveBandGainDb(index: Int): Float {
        val base = gains10.getOrElse(index) { 0f }
        if (clarityMode) {
            return base.coerceIn(EqualizerSpec.MIN_GAIN_DB, 0f)
        }
        val bassFactor = bassBoostPercent / 100f
        val bassExtra = when (index) {
            0 -> 3.0f * bassFactor
            1 -> 2.5f * bassFactor
            2 -> 1.5f * bassFactor
            else -> 0f
        }
        return EqualizerSpec.clampGain(base + bassExtra)
    }

    private fun computeAllCoeffs(): Array<BiquadCoeffs> {
        val sr = sampleRate
        val q = 1.41f
        return Array(EqualizerSpec.BAND_COUNT) { idx ->
            val fc = EqualizerSpec.BAND_FREQUENCIES_HZ[idx].toFloat().coerceAtMost(sr * 0.45f)
            val gainDb = effectiveBandGainDb(idx)
            if (abs(gainDb) < 0.05f) {
                BiquadCoeffs(1f, 0f, 0f, 0f, 0f)
            } else {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * (fc / sr)
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)

                val b0 = 1.0 + alpha * a
                val b1 = -2.0 * cosW0
                val b2 = 1.0 - alpha * a
                val a0 = 1.0 + alpha / a
                val a1 = -2.0 * cosW0
                val a2 = 1.0 - alpha / a

                BiquadCoeffs(
                    b0 = (b0 / a0).toFloat(),
                    b1 = (b1 / a0).toFloat(),
                    b2 = (b2 / a0).toFloat(),
                    a1 = (a1 / a0).toFloat(),
                    a2 = (a2 / a0).toFloat()
                )
            }
        }
    }

    fun processInterleavedFloatSamples(samples: FloatArray, channels: Int, count: Int = samples.size) {
        val activeCoeffs = coeffs
        val effectivePreampDb = if (clarityMode) preampDb.coerceAtMost(0f) else preampDb
        val preampLinear = 10.0.pow(effectivePreampDb / 20.0).toFloat()
        val gainScalar = preampLinear * volume
        val chCount = channels.coerceIn(1, 2)

        var i = 0
        while (i < count) {
            val ch = i % chCount
            val state = if (ch == 0) leftState else rightState
            var x = samples[i] * gainScalar
            for (b in 0 until EqualizerSpec.BAND_COUNT) {
                val c = activeCoeffs[b]
                if (c.b1 != 0f || c.b2 != 0f) {
                    val y = c.b0 * x + state.z1[b]
                    state.z1[b] = c.b1 * x - c.a1 * y + state.z2[b]
                    state.z2[b] = c.b2 * x - c.a2 * y
                    x = y
                }
            }
            // Soft limiter to guarantee zero digital clipping under +15 dB boost + Preamp
            samples[i] = if (abs(x) > 0.92f) tanh(x.toDouble()).toFloat() else x.coerceIn(-1f, 1f)
            i++
        }
    }

    fun processPcm16LittleEndian(pcmBytes: ByteArray, lengthBytes: Int, channels: Int): List<Float> {
        val sampleCount = lengthBytes / 2
        if (sampleCount <= 0) return List(20) { 0.05f }
        val floatSamples = FloatArray(sampleCount)
        for (i in 0 until sampleCount) {
            val lo = pcmBytes[i * 2].toInt() and 0xFF
            val hi = pcmBytes[i * 2 + 1].toInt()
            val s = ((hi shl 8) or lo).toShort()
            floatSamples[i] = s / 32768f
        }
        processInterleavedFloatSamples(floatSamples, channels, sampleCount)
        for (i in 0 until sampleCount) {
            val clamped = (floatSamples[i] * 32767f).toInt().coerceIn(-32768, 32767)
            pcmBytes[i * 2] = (clamped and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((clamped ushr 8) and 0xFF).toByte()
        }
        return computeSpectrum20(floatSamples, sampleCount)
    }

    fun computeSpectrum20(samples: FloatArray, sampleCount: Int = samples.size): List<Float> {
        if (sampleCount <= 0) return List(20) { 0.05f }
        val bucketSize = (sampleCount / 20).coerceAtLeast(1)
        return List(20) { bandIdx ->
            val start = (bandIdx * bucketSize).coerceAtMost(sampleCount - 1)
            val end = ((bandIdx + 1) * bucketSize).coerceAtMost(sampleCount)
            var sumSq = 0.0
            for (j in start until end) {
                val v = samples[j].toDouble()
                sumSq += v * v
            }
            val rms = sqrt(sumSq / (end - start).coerceAtLeast(1)).toFloat()
            val eqBias = (effectiveBandGainDb(bandIdx / 2) + 15f) / 30f
            (rms * 2.2f * (0.6f + eqBias * 0.6f)).coerceIn(0.05f, 1.0f)
        }
    }
}
