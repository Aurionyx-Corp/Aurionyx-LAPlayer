package com.example.data.stt

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.sqrt

/**
 * Captures 16kHz mono PCM audio safely on Dispatchers.IO for offline Whisper voice typing.
 */
class MicPcmRecorder {

    companion object {
        const val MAX_UTTERANCE_SECONDS = 28

        fun hasRecordPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private val capturedChunks = CopyOnWriteArrayList<ShortArray>()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    fun hasRecordPermission(context: Context): Boolean =
        Companion.hasRecordPermission(context)

    fun start(context: Context): Boolean {
        if (!hasRecordPermission(context)) return false
        if (_isRecording.value) return true

        capturedChunks.clear()
        val sampleRate = MelSpectrogramExtractor.SAMPLE_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)

        return try {
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                false
            } else {
                audioRecord = recorder
                recorder.startRecording()
                _isRecording.value = true
                captureJob = scope.launch {
                    val readBuf = ShortArray(1600) // 100ms @ 16kHz
                    val maxSamples = sampleRate * MAX_UTTERANCE_SECONDS
                    var collected = 0
                    while (isActive && _isRecording.value && collected < maxSamples) {
                        val read = recorder.read(readBuf, 0, readBuf.size)
                        if (read > 0) {
                            capturedChunks.add(readBuf.copyOf(read))
                            collected += read
                            var sumSq = 0.0
                            for (i in 0 until read) {
                                val v = readBuf[i] / 32768.0
                                sumSq += v * v
                            }
                            val rms = sqrt(sumSq / read).toFloat()
                            _amplitude.value = (rms * 4.5f).coerceIn(0f, 1f)
                        }
                    }
                }
                true
            }
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun stopAndGetPcm(): FloatArray = withContext(Dispatchers.IO) {
        _isRecording.value = false
        _amplitude.value = 0f
        captureJob?.cancel()
        captureJob = null
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null

        var totalSamples = 0
        for (chunk in capturedChunks) totalSamples += chunk.size
        val result = FloatArray(totalSamples)
        var offset = 0
        for (chunk in capturedChunks) {
            for (s in chunk) {
                result[offset++] = (s / 32768f).coerceIn(-1f, 1f)
            }
        }
        capturedChunks.clear()
        result
    }

    fun release() {
        _isRecording.value = false
        _amplitude.value = 0f
        captureJob?.cancel()
        captureJob = null
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        capturedChunks.clear()
    }
}
