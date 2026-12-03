package com.example.data.engine

import android.content.Context
import android.media.audiofx.Visualizer
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.*

private const val TAG = "AudioVisualizerManager"

typealias VisualizerState = com.example.domain.engine.VisualizerState

/**
 * High-performance Audio Visualizer and Beat Detection Engine:
 * - Uses native android.media.audiofx.Visualizer attached to ExoPlayer's audio session.
 * - Extracts real-time waveform and FFT frequency bins.
 * - Implements statistical beat detection algorithm on sub-bass/bass frequency bands.
 * - Provides graceful synthetic audio pulse fallback if audiofx permissions are unavailable.
 */
class AudioVisualizerManager(private val context: Context) {

    private var visualizer: Visualizer? = null
    private var currentAudioSessionId: Int = 0

    private val _visualizerState = MutableStateFlow(VisualizerState())
    val visualizerState: StateFlow<VisualizerState> = _visualizerState.asStateFlow()

    private var isPlaying = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    // Beat Detection state
    private val energyHistory = FloatArray(32) { 0.05f }
    private var energyHistoryIndex = 0
    private var lastBeatTimestamp = 0L
    private var currentBeatPulse = 0f
    private var beatCounter = 0L

    // Smooth frequency bands (24 bands)
    private val smoothBands = FloatArray(24) { 0.05f }
    private val smoothWaveform = FloatArray(64) { 0f }

    private var fallbackJob: Job? = null
    private var isHardwareVisualizerActive = false
    private val processingWaveform = AtomicBoolean(false)
    private val processingFft = AtomicBoolean(false)
    private var reusableMagnitudes = FloatArray(128)
    @Volatile
    private var minFrameIntervalMs: Long = 33L
    @Volatile
    private var lastWaveformEmitMs: Long = 0L
    @Volatile
    private var lastFftEmitMs: Long = 0L

    init {
        scope.launch {
            _visualizerState.subscriptionCount
                .map { it > 0 }
                .distinctUntilChanged()
                .collect { hasObservers ->
                    updateCaptureActivation(hasObservers)
                }
        }
    }

    fun setTargetFps(fps: Int) {
        val clamped = fps.coerceIn(15, 60)
        minFrameIntervalMs = (1000L / clamped).coerceAtLeast(16L)
    }

    private fun updateCaptureActivation(hasObservers: Boolean) {
        val shouldCapture = isPlaying && hasObservers
        try {
            visualizer?.enabled = shouldCapture
        } catch (_: Throwable) {}
        if (shouldCapture) {
            if (!isHardwareVisualizerActive) {
                startFallbackSimulation()
            }
        } else {
            stopFallbackSimulation()
        }
    }

