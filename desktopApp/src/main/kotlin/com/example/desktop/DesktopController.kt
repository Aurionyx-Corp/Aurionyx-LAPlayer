package com.example.desktop

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.data.audio.ResilientDesktopAudioEngine
import com.example.data.cover.DesktopAutoCoverArtManager
import com.example.data.converter.DesktopFfmpegConverter
import com.example.data.prefs.DesktopPreferencesStore
import com.example.data.prefs.DesktopSettings
import com.example.data.runtime.DesktopNativeRuntimeManager
import com.example.data.scanner.DesktopFileScanner
import com.example.domain.audio.BuiltInEqualizerPresets
import com.example.domain.audio.EqualizerSpec
import com.example.domain.converter.ConvertedAudioResult
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.domain.model.AudioExportFormat
import com.example.domain.model.EqualizerPreset
import com.example.domain.model.Track
import com.example.domain.runtime.NativeRuntimeStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.swing.JFileChooser
import javax.swing.SwingUtilities

enum class DesktopTab {
    LIBRARY,
    EQUALIZER,
    CONVERTER,
    SETTINGS
}

data class DesktopConversionProgress(
    val isRunning: Boolean = false,
    val activeTrackTitle: String = "",
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val currentPercent: Int = 0,
    val results: List<ConvertedAudioResult> = emptyList(),
    val errorMessage: String? = null
)

class DesktopController {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val prefsStore = DesktopPreferencesStore()
    val audioEngine = ResilientDesktopAudioEngine(prefsStore)
    val runtimeManager = DesktopNativeRuntimeManager(prefsStore) { vlcProbe ->
        audioEngine.switchForVlcProbe(vlcProbe)
    }
    val fileScanner = DesktopFileScanner()
    private val coverArtManager = DesktopAutoCoverArtManager()
    val batchConverter = DesktopFfmpegConverter(prefsStore)

    private val initialSettingsLoad = runCatching { prefsStore.load() }
    var settings by mutableStateOf(initialSettingsLoad.getOrElse { DesktopSettings() })
        private set
    var settingsError by mutableStateOf(initialSettingsLoad.exceptionOrNull()?.message)
        private set
    var settingsRecoveryRequired by mutableStateOf(initialSettingsLoad.isFailure)
        private set

    var activeTab by mutableStateOf(DesktopTab.LIBRARY)
    var searchQuery by mutableStateOf("")
    val libraryTracks = mutableStateListOf<Track>()
    var isScanning by mutableStateOf(false)
        private set
    var scanError by mutableStateOf<String?>(null)
        private set

    var showNativeSetupDialog by mutableStateOf(false)
    var showDownloadGuide by mutableStateOf(false)

    val selectedConverterTrackIds = mutableStateListOf<String>()
    var converterFormat by mutableStateOf(AudioExportFormat.FLAC)
    var converterBitrateKbps by mutableStateOf(320)
    var conversionProgress by mutableStateOf(DesktopConversionProgress())
        private set

    @Volatile
    private var cancelConversionFlag = false
    private var conversionJob: Job? = null
    private var coverLookupJob: Job? = null

    val runtimeStatus: StateFlow<NativeRuntimeStatus> = runtimeManager.status

    init {
        scope.launch {
            runtimeManager.probeRuntime()
            scanLibrary()
        }
    }

