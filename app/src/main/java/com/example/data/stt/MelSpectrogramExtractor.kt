package com.example.data.stt

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin 80-channel Whisper log-Mel spectrogram extractor (16 kHz PCM -> [80 x 3000] Float32)
 * designed for background execution on Dispatchers.Default.
 */
object MelSpectrogramExtractor {

    const val SAMPLE_RATE = 16_000
    const val N_FFT = 400
    const val FFT_SIZE = 512 // Next power of 2 >= N_FFT for fast radix-2 FFT
    const val HOP_LENGTH = 160
    const val N_MELS = 80
    const val CHUNK_SAMPLES = SAMPLE_RATE * 30 // 480,000 samples = 30s
    const val N_FRAMES = 3000 // 480,000 / 160

    private val hannWindow: FloatArray by lazy {
        FloatArray(N_FFT) { i ->
            (0.5 * (1.0 - cos(2.0 * PI * i / N_FFT))).toFloat()
        }
    }

    private val melFilters: Array<FloatArray> by lazy {
        buildMelFilterBank(
            nMels = N_MELS,
            nFftBins = FFT_SIZE / 2 + 1,
            sampleRate = SAMPLE_RATE,
            fMin = 0.0,
            fMax = 8000.0
        )
    }

    /**
     * Converts up to 30 seconds of mono 16kHz audio PCM (-1f..1f) into a flattened
     * row-major [80, 3000] FloatArray normalized for Whisper TFLite / LiteRT models.
     */
    fun computeLogMelSpectrogram30s(pcm16k: FloatArray): FloatArray {
        val padded = FloatArray(CHUNK_SAMPLES)
        val copyLen = min(pcm16k.size, CHUNK_SAMPLES)
        pcm16k.copyInto(padded, destinationOffset = 0, startIndex = 0, endIndex = copyLen)

        val nFftBins = FFT_SIZE / 2 + 1
        val out = FloatArray(N_MELS * N_FRAMES)
        val real = FloatArray(FFT_SIZE)
        val imag = FloatArray(FFT_SIZE)
        val power = FloatArray(nFftBins)

        var maxLog = Float.NEGATIVE_INFINITY
        val halfWindow = N_FFT / 2

        for (frame in 0 until N_FRAMES) {
            val center = frame * HOP_LENGTH
            real.fill(0f)
            imag.fill(0f)

            for (i in 0 until N_FFT) {
                val sampleIdx = center - halfWindow + i
                val sample = if (sampleIdx in padded.indices) padded[sampleIdx] else 0f
                real[i] = sample * hannWindow[i]
            }

            fftRadix2(real, imag)

            for (k in 0 until nFftBins) {
                val re = real[k]
                val im = imag[k]
                power[k] = (re * re) + (im * im)
            }

            for (m in 0 until N_MELS) {
                var melEnergy = 0.0f
                val filterRow = melFilters[m]
                for (k in 0 until nFftBins) {
                    melEnergy += filterRow[k] * power[k]
                }
                val logVal = log10(max(melEnergy, 1e-10f))
                out[m * N_FRAMES + frame] = logVal
                if (logVal > maxLog) maxLog = logVal
            }
        }

        val floor = if (maxLog.isFinite()) maxLog - 8.0f else -8.0f
        for (idx in out.indices) {
            val clamped = max(out[idx], floor)
            out[idx] = (clamped + 4.0f) / 4.0f
        }
        return out
    }

