package com.example.data.adapters

import android.content.Context
import com.example.data.engine.LiquidAudioEngine
import com.example.domain.audio.AudioEngine
import com.example.domain.audio.AudioEngineCapabilities
import com.example.domain.audio.AudioEngineState
import com.example.domain.audio.EngineBackendType
import com.example.domain.audio.EqualizerSpec
import com.example.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
class AndroidAudioEngineAdapter(
    context: Context
) : AudioEngine {

    private val engine = LiquidAudioEngine.getInstance(context.applicationContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    private val _queueIndex = MutableStateFlow(-1)
    private val _gaplessEnabled = MutableStateFlow(true)
    private val _errorMessage = MutableStateFlow<String?>(null)

    private val _equalizerBands = MutableStateFlow(EqualizerSpec.flatGains())
    override val equalizerBands: StateFlow<List<Float>> = _equalizerBands.asStateFlow()

    private val _preampDb = MutableStateFlow(engine.preampDb)
    override val preampDb: StateFlow<Float> = _preampDb.asStateFlow()

    private val _bassBoostPercent = MutableStateFlow(engine.currentBassStrength)
    override val bassBoostPercent: StateFlow<Int> = _bassBoostPercent.asStateFlow()

    override val amplitudeSpectrum: StateFlow<List<Float>> = engine.spectrumAmplitudes

    override val capabilities: AudioEngineCapabilities = AudioEngineCapabilities(
        supportsGapless = true,
        supportsNativeEq = true,
        supportsPreamp = true,
        supportsVariablePitch = true,
        backendType = EngineBackendType.ANDROID_MEDIA3
    )

    private data class QueueSnapshot(
        val queue: List<Track>,
        val index: Int,
        val gapless: Boolean,
        val error: String?
    )

    private val queueFlow = combine(_queue, _queueIndex, _gaplessEnabled, _errorMessage) { q, idx, gapless, err ->
        QueueSnapshot(q, idx, gapless, err)
    }

    override val state: StateFlow<AudioEngineState> = combine(
        engine.currentTrackFlow,
        engine.isPlaying,
        engine.isBuffering,
        engine.currentPositionMs,
        engine.durationMs,
        queueFlow
    ) { values ->
        val track = values[0] as Track?
        val playing = values[1] as Boolean
        val buffering = values[2] as Boolean
        val pos = values[3] as Long
        val dur = values[4] as Long
        val qSnap = values[5] as QueueSnapshot
        AudioEngineState(
            currentTrack = track,
            queue = qSnap.queue,
            queueIndex = qSnap.index,
            isPlaying = playing,
            isBuffering = buffering,
            positionMs = pos,
            durationMs = dur,
            gaplessEnabled = qSnap.gapless,
            backendType = EngineBackendType.ANDROID_MEDIA3,
            errorMessage = qSnap.error
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = AudioEngineState(backendType = EngineBackendType.ANDROID_MEDIA3)
    )

    override suspend fun setQueue(tracks: List<Track>, startIndex: Int, playImmediately: Boolean) {
        withContext(Dispatchers.Main) {
            _errorMessage.value = null
            _queue.value = tracks
            if (tracks.isEmpty()) {
                _queueIndex.value = -1
                engine.pause()
                return@withContext
            }
            val clampedIdx = startIndex.coerceIn(0, tracks.lastIndex)
            _queueIndex.value = clampedIdx
            val target = tracks[clampedIdx]
            if (playImmediately) {
                engine.playTrack(target)
            } else {
                engine.prepareTrackPaused(target)
            }
        }
    }

    override suspend fun play() {
        withContext(Dispatchers.Main) {
            _errorMessage.value = null
            engine.resume()
        }
    }

    override suspend fun pause() {
        withContext(Dispatchers.Main) {
            engine.pause()
        }
    }

    override suspend fun seekTo(positionMs: Long) {
        withContext(Dispatchers.Main) {
            engine.seekTo(positionMs)
        }
    }

    override suspend fun skipNext() {
        withContext(Dispatchers.Main) {
            val q = _queue.value
            if (q.isEmpty()) return@withContext
            val nextIdx = (_queueIndex.value + 1).let { if (it > q.lastIndex) 0 else it }
            _queueIndex.value = nextIdx
            engine.playTrack(q[nextIdx])
        }
    }

    override suspend fun skipPrevious() {
        withContext(Dispatchers.Main) {
            val q = _queue.value
            if (q.isEmpty()) return@withContext
            val prevIdx = (_queueIndex.value - 1).let { if (it < 0) q.lastIndex else it }
            _queueIndex.value = prevIdx
            engine.playTrack(q[prevIdx])
        }
    }

    override suspend fun setGaplessEnabled(enabled: Boolean) {
        _gaplessEnabled.value = enabled
        withContext(Dispatchers.Main) {
            engine.crossfadeSeconds = if (enabled) 0 else 3
        }
    }

    override suspend fun setVolume(volume: Float) {
        withContext(Dispatchers.Main) {
            engine.setVolume(volume)
        }
    }

    override suspend fun setSpeedAndPitch(speed: Float, pitchSemitones: Float) {
        withContext(Dispatchers.Main) {
            engine.setSpeedAndPitch(speed, pitchSemitones)
        }
    }

    override suspend fun setEqualizerGains(gains10: List<Float>) {
        val normalized = EqualizerSpec.resampleTo10Bands(gains10)
        _equalizerBands.value = normalized
        withContext(Dispatchers.Main) {
            engine.applyEqualizerGains(normalized)
        }
    }

    override suspend fun setPreampDb(gainDb: Float) {
        val clamped = EqualizerSpec.clampPreamp(gainDb)
        _preampDb.value = clamped
        withContext(Dispatchers.Main) {
            engine.setPreampDb(clamped)
        }
    }

    override suspend fun setBassBoost(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        _bassBoostPercent.value = clamped
        withContext(Dispatchers.Main) {
            engine.setBassBoost(clamped)
        }
    }

    override suspend fun setClarityMode(enabled: Boolean) {
        withContext(Dispatchers.Main) {
            engine.setClarityMode(enabled)
        }
    }

    override fun release() {
        engine.release()
    }
}
