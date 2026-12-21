package com.example.presentation.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cue.CueSheetParser
import com.example.data.cue.parse
import com.example.data.engine.LiquidAudioEngine
import com.example.data.local.AppDatabase
import com.example.data.preferences.PlayerPreferences
import com.example.data.repository.AudioPinRepository
import com.example.data.repository.AudioRepositoryImpl
import com.example.data.repository.ProfileRepository
import com.example.data.scanner.AudioScanner
import com.example.domain.audio.BuiltInEqualizerPresets
import com.example.domain.audio.EqualizerSpec
import com.example.domain.model.*
import com.example.service.FloatingBubbleManager
import com.example.presentation.localization.AppStrings
import com.example.presentation.localization.LocalizedStrings
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import com.example.data.engine.LiquidMediaService
import com.example.data.preferences.PlayerSettings
import com.example.service.PlaybackService
import com.example.data.engine.AcousticCocoonGenerator
import com.example.data.engine.AmbientMaskingManager
import com.example.data.security.AurionyxCryptoManager
import com.example.data.local.entity.RadioStationEntity
import com.example.data.stt.SrtSubtitleWriter
import com.example.data.stt.WhisperModelManager
import com.example.data.stt.WhisperModelNotInstalledException
import com.example.data.stt.WhisperModelState
import com.example.data.stt.WhisperNoSpeechDetectedException
import com.example.data.stt.WhisperStage
import com.example.data.stt.WhisperSttEngine
import com.example.data.subtitles.SubtitleCue
import com.example.data.translate.OfflineTranslator
import com.example.util.ExportResult
import com.example.util.ProfileBackupManager
import com.example.util.ConversionException
import com.example.util.FlacConverter
import com.example.util.RadioStreamMediaHelper
import com.example.util.StorageFullException
import com.example.domain.performance.DevicePerformanceResolver
import com.example.domain.performance.GraphicsPerformanceMode
import com.example.domain.performance.resolve
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream

data class BatchConversionItem(
    val id: String,
    val title: String,
    val sourceUri: String,
    val sourceFormat: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val isVideo: Boolean = false,
    val track: Track? = null,
    val customFormat: AudioExportFormat? = null,
    val customBitrateKbps: Int? = null,
    val deleteOriginal: Boolean = false
)

data class FlacConversionUiState(
    val track: Track? = null,
    val isConfiguring: Boolean = false,
    val selectedFormat: AudioExportFormat = AudioExportFormat.FLAC,
    val selectedBitrateKbps: Int = 320,
    val deleteOriginal: Boolean = false,
    val isConverting: Boolean = false,
    val trackTitle: String = "",
    val progressPercent: Int = 0,
    val errorMessage: String? = null,
    val isStorageWarning: Boolean = false,
    val completedFileName: String? = null,
    val completedFormat: AudioExportFormat? = null,
    val originalDeleted: Boolean = false,
    val isBatchMode: Boolean = false,
    val batchItems: List<BatchConversionItem> = emptyList(),
    val unifiedFormatForAll: Boolean = true,
    val currentBatchIndex: Int = 0,
    val totalBatchCount: Int = 0,
    val completedBatchCount: Int = 0
)

data class TrackWhisperSrtUiState(
    val trackTitle: String = "",
    val isGenerating: Boolean = false,
    val progress: Float = 0f,
    val stageMessage: String = "",
    val savedFileName: String? = null,
    val cues: List<SubtitleCue> = emptyList(),
    val errorMessage: String? = null
)

data class PlayerUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.85f,
    val speed: Float = 1.0f,
    val pitchSemitones: Float = 0.0f,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isShuffle: Boolean = false,
    val theme: AppTheme = AppTheme.WATER_ON_SAND,
    val language: AppLanguage = AppLanguage.RUSSIAN,
    val visualizerMode: VisualizerMode = VisualizerMode.LIQUID_WAVE,
    val spectrumAmplitudes: List<Float> = List(20) { 0.1f },
    val equalizerPreset: String = "Aurionyx Liquid Master",
    val equalizerGains: List<Float> = EqualizerSpec.flatGains(),
    val preampDb: Float = 0f,
    val bassBoost: Int = 20,
    val virtualizer: Int = 15,
    val replayGain: Boolean = true,
    val crossfadeSeconds: Int = 3,
    val sleepTimerSecondsLeft: Int? = null,
    val isScanning: Boolean = false,
    val scanMessage: String? = null,
    val searchQuery: String = "",
    val sortMode: SortMode = SortMode.TITLE_ASC,
    val isFullPlayerOpen: Boolean = false,
    val isLiquidBackgroundEnabled: Boolean = true,
    val isAudioReactiveEnabled: Boolean = true,
    // Folder navigation
    val selectedFolder: String? = null,
    val isFolderViewMode: Boolean = false,
    // Playlist navigation
    val selectedPlaylist: Playlist? = null,
    // Lifecycle & Safety
    val isPermissionGranted: Boolean = true,
    val isAppInitialized: Boolean = false,
    val initErrorMessage: String? = null,
    val userProfile: UserProfile = UserProfile(),
    val flacConversionState: FlacConversionUiState? = null,
    val clarityMode: Boolean = false,
    val autoDownloadCovers: Boolean = true,
    val isCoverDownloading: Boolean = false,
    val bubbleSettings: BubbleSettings = BubbleSettings(),
    val uiStyle: UiStyle = UiStyle.LIQUID_GLASS,
    val limiterEnabled: Boolean = true,
    val exciterEnabled: Boolean = true,
    val stereoWidenerEnabled: Boolean = false,
    val noiseSuppressorEnabled: Boolean = false,
    val isNoiseSuppressorAvailable: Boolean = false,
    val isNoiseSuppressorAttached: Boolean = false,
    val softwareNoiseReductionLevel: Float = 0.0f,
    val float32EngineEnabled: Boolean = true,
    val studioDrcEnabled: Boolean = true,
    val ambientMaskingEnabled: Boolean = false,
    val ambientDbLevel: Int = 32,
    val acousticCocoonEnabled: Boolean = false,
    val acousticCocoonVolume: Float = 0.28f,
    val pinLockEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val hasPinConfigured: Boolean = false,
    val biometricMode: BiometricAuthMode = BiometricAuthMode.AUTO,
    val sensorPlacement: FingerprintSensorPlacement = FingerprintSensorPlacement.UNDER_DISPLAY,
    val pinLockoutUntilMs: Long = 0L,
    val isSecurityLoaded: Boolean = false,
    val suppressedSmartPlaylists: Set<String> = emptySet(),
    val restoredDestination: AppDestination = AppDestination.LIBRARY,
    val restoredFolderView: Boolean = false,
    val restoredSelectedFolder: String? = null,
    val whisperModelState: WhisperModelState = WhisperModelState.NotInstalled,
    val whisperModelPath: String = "",
    val downloadedTranslationLanguages: Set<AppLanguage> = emptySet(),
    val typewriterAnimationEnabled: Boolean = true,
    val advancedModeEnabled: Boolean = false,
    val graphicsPerformanceMode: GraphicsPerformanceMode = GraphicsPerformanceMode.AUTO,
    val activeEqSettingsSubTab: com.example.presentation.screens.EqSettingsSubTab = com.example.presentation.screens.EqSettingsSubTab.SETTINGS,
    val whisperSrtUiState: TrackWhisperSrtUiState? = null,
    val currentTrackSrtCues: List<SubtitleCue> = emptyList()
)

class PlayerViewModel(private val app: Application) : AndroidViewModel(app) {

    private val db by lazy { AppDatabase.getInstance(app) }
    private val scanner by lazy { AudioScanner(app) }
    private val repository by lazy {
        AudioRepositoryImpl(
            trackDao = db.trackDao(),
            playlistDao = db.playlistDao(),
            scanner = scanner
        )
    }
    private val audioPinRepository by lazy { AudioPinRepository(db.audioPinDao()) }
    private val preferences by lazy { PlayerPreferences(app) }
    private val autoCoverManager by lazy { com.example.data.cover.AutoCoverArtManager(app, db.trackDao()) }
    val profileRepository by lazy { ProfileRepository(app, db.userProfileDao()) }
    val engine: LiquidAudioEngine by lazy { LiquidAudioEngine.getInstance(app) }
    val visualizerState by lazy { engine.visualizerState }
    val spectrumAmplitudesFlow: StateFlow<List<Float>> by lazy { engine.spectrumAmplitudes }
    val playbackPositionMsFlow: StateFlow<Long> by lazy { engine.currentPositionMs }
    private val ambientMaskingManager by lazy { AmbientMaskingManager(app) }
    private val acousticCocoonGenerator by lazy { AcousticCocoonGenerator() }
    private var autoCoverJob: Job? = null
    private val attemptedAutoCoverIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    @Volatile
    private var currentPinHash: String = ""
    @Volatile
    private var currentPinSalt: String = ""
    @Volatile
    private var hasAppliedStartupSettings = false
    @Volatile
    private var hasRestoredPlaybackState = false
    @Volatile
    private var lastSavedTickPosMs = -1L
    private var lastAppliedEngineConfig: PlayerSettings? = null
    private var exoPlayerListener: androidx.media3.common.Player.Listener? = null

