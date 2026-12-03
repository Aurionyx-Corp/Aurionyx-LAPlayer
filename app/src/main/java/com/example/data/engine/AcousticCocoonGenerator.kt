package com.example.data.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val TAG = "AcousticCocoonGenerator"

/**
 * Offline Acoustic Masking ("Acoustic Cocoon"):
 * - Requires ZERO microphone permissions and works completely offline.
 * - Synthesizes warm, soothing low-frequency brown/pink noise procedurally via AudioTrack.
 * - Runs independently on Dispatchers.IO so soft acoustic masking continues smoothly
 *   both alongside tracks and during playback pauses to shield against nearby voices.
 */
class AcousticCocoonGenerator {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var generatorJob: Job? = null

    @Volatile
    var targetVolume: Float = 0.28f
        private set

    @Volatile
    private var shouldRun = false

    fun setVolume(volume: Float) {
        targetVolume = (if (volume.isFinite()) volume else 0.28f).coerceIn(0.02f, 0.85f)
    }

    fun start(volume: Float = targetVolume) {
        setVolume(volume)
        if (shouldRun && generatorJob?.isActive == true) return
        shouldRun = true

        generatorJob = scope.launch {
            val sampleRate = 44100
            val channelOut = AudioFormat.CHANNEL_OUT_STEREO
            val encoding = AudioFormat.ENCODING_PCM_16BIT
            val minBufBytes = AudioTrack.getMinBufferSize(sampleRate, channelOut, encoding)
                .coerceAtLeast(8192)
            var audioTrack: AudioTrack? = null

            try {
                audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(encoding)
                            .setSampleRate(sampleRate)
                            .setChannelMask(channelOut)
                            .build()
                    )
                    .setBufferSizeInBytes(minBufBytes * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                if (audioTrack.state != AudioTrack.STATE_INITIALIZED) {
                    Log.w(TAG, "AudioTrack failed to initialize for Acoustic Cocoon")
                    return@launch
                }

                audioTrack.play()

                val framesPerChunk = 1024
                val stereoSamples = ShortArray(framesPerChunk * 2)

                // Independent warm brown-noise integrators + pink shelf filters for L/R spatial feel
                var brownL = 0.0
                var brownR = 0.0
                var lpL = 0.0
                var lpR = 0.0
                var currentEnvelope = 0.0
                var panPhase = 0.0
                val rng = Random(System.nanoTime())

                while (isActive && shouldRun) {
                    val goalEnv = targetVolume.toDouble().coerceIn(0.02, 0.85)

                    for (i in 0 until framesPerChunk) {
                        // Smooth 300ms-style exponential envelope transitions
                        currentEnvelope += (goalEnv - currentEnvelope) * 0.00025

                        val whiteL = rng.nextDouble() * 2.0 - 1.0
                        val whiteR = rng.nextDouble() * 2.0 - 1.0

                        // Brown/Pink hybrid integration with gentle DC leak
                        brownL = (brownL + 0.028 * whiteL) * 0.992
                        brownR = (brownR + 0.028 * whiteR) * 0.992

                        // Soft low-pass warmth (~240 Hz shelf focus)
                        lpL = lpL * 0.86 + brownL * 0.14
                        lpR = lpR * 0.86 + brownR * 0.14

                        // Subtle oceanic modulation (0.12 Hz breathing swell)
                        panPhase += 0.000017
                        val swell = 0.82 + 0.18 * sin(panPhase)
                        val stereoBlendL = lpL * (0.9 + 0.1 * cos(panPhase * 0.7))
                        val stereoBlendR = lpR * (0.9 - 0.1 * cos(panPhase * 0.7))

                        val outL = (stereoBlendL * swell * currentEnvelope * 26000.0)
                            .coerceIn(-32000.0, 32000.0).toInt().toShort()
                        val outR = (stereoBlendR * swell * currentEnvelope * 26000.0)
                            .coerceIn(-32000.0, 32000.0).toInt().toShort()

                        val idx = i * 2
                        stereoSamples[idx] = outL
                        stereoSamples[idx + 1] = outR
                    }

                    audioTrack.write(stereoSamples, 0, stereoSamples.size)
                }

                // Graceful fade-out tail to eliminate click on stop
                for (i in 0 until framesPerChunk) {
                    val fade = 1.0 - (i.toDouble() / framesPerChunk)
                    val idx = i * 2
                    stereoSamples[idx] = (stereoSamples[idx] * fade).toInt().toShort()
                    stereoSamples[idx + 1] = (stereoSamples[idx + 1] * fade).toInt().toShort()
                }
                audioTrack.write(stereoSamples, 0, stereoSamples.size)
            } catch (t: Throwable) {
                Log.w(TAG, "Acoustic Cocoon stopped cleanly: ${t.message}")
            } finally {
                try {
                    audioTrack?.pause()
                    audioTrack?.flush()
                    audioTrack?.stop()
                } catch (_: Throwable) {}
                try {
                    audioTrack?.release()
                } catch (_: Throwable) {}
            }
        }
    }

    fun stop() {
        shouldRun = false
        generatorJob?.cancel()
        generatorJob = null
    }

    fun release() {
        stop()
        scope.cancel()
    }
}
