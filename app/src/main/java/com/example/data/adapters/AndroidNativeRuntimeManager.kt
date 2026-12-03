package com.example.data.adapters

import com.example.LAPlayerApplication
import com.example.domain.audio.EngineBackendType
import com.example.domain.runtime.NativeRuntimeManager
import com.example.domain.runtime.NativeRuntimeStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AndroidNativeRuntimeManager : NativeRuntimeManager {

    private val _status = MutableStateFlow(buildStatus())
    override val status: StateFlow<NativeRuntimeStatus> = _status.asStateFlow()

    override suspend fun probeRuntime(): NativeRuntimeStatus {
        LAPlayerApplication.ensureFfmpegInitialized()
        return buildStatus().also { _status.value = it }
    }

    override suspend fun configureCustomVlcDirectory(path: String): NativeRuntimeStatus {
        return status.value
    }

    override suspend fun configureCustomFfmpegPath(path: String): NativeRuntimeStatus {
        return status.value
    }

    private fun buildStatus(): NativeRuntimeStatus = NativeRuntimeStatus(
        vlcAvailable = false,
        vlcDirectory = null,
        ffmpegAvailable = LAPlayerApplication.isFfmpegInitialized,
        ffmpegExecutablePath = null,
        activeBackend = EngineBackendType.ANDROID_MEDIA3,
        statusDetail = "Media3 ExoPlayer + Android AudioFX"
    )
}
