package com.example.domain.performance

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.concurrent.Volatile

enum class GraphicsPerformanceMode(val id: String) {
    AUTO("auto"),
    FULL("full"),
    LITE("lite");

    companion object {
        fun fromId(id: String): GraphicsPerformanceMode =
            entries.find { it.id.equals(id, ignoreCase = true) } ?: AUTO
    }
}

enum class DevicePerformanceTier {
    HIGH,
    BALANCED,
    LITE
}

@Immutable
data class PerformanceProfile(
    val tier: DevicePerformanceTier,
    val shaderTargetFps: Int,
    val backdropBlurDp: Dp,
    val visualizerBandCount: Int,
    val enableCardShadows: Boolean,
    val enableInteractiveSheen: Boolean,
    val enableWatermarkDetail: Boolean
) {
    val shaderFrameIntervalNanos: Long
        get() = 1_000_000_000L / shaderTargetFps.coerceAtLeast(15)

    companion object {
        fun forTier(tier: DevicePerformanceTier): PerformanceProfile = when (tier) {
            DevicePerformanceTier.HIGH -> PerformanceProfile(
                tier = DevicePerformanceTier.HIGH,
                shaderTargetFps = 60,
                backdropBlurDp = 70.dp,
                visualizerBandCount = 32,
                enableCardShadows = true,
                enableInteractiveSheen = true,
                enableWatermarkDetail = true
            )
            DevicePerformanceTier.BALANCED -> PerformanceProfile(
                tier = DevicePerformanceTier.BALANCED,
                shaderTargetFps = 30,
                backdropBlurDp = 34.dp,
                visualizerBandCount = 20,
                enableCardShadows = false,
                enableInteractiveSheen = true,
                enableWatermarkDetail = true
            )
            DevicePerformanceTier.LITE -> PerformanceProfile(
                tier = DevicePerformanceTier.LITE,
                shaderTargetFps = 24,
                backdropBlurDp = 16.dp,
                visualizerBandCount = 14,
                enableCardShadows = false,
                enableInteractiveSheen = false,
                enableWatermarkDetail = false
            )
        }
    }
}

val LocalPerformanceProfile = staticCompositionLocalOf {
    PerformanceProfile.forTier(DevicePerformanceTier.HIGH)
}

object DevicePerformanceResolver {

    @Volatile
    internal var cachedAutoTier: DevicePerformanceTier? = null

    private const val SDK_ANDROID_10 = 29
    private const val SDK_ANDROID_13 = 33

    fun resolveTier(
        totalRamMb: Long,
        cpuCores: Int,
        isLowRamDevice: Boolean,
        isPowerSave: Boolean,
        sdkInt: Int,
        mode: GraphicsPerformanceMode
    ): DevicePerformanceTier {
        return when (mode) {
            GraphicsPerformanceMode.FULL -> DevicePerformanceTier.HIGH
            GraphicsPerformanceMode.LITE -> DevicePerformanceTier.LITE
            GraphicsPerformanceMode.AUTO -> when {
                isPowerSave || isLowRamDevice -> DevicePerformanceTier.LITE
                totalRamMb in 1..4300 || cpuCores <= 4 || sdkInt < SDK_ANDROID_10 ->
                    DevicePerformanceTier.LITE
                totalRamMb in 4301..6400 || cpuCores <= 6 || sdkInt < SDK_ANDROID_13 ->
                    DevicePerformanceTier.BALANCED
                totalRamMb >= 7500 && cpuCores >= 8 && sdkInt >= SDK_ANDROID_13 ->
                    DevicePerformanceTier.HIGH
                else -> DevicePerformanceTier.BALANCED
            }
        }
    }

    fun resolveDesktop(
        totalRamMb: Long = 8192L,
        cpuCores: Int = 8,
        mode: GraphicsPerformanceMode = GraphicsPerformanceMode.AUTO
    ): PerformanceProfile {
        val tier = resolveTier(
            totalRamMb = totalRamMb,
            cpuCores = cpuCores.coerceAtLeast(1),
            isLowRamDevice = false,
            isPowerSave = false,
            sdkInt = SDK_ANDROID_13,
            mode = mode
        )
        return PerformanceProfile.forTier(tier)
    }
}
