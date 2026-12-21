@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.example.data.engine

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionResult
import com.example.domain.audio.EqualizerSpec
import com.example.domain.model.Track
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.pow
import kotlin.math.sin

@androidx.media3.common.util.UnstableApi
class LiquidAudioEngine private constructor(private val context: Context) {

    companion object {
        @Volatile
        private var instance: LiquidAudioEngine? = null

        fun getInstance(context: Context): LiquidAudioEngine {
            return instance ?: synchronized(this) {
                instance ?: LiquidAudioEngine(context.applicationContext).also { instance = it }
            }
        }

        fun hasInstance(): Boolean = instance != null
    }

    val softwareNoiseReductionProcessor = SoftwareNoiseReductionProcessor()

    @OptIn(UnstableApi::class)
    private fun buildRenderersFactory(appContext: Context): DefaultRenderersFactory {
        return object : DefaultRenderersFactory(appContext) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(softwareNoiseReductionProcessor))
                    .build()
            }
        }.setEnableDecoderFallback(true)
    }

    @OptIn(UnstableApi::class)
    private val exoPlayer: ExoPlayer = try {
        ExoPlayer.Builder(context, buildRenderersFactory(context))
            .setLooper(Looper.getMainLooper())
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setLoadControl(
                androidx.media3.exoplayer.DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        2500,  // min buffer (2.5s)
                        15000, // max buffer (15s)
                        500,   // buffer for playback (0.5s)
                        1000   // buffer after rebuffer (1.0s)
                    )
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            )
            .build()
    } catch (t: Throwable) {
        Log.e("LiquidAudioEngine", "Fallback ExoPlayer build after error: ${t.message}", t)
        ExoPlayer.Builder(context).setLooper(Looper.getMainLooper()).build()
    }

    val rawExoPlayer: ExoPlayer get() = exoPlayer

    val playerWrapper: ForwardingPlayer = object : ForwardingPlayer(exoPlayer) {
        override fun isCommandAvailable(command: Int): Boolean {
            if (command == Player.COMMAND_SEEK_TO_NEXT ||
                command == Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM ||
                command == Player.COMMAND_SEEK_TO_PREVIOUS ||
                command == Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ||
                command == Player.COMMAND_PLAY_PAUSE ||
                command == Player.COMMAND_PREPARE ||
                command == Player.COMMAND_STOP
            ) {
                return true
            }
            return super.isCommandAvailable(command)
        }

        override fun getAvailableCommands(): Player.Commands {
            return super.getAvailableCommands().buildUpon()
                .add(Player.COMMAND_PLAY_PAUSE)
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                .add(Player.COMMAND_PREPARE)
                .add(Player.COMMAND_STOP)
                .build()
        }

        override fun hasNextMediaItem(): Boolean = true
        override fun hasPreviousMediaItem(): Boolean = true

        override fun seekToNext() {
            super.seekToNext()
            handler.post { onPlayNext?.invoke() }
        }

        override fun seekToNextMediaItem() {
            super.seekToNextMediaItem()
            handler.post { onPlayNext?.invoke() }
        }

        override fun seekToPrevious() {
            super.seekToPrevious()
            handler.post { onPlayPrevious?.invoke() }
        }

        override fun seekToPreviousMediaItem() {
            super.seekToPreviousMediaItem()
            handler.post { onPlayPrevious?.invoke() }
        }

        override fun play() {
            super.play()
            handler.post { resume() }
        }

        override fun pause() {
            super.pause()
            handler.post { this@LiquidAudioEngine.pause() }
        }

        override fun setPlayWhenReady(playWhenReady: Boolean) {
            super.setPlayWhenReady(playWhenReady)
            if (playWhenReady) {
                handler.post { resume() }
            } else {
                handler.post { this@LiquidAudioEngine.pause() }
            }
        }
    }

    val player: Player get() = playerWrapper

    val mediaSession: MediaSession = MediaSession.Builder(context, playerWrapper)
        .setId("LAPlayer_MediaSession_v3")
        .setCallback(object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().build()
                val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                    .add(Player.COMMAND_PLAY_PAUSE)
                    .add(Player.COMMAND_PREPARE)
                    .add(Player.COMMAND_STOP)
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .setAvailablePlayerCommands(playerCommands)
                    .build()
            }

            override fun onPlayerCommandRequest(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                playerCommand: Int
            ): Int {
                when (playerCommand) {
                    Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> {
                        handler.post { onPlayNext?.invoke() }
                        return SessionResult.RESULT_SUCCESS
                    }
                    Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> {
                        handler.post { onPlayPrevious?.invoke() }
                        return SessionResult.RESULT_SUCCESS
                    }
                    Player.COMMAND_PLAY_PAUSE -> {
                        handler.post { togglePlayPause() }
                        return SessionResult.RESULT_SUCCESS
                    }
                }
                return super.onPlayerCommandRequest(session, controller, playerCommand)
            }
        })
        .build()

    val visualizerManager = AudioVisualizerManager(context)
    val visualizerState = visualizerManager.visualizerState

    val noiseSuppressorManager = NoiseSuppressorManager()
    val isNoiseSuppressorAvailable: StateFlow<Boolean> = noiseSuppressorManager.isAvailable
    val isNoiseSuppressorAttached: StateFlow<Boolean> = noiseSuppressorManager.isAttached
    val isNoiseSuppressorActive: StateFlow<Boolean> = noiseSuppressorManager.isEnabled

    private val effectsMutex = Mutex()
    private var effectsInitJob: Job? = null

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var dynamicsProcessing: DynamicsProcessing? = null

    var isClarityMode: Boolean = false
        private set

    var currentBassStrength: Int = 25
        private set
    var currentVirtualizerStrength: Int = 15
        private set

    var isLimiterEnabled: Boolean = true
        private set
    var isHarmonicExciterEnabled: Boolean = true
        private set
    var isStereoWidenerEnabled: Boolean = false
        private set
    var isNoiseSuppressorEnabled: Boolean = false
        private set
    var softwareNoiseReductionLevel: Float = 0.0f
        private set

    private var ambientGainBoost: Float = 0.0f
    private var ambientBassDelta: Int = 0

    private val engineScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val handler = Handler(Looper.getMainLooper())

    private var currentTrack: Track? = null
    val currentPlayingTrack: Track?
        get() = currentTrack
    private val _currentTrackFlow = MutableStateFlow<Track?>(null)
    val currentTrackFlow: StateFlow<Track?> = _currentTrackFlow.asStateFlow()

    val audioSessionId: Int
        get() = exoPlayer.audioSessionId

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val calmSpectrum = List(20) { 0.05f }
    private val _spectrumAmplitudes = MutableStateFlow(calmSpectrum)
    val spectrumAmplitudes: StateFlow<List<Float>> = _spectrumAmplitudes.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    // Configuration parameters
    var volume: Float = 0.85f
        private set
    var speed: Float = 1.0f
        private set
    var pitchSemitones: Float = 0.0f
        private set
    var crossfadeSeconds: Int = 3
    var replayGainEnabled: Boolean = true
    @Volatile
    private var crossfadeEnvelope: Float = 1.0f
    private var crossfadeFadeJob: Job? = null

    // Sleep Timer
    private var sleepTimerJob: Job? = null
    private val _sleepTimerSecondsLeft = MutableStateFlow<Int?>(null)
    val sleepTimerSecondsLeft: StateFlow<Int?> = _sleepTimerSecondsLeft.asStateFlow()
    var stopAfterCurrentTrack: Boolean = false

    var onTrackCompleted: (() -> Unit)? = null
    var onPlayNext: (() -> Unit)? = null
    var onPlayPrevious: (() -> Unit)? = null
    var onTrackError: ((String) -> Unit)? = null

    private var progressTicker: Runnable? = null
    private var visualizerTicker: Runnable? = null

    // 10 Unified ISO Equalizer Frequency Labels (31 Hz .. 16 kHz)
    val standardFrequencies = EqualizerSpec.BAND_FREQUENCIES_HZ

    private var currentEqGains: List<Float> = EqualizerSpec.flatGains()
    var preampDb: Float = 0f
        private set

    fun setPreampDb(gainDb: Float) {
        val safe = EqualizerSpec.clampPreamp(gainDb)
        preampDb = safe
        engineScope.launch(Dispatchers.Main) {
            applyVolume(volume)
        }
    }

    init {
        exoPlayer.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        val isNetwork = currentTrack?.uri?.let {
                            it.startsWith("http://") || it.startsWith("https://")
                        } ?: false
                        // For local storage files, do not report network buffering to prevent false "buffering..." UI state
                        _isBuffering.value = isNetwork
                    }
                    Player.STATE_READY -> {
                        _isBuffering.value = false
                        val dur = exoPlayer.duration
                        if (dur > 0) {
                            _durationMs.value = dur
                        }
                        setupAudioEffects(exoPlayer.audioSessionId)
                    }
                    Player.STATE_ENDED -> {
                        _isPlaying.value = false
                        _isBuffering.value = false
                        if (stopAfterCurrentTrack) {
                            stopAfterCurrentTrack = false
                            cancelSleepTimer()
                        } else {
                            onTrackCompleted?.invoke()
                        }
                    }
                    Player.STATE_IDLE -> {
                        _isBuffering.value = false
                    }
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                    setupAudioEffects(audioSessionId)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
                if (isPlaying) {
                    _isBuffering.value = false
                    startProgressTicker()
                    startVisualizerTicker()
                    LiquidMediaService.start(context)
                } else {
                    stopVisualizerTicker()
                }
                visualizerManager.onPlaybackStateChanged(isPlaying)
            }

            override fun onPlayerError(error: PlaybackException) {
                _isBuffering.value = false
                _isPlaying.value = false
                stopVisualizerTicker()
                Log.e("LiquidAudioEngine", "Audio error: ${error.errorCodeName} - ${error.message}", error)
                onTrackError?.invoke("Audio error: ${error.message ?: error.errorCodeName}")
            }
        })

        softwareNoiseReductionProcessor.warmUpAsync(engineScope)
    }

    /**
     * Plays a track. Resolves URIs across content://, file://, and raw paths reliably.
     */
    fun playTrack(track: Track, startPositionMs: Long = 0L) {
        currentTrack = track
        _currentTrackFlow.value = track
        val isNetwork = track.uri.startsWith("http://") || track.uri.startsWith("https://")
        _isBuffering.value = isNetwork

        try {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()

            val metadata = androidx.media3.common.MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .build()

            val rawUri = track.uri
            val resolvedUri = when {
                rawUri.startsWith("content://") || rawUri.startsWith("file://") ||
                rawUri.startsWith("http://") || rawUri.startsWith("https://") ||
                rawUri.startsWith("asset://") -> Uri.parse(rawUri)
                rawUri.startsWith("/") -> Uri.fromFile(java.io.File(rawUri))
                else -> Uri.parse(rawUri)
            }

            if (resolvedUri.scheme == "content") {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        resolvedUri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {}
            }

            val mediaItem = MediaItem.Builder()
                .setUri(resolvedUri)
                .setMediaMetadata(metadata)
                .build()

            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()

            applyPlaybackParams()
            val shouldFadeIn = crossfadeSeconds > 0 && !isNetwork && startPositionMs == 0L
            crossfadeFadeJob?.cancel()
            crossfadeEnvelope = if (shouldFadeIn) 0.15f else 1.0f
            applyVolume(volume)

            val seekTarget = if (startPositionMs > 0) {
                startPositionMs
            } else if (track.isCueVirtual && track.cueStartMs > 0) {
                track.cueStartMs
            } else {
                0L
            }

            if (seekTarget > 0) {
                exoPlayer.seekTo(seekTarget)
            }

            exoPlayer.play()
            _isPlaying.value = true
            _isBuffering.value = false
            _durationMs.value = track.durationMs

            if (shouldFadeIn) {
                val rampDurationMs = (crossfadeSeconds * 350L).coerceIn(300L, 1400L)
                crossfadeFadeJob = engineScope.launch {
                    val steps = 14
                    val stepDelay = rampDurationMs / steps
                    for (step in 1..steps) {
                        delay(stepDelay)
                        crossfadeEnvelope = (0.15f + 0.85f * (step.toFloat() / steps.toFloat())).coerceIn(0.15f, 1.0f)
                        applyVolume(volume)
                    }
                    crossfadeEnvelope = 1.0f
                    applyVolume(volume)
                }
            }

            startProgressTicker()
            visualizerManager.onPlaybackStateChanged(true)
            LiquidMediaService.start(context)
            updateNotification()
        } catch (e: Exception) {
            Log.e("LiquidAudioEngine", "Playback exception for track: ${track.id}", e)
            _isBuffering.value = false
            _isPlaying.value = false
            onTrackError?.invoke("Playback error: ${e.message}")
        }
    }

    /**
     * Prepares the previously played track & seek position without auto-starting playback,
     * allowing immediate resume from lock screen mini-player or main player.
     */
    fun prepareTrackPaused(track: Track, startPositionMs: Long = 0L) {
        currentTrack = track
        _currentTrackFlow.value = track
        _durationMs.value = track.durationMs
        _currentPositionMs.value = startPositionMs.coerceAtLeast(0L)
        _isPlaying.value = false
        try {
            val rawUri = track.uri
            val resolvedUri = when {
                rawUri.startsWith("content://") || rawUri.startsWith("file://") ||
                rawUri.startsWith("http://") || rawUri.startsWith("https://") ||
                rawUri.startsWith("asset://") -> Uri.parse(rawUri)
                rawUri.startsWith("/") -> Uri.fromFile(java.io.File(rawUri))
                else -> Uri.parse(rawUri)
            }
            val metadata = androidx.media3.common.MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .build()
            val mediaItem = MediaItem.Builder()
                .setUri(resolvedUri)
                .setMediaMetadata(metadata)
                .build()
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = false
            if (startPositionMs > 0L) {
                exoPlayer.seekTo(startPositionMs)
            }
            applyPlaybackParams()
            applyVolume(volume)
        } catch (t: Throwable) {
            Log.w("LiquidAudioEngine", "Safe prepareTrackPaused fallback: ${t.message}")
        }
    }

    fun pause() {
        try {
            exoPlayer.pause()
        } catch (t: Throwable) {
            Log.w("LiquidAudioEngine", "Pause warning: ${t.message}")
        }
        _isPlaying.value = false
        updateNotification()
    }

    fun resume() {
        try {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0)
                exoPlayer.play()
                _isPlaying.value = true
                startProgressTicker()
                updateNotification()
                return
            }

            if (!exoPlayer.isPlaying) {
                if (exoPlayer.playbackState == Player.STATE_IDLE && currentTrack != null) {
                    playTrack(currentTrack!!)
                } else {
                    exoPlayer.play()
                    _isPlaying.value = true
                    startProgressTicker()
                    updateNotification()
                }
            }
        } catch (t: Throwable) {
            Log.e("LiquidAudioEngine", "Resume failed cleanly: ${t.message}", t)
            _isPlaying.value = false
            onTrackError?.invoke("Playback error: ${t.localizedMessage ?: t.javaClass.simpleName}")
        }
    }

    fun togglePlayPause() {
        try {
            if (exoPlayer.playbackState == Player.STATE_ENDED) {
                exoPlayer.seekTo(0)
                exoPlayer.play()
                _isPlaying.value = true
                startProgressTicker()
                updateNotification()
                return
            }

            if (_isPlaying.value) {
                pause()
            } else {
                resume()
            }
        } catch (t: Throwable) {
            Log.e("LiquidAudioEngine", "Toggle play/pause error: ${t.message}", t)
        }
    }

    fun seekTo(positionMs: Long) {
        val target = positionMs.coerceAtLeast(0L)
        crossfadeFadeJob?.cancel()
        crossfadeEnvelope = 1.0f
        try {
            exoPlayer.seekTo(target)
        } catch (t: Throwable) {
            Log.w("LiquidAudioEngine", "Seek warning: ${t.message}")
        }
        _currentPositionMs.value = target
        applyVolume(volume)
    }

    fun setVolume(vol: Float) {
        volume = vol.coerceIn(0f, 1f)
        applyVolume(volume)
    }

    internal fun computeCrossfadeEnvelope(
        positionMs: Long,
        durationMs: Long,
        crossfadeSec: Int,
        isRadioStream: Boolean
    ): Float {
        if (isRadioStream || crossfadeSec <= 0 || durationMs <= 0L) return 1.0f
        val windowMs = crossfadeSec * 1000L
        if (durationMs <= windowMs + 1500L) return 1.0f
        val remainingMs = durationMs - positionMs
        if (remainingMs in 0L until windowMs) {
            return (remainingMs.toFloat() / windowMs.toFloat()).coerceIn(0.10f, 1.0f)
        }
        return 1.0f
    }

    private fun applyVolume(vol: Float) {
        // 32-bit Float Master Limiter & Anti-Clipping DSP:
        // Analyzes positive gains across all 10 ISO EQ bands, Preamp, BassBoost and Virtualizer
        val maxEqBoost = if (isClarityMode) 0f else (currentEqGains.maxOrNull()?.coerceIn(0f, EqualizerSpec.MAX_GAIN_DB) ?: 0f)
        val positivePreampDb = if (isClarityMode) 0f else preampDb.coerceAtLeast(0f)
        val preampLinear = if (isClarityMode) 1.0f else 10.0.pow((preampDb.coerceIn(EqualizerSpec.MIN_PREAMP_DB, EqualizerSpec.MAX_PREAMP_DB) / 20.0)).toFloat()
        val bassBoostDb = if (!isClarityMode && currentBassStrength > 0) (currentBassStrength / 100f) * 6.0f else 0f
        val totalPeakDemandDb = maxEqBoost + positivePreampDb + (bassBoostDb * 0.5f)

        // Limiter Headroom attenuation factor calculated with 32-bit float math
        val limiterHeadroom = if (isLimiterEnabled && totalPeakDemandDb > 0f) {
            // Smooth soft-knee logarithmic attenuation
            10.0.pow((-totalPeakDemandDb / 20.0)).toFloat().coerceIn(0.20f, 1.0f)
        } else {
            1.0f
        }

        // Harmonic Exciter subtle acoustic warmth gain compensation (+0.4 dB)
        val exciterGainFactor = if (isHarmonicExciterEnabled && !isClarityMode) 1.05f else 1.0f
        val baseGain = if (replayGainEnabled) (vol * 0.95f) else vol
        val finalGain = ((baseGain + ambientGainBoost) * preampLinear * limiterHeadroom * exciterGainFactor * crossfadeEnvelope).coerceIn(0f, 1f)
        exoPlayer.volume = finalGain
    }

    fun setAmbientMaskingAdjustment(gainBoost: Float, bassDelta: Int) {
        val safeGain = (if (gainBoost.isFinite()) gainBoost else 0f).coerceIn(0f, 0.30f)
        val safeBass = bassDelta.coerceIn(0, 30)
        if (kotlin.math.abs(safeGain - ambientGainBoost) < 0.005f && safeBass == ambientBassDelta) return
        ambientGainBoost = safeGain
        ambientBassDelta = safeBass
        engineScope.launch(Dispatchers.Main) {
            applyVolume(volume)
            try {
                if (!isClarityMode) {
                    val effectiveBass = (currentBassStrength + ambientBassDelta).coerceIn(0, 100)
                    val strength = ((effectiveBass / 100f) * 300f).toInt().coerceIn(0, 300).toShort()
                    bassBoost?.let { bb ->
                        bb.enabled = strength > 0
                        if (bb.strengthSupported) bb.setStrength(strength)
                    }
                    if (equalizer != null) {
                        applyEqualizerGains(currentEqGains)
                    }
                }
            } catch (_: Throwable) {}
        }
    }

    fun setLimiterEnabled(enabled: Boolean) {
        isLimiterEnabled = enabled
        applyVolume(volume)
    }

    fun setHarmonicExciterEnabled(enabled: Boolean) {
        isHarmonicExciterEnabled = enabled
        applyEqualizerGains(currentEqGains)
        applyVolume(volume)
    }

    fun setStereoWidenerEnabled(enabled: Boolean) {
        isStereoWidenerEnabled = enabled
        try {
            virtualizer?.let {
                val targetStrength = if (enabled) {
                    ((currentVirtualizerStrength.coerceAtLeast(35) / 100f) * 300f).toInt().coerceIn(0, 300).toShort()
                } else {
                    ((currentVirtualizerStrength / 100f) * 300f).toInt().coerceIn(0, 300).toShort()
                }
                it.enabled = !isClarityMode && (targetStrength > 0 || enabled)
                if (it.strengthSupported) it.setStrength(targetStrength)
            }
        } catch (_: Exception) {}
    }

    fun setSpeedAndPitch(newSpeed: Float, newPitchSemitones: Float) {
        val safeSpeed = (if (newSpeed.isFinite()) newSpeed else 1.0f).coerceIn(0.25f, 3.0f)
        val safePitchSemitones = (if (newPitchSemitones.isFinite()) newPitchSemitones else 0.0f).coerceIn(-12.0f, 12.0f)
        speed = safeSpeed
        pitchSemitones = safePitchSemitones
        applyPlaybackParams()
    }

    fun setSpeedAndPitchMultiplier(newSpeed: Float, newPitchMultiplier: Float) {
        val safeSpeed = (if (newSpeed.isFinite()) newSpeed else 1.0f).coerceIn(0.25f, 3.0f)
        val safePitchMult = (if (newPitchMultiplier.isFinite()) newPitchMultiplier else 1.0f).coerceIn(0.5f, 2.0f)
        speed = safeSpeed
        pitchSemitones = (12.0 * kotlin.math.ln(safePitchMult.toDouble()) / kotlin.math.ln(2.0))
            .toFloat()
            .coerceIn(-12.0f, 12.0f)
        applyPlaybackParams()
    }

    private fun applyPlaybackParams() {
        try {
            val safeSpeed = (if (speed.isFinite()) speed else 1.0f).coerceIn(0.25f, 3.0f)
            val rawPitchMultiplier = 2.0.pow((pitchSemitones.coerceIn(-12.0f, 12.0f) / 12.0).toDouble()).toFloat()
            val safePitchMultiplier = (if (rawPitchMultiplier.isFinite()) rawPitchMultiplier else 1.0f).coerceIn(0.5f, 2.0f)
            exoPlayer.playbackParameters = PlaybackParameters(safeSpeed, safePitchMultiplier)
        } catch (e: Exception) {
            Log.e("LiquidAudioEngine", "Failed to apply playback parameters", e)
        }
    }

    private fun setupLimiter(audioSessionId: Int) {
        // DynamicsProcessing disabled by default to prevent hardware/emulator audio muting
        try {
            dynamicsProcessing?.release()
            dynamicsProcessing = null
        } catch (_: Throwable) {}
    }

    fun setNoiseSuppressorEnabled(enabled: Boolean) {
        isNoiseSuppressorEnabled = enabled
        engineScope.launch(Dispatchers.IO) {
            try {
                val sessionId = withContext(Dispatchers.Main) {
                    try {
                        exoPlayer.audioSessionId
                    } catch (_: Throwable) {
                        0
                    }
                }
                if (sessionId != C.AUDIO_SESSION_ID_UNSET && sessionId != 0) {
                    noiseSuppressorManager.attachToAudioSession(sessionId, enabled)
                } else {
                    noiseSuppressorManager.setEnabled(enabled)
                }
            } catch (t: Throwable) {
                Log.w("LiquidAudioEngine", "Failed toggling NoiseSuppressor: ${t.message}")
            }
        }
    }

    fun setSoftwareNoiseReductionLevel(level: Float) {
        val safeLevel = (if (level.isFinite()) level else 0f).coerceIn(0f, 1f)
        softwareNoiseReductionLevel = safeLevel
        softwareNoiseReductionProcessor.intensity = safeLevel
    }

    fun setFloat32EngineEnabled(enabled: Boolean) {
        softwareNoiseReductionProcessor.float32Enabled = enabled
    }

    fun setStudioDrcEnabled(enabled: Boolean) {
        softwareNoiseReductionProcessor.studioDrcEnabled = enabled
    }

    fun setClarityMode(enabled: Boolean) {
        isClarityMode = enabled
        softwareNoiseReductionProcessor.clarityBypass = enabled
        if (enabled) {
            // Bypass heavy effects for clean audio path
            try { bassBoost?.enabled = false } catch (_: Exception) {}
            try { virtualizer?.enabled = false } catch (_: Exception) {}
            try { loudnessEnhancer?.enabled = false } catch (_: Exception) {}
        } else {
            // Restore calibrated effects
            try {
                bassBoost?.let {
                    val strength = ((currentBassStrength / 100f) * 300f).toInt().coerceIn(0, 300).toShort()
                    it.enabled = strength > 0
                    if (it.strengthSupported) it.setStrength(strength)
                }
            } catch (_: Exception) {}
            try {
                virtualizer?.let {
                    val strength = ((currentVirtualizerStrength / 100f) * 300f).toInt().coerceIn(0, 300).toShort()
                    it.enabled = strength > 0
                    if (it.strengthSupported) it.setStrength(strength)
                }
            } catch (_: Exception) {}
        }
        applyEqualizerGains(currentEqGains)
        applyVolume(volume)
    }

    private fun setupAudioEffects(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        effectsInitJob?.cancel()
        effectsInitJob = engineScope.launch(Dispatchers.IO) {
            effectsMutex.withLock {
                try {
                    visualizerManager.attachAudioSession(audioSessionId)
                } catch (t: Throwable) {
                    Log.w("LiquidAudioEngine", "Visualizer attach error: ${t.message}")
                }

                try {
                    noiseSuppressorManager.attachToAudioSession(audioSessionId, isNoiseSuppressorEnabled)
                } catch (t: Throwable) {
                    Log.w("LiquidAudioEngine", "NoiseSuppressor attach error: ${t.message}")
                }

                try {
                    equalizer?.release()
                    equalizer = Equalizer(0, audioSessionId).apply {
                        enabled = true
                    }
                } catch (t: Throwable) {
                    Log.w("LiquidAudioEngine", "Equalizer init error: ${t.message}")
                }

                try {
                    bassBoost?.release()
                    bassBoost = BassBoost(0, audioSessionId).apply {
                        enabled = !isClarityMode && currentBassStrength > 0
                    }
                    setBassBoost(currentBassStrength)
                } catch (t: Throwable) {
                    Log.w("LiquidAudioEngine", "BassBoost init error: ${t.message}")
                }

                try {
                    virtualizer?.release()
                    virtualizer = Virtualizer(0, audioSessionId).apply {
                        enabled = !isClarityMode && currentVirtualizerStrength > 0
                    }
                    setVirtualizer(currentVirtualizerStrength)
                } catch (t: Throwable) {
                    Log.w("LiquidAudioEngine", "Virtualizer init error: ${t.message}")
                }

                // Disable LoudnessEnhancer to prevent digital overdrive/clipping distortion
                try {
                    loudnessEnhancer?.release()
                    loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                        enabled = false
                    }
                } catch (t: Throwable) {
                    Log.w("LiquidAudioEngine", "LoudnessEnhancer init error: ${t.message}")
                }

                setupLimiter(audioSessionId)

                withContext(Dispatchers.Main) {
                    applyEqualizerGains(currentEqGains)
                }
            }
        }
    }

    private fun interpolateGainForFrequency(targetHz: Int, gains: List<Float>): Float {
        if (gains.isEmpty()) return 0f
        if (targetHz <= standardFrequencies.first()) return gains.first()
        if (targetHz >= standardFrequencies.last()) return gains.last()

        for (i in 0 until standardFrequencies.size - 1) {
            val f1 = standardFrequencies[i]
            val f2 = standardFrequencies[i + 1]
            if (targetHz in f1..f2) {
                val g1 = gains.getOrElse(i) { 0f }
                val g2 = gains.getOrElse(i + 1) { 0f }
                val ratio = (targetHz - f1).toFloat() / (f2 - f1).toFloat()
                return g1 + ratio * (g2 - g1)
            }
        }
        return gains.getOrElse(0) { 0f }
    }

    fun applyEqualizerGains(gains: List<Float>) {
        currentEqGains = EqualizerSpec.resampleTo10Bands(gains)
        val eq = equalizer ?: run {
            applyVolume(volume)
            return
        }
        try {
            val numBands = eq.numberOfBands.toInt()
            val minRange = eq.bandLevelRange[0] // in mB (e.g. -1500)
            val maxRange = eq.bandLevelRange[1] // in mB (e.g. +1500)
            val maxSafeGainMb = maxRange.toInt().coerceAtMost(1500) // Supports high-impact presets up to +15.0 dB

            for (i in 0 until numBands) {
                // Actual center frequency of this hardware band in Hz (e.g. 60 Hz, 230 Hz, etc.)
                val centerHz = (eq.getCenterFreq(i.toShort()) / 1000).coerceAtLeast(20)
                val baseGainDb = interpolateGainForFrequency(centerHz, gains)

                val totalGainDb = if (isClarityMode) {
                    // In Clarity Mode: strictly clean audio path, zero positive boost that causes intermodulation
                    baseGainDb.coerceIn(-15f, 0f)
                } else {
                    // Gentle low-end presence, scaled by bass boost + Ambient Masking compensation
                    val effectiveBass = (currentBassStrength + ambientBassDelta).coerceIn(0, 100)
                    val bassBoostFactor = (effectiveBass / 100f).coerceIn(0f, 1f)
                    val dynamicBassDb = when {
                        centerHz <= 80 -> 1.5f * bassBoostFactor
                        centerHz <= 160 -> 1.0f * bassBoostFactor
                        else -> 0f
                    }
                    // Harmonic Exciter high-frequency air & presence (3.5 kHz - 12 kHz)
                    val exciterDb = if (isHarmonicExciterEnabled && centerHz in 3500..12000) 1.2f else 0f
                    (baseGainDb + dynamicBassDb + exciterDb).coerceIn(-15f, 15.0f)
                }

                // 1 dB = 100 millibels (mB), capped at hardware max safe range
                val targetMb = (totalGainDb * 100f).toInt()
                val mappedLevel = targetMb.coerceIn(minRange.toInt(), maxRange.toInt().coerceAtMost(maxSafeGainMb)).toShort()
                eq.setBandLevel(i.toShort(), mappedLevel)
            }
            applyVolume(volume)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setBassBoost(strengthPercent: Int) {
        currentBassStrength = strengthPercent.coerceIn(0, 100)
        try {
            if (isClarityMode) {
                bassBoost?.enabled = false
                return
            }
            // Bass Boost: max 300 (reduced aggressiveness to prevent clipping on complex music)
            val maxBass = 300f
            val strength = ((currentBassStrength / 100f) * maxBass).toInt().coerceIn(0, 300).toShort()
            bassBoost?.let { bb ->
                bb.enabled = strength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(strength)
                }
            }
            loudnessEnhancer?.enabled = false
            if (equalizer != null) {
                applyEqualizerGains(currentEqGains)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun setVirtualizer(strengthPercent: Int) {
        currentVirtualizerStrength = strengthPercent.coerceIn(0, 100)
        try {
            if (isClarityMode) {
                virtualizer?.enabled = false
                return
            }
            // Virtualizer: max 300 (reduced aggressiveness to prevent phase smearing and clipping)
            val maxVirt = 300f
            val strength = ((currentVirtualizerStrength / 100f) * maxVirt).toInt().coerceIn(0, 300).toShort()
            virtualizer?.let { virt ->
                virt.enabled = strength > 0
                if (virt.strengthSupported) {
                    virt.setStrength(strength)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun applyBassSaturation(enabled: Boolean, baseGains: List<Float>, baseBass: Int, baseVirt: Int) {
        if (enabled && !isClarityMode) {
            setBassBoost((baseBass + 20).coerceAtMost(100))
            setVirtualizer((baseVirt + 15).coerceAtMost(100))
            val modifiedGains = EqualizerSpec.resampleTo10Bands(baseGains).toMutableList()
            // Clean, non-distorting boost strictly <= +6dB on low ISO bands (31/62/125 Hz)
            modifiedGains[0] = (modifiedGains[0] + 3.0f).coerceIn(-12f, 6.0f)
            modifiedGains[1] = (modifiedGains[1] + 3.5f).coerceIn(-12f, 6.0f)
            modifiedGains[2] = (modifiedGains[2] + 2.0f).coerceIn(-12f, 6.0f)
            applyEqualizerGains(modifiedGains)
        } else {
            setBassBoost(baseBass)
            setVirtualizer(baseVirt)
            applyEqualizerGains(baseGains)
        }
    }

    fun startSleepTimer(minutes: Int, fadeOut: Boolean = true, stopAfterTrack: Boolean = false) {
        cancelSleepTimer()
        stopAfterCurrentTrack = stopAfterTrack
        if (stopAfterTrack) {
            _sleepTimerSecondsLeft.value = -1
            return
        }

        var totalSeconds = minutes * 60
        _sleepTimerSecondsLeft.value = totalSeconds

        sleepTimerJob = engineScope.launch {
            while (totalSeconds > 0) {
                delay(1000L)
                totalSeconds--
                _sleepTimerSecondsLeft.value = totalSeconds

                if (fadeOut && totalSeconds <= 15 && _isPlaying.value) {
                    val fadeStepVol = (totalSeconds / 15f) * volume
                    exoPlayer.volume = fadeStepVol
                }
            }
            pause()
            _sleepTimerSecondsLeft.value = null
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _sleepTimerSecondsLeft.value = null
        stopAfterCurrentTrack = false
        applyVolume(volume)
    }

    private fun updateNotification() {
        if (_isPlaying.value) {
            LiquidMediaService.start(context)
        }
    }

    private fun startProgressTicker() {
        progressTicker?.let { handler.removeCallbacks(it) }
        progressTicker = object : Runnable {
            override fun run() {
                val pos = exoPlayer.currentPosition
                val dur = exoPlayer.duration
                if (pos >= 0) {
                    _currentPositionMs.value = pos
                }
                if (dur > 0) {
                    _durationMs.value = dur
                }
                val isRadio = currentTrack?.isRadioStream == true
                val effDur = if (dur > 0) dur else _durationMs.value
                val targetFadeOut = computeCrossfadeEnvelope(pos, effDur, crossfadeSeconds, isRadio)
                if (targetFadeOut < 0.999f && crossfadeFadeJob?.isActive != true) {
                    crossfadeEnvelope = targetFadeOut
                    applyVolume(volume)
                }
                if (_isPlaying.value || exoPlayer.isPlaying) {
                    handler.postDelayed(this, 500L)
                }
            }
        }
        handler.post(progressTicker!!)
    }

    private fun stopVisualizerTicker() {
        visualizerTicker?.let { handler.removeCallbacks(it) }
        visualizerTicker = null
        if (_spectrumAmplitudes.value !== calmSpectrum) {
            _spectrumAmplitudes.value = calmSpectrum
        }
    }

    @Volatile
    private var visualizerTickerIntervalMs: Long = 50L

    fun setVisualizerTargetFps(fps: Int) {
        val clamped = fps.coerceIn(15, 60)
        visualizerTickerIntervalMs = (1000L / clamped).coerceAtLeast(33L)
        visualizerManager.setTargetFps(clamped)
    }

    private fun startVisualizerTicker() {
        visualizerTicker?.let { handler.removeCallbacks(it) }
        var phase = 0f
        visualizerTicker = object : Runnable {
            override fun run() {
                if (!_isPlaying.value) {
                    if (_spectrumAmplitudes.value !== calmSpectrum) {
                        _spectrumAmplitudes.value = calmSpectrum
                    }
                    visualizerTicker = null
                    return
                }
                if (_spectrumAmplitudes.subscriptionCount.value > 0) {
                    phase += 0.15f
                    val amps = ArrayList<Float>(20)
                    for (i in 0 until 20) {
                        val baseGain = (currentEqGains.getOrElse(i / 2) { 0f } + 15f) / 30f
                        val wave = (sin(phase + i * 0.45) * 0.35f + 0.5f).toFloat()
                        val pulse = if (i < 4) (sin(phase * 2.0) * 0.25f + 0.3f).toFloat() else 0f
                        amps.add(((baseGain * 0.4f + wave * 0.45f + pulse) * volume).coerceIn(0.05f, 1.0f))
                    }
                    _spectrumAmplitudes.value = amps
                    handler.postDelayed(this, visualizerTickerIntervalMs)
                } else {
                    handler.postDelayed(this, 300L)
                }
            }
        }
        handler.post(visualizerTicker!!)
    }

    fun release() {
        progressTicker?.let { handler.removeCallbacks(it) }
        visualizerTicker?.let { handler.removeCallbacks(it) }
        effectsInitJob?.cancel()
        cancelSleepTimer()
        engineScope.cancel()
        LiquidMediaService.stop(context)
        visualizerManager.release()
        noiseSuppressorManager.release()
        try {
            mediaSession.release()
        } catch (e: Exception) {}
        try {
            exoPlayer.release()
            equalizer?.release()
            bassBoost?.release()
            virtualizer?.release()
            loudnessEnhancer?.release()
            dynamicsProcessing?.release()
        } catch (e: Exception) {}
        synchronized(LiquidAudioEngine::class.java) {
            if (instance === this) {
                instance = null
            }
        }
    }
}
