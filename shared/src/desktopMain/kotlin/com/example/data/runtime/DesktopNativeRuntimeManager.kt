package com.example.data.runtime

import com.example.data.prefs.DesktopPreferencesStore
import com.example.data.prefs.DesktopSettings
import com.example.domain.audio.EngineBackendType
import com.example.domain.runtime.NativeRuntimeManager
import com.example.domain.runtime.NativeRuntimeStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class DesktopNativeRuntimeManager(
    private val preferencesStore: DesktopPreferencesStore = DesktopPreferencesStore(),
    private val onVlcRuntimeUpdated: suspend (VlcProbeResult) -> EngineBackendType = { EngineBackendType.DESKTOP_JAVASOUND_FALLBACK }
) : NativeRuntimeManager {

    private var activeBackendOverride: EngineBackendType? = null

    private val _status = MutableStateFlow(buildStatusSync(runCatching { preferencesStore.load() }.getOrElse { DesktopSettings() }.let { it.customVlcDir to it.customFfmpegPath }))
    override val status: StateFlow<NativeRuntimeStatus> = _status.asStateFlow()

    override suspend fun probeRuntime(): NativeRuntimeStatus = withContext(Dispatchers.IO) {
        val prefs = runCatching { preferencesStore.load() }.getOrElse { DesktopSettings() }
        val vlc = DesktopNativeLocator.probeVlc(customDir = prefs.customVlcDir)
        val backend = onVlcRuntimeUpdated(vlc)
        activeBackendOverride = backend
        buildStatusSync(prefs.customVlcDir to prefs.customFfmpegPath, vlc, backend).also {
            _status.value = it
        }
    }

    override suspend fun configureCustomVlcDirectory(path: String): NativeRuntimeStatus = withContext(Dispatchers.IO) {
        val clean = path.trim()
        val updatedPrefs = preferencesStore.update { it.copy(customVlcDir = clean) }
        val vlc = DesktopNativeLocator.probeVlc(customDir = updatedPrefs.customVlcDir)
        val backend = onVlcRuntimeUpdated(vlc)
        activeBackendOverride = backend
        buildStatusSync(updatedPrefs.customVlcDir to updatedPrefs.customFfmpegPath, vlc, backend).also {
            _status.value = it
        }
    }

    override suspend fun configureCustomFfmpegPath(path: String): NativeRuntimeStatus = withContext(Dispatchers.IO) {
        val clean = path.trim()
        val updatedPrefs = preferencesStore.update { it.copy(customFfmpegPath = clean) }
        buildStatusSync(updatedPrefs.customVlcDir to updatedPrefs.customFfmpegPath).also {
            _status.value = it
        }
    }

    fun updateActiveBackend(backend: EngineBackendType, detail: String? = null) {
        activeBackendOverride = backend
        _status.value = _status.value.copy(
            activeBackend = backend,
            statusDetail = detail ?: _status.value.statusDetail
        )
    }

    private fun buildStatusSync(
        customPaths: Pair<String?, String?>,
        preProbedVlc: VlcProbeResult? = null,
        backendOverride: EngineBackendType? = activeBackendOverride
    ): NativeRuntimeStatus {
        val vlc = preProbedVlc ?: DesktopNativeLocator.probeVlc(customDir = customPaths.first)
        val ffmpeg = DesktopNativeLocator.probeFfmpeg(customPathOrDir = customPaths.second)
        val effectiveBackend = backendOverride ?: if (vlc.available) {
            EngineBackendType.DESKTOP_VLC_WASAPI
        } else {
            EngineBackendType.DESKTOP_JAVASOUND_FALLBACK
        }
        val detail = when {
            effectiveBackend == EngineBackendType.DESKTOP_VLC_WASAPI -> vlc.sourceDetail
            else -> "Java Sound Safe Fallback (${vlc.sourceDetail})"
        }
        return NativeRuntimeStatus(
            vlcAvailable = vlc.available,
            vlcDirectory = vlc.libraryDirectory,
            ffmpegAvailable = ffmpeg.available,
            ffmpegExecutablePath = ffmpeg.executablePath,
            activeBackend = effectiveBackend,
            statusDetail = detail
        )
    }
}