    private var boundService: LiquidMediaService? = null
    private var isServiceBound = false
    private val playbackServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? LiquidMediaService.LocalBinder
            boundService = binder?.getService()
            isServiceBound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            boundService = null
            isServiceBound = false
        }
    }

    private fun ensurePlaybackServiceBound(startForeground: Boolean) {
        try {
            val intent = Intent(app, PlaybackService::class.java)
            if (startForeground) {
                PlaybackService.start(app)
            }
            if (!isServiceBound) {
                val flags = if (startForeground) Context.BIND_AUTO_CREATE else 0
                app.bindService(intent, playbackServiceConnection, flags)
            }
        } catch (e: Exception) {
            Log.e("Aurionyx", "Failed to bind PlaybackService", e)
        }
    }

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    // 1. All real tracks in device library
    val allTracks: StateFlow<List<Track>> = repository.getAllTracks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 2. Playlists
    val playlists: StateFlow<List<Playlist>> = repository.getPlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Available Genres from Room library
    val availableGenres: StateFlow<List<String>> = repository.getAvailableGenres()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 3. Tracks for currently opened playlist (supports both Smart and Regular Playlists)
    private val _selectedPlaylist = MutableStateFlow<Playlist?>(null)
    val playlistTracks: StateFlow<List<Track>> = _selectedPlaylist
        .flatMapLatest { playlist ->
            if (playlist != null) repository.getTracksForPlaylist(playlist) else flowOf(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 4. Audio Pins
    val allAudioPins: StateFlow<List<AudioPin>> = audioPinRepository.getAllPins()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentTrackPins: StateFlow<List<AudioPin>> = _uiState
        .map { it.currentTrack?.id }
        .distinctUntilChanged()
        .flatMapLatest { trackId ->
            if (trackId != null) audioPinRepository.getPinsForTrack(trackId) else flowOf(emptyList())
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // 5. Persisted Internet Radio Stations
    val radioStations: StateFlow<List<RadioStation>> = db.radioStationDao().getAllStations()
        .map { entities -> entities.map { it.toDomain() } }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Localized Strings
    val strings: StateFlow<AppStrings> = _uiState
        .map { LocalizedStrings.get(it.language) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LocalizedStrings.get(AppLanguage.RUSSIAN))

    private fun s(): AppStrings = LocalizedStrings.get(_uiState.value.language)

    // 10-band ISO Equalizer Presets
    private val _customPresets = MutableStateFlow<List<EqualizerPreset>>(emptyList())
    val customPresets: StateFlow<List<EqualizerPreset>> = _customPresets.asStateFlow()

    val customMusicFolders: StateFlow<Set<String>> = preferences.settingsFlow
        .map { it.customMusicFolders }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val builtInEqualizerPresets = BuiltInEqualizerPresets.all

    init {
        try {
            viewModelScope.launch {
                preferences.customEqualizerPresetsFlow.collect { savedPresets ->
                    _customPresets.value = savedPresets
                }
            }

            // Initialize engine & noise suppressor availability off the main thread
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val nsAvailable = engine.noiseSuppressorManager.checkDeviceAvailability()
                    _uiState.update { it.copy(isNoiseSuppressorAvailable = nsAvailable) }
                } catch (t: Throwable) {
                    Log.w("Aurionyx", "Background NoiseSuppressor check skipped: ${t.message}")
                }
            }

            viewModelScope.launch {
                engine.isNoiseSuppressorAvailable.collect { available ->
                    _uiState.update { it.copy(isNoiseSuppressorAvailable = available) }
                }
            }
            viewModelScope.launch {
                engine.isNoiseSuppressorAttached.collect { attached ->
                    _uiState.update { it.copy(isNoiseSuppressorAttached = attached) }
                }
            }

            viewModelScope.launch {
                ambientMaskingManager.ambientDb.collect { dbVal ->
                    _uiState.update { it.copy(ambientDbLevel = dbVal.toInt()) }
                }
            }

            viewModelScope.launch {
                WhisperModelManager.state.collect { modelState ->
                    _uiState.update { it.copy(whisperModelState = modelState) }
                }
            }

            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    val downloaded = OfflineTranslator.getDownloadedLanguages()
                    _uiState.update { it.copy(downloadedTranslationLanguages = downloaded) }
                }
            }

            // Restore user preferences cleanly on background IO dispatcher
            viewModelScope.launch {
                preferences.settingsFlow
                    .catch { t ->
                        Log.e("Aurionyx", "Error reading settingsFlow", t)
                    }
                    .collectLatest { settings ->
                        val safeSpeed = (if (settings.speed.isFinite()) settings.speed else 1.0f).coerceIn(0.25f, 3.0f)
                        val safePitch = (if (settings.pitch.isFinite()) settings.pitch else 0.0f).coerceIn(-12.0f, 12.0f)
                        currentPinHash = settings.pinHash
                        currentPinSalt = settings.pinSalt
                        val isFirstLoad = !hasAppliedStartupSettings
                        hasAppliedStartupSettings = true

                        _uiState.update { current ->
                            current.copy(
                                volume = settings.volume,
                                speed = safeSpeed,
                                pitchSemitones = safePitch,
                                repeatMode = settings.repeatMode,
                                isShuffle = settings.isShuffle,
                                theme = settings.theme,
                                language = settings.language,
                                visualizerMode = settings.visualizerMode,
                                isLiquidBackgroundEnabled = settings.isLiquidBackgroundEnabled,
                                isAudioReactiveEnabled = settings.isAudioReactiveEnabled,
                                equalizerPreset = settings.equalizerPreset,
                                equalizerGains = settings.equalizerGains,
                                preampDb = settings.preampDb,
                                bassBoost = settings.bassBoost,
                                virtualizer = settings.virtualizer,
                                replayGain = settings.replayGainEnabled,
                                crossfadeSeconds = settings.crossfadeSeconds,
                                clarityMode = settings.clarityMode,
                                autoDownloadCovers = settings.autoDownloadCovers,
                                userProfile = settings.userProfile.copy(
                                    noiseSuppressorEnabled = settings.noiseSuppressorEnabled
                                ),
                                bubbleSettings = settings.bubbleSettings,
                                uiStyle = settings.uiStyle,
                                limiterEnabled = settings.limiterEnabled,
                                exciterEnabled = settings.exciterEnabled,
                                stereoWidenerEnabled = settings.stereoWidenerEnabled,
                                noiseSuppressorEnabled = settings.noiseSuppressorEnabled,
                                softwareNoiseReductionLevel = settings.softwareNoiseReductionLevel,
                                float32EngineEnabled = settings.float32EngineEnabled,
                                studioDrcEnabled = settings.studioDrcEnabled,
                                ambientMaskingEnabled = settings.ambientMaskingEnabled,
                                acousticCocoonEnabled = settings.acousticCocoonEnabled,
                                acousticCocoonVolume = settings.acousticCocoonVolume,
                                pinLockEnabled = settings.pinLockEnabled && settings.pinHash.isNotBlank(),
                                biometricLockEnabled = settings.biometricLockEnabled,
                                hasPinConfigured = settings.pinHash.isNotBlank() && settings.pinSalt.isNotBlank(),
                                biometricMode = settings.biometricMode,
                                sensorPlacement = settings.sensorPlacement,
                                pinLockoutUntilMs = settings.pinLockoutUntilMs,
                                isSecurityLoaded = true,
                                suppressedSmartPlaylists = settings.suppressedSmartPlaylists,
                                restoredDestination = if (isFirstLoad) settings.lastDestination else current.restoredDestination,
                                restoredFolderView = if (isFirstLoad) settings.lastIsFolderViewMode else current.restoredFolderView,
                                restoredSelectedFolder = if (isFirstLoad) settings.lastSelectedFolder else current.restoredSelectedFolder,
                                isFolderViewMode = if (isFirstLoad) settings.lastIsFolderViewMode else current.isFolderViewMode,
                                selectedFolder = if (isFirstLoad) settings.lastSelectedFolder else current.selectedFolder,
                                whisperModelPath = settings.whisperModelPath,
                                typewriterAnimationEnabled = settings.typewriterAnimationEnabled,
                                advancedModeEnabled = settings.imeAdvancedModeEnabled,
                                graphicsPerformanceMode = settings.graphicsPerformanceMode
                            )
                        }
                        runCatching {
                            val perfProfile = DevicePerformanceResolver.resolve(app, settings.graphicsPerformanceMode)
                            engine.setVisualizerTargetFps(perfProfile.shaderTargetFps)
                        }

                        if (isFirstLoad) {
                            viewModelScope.launch(Dispatchers.IO) {
                                WhisperModelManager.inspectInstalledModel(app, settings.whisperModelPath)
                                try {
                                    repository.ensureDefaultSmartPlaylists(settings.suppressedSmartPlaylists)
                                } catch (e: Exception) {
                                    Log.e("Aurionyx", "Failed to initialize default smart playlists", e)
                                }
                            }
                        }

                        val engineConfigKey = settings.copy(
                            lastTrackId = "",
                            lastPositionMs = 0L,
                            lastQueueTrackIds = emptyList(),
                            lastDestination = AppDestination.LIBRARY,
                            lastSelectedFolder = null,
                            lastIsFolderViewMode = false
                        )
                        val shouldApplyEngineSettings = (lastAppliedEngineConfig != engineConfigKey)
                        if (shouldApplyEngineSettings) {
                            lastAppliedEngineConfig = engineConfigKey
                            try {
                                FloatingBubbleManager.sync(getApplication(), settings.bubbleSettings, engine.isPlaying.value)
                            } catch (t: Throwable) {
                                Log.w("Aurionyx", "FloatingBubbleManager sync error: ${t.message}")
                            }
                            try {
                                engine.setVolume(settings.volume)
                                engine.setSpeedAndPitch(safeSpeed, safePitch)
                                engine.setClarityMode(settings.clarityMode)
                                engine.setPreampDb(settings.preampDb)
                                engine.applyEqualizerGains(settings.equalizerGains)
                                engine.setBassBoost(settings.bassBoost)
                                engine.setVirtualizer(settings.virtualizer)
                                engine.replayGainEnabled = settings.replayGainEnabled
                                engine.crossfadeSeconds = settings.crossfadeSeconds
                                engine.setLimiterEnabled(settings.limiterEnabled)
                                engine.setHarmonicExciterEnabled(settings.exciterEnabled)
                                engine.setStereoWidenerEnabled(settings.stereoWidenerEnabled)
                                engine.setNoiseSuppressorEnabled(settings.noiseSuppressorEnabled)
                                engine.setSoftwareNoiseReductionLevel(settings.softwareNoiseReductionLevel)
                                engine.setFloat32EngineEnabled(settings.float32EngineEnabled)
                                engine.setStudioDrcEnabled(settings.studioDrcEnabled)
                            } catch (t: Throwable) {
                                Log.e("Aurionyx", "Error applying engine settings", t)
                            }

                            if (settings.acousticCocoonEnabled) {
                                acousticCocoonGenerator.start(settings.acousticCocoonVolume)
                            } else {
                                acousticCocoonGenerator.stop()
                            }

                            if (settings.ambientMaskingEnabled && ambientMaskingManager.hasRecordPermission()) {
                                ambientMaskingManager.start { gainBoost, bassDelta ->
                                    engine.setAmbientMaskingAdjustment(gainBoost, bassDelta)
                                }
                            } else if (!settings.ambientMaskingEnabled) {
                                ambientMaskingManager.stop { gainBoost, bassDelta ->
                                    engine.setAmbientMaskingAdjustment(gainBoost, bassDelta)
                                }
                            }
                        }
                    }
            }

            // Restore last track, queue & seek position + run auto-cover search off UI thread
            viewModelScope.launch {
                allTracks.collect { tracks ->
                    if (!hasRestoredPlaybackState && tracks.isNotEmpty()) {
                        hasRestoredPlaybackState = true
                        val activeEngineTrack = engine.currentPlayingTrack
                        if (activeEngineTrack != null) {
                            val savedQueueIds = withContext(Dispatchers.IO) {
                                runCatching { preferences.settingsFlow.firstOrNull()?.lastQueueTrackIds }.getOrNull().orEmpty()
                            }
                            val byId = tracks.associateBy { it.id }
                            val restoredQueue = savedQueueIds.mapNotNull { byId[it] }.ifEmpty { tracks }
                            val idx = restoredQueue.indexOfFirst { it.id == activeEngineTrack.id }.coerceAtLeast(0)
                            _uiState.update { current ->
                                current.copy(
                                    currentTrack = activeEngineTrack,
                                    queue = if (current.queue.isEmpty()) restoredQueue else current.queue,
                                    queueIndex = if (current.queue.isEmpty()) idx else current.queueIndex
                                )
                            }
                        } else {
                            withContext(Dispatchers.IO) {
                                try {
                                    val saved = preferences.settingsFlow.firstOrNull()
                                    if (saved != null && saved.lastTrackId.isNotBlank() && _uiState.value.currentTrack == null) {
                                        val byId = tracks.associateBy { it.id }
                                        val restoredQueue = saved.lastQueueTrackIds
                                            .mapNotNull { byId[it] }
                                            .ifEmpty { tracks }
                                        val targetTrack = byId[saved.lastTrackId]
                                        if (targetTrack != null) {
                                            val idx = restoredQueue.indexOfFirst { it.id == targetTrack.id }.coerceAtLeast(0)
                                            val safePos = saved.lastPositionMs.coerceIn(0L, targetTrack.durationMs.coerceAtLeast(0L))
                                            _uiState.update {
                                                it.copy(
                                                    currentTrack = targetTrack,
                                                    queue = restoredQueue,
                                                    queueIndex = idx,
                                                    currentPositionMs = safePos,
                                                    durationMs = targetTrack.durationMs
                                                )
                                            }
                                            withContext(Dispatchers.Main) {
                                                if (engine.currentPlayingTrack == null) {
                                                    engine.prepareTrackPaused(targetTrack, safePos)
                                                }
                                            }
                                        }
                                    }
                                } catch (t: Throwable) {
                                    Log.w("Aurionyx", "Restore playback state skipped cleanly: ${t.message}")
                                }
                            }
                        }
                    }

                    if (_uiState.value.autoDownloadCovers && tracks.isNotEmpty()) {
                        val missing = tracks.filter {
                            it.albumArtUri.isNullOrEmpty() && !attemptedAutoCoverIds.contains(it.id)
                        }.take(8)
                        if (missing.isNotEmpty() && autoCoverJob?.isActive != true) {
                            autoCoverJob = viewModelScope.launch(Dispatchers.IO) {
                                for (track in missing) {
                                    if (!_uiState.value.autoDownloadCovers) break
                                    attemptedAutoCoverIds.add(track.id)
                                    try {
                                        autoCoverManager.searchAndDownloadCover(track)
                                    } catch (_: Exception) {}
                                }
                            }
                        }
                    } else if (!_uiState.value.autoDownloadCovers) {
                        autoCoverJob?.cancel()
                    }
                }
            }

            // Engine listeners
            viewModelScope.launch {
                engine.currentTrackFlow.collect { activeTrack ->
                    if (activeTrack != null) {
                        _uiState.update { current ->
                            val idx = current.queue.indexOfFirst { it.id == activeTrack.id }
                            current.copy(
                                currentTrack = activeTrack,
                                queueIndex = if (idx >= 0) idx else current.queueIndex,
                                durationMs = activeTrack.durationMs.takeIf { it > 0 } ?: current.durationMs
                            )
                        }
                    }
                }
            }

            viewModelScope.launch {
                engine.isPlaying.collect { playing ->
                    val latestPos = engine.currentPositionMs.value
                    _uiState.update {
                        it.copy(
                            isPlaying = playing,
                            currentPositionMs = if (!playing) latestPos else it.currentPositionMs
                        )
                    }
                    FloatingBubbleManager.sync(getApplication(), _uiState.value.bubbleSettings, playing)
                    val tr = _uiState.value.currentTrack
                    if (!playing && tr != null) {
                        viewModelScope.launch(Dispatchers.IO) {
                            preferences.updateLastPlayback(tr.id, latestPos)
                        }
                    }
                }
            }

            viewModelScope.launch {
                engine.durationMs.collect { dur ->
                    if (_uiState.value.durationMs != dur) {
                        _uiState.update { it.copy(durationMs = dur) }
                    }
                }
            }

            // Checkpoint playback position cleanly without firing per-second root UIState recompositions
            viewModelScope.launch {
                engine.isPlaying.collectLatest { playing ->
                    if (!playing) return@collectLatest
                    var ticks = 0
                    while (true) {
                        delay(1000L)
                        ticks++
                        val raw = engine.rawExoPlayer
                        val isPlayingNow = raw.isPlaying
                        val pos = raw.currentPosition
                        val dur = raw.duration
                        val isLiveRadio = _uiState.value.currentTrack?.isRadioStream == true ||
                            runCatching { raw.isCurrentMediaItemLive }.getOrDefault(false)
                        val targetDur = if (isLiveRadio) 0L else if (dur > 0) dur else _uiState.value.durationMs
                        if (isPlayingNow != _uiState.value.isPlaying || targetDur != _uiState.value.durationMs) {
                            _uiState.update { current ->
                                current.copy(
                                    isPlaying = isPlayingNow,
                                    durationMs = targetDur
                                )
                            }
                        }
                        if ((isPlayingNow || _uiState.value.isPlaying) &&
                            !isLiveRadio && ticks % 3 == 0 && pos >= 0 && kotlin.math.abs(pos - lastSavedTickPosMs) > 1000L
                        ) {
                            lastSavedTickPosMs = pos
                            _uiState.value.currentTrack?.let { tr ->
                                launch(Dispatchers.IO) {
                                    preferences.updateLastPlayback(tr.id, pos)
                                }
                            }
                        }
                    }
                }
            }

            val listener = object : androidx.media3.common.Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _uiState.update { it.copy(isPlaying = isPlaying) }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    val raw = engine.rawExoPlayer
                    val isLiveRadio = _uiState.value.currentTrack?.isRadioStream == true ||
                        runCatching { raw.isCurrentMediaItemLive }.getOrDefault(false)
                    val dur = raw.duration
                    if (isLiveRadio) {
                        _uiState.update { it.copy(durationMs = 0L) }
                    } else if (dur > 0) {
                        _uiState.update { it.copy(durationMs = dur) }
                    }
                }

                override fun onPositionDiscontinuity(
                    oldPosition: androidx.media3.common.Player.PositionInfo,
                    newPosition: androidx.media3.common.Player.PositionInfo,
                    reason: Int
                ) {
                    val pos = engine.rawExoPlayer.currentPosition
                    if (pos >= 0) {
                        _uiState.update { it.copy(currentPositionMs = pos) }
                    }
                }
            }
            exoPlayerListener = listener
            engine.rawExoPlayer.addListener(listener)

            viewModelScope.launch {
                engine.isBuffering.collect { buffering ->
                    _uiState.update { it.copy(isBuffering = buffering) }
                }
            }

            viewModelScope.launch {
                engine.sleepTimerSecondsLeft.collect { left ->
                    _uiState.update { it.copy(sleepTimerSecondsLeft = left) }
                }
            }

            engine.onTrackCompleted = {
                handleTrackCompletion()
            }

            engine.onPlayNext = {
                playNext()
            }

            engine.onPlayPrevious = {
                playPrevious()
            }

            engine.onTrackError = { errorMsg ->
                Log.e("Aurionyx", "Audio playback error: $errorMsg")
                _uiState.update { it.copy(scanMessage = errorMsg) }
                // If there are other tracks in the queue, skip to next after a brief delay
                if (_uiState.value.queue.size > 1) {
                    viewModelScope.launch {
                        delay(1200L)
                        playNext()
                    }
                }
            }

            viewModelScope.launch(Dispatchers.IO) {
                try {
                    repository.cleanUpMissingTracks()
                } catch (e: Exception) {
                    Log.e("Aurionyx", "Failed initial missing tracks cleanup", e)
                }
                try {
                    val existingStations = db.radioStationDao().getAllStations().firstOrNull()
                    if (existingStations.isNullOrEmpty()) {
                        val defaults = RadioStreamMediaHelper.buildDefaultStations(s())
                            .map { RadioStationEntity.fromDomain(it) }
                        db.radioStationDao().insertStations(defaults)
                    }
                } catch (e: Exception) {
                    Log.w("Aurionyx", "Radio stations seed warning: ${e.message}")
                }
            }

            reconnectToPlaybackSession()
            _uiState.update { it.copy(isAppInitialized = true) }
        } catch (e: Exception) {
            Log.e("Aurionyx", "Error in PlayerViewModel initialization", e)
            _uiState.update {
                it.copy(
                    isAppInitialized = true,
                    initErrorMessage = "${s().initErrorPrefix}${e.localizedMessage ?: s().errorUnknown}"
                )
            }
        }
    }

    /**
     * Re-binds the ViewModel UI state to an already-running LiquidAudioEngine / PlaybackService
     * when MainActivity re-opens from the background without recreating or interrupting ExoPlayer.
     */
    fun reconnectToPlaybackSession() {
        try {
            val activeTrack = engine.currentPlayingTrack
            val isPlayingNow = engine.isPlaying.value || runCatching { engine.rawExoPlayer.isPlaying }.getOrDefault(false)
            val posNow = runCatching { engine.rawExoPlayer.currentPosition }
                .getOrDefault(engine.currentPositionMs.value)
                .coerceAtLeast(0L)
            val durNow = runCatching { engine.rawExoPlayer.duration }
                .getOrDefault(engine.durationMs.value)
                .coerceAtLeast(activeTrack?.durationMs ?: 0L)

            if (activeTrack != null) {
                val tracks = allTracks.value
                _uiState.update { current ->
                    val queueToUse = if (current.queue.isNotEmpty()) current.queue else if (tracks.isNotEmpty()) tracks else listOf(activeTrack)
                    val idx = queueToUse.indexOfFirst { it.id == activeTrack.id }.coerceAtLeast(0)
                    current.copy(
                        currentTrack = activeTrack,
                        queue = queueToUse,
                        queueIndex = idx,
                        isPlaying = isPlayingNow,
                        currentPositionMs = posNow,
                        durationMs = durNow
                    )
                }
                ensurePlaybackServiceBound(startForeground = isPlayingNow)
            }
        } catch (t: Throwable) {
            Log.w("Aurionyx", "Safe reconnectToPlaybackSession warning: ${t.message}")
        }
    }

    fun setPermissionGranted(granted: Boolean) {
        _uiState.update { it.copy(isPermissionGranted = granted) }
        if (granted) {
            scanLocalMedia()
        }
    }

    private fun startTrackOnEngine(track: Track) {
        if (track.isRadioStream) {
            _uiState.update {
                it.copy(
                    durationMs = 0L,
                    currentPositionMs = 0L,
                    isBuffering = true,
                    scanMessage = null
                )
            }
            engine.prepareTrackPaused(track, 0L)
            RadioStreamMediaHelper.playRadioStream(engine.rawExoPlayer, track)
            LiquidMediaService.start(app)
        } else {
            engine.playTrack(track)
        }
    }

    fun playRadioStation(station: RadioStation) {
        val radioTrack = Track(
            id = "radio_${station.id}",
            title = station.name,
            artist = station.genre.ifBlank { s().liveStreamSubtitle },
            album = s().onlineRadioAlbum,
            durationMs = 0L,
            uri = RadioStreamMediaHelper.normalizeStreamUrl(station.streamUrl),
            bitrate = station.bitrate.filter { it.isDigit() }.toIntOrNull() ?: 192,
            format = if (RadioStreamMediaHelper.isHlsStream(station.streamUrl)) "HLS" else "STREAM",
            isRadioStream = true
        )
        val queue = radioStations.value.map { st ->
            Track(
                id = "radio_${st.id}",
                title = st.name,
                artist = st.genre.ifBlank { s().liveStreamSubtitle },
                album = s().onlineRadioAlbum,
                durationMs = 0L,
                uri = RadioStreamMediaHelper.normalizeStreamUrl(st.streamUrl),
                bitrate = st.bitrate.filter { it.isDigit() }.toIntOrNull() ?: 192,
                format = if (RadioStreamMediaHelper.isHlsStream(st.streamUrl)) "HLS" else "STREAM",
                isRadioStream = true
            )
        }.ifEmpty { listOf(radioTrack) }
        playTrack(radioTrack, queue)
    }

    fun addAndPlayRadioStation(name: String, rawUrl: String, genre: String = "") {
        val normalizedUrl = RadioStreamMediaHelper.normalizeStreamUrl(rawUrl)
        if (normalizedUrl.isBlank()) return
        val stationName = name.trim().ifBlank { s().customRadioDefaultName }
        val stationGenre = genre.trim().ifBlank { s().liveStreamSubtitle }
        val bitrateLabel = if (RadioStreamMediaHelper.isHlsStream(normalizedUrl)) "HLS" else "LIVE"
        viewModelScope.launch {
            val insertedId = withContext(Dispatchers.IO) {
                db.radioStationDao().insertStation(
                    RadioStationEntity(
                        name = stationName,
                        streamUrl = normalizedUrl,
                        genre = stationGenre,
                        country = "Custom",
                        bitrate = bitrateLabel,
                        isFavorite = true
                    )
                )
            }
            val savedStation = RadioStation(
                id = insertedId,
                name = stationName,
                streamUrl = normalizedUrl,
                genre = stationGenre,
                country = "Custom",
                bitrate = bitrateLabel,
                isFavorite = true
            )
            playRadioStation(savedStation)
        }
    }

    fun toggleRadioStationFavorite(stationId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { db.radioStationDao().toggleFavorite(stationId) }
        }
    }

    fun deleteRadioStation(stationId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { db.radioStationDao().deleteStation(stationId) }
        }
    }

    fun playTrack(track: Track, newQueue: List<Track> = emptyList()) {
        if (_uiState.value.currentTrack?.id == track.id && !track.isRadioStream) {
            if (!_uiState.value.isPlaying) {
                engine.resume()
            } else {
                engine.seekTo(0)
            }
            return
        }

        val queueToUse = if (newQueue.isNotEmpty()) newQueue else if (_uiState.value.queue.isNotEmpty()) _uiState.value.queue else listOf(track)
        val index = queueToUse.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        _uiState.update {
            it.copy(
                currentTrack = track,
                queue = queueToUse,
                queueIndex = index,
                durationMs = if (track.isRadioStream) 0L else track.durationMs
            )
        }

        ensurePlaybackServiceBound(startForeground = true)
        try {
            startTrackOnEngine(track)
        } catch (e: Exception) {
            Log.e("Aurionyx", "Error starting track playback", e)
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (!track.isRadioStream) {
                    repository.recordPlay(track.id)
                    preferences.updateLastPlayback(track.id, 0L)
                    preferences.updateLastQueue(queueToUse.map { it.id })
                    val attachedSrt = SrtSubtitleWriter.loadAttachedSrtCues(app, track.id)
                    _uiState.update { it.copy(currentTrackSrtCues = attachedSrt?.second.orEmpty()) }
                } else {
                    _uiState.update { it.copy(currentTrackSrtCues = emptyList()) }
                }
            } catch (t: Throwable) {
                Log.e("Aurionyx", "Error saving playback record", t)
            }
        }

        if (_uiState.value.autoDownloadCovers && !track.isRadioStream && track.albumArtUri.isNullOrEmpty()) {
            fetchCoverArtForTrack(track)
        }
    }

    fun pause() {
        try {
            engine.pause()
        } catch (t: Throwable) {
            Log.e("Aurionyx", "Error pausing track playback", t)
        }
    }

    fun togglePlayPause() {
        try {
            val activeTrack = _uiState.value.currentTrack
            if (activeTrack == null) {
                val first = allTracks.value.firstOrNull()
                if (first != null) {
                    playTrack(first, allTracks.value)
                }
                return
            }
            ensurePlaybackServiceBound(startForeground = true)
            if (activeTrack.isRadioStream && !_uiState.value.isPlaying &&
                engine.rawExoPlayer.playbackState == androidx.media3.common.Player.STATE_IDLE
            ) {
                startTrackOnEngine(activeTrack)
            } else {
                engine.togglePlayPause()
            }
        } catch (t: Throwable) {
            Log.e("Aurionyx", "Error toggling play/pause", t)
        }
    }

    fun playNext() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return

        val nextIndex = if (state.isShuffle) {
            state.queue.indices.random()
        } else {
            (state.queueIndex + 1) % state.queue.size
        }

        val nextTrack = state.queue.getOrNull(nextIndex) ?: return
        _uiState.update { it.copy(currentTrack = nextTrack, queueIndex = nextIndex) }
        startTrackOnEngine(nextTrack)

        viewModelScope.launch {
            if (!nextTrack.isRadioStream) {
                repository.recordPlay(nextTrack.id)
                preferences.updateLastPlayback(nextTrack.id, 0L)
            }
        }
    }

    fun playPrevious() {
        val state = _uiState.value
        if (state.queue.isEmpty()) return

        if (state.currentTrack?.isRadioStream != true && state.currentPositionMs > 3000L) {
            seekTo(0L)
            return
        }

        val prevIndex = if (state.queueIndex > 0) state.queueIndex - 1 else state.queue.size - 1
        val prevTrack = state.queue.getOrNull(prevIndex) ?: return

        _uiState.update { it.copy(currentTrack = prevTrack, queueIndex = prevIndex) }
        startTrackOnEngine(prevTrack)

        viewModelScope.launch {
            if (!prevTrack.isRadioStream) {
                repository.recordPlay(prevTrack.id)
                preferences.updateLastPlayback(prevTrack.id, 0L)
            }
        }
    }

    private fun handleTrackCompletion() {
        when (_uiState.value.repeatMode) {
            RepeatMode.ONE -> {
                _uiState.value.currentTrack?.let { startTrackOnEngine(it) }
            }
            RepeatMode.ALL -> {
                playNext()
            }
            RepeatMode.OFF -> {
                if (_uiState.value.queueIndex < _uiState.value.queue.size - 1) {
                    playNext()
                } else {
                    engine.pause()
                }
            }
        }
    }

    fun seekTo(positionMs: Long) {
        engine.seekTo(positionMs)
        _uiState.update { it.copy(currentPositionMs = positionMs) }
        viewModelScope.launch {
            _uiState.value.currentTrack?.let {
                preferences.updateLastPlayback(it.id, positionMs)
            }
        }
    }

    fun setVolume(volume: Float) {
        engine.setVolume(volume)
        _uiState.update { it.copy(volume = volume) }
        viewModelScope.launch {
            preferences.updateVolume(volume)
        }
    }

    fun setSpeed(speed: Float) {
        val safeSpeed = (if (speed.isFinite()) speed else 1.0f).coerceIn(0.25f, 3.0f)
        val safePitch = _uiState.value.pitchSemitones.coerceIn(-12.0f, 12.0f)
        engine.setSpeedAndPitch(safeSpeed, safePitch)
        _uiState.update { it.copy(speed = safeSpeed) }
        viewModelScope.launch {
            preferences.updateSpeedAndPitch(safeSpeed, safePitch)
        }
    }

    fun setPitch(semitones: Float) {
        val safeSemitones = (if (semitones.isFinite()) semitones else 0.0f).coerceIn(-12.0f, 12.0f)
        val safeSpeed = _uiState.value.speed.coerceIn(0.25f, 3.0f)
        engine.setSpeedAndPitch(safeSpeed, safeSemitones)
        _uiState.update { it.copy(pitchSemitones = safeSemitones) }
        viewModelScope.launch {
            preferences.updateSpeedAndPitch(safeSpeed, safeSemitones)
        }
    }

    fun setPitchMultiplier(pitchMultiplier: Float) {
        val safeMult = (if (pitchMultiplier.isFinite()) pitchMultiplier else 1.0f).coerceIn(0.5f, 2.0f)
        val safeSpeed = _uiState.value.speed.coerceIn(0.25f, 3.0f)
        engine.setSpeedAndPitchMultiplier(safeSpeed, safeMult)
        val clampedSemitones = engine.pitchSemitones.coerceIn(-12.0f, 12.0f)
        _uiState.update { it.copy(pitchSemitones = clampedSemitones) }
        viewModelScope.launch {
            preferences.updateSpeedAndPitch(safeSpeed, clampedSemitones)
        }
    }

    fun toggleRepeat() {
        val nextRepeat = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _uiState.update { it.copy(repeatMode = nextRepeat) }
        viewModelScope.launch {
            preferences.updateRepeatShuffle(nextRepeat, _uiState.value.isShuffle)
        }
    }

    fun toggleShuffle() {
        val nextShuffle = !_uiState.value.isShuffle
        _uiState.update { it.copy(isShuffle = nextShuffle) }
        viewModelScope.launch {
            preferences.updateRepeatShuffle(_uiState.value.repeatMode, nextShuffle)
        }
    }

    fun setEqualizerPreset(presetName: String) {
        val allPresets = builtInEqualizerPresets + _customPresets.value
        val preset = allPresets.find {
            it.name.equals(presetName, ignoreCase = true) ||
            ((presetName == "Volume Bass" || presetName == "Объёмный бас") && (it.name == "Volume Bass" || it.name == "Объёмный бас"))
        } ?: return
        val normalizedGains = EqualizerSpec.resampleTo10Bands(preset.gains)
        _uiState.update { it.copy(equalizerPreset = preset.name, equalizerGains = normalizedGains) }
        engine.applyEqualizerGains(normalizedGains)
        viewModelScope.launch {
            preferences.updateEqualizer(preset.name, normalizedGains)
        }
    }

    fun setEqualizerBandGain(bandIndex: Int, gainDb: Float) {
        val gains = EqualizerSpec.resampleTo10Bands(_uiState.value.equalizerGains).toMutableList()
        if (bandIndex in gains.indices) {
            gains[bandIndex] = EqualizerSpec.clampGain(gainDb)
            _uiState.update { it.copy(equalizerPreset = "Custom", equalizerGains = gains) }
            engine.applyEqualizerGains(gains)
            viewModelScope.launch {
                preferences.updateEqualizer("Custom", gains)
            }
        }
    }

    fun setPreampDb(gainDb: Float) {
        val clamped = EqualizerSpec.clampPreamp(gainDb)
        _uiState.update { it.copy(preampDb = clamped) }
        engine.setPreampDb(clamped)
        viewModelScope.launch {
            preferences.updatePreampDb(clamped)
        }
    }

    fun saveCustomPreset(presetName: String, gains: List<Float>) {
        val cleanName = presetName.trim().take(48)
        if (cleanName.isBlank()) return
        val newPreset = EqualizerPreset(
            cleanName,
            EqualizerSpec.resampleTo10Bands(gains.map {
                if (it.isFinite()) EqualizerSpec.clampGain(it) else 0f
            })
        )
        viewModelScope.launch {
            try {
                val merged = (_customPresets.value.filterNot { it.name.equals(cleanName, true) } + newPreset)
                    .takeLast(100)
                preferences.updateCustomEqualizerPresets(merged)
                _customPresets.value = merged
                setEqualizerPreset(cleanName)
            } catch (error: Exception) {
                Log.e("Aurionyx", "Could not save custom equalizer preset", error)
            }
        }
    }

    fun setBassBoost(strengthPercent: Int) {
        _uiState.update { it.copy(bassBoost = strengthPercent) }
        engine.setBassBoost(strengthPercent)
        viewModelScope.launch {
            preferences.updateEffects(strengthPercent, _uiState.value.virtualizer, _uiState.value.replayGain, _uiState.value.crossfadeSeconds)
        }
    }

    fun setVirtualizer(strengthPercent: Int) {
        _uiState.update { it.copy(virtualizer = strengthPercent) }
        engine.setVirtualizer(strengthPercent)
        viewModelScope.launch {
            preferences.updateEffects(_uiState.value.bassBoost, strengthPercent, _uiState.value.replayGain, _uiState.value.crossfadeSeconds)
        }
    }

    fun setReplayGain(enabled: Boolean) {
        _uiState.update { it.copy(replayGain = enabled) }
        engine.replayGainEnabled = enabled
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateEffects(_uiState.value.bassBoost, _uiState.value.virtualizer, enabled, _uiState.value.crossfadeSeconds)
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        _uiState.update { it.copy(crossfadeSeconds = seconds) }
        engine.crossfadeSeconds = seconds
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateEffects(_uiState.value.bassBoost, _uiState.value.virtualizer, _uiState.value.replayGain, seconds)
        }
    }

    fun toggleClarityMode(enabled: Boolean) {
        _uiState.update { it.copy(clarityMode = enabled) }
        engine.setClarityMode(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateClarityMode(enabled)
        }
    }

    fun setUiStyle(style: UiStyle) {
        _uiState.update { it.copy(uiStyle = style) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateUiStyle(style)
        }
    }

    fun setLimiterEnabled(enabled: Boolean) {
        _uiState.update { it.copy(limiterEnabled = enabled) }
        engine.setLimiterEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateLimiterEnabled(enabled)
        }
    }

    fun setHarmonicExciterEnabled(enabled: Boolean) {
        _uiState.update { it.copy(exciterEnabled = enabled) }
        engine.setHarmonicExciterEnabled(enabled)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateExciterEnabled(enabled)
        }
    }

    fun setStereoWidenerEnabled(enabled: Boolean) {
        _uiState.update { it.copy(stereoWidenerEnabled = enabled) }
        try {
            engine.setStereoWidenerEnabled(enabled)
        } catch (t: Throwable) {
            Log.w("Aurionyx", "Error setting stereo widener: ${t.message}")
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateStereoWidenerEnabled(enabled)
        }
    }

    fun setNoiseSuppressorEnabled(enabled: Boolean) {
        val updatedProfile = _uiState.value.userProfile.copy(noiseSuppressorEnabled = enabled)
        _uiState.update {
            it.copy(
                noiseSuppressorEnabled = enabled,
                userProfile = updatedProfile
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                engine.setNoiseSuppressorEnabled(enabled)
            } catch (t: Throwable) {
                Log.w("Aurionyx", "Safe noise suppressor toggle failure: ${t.message}")
            }
            try {
                preferences.updateNoiseSuppressorEnabled(enabled)
            } catch (t: Throwable) {
                Log.w("Aurionyx", "Failed saving noise suppressor preference: ${t.message}")
            }
            try {
                profileRepository.saveProfile(updatedProfile)
            } catch (t: Throwable) {
                Log.w("Aurionyx", "Failed saving noise suppressor to profile: ${t.message}")
            }
        }
    }

    fun setSoftwareNoiseReductionLevel(level: Float) {
        val safe = (if (level.isFinite()) level else 0f).coerceIn(0f, 1f)
        _uiState.update { it.copy(softwareNoiseReductionLevel = safe) }
        try {
            engine.setSoftwareNoiseReductionLevel(safe)
        } catch (_: Throwable) {}
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateSoftwareNoiseReductionLevel(safe)
        }
    }

    fun setFloat32EngineEnabled(enabled: Boolean) {
        _uiState.update { it.copy(float32EngineEnabled = enabled) }
        try {
            engine.setFloat32EngineEnabled(enabled)
        } catch (_: Throwable) {}
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateFloat32EngineEnabled(enabled)
        }
    }

    fun setStudioDrcEnabled(enabled: Boolean) {
        _uiState.update { it.copy(studioDrcEnabled = enabled) }
        try {
            engine.setStudioDrcEnabled(enabled)
        } catch (_: Throwable) {}
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateStudioDrcEnabled(enabled)
        }
    }

    fun setAmbientMaskingEnabled(enabled: Boolean) {
        if (enabled && !ambientMaskingManager.hasRecordPermission()) {
            _uiState.update { it.copy(ambientMaskingEnabled = false) }
            viewModelScope.launch(Dispatchers.IO) {
                preferences.updateAmbientMaskingEnabled(false)
            }
            return
        }
        _uiState.update { it.copy(ambientMaskingEnabled = enabled) }
        if (enabled) {
            ambientMaskingManager.start { gainBoost, bassDelta ->
                engine.setAmbientMaskingAdjustment(gainBoost, bassDelta)
            }
        } else {
            ambientMaskingManager.stop { gainBoost, bassDelta ->
                engine.setAmbientMaskingAdjustment(gainBoost, bassDelta)
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateAmbientMaskingEnabled(enabled)
        }
    }

    fun setAcousticCocoonEnabled(enabled: Boolean) {
        val vol = _uiState.value.acousticCocoonVolume
        _uiState.update { it.copy(acousticCocoonEnabled = enabled) }
        if (enabled) {
            acousticCocoonGenerator.start(vol)
        } else {
            acousticCocoonGenerator.stop()
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateAcousticCocoon(enabled, vol)
        }
    }

    fun setAcousticCocoonVolume(volume: Float) {
        val safeVol = (if (volume.isFinite()) volume else 0.28f).coerceIn(0.05f, 0.85f)
        _uiState.update { it.copy(acousticCocoonVolume = safeVol) }
        acousticCocoonGenerator.setVolume(safeVol)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateAcousticCocoon(_uiState.value.acousticCocoonEnabled, safeVol)
        }
    }

    // --- Security, App Lock & Lockout ---

    fun setPinLockCode(pin: String, onDone: () -> Unit = {}) {
        val clean = pin.filter { it.isDigit() }.take(4)
        if (clean.length != 4) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val creds = AurionyxCryptoManager.hashPin(clean)
                currentPinHash = creds.hashBase64
                currentPinSalt = creds.saltBase64
                preferences.updatePinCredentials(enabled = true, hash = creds.hashBase64, salt = creds.saltBase64)
                preferences.updatePinLockoutUntil(0L)
                _uiState.update {
                    it.copy(
                        pinLockEnabled = true,
                        hasPinConfigured = true,
                        pinLockoutUntilMs = 0L
                    )
                }
                syncEncryptedVaultInternal()
                withContext(Dispatchers.Main) { onDone() }
            } catch (t: Throwable) {
                Log.e("Aurionyx", "Failed saving PIN lock", t)
            }
        }
    }

    fun disablePinLock(onDone: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            currentPinHash = ""
            currentPinSalt = ""
            preferences.updatePinCredentials(enabled = false, hash = "", salt = "")
            preferences.updatePinLockoutUntil(0L)
            _uiState.update {
                it.copy(
                    pinLockEnabled = false,
                    biometricLockEnabled = false,
                    hasPinConfigured = false,
                    pinLockoutUntilMs = 0L
                )
            }
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    fun verifyPin(candidatePin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val hash = currentPinHash.ifBlank { preferences.settingsFlow.firstOrNull()?.pinHash.orEmpty() }
            val salt = currentPinSalt.ifBlank { preferences.settingsFlow.firstOrNull()?.pinSalt.orEmpty() }
            val ok = AurionyxCryptoManager.verifyPin(candidatePin, hash, salt)
            if (ok) {
                preferences.updatePinLockoutUntil(0L)
                _uiState.update { it.copy(pinLockoutUntilMs = 0L) }
            }
            withContext(Dispatchers.Main) { onResult(ok) }
        }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        _uiState.update { it.copy(biometricLockEnabled = enabled) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateBiometricLockEnabled(enabled)
        }
    }

    fun setBiometricMode(mode: BiometricAuthMode) {
        _uiState.update { it.copy(biometricMode = mode) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateBiometricMode(mode)
        }
    }

    fun setSensorPlacement(placement: FingerprintSensorPlacement) {
        _uiState.update { it.copy(sensorPlacement = placement) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateSensorPlacement(placement)
        }
    }

    fun setPinLockoutUntil(epochMs: Long) {
        _uiState.update { it.copy(pinLockoutUntilMs = epochMs.coerceAtLeast(0L)) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updatePinLockoutUntil(epochMs)
        }
    }

    fun saveNavigationSnapshot(
        destination: AppDestination,
        selectedFolder: String?,
        isFolderViewMode: Boolean
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateNavigationSnapshot(destination, selectedFolder, isFolderViewMode)
        }
    }

    fun savePlaybackStateNow() {
        val tr = _uiState.value.currentTrack ?: return
        val pos = runCatching { engine.rawExoPlayer.currentPosition }.getOrDefault(_uiState.value.currentPositionMs).coerceAtLeast(0L)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateLastPlayback(tr.id, pos)
        }
    }

    private suspend fun syncEncryptedVaultInternal() {
        try {
            val currentSettings = preferences.settingsFlow.firstOrNull() ?: PlayerSettings()
            val playlistsWithTracks = repository.getAllPlaylistsWithTracks()
            val allTracksDirect = repository.getAllTracksDirect()
            val favoriteUris = allTracksDirect.filter { it.isFavorite }.map { it.uri }
            val pins = audioPinRepository.getAllPinsDirect()
            val json = ProfileBackupManager.serializePayloadJson(
                userProfile = _uiState.value.userProfile,
                settings = currentSettings,
                customPresets = _customPresets.value,
                playlistsWithTracks = playlistsWithTracks,
                favoriteTrackUris = favoriteUris,
                audioPins = pins
            )
            AurionyxCryptoManager.writeEncryptedVault(app, json)
        } catch (t: Throwable) {
            Log.w("Aurionyx", "Vault sync skipped safely: ${t.message}")
        }
    }

    // --- Audio Pins & LDock Integration ---

    fun createAudioPin(
        track: Track,
        timestampMs: Long,
        label: String,
        note: String,
        ldockDocUri: String?,
        ldockDocTitle: String?,
        ldockPage: Int
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val safeLabel = label.trim().ifBlank { track.title }
                val pin = AudioPin(
                    trackId = track.id,
                    trackTitle = track.title,
                    trackArtist = track.artist,
                    trackUri = track.uri,
                    timestampMs = timestampMs.coerceAtLeast(0L),
                    label = safeLabel,
                    note = note.trim(),
                    ldockDocUri = ldockDocUri?.takeIf { it.isNotBlank() },
                    ldockDocTitle = ldockDocTitle?.takeIf { it.isNotBlank() },
                    ldockPage = ldockPage.coerceAtLeast(1),
                    createdAt = System.currentTimeMillis()
                )
                audioPinRepository.insertPin(pin)
            } catch (t: Throwable) {
                Log.e("Aurionyx", "Failed to create AudioPin", t)
            }
        }
    }

    fun updateAudioPin(pin: AudioPin) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                audioPinRepository.updatePin(pin.copy(ldockPage = pin.ldockPage.coerceAtLeast(1)))
            } catch (t: Throwable) {
                Log.e("Aurionyx", "Failed to update AudioPin", t)
            }
        }
    }

    fun deleteAudioPin(pinId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                audioPinRepository.deletePin(pinId)
            } catch (t: Throwable) {
                Log.e("Aurionyx", "Failed to delete AudioPin", t)
            }
        }
    }

    fun toggleAutoDownloadCovers(enabled: Boolean) {
        _uiState.update { it.copy(autoDownloadCovers = enabled) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateAutoDownloadCovers(enabled)
        }
        if (enabled) {
            _uiState.value.currentTrack?.let { current ->
                if (current.albumArtUri.isNullOrEmpty()) {
                    fetchCoverArtForTrack(current)
                }
            }
        }
    }

    fun fetchCoverArtForTrack(track: Track) {
        if (!_uiState.value.autoDownloadCovers) return
        viewModelScope.launch(Dispatchers.IO) {
            if (_uiState.value.currentTrack?.id == track.id) {
                _uiState.update { it.copy(isCoverDownloading = true) }
            }
            try {
                val newArtUri = autoCoverManager.searchAndDownloadCover(track)
                if (newArtUri != null) {
                    _uiState.update { current ->
                        val updatedTrack = if (current.currentTrack?.id == track.id) {
                            current.currentTrack.copy(albumArtUri = newArtUri)
                        } else current.currentTrack

                        val updatedQueue = current.queue.map {
                            if (it.id == track.id) it.copy(albumArtUri = newArtUri) else it
                        }

                        current.copy(
                            currentTrack = updatedTrack,
                            queue = updatedQueue,
                            isCoverDownloading = false
                        )
                    }
                }
            } finally {
                if (_uiState.value.currentTrack?.id == track.id) {
                    _uiState.update { it.copy(isCoverDownloading = false) }
                }
            }
        }
    }

    fun startSleepTimer(minutes: Int, fadeOut: Boolean, stopAfterTrack: Boolean) {
        engine.startSleepTimer(minutes, fadeOut, stopAfterTrack)
    }

    fun cancelSleepTimer() {
        engine.cancelSleepTimer()
    }

    fun setTheme(theme: AppTheme) {
        _uiState.update { it.copy(theme = theme) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateTheme(theme)
        }
    }

    fun setLanguage(language: AppLanguage) {
        _uiState.update { it.copy(language = language) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateLanguage(language)
        }
    }

    fun setVisualizerMode(mode: VisualizerMode) {
        _uiState.update { it.copy(visualizerMode = mode) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateVisualizerMode(mode)
        }
    }

    fun toggleLiquidBackground(enabled: Boolean) {
        _uiState.update { it.copy(isLiquidBackgroundEnabled = enabled) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateLiquidBackground(enabled)
        }
    }

    fun toggleAudioReactiveBackground(enabled: Boolean) {
        _uiState.update { it.copy(isAudioReactiveEnabled = enabled) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateAudioReactiveBackground(enabled)
        }
    }

    fun setFullPlayerOpen(open: Boolean) {
        _uiState.update { it.copy(isFullPlayerOpen = open) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setSortMode(mode: SortMode) {
        _uiState.update { it.copy(sortMode = mode) }
    }

    // Folder navigation
    fun selectFolder(folderName: String?) {
        _uiState.update { it.copy(selectedFolder = folderName) }
    }

    fun toggleFolderViewMode() {
        _uiState.update { it.copy(isFolderViewMode = !it.isFolderViewMode, selectedFolder = null) }
    }

    // Playlist navigation
    fun openPlaylist(playlist: Playlist) {
        _selectedPlaylist.value = playlist
        _uiState.update { it.copy(selectedPlaylist = playlist) }
    }

    fun closePlaylist() {
        _selectedPlaylist.value = null
        _uiState.update { it.copy(selectedPlaylist = null) }
    }

    fun createPlaylist(name: String, description: String = "") {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.createPlaylist(name, description) }
        }
    }

    fun createSmartPlaylist(
        name: String,
        description: String = "",
        smartType: String,
        criteria: String? = null,
        limit: Int = 100
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.createSmartPlaylist(name, description, smartType, criteria, limit) }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.renamePlaylist(playlistId, newName) }
            if (_uiState.value.selectedPlaylist?.id == playlistId) {
                _uiState.update { it.copy(selectedPlaylist = it.selectedPlaylist?.copy(name = newName)) }
            }
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val smartType = repository.getPlaylistSmartType(playlistId)
                if (!smartType.isNullOrBlank()) {
                    preferences.suppressSmartPlaylist(smartType)
                    _uiState.update { it.copy(suppressedSmartPlaylists = it.suppressedSmartPlaylists + smartType) }
                }
                repository.deletePlaylist(playlistId)
                if (_uiState.value.selectedPlaylist?.id == playlistId) {
                    closePlaylist()
                }
            } catch (t: Throwable) {
                Log.e("Aurionyx", "Error deleting playlist", t)
            }
        }
    }

    fun restoreDefaultSmartPlaylists(onDone: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                preferences.clearSuppressedSmartPlaylists()
                _uiState.update { it.copy(suppressedSmartPlaylists = emptySet()) }
                repository.ensureDefaultSmartPlaylists(emptySet())
                withContext(Dispatchers.Main) { onDone() }
            } catch (t: Throwable) {
                Log.e("Aurionyx", "Error restoring default smart playlists", t)
            }
        }
    }

    fun addTrackToPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.addTrackToPlaylist(playlistId, trackId) }
        }
    }

    fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.addTracksToPlaylist(playlistId, trackIds) }
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { repository.removeTrackFromPlaylist(playlistId, trackId) }
        }
    }

    fun scanLocalMedia() {
        val folders = try { customMusicFolders.value } catch (_: Exception) { emptySet() }
        if (folders.isNotEmpty()) {
            rescanCustomFolders()
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update { it.copy(isScanning = true, scanMessage = null) }
                val count = repository.scanLocalAudio()
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanMessage = if (count > 0) String.format(s().scanFoundTracksFormat, count) else s().scanNoNewTracks
                    )
                }
            } catch (e: Exception) {
                Log.e("Aurionyx", "Error in scanLocalMedia", e)
                _uiState.update { it.copy(isScanning = false, scanMessage = s().scanError) }
            }
        }
    }

    fun scanFolder(folderUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update { it.copy(isScanning = true, scanMessage = null) }
                val count = repository.scanFolder(folderUri.toString())
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanMessage = if (count > 0) String.format(s().importedTracksFormat, count) else s().folderEmptyAudio
                    )
                }
            } catch (e: Exception) {
                Log.e("Aurionyx", "Error in scanFolder: $folderUri", e)
                _uiState.update { it.copy(isScanning = false, scanMessage = s().folderReadFailed) }
            }
        }
    }

    fun addCustomMusicFolder(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                try {
                    app.contentResolver.takePersistableUriPermission(uri, flags)
                } catch (_: Exception) {
                    try {
                        app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_: Exception) {}
                }
            } catch (e: Exception) {
                Log.w("Aurionyx", "Could not take persistable URI permission for $uri", e)
            }

            try {
                preferences.addCustomMusicFolder(uri.toString())
                _uiState.update { it.copy(isScanning = true, scanMessage = null) }
                val count = repository.scanFolder(uri.toString())
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanMessage = if (count > 0) String.format(s().importedTracksFormat, count) else s().folderEmptyAudio
                    )
                }
            } catch (e: Exception) {
                Log.e("Aurionyx", "Error in addCustomMusicFolder: $uri", e)
                _uiState.update { it.copy(isScanning = false, scanMessage = s().folderAddFailed) }
            }
        }
    }

    fun removeCustomMusicFolder(uriString: String) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                preferences.removeCustomMusicFolder(uriString)
            } catch (e: Exception) {
                Log.e("Aurionyx", "Error removing custom folder", e)
            }
        }
    }

    fun rescanCustomFolders(onCompleted: ((Int) -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _uiState.update { it.copy(isScanning = true, scanMessage = null) }
                val folders = try { customMusicFolders.value } catch (_: Exception) { emptySet() }
                val count = if (folders.isNotEmpty()) {
                    val uris = folders.filter { it.isNotBlank() }
                    if (uris.isEmpty()) {
                        repository.scanLocalAudio()
                    } else {
                        try {
                            repository.scanCustomFolders(uris)
                        } catch (e: Exception) {
                            Log.e("Aurionyx", "Error scanning custom folders, falling back to local media", e)
                            repository.scanLocalAudio()
                        }
                    }
                } else {
                    repository.scanLocalAudio()
                }
                _uiState.update {
                    it.copy(
                        isScanning = false,
                        scanMessage = if (count > 0) String.format(s().scanFoundTracksFormat, count) else s().scanNoNewTracks
                    )
                }
                withContext(Dispatchers.Main) {
                    onCompleted?.invoke(count)
                }
            } catch (e: Exception) {
                Log.e("Aurionyx", "Error rescanning folders", e)
                _uiState.update { it.copy(isScanning = false, scanMessage = s().folderScanError) }
                withContext(Dispatchers.Main) {
                    onCompleted?.invoke(0)
                }
            }
        }
    }

    fun cleanUpMissingFiles(userInitiated: Boolean = true, onCompleted: ((Int) -> Unit)? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val count = repository.cleanUpMissingTracks()
                if (userInitiated) {
                    _uiState.update {
                        it.copy(
                            scanMessage = if (count > 0) String.format(s().cleanedUpTracks, count) else s().noMissingTracksFound
                        )
                    }
                }
                withContext(Dispatchers.Main) {
                    onCompleted?.invoke(count)
                }
            } catch (e: Exception) {
                Log.e("Aurionyx", "Error cleaning up missing files", e)
                withContext(Dispatchers.Main) {
                    onCompleted?.invoke(0)
                }
            }
        }
    }

    fun exportProfile(passphrase: String, onSuccess: (ExportResult) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (!profileRepository.verifyActiveProfilePassword(passphrase)) {
                    withContext(Dispatchers.Main) {
                        onError("The password does not match the active local profile. Guest profiles cannot export protected backups.")
                    }
                    return@launch
                }
                val currentSettings = preferences.settingsFlow.firstOrNull() ?: PlayerSettings()
                val playlistsWithTracks = repository.getAllPlaylistsWithTracks()
                val allTracks = repository.getAllTracksDirect()
                val favoriteUris = allTracks.filter { it.isFavorite }.map { it.uri }
                val audioPins = audioPinRepository.getAllPinsDirect()

                val result = ProfileBackupManager.exportEncryptedBackup(
                    passphrase = passphrase,
                    context = app,
                    userProfile = _uiState.value.userProfile,
                    settings = currentSettings.copy(
                        theme = _uiState.value.theme,
                        language = _uiState.value.language,
                        equalizerPreset = _uiState.value.equalizerPreset,
                        equalizerGains = _uiState.value.equalizerGains,
                        preampDb = _uiState.value.preampDb,
                        bassBoost = _uiState.value.bassBoost,
                        virtualizer = _uiState.value.virtualizer,
                        replayGainEnabled = _uiState.value.replayGain,
                        crossfadeSeconds = _uiState.value.crossfadeSeconds,
                        clarityMode = _uiState.value.clarityMode,
                        autoDownloadCovers = _uiState.value.autoDownloadCovers,
                        visualizerMode = _uiState.value.visualizerMode,
                        isLiquidBackgroundEnabled = _uiState.value.isLiquidBackgroundEnabled,
                        isAudioReactiveEnabled = _uiState.value.isAudioReactiveEnabled
                    ),
                    customPresets = _customPresets.value,
                    playlistsWithTracks = playlistsWithTracks,
                    favoriteTrackUris = favoriteUris,
                    audioPins = audioPins
                )
                withContext(Dispatchers.Main) {
                    result.onSuccess { onSuccess(it) }
                        .onFailure { onError(it.localizedMessage ?: s().exportFailedPrefix.trimEnd(':', ' ')) }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onError(e.localizedMessage ?: s().exportFailedPrefix.trimEnd(':', ' '))
                }
            }
        }
    }

    fun importProfile(fileUri: Uri, passphrase: String, onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = ProfileBackupManager.importProfile(app, fileUri, passphrase)
            result.onSuccess { backup ->
                try {
                    // Keep the active local account/session. A portable backup must never
                    // overwrite authentication credentials or switch the active profile.
                    val activeProfileKey = profileRepository.getActiveEmail()
                        ?.takeIf { it.isNotBlank() }
                        ?: _uiState.value.userProfile.email
                    val currentLocalProfile = _uiState.value.userProfile
                    val restoredProfile = backup.userProfile.copy(
                        email = activeProfileKey,
                        isLoggedIn = currentLocalProfile.isLoggedIn
                    )

                    // Persist each preference synchronously from this import coroutine.
                    // Do not call UI setters here: those launch detached coroutines and can
                    // make the import report success before persistence has completed.
                    preferences.updateUserProfile(restoredProfile)
                    profileRepository.saveProfile(restoredProfile)
                    preferences.applyImportedSettings(
                        theme = backup.theme,
                        uiStyle = backup.uiStyle,
                        language = backup.language,
                        clarityMode = backup.clarityMode,
                        autoDownloadCovers = backup.autoDownloadCovers,
                        visualizerMode = backup.visualizerMode,
                        liquidBackgroundEnabled = backup.isLiquidBackgroundEnabled,
                        audioReactiveEnabled = backup.isAudioReactiveEnabled,
                        volume = backup.volume,
                        speed = backup.speed,
                        pitch = backup.pitch,
                        equalizerPreset = backup.equalizerPreset,
                        equalizerGains = backup.equalizerGains,
                        preampDb = backup.preampDb,
                        bassBoost = backup.bassBoost,
                        virtualizer = backup.virtualizer,
                        replayGain = backup.replayGain,
                        crossfadeSeconds = backup.crossfadeSeconds,
                        noiseSuppressorEnabled = backup.noiseSuppressorEnabled,
                        softwareNoiseReductionLevel = backup.softwareNoiseReductionLevel,
                        customMusicFolders = backup.customMusicFolders
                    )

                    // Presets, playlists, favorites, and Audio Pins intentionally use
                    // MERGE semantics in this release candidate. Empty backup collections
                    // do not delete existing local content. The UI must disclose this.
                    val mergedPresets = (_customPresets.value + backup.customPresets)
                        .associateBy { it.name.lowercase() }
                        .values
                        .takeLast(100)
                    preferences.updateCustomEqualizerPresets(mergedPresets)
                    _customPresets.value = mergedPresets
                    val plData = backup.playlists.map { Pair(it.name, it.trackUris) }
                    repository.restorePlaylistsAndFavorites(plData, backup.favoriteTrackUris)
                    audioPinRepository.restorePins(backup.audioPins)

                    // Apply the persisted settings to the live engine and UI only after
                    // all awaited persistence operations above have completed.
                    withContext(Dispatchers.Main) {
                        runCatching { engine.setVolume(backup.volume) }
                        runCatching { engine.setSpeedAndPitch(backup.speed, backup.pitch) }
                        runCatching { engine.setClarityMode(backup.clarityMode) }
                        runCatching { engine.setPreampDb(backup.preampDb) }
                        runCatching { engine.applyEqualizerGains(backup.equalizerGains) }
                        runCatching { engine.setBassBoost(backup.bassBoost) }
                        runCatching { engine.setVirtualizer(backup.virtualizer) }
                        runCatching { engine.setNoiseSuppressorEnabled(backup.noiseSuppressorEnabled) }
                        runCatching { engine.setSoftwareNoiseReductionLevel(backup.softwareNoiseReductionLevel) }
                        engine.replayGainEnabled = backup.replayGain
                        engine.crossfadeSeconds = backup.crossfadeSeconds
                        _uiState.update {
                            it.copy(
                                userProfile = restoredProfile,
                                theme = backup.theme,
                                uiStyle = backup.uiStyle,
                                language = backup.language,
                                clarityMode = backup.clarityMode,
                                autoDownloadCovers = backup.autoDownloadCovers,
                                visualizerMode = backup.visualizerMode,
                                isLiquidBackgroundEnabled = backup.isLiquidBackgroundEnabled,
                                isAudioReactiveEnabled = backup.isAudioReactiveEnabled,
                                volume = backup.volume,
                                speed = backup.speed,
                                pitchSemitones = backup.pitch,
                                bassBoost = backup.bassBoost,
                                virtualizer = backup.virtualizer,
                                replayGain = backup.replayGain,
                                crossfadeSeconds = backup.crossfadeSeconds,
                                preampDb = backup.preampDb,
                                equalizerPreset = backup.equalizerPreset,
                                equalizerGains = backup.equalizerGains,
                                noiseSuppressorEnabled = backup.noiseSuppressorEnabled,
                                softwareNoiseReductionLevel = backup.softwareNoiseReductionLevel,
                            )
                        }
                    }

                    val summary = String.format(s().restoredBackupSummary, backup.playlists.size, backup.customPresets.size)
                    withContext(Dispatchers.Main) {
                        onSuccess(summary)
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        onError(e.localizedMessage ?: s().importFailedPrefix.trimEnd(':', ' '))
                    }
                }
            }.onFailure { err ->
                withContext(Dispatchers.Main) {
                    onError(err.localizedMessage ?: s().importFailedPrefix.trimEnd(':', ' '))
                }
            }
        }
    }

    fun setCustomArtwork(trackId: String, imageUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val savedPath = repository.setCustomArtwork(trackId, imageUri.toString())
            if (savedPath != null && _uiState.value.currentTrack?.id == trackId) {
                _uiState.update {
                    it.copy(
                        currentTrack = it.currentTrack?.copy(albumArtUri = savedPath)
                    )
                }
            }
        }
    }

    fun deleteTrackPermanently(track: Track) {
        viewModelScope.launch {
            if (_uiState.value.currentTrack?.id == track.id) {
                engine.pause()
                _uiState.update { it.copy(currentTrack = null, isPlaying = false) }
            }
            withContext(Dispatchers.IO) {
                runCatching { repository.deleteTrackPermanently(track.id, track.uri) }
            }
        }
    }

    fun updateTrackTags(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: String,
        trackNumber: Int
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateTrackTags(trackId, title, artist, album, genre, year, trackNumber)
            if (_uiState.value.currentTrack?.id == trackId) {
                _uiState.update {
                    it.copy(
                        currentTrack = it.currentTrack?.copy(
                            title = title,
                            artist = artist,
                            album = album,
                            genre = genre,
                            year = year,
                            trackNumber = trackNumber
                        )
                    )
                }
            }
        }
    }

    fun loadCueSheetFromStream(inputStream: InputStream, baseAudioTrack: Track) {
        viewModelScope.launch(Dispatchers.IO) {
            val parsed = CueSheetParser.parse(inputStream)
            if (parsed.tracks.isNotEmpty()) {
                val virtualTracks = parsed.tracks.map { cueTrack ->
                    val dur = cueTrack.endOffsetMs?.minus(cueTrack.startOffsetMs) ?: (baseAudioTrack.durationMs - cueTrack.startOffsetMs)
                    Track(
                        id = "${baseAudioTrack.id}_cue_${cueTrack.trackNumber}",
                        title = cueTrack.title,
                        artist = cueTrack.performer,
                        album = parsed.albumTitle,
                        durationMs = dur.coerceAtLeast(1000L),
                        uri = baseAudioTrack.uri,
                        folderName = baseAudioTrack.folderName,
                        albumArtRes = baseAudioTrack.albumArtRes,
                        albumArtUri = baseAudioTrack.albumArtUri,
                        genre = baseAudioTrack.genre,
                        format = "CUE",
                        isCueVirtual = true,
                        cueStartMs = cueTrack.startOffsetMs
                    )
                }
                repository.saveTracks(virtualTracks)
                withContext(Dispatchers.Main) {
                    playTrack(virtualTracks.first(), virtualTracks)
                }
            }
        }
    }

    fun updateUserProfile(profile: UserProfile) {
        viewModelScope.launch(Dispatchers.IO) {
            val syncedProfile = profile.copy(
                noiseSuppressorEnabled = _uiState.value.noiseSuppressorEnabled || profile.noiseSuppressorEnabled
            )
            _uiState.update { it.copy(userProfile = syncedProfile) }
            try {
                preferences.updateUserProfile(syncedProfile)
            } catch (t: Throwable) {
                Log.w("PlayerViewModel", "Error updating preferences profile: ${t.message}")
            }
            try {
                profileRepository.saveProfile(syncedProfile)
            } catch (e: Exception) {
                Log.w("PlayerViewModel", "Error saving profile to room: ${e.message}")
            }
        }
    }

    fun login(profileName: String, passwordRaw: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = profileRepository.login(profileName, passwordRaw)
                res.onSuccess { profile ->
                    _uiState.update {
                        it.copy(
                            userProfile = profile,
                            noiseSuppressorEnabled = profile.noiseSuppressorEnabled
                        )
                    }
                    preferences.updateUserProfile(profile)
                    preferences.updateNoiseSuppressorEnabled(profile.noiseSuppressorEnabled)
                    try {
                        engine.setNoiseSuppressorEnabled(profile.noiseSuppressorEnabled)
                    } catch (_: Throwable) {}
                    withContext(Dispatchers.Main) {
                        setTheme(AppTheme.fromId(profile.theme))
                        setLanguage(AppLanguage.fromCode(profile.language))
                        onSuccess()
                    }
                }.onFailure { err ->
                    withContext(Dispatchers.Main) {
                        onError(err.localizedMessage ?: s().authLoginFailed)
                    }
                }
            } catch (t: Throwable) {
                withContext(Dispatchers.Main) {
                    onError(t.localizedMessage ?: s().authLoginFailed)
                }
            }
        }
    }

    fun register(profileName: String, passwordRaw: String, displayName: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = profileRepository.register(profileName, passwordRaw, displayName)
                res.onSuccess { profile ->
                    _uiState.update {
                        it.copy(
                            userProfile = profile,
                            noiseSuppressorEnabled = profile.noiseSuppressorEnabled
                        )
                    }
                    preferences.updateUserProfile(profile)
                    preferences.updateNoiseSuppressorEnabled(profile.noiseSuppressorEnabled)
                    withContext(Dispatchers.Main) {
                        setTheme(AppTheme.fromId(profile.theme))
                        setLanguage(AppLanguage.fromCode(profile.language))
                        onSuccess()
                    }
                }.onFailure { err ->
                    withContext(Dispatchers.Main) {
                        onError(err.localizedMessage ?: s().authRegisterFailed)
                    }
                }
            } catch (t: Throwable) {
                withContext(Dispatchers.Main) {
                    onError(t.localizedMessage ?: s().authRegisterFailed)
                }
            }
        }
    }

    fun loginAsGuest(onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val res = profileRepository.loginAsGuest()
                res.onSuccess { profile ->
                    _uiState.update { it.copy(userProfile = profile) }
                    preferences.updateUserProfile(profile)
                    withContext(Dispatchers.Main) { onSuccess() }
                }.onFailure { err ->
                    withContext(Dispatchers.Main) {
                        onError(err.localizedMessage ?: s().authGuestLoginFailed)
                    }
                }
            } catch (t: Throwable) {
                withContext(Dispatchers.Main) {
                    onError(t.localizedMessage ?: s().authGuestLoginFailed)
                }
            }
        }
    }

    fun logoutProfile(onComplete: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                profileRepository.logout()
            } catch (_: Throwable) {}
            val resetProfile = UserProfile(isLoggedIn = false)
            preferences.updateUserProfile(resetProfile)
            _uiState.update { it.copy(userProfile = resetProfile) }
            withContext(Dispatchers.Main) { onComplete() }
        }
    }

    fun deleteProfile(email: String, onComplete: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                profileRepository.deleteProfile(email)
            } catch (_: Throwable) {}
            val resetProfile = UserProfile(isLoggedIn = false)
            preferences.updateUserProfile(resetProfile)
            _uiState.update { it.copy(userProfile = resetProfile) }
            withContext(Dispatchers.Main) { onComplete() }
        }
    }

    suspend fun checkInitialProfile(): UserProfile? = withContext(Dispatchers.IO) {
        try {
            val dsSettings = preferences.settingsFlow.first()
            val dsProfile = dsSettings.userProfile.copy(
                noiseSuppressorEnabled = dsSettings.noiseSuppressorEnabled
            )
            if (dsProfile.displayName.isNotBlank() && dsProfile.isLoggedIn) {
                return@withContext dsProfile
            }
            val hasProfile = profileRepository.hasAnyProfile()
            val activeEmail = profileRepository.getActiveEmail()
            if (hasProfile && !activeEmail.isNullOrBlank()) {
                val dbProfile = profileRepository.getLatestOrActiveProfile()
                if (dbProfile != null) {
                    preferences.updateUserProfile(dbProfile)
                    preferences.updateNoiseSuppressorEnabled(dbProfile.noiseSuppressorEnabled)
                    try {
                        engine.setNoiseSuppressorEnabled(dbProfile.noiseSuppressorEnabled)
                    } catch (_: Throwable) {}
                    return@withContext dbProfile
                }
            }
            if (dsProfile.displayName.isNotBlank()) {
                dsProfile
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("Aurionyx", "Error checking initial profile", e)
            null
        }
    }

    private var flacConversionJob: Job? = null
    @Volatile
    private var isFlacCancelled = false

    fun convertTrackToFlac(track: Track) {
        val defaultTarget = AudioExportFormat.entries.firstOrNull {
            !it.id.equals(track.format, ignoreCase = true)
        } ?: AudioExportFormat.FLAC

        val initialItem = BatchConversionItem(
            id = "track_${track.id}",
            title = track.title,
            sourceUri = track.uri,
            sourceFormat = track.format,
            durationMs = track.durationMs,
            fileSizeBytes = track.fileSize,
            isVideo = false,
            track = track
        )

        _uiState.update {
            it.copy(
                flacConversionState = FlacConversionUiState(
                    track = track,
                    isConfiguring = true,
                    selectedFormat = defaultTarget,
                    selectedBitrateKbps = 320,
                    deleteOriginal = false,
                    isConverting = false,
                    trackTitle = track.title,
                    progressPercent = 0,
                    isBatchMode = false,
                    batchItems = listOf(initialItem),
                    unifiedFormatForAll = true
                )
            )
        }
    }

    fun openBatchConverter(initialTracks: List<Track> = emptyList(), initialVideos: List<Video> = emptyList()) {
        val items = buildList {
            initialTracks.forEach { t ->
                if (!t.isRadioStream && !t.isCueVirtual) {
                    add(
                        BatchConversionItem(
                            id = "track_${t.id}",
                            title = t.title,
                            sourceUri = t.uri,
                            sourceFormat = t.format,
                            durationMs = t.durationMs,
                            fileSizeBytes = t.fileSize,
                            isVideo = false,
                            track = t
                        )
                    )
                }
            }
            initialVideos.forEach { v ->
                add(
                    BatchConversionItem(
                        id = "video_${v.id}",
                        title = v.title,
                        sourceUri = v.filePath,
                        sourceFormat = "VIDEO",
                        durationMs = v.duration,
                        fileSizeBytes = v.sizeBytes,
                        isVideo = true
                    )
                )
            }
        }
        _uiState.update {
            it.copy(
                flacConversionState = FlacConversionUiState(
                    track = initialTracks.firstOrNull(),
                    isConfiguring = true,
                    selectedFormat = AudioExportFormat.MP3,
                    selectedBitrateKbps = 320,
                    deleteOriginal = false,
                    trackTitle = items.firstOrNull()?.title.orEmpty(),
                    isBatchMode = true,
                    batchItems = items,
                    unifiedFormatForAll = true,
                    totalBatchCount = items.size
                )
            )
        }
    }

    fun openBatchConverterForVideo(video: Video) {
        openBatchConverter(initialVideos = listOf(video))
    }

    fun addBatchUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val resolver = app.contentResolver
            val added = uris.mapNotNull { uri ->
                val uriStr = uri.toString()
                var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Media"
                var fileSize = 2 * 1024 * 1024L
                runCatching {
                    resolver.query(
                        uri,
                        arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.OpenableColumns.SIZE),
                        null, null, null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                            if (nameIdx >= 0) cursor.getString(nameIdx)?.let { displayName = it }
                            if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx).coerceAtLeast(fileSize)
                        }
                    }
                }
                val mime = runCatching { resolver.getType(uri) }.getOrNull().orEmpty()
                val ext = displayName.substringAfterLast('.', "").uppercase()
                val isVideo = mime.startsWith("video/", ignoreCase = true) ||
                    ext in setOf("MP4", "MKV", "WEBM", "MOV", "AVI", "3GP", "M4V")
                var durationMs = 0L
                runCatching {
                    val mmr = android.media.MediaMetadataRetriever()
                    try {
                        mmr.setDataSource(app, uri)
                        durationMs = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                            ?.toLongOrNull() ?: 0L
                    } finally {
                        runCatching { mmr.release() }
                    }
                }
                BatchConversionItem(
                    id = "uri_${uriStr.hashCode()}_${System.nanoTime()}",
                    title = displayName.substringBeforeLast('.').ifBlank { displayName },
                    sourceUri = uriStr,
                    sourceFormat = if (isVideo) (ext.ifBlank { "VIDEO" }) else (ext.ifBlank { "AUDIO" }),
                    durationMs = durationMs,
                    fileSizeBytes = fileSize,
                    isVideo = isVideo
                )
            }
            if (added.isNotEmpty()) {
                _uiState.update { current ->
                    val conv = current.flacConversionState ?: return@update current
                    val existingUris = conv.batchItems.map { it.sourceUri }.toSet()
                    val filtered = added.filterNot { it.sourceUri in existingUris }
                    val merged = conv.batchItems + filtered
                    current.copy(
                        flacConversionState = conv.copy(
                            isBatchMode = conv.isBatchMode || merged.size > 1 || merged.any { it.isVideo },
                            batchItems = merged,
                            totalBatchCount = merged.size
                        )
                    )
                }
            }
        }
    }

    fun addBatchTracks(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        _uiState.update { current ->
            val conv = current.flacConversionState ?: return@update current
            val existingUris = conv.batchItems.map { it.sourceUri }.toSet()
            val newItems = tracks
                .filter { !it.isRadioStream && !it.isCueVirtual && it.uri !in existingUris }
                .map { t ->
                    BatchConversionItem(
                        id = "track_${t.id}",
                        title = t.title,
                        sourceUri = t.uri,
                        sourceFormat = t.format,
                        durationMs = t.durationMs,
                        fileSizeBytes = t.fileSize,
                        isVideo = false,
                        track = t
                    )
                }
            val merged = conv.batchItems + newItems
            current.copy(
                flacConversionState = conv.copy(
                    isBatchMode = conv.isBatchMode || merged.size > 1,
                    batchItems = merged,
                    totalBatchCount = merged.size
                )
            )
        }
    }

    fun addBatchVideos(videos: List<Video>) {
        if (videos.isEmpty()) return
        _uiState.update { current ->
            val conv = current.flacConversionState ?: return@update current
            val existingUris = conv.batchItems.map { it.sourceUri }.toSet()
            val newItems = videos
                .map { v -> v to v.filePath }
                .filter { (_, uriStr) -> uriStr.isNotBlank() && uriStr !in existingUris }
                .map { (v, uriStr) ->
                    BatchConversionItem(
                        id = "video_${v.id}",
                        title = v.title,
                        sourceUri = uriStr,
                        sourceFormat = "VIDEO",
                        durationMs = v.duration,
                        fileSizeBytes = v.sizeBytes,
                        isVideo = true
                    )
                }
            val merged = conv.batchItems + newItems
            current.copy(
                flacConversionState = conv.copy(
                    isBatchMode = true,
                    batchItems = merged,
                    totalBatchCount = merged.size
                )
            )
        }
    }

    fun setUnifiedBatchFormat(unified: Boolean) {
        _uiState.update { current ->
            val conv = current.flacConversionState ?: return@update current
            current.copy(flacConversionState = conv.copy(unifiedFormatForAll = unified))
        }
    }

    fun setBatchItemFormat(itemId: String, format: AudioExportFormat, bitrateKbps: Int? = null) {
        _uiState.update { current ->
            val conv = current.flacConversionState ?: return@update current
            val updated = conv.batchItems.map { item ->
                if (item.id == itemId) {
                    item.copy(
                        customFormat = format,
                        customBitrateKbps = bitrateKbps ?: item.customBitrateKbps ?: conv.selectedBitrateKbps
                    )
                } else item
            }
            current.copy(
                flacConversionState = conv.copy(
                    batchItems = updated,
                    unifiedFormatForAll = false
                )
            )
        }
    }

    fun toggleBatchItemDeleteOriginal(itemId: String) {
        _uiState.update { current ->
            val conv = current.flacConversionState ?: return@update current
            val updated = conv.batchItems.map { item ->
                if (item.id == itemId) item.copy(deleteOriginal = !item.deleteOriginal) else item
            }
            current.copy(flacConversionState = conv.copy(batchItems = updated))
        }
    }

    fun removeBatchItem(itemId: String) {
        _uiState.update { current ->
            val conv = current.flacConversionState ?: return@update current
            val updated = conv.batchItems.filterNot { it.id == itemId }
            current.copy(
                flacConversionState = conv.copy(
                    batchItems = updated,
                    track = updated.firstOrNull()?.track ?: if (conv.isBatchMode) null else conv.track,
                    totalBatchCount = updated.size
                )
            )
        }
    }

    fun startAudioConversion(
        format: AudioExportFormat,
        bitrateKbps: Int,
        deleteOriginal: Boolean
    ) {
        val convState = _uiState.value.flacConversionState ?: return
        val effectiveItems = if (convState.batchItems.isNotEmpty()) {
            convState.batchItems
        } else {
            val single = convState.track ?: return
            listOf(
                BatchConversionItem(
                    id = "track_${single.id}",
                    title = single.title,
                    sourceUri = single.uri,
                    sourceFormat = single.format,
                    durationMs = single.durationMs,
                    fileSizeBytes = single.fileSize,
                    isVideo = false,
                    track = single
                )
            )
        }
        val isBatch = convState.isBatchMode || effectiveItems.size > 1 || effectiveItems.any { it.isVideo }

        flacConversionJob?.cancel()
        isFlacCancelled = false

        _uiState.update {
            it.copy(
                flacConversionState = convState.copy(
                    isConfiguring = false,
                    selectedFormat = format,
                    selectedBitrateKbps = bitrateKbps,
                    deleteOriginal = deleteOriginal,
                    isConverting = true,
                    trackTitle = effectiveItems.first().title,
                    progressPercent = 0,
                    isBatchMode = isBatch,
                    batchItems = effectiveItems,
                    currentBatchIndex = 1,
                    totalBatchCount = effectiveItems.size,
                    completedBatchCount = 0,
                    errorMessage = null,
                    completedFileName = null
                )
            )
        }

        flacConversionJob = viewModelScope.launch(Dispatchers.IO) {
            var completedCount = 0
            var lastOutputName: String? = null
            var lastFormat: AudioExportFormat = format
            var anyOriginalDeleted = false

            try {
                val activeStrings = s()
                val totalCount = effectiveItems.size
                val generatedTracks = mutableListOf<Track>()

                for ((index, item) in effectiveItems.withIndex()) {
                    if (isFlacCancelled) throw InterruptedException(activeStrings.conversionCancelled)

                    val itemFormat = if (convState.unifiedFormatForAll) format else (item.customFormat ?: format)
                    val itemBitrate = if (convState.unifiedFormatForAll) bitrateKbps else (item.customBitrateKbps ?: bitrateKbps)
                    val itemDeleteOriginal = if (convState.unifiedFormatForAll) deleteOriginal else (item.deleteOriginal || deleteOriginal)

                    _uiState.update { current ->
                        current.copy(
                            flacConversionState = current.flacConversionState?.copy(
                                selectedFormat = itemFormat,
                                selectedBitrateKbps = itemBitrate,
                                trackTitle = item.title,
                                currentBatchIndex = index + 1,
                                totalBatchCount = totalCount
                            )
                        )
                    }

                    val progressMapper: (Int) -> Unit = { itemPct ->
                        val totalPct = (((index * 100f) + itemPct) / totalCount.toFloat()).toInt().coerceIn(0, 100)
                        _uiState.update { current ->
                            current.copy(
                                flacConversionState = current.flacConversionState?.copy(
                                    progressPercent = if (isBatch) totalPct else itemPct
                                )
                            )
                        }
                    }

                    val result = if (item.isVideo) {
                        FlacConverter.convertVideoToAudio(
                            context = getApplication(),
                            videoTitle = item.title,
                            videoUri = item.sourceUri,
                            durationMs = item.durationMs,
                            fileSizeBytes = item.fileSizeBytes,
                            targetFormat = itemFormat,
                            bitrateKbps = itemBitrate,
                            strings = activeStrings,
                            onProgress = progressMapper,
                            isCancelled = { isFlacCancelled }
                        )
                    } else {
                        val srcTrack = item.track ?: Track(
                            id = item.id,
                            title = item.title,
                            artist = "LAPlayer",
                            album = activeStrings.convertedFolderLabel,
                            durationMs = item.durationMs,
                            uri = item.sourceUri,
                            folderName = activeStrings.convertedFolderLabel,
                            format = item.sourceFormat,
                            fileSize = item.fileSizeBytes
                        )
                        FlacConverter.convertAudio(
                            context = getApplication(),
                            track = srcTrack,
                            targetFormat = itemFormat,
                            bitrateKbps = itemBitrate,
                            strings = activeStrings,
                            onProgress = progressMapper,
                            isCancelled = { isFlacCancelled }
                        )
                    }

                    val baseTrack = item.track
                    val newTrack = Track(
                        id = result.trackId,
                        title = baseTrack?.title ?: item.title,
                        artist = baseTrack?.artist ?: if (item.isVideo) activeStrings.videoToAudioExtractLabel else "LAPlayer",
                        album = baseTrack?.album ?: activeStrings.convertedFolderLabel,
                        durationMs = baseTrack?.durationMs ?: item.durationMs,
                        uri = result.uriString,
                        folderName = activeStrings.convertedFolderLabel,
                        albumArtUri = baseTrack?.albumArtUri,
                        albumArtRes = baseTrack?.albumArtRes ?: 0,
                        genre = baseTrack?.genre ?: "",
                        year = baseTrack?.year ?: "",
                        trackNumber = baseTrack?.trackNumber ?: 0,
                        bitrate = if (itemFormat.isLossless) 1411 else result.bitrateKbps,
                        sampleRate = 44100,
                        format = itemFormat.id,
                        fileSize = result.fileSize,
                        dateAdded = System.currentTimeMillis()
                    )
                    generatedTracks.add(newTrack)

                    if (itemDeleteOriginal && baseTrack != null && !baseTrack.isCueVirtual && !baseTrack.isRadioStream) {
                        if (_uiState.value.currentTrack?.id == baseTrack.id) {
                            engine.pause()
                            _uiState.update { it.copy(currentTrack = null, isPlaying = false) }
                        }
                        repository.deleteTrackPermanently(baseTrack.id, baseTrack.uri)
                        anyOriginalDeleted = true
                    }

                    completedCount++
                    lastOutputName = result.fileName
                    lastFormat = itemFormat
                }

                if (generatedTracks.isNotEmpty()) {
                    repository.saveTracks(generatedTracks)
                }

                _uiState.update { current ->
                    current.copy(
                        flacConversionState = current.flacConversionState?.copy(
                            isConfiguring = false,
                            selectedFormat = lastFormat,
                            selectedBitrateKbps = bitrateKbps,
                            deleteOriginal = deleteOriginal,
                            isConverting = false,
                            trackTitle = effectiveItems.last().title,
                            progressPercent = 100,
                            completedFileName = lastOutputName,
                            completedFormat = lastFormat,
                            originalDeleted = anyOriginalDeleted,
                            completedBatchCount = completedCount,
                            totalBatchCount = effectiveItems.size
                        )
                    )
                }

                runCatching { repository.scanLocalAudio() }

            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: StorageFullException) {
                _uiState.update { current ->
                    current.copy(
                        flacConversionState = current.flacConversionState?.copy(
                            isConfiguring = false,
                            selectedFormat = format,
                            isConverting = false,
                            errorMessage = e.message ?: s().storageFullWarning,
                            isStorageWarning = true
                        )
                    )
                }
            } catch (_: InterruptedException) {
                _uiState.update { current ->
                    current.copy(flacConversionState = null)
                }
            } catch (e: ConversionException) {
                _uiState.update { current ->
                    current.copy(
                        flacConversionState = current.flacConversionState?.copy(
                            isConfiguring = false,
                            selectedFormat = format,
                            isConverting = false,
                            errorMessage = e.message ?: s().conversionFailedTitle,
                            isStorageWarning = false
                        )
                    )
                }
            } catch (t: Throwable) {
                _uiState.update { current ->
                    current.copy(
                        flacConversionState = current.flacConversionState?.copy(
                            isConfiguring = false,
                            selectedFormat = format,
                            isConverting = false,
                            errorMessage = "${s().conversionFailed}${t.localizedMessage ?: t.javaClass.simpleName}",
                            isStorageWarning = false
                        )
                    )
                }
            }
        }
    }

    fun cancelFlacConversion() {
        isFlacCancelled = true
        FlacConverter.cancelActiveConversion()
        flacConversionJob?.cancel()
        _uiState.update { it.copy(flacConversionState = null) }
    }

    fun dismissFlacConversionDialog() {
        _uiState.update { it.copy(flacConversionState = null) }
    }

    fun updateBubbleSettings(bubble: BubbleSettings) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateBubbleSettings(bubble)
        }
    }

    fun updateBubbleEnabled(enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateBubbleEnabled(enabled)
        }
    }

    fun updateBubblePosition(pos: BubblePosition) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateBubblePosition(pos)
        }
    }

    fun updateBubbleSize(size: BubbleSize) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateBubbleSize(size)
        }
    }

    fun updateBubbleTransparency(transparency: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateBubbleTransparency(transparency)
        }
    }

    fun updateBubbleStyle(style: BubbleStyle) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateBubbleStyle(style)
        }
    }

    fun updateBubbleShowOn(showOn: BubbleShowOn) {
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateBubbleShowOn(showOn)
        }
    }

    fun updateCameraCutoutPosition(position: CameraCutoutPosition) {
        val updated = _uiState.value.bubbleSettings.copy(cameraPosition = position)
        _uiState.update { it.copy(bubbleSettings = updated) }
        FloatingBubbleManager.sync(getApplication(), updated, engine.isPlaying.value)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateCameraCutoutPosition(position)
        }
    }

    fun updateDynamicDropEnabled(enabled: Boolean) {
        val updated = _uiState.value.bubbleSettings.copy(isDynamicDropEnabled = enabled)
        _uiState.update { it.copy(bubbleSettings = updated) }
        FloatingBubbleManager.sync(getApplication(), updated, engine.isPlaying.value)
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateDynamicDropEnabled(enabled)
        }
    }

    fun downloadWhisperModel() {
        viewModelScope.launch(Dispatchers.IO) {
            val result = WhisperModelManager.downloadDefaultModel(app)
            result.onSuccess { ready ->
                _uiState.update {
                    it.copy(
                        whisperModelState = ready,
                        whisperModelPath = ready.filePath
                    )
                }
            }
        }
    }

    fun importWhisperModel(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = WhisperModelManager.importLocalModel(app, uri)
            result.onSuccess { ready ->
                _uiState.update {
                    it.copy(
                        whisperModelState = ready,
                        whisperModelPath = ready.filePath
                    )
                }
            }
        }
    }

    fun deleteWhisperModel() {
        viewModelScope.launch(Dispatchers.IO) {
            WhisperModelManager.deleteModel(app, _uiState.value.whisperModelPath)
            _uiState.update {
                it.copy(
                    whisperModelState = WhisperModelState.NotInstalled,
                    whisperModelPath = ""
                )
            }
        }
    }

    fun toggleTranslationLanguagePack(language: AppLanguage) {
        if (language == AppLanguage.KAZAKH) return
        viewModelScope.launch(Dispatchers.IO) {
            val alreadyDownloaded = _uiState.value.downloadedTranslationLanguages.contains(language)
            if (alreadyDownloaded) {
                OfflineTranslator.deleteLanguagePack(language)
            } else {
                OfflineTranslator.downloadLanguagePack(language)
            }
            val refreshed = OfflineTranslator.getDownloadedLanguages()
            _uiState.update { it.copy(downloadedTranslationLanguages = refreshed) }
        }
    }

    fun setTypewriterAnimationEnabled(enabled: Boolean) {
        _uiState.update { it.copy(typewriterAnimationEnabled = enabled) }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateTypewriterAnimationEnabled(enabled)
        }
    }

    fun setEqSettingsSubTab(tab: com.example.presentation.screens.EqSettingsSubTab) {
        _uiState.update { state ->
            val effective = if (state.advancedModeEnabled) tab else com.example.presentation.screens.EqSettingsSubTab.SETTINGS
            state.copy(activeEqSettingsSubTab = effective)
        }
    }

    fun setAdvancedModeEnabled(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                advancedModeEnabled = enabled,
                activeEqSettingsSubTab = if (!enabled) {
                    com.example.presentation.screens.EqSettingsSubTab.SETTINGS
                } else {
                    state.activeEqSettingsSubTab
                }
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateImeAdvancedModeEnabled(enabled)
        }
    }

    fun setGraphicsPerformanceMode(mode: GraphicsPerformanceMode) {
        _uiState.update { it.copy(graphicsPerformanceMode = mode) }
        runCatching {
            val perfProfile = DevicePerformanceResolver.resolve(app, mode)
            engine.setVisualizerTargetFps(perfProfile.shaderTargetFps)
        }
        viewModelScope.launch(Dispatchers.IO) {
            preferences.updateGraphicsPerformanceMode(mode)
        }
    }

    fun generateWhisperSrtForTrack(track: Track) {
        if (track.isRadioStream) return
        viewModelScope.launch {
            val stringsSnapshot = s()
            val langSnapshot = _uiState.value.language
            val modelPath = _uiState.value.whisperModelPath

            _uiState.update {
                it.copy(
                    whisperSrtUiState = TrackWhisperSrtUiState(
                        trackTitle = track.title,
                        isGenerating = true,
                        progress = 0.04f,
                        stageMessage = WhisperSttEngine.formatWhisperStageMessage(WhisperStage.DECODING_AUDIO, stringsSnapshot)
                    )
                )
            }

            val uri = if (track.uri.startsWith("content://") || track.uri.startsWith("file://")) {
                Uri.parse(track.uri)
            } else {
                Uri.fromFile(java.io.File(track.uri))
            }

            val res = WhisperSttEngine.transcribeAudioFile(
                context = app,
                mediaUri = uri,
                mediaId = track.id,
                displayTitle = track.title,
                preferredModelPath = modelPath,
                languageHint = langSnapshot,
                targetTranslationLanguage = null,
                onProgress = { pct ->
                    _uiState.update { current ->
                        current.copy(
                            whisperSrtUiState = current.whisperSrtUiState?.copy(progress = pct)
                        )
                    }
                },
                onStageChange = { stage ->
                    val label = WhisperSttEngine.formatWhisperStageMessage(stage, stringsSnapshot)
                    _uiState.update { current ->
                        current.copy(
                            whisperSrtUiState = current.whisperSrtUiState?.copy(stageMessage = label)
                        )
                    }
                }
            )

            res.onSuccess { srtResult ->
                _uiState.update { current ->
                    current.copy(
                        currentTrackSrtCues = if (current.currentTrack?.id == track.id) srtResult.cues else current.currentTrackSrtCues,
                        whisperSrtUiState = TrackWhisperSrtUiState(
                            trackTitle = track.title,
                            isGenerating = false,
                            progress = 1f,
                            savedFileName = srtResult.fileName,
                            cues = srtResult.cues
                        )
                    )
                }
            }.onFailure { err ->
                val message = when (err) {
                    is WhisperModelNotInstalledException -> stringsSnapshot.whisperModelRequiredNotice
                    is WhisperNoSpeechDetectedException -> stringsSnapshot.whisperNoSpeechDetectedNotice
                    else -> err.localizedMessage ?: stringsSnapshot.subtitlesFailed
                }
                _uiState.update { current ->
                    current.copy(
                        whisperSrtUiState = TrackWhisperSrtUiState(
                            trackTitle = track.title,
                            isGenerating = false,
                            progress = 0f,
                            errorMessage = message
                        )
                    )
                }
            }
        }
    }

    fun dismissWhisperSrtDialog() {
        _uiState.update { it.copy(whisperSrtUiState = null) }
    }

    override fun onCleared() {
        super.onCleared()
        exoPlayerListener?.let { listener ->
            runCatching { engine.rawExoPlayer.removeListener(listener) }
            exoPlayerListener = null
        }
        ambientMaskingManager.release()
        acousticCocoonGenerator.release()
        if (isServiceBound) {
            runCatching { app.unbindService(playbackServiceConnection) }
            isServiceBound = false
            boundService = null
        }
        // Do NOT release LiquidAudioEngine here so Foreground PlaybackService keeps playing when UI is minimized or closed
    }
}
