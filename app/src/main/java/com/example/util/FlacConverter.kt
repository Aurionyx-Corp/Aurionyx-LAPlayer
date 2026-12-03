package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegKitConfig
import com.arthenica.ffmpegkit.FFmpegSession
import com.arthenica.ffmpegkit.FFmpegSessionCompleteCallback
import com.arthenica.ffmpegkit.LogCallback
import com.arthenica.ffmpegkit.ReturnCode
import com.arthenica.ffmpegkit.StatisticsCallback
import com.example.LAPlayerApplication
import com.example.domain.model.AudioExportFormat
import com.example.domain.model.Track
import com.example.presentation.localization.AppStrings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class StorageFullException(message: String) : Exception(message)
class ConversionException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class ConversionResult(
    val fileName: String,
    val uriString: String,
    val trackId: String,
    val fileSize: Long,
    val format: AudioExportFormat,
    val bitrateKbps: Int
)

object FlacConverter {

    private const val TAG = "AudioConverter"
    private const val CONVERTED_FOLDER_NAME = "LAPlayer Converted"
    private const val DEFAULT_MP3_BITRATE = 320
    private val activeSession = AtomicReference<FFmpegSession?>(null)
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    fun cancelActiveConversion() {
        activeSession.getAndSet(null)?.let { session ->
            try {
                FFmpegKit.cancel(session.sessionId)
            } catch (t: Throwable) {
                Log.w(TAG, "Error cancelling FFmpeg session: ${t.message}")
            }
        }
    }

    private fun showFfmpegErrorToast(context: Context, exactLog: String) {
        val toastText = if (exactLog.length > 280) exactLog.takeLast(280) else exactLog
        mainHandler.post {
            try {
                Toast.makeText(
                    context.applicationContext,
                    "FFmpegKitConfig: $toastText",
                    Toast.LENGTH_LONG
                ).show()
            } catch (_: Throwable) {
            }
        }
    }

    private fun collectExactFfmpegLog(
        session: FFmpegSession? = null,
        recentLogs: List<String> = emptyList(),
        throwable: Throwable? = null
    ): String {
        val parts = linkedSetOf<String>()

        throwable?.let { t ->
            val msg = t.localizedMessage ?: t.message
            parts.add("${t.javaClass.simpleName}${if (!msg.isNullOrBlank()) ": $msg" else ""}")
        }

        LAPlayerApplication.ffmpegInitError?.takeIf { it.isNotBlank() }?.let {
            parts.add(it)
        }

        val effectiveSession = session
            ?: runCatching { FFmpegKitConfig.getLastCompletedSession() as? FFmpegSession }.getOrNull()
            ?: runCatching { FFmpegKitConfig.getLastSession() as? FFmpegSession }.getOrNull()

        effectiveSession?.let { s ->
            runCatching { s.failStackTrace?.trim() }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { parts.add(it) }

            runCatching { s.allLogsAsString?.trim() }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { full ->
                    val tail = full.lineSequence()
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .toList()
                        .takeLast(5)
                        .joinToString(" | ")
                    if (tail.isNotBlank()) parts.add(tail)
                }

            runCatching { s.returnCode?.toString() }.getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.let { rc -> parts.add("rc=$rc") }
        }

        if (recentLogs.isNotEmpty()) {
            val tail = recentLogs.filter { it.isNotBlank() }.takeLast(4).joinToString(" | ")
            if (tail.isNotBlank()) parts.add(tail)
        }

        val combined = parts.joinToString(" • ").trim()
        return if (combined.isNotBlank()) combined else "FFmpegKitConfig conversion error"
    }

