package com.example.data.audio

import com.example.data.prefs.DesktopPreferencesStore
import com.example.data.prefs.DesktopSettings
import com.example.data.runtime.DesktopNativeLocator
import com.example.data.runtime.VlcProbeResult
import com.example.domain.audio.AudioEngine
import com.example.domain.audio.AudioEngineCapabilities
import com.example.domain.audio.AudioEngineState
import com.example.domain.audio.EngineBackendType
import com.example.domain.audio.EqualizerSpec
import com.example.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Crash-proof desktop AudioEngine facade:
 * Uses DesktopVlcAudioEngine when libvlc loads cleanly, and falls back seamlessly
 * to JavaSoundFallbackAudioEngine when VLC natives are missing or fail to load.
 */
class ResilientDesktopAudioEngine(
    private val preferencesStore: DesktopPreferencesStore = DesktopPreferencesStore()
) : AudioEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var delegate: AudioEngine
    private var forwardJob: Job? = null

    private val _state = MutableStateFlow(AudioEngineState(backendType = EngineBackendType.DESKTOP_JAVASOUND_FALLBACK))
    override val state: StateFlow<AudioEngineState> = _state.asStateFlow()

    private val _equalizerBands = MutableStateFlow(EqualizerSpec.flatGains())
    override val equalizerBands: StateFlow<List<Float>> = _equalizerBands.asStateFlow()

    private val _preampDb = MutableStateFlow(0f)
    override val preampDb: StateFlow<Float> = _preampDb.asStateFlow()

    private val _bassBoostPercent = MutableStateFlow(20)
    override val bassBoostPercent: StateFlow<Int> = _bassBoostPercent.asStateFlow()

    private val _amplitudeSpectrum = MutableStateFlow(List(20) { 0.05f })
    override val amplitudeSpectrum: StateFlow<List<Float>> = _amplitudeSpectrum.asStateFlow()

    private var currentVolume = 0.85f
    private var currentGapless = true
    private var currentClarity = false
    private var currentSpeed = 1.0f
    private var currentPitch = 0f

    override val capabilities: AudioEngineCapabilities
        get() = delegate.capabilities

    val activeBackend: EngineBackendType
        get() = delegate.capabilities.backendType

    init {
        val prefs = runCatching { preferencesStore.load() }.getOrElse { DesktopSettings() }
        _equalizerBands.value = EqualizerSpec.resampleTo10Bands(prefs.equalizerGains10)
        _preampDb.value = EqualizerSpec.clampPreamp(prefs.preampDb)
        _bassBoostPercent.value = prefs.bassBoostPercent
        currentVolume = prefs.volume
        currentGapless = prefs.gaplessEnabled
        currentClarity = prefs.clarityMode

        val initialVlc = DesktopNativeLocator.probeVlc(customDir = prefs.customVlcDir)
        delegate = createDelegateForProbe(initialVlc)
        bindDelegate(delegate)
    }

    private fun createDelegateForProbe(probe: VlcProbeResult): AudioEngine {
        if (probe.available) {
            val vlcEngine = DesktopVlcAudioEngine(probe)
            if (vlcEngine.tryInitialize()) {
                return vlcEngine
            }
        }
        return JavaSoundFallbackAudioEngine()
    }

    private fun bindDelegate(target: AudioEngine) {
        forwardJob?.cancel()
        _state.value = target.state.value
        forwardJob = scope.launch {
            launch {
                target.state.collect { _state.value = it }
            }
            launch {
                target.amplitudeSpectrum.collect { _amplitudeSpectrum.value = it }
            }
        }
        scope.launch {
            target.setEqualizerGains(_equalizerBands.value)
            target.setPreampDb(_preampDb.value)
            target.setBassBoost(_bassBoostPercent.value)
            target.setClarityMode(currentClarity)
            target.setGaplessEnabled(currentGapless)
            target.setVolume(currentVolume)
            target.setSpeedAndPitch(currentSpeed, currentPitch)
        }
    }

    suspend fun switchForVlcProbe(probe: VlcProbeResult): EngineBackendType {
        if (probe.available && delegate is DesktopVlcAudioEngine) {
            return EngineBackendType.DESKTOP_VLC_WASAPI
        }
        if (!probe.available && delegate is JavaSoundFallbackAudioEngine) {
            return EngineBackendType.DESKTOP_JAVASOUND_FALLBACK
        }
        val prevState = delegate.state.value
        val next = createDelegateForProbe(probe)
        if (next::class == delegate::class) {
            if (next !== delegate) next.release()
            return delegate.capabilities.backendType
        }
        delegate.release()
        delegate = next
        bindDelegate(next)
        if (prevState.queue.isNotEmpty() && prevState.currentTrack != null) {
            next.setQueue(
                tracks = prevState.queue,
                startIndex = prevState.queueIndex.coerceAtLeast(0),
                playImmediately = prevState.isPlaying
            )
            if (prevState.positionMs > 0L) {
                next.seekTo(prevState.positionMs)
            }
        }
        return next.capabilities.backendType
    }

    override suspend fun setQueue(tracks: List<Track>, startIndex: Int, playImmediately: Boolean) {
        delegate.setQueue(tracks, startIndex, playImmediately)
    }

    override suspend fun play() = delegate.play()

    override suspend fun pause() = delegate.pause()

    override suspend fun seekTo(positionMs: Long) = delegate.seekTo(positionMs)

    override suspend fun skipNext() = delegate.skipNext()

    override suspend fun skipPrevious() = delegate.skipPrevious()

    override suspend fun setGaplessEnabled(enabled: Boolean) {
        currentGapless = enabled
        delegate.setGaplessEnabled(enabled)
    }

    override suspend fun setVolume(volume: Float) {
        currentVolume = volume.coerceIn(0f, 1f)
        delegate.setVolume(currentVolume)
    }

    override suspend fun setSpeedAndPitch(speed: Float, pitchSemitones: Float) {
        currentSpeed = speed
        currentPitch = pitchSemitones
        delegate.setSpeedAndPitch(speed, pitchSemitones)
    }

    override suspend fun setEqualizerGains(gains10: List<Float>) {
        val norm = EqualizerSpec.resampleTo10Bands(gains10)
        _equalizerBands.value = norm
        delegate.setEqualizerGains(norm)
    }

    override suspend fun setPreampDb(gainDb: Float) {
        val clamped = EqualizerSpec.clampPreamp(gainDb)
        _preampDb.value = clamped
        delegate.setPreampDb(clamped)
    }

    override suspend fun setBassBoost(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        _bassBoostPercent.value = clamped
        delegate.setBassBoost(clamped)
    }

    override suspend fun setClarityMode(enabled: Boolean) {
        currentClarity = enabled
        delegate.setClarityMode(enabled)
    }

    override fun release() {
        forwardJob?.cancel()
        delegate.release()
        scope.cancel()
    }
}