    fun scanLibrary() {
        scope.launch {
            isScanning = true
            scanError = null
            try {
                val scanned = fileScanner.scanLibrary(settings.libraryFolders)
                libraryTracks.clear()
                libraryTracks.addAll(scanned)

                // Resolve missing artwork in the background so the library appears immediately.
                coverLookupJob?.cancel()
                coverLookupJob = scope.launch {
                    scanned.forEach { scannedTrack ->
                        if (scannedTrack.albumArtUri.isNullOrBlank()) {
                            val coverUri = coverArtManager.searchAndDownloadCover(scannedTrack)
                            if (!coverUri.isNullOrBlank()) {
                                val index = libraryTracks.indexOfFirst { it.id == scannedTrack.id }
                                if (index >= 0) {
                                    libraryTracks[index] = libraryTracks[index].copy(albumArtUri = coverUri)
                                }
                            }
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Keep the last successfully loaded library visible if a folder becomes
                // unavailable or a scan fails; do not leave the UI in a permanent loading state.
                scanError = error.message?.takeIf { it.isNotBlank() }
                    ?: "Unable to scan the selected music folders."
            } finally {
                isScanning = false
            }
        }
    }

    fun pickAndAddMusicFolder() {
        pickFolderOnSwing("Select Music Folder") { selected ->
            if (!selected.isNullOrBlank()) {
                val updatedFolders = (settings.libraryFolders + selected).distinct()
                updateSettings({ it.copy(libraryFolders = updatedFolders) }) {
                    scanLibrary()
                }
            }
        }
    }

    fun removeMusicFolder(folder: String) {
        val updatedFolders = settings.libraryFolders.filterNot { it == folder }
        updateSettings({ it.copy(libraryFolders = updatedFolders) }) {
            scanLibrary()
        }
    }

    fun pickAndConfigureVlcFolder() {
        pickFolderOnSwing("Select VLC Directory (containing libvlc.dll)") { selected ->
            if (!selected.isNullOrBlank()) {
                scope.launch {
                    try {
                        runtimeManager.configureCustomVlcDirectory(selected)
                        settings = prefsStore.load()
                        settingsError = null
                    } catch (error: Exception) {
                        settingsError = error.message?.takeIf { it.isNotBlank() }
                            ?: "Unable to save the VLC directory setting."
                    }
                }
            }
        }
    }

    fun pickAndConfigureFfmpegLocation() {
        pickFileOrFolderOnSwing("Select FFmpeg Directory or ffmpeg.exe") { selected ->
            if (!selected.isNullOrBlank()) {
                scope.launch {
                    try {
                        runtimeManager.configureCustomFfmpegPath(selected)
                        settings = prefsStore.load()
                        settingsError = null
                    } catch (error: Exception) {
                        settingsError = error.message?.takeIf { it.isNotBlank() }
                            ?: "Unable to save the FFmpeg path setting."
                    }
                }
            }
        }
    }

    fun playFromLibrary(track: Track) {
        val visible = filteredTracks()
        val idx = visible.indexOfFirst { it.id == track.id }.takeIf { it >= 0 } ?: 0
        scope.launch {
            audioEngine.setQueue(visible.ifEmpty { listOf(track) }, idx, playImmediately = true)
        }
    }

    fun togglePlayPause() {
        scope.launch {
            if (audioEngine.state.value.isPlaying) {
                audioEngine.pause()
            } else if (audioEngine.state.value.currentTrack == null && libraryTracks.isNotEmpty()) {
                audioEngine.setQueue(libraryTracks.toList(), 0, playImmediately = true)
            } else {
                audioEngine.play()
            }
        }
    }

    fun skipNext() {
        scope.launch { audioEngine.skipNext() }
    }

    fun skipPrevious() {
        scope.launch { audioEngine.skipPrevious() }
    }

    fun seekTo(posMs: Long) {
        scope.launch { audioEngine.seekTo(posMs) }
    }

    fun setVolume(vol: Float) {
        val safe = vol.coerceIn(0f, 1f)
        updateSettings({ it.copy(volume = safe) }) {
            scope.launch { audioEngine.setVolume(safe) }
        }
    }

    fun setGaplessEnabled(enabled: Boolean) {
        updateSettings({ it.copy(gaplessEnabled = enabled) }) {
            scope.launch { audioEngine.setGaplessEnabled(enabled) }
        }
    }

    fun setClarityMode(enabled: Boolean) {
        updateSettings({ it.copy(clarityMode = enabled) }) {
            scope.launch { audioEngine.setClarityMode(enabled) }
        }
    }

    fun setBassBoost(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        updateSettings({ it.copy(bassBoostPercent = clamped) }) {
            scope.launch { audioEngine.setBassBoost(clamped) }
        }
    }

    fun setPreampDb(gainDb: Float) {
        val clamped = EqualizerSpec.clampPreamp(gainDb)
        updateSettings({ it.copy(preampDb = clamped) }) {
            scope.launch { audioEngine.setPreampDb(clamped) }
        }
    }

    fun setBandGain(index: Int, gainDb: Float) {
        val mutable = EqualizerSpec.resampleTo10Bands(settings.equalizerGains10).toMutableList()
        if (index !in mutable.indices) return
        mutable[index] = EqualizerSpec.clampGain(gainDb)
        updateSettings({
            it.copy(equalizerGains10 = mutable, equalizerPresetName = "Custom")
        }) {
            scope.launch { audioEngine.setEqualizerGains(mutable) }
        }
    }

    fun applyPreset(preset: EqualizerPreset) {
        val norm = EqualizerSpec.resampleTo10Bands(preset.gains)
        updateSettings({
            it.copy(equalizerPresetName = preset.name, equalizerGains10 = norm)
        }) {
            scope.launch { audioEngine.setEqualizerGains(norm) }
        }
    }

    fun setTheme(theme: AppTheme) {
        updateSettings({ it.copy(theme = theme) })
    }

    fun setLanguage(language: AppLanguage) {
        updateSettings({ it.copy(language = language) })
    }

    fun setShowInAppKeyboard(enabled: Boolean) {
        updateSettings({ it.copy(showInAppKeyboard = enabled) })
    }

    fun recoverSettings() {
        try {
            settings = prefsStore.resetToDefaultsPreservingBackup()
            settingsRecoveryRequired = false
            settingsError = null
            scanLibrary()
        } catch (error: Exception) {
            settingsError = error.message?.takeIf { it.isNotBlank() }
                ?: "Unable to recover LAPlayer settings."
        }
    }

    private fun updateSettings(
        transform: (DesktopSettings) -> DesktopSettings,
        afterPersisted: (DesktopSettings) -> Unit = {}
    ) {
        if (settingsRecoveryRequired) {
            settingsError = "Restore default settings before changing preferences."
            return
        }
        try {
            val updated = prefsStore.update(transform)
            settings = updated
            settingsError = null
            afterPersisted(updated)
        } catch (error: Exception) {
            settingsError = error.message?.takeIf { it.isNotBlank() }
                ?: "Unable to save LAPlayer settings."
        }
    }

    fun toggleConverterSelection(trackId: String) {
        if (trackId in selectedConverterTrackIds) {
            selectedConverterTrackIds.remove(trackId)
        } else {
            selectedConverterTrackIds.add(trackId)
        }
    }

    fun startBatchConversion() {
        val targets = libraryTracks.filter { it.id in selectedConverterTrackIds }
        if (targets.isEmpty()) return
        if (!runtimeStatus.value.ffmpegAvailable) {
            showNativeSetupDialog = true
            return
        }
        cancelConversionFlag = false
        conversionJob?.cancel()
        conversionJob = scope.launch {
            val outResults = mutableListOf<ConvertedAudioResult>()
            conversionProgress = DesktopConversionProgress(
                isRunning = true,
                totalCount = targets.size
            )
            try {
                targets.forEachIndexed { idx, track ->
                    if (cancelConversionFlag) throw InterruptedException("Cancelled")
                    conversionProgress = conversionProgress.copy(
                        activeTrackTitle = track.title,
                        completedCount = idx,
                        currentPercent = 0,
                        errorMessage = null
                    )
                    val res = batchConverter.convertTrack(
                        track = track,
                        targetFormat = converterFormat,
                        bitrateKbps = converterBitrateKbps,
                        outputDirectory = null,
                        onProgress = { pct ->
                            conversionProgress = conversionProgress.copy(currentPercent = pct)
                        },
                        isCancelled = { cancelConversionFlag }
                    )
                    outResults += res
                    conversionProgress = conversionProgress.copy(
                        completedCount = idx + 1,
                        currentPercent = 100,
                        results = outResults.toList()
                    )
                }
                conversionProgress = conversionProgress.copy(isRunning = false)
                scanLibrary()
            } catch (t: Throwable) {
                conversionProgress = conversionProgress.copy(
                    isRunning = false,
                    errorMessage = t.message ?: "Conversion error"
                )
            }
        }
    }

    fun cancelBatchConversion() {
        cancelConversionFlag = true
        batchConverter.cancelActive()
    }

    fun filteredTracks(): List<Track> {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) return libraryTracks.toList()
        return libraryTracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q) ||
                it.format.lowercase().contains(q)
        }
    }