    /**
     * Extracts and converts audio from a Video file into any AudioExportFormat using FFmpeg (-vn).
     */
    suspend fun convertVideoToAudio(
        context: Context,
        videoTitle: String,
        videoUri: String,
        durationMs: Long,
        fileSizeBytes: Long,
        targetFormat: AudioExportFormat,
        bitrateKbps: Int,
        strings: AppStrings,
        onProgress: (percent: Int) -> Unit,
        isCancelled: () -> Boolean
    ): ConversionResult {
        val virtualTrack = Track(
            id = "video_src_${videoUri.hashCode()}",
            title = videoTitle.ifBlank { "Extracted Audio" },
            artist = "LAPlayer Video Extract",
            album = CONVERTED_FOLDER_NAME,
            durationMs = durationMs.coerceAtLeast(0L),
            uri = videoUri,
            folderName = CONVERTED_FOLDER_NAME,
            format = targetFormat.id,
            fileSize = fileSizeBytes.coerceAtLeast(1024L * 1024L)
        )
        return convertAudio(
            context = context,
            track = virtualTrack,
            targetFormat = targetFormat,
            bitrateKbps = bitrateKbps,
            strings = strings,
            onProgress = onProgress,
            isCancelled = isCancelled
        )
    }

    /**
     * Converts a given Track to the selected AudioExportFormat (FLAC, MP3, WAV, M4A, OGG)
     * using ffmpeg-kit-maintained on Dispatchers.IO and writes the output via MediaStore
     * on Android 10+ into Music/LAPlayer Converted.
     */
    suspend fun convertAudio(
        context: Context,
        track: Track,
        targetFormat: AudioExportFormat,
        bitrateKbps: Int,
        strings: AppStrings,
        onProgress: (percent: Int) -> Unit,
        isCancelled: () -> Boolean
    ): ConversionResult = withContext(Dispatchers.IO) {
        cancelActiveConversion()

        val workDir = File(context.cacheDir, "audio_converter").apply { mkdirs() }

        // 0. Ensure FFmpegKit native bridge is initialized cleanly before attempting conversion
        val ffmpegReady = try {
            LAPlayerApplication.ensureFfmpegInitialized()
        } catch (t: Throwable) {
            val exactLog = collectExactFfmpegLog(throwable = t)
            showFfmpegErrorToast(context, exactLog)
            throw ConversionException(exactLog, t)
        }
        if (!ffmpegReady) {
            val exactLog = collectExactFfmpegLog()
            showFfmpegErrorToast(context, exactLog)
            throw ConversionException(exactLog)
        }

        // 1. Storage validation against app cache working directory (no hardcoded /storage/emulated/0/)
        try {
            val stat = StatFs(workDir.absolutePath)
            val availableBytes = stat.availableBlocksLong * stat.blockSizeLong
            val multiplier = if (targetFormat == AudioExportFormat.WAV) 6L else 3L
            val requiredBytes = (track.fileSize * multiplier).coerceAtLeast(35L * 1024 * 1024)
            if (availableBytes < requiredBytes) {
                throw StorageFullException(
                    String.format(
                        strings.storageSpaceWarningDetails,
                        availableBytes / (1024 * 1024),
                        requiredBytes / (1024 * 1024)
                    )
                )
            }
        } catch (e: StorageFullException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Storage check warning: ${e.message}")
        }

        val sanitizedTitle = track.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        val baseName = if (sanitizedTitle.isNotBlank()) sanitizedTitle else "track_${System.currentTimeMillis()}"
        val uniqueStamp = System.currentTimeMillis()
        val cleanExt = resolveCleanExtension(track)
        var tempInput: File? = null
        val tempOutput = File(workDir, "out_${uniqueStamp}.${targetFormat.extension}")

        try {
            if (isCancelled()) {
                throw InterruptedException(strings.conversionCancelled)
            }

            if (track.uri.isBlank() || track.isRadioStream || track.isCueVirtual) {
                throw ConversionException(strings.errorOpenSourceFile)
            }

            // 2. Always ensure FFmpeg reads from a clean, directly-readable private cache file or accessible File
            val directInputFile = resolveDirectReadableFile(track.uri)
            val inputPath = if (directInputFile != null) {
                directInputFile.absolutePath
            } else {
                File(workDir, "in_${uniqueStamp}.$cleanExt").also { dest ->
                    tempInput = dest
                    copySourceToTempFile(context, track.uri, dest, strings)
                }.absolutePath
            }

            val verifiedInputFile = File(inputPath)
            if (!verifiedInputFile.exists() || !verifiedInputFile.isFile || !verifiedInputFile.canRead() || verifiedInputFile.length() <= 0L) {
                throw ConversionException("${strings.errorOpenSourceFile}: $inputPath")
            }

            if (isCancelled()) {
                throw InterruptedException(strings.conversionCancelled)
            }

            onProgress(2)

            val effectiveBitrate = if (bitrateKbps in 64..320) bitrateKbps else DEFAULT_MP3_BITRATE
            val args = buildFfmpegArguments(
                inputPath = inputPath,
                outputPath = tempOutput.absolutePath,
                targetFormat = targetFormat,
                bitrateKbps = effectiveBitrate
            )

            // 3. Execute FFmpeg conversion asynchronously on Dispatchers.IO with strict Throwable protection
            val knownDurationMs = track.durationMs.coerceAtLeast(0L)
            executeFfmpegAsync(
                context = context,
                args = args,
                knownDurationMs = knownDurationMs,
                strings = strings,
                isCancelled = isCancelled,
                onProgress = onProgress
            )

            if (isCancelled()) {
                throw InterruptedException(strings.conversionCancelled)
            }

            if (!tempOutput.exists() || tempOutput.length() <= 0L) {
                val exactLog = collectExactFfmpegLog()
                showFfmpegErrorToast(context, exactLog)
                throw ConversionException(exactLog)
            }

            // 4. Persist converted file via MediaStore (API 29+) into Music/LAPlayer Converted
            val saved = saveToMusicConvertedFolder(
                context = context,
                tempOutput = tempOutput,
                baseName = baseName,
                targetFormat = targetFormat,
                track = track,
                bitrateKbps = effectiveBitrate
            )

            onProgress(100)
            showConversionNotification(context, saved.fileName, strings)
            saved
        } catch (e: CancellationException) {
            throw e
        } catch (e: InterruptedException) {
            throw e
        } catch (e: StorageFullException) {
            throw e
        } catch (e: ConversionException) {
            throw e
        } catch (t: Throwable) {
            val exactLog = collectExactFfmpegLog(throwable = t)
            showFfmpegErrorToast(context, exactLog)
            throw ConversionException(exactLog, t)
        } finally {
            activeSession.set(null)
            runCatching { tempInput?.takeIf { it.exists() }?.delete() }
            runCatching { if (tempOutput.exists()) tempOutput.delete() }
        }
    }

