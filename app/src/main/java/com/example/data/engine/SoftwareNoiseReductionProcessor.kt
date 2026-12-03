package com.example.data.engine

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real-time 32-bit Float Software DSP Processor for Media3 ExoPlayer.
 *
 * Handles both native [C.ENCODING_PCM_FLOAT] (IEEE 754 32-bit float) and
 * [C.ENCODING_PCM_16BIT] (promoted internally to 32-bit float precision when
 * [float32Enabled] is active).
 *
 * Zero-allocation real-time pipeline:
 * 1. DC-offset & 75 Hz sub-rumble IIR high-pass filter (when spectral NR > 1%).
 * 2. 50% overlap-add 512-point radix-2 FFT with sqrt-Hann analysis/synthesis windows
 *    and adaptive minimum-statistics Wiener spectral noise reduction.
 * 3. Subtle Studio Dynamic Range Compressor (DRC): linked stereo envelope follower,
 *    -14 dBFS threshold, 2.2:1 ratio, 6 dB soft knee, 12 ms attack / 140 ms release,
 *    +1.5 dB makeup gain, and -0.3 dBFS soft-knee ceiling to prevent clipping.
 */
@OptIn(UnstableApi::class)
class SoftwareNoiseReductionProcessor : BaseAudioProcessor() {

    companion object {
        private const val FFT_SIZE = 512
        private const val HOP_SIZE = FFT_SIZE / 2
        private const val NUM_BINS = FFT_SIZE / 2 + 1

        // Studio DRC calibration constants
        private const val DRC_THRESHOLD_DB = -14.0f
        private const val DRC_RATIO = 2.2f
        private const val DRC_KNEE_DB = 6.0f
        private const val DRC_MAKEUP_LINEAR = 1.1885f // +1.5 dB
        private const val DRC_CEILING_LINEAR = 0.96605f // -0.3 dBFS
    }

    @Volatile
    var intensity: Float = 0.0f
        set(value) {
            field = (if (value.isFinite()) value else 0f).coerceIn(0f, 1f)
        }

    @Volatile
    var clarityBypass: Boolean = false

    @Volatile
    var float32Enabled: Boolean = true

    @Volatile
    var studioDrcEnabled: Boolean = true

    // Shared immutable lookup tables prepared once off the audio/main thread
    private var sqrtHannWindow: FloatArray? = null
    private var bitReverseTable: IntArray? = null
    private var twiddleCos: FloatArray? = null
    private var twiddleSin: FloatArray? = null

    private var channelCount: Int = 2
    private var sampleRateHz: Int = 44100
    private var inputEncoding: Int = C.ENCODING_PCM_16BIT

    // Per-channel pre-allocated state (allocated only inside onConfigure)
    private var inputFifo: Array<FloatArray> = emptyArray()
    private var outputFifo: Array<FloatArray> = emptyArray()
    private var overlapTail: Array<FloatArray> = emptyArray()
    private var noiseFloor: Array<FloatArray> = emptyArray()
    private var prevGain: Array<FloatArray> = emptyArray()
    private var hpPrevIn: FloatArray = FloatArray(0)
    private var hpPrevOut: FloatArray = FloatArray(0)
    private var frameWorkSamples: FloatArray = FloatArray(0)

    private var fftReal: FloatArray = FloatArray(FFT_SIZE)
    private var fftImag: FloatArray = FloatArray(FFT_SIZE)
    private var fftMagSq: FloatArray = FloatArray(NUM_BINS)

    private var inputWritePos: Int = 0
    private var frameCounter: Int = 0
    private var hpAlpha: Float = 0.99f

    // Linked-channel Studio DRC envelope state
    private var drcEnvelope: Float = 0f
    private var drcAttackCoeff: Float = 0.98f
    private var drcReleaseCoeff: Float = 0.9998f

