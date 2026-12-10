package com.example.data.audio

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
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.awt.GraphicsEnvironment
import java.io.File
import java.net.URI
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine
import kotlin.math.roundToLong

/**
 * Pure-JVM fallback engine using javax.sound.sampled + Biquad10BandDspProcessor.
 * Keeps LAPlayer 100% crash-free when libvlc.dll is unavailable on Windows or in headless JVMs.
 */
internal fun millisecondsToPcmBytes(positionMs: Long, frameRate: Float, frameSize: Int): Long {
    if (positionMs <= 0L || !frameRate.isFinite() || frameRate <= 0f || frameSize <= 0) return 0L
    val frames = (positionMs.toDouble() * frameRate.toDouble() / 1000.0).toLong()
    return frames * frameSize.toLong()
}

class JavaSoundFallbackAudioEngine : AudioEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val controlMutex = Mutex()
    val dspProcessor = Biquad10BandDspProcessor()

    private val calmSpectrum = List(20) { 0.05f }

    private val _state = MutableStateFlow(
        AudioEngineState(backendType = EngineBackendType.DESKTOP_JAVASOUND_FALLBACK)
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
        backendType = EngineBackendType.DESKTOP_JAVASOUND_FALLBACK
    )

    private var queue: List<Track> = emptyList()
    private var currentIndex: Int = -1
    private var gaplessEnabled: Boolean = true
    private var clarityMode: Boolean = false
    private var volume: Float = 0.85f
    private var speed: Float = 1.0f
    private var pitchSemitones: Float = 0f

    @Volatile
    private var paused: Boolean = false

    @Volatile
    private var requestedSeekMs: Long = -1L

    private var playbackJob: Job? = null
    private var activeLine: SourceDataLine? = null
    private var activeLineFormat: AudioFormat? = null

    init {
        dspProcessor.updateParameters(
            gains10 = _equalizerBands.value,
            preampDb = _preampDb.value,
            bassBoostPercent = _bassBoostPercent.value,
            clarityMode = clarityMode,
            volume = volume
        )
    }

    override suspend fun setQueue(tracks: List<Track>, startIndex: Int, playImmediately: Boolean) {
        controlMutex.withLock {
            playbackJob?.cancel()
            queue = tracks
            if (tracks.isEmpty()) {
                currentIndex = -1
                paused = true
                closeAudioLine()
                _state.value = AudioEngineState(
                    gaplessEnabled = gaplessEnabled,
                    backendType = EngineBackendType.DESKTOP_JAVASOUND_FALLBACK
                )
                _amplitudeSpectrum.value = calmSpectrum
                return
            }

            currentIndex = startIndex.coerceIn(0, tracks.lastIndex)
            val current = tracks[currentIndex]
            paused = !playImmediately
            requestedSeekMs = 0L

            _state.value = AudioEngineState(
                currentTrack = current,
                queue = queue,
                queueIndex = currentIndex,
                isPlaying = playImmediately,
                isBuffering = false,
                positionMs = 0L,
                durationMs = current.durationMs,
                gaplessEnabled = gaplessEnabled,
                backendType = EngineBackendType.DESKTOP_JAVASOUND_FALLBACK,
                errorMessage = null
            )

            if (playImmediately) {
                launchQueueLoopLocked()
            } else {
                _amplitudeSpectrum.value = calmSpectrum
            }
        }
    }

    override suspend fun play() {
        controlMutex.withLock {
            if (queue.isEmpty() || currentIndex !in queue.indices) return
            paused = false
            _state.value = _state.value.copy(isPlaying = true, errorMessage = null)
            if (playbackJob == null || playbackJob?.isActive != true) {
                launchQueueLoopLocked()
            }
        }
    }

    override suspend fun pause() {
        controlMutex.withLock {
            paused = true
            _state.value = _state.value.copy(isPlaying = false)
            _amplitudeSpectrum.value = calmSpectrum
        }
    }

    override suspend fun seekTo(positionMs: Long) {
        controlMutex.withLock {
            if (queue.isEmpty() || currentIndex !in queue.indices) return@withLock

            val duration = _state.value.durationMs.takeIf { it > 0L }
                ?: queue[currentIndex].durationMs
            val target = positionMs.coerceAtLeast(0L).let {
                if (duration > 0L) it.coerceAtMost(duration) else it
            }
            requestedSeekMs = target
            _state.value = _state.value.copy(positionMs = target)

            if (playbackJob?.isActive == true) {
                // Stop the old decoder before opening a fresh stream at the requested position.
                playbackJob?.cancel()
                closeAudioLine()
                playbackJob?.cancelAndJoin()
                launchQueueLoopLocked()
            }
        }
    }

    override suspend fun skipNext() {
        controlMutex.withLock {
            if (queue.isEmpty()) return
            playbackJob?.cancel()
            currentIndex = (currentIndex + 1).let { if (it > queue.lastIndex) 0 else it }
            paused = false
            requestedSeekMs = 0L
            launchQueueLoopLocked()
        }
    }

    override suspend fun skipPrevious() {
        controlMutex.withLock {
            if (queue.isEmpty()) return
            playbackJob?.cancel()
            currentIndex = (currentIndex - 1).let { if (it < 0) queue.lastIndex else it }
            paused = false
            requestedSeekMs = 0L
            launchQueueLoopLocked()
        }
    }

    override suspend fun setGaplessEnabled(enabled: Boolean) {
        gaplessEnabled = enabled
        _state.value = _state.value.copy(gaplessEnabled = enabled)
    }

    override suspend fun setVolume(volume: Float) {
        this.volume = volume.coerceIn(0f, 1f)
        syncDspParams()
    }

    override suspend fun setSpeedAndPitch(speed: Float, pitchSemitones: Float) {
        this.speed = speed.coerceIn(0.5f, 2.0f)
        this.pitchSemitones = pitchSemitones.coerceIn(-12f, 12f)
    }

    override suspend fun setEqualizerGains(gains10: List<Float>) {
        val normalized = EqualizerSpec.resampleTo10Bands(gains10)
        _equalizerBands.value = normalized
        syncDspParams()
    }

    override suspend fun setPreampDb(gainDb: Float) {
        val clamped = EqualizerSpec.clampPreamp(gainDb)
        _preampDb.value = clamped
        syncDspParams()
    }

    override suspend fun setBassBoost(percent: Int) {
        _bassBoostPercent.value = percent.coerceIn(0, 100)
        syncDspParams()
    }

    override suspend fun setClarityMode(enabled: Boolean) {
        clarityMode = enabled
        syncDspParams()
    }

    private fun syncDspParams() {
        dspProcessor.updateParameters(
            gains10 = _equalizerBands.value,
            preampDb = _preampDb.value,
            bassBoostPercent = _bassBoostPercent.value,
            clarityMode = clarityMode,
            volume = volume
        )
    }

    private fun launchQueueLoopLocked() {
        playbackJob?.cancel()
        playbackJob = scope.launch {
            while (isActive && currentIndex in queue.indices) {
                val track = queue[currentIndex]
                val pendingSeek = requestedSeekMs.takeIf { it >= 0L } ?: 0L
                _state.value = _state.value.copy(
                    currentTrack = track,
                    queue = queue,
                    queueIndex = currentIndex,
                    isPlaying = !paused,
                    positionMs = pendingSeek,
                    durationMs = track.durationMs,
                    errorMessage = null
                )

                val finishedNaturally = try {
                    streamSingleTrack(track)
                } catch (failure: Throwable) {
                    // Cancellation is expected when the user changes tracks or seeks.
                    if (!isActive) break
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = "Playback failed for ${track.title}: ${failure.message ?: failure::class.simpleName}"
                    )
                    _amplitudeSpectrum.value = calmSpectrum
                    false
                }
                if (!isActive || !finishedNaturally) break

                if (currentIndex < queue.lastIndex) {
                    currentIndex += 1
                    if (!gaplessEnabled) {
                        drainAndCloseAudioLine()
                    }
                } else {
                    paused = true
                    _state.value = _state.value.copy(isPlaying = false, positionMs = _state.value.durationMs)
                    _amplitudeSpectrum.value = calmSpectrum
                    break
                }
            }
        }
    }

    private suspend fun streamSingleTrack(track: Track): Boolean {
        val file = resolveTrackFile(track.uri)
        if (file == null || !file.exists()) {
            _state.value = _state.value.copy(
                isPlaying = false,
                errorMessage = "File not accessible: ${track.title}"
            )
            _amplitudeSpectrum.value = calmSpectrum
            return false
        }

        val ext = file.extension.lowercase()
        val rawStream: AudioInputStream = try {
            AudioSystem.getAudioInputStream(file)
        } catch (t: Throwable) {
            val hint = if (ext in setOf("flac", "opus", "alac", "m4a", "ogg")) {
                "VLC runtime needed for .$ext in Safe Fallback mode (MP3 and WAV/PCM may play natively)."
            } else {
                "Unsupported fallback format .$ext: ${t.message}"
            }
            _state.value = _state.value.copy(isPlaying = false, errorMessage = hint)
            _amplitudeSpectrum.value = calmSpectrum
            return false
        }

        val sourceFormat = rawStream.format
        val targetFormat = AudioFormat(
            AudioFormat.Encoding.PCM_SIGNED,
            sourceFormat.sampleRate.takeIf { it > 0 } ?: 44_100f,
            16,
            sourceFormat.channels.coerceIn(1, 2),
            sourceFormat.channels.coerceIn(1, 2) * 2,
            sourceFormat.sampleRate.takeIf { it > 0 } ?: 44_100f,
            false
        )

        val pcmStream: AudioInputStream = if (
            sourceFormat.encoding == AudioFormat.Encoding.PCM_SIGNED &&
            sourceFormat.sampleSizeInBits == 16 &&
            !sourceFormat.isBigEndian
        ) {
            rawStream
        } else {
            runCatching { AudioSystem.getAudioInputStream(targetFormat, rawStream) }
                .getOrElse {
                    runCatching { rawStream.close() }
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        errorMessage = "Cannot decode ${track.title} without libvlc"
                    )
                    return false
                }
        }

        val lineFormat = pcmStream.format
        val frameSize = lineFormat.frameSize.coerceAtLeast(1)
        val frameRate = lineFormat.frameRate.takeIf { it > 0f } ?: lineFormat.sampleRate
        if (frameRate <= 0f) {
            pcmStream.close()
            _state.value = _state.value.copy(
                isPlaying = false,
                errorMessage = "Invalid audio frame rate for ${track.title}"
            )
            return false
        }

        dspProcessor.setSampleRate(lineFormat.sampleRate)
        if (!gaplessEnabled) {
            dspProcessor.resetFilters()
        }

        val totalFrames = pcmStream.frameLength
        val computedDurationMs = if (totalFrames > 0L) {
            ((totalFrames * 1000.0) / frameRate).roundToLong()
        } else {
            track.durationMs
        }
        val effectiveDurationMs = if (track.isCueVirtual && track.durationMs > 0L) {
            track.durationMs
        } else {
            computedDurationMs.takeIf { it > 0L } ?: track.durationMs
        }
        _state.value = _state.value.copy(durationMs = effectiveDurationMs)

        val requestedPositionMs = requestedSeekMs.takeIf { it >= 0L } ?: 0L
        requestedSeekMs = -1L
        val seekPositionMs = if (effectiveDurationMs > 0L) {
            requestedPositionMs.coerceAtMost(effectiveDurationMs)
        } else {
            requestedPositionMs
        }
        val absoluteStartMs = (if (track.isCueVirtual) track.cueStartMs else 0L) + seekPositionMs
        val bytesToSkip = millisecondsToPcmBytes(absoluteStartMs, frameRate, frameSize)
        val line = obtainReusableLine(lineFormat)
        if (line == null && !GraphicsEnvironment.isHeadless()) {
            pcmStream.close()
            _state.value = _state.value.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = "No compatible Windows audio output device is available. Check the selected playback device and system volume."
            )
            _amplitudeSpectrum.value = calmSpectrum
            return false
        }
        val bufferFrames = (frameRate / 25f).toInt().coerceIn(512, 4096)
        val buffer = ByteArray(bufferFrames * frameSize)
        var bytesPlayed = 0L

        pcmStream.use { stream ->
            skipPcmBytes(stream, bytesToSkip, frameSize)

            while (currentCoroutineContext().isActive) {
                if (paused) {
                    delay(25L)
                    continue
                }

                val remainingCueBytes = if (track.isCueVirtual && track.durationMs > 0L) {
                    val remainingMs = (track.durationMs - seekPositionMs).coerceAtLeast(0L)
                    millisecondsToPcmBytes(remainingMs, frameRate, frameSize) - bytesPlayed
                } else {
                    Long.MAX_VALUE
                }
                if (remainingCueBytes <= 0L) break

                val readLimit = minOf(buffer.size.toLong(), remainingCueBytes)
                    .toInt()
                    .let { it - (it % frameSize) }
                if (readLimit <= 0) break

                val read = stream.read(buffer, 0, readLimit)
                if (read <= 0) break

                val alignedRead = read - (read % frameSize)
                if (alignedRead <= 0) break

                val spectrum = dspProcessor.processPcm16LittleEndian(buffer, alignedRead, lineFormat.channels)
                _amplitudeSpectrum.value = spectrum

                if (line != null) {
                    line.write(buffer, 0, alignedRead)
                } else {
                    val msChunk = ((alignedRead.toDouble() / frameSize) * 1000.0 / frameRate)
                        .roundToLong()
                        .coerceIn(1L, 50L)
                    delay(msChunk)
                }

                bytesPlayed += alignedRead
                val elapsedMs = ((bytesPlayed.toDouble() / frameSize) * 1000.0 / frameRate)
                    .roundToLong()
                _state.value = _state.value.copy(positionMs = seekPositionMs + elapsedMs)
            }
        }

        if (!currentCoroutineContext().isActive) return false
        if (!gaplessEnabled) {
            drainAndCloseAudioLine()
        }
        return true
    }

    private suspend fun skipPcmBytes(stream: AudioInputStream, bytesToSkip: Long, frameSize: Int) {
        var remaining = bytesToSkip.coerceAtLeast(0L)
        val scratchSize = (8192 / frameSize).coerceAtLeast(1) * frameSize
        val scratch = ByteArray(scratchSize)

        while (remaining > 0L && currentCoroutineContext().isActive) {
            val requested = minOf(remaining, scratch.size.toLong()).toInt()
            val alignedRequest = requested - (requested % frameSize)
            val chunkSize = if (alignedRequest > 0) alignedRequest else frameSize
            val skipped = stream.skip(chunkSize.toLong())
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val read = stream.read(scratch, 0, chunkSize)
                if (read <= 0) break
                remaining -= read
            }
        }
    }
    private fun obtainReusableLine(format: AudioFormat): SourceDataLine? {
        val current = activeLine
        val currentFmt = activeLineFormat
        if (current != null && currentFmt != null && currentFmt.matches(format) && current.isOpen) {
            if (!current.isRunning) current.start()
            return current
        }
        drainAndCloseAudioLine()
        return runCatching {
            val info = DataLine.Info(SourceDataLine::class.java, format)
            if (!AudioSystem.isLineSupported(info)) return null
            (AudioSystem.getLine(info) as SourceDataLine).apply {
                open(format)
                start()
            }.also {
                activeLine = it
                activeLineFormat = format
            }
        }.getOrNull()
    }

    private fun drainAndCloseAudioLine() {
        runCatching {
            activeLine?.drain()
            activeLine?.stop()
            activeLine?.close()
        }
        activeLine = null
        activeLineFormat = null
    }

    private fun closeAudioLine() {
        runCatching {
            activeLine?.stop()
            activeLine?.flush()
            activeLine?.close()
        }
        activeLine = null
        activeLineFormat = null
    }

    private fun resolveTrackFile(uriOrPath: String): File? {
        if (uriOrPath.isBlank()) return null
        return runCatching {
            if (uriOrPath.startsWith("file:", ignoreCase = true)) {
                File(URI(uriOrPath))
            } else {
                File(uriOrPath)
            }
        }.getOrNull()
    }

    override fun release() {
        playbackJob?.cancel()
        closeAudioLine()
        scope.cancel()
    }
}