    private fun resolveDirectReadableFile(uriString: String): File? {
        return try {
            when {
                uriString.startsWith("file://") -> {
                    val path = Uri.parse(uriString).path ?: return null
                    File(path).takeIf { it.exists() && it.isFile && it.canRead() && it.length() > 0L }
                }
                uriString.startsWith("/") -> {
                    File(uriString).takeIf { it.exists() && it.isFile && it.canRead() && it.length() > 0L }
                }
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun resolveCleanExtension(track: Track): String =
        FfmpegArgumentBuilder.resolveCleanExtension(track.uri, track.format)

    private fun copySourceToTempFile(
        context: Context,
        uriString: String,
        destFile: File,
        strings: AppStrings
    ) {
        try {
            val uri = Uri.parse(uriString)
            val inputStream = when {
                uriString.startsWith("content://") -> context.contentResolver.openInputStream(uri)
                uriString.startsWith("file://") -> FileInputStream(File(uri.path ?: uriString))
                else -> FileInputStream(File(uriString))
            } ?: throw ConversionException(strings.errorOpenSourceFile)

            inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 128 * 1024)
                }
            }
        } catch (e: ConversionException) {
            throw e
        } catch (t: Throwable) {
            throw ConversionException("${strings.errorOpenSourceFile}: ${t.localizedMessage ?: t.javaClass.simpleName}", t)
        }
    }

