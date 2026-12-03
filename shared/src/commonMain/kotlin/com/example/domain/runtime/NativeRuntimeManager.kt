package com.example.domain.runtime

import com.example.domain.audio.EngineBackendType
import kotlinx.coroutines.flow.StateFlow

data class NativeRuntimeStatus(
    val vlcAvailable: Boolean = true,
    val vlcDirectory: String? = null,
    val ffmpegAvailable: Boolean = true,
    val ffmpegExecutablePath: String? = null,
    val activeBackend: EngineBackendType = EngineBackendType.ANDROID_MEDIA3,
    val statusDetail: String? = null
)

interface NativeRuntimeManager {
    val status: StateFlow<NativeRuntimeStatus>
    suspend fun probeRuntime(): NativeRuntimeStatus
    suspend fun configureCustomVlcDirectory(path: String): NativeRuntimeStatus
    suspend fun configureCustomFfmpegPath(path: String): NativeRuntimeStatus
}