    fun shutdown() {
        conversionJob?.cancel()
        coverLookupJob?.cancel()
        audioEngine.release()
        scope.cancel()
    }

    private fun pickFolderOnSwing(dialogTitle: String, onResult: (String?) -> Unit) {
        scope.launch {
            val chosen = withContext(Dispatchers.IO) {
                var resultPath: String? = null
                SwingUtilities.invokeAndWait {
                    val chooser = JFileChooser().apply {
                        this.dialogTitle = dialogTitle
                        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                        isAcceptAllFileFilterUsed = false
                    }
                    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                        resultPath = chooser.selectedFile?.absolutePath
                    }
                }
                resultPath
            }
            onResult(chosen)
        }
    }

    private fun pickFileOrFolderOnSwing(dialogTitle: String, onResult: (String?) -> Unit) {
        scope.launch {
            val chosen = withContext(Dispatchers.IO) {
                var resultPath: String? = null
                SwingUtilities.invokeAndWait {
                    val chooser = JFileChooser().apply {
                        this.dialogTitle = dialogTitle
                        fileSelectionMode = JFileChooser.FILES_AND_DIRECTORIES
                    }
                    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                        val f: File? = chooser.selectedFile
                        resultPath = f?.absolutePath
                    }
                }
                resultPath
            }
            onResult(chosen)
        }
    }
}