    internal fun buildFfmpegArguments(
        inputPath: String,
        outputPath: String,
        targetFormat: AudioExportFormat,
        bitrateKbps: Int
    ): Array<String> = FfmpegArgumentBuilder.buildArguments(
        inputPath = inputPath,
        outputPath = outputPath,
        targetFormat = targetFormat,
        bitrateKbps = bitrateKbps
    )

    private suspend fun executeFfmpegAsync(
        context: Context,
        args: Array<String>,
        knownDurationMs: Long,
        strings: AppStrings,
        isCancelled: () -> Boolean,
        onProgress: (Int) -> Unit
    ) = suspendCancellableCoroutine<Unit> { continuation ->
        var lastPercent = 2
        val effectiveDurationMs = AtomicLong(knownDurationMs)
        val recentLogs = ArrayDeque<String>(24)

        val completeCallback = FFmpegSessionCompleteCallback { completedSession ->
            activeSession.compareAndSet(completedSession, null)
            if (!continuation.isActive) return@FFmpegSessionCompleteCallback
            val rc = completedSession.returnCode
            when {
                ReturnCode.isCancel(rc) || isCancelled() -> {
                    continuation.resumeWithException(InterruptedException(strings.conversionCancelled))
                }
                ReturnCode.isSuccess(rc) -> {
                    onProgress(99)
                    continuation.resume(Unit)
                }
                else -> {
                    val snapshotLogs = synchronized(recentLogs) { recentLogs.toList() }
                    val exactLog = collectExactFfmpegLog(
                        session = completedSession,
                        recentLogs = snapshotLogs
                    )
                    Log.e(TAG, "FFmpeg failed ($rc): $exactLog")
                    showFfmpegErrorToast(context, exactLog)
                    continuation.resumeWithException(ConversionException(exactLog))
                }
            }
        }

        val logCallback = LogCallback { log ->
            val msg = log?.message ?: return@LogCallback
            synchronized(recentLogs) {
                if (recentLogs.size >= 24) recentLogs.removeFirst()
                recentLogs.addLast(msg.trim())
            }
            if (effectiveDurationMs.get() <= 0L) {
                parseDurationMsFromLog(msg)?.let { parsed ->
                    if (parsed > 0L) effectiveDurationMs.compareAndSet(0L, parsed)
                }
            }
        }

        var lastProgressDispatchMs = 0L
        val statisticsCallback = StatisticsCallback { statistics ->
            if (isCancelled() || !continuation.isActive) return@StatisticsCallback
            val timeMs = statistics.time
            val totalMs = effectiveDurationMs.get()
            val pct = when {
                timeMs > 0 && totalMs > 0L -> ((timeMs.toDouble() / totalMs.toDouble()) * 98.0).toInt().coerceIn(2, 99)
                timeMs > 0 -> (lastPercent + 3).coerceAtMost(95)
                else -> lastPercent
            }
            val nowMs = System.currentTimeMillis()
            if (pct > lastPercent && (pct - lastPercent >= 2 || nowMs - lastProgressDispatchMs >= 100L || pct >= 99)) {
                lastPercent = pct
                lastProgressDispatchMs = nowMs
                onProgress(pct)
            }
        }

        try {
            FFmpegKitConfig.getFFmpegVersion()
            val session = FFmpegKit.executeWithArgumentsAsync(
                args,
                completeCallback,
                logCallback,
                statisticsCallback
            )
            activeSession.set(session)
        } catch (t: Throwable) {
            val snapshotLogs = synchronized(recentLogs) { recentLogs.toList() }
            val exactLog = collectExactFfmpegLog(
                recentLogs = snapshotLogs,
                throwable = t
            )
            Log.e(TAG, "FFmpegKit execution error: $exactLog", t)
            showFfmpegErrorToast(context, exactLog)
            if (continuation.isActive) {
                continuation.resumeWithException(ConversionException(exactLog, t))
            }
            return@suspendCancellableCoroutine
        }

        continuation.invokeOnCancellation {
            cancelActiveConversion()
        }
    }

