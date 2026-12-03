package com.example.util

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class PerformanceTier {
    LOW,
    BALANCED,
    HIGH
}

object DevicePerformanceHelper {

    @Volatile
    private var cachedTier: PerformanceTier? = null

    fun getPerformanceTier(context: Context): PerformanceTier {
        cachedTier?.let { return it }
        val computed = computeTier(context.applicationContext)
        cachedTier = computed
        return computed
    }

    private fun computeTier(context: Context): PerformanceTier {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memInfo = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(memInfo)
            val totalMemMb = if (memInfo.totalMem > 0L) memInfo.totalMem / (1024L * 1024L) else 4096L
            val isLowRam = am?.isLowRamDevice == true
            val memClass = am?.memoryClass ?: 256
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

            when {
                isLowRam || totalMemMb <= 3400L || memClass <= 128 || cores <= 4 -> PerformanceTier.LOW
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && totalMemMb >= 7500L && cores >= 8 -> PerformanceTier.HIGH
                else -> PerformanceTier.BALANCED
            }
        } catch (_: Throwable) {
            PerformanceTier.BALANCED
        }
    }

    /**
     * Target frame interval for continuous ambient/background visualizers & shaders.
     * Preserves crisp 60 FPS on HIGH/active playback while avoiding 120Hz GPU saturation
     * on mid/entry-level panels (e.g. Redmi Note 14 120Hz) and throttling ambient idle work.
     */
    fun frameIntervalNanos(tier: PerformanceTier, isPlaying: Boolean): Long {
        return when (tier) {
            PerformanceTier.LOW -> if (isPlaying) 33_000_000L else 66_000_000L // ~30fps / ~15fps idle
            PerformanceTier.BALANCED -> if (isPlaying) 16_500_000L else 48_000_000L // ~60fps / ~20fps idle
            PerformanceTier.HIGH -> if (isPlaying) 16_000_000L else 33_000_000L // ~60fps / ~30fps idle
        }
    }

    fun adaptiveBackdropBlurRadius(tier: PerformanceTier, requested: Dp): Dp {
        return when (tier) {
            PerformanceTier.LOW -> requested.coerceAtMost(18.dp)
            PerformanceTier.BALANCED -> requested.coerceAtMost(28.dp)
            PerformanceTier.HIGH -> requested
        }
    }

    fun adaptiveCardElevation(tier: PerformanceTier, requested: Dp, inScrollingList: Boolean = false): Dp {
        return when {
            tier == PerformanceTier.LOW -> if (inScrollingList) 2.dp else requested.coerceAtMost(6.dp)
            tier == PerformanceTier.BALANCED -> if (inScrollingList) 4.dp else requested.coerceAtMost(10.dp)
            else -> if (inScrollingList) requested.coerceAtMost(8.dp) else requested
        }
    }
}

@Composable
fun rememberDevicePerformanceTier(): PerformanceTier {
    val context = LocalContext.current
    return remember(context) { DevicePerformanceHelper.getPerformanceTier(context) }
}
