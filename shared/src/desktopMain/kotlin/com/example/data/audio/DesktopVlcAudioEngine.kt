package com.example.data.audio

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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.media.MediaRef
import uk.co.caprica.vlcj.medialist.MediaListRef
import uk.co.caprica.vlcj.player.base.Equalizer
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.list.MediaListPlayer
import uk.co.caprica.vlcj.player.list.MediaListPlayerEventAdapter
import uk.co.caprica.vlcj.player.list.PlaybackMode
import java.io.File
import java.net.URI
import kotlin.math.sin

/**
 * Windows & Desktop high-resolution engine powered by libvlc + WASAPI (mmdevice).
 * Reuses a single persistent MediaPlayerFactory, MediaPlayer, and native 10-band Equalizer
 * bound to a MediaListPlayer so Gapless transitions avoid sink teardown clicks or EQ drops.
 */
class DesktopVlcAudioEngine(
    private val probeResult: VlcProbeResult
) : AudioEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val calmSpectrum = List(20) { 0.05f }

    private val _state = MutableStateFlow(
        AudioEngineState(backendType = EngineBackendType.DESKTOP_VLC_WASAPI)
    )
    override val state: StateFlow<AudioEngineState> = _state.asStateFlow()

    private val _equalizerBands = MutableStateFlow(EqualizerSpec.flatGains())
    override val equalizerBands: StateFlow<List<Float>> = _equalizerBands.asStateFlow()

    private val _preampDb = MutableStateFlow(0f)
    override val preampDb: StateFlow<Float> = _preampDb.asStateFlow()

    private val _bassBoostPercent = MutableStateFlow(20)
    override val bassBoostPercent: StateFlow<Int> = _bassBoostPercent.asStateFlow()

    private val _amplitudeSpectrum = MutableStateFlow(calmSpectrum)
    override val amplitudeSpectrum: StateFlow<List<Float>> = _amplitudeSpectrum.asStateFlow()

    override val capabilities: AudioEngineCapabilities = AudioEngineCapabilities(
        supportsGapless = true,
        supportsNativeEq = true,
        supportsPreamp = true,
        supportsVariablePitch = false,
        backendType = EngineBackendType.DESKTOP_VLC_WASAPI
    )

    private var factory: MediaPlayerFactory? = null
    private var mediaPlayer: MediaPlayer? = null
    private var mediaListPlayer: MediaListPlayer? = null
    private var activeMediaListRef: MediaListRef? = null
    private var persistentEqualizer: Equalizer? = null
    private var vlcBandFrequenciesHz: List<Float> = emptyList()

    private var queue: List<Track> = emptyList()
    private var currentIndex: Int = -1
    private var gaplessEnabled: Boolean = true
    private var clarityMode: Boolean = false
    private var volume: Float = 0.85f
    private var speed: Float = 1.0f

    private var spectrumJob: Job? = null

    fun tryInitialize(): Boolean {
        if (factory != null) return true
        return runCatching {
            DesktopNativeLocator.injectVlcSearchPath(probeResult.libraryDirectory)
            val args = mutableListOf(
                "--no-video",
                "--quiet",
                "--no-media-library",
                "--file-caching=300"
            )
            if (DesktopNativeLocator.isWindowsOs()) {
                args += "--aout=mmdevice"
                args += "--audio-resampler=soxr"
            }
            probeResult.pluginsDirectory?.takeIf { it.isNotBlank() }?.let { plugins ->
                args += "--plugin-path=$plugins"
            }

            val createdFactory = MediaPlayerFactory(*args.toTypedArray())
            val createdPlayer = createdFactory.mediaPlayers().newMediaPlayer()
            val createdListPlayer = createdFactory.mediaPlayers().newMediaListPlayer().apply {
                mediaPlayer().setMediaPlayer(createdPlayer)
                controls().setMode(PlaybackMode.DEFAULT)
            }
            val eq = createdFactory.equalizer().newEqualizer()
            vlcBandFrequenciesHz = createdFactory.equalizer().bands().toList()
            createdPlayer.audio().setEqualizer(eq)

            attachListeners(createdPlayer, createdListPlayer)

            factory = createdFactory
            mediaPlayer = createdPlayer
            mediaListPlayer = createdListPlayer
            persistentEqualizer = eq
            applyEqualizerCurve()
            applyVolume()
            true
        }.getOrElse {
            releaseInternal()
            false
        }
    }

    private fun attachListeners(player: MediaPlayer, listPlayer: MediaListPlayer) {
        player.events().addMediaPlayerEventListener(object : MediaPlayerEventAdapter() {
            override fun playing(mediaPlayer: MediaPlayer) {
                mediaPlayer.audio().setEqualizer(persistentEqualizer)
                _state.value = _state.value.copy(
                    isPlaying = true,
                    isBuffering = false,
                    errorMessage = null
                )
                startSpectrumTicker()
            }

            override fun paused(mediaPlayer: MediaPlayer) {
                _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
                stopSpectrumTicker()
            }

            override fun stopped(mediaPlayer: MediaPlayer) {
                _state.value = _state.value.copy(isPlaying = false, isBuffering = false)
                stopSpectrumTicker()
            }

            override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                _state.value = _state.value.copy(positionMs = newTime.coerceAtLeast(0L))
            }

            override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                if (newLength > 0L) {
                    _state.value = _state.value.copy(durationMs = newLength)
                }
            }

            override fun buffering(mediaPlayer: MediaPlayer, newCache: Float) {
                val track = _state.value.currentTrack
                val isNet = track?.uri?.let { it.startsWith("http://") || it.startsWith("https://") } == true
                if (isNet) {
                    _state.value = _state.value.copy(isBuffering = newCache < 99f)
                }
            }

            override fun finished(mediaPlayer: MediaPlayer) {
                if (!gaplessEnabled) {
                    if (currentIndex + 1 in queue.indices) {
                        currentIndex += 1
                        val nextTrack = queue[currentIndex]
                        _state.value = _state.value.copy(
                            currentTrack = nextTrack,
                            queueIndex = currentIndex,
                            positionMs = 0L,
                            durationMs = nextTrack.durationMs
                        )
                        mediaPlayer.media().play(toMrl(nextTrack.uri))
                    } else {
                        _state.value = _state.value.copy(isPlaying = false)
                        stopSpectrumTicker()
                    }
                }
            }

            override fun error(mediaPlayer: MediaPlayer) {
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "VLC playback error"
                )
                stopSpectrumTicker()
            }
        })

        listPlayer.events().addMediaListPlayerEventListener(object : MediaListPlayerEventAdapter() {
            override fun nextItem(mediaListPlayer: MediaListPlayer, item: MediaRef) {
                if (!gaplessEnabled) return
                val nextMrl = runCatching {
                    val m = item.newMedia()
                    val mrl = m.info().mrl()
                    m.release()
                    mrl
                }.getOrNull()
                val resolvedIdx = if (nextMrl != null) {
                    queue.indexOfFirst { toMrl(it.uri) == nextMrl || it.uri == nextMrl }
                        .takeIf { it >= 0 }
                } else null

                val targetIdx = resolvedIdx ?: (currentIndex + 1)
                if (targetIdx in queue.indices) {
                    currentIndex = targetIdx
                    val t = queue[targetIdx]
                    _state.value = _state.value.copy(
                        currentTrack = t,
                        queueIndex = targetIdx,
                        positionMs = 0L,
                        durationMs = t.durationMs
                    )
                }
                mediaPlayer?.audio()?.setEqualizer(persistentEqualizer)
            }

            override fun mediaListPlayerFinished(mediaListPlayer: MediaListPlayer) {
                _state.value = _state.value.copy(isPlaying = false)
                stopSpectrumTicker()
            }
        })
    }

    override suspend fun setQueue(tracks: List<Track>, startIndex: Int, playImmediately: Boolean) {
        queue = tracks
        if (tracks.isEmpty()) {
            currentIndex = -1
            runCatching {
                mediaListPlayer?.controls()?.stop()
                mediaPlayer?.controls()?.stop()
            }
            _state.value = AudioEngineState(
                gaplessEnabled = gaplessEnabled,
                backendType = EngineBackendType.DESKTOP_VLC_WASAPI
            )
            stopSpectrumTicker()
            return
        }

        currentIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val current = tracks[currentIndex]
        _state.value = AudioEngineState(
            currentTrack = current,
            queue = tracks,
            queueIndex = currentIndex,
            isPlaying = playImmediately,
            positionMs = 0L,
            durationMs = current.durationMs,
            gaplessEnabled = gaplessEnabled,
            backendType = EngineBackendType.DESKTOP_VLC_WASAPI
        )

        val f = factory ?: return reportPlaybackFailure("start playback", IllegalStateException("VLC engine is not initialized"))
        val mp = mediaPlayer ?: return reportPlaybackFailure("start playback", IllegalStateException("VLC media player is unavailable"))
        val mlp = mediaListPlayer ?: return reportPlaybackFailure("start playback", IllegalStateException("VLC playlist player is unavailable"))

        val result = runCatching {
            if (gaplessEnabled) {
                activeMediaListRef?.release()
                val listRef = f.media().newMediaListRef()
                val mediaList = listRef.newMediaList()
                tracks.forEach { t ->
                    mediaList.media().add(toMrl(t.uri))
                }
                mediaList.release()
                activeMediaListRef = listRef
                mlp.list().setMediaList(listRef)
                if (playImmediately) {
                    mlp.controls().play(currentIndex)
                } else {
                    mp.media().startPaused(toMrl(current.uri))
                }
            } else {
                val mrl = toMrl(current.uri)
                if (playImmediately) {
                    mp.media().play(mrl)
                } else {
                    mp.media().startPaused(mrl)
                }
            }
            mp.audio().setEqualizer(persistentEqualizer)
            applyEqualizerCurve()
            applyVolume()
            mp.controls().setRate(speed)
        }
        result.onFailure { reportPlaybackFailure("open ${current.title}", it) }
    }

    override suspend fun play() {
        val result = runCatching {
            if (gaplessEnabled && activeMediaListRef != null) {
                mediaListPlayer?.controls()?.setPause(false)
                if (mediaPlayer?.status()?.isPlaying != true && currentIndex in queue.indices) {
                    mediaListPlayer?.controls()?.play(currentIndex)
                }
            } else {
                mediaPlayer?.controls()?.play()
            }
        }
        result.onSuccess {
            _state.value = _state.value.copy(isPlaying = true, errorMessage = null)
            startSpectrumTicker()
        }.onFailure {
            reportPlaybackFailure("resume playback", it)
        }
    }

    private fun reportPlaybackFailure(action: String, cause: Throwable) {
        val detail = cause.message?.takeIf { it.isNotBlank() }
            ?: cause::class.simpleName
            ?: "Unknown VLC error"
        _state.value = _state.value.copy(
            isPlaying = false,
            isBuffering = false,
            errorMessage = "Could not $action: $detail"
        )
        stopSpectrumTicker()
    }

    override suspend fun pause() {
        runCatching {
            mediaPlayer?.controls()?.setPause(true)
            _state.value = _state.value.copy(isPlaying = false)
            stopSpectrumTicker()
        }
    }

    override suspend fun seekTo(positionMs: Long) {
        val safe = positionMs.coerceAtLeast(0L)
        runCatching { mediaPlayer?.controls()?.setTime(safe) }
        _state.value = _state.value.copy(positionMs = safe)
    }

    override suspend fun skipNext() {
        if (queue.isEmpty()) return
        currentIndex = (currentIndex + 1).let { if (it > queue.lastIndex) 0 else it }
        val next = queue[currentIndex]
        _state.value = _state.value.copy(
            currentTrack = next,
            queueIndex = currentIndex,
            positionMs = 0L,
            durationMs = next.durationMs
        )
        runCatching {
            if (gaplessEnabled && activeMediaListRef != null) {
                mediaListPlayer?.controls()?.play(currentIndex)
            } else {
                mediaPlayer?.media()?.play(toMrl(next.uri))
            }
        }
    }

    override suspend fun skipPrevious() {
        if (queue.isEmpty()) return
        currentIndex = (currentIndex - 1).let { if (it < 0) queue.lastIndex else it }
        val prev = queue[currentIndex]
        _state.value = _state.value.copy(
            currentTrack = prev,
            queueIndex = currentIndex,
            positionMs = 0L,
            durationMs = prev.durationMs
        )
        runCatching {
            if (gaplessEnabled && activeMediaListRef != null) {
                mediaListPlayer?.controls()?.play(currentIndex)
            } else {
                mediaPlayer?.media()?.play(toMrl(prev.uri))
            }
        }
    }

    override suspend fun setGaplessEnabled(enabled: Boolean) {
        gaplessEnabled = enabled
        _state.value = _state.value.copy(gaplessEnabled = enabled)
    }

    override suspend fun setVolume(volume: Float) {
        this.volume = volume.coerceIn(0f, 1f)
        applyVolume()
    }

    override suspend fun setSpeedAndPitch(speed: Float, pitchSemitones: Float) {
        this.speed = speed.coerceIn(0.25f, 3.0f)
        runCatching { mediaPlayer?.controls()?.setRate(this.speed) }
    }

    override suspend fun setEqualizerGains(gains10: List<Float>) {
        _equalizerBands.value = EqualizerSpec.resampleTo10Bands(gains10)
        applyEqualizerCurve()
    }

    override suspend fun setPreampDb(gainDb: Float) {
        _preampDb.value = EqualizerSpec.clampPreamp(gainDb)
        applyEqualizerCurve()
    }

    override suspend fun setBassBoost(percent: Int) {
        _bassBoostPercent.value = percent.coerceIn(0, 100)
        applyEqualizerCurve()
    }

    override suspend fun setClarityMode(enabled: Boolean) {
        clarityMode = enabled
        applyEqualizerCurve()
    }

    private fun applyVolume() {
        runCatching {
            mediaPlayer?.audio()?.setVolume((volume * 100f).toInt().coerceIn(0, 100))
        }
    }

    private fun applyEqualizerCurve() {
        val eq = persistentEqualizer ?: return
        val gains = _equalizerBands.value
        val preamp = if (clarityMode) _preampDb.value.coerceAtMost(0f) else _preampDb.value
        runCatching {
            eq.setPreamp(preamp)
            val count = eq.bandCount()
            for (b in 0 until count) {
                val vlcFreq = vlcBandFrequenciesHz.getOrElse(b) {
                    EqualizerSpec.BAND_FREQUENCIES_HZ.getOrElse(b) { 1000 }.toFloat()
                }
                val interp = interpolateToIso10(vlcFreq, gains)
                val bassExtra = if (!clarityMode) {
                    val bassFactor = _bassBoostPercent.value / 100f
                    when {
                        vlcFreq <= 80f -> 3.0f * bassFactor
                        vlcFreq <= 160f -> 2.0f * bassFactor
                        else -> 0f
                    }
                } else 0f
                val finalDb = if (clarityMode) {
                    interp.coerceIn(EqualizerSpec.MIN_GAIN_DB, 0f)
                } else {
                    EqualizerSpec.clampGain(interp + bassExtra)
                }
                eq.setAmp(b, finalDb)
            }
            mediaPlayer?.audio()?.setEqualizer(eq)
        }
    }

    private fun interpolateToIso10(targetHz: Float, gains10: List<Float>): Float {
        val iso = EqualizerSpec.BAND_FREQUENCIES_HZ
        if (targetHz <= iso.first()) return gains10.firstOrNull() ?: 0f
        if (targetHz >= iso.last()) return gains10.lastOrNull() ?: 0f
        for (i in 0 until iso.lastIndex) {
            val f1 = iso[i].toFloat()
            val f2 = iso[i + 1].toFloat()
            if (targetHz in f1..f2) {
                val g1 = gains10.getOrElse(i) { 0f }
                val g2 = gains10.getOrElse(i + 1) { 0f }
                val ratio = (targetHz - f1) / (f2 - f1).coerceAtLeast(1f)
                return g1 + (g2 - g1) * ratio
            }
        }
        return 0f
    }

    private fun toMrl(uriOrPath: String): String {
        return when {
            uriOrPath.startsWith("http://", ignoreCase = true) ||
                uriOrPath.startsWith("https://", ignoreCase = true) ||
                uriOrPath.startsWith("file://", ignoreCase = true) -> uriOrPath
            else -> runCatching { File(uriOrPath).toURI().toString() }.getOrElse {
                runCatching { URI(uriOrPath).toString() }.getOrDefault(uriOrPath)
            }
        }
    }

    private fun startSpectrumTicker() {
        if (spectrumJob?.isActive == true) return
        spectrumJob = scope.launch {
            var phase = 0f
            while (isActive && _state.value.isPlaying) {
                phase += 0.16f
                val gains = _equalizerBands.value
                val bars = List(20) { i ->
                    val eqGain = (gains.getOrElse(i / 2) { 0f } + 15f) / 30f
                    val wave = (sin(phase + i * 0.42f) * 0.35f + 0.5f)
                    ((eqGain * 0.45f + wave * 0.45f) * volume).coerceIn(0.05f, 1.0f)
                }
                _amplitudeSpectrum.value = bars
                delay(50L)
            }
        }
    }

    private fun stopSpectrumTicker() {
        spectrumJob?.cancel()
        spectrumJob = null
        _amplitudeSpectrum.value = calmSpectrum
    }

    private fun releaseInternal() {
        stopSpectrumTicker()
        runCatching { activeMediaListRef?.release() }
        runCatching { mediaListPlayer?.release() }
        runCatching { mediaPlayer?.release() }
        runCatching { factory?.release() }
        activeMediaListRef = null
        mediaListPlayer = null
        mediaPlayer = null
        persistentEqualizer = null
        factory = null
    }

    override fun release() {
        releaseInternal()
        scope.cancel()
    }
}
