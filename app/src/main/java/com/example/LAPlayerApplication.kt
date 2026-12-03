package com.example

import android.app.Application
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.Level
import com.arthenica.ffmpegkit.Signal
import com.example.data.local.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Custom Application class for LAPlayer:
 * Configures Coil ImageLoader caches and pre-warms Room database, FFmpegKitConfig & audio capabilities
 * asynchronously on Dispatchers.IO so the main thread stays unblocked at startup.
 */
class LAPlayerApplication : Application(), ImageLoaderFactory {

    companion object {
        private const val TAG = "LAPlayerApplication"
        private val ffmpegInitLock = Any()

        @Volatile
        var isFfmpegInitialized: Boolean = false
            private set

        @Volatile
        var ffmpegInitError: String? = null
            private set

        fun ensureFfmpegInitialized(): Boolean {
            if (isFfmpegInitialized) return true
            synchronized(ffmpegInitLock) {
                if (isFfmpegInitialized) return true
                return try {
                    val version = FFmpegKitConfig.getFFmpegVersion()
                    runCatching { FFmpegKitConfig.enableRedirection() }
                        .onFailure { Log.w(TAG, "FFmpegKitConfig.enableRedirection skipped: ${it.message}") }
                    runCatching { FFmpegKitConfig.setLogLevel(Level.AV_LOG_WARNING) }
                        .onFailure { Log.w(TAG, "FFmpegKitConfig.setLogLevel skipped: ${it.message}") }
                    runCatching { FFmpegKitConfig.ignoreSignal(Signal.SIGXCPU) }
                        .onFailure { Log.w(TAG, "FFmpegKitConfig.ignoreSignal skipped: ${it.message}") }
                    isFfmpegInitialized = true
                    ffmpegInitError = null
                    Log.d(TAG, "FFmpegKitConfig initialized cleanly ($version)")
                    true
                } catch (t: Throwable) {
                    val rootCause = t.cause ?: t
                    val detail = "${t.javaClass.simpleName}: ${t.localizedMessage ?: t.message ?: "init failed"} (cause=${rootCause.javaClass.simpleName}: ${rootCause.message})"
                    ffmpegInitError = detail
                    Log.e(TAG, "FFmpegKitConfig initialization failed cleanly: $detail", t)
                    false
                }
            }
        }
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            ensureFfmpegInitialized()
            try {
                AppDatabase.getInstance(applicationContext)
            } catch (t: Throwable) {
                Log.w(TAG, "Background DB warmup warning: ${t.message}")
            }
            try {
                NoiseSuppressor.isAvailable()
            } catch (t: Throwable) {
                Log.w(TAG, "NoiseSuppressor probe warning: ${t.message}")
            }
        }
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_covers_cache"))
                    .maxSizeBytes(100L * 1024 * 1024) // 100 MB
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }
}