    /**
     * Energy-based Voice Activity Segmentation producing clean spoken time windows (ms)
     * suitable for timestamping Whisper segments into .srt cues.
     */
    fun segmentSpeechWindows(
        pcm16k: FloatArray,
        sampleRate: Int = SAMPLE_RATE,
        maxSegmentMs: Long = 6500L,
        minSegmentMs: Long = 900L
    ): List<Pair<Long, Long>> {
        if (pcm16k.isEmpty()) return emptyList()
        val totalDurationMs = (pcm16k.size * 1000L) / sampleRate
        val stepSamples = (sampleRate * 200L / 1000L).toInt().coerceAtLeast(1) // 200ms frames
        val energies = ArrayList<Float>((pcm16k.size / stepSamples) + 1)

        var pos = 0
        while (pos < pcm16k.size) {
            val end = min(pos + stepSamples, pcm16k.size)
            var sumSq = 0.0
            for (i in pos until end) {
                val s = pcm16k[i].toDouble()
                sumSq += s * s
            }
            energies.add(sqrt(sumSq / (end - pos)).toFloat())
            pos = end
        }

        val avgEnergy = energies.average().toFloat().coerceAtLeast(0.002f)
        val threshold = (avgEnergy * 0.38f).coerceIn(0.003f, 0.04f)

        val windows = mutableListOf<Pair<Long, Long>>()
        var segStartMs: Long? = null
        var lastActiveMs = 0L

        energies.forEachIndexed { idx, rms ->
            val tMs = idx * 200L
            if (rms >= threshold) {
                if (segStartMs == null) segStartMs = tMs
                lastActiveMs = min(tMs + 200L, totalDurationMs)
                val currentStart = segStartMs!!
                if (lastActiveMs - currentStart >= maxSegmentMs) {
                    windows.add(currentStart to lastActiveMs)
                    segStartMs = null
                }
            } else {
                val currentStart = segStartMs
                if (currentStart != null && (tMs - lastActiveMs) >= 450L) {
                    val segEnd = min(lastActiveMs + 150L, totalDurationMs)
                    if (segEnd - currentStart >= minSegmentMs) {
                        windows.add(currentStart to segEnd)
                    }
                    segStartMs = null
                }
            }
        }

        val trailingStart = segStartMs
        if (trailingStart != null && totalDurationMs - trailingStart >= 400L) {
            windows.add(trailingStart to totalDurationMs)
        }

        if (windows.isEmpty() && totalDurationMs > 300L) {
            // Even quiet tracks get uniform 6s windows so Whisper decoding still evaluates speech
            var cur = 0L
            while (cur < totalDurationMs) {
                val next = min(cur + 6000L, totalDurationMs)
                if (next - cur >= 500L) {
                    windows.add(cur to next)
                }
                cur = next
            }
        }

        return windows
    }

    private fun fftRadix2(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]
                real[i] = real[j]
                real[j] = tr
                val ti = imag[i]
                imag[i] = imag[j]
                imag[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wlenRe = cos(ang).toFloat()
            val wlenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1.0f
                var wIm = 0.0f
                val half = len / 2
                for (k in 0 until half) {
                    val uRe = real[i + k]
                    val uIm = imag[i + k]
                    val vRe = real[i + k + half] * wRe - imag[i + k + half] * wIm
                    val vIm = real[i + k + half] * wIm + imag[i + k + half] * wRe
                    real[i + k] = uRe + vRe
                    imag[i + k] = uIm + vIm
                    real[i + k + half] = uRe - vRe
                    imag[i + k + half] = uIm - vIm
                    val nextWRe = wRe * wlenRe - wIm * wlenIm
                    wIm = wRe * wlenIm + wIm * wlenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }

    /**
     * Librosa-compatible Slaney mel scale used by the official LiteRT Whisper
     * preprocessing pipeline. Whisper expects Slaney-spaced filters, not HTK mel.
     */
    private fun hzToMel(hz: Double): Double {
        val fSp = 200.0 / 3.0
        val minLogHz = 1000.0
        val minLogMel = minLogHz / fSp
        val logStep = ln(6.4) / 27.0
        return if (hz < minLogHz) {
            hz / fSp
        } else {
            minLogMel + ln(hz / minLogHz) / logStep
        }
    }

    private fun melToHz(mel: Double): Double {
        val fSp = 200.0 / 3.0
        val minLogHz = 1000.0
        val minLogMel = minLogHz / fSp
        val logStep = ln(6.4) / 27.0
        return if (mel < minLogMel) {
            mel * fSp
        } else {
            minLogHz * Math.exp(logStep * (mel - minLogMel))
        }
    }

    private fun buildMelFilterBank(
        nMels: Int,
        nFftBins: Int,
        sampleRate: Int,
        fMin: Double,
        fMax: Double
    ): Array<FloatArray> {
        val melMin = hzToMel(fMin)
        val melMax = hzToMel(fMax)
        val melPoints = DoubleArray(nMels + 2) { idx ->
            melMin + (melMax - melMin) * idx / (nMels + 1)
        }
        val hzPoints = DoubleArray(nMels + 2) { idx -> melToHz(melPoints[idx]) }
        val fftFreqs = DoubleArray(nFftBins) { idx ->
            (sampleRate / 2.0) * idx / (nFftBins - 1)
        }

        return Array(nMels) { m ->
            val left = hzPoints[m]
            val center = hzPoints[m + 1]
            val right = hzPoints[m + 2]
            val norm = 2.0 / max(right - left, 1e-6)
            FloatArray(nFftBins) { k ->
                val f = fftFreqs[k]
                val w = when {
                    f < left || f > right -> 0.0
                    f <= center -> (f - left) / max(center - left, 1e-6)
                    else -> (right - f) / max(right - center, 1e-6)
                }
                (w * norm).toFloat()
            }
        }
    }
}