    internal fun parseDurationMsFromLog(line: String): Long? =
        FfmpegArgumentBuilder.parseDurationMsFromLog(line)

    private fun saveToMusicConvertedFolder(
        context: Context,
        tempOutput: File,
        baseName: String,
        targetFormat: AudioExportFormat,
        track: Track,
        bitrateKbps: Int
    ): ConversionResult {
        val fileSize = tempOutput.length()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val relativePath = "${Environment.DIRECTORY_MUSIC}/$CONVERTED_FOLDER_NAME"
            val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI

            fun buildContentValues(displayName: String): ContentValues = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Audio.Media.MIME_TYPE, targetFormat.mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Audio.Media.TITLE, track.title)
                put(MediaStore.Audio.Media.ARTIST, track.artist)
                put(MediaStore.Audio.Media.ALBUM, track.album)
                if (track.durationMs > 0L) {
                    put(MediaStore.Audio.Media.DURATION, track.durationMs)
                }
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }

            var finalDisplayName = "${baseName}.${targetFormat.extension}"
            var itemUri = runCatching {
                resolver.insert(collection, buildContentValues(finalDisplayName))
            }.getOrNull()

            if (itemUri == null) {
                finalDisplayName = "${baseName}_${System.currentTimeMillis() % 10000}.${targetFormat.extension}"
                itemUri = resolver.insert(collection, buildContentValues(finalDisplayName))
                    ?: throw ConversionException("MediaStore insert failed for $relativePath/$finalDisplayName")
            }

            try {
                resolver.openOutputStream(itemUri)?.use { out ->
                    FileInputStream(tempOutput).use { inp ->
                        inp.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: throw ConversionException("Unable to open MediaStore output stream")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(itemUri, doneValues, null, null)
            } catch (e: Exception) {
                runCatching { resolver.delete(itemUri, null, null) }
                throw e
            }

            val mediaId = runCatching { ContentUris.parseId(itemUri) }.getOrDefault(-1L)
            val trackId = if (mediaId > 0L) "local_$mediaId" else "conv_${System.currentTimeMillis()}"
            return ConversionResult(
                fileName = finalDisplayName,
                uriString = itemUri.toString(),
                trackId = trackId,
                fileSize = fileSize,
                format = targetFormat,
                bitrateKbps = if (targetFormat.isLossless) 0 else bitrateKbps
            )
        } else {
            val desiredFileName = "${baseName}.${targetFormat.extension}"
            val legacyMusicDir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
                ?: File(context.filesDir, "Music")
            val targetDir = File(legacyMusicDir, CONVERTED_FOLDER_NAME).apply { mkdirs() }

            var destFile = File(targetDir, desiredFileName)
            var counter = 1
            while (destFile.exists()) {
                destFile = File(targetDir, "${baseName}_$counter.${targetFormat.extension}")
                counter++
            }

            FileInputStream(tempOutput).use { inp ->
                FileOutputStream(destFile).use { out ->
                    inp.copyTo(out, bufferSize = 64 * 1024)
                }
            }

            MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf(targetFormat.mimeType)
            ) { path, uri ->
                Log.d(TAG, "MediaScanner registered converted file: $path ($uri)")
            }

            return ConversionResult(
                fileName = destFile.name,
                uriString = Uri.fromFile(destFile).toString(),
                trackId = "conv_${System.currentTimeMillis()}_${destFile.name.hashCode()}",
                fileSize = destFile.length(),
                format = targetFormat,
                bitrateKbps = if (targetFormat.isLossless) 0 else bitrateKbps
            )
        }
    }

    private fun showConversionNotification(
        context: Context,
        fileName: String,
        strings: AppStrings
    ) {
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channelId = "laplayer_conversion_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                strings.conversionChannelName,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = strings.conversionNotificationDesc
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(strings.appTitle)
            .setContentText("${strings.conversionComplete}$fileName")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        try {
            notificationManager.notify((System.currentTimeMillis() % 10000).toInt(), notif)
        } catch (_: Exception) {}
    }
}
