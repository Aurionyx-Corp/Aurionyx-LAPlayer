package com.example.domain.performance

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager

fun DevicePerformanceResolver.resolve(
    context: Context,
    mode: GraphicsPerformanceMode = GraphicsPerformanceMode.AUTO
): PerformanceProfile {
    val autoTier = cachedAutoTier ?: detectDeviceTier(context.applicationContext).also {
        cachedAutoTier = it
    }
    val effectiveTier = when (mode) {
        GraphicsPerformanceMode.FULL -> DevicePerformanceTier.HIGH
        GraphicsPerformanceMode.LITE -> DevicePerformanceTier.LITE
        GraphicsPerformanceMode.AUTO -> {
            if (isPowerSaveActive(context)) DevicePerformanceTier.LITE else autoTier
        }
    }
    return PerformanceProfile.forTier(effectiveTier)
}

private fun detectDeviceTier(context: Context): DevicePerformanceTier {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val isLowRam = am?.isLowRamDevice == true
    val totalRamMb = try {
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        if (info.totalMem > 0L) info.totalMem / (1024L * 1024L)
        else ((am?.memoryClass ?: 256) * 24L)
    } catch (_: Throwable) {
        4096L
    }
    val cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
    return DevicePerformanceResolver.resolveTier(
        totalRamMb = totalRamMb,
        cpuCores = cpuCores,
        isLowRamDevice = isLowRam,
        isPowerSave = false,
        sdkInt = Build.VERSION.SDK_INT,
        mode = GraphicsPerformanceMode.AUTO
    )
}

private fun isPowerSaveActive(context: Context): Boolean {
    return try {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isPowerSaveMode == true
    } catch (_: Throwable) {
        false
    }
}