    fun warmUpAsync(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            ensureTablesReady()
        }
    }

    @Synchronized
    private fun ensureTablesReady() {
        if (sqrtHannWindow != null) return

        val win = FloatArray(FFT_SIZE)
        for (i in 0 until FFT_SIZE) {
            val hann = 0.5 * (1.0 - cos(2.0 * PI * i / FFT_SIZE))
            win[i] = sqrt(hann).toFloat()
        }

        val bits = 31 - Integer.numberOfLeadingZeros(FFT_SIZE)
        val bitRev = IntArray(FFT_SIZE)
        for (i in 0 until FFT_SIZE) {
            var rev = 0
            var x = i
            for (b in 0 until bits) {
                rev = (rev shl 1) or (x and 1)
                x = x shr 1
            }
            bitRev[i] = rev
        }

        val half = FFT_SIZE / 2
        val tCos = FloatArray(half)
        val tSin = FloatArray(half)
        for (k in 0 until half) {
            val angle = -2.0 * PI * k / FFT_SIZE
            tCos[k] = cos(angle).toFloat()
            tSin[k] = sin(angle).toFloat()
        }

        sqrtHannWindow = win
        bitReverseTable = bitRev
        twiddleCos = tCos
        twiddleSin = tSin
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val encoding = inputAudioFormat.encoding
        if ((encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) ||
            inputAudioFormat.channelCount <= 0 ||
            inputAudioFormat.channelCount > 8
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }

        ensureTablesReady()

        inputEncoding = encoding
        channelCount = inputAudioFormat.channelCount
        sampleRateHz = inputAudioFormat.sampleRate.coerceAtLeast(8000)

        // ~75 Hz first-order high-pass filter coefficient
        val rc = 1.0f / (2.0f * PI.toFloat() * 75.0f)
        val dt = 1.0f / sampleRateHz.toFloat()
        hpAlpha = (rc / (rc + dt)).coerceIn(0.85f, 0.998f)

        // Studio DRC attack (12 ms) & release (140 ms) coefficients
        drcAttackCoeff = exp(-1.0 / (0.012 * sampleRateHz)).toFloat().coerceIn(0.5f, 0.9999f)
        drcReleaseCoeff = exp(-1.0 / (0.140 * sampleRateHz)).toFloat().coerceIn(0.8f, 0.99995f)
        drcEnvelope = 0f

        inputFifo = Array(channelCount) { FloatArray(FFT_SIZE) }
        outputFifo = Array(channelCount) { FloatArray(HOP_SIZE) }
        overlapTail = Array(channelCount) { FloatArray(HOP_SIZE) }
        noiseFloor = Array(channelCount) { FloatArray(NUM_BINS) { 1e-6f } }
        prevGain = Array(channelCount) { FloatArray(NUM_BINS) { 1.0f } }
        hpPrevIn = FloatArray(channelCount)
        hpPrevOut = FloatArray(channelCount)
        frameWorkSamples = FloatArray(channelCount)
        inputWritePos = HOP_SIZE
        frameCounter = 0

        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val nrLevel = if (clarityBypass) 0f else intensity
        val useNr = nrLevel > 0.01f
        val useDrc = studioDrcEnabled && !clarityBypass
        val useFloatInternal = float32Enabled || inputEncoding == C.ENCODING_PCM_FLOAT

        if (!useNr && !useDrc) {
            // Fast bit-perfect passthrough when NR and Studio DRC are off (or in Clarity Mode)
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val bytesPerSample = if (inputEncoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val bytesPerFrame = channelCount * bytesPerSample
        val numFrames = remaining / bytesPerFrame
        if (numFrames <= 0) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        if (useNr) {
            ensureTablesReady()
        }

        val outBuffer = replaceOutputBuffer(numFrames * bytesPerFrame)
        val inv32768 = 1.0f / 32768.0f

        for (frame in 0 until numFrames) {
            val fifoIdx = inputWritePos
            val outIdx = fifoIdx - HOP_SIZE

            // Read frame samples (keeping 32-bit float precision when float32Enabled or float PCM)
            for (ch in 0 until channelCount) {
                val rawSample = if (inputEncoding == C.ENCODING_PCM_FLOAT) {
                    val s = inputBuffer.float
                    if (s.isFinite()) s else 0f
                } else {
                    inputBuffer.short.toFloat() * inv32768
                }

                val sample = if (useFloatInternal) {
                    rawSample
                } else {
                    // Quantize to 16-bit precision grid if 32-bit Float Engine is explicitly toggled OFF
                    ((rawSample * 32767.0f).toInt().coerceIn(-32768, 32767)) * inv32768
                }

                frameWorkSamples[ch] = if (useNr) {
                    // Stage 1: Rumble / DC high-pass filter blended by nrLevel
                    val hp = hpAlpha * (hpPrevOut[ch] + sample - hpPrevIn[ch])
                    hpPrevIn[ch] = sample
                    hpPrevOut[ch] = hp
                    val filteredSample = sample + (hp - sample) * (nrLevel * 0.85f)
                    inputFifo[ch][fifoIdx] = filteredSample
                    outputFifo[ch][outIdx]
                } else {
                    sample
                }
            }

            if (useNr) {
                inputWritePos++
                if (inputWritePos >= FFT_SIZE) {
                    processFftHop(nrLevel)
                    for (ch in 0 until channelCount) {
                        System.arraycopy(inputFifo[ch], HOP_SIZE, inputFifo[ch], 0, HOP_SIZE)
                    }
                    inputWritePos = HOP_SIZE
                }
            }

            // Stage 2: Linked-stereo Studio Soft-Knee Dynamic Range Compression + -0.3 dBFS Limiter
            val drcGain = if (useDrc) {
                var framePeak = 0f
                for (ch in 0 until channelCount) {
                    val a = abs(frameWorkSamples[ch])
                    if (a > framePeak) framePeak = a
                }
                val envCoeff = if (framePeak > drcEnvelope) drcAttackCoeff else drcReleaseCoeff
                drcEnvelope = envCoeff * drcEnvelope + (1.0f - envCoeff) * framePeak
                computeSoftKneeDrcGain(drcEnvelope) * DRC_MAKEUP_LINEAR
            } else {
                1.0f
            }

            for (ch in 0 until channelCount) {
                val amplified = frameWorkSamples[ch] * drcGain
                val finalFloat = if (useDrc) {
                    applySoftCeiling(amplified)
                } else {
                    amplified.coerceIn(-1.0f, 1.0f)
                }

                if (inputEncoding == C.ENCODING_PCM_FLOAT) {
                    outBuffer.putFloat(finalFloat.coerceIn(-1.0f, 1.0f))
                } else {
                    val pcmOut = (finalFloat * 32767.0f).toInt().coerceIn(-32768, 32767).toShort()
                    outBuffer.putShort(pcmOut)
                }
            }
        }

        outBuffer.flip()
    }

    /**
     * Pure helper exposed internal for unit-testing DRC gain transfer & ceiling behavior.
     */
    internal fun computeSoftKneeDrcGain(envelopeLevel: Float): Float {
        if (!envelopeLevel.isFinite() || envelopeLevel <= 1e-6f) return 1.0f
        val levelDb = (20.0 * ln(envelopeLevel.toDouble()) / ln(10.0)).toFloat()
        val halfKnee = DRC_KNEE_DB * 0.5f
        val overshoot = levelDb - DRC_THRESHOLD_DB
        val compressedDb = when {
            2.0f * overshoot < -DRC_KNEE_DB -> levelDb
            2.0f * abs(overshoot) <= DRC_KNEE_DB -> {
                val x = overshoot + halfKnee
                levelDb + ((1.0f / DRC_RATIO) - 1.0f) * (x * x) / (2.0f * DRC_KNEE_DB)
            }
            else -> DRC_THRESHOLD_DB + overshoot / DRC_RATIO
        }
        val gainDb = (compressedDb - levelDb).coerceAtMost(0.0f)
        return 10.0.pow((gainDb / 20.0).toDouble()).toFloat().coerceIn(0.15f, 1.0f)
    }

    /**
     * Smooth soft-knee ceiling limiting at -0.3 dBFS ([DRC_CEILING_LINEAR]) to guarantee zero digital clipping.
     */
    internal fun applySoftCeiling(sample: Float): Float {
        if (!sample.isFinite()) return 0f
        val kneeStart = 0.85f
        val absVal = abs(sample)
        if (absVal <= kneeStart) return sample
        val headroom = DRC_CEILING_LINEAR - kneeStart
        val excess = (absVal - kneeStart) / headroom
        val limited = kneeStart + headroom * tanh(excess.toDouble()).toFloat()
        return (if (sample < 0f) -limited else limited).coerceIn(-DRC_CEILING_LINEAR, DRC_CEILING_LINEAR)
    }

    private fun processFftHop(level: Float) {
        val win = sqrtHannWindow ?: return
        val bitRev = bitReverseTable ?: return
        val tCos = twiddleCos ?: return
        val tSin = twiddleSin ?: return

        val overSubtraction = 1.15f + 2.65f * level
        val spectralFloor = (1.0f - 0.88f * level).coerceIn(0.08f, 1.0f)
        val hfCutoffBin = ((8500.0f * FFT_SIZE) / sampleRateHz.toFloat()).toInt().coerceIn(8, NUM_BINS - 1)

        frameCounter++

        for (ch in 0 until channelCount) {
            val inFrame = inputFifo[ch]
            val nf = noiseFloor[ch]
            val pGain = prevGain[ch]

            for (i in 0 until FFT_SIZE) {
                val r = bitRev[i]
                fftReal[r] = inFrame[i] * win[i]
                fftImag[r] = 0f
            }

            runFft(fftReal, fftImag, tCos, tSin, inverse = false)

            val initPhase = frameCounter <= 14
            for (k in 0 until NUM_BINS) {
                val re = fftReal[k]
                val im = fftImag[k]
                val magSq = re * re + im * im
                fftMagSq[k] = magSq

                val currentFloor = nf[k]
                if (initPhase) {
                    nf[k] = if (frameCounter == 1) magSq else min(currentFloor * 0.92f + magSq * 0.08f, magSq * 1.15f + 1e-8f)
                } else {
                    nf[k] = if (magSq < currentFloor) {
                        currentFloor * 0.86f + magSq * 0.14f
                    } else if (magSq < currentFloor * 2.2f) {
                        currentFloor * 0.994f + magSq * 0.006f
                    } else {
                        currentFloor * 0.9993f + magSq * 0.0007f
                    }.coerceAtLeast(1e-9f)
                }
            }

            for (k in 0 until NUM_BINS) {
                val sigPower = fftMagSq[k] + 1e-9f
                val estNoise = nf[k] * overSubtraction
                val snrMargin = (sigPower - estNoise) / sigPower
                var targetGain = max(spectralFloor, snrMargin)

                if (k >= hfCutoffBin && level > 0.25f) {
                    val snr = sigPower / (nf[k] + 1e-9f)
                    if (snr < 3.5f) {
                        val hissAtten = 1.0f - (0.45f * level * (1.0f - snr / 3.5f))
                        targetGain = min(targetGain, max(spectralFloor, hissAtten))
                    }
                }

                if (k in 1..2 && targetGain < 0.35f) {
                    targetGain = max(targetGain, 0.35f * (1f - 0.5f * level))
                }

                val smoothed = pGain[k] * 0.62f + targetGain * 0.38f
                pGain[k] = smoothed

                fftReal[k] *= smoothed
                fftImag[k] *= smoothed
            }

            for (k in 1 until FFT_SIZE / 2) {
                val mirror = FFT_SIZE - k
                fftReal[mirror] = fftReal[k]
                fftImag[mirror] = -fftImag[k]
            }

            for (i in 0 until FFT_SIZE) {
                val r = bitRev[i]
                if (i < r) {
                    val tmpR = fftReal[i]
                    fftReal[i] = fftReal[r]
                    fftReal[r] = tmpR
                    val tmpI = fftImag[i]
                    fftImag[i] = fftImag[r]
                    fftImag[r] = tmpI
                }
            }

            runFft(fftReal, fftImag, tCos, tSin, inverse = true)

            val invN = 1.0f / FFT_SIZE.toFloat()
            val outF = outputFifo[ch]
            val tail = overlapTail[ch]
            for (i in 0 until HOP_SIZE) {
                val firstHalf = (fftReal[i] * invN) * win[i]
                outF[i] = tail[i] + firstHalf
                val secondHalf = (fftReal[i + HOP_SIZE] * invN) * win[i + HOP_SIZE]
                tail[i] = secondHalf
            }
        }
    }

    private fun runFft(
        real: FloatArray,
        imag: FloatArray,
        tCos: FloatArray,
        tSin: FloatArray,
        inverse: Boolean
    ) {
        val n = FFT_SIZE
        val sinSign = if (inverse) -1.0f else 1.0f
        var size = 2
        while (size <= n) {
            val halfSize = size ushr 1
            val tableStep = n / size
            var i = 0
            while (i < n) {
                var k = 0
                for (j in i until i + halfSize) {
                    val tRe = tCos[k]
                    val tIm = tSin[k] * sinSign
                    val partner = j + halfSize
                    val pRe = real[partner]
                    val pIm = imag[partner]
                    val prodRe = pRe * tRe - pIm * tIm
                    val prodIm = pRe * tIm + pIm * tRe

                    val uRe = real[j]
                    val uIm = imag[j]
                    real[partner] = uRe - prodRe
                    imag[partner] = uIm - prodIm
                    real[j] = uRe + prodRe
                    imag[j] = uIm + prodIm
                    k += tableStep
                }
                i += size
            }
            size = size shl 1
        }
    }

    override fun onFlush() {
        for (ch in inputFifo.indices) {
            inputFifo[ch].fill(0f)
            outputFifo[ch].fill(0f)
            overlapTail[ch].fill(0f)
            prevGain[ch].fill(1.0f)
        }
        hpPrevIn.fill(0f)
        hpPrevOut.fill(0f)
        frameWorkSamples.fill(0f)
        drcEnvelope = 0f
        inputWritePos = HOP_SIZE
    }

    override fun onReset() {
        onFlush()
        inputFifo = emptyArray()
        outputFifo = emptyArray()
        overlapTail = emptyArray()
        noiseFloor = emptyArray()
        prevGain = emptyArray()
        hpPrevIn = FloatArray(0)
        hpPrevOut = FloatArray(0)
        frameWorkSamples = FloatArray(0)
    }
}
