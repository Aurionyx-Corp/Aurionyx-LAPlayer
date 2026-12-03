package com.example.data.engine

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.log10
import kotlin.math.sqrt

private const val TAG = "AmbientMaskingManager"

/**
 * Smart External Noise Adaptation ("Ambient Masking"):
 * - Samples ambient sound level in real time via AudioRecord ONLY when enabled and mic permission is granted.
 * - Computes smoothed SPL estimate (0..100 dB scale) using exponential moving average (EMA).
 * - Smoothly boosts playback gain and low-frequency bass warmth when loud surrounding noise/speech is detected,
 *   and decays smoothly back to baseline in quiet environments.
 */
class AmbientMaskingManager(private val context: Context) {

    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val _ambientDb = MutableStateFlow(32f)
    val ambientDb: StateFlow<Float> = _ambientDb.asStateFlow()

    private val _adaptiveGainBoost = MutableStateFlow(0f)
    val adaptiveGainBoost: StateFlow<Float> = _adaptiveGainBoost.asStateFlow()

    private var monitorJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    fun hasRecordPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun start(onAdjustmentChanged: (gainBoost: Float, bassDelta: Int) -> Unit) {
        if (!hasRecordPermission()) {
            Log.w(TAG, "RECORD_AUDIO permission not granted; skipping Ambient Masking start")
            _isActive.value = false
            return
        }
        if (monitorJob?.isActive == true) return

        _isActive.value = true
        monitorJob = scope.launch {
            val sampleRate = 16000
            val channelConfig = AudioFormat.CHANNEL_IN_MONO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val minBuffer = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
                .coerceAtLeast(2048)

            var audioRecord: AudioRecord? = null
            try {
                audioRecord = try {
                    AudioRecord(
                        MediaRecorder.AudioSource.VOICE_RECOGNITION,
                        sampleRate,
                        channelConfig,
                        audioFormat,
                        minBuffer * 2
                    )
                } catch (_: Throwable) {
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        channelConfig,
                        audioFormat,
                        minBuffer * 2
                    )
                }

                if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                    Log.w(TAG, "AudioRecord not initialized on this device")
                    _isActive.value = false
                    onAdjustmentChanged(0f, 0)
                    return@launch
                }

                audioRecord.startRecording()
                val buffer = ShortArray(1024)
                var smoothedDb = 36f
                var currentBoost = 0f

                while (isActive) {
                    val read = audioRecord.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var sumSquares = 0.0
                        for (i in 0 until read) {
                            val s = buffer[i].toDouble()
                            sumSquares += s * s
                        }
                        val rms = sqrt(sumSquares / read).coerceAtLeast(1.0)
                        // Convert 16-bit PCM RMS into an intuitive ~25..95 dB environmental scale
                        val rawDb = (20.0 * log10(rms / 32768.0) + 96.0).toFloat().coerceIn(22f, 98f)
                        smoothedDb = smoothedDb * 0.78f + rawDb * 0.22f
                        _ambientDb.value = smoothedDb

                        // Map ambient noise (>54 dB -> up to 85 dB) to smooth 0..1 intensity
                        val targetNorm = ((smoothedDb - 54f) / 30f).coerceIn(0f, 1f)
                        // Fast attack when noise spikes, gentle decay (~2.5s) when quiet
                        val smoothingRate = if (targetNorm > currentBoost) 0.28f else 0.08f
                        currentBoost = currentBoost + (targetNorm - currentBoost) * smoothingRate
                        _adaptiveGainBoost.value = currentBoost

                        val gainBoost = (currentBoost * 0.24f).coerceIn(0f, 0.24f)
                        val bassDelta = (currentBoost * 24f).toInt().coerceIn(0, 24)
                        onAdjustmentChanged(gainBoost, bassDelta)
                    }
                    delay(180L)
                }
            } catch (se: SecurityException) {
                Log.w(TAG, "Mic permission revoked during Ambient Masking: ${se.message}")
            } catch (t: Throwable) {
                Log.w(TAG, "Ambient Masking loop stopped safely: ${t.message}")
            } finally {
                try {
                    audioRecord?.stop()
                } catch (_: Throwable) {}
                try {
                    audioRecord?.release()
                } catch (_: Throwable) {}
                _isActive.value = false
                _adaptiveGainBoost.value = 0f
                onAdjustmentChanged(0f, 0)
            }
        }
    }

    fun stop(onAdjustmentChanged: (gainBoost: Float, bassDelta: Int) -> Unit = { _, _ -> }) {
        monitorJob?.cancel()
        monitorJob = null
        _isActive.value = false
        _adaptiveGainBoost.value = 0f
        onAdjustmentChanged(0f, 0)
    }

    fun release() {
        stop()
        scope.cancel()
    }
}
