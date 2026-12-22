@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
package com.example.presentation.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import com.example.data.local.AppDatabase
import com.example.data.repository.VideoRepository
import com.example.data.repository.VideoRepositoryImpl
import com.example.data.scanner.VideoScanner
import com.example.data.preferences.PlayerPreferences
import com.example.data.stt.SrtSubtitleWriter
import com.example.data.stt.WhisperModelNotInstalledException
import com.example.data.stt.WhisperNoSpeechDetectedException
import com.example.data.stt.WhisperStage
import com.example.data.stt.WhisperSttEngine
import com.example.data.subtitles.AutoSubtitleEngine
import com.example.data.subtitles.SubtitleCue
import com.example.domain.model.AppLanguage
import com.example.domain.model.Video
import com.example.domain.model.VideoPlaylist
import com.example.presentation.localization.LocalizedStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class VideoSortMode {
    TITLE_ASC,
    DURATION_DESC,
    DATE_DESC,
    SIZE_DESC
}

@androidx.annotation.OptIn(markerClass = [UnstableApi::class])
enum class VideoAspectRatio(val title: String, val mode: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    ZOOM("Zoom", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    FILL("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL),
    RATIO_16_9("16:9", AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH),
    RATIO_4_3("4:3", AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT)
}

data class VideoPlayerUiState(
    val currentVideo: Video? = null,
    val playlistQueue: List<Video> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1.0f,
    val isPipActive: Boolean = false,
    val isBackgroundAudio: Boolean = false,
    val aspectRatio: VideoAspectRatio = VideoAspectRatio.FIT,
    val isCassetteMode: Boolean = false,
    val searchQuery: String = "",
    val sortMode: VideoSortMode = VideoSortMode.DATE_DESC,
    val selectedFolder: String? = null,
    val isScanning: Boolean = false,
    val isFullPlayerOpen: Boolean = false,
    val subtitleTracks: List<String> = emptyList(),
    val selectedSubtitleTrack: String? = null,
    val audioTracks: List<String> = emptyList(),
    val selectedAudioTrack: String? = null,
    val selectedPlaylist: VideoPlaylist? = null,
    val playbackSpeed: Float = 1.0f,
    val videoOrientation: String = "Auto",
    val videoQuality: String = "Auto",
    val isAutoSubtitlesEnabled: Boolean = false,
    val isGeneratingSubtitles: Boolean = false,
    val subtitleGenerationProgress: Float = 0f,
    val subtitleCues: List<SubtitleCue> = emptyList(),
    val activeSubtitleCue: SubtitleCue? = null,
    val isAutoTranslateSubtitles: Boolean = true,
    val targetSubtitleLanguage: AppLanguage = AppLanguage.RUSSIAN,
    val isControlsLocked: Boolean = false,
    val isSubtitlesEnabled: Boolean = true,
    val loadedExternalSubtitleName: String? = null,
    val isLandscapeOrientation: Boolean = true,
    val subtitleStageMessage: String = "",
    val subtitleErrorMessage: String? = null,
    val whisperSrtSavedMessage: String? = null
)

@OptIn(UnstableApi::class)
class VideoPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val db by lazy { AppDatabase.getInstance(application) }
    private val scanner by lazy { VideoScanner(application) }
    val repository: VideoRepository by lazy {
        VideoRepositoryImpl(
            videoDao = db.videoDao(),
            scanner = scanner
        )
    }

    val player: ExoPlayer = try {
        ExoPlayer.Builder(application)
            .setAudioAttributes(
                androidx.media3.common.AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setLoadControl(
                androidx.media3.exoplayer.DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        15_000,
                        50_000,
                        1_500,
                        2_500
                    )
                    .setPrioritizeTimeOverSizeThresholds(true)
                    .build()
            )
            .setRenderersFactory(
                androidx.media3.exoplayer.DefaultRenderersFactory(application)
                    .setExtensionRendererMode(androidx.media3.exoplayer.DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                    .setEnableDecoderFallback(true)
            )
            .build().apply {
                repeatMode = Player.REPEAT_MODE_OFF
                playWhenReady = true
            }
    } catch (_: Throwable) {
        ExoPlayer.Builder(application).build().apply {
            repeatMode = Player.REPEAT_MODE_OFF
            playWhenReady = true
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var progressTicker: Runnable? = null
    private var subtitleJob: Job? = null

    private val _uiState = MutableStateFlow(VideoPlayerUiState())
    val uiState: StateFlow<VideoPlayerUiState> = _uiState.asStateFlow()

    val allVideos: StateFlow<List<Video>> = repository.getAllVideos()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videoPlaylists: StateFlow<List<VideoPlaylist>> = repository.getVideoPlaylists()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val preferences by lazy { PlayerPreferences(application) }
    @Volatile
    private var activeAppLanguage: AppLanguage = AppLanguage.RUSSIAN

    private val _selectedPlaylist = MutableStateFlow<VideoPlaylist?>(null)
    val playlistVideos: StateFlow<List<Video>> = _selectedPlaylist
        .flatMapLatest { pl ->
            if (pl != null) repository.getVideosForPlaylist(pl.id) else flowOf(emptyList())
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            preferences.settingsFlow.collect { settings ->
                activeAppLanguage = settings.language
            }
        }
        try {
            player.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _uiState.update { it.copy(isPlaying = isPlaying) }
                    if (isPlaying) startTicker() else stopTicker()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    try {
                        if (playbackState == Player.STATE_READY) {
                            _uiState.update {
                                it.copy(
                                    durationMs = player.duration.coerceAtLeast(0L),
                                    currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                                )
                            }
                            updateTracksInfo()
                        } else if (playbackState == Player.STATE_ENDED) {
                            playNext()
                        }
                    } catch (t: Throwable) {
                        android.util.Log.w("VideoPlayerVM", "onPlaybackStateChanged error: ${t.message}")
                    }
                }

                override fun onTracksChanged(tracks: Tracks) {
                    try {
                        updateTracksInfo()
                    } catch (t: Throwable) {
                        android.util.Log.w("VideoPlayerVM", "onTracksChanged error: ${t.message}")
                    }
                }
            })

            scanVideos()
        } catch (t: Throwable) {
            android.util.Log.e("VideoPlayerVM", "Init error: ${t.message}", t)
        }
    }

    fun scanVideos() {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isScanning = true) }
            try {
                repository.scanLocalVideos()
            } catch (t: Throwable) {
                android.util.Log.w("VideoPlayerVM", "scanVideos failed: ${t.message}")
            } finally {
                _uiState.update { it.copy(isScanning = false) }
            }
        }
    }

    fun scanFolder(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isScanning = true) }
            try {
                repository.scanFolder(uri)
            } catch (t: Throwable) {
                android.util.Log.w("VideoPlayerVM", "scanFolder failed: ${t.message}")
            } finally {
                _uiState.update { it.copy(isScanning = false) }
            }
        }
    }

    fun playVideo(video: Video, queue: List<Video> = listOf(video)) {
        subtitleJob?.cancel()
        subtitleJob = null
        val idx = queue.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
        _uiState.update {
            it.copy(
                currentVideo = video,
                playlistQueue = queue,
                queueIndex = idx,
                isFullPlayerOpen = true,
                isCassetteMode = false, // Reset cassette on video change as per spec
                subtitleErrorMessage = null,
                whisperSrtSavedMessage = null
            )
        }

        // Auto-load any saved MediaStore Whisper .srt cues attached to this video
        viewModelScope.launch(Dispatchers.IO) {
            val attached = SrtSubtitleWriter.loadAttachedSrtCues(getApplication(), video.id)
            if (attached != null && attached.second.isNotEmpty() && _uiState.value.currentVideo?.id == video.id) {
                val attachedName = attached.first.lastPathSegment?.substringAfterLast('/') ?: "${video.title}.srt"
                _uiState.update {
                    it.copy(
                        subtitleCues = attached.second,
                        isAutoSubtitlesEnabled = true,
                        isSubtitlesEnabled = true,
                        loadedExternalSubtitleName = attachedName
                    )
                }
            }
        }

        try {
            val mediaItem = MediaItem.fromUri(Uri.parse(video.filePath))
            player.setMediaItem(mediaItem)
            player.prepare()

            // Resume from last position if present
            if (video.lastPosition > 1000L && video.lastPosition < (video.duration - 2000L)) {
                player.seekTo(video.lastPosition)
            } else {
                player.seekTo(0L)
            }

            player.play()
        } catch (t: Throwable) {
            android.util.Log.e("VideoPlayerVM", "playVideo failed: ${t.message}", t)
        }
    }

    fun pause() {
        try {
            if (player.isPlaying) {
                player.pause()
                saveCurrentPosition()
            }
        } catch (t: Throwable) {
            android.util.Log.w("VideoPlayerVM", "pause failed: ${t.message}")
        }
    }

    fun togglePlayPause() {
        try {
            if (player.isPlaying) {
                player.pause()
                saveCurrentPosition()
            } else {
                player.play()
            }
        } catch (t: Throwable) {
            android.util.Log.w("VideoPlayerVM", "togglePlayPause failed: ${t.message}")
        }
    }

    fun seekTo(positionMs: Long) {
        try {
            player.seekTo(positionMs.coerceAtLeast(0L))
            _uiState.update { it.copy(currentPositionMs = positionMs) }
            saveCurrentPosition()
        } catch (t: Throwable) {
            android.util.Log.w("VideoPlayerVM", "seekTo failed: ${t.message}")
        }
    }

    fun playNext() {
        val q = _uiState.value.playlistQueue
        val idx = _uiState.value.queueIndex
        if (q.isNotEmpty() && idx + 1 < q.size) {
            playVideo(q[idx + 1], q)
        } else if (q.isNotEmpty()) {
            playVideo(q[0], q)
        }
    }

    fun playPrevious() {
        if (player.currentPosition > 3000L) {
            player.seekTo(0L)
            return
        }
        val q = _uiState.value.playlistQueue
        val idx = _uiState.value.queueIndex
        if (q.isNotEmpty() && idx - 1 >= 0) {
            playVideo(q[idx - 1], q)
        }
    }

    fun setVolume(vol: Float) {
        val v = vol.coerceIn(0f, 1f)
        player.volume = v
        _uiState.update { it.copy(volume = v) }
    }

    fun setAspectRatio(ratio: VideoAspectRatio) {
        _uiState.update { it.copy(aspectRatio = ratio) }
    }

    fun toggleCassetteMode() {
        _uiState.update { it.copy(isCassetteMode = !it.isCassetteMode) }
    }

    fun setPipActive(active: Boolean) {
        _uiState.update { it.copy(isPipActive = active) }
    }

    fun toggleBackgroundAudio() {
        _uiState.update { it.copy(isBackgroundAudio = !it.isBackgroundAudio) }
    }

    fun setFullPlayerOpen(open: Boolean) {
        if (!open) {
            saveCurrentPosition()
        }
        _uiState.update { it.copy(isFullPlayerOpen = open) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setSortMode(sortMode: VideoSortMode) {
        _uiState.update { it.copy(sortMode = sortMode) }
    }

    fun selectFolder(folderName: String?) {
        _uiState.update { it.copy(selectedFolder = folderName) }
    }

    fun toggleFavorite(videoId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.toggleFavorite(videoId) }
        }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch {
            if (_uiState.value.currentVideo?.id == videoId) {
                player.stop()
                _uiState.update { it.copy(currentVideo = null, isFullPlayerOpen = false) }
            }
            withContext(Dispatchers.IO) {
                runCatching { repository.deleteVideo(videoId) }
            }
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.createVideoPlaylist(name) }
        }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.deleteVideoPlaylist(id) }
            if (_selectedPlaylist.value?.id == id) {
                _selectedPlaylist.value = null
                _uiState.update { it.copy(selectedPlaylist = null) }
            }
        }
    }

    fun selectPlaylist(playlist: VideoPlaylist?) {
        _selectedPlaylist.value = playlist
        _uiState.update { it.copy(selectedPlaylist = playlist) }
    }

    fun addVideoToPlaylist(playlistId: String, videoId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.addVideoToPlaylist(playlistId, videoId) }
        }
    }

    fun removeVideoFromPlaylist(playlistId: String, videoId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.removeVideoFromPlaylist(playlistId, videoId) }
        }
    }

    private fun saveCurrentPosition() {
        val video = _uiState.value.currentVideo ?: return
        val pos = try { player.currentPosition } catch (_: Throwable) { return }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.updateLastPosition(video.id, pos)
            } catch (_: Throwable) {}
        }
    }

    private fun updateTracksInfo() {
        val currentTracks = player.currentTracks
        val subs = mutableListOf<String>()
        val audios = mutableListOf<String>()

        for (group in currentTracks.groups) {
            when (group.type) {
                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val lang = format.language ?: "Sub ${subs.size + 1}"
                        val label = format.label ?: lang
                        subs.add(label)
                    }
                }
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val format = group.getTrackFormat(i)
                        val lang = format.language ?: "Audio ${audios.size + 1}"
                        val label = format.label ?: lang
                        audios.add(label)
                    }
                }
            }
        }

        _uiState.update {
            it.copy(
                subtitleTracks = subs,
                audioTracks = audios
            )
        }
    }

    private fun startTicker() {
        stopTicker()
        progressTicker = object : Runnable {
            override fun run() {
                if (player.isPlaying) {
                    val pos = player.currentPosition
                    val state = _uiState.value
                    val currentCue = if (state.isAutoSubtitlesEnabled && state.subtitleCues.isNotEmpty()) {
                        state.subtitleCues.find { pos in it.startMs..it.endMs }
                    } else null

                    _uiState.update {
                        it.copy(
                            currentPositionMs = pos,
                            activeSubtitleCue = currentCue
                        )
                    }
                    handler.postDelayed(this, 250L)
                }
            }
        }
        handler.post(progressTicker!!)
    }

    fun generateAutoSubtitles(language: AppLanguage) {
        val video = _uiState.value.currentVideo ?: return
        subtitleJob?.cancel()
        subtitleJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGeneratingSubtitles = true,
                    subtitleGenerationProgress = 0f,
                    targetSubtitleLanguage = language
                )
            }
            try {
                val durationSnapshot = _uiState.value.durationMs
                val cues = withContext(Dispatchers.IO) {
                    AutoSubtitleEngine.generateSubtitles(
                        video = video,
                        durationMs = durationSnapshot
                    ) { progress ->
                        _uiState.update { it.copy(subtitleGenerationProgress = progress) }
                    }
                }
                _uiState.update {
                    it.copy(
                        subtitleCues = cues,
                        isAutoSubtitlesEnabled = true,
                        isGeneratingSubtitles = false
                    )
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(isGeneratingSubtitles = false) }
            }
        }
    }

    fun generateWhisperSubtitles(
        language: AppLanguage,
        autoTranslate: Boolean = _uiState.value.isAutoTranslateSubtitles
    ) {
        val video = _uiState.value.currentVideo ?: return
        subtitleJob?.cancel()
        subtitleJob = viewModelScope.launch {
            val app = getApplication<Application>()
            val settings = withContext(Dispatchers.IO) {
                PlayerPreferences(app).settingsFlow.firstOrNull()
            }
            val appLang = settings?.language ?: language
            val strings = LocalizedStrings.get(appLang)
            val modelPath = settings?.whisperModelPath.orEmpty()

            _uiState.update {
                it.copy(
                    isGeneratingSubtitles = true,
                    subtitleGenerationProgress = 0.04f,
                    targetSubtitleLanguage = language,
                    subtitleStageMessage = WhisperSttEngine.formatWhisperStageMessage(WhisperStage.DECODING_AUDIO, strings),
                    subtitleErrorMessage = null,
                    whisperSrtSavedMessage = null
                )
            }

            val mediaUri = if (video.filePath.startsWith("content://") || video.filePath.startsWith("file://")) {
                Uri.parse(video.filePath)
            } else {
                Uri.fromFile(java.io.File(video.filePath))
            }

            val result = WhisperSttEngine.transcribeAudioFile(
                context = app,
                mediaUri = mediaUri,
                mediaId = video.id,
                displayTitle = video.title,
                preferredModelPath = modelPath,
                languageHint = appLang,
                targetTranslationLanguage = if (autoTranslate) language else null,
                onProgress = { progress ->
                    _uiState.update { it.copy(subtitleGenerationProgress = progress) }
                },
                onStageChange = { stage ->
                    val label = WhisperSttEngine.formatWhisperStageMessage(stage, strings)
                    _uiState.update { it.copy(subtitleStageMessage = label) }
                }
            )

            result.onSuccess { srtResult ->
                _uiState.update {
                    it.copy(
                        subtitleCues = srtResult.cues,
                        isAutoSubtitlesEnabled = true,
                        isSubtitlesEnabled = true,
                        loadedExternalSubtitleName = srtResult.fileName,
                        isGeneratingSubtitles = false,
                        subtitleGenerationProgress = 1f,
                        subtitleStageMessage = "",
                        whisperSrtSavedMessage = String.format(strings.whisperSrtSavedToastFormat, srtResult.fileName)
                    )
                }
            }.onFailure { err ->
                val message = when (err) {
                    is WhisperModelNotInstalledException -> strings.whisperModelRequiredNotice
                    is WhisperNoSpeechDetectedException -> strings.whisperNoSpeechDetectedNotice
                    else -> err.localizedMessage ?: strings.subtitlesFailed
                }
                _uiState.update {
                    it.copy(
                        isGeneratingSubtitles = false,
                        subtitleGenerationProgress = 0f,
                        subtitleStageMessage = "",
                        subtitleErrorMessage = message
                    )
                }
            }
        }
    }

    fun clearSubtitleMessages() {
        _uiState.update { it.copy(subtitleErrorMessage = null, whisperSrtSavedMessage = null) }
    }

    fun toggleAutoSubtitles(defaultLanguage: AppLanguage = AppLanguage.RUSSIAN) {
        val current = _uiState.value
        if (!current.isAutoSubtitlesEnabled) {
            if (current.subtitleCues.isEmpty()) {
                generateAutoSubtitles(defaultLanguage)
            } else {
                _uiState.update { it.copy(isAutoSubtitlesEnabled = true) }
            }
        } else {
            _uiState.update { it.copy(isAutoSubtitlesEnabled = false, activeSubtitleCue = null) }
        }
    }

    fun setAutoTranslateSubtitles(enabled: Boolean) {
        _uiState.update { it.copy(isAutoTranslateSubtitles = enabled) }
    }

    fun setTargetSubtitleLanguage(language: AppLanguage) {
        _uiState.update { it.copy(targetSubtitleLanguage = language) }
    }

    fun toggleControlsLock() {
        _uiState.update { it.copy(isControlsLocked = !it.isControlsLocked) }
    }

    private fun stopTicker() {
        progressTicker?.let { handler.removeCallbacks(it) }
        progressTicker = null
    }

    override fun onCleared() {
        super.onCleared()
        subtitleJob?.cancel()
        stopTicker()
        saveCurrentPosition()
        player.release()
    }

    fun setPlaybackSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun setVideoOrientation(orientation: String) {
        _uiState.update { it.copy(videoOrientation = orientation) }
    }

    fun setVideoQuality(quality: String) {
        _uiState.update { it.copy(videoQuality = quality) }
        val maxRes = when (quality) {
            "480p" -> 480
            "720p" -> 720
            "1080p" -> 1080
            "4K" -> 2160
            else -> Int.MAX_VALUE
        }
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setMaxVideoSize(Int.MAX_VALUE, maxRes)
            .build()
    }

    fun setSubtitleTrack(trackName: String?) {
        _uiState.update { it.copy(selectedSubtitleTrack = trackName) }
        val builder = player.trackSelectionParameters.buildUpon()
        if (trackName == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setPreferredTextLanguage(trackName)
        }
        player.trackSelectionParameters = builder.build()
    }

    fun setAudioTrack(trackName: String?) {
        _uiState.update { it.copy(selectedAudioTrack = trackName) }
        if (trackName != null) {
            player.trackSelectionParameters = player.trackSelectionParameters
                .buildUpon()
                .setPreferredAudioLanguage(trackName)
                .build()
        }
    }

    fun loadExternalSubtitle(uri: Uri, displayName: String? = null) {
        try {
            val current = player.currentMediaItem ?: return
            val currentPos = player.currentPosition
            val wasPlaying = player.isPlaying

            val uriStr = uri.toString().lowercase()
            val mimeType = if (uriStr.endsWith(".ass") || uriStr.endsWith(".ssa")) {
                androidx.media3.common.MimeTypes.TEXT_SSA
            } else {
                androidx.media3.common.MimeTypes.APPLICATION_SUBRIP
            }

            val defaultSubLabel = LocalizedStrings.get(activeAppLanguage).externalSubtitleDefault
            val resolvedLabel = displayName ?: defaultSubLabel
            val subConfig = MediaItem.SubtitleConfiguration.Builder(uri)
                .setMimeType(mimeType)
                .setLanguage("und")
                .setLabel(resolvedLabel)
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()

            val updatedItem = current.buildUpon()
                .setSubtitleConfigurations(listOf(subConfig))
                .build()

            player.setMediaItem(updatedItem, currentPos)
            player.prepare()
            if (wasPlaying) {
                player.play()
            }

            _uiState.update {
                it.copy(
                    isSubtitlesEnabled = true,
                    loadedExternalSubtitleName = resolvedLabel
                )
            }
            setSubtitlesEnabled(true)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun toggleSubtitles() {
        val next = !_uiState.value.isSubtitlesEnabled
        setSubtitlesEnabled(next)
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isSubtitlesEnabled = enabled) }
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
            .build()
    }

    fun toggleOrientation() {
        _uiState.update { it.copy(isLandscapeOrientation = !it.isLandscapeOrientation) }
    }
}