    /**
     * Connects to the given audioSessionId from ExoPlayer.
     */
    fun attachAudioSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == currentAudioSessionId) return
        currentAudioSessionId = audioSessionId

        releaseVisualizer()
        initHardwareVisualizer(audioSessionId)
    }

    private fun initHardwareVisualizer(sessionId: Int) {
        try {
            val vis = Visualizer(sessionId).apply {
                val range = Visualizer.getCaptureSizeRange()
                captureSize = 256.coerceIn(range[0], range[1])
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (waveform != null && isPlaying) {
                                processWaveform(waveform)
                            }
                        }

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft != null && isPlaying) {
                                processFft(fft)
                            }
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    true,
                    true
                )
                enabled = isPlaying && _visualizerState.subscriptionCount.value > 0
            }
            visualizer = vis
            isHardwareVisualizerActive = true
            stopFallbackSimulation()
            Log.d(TAG, "Native Visualizer successfully initialized for session $sessionId")
        } catch (t: Throwable) {
            Log.w(TAG, "Could not initialize hardware Visualizer: ${t.message}. Using synthetic fallback.")
            visualizer = null
            isHardwareVisualizerActive = false
            if (isPlaying && _visualizerState.subscriptionCount.value > 0) {
                startFallbackSimulation()
            }
        }
    }

    fun onPlaybackStateChanged(playing: Boolean) {
        isPlaying = playing
        val hasObservers = _visualizerState.subscriptionCount.value > 0
        try {
            visualizer?.enabled = playing && hasObservers
        } catch (t: Throwable) {
            Log.w(TAG, "Error toggling visualizer enabled: ${t.message}")
        }

        if (playing) {
            if (!isHardwareVisualizerActive && hasObservers) {
                startFallbackSimulation()
            }
        } else {
            stopFallbackSimulation()
            // Reset to calm state
            scope.launch {
                _visualizerState.value = VisualizerState(
                    waveform = FloatArray(64) { 0f },
                    fftBands = FloatArray(24) { 0.03f },
                    beatPulse = 0f,
                    bassEnergy = 0f,
                    isBeat = false,
                    beatCount = beatCounter
                )
            }
        }
    }

    /**
     * Processes 8-bit unsigned PCM waveform data (0..255, centered at 128)
     */
    private fun processWaveform(rawWaveform: ByteArray) {
        if (_visualizerState.subscriptionCount.value <= 0) return
        val now = System.currentTimeMillis()
        if (now - lastWaveformEmitMs < minFrameIntervalMs) return
        if (!processingWaveform.compareAndSet(false, true)) return
        lastWaveformEmitMs = now
        scope.launch {
            try {
                val step = max(1, rawWaveform.size / 64)
                for (i in 0 until 64) {
                    val rawIdx = (i * step).coerceIn(0, rawWaveform.size - 1)
                    val sampleVal = ((rawWaveform[rawIdx].toInt() and 0xFF) - 128) / 128.0f
                    smoothWaveform[i] = smoothWaveform[i] * 0.45f + sampleVal * 0.55f
                }
                currentBeatPulse = max(0f, currentBeatPulse * 0.86f)
                _visualizerState.value = _visualizerState.value.copy(
                    waveform = smoothWaveform.copyOf(),
                    beatPulse = currentBeatPulse,
                    isBeat = false
                )
            } finally {
                processingWaveform.set(false)
            }
        }
    }

    /**
     * Processes FFT frequency data and executes statistical beat detection.
     */
    private fun processFft(rawFft: ByteArray) {
        if (_visualizerState.subscriptionCount.value <= 0) return
        val now = System.currentTimeMillis()
        if (now - lastFftEmitMs < minFrameIntervalMs) return
        if (!processingFft.compareAndSet(false, true)) return
        lastFftEmitMs = now
        scope.launch {
            try {
                val n = rawFft.size
                if (n < 2) return@launch

                val halfN = n / 2
                if (reusableMagnitudes.size < halfN) {
                    reusableMagnitudes = FloatArray(halfN)
                }
                val magnitudes = reusableMagnitudes
                magnitudes[0] = abs(rawFft[0].toFloat()) / 128f

                for (k in 1 until halfN) {
                    val re = rawFft[2 * k].toFloat()
                    val im = rawFft[2 * k + 1].toFloat()
                    magnitudes[k] = sqrt(re * re + im * im) / 128f
                }

            // Sub-bass and Bass energy for beat detection (bins 1 to 6)
            var currentBass = 0f
            val bassBins = min(6, halfN)
            for (i in 1 until bassBins) {
                currentBass += magnitudes[i] * (1.2f - (i * 0.1f))
            }
            currentBass /= max(1, bassBins - 1)

            // Dynamic adaptive beat detection
            val avgEnergy = energyHistory.average().toFloat()
            var variance = 0f
            for (e in energyHistory) {
                val diff = e - avgEnergy
                variance += diff * diff
            }
            variance /= energyHistory.size
            val threshold = avgEnergy * 1.35f + sqrt(variance) * 0.5f

            val now = System.currentTimeMillis()
            var beatDetected = false

            if (currentBass > threshold && (now - lastBeatTimestamp) > 180L && currentBass > 0.12f) {
                beatDetected = true
                lastBeatTimestamp = now
                currentBeatPulse = min(1.0f, (currentBass / max(0.1f, threshold)) * 0.85f + 0.15f)
                beatCounter++
            } else {
                currentBeatPulse = max(0f, currentBeatPulse * 0.86f)
            }

            // Update energy history ring buffer
            energyHistory[energyHistoryIndex] = currentBass
            energyHistoryIndex = (energyHistoryIndex + 1) % energyHistory.size

            // Map FFT into 24 perceptually spaced display bands (logarithmic grouping)
            val numBands = 24
            for (band in 0 until numBands) {
                val minIdx = (2.0.pow((band.toDouble() / numBands) * log2(halfN.toDouble()))).toInt().coerceIn(0, halfN - 1)
                val maxIdx = (2.0.pow(((band + 1).toDouble() / numBands) * log2(halfN.toDouble()))).toInt().coerceIn(minIdx, halfN - 1)

                var bandSum = 0f
                var count = 0
                for (idx in minIdx..maxIdx) {
                    bandSum += magnitudes[idx]
                    count++
                }
                val rawBandMag = if (count > 0) bandSum / count else 0f
                // Smooth attack and decay
                val target = rawBandMag.coerceIn(0.02f, 1.0f)
                smoothBands[band] = if (target > smoothBands[band]) {
                    smoothBands[band] * 0.35f + target * 0.65f // fast rise
                } else {
                    smoothBands[band] * 0.82f + target * 0.18f // smooth falloff
                }
            }

            _visualizerState.value = VisualizerState(
                waveform = smoothWaveform.copyOf(),
                fftBands = smoothBands.copyOf(),
                beatPulse = currentBeatPulse,
                bassEnergy = currentBass,
                isBeat = beatDetected,
                beatCount = beatCounter
            )
            } finally {
                processingFft.set(false)
            }
        }
    }

    /**
     * Synthetic Audio Fallback: Generates rhythmically responsive audio dynamics
     * when native hardware visualizer is unavailable on the device.
     */
    private fun startFallbackSimulation() {
        if (fallbackJob?.isActive == true) return
        fallbackJob = scope.launch {
            var phase = 0.0
            while (isActive && isPlaying) {
                if (_visualizerState.subscriptionCount.value <= 0) {
                    delay(200L)
                    continue
                }
                phase += 0.18
                val now = System.currentTimeMillis()

                // Simulated beat rhythm (~120 BPM)
                val beatCycle = sin(phase * 1.2)
                var beatDetected = false
                if (beatCycle > 0.85 && (now - lastBeatTimestamp) > 280L) {
                    beatDetected = true
                    lastBeatTimestamp = now
                    currentBeatPulse = 0.85f
                    beatCounter++
                } else {
                    currentBeatPulse = max(0f, currentBeatPulse * 0.88f)
                }

                // Simulated 24 frequency bands
                for (i in 0 until 24) {
                    val bandFreq = sin(phase + i * 0.4) * 0.35 + 0.45
                    val bassInfluence = if (i < 5) currentBeatPulse * 0.5 else 0.0
                    val mag = (bandFreq + bassInfluence).toFloat().coerceIn(0.04f, 1.0f)
                    smoothBands[i] = smoothBands[i] * 0.7f + mag * 0.3f
                }

                // Simulated 64-point waveform
                for (i in 0 until 64) {
                    val wave = sin(phase * 1.5 + (i / 64.0) * 4.0 * PI) * (0.35f + currentBeatPulse * 0.4f)
                    smoothWaveform[i] = wave.toFloat()
                }

                _visualizerState.value = VisualizerState(
                    waveform = smoothWaveform.copyOf(),
                    fftBands = smoothBands.copyOf(),
                    beatPulse = currentBeatPulse,
                    bassEnergy = currentBeatPulse,
                    isBeat = beatDetected,
                    beatCount = beatCounter
                )

                delay(minFrameIntervalMs.coerceAtLeast(24L))
            }
        }
    }

    private fun stopFallbackSimulation() {
        fallbackJob?.cancel()
        fallbackJob = null
    }

    fun release() {
        stopFallbackSimulation()
        releaseVisualizer()
        scope.cancel()
    }

    private fun releaseVisualizer() {
        try {
            visualizer?.apply {
                enabled = false
                release()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error releasing visualizer: ${t.message}")
        }
        visualizer = null
        isHardwareVisualizerActive = false
    }
}
