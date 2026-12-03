package com.example.data.converter

import com.example.data.prefs.DesktopPreferencesStore
import com.example.data.runtime.DesktopNativeLocator
import com.example.domain.converter.AudioBatchConverter
import com.example.domain.converter.ConvertedAudioResult
import com.example.domain.model.AudioExportFormat
import com.example.domain.model.Track
import com.example.util.FfmpegArgumentBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.URI
import java.util.concurrent.atomic.AtomicReference

class DesktopFfmpegConverter(
    private val preferencesStore: DesktopPreferencesStore = DesktopPreferencesStore()
) : AudioBatchConverter {

    private val activeProcess = AtomicReference<Process?>(null)
    private val timeRegex = Regex("""time=(\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?""")

    override suspend fun isConverterReady(): Boolean = withContext(Dispatchers.IO) {
        val prefs = preferencesStore.load()
        DesktopNativeLocator.probeFfmpeg(customPathOrDir = prefs.customFfmpegPath).available
    }

    override suspend fun convertTrack(
        track: Track,
        targetFormat: AudioExportFormat,
        bitrateKbps: Int,
        outputDirectory: String?,
        onProgress: (percent: Int) -> Unit,
        isCancelled: () -> Boolean
    ): ConvertedAudioResult = withContext(Dispatchers.IO) {
        val prefs = preferencesStore.load()
        val probe = DesktopNativeLocator.probeFfmpeg(customPathOrDir = prefs.customFfmpegPath)
        val ffmpegExe = probe.executablePath
            ?: throw IllegalStateException("FFmpeg executable not found. Select ffmpeg.exe in Setup or bundle it into resources/windows/ffmpeg/.")

        val sourceFile = resolveFile(track.uri)
            ?: throw IllegalArgumentException("Source file is not accessible: ${track.uri}")
        if (!sourceFile.exists() || !sourceFile.isFile) {
            throw IllegalArgumentException("Source file does not exist: ${sourceFile.absolutePath}")
        }

        val outDir = if (!outputDirectory.isNullOrBlank()) {
            File(outputDirectory).apply { mkdirs() }
        } else {
            File(sourceFile.parentFile ?: DesktopPreferencesStore.defaultConfigDir(), "LAPlayer Converted")
                .apply { mkdirs() }
        }

        val safeTitle = track.title
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .trim()
            .ifBlank { sourceFile.nameWithoutExtension }

        var outFile = File(outDir, "$safeTitle.${targetFormat.extension}")
        var suffix = 1
        while (outFile.exists() && outFile.absolutePath.equals(sourceFile.absolutePath, ignoreCase = true)) {
            outFile = File(outDir, "${safeTitle}_$suffix.${targetFormat.extension}")
            suffix++
        }

        val args = FfmpegArgumentBuilder.buildArguments(
            inputPath = sourceFile.absolutePath,
            outputPath = outFile.absolutePath,
            targetFormat = targetFormat,
            bitrateKbps = bitrateKbps
        )

        val command = mutableListOf(ffmpegExe).apply { addAll(args) }
        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()
        activeProcess.set(process)

        var totalDurationMs = track.durationMs.coerceAtLeast(0L)
        val tailLogs = ArrayDeque<String>(12)

        try {
            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    if (isCancelled()) {
                        process.destroyForcibly()
                        throw InterruptedException("Conversion cancelled")
                    }
                    if (tailLogs.size >= 12) tailLogs.removeFirst()
                    tailLogs.addLast(line)

                    if (totalDurationMs <= 0L) {
                        FfmpegArgumentBuilder.parseDurationMsFromLog(line)?.let { parsed ->
                            totalDurationMs = parsed
                        }
                    }

                    val timeMatch = timeRegex.find(line)
                    if (timeMatch != null && totalDurationMs > 0L) {
                        val h = timeMatch.groupValues[1].toLongOrNull() ?: 0L
                        val m = timeMatch.groupValues[2].toLongOrNull() ?: 0L
                        val s = timeMatch.groupValues[3].toLongOrNull() ?: 0L
                        val frac = timeMatch.groupValues[4].padEnd(2, '0').take(2).toLongOrNull() ?: 0L
                        val currentMs = ((h * 3600L + m * 60L + s) * 1000L) + frac * 10L
                        val pct = ((currentMs * 100f) / totalDurationMs.toFloat()).toInt().coerceIn(0, 99)
                        onProgress(pct)
                    }
                    line = reader.readLine()
                }
            }

            val exitCode = process.waitFor()
            if (isCancelled()) {
                runCatching { outFile.delete() }
                throw InterruptedException("Conversion cancelled")
            }
            if (exitCode != 0 || !outFile.exists()) {
                val detail = tailLogs.takeLast(4).joinToString(" | ")
                throw IllegalStateException("FFmpeg exited with code $exitCode: $detail")
            }

            onProgress(100)
            ConvertedAudioResult(
                fileName = outFile.name,
                outputPathOrUri = outFile.toURI().toString(),
                trackId = "win_conv_${outFile.absolutePath.hashCode().toUInt()}",
                fileSizeBytes = outFile.length(),
                format = targetFormat,
                bitrateKbps = if (targetFormat.isLossless) 0 else bitrateKbps.coerceIn(96, 320)
            )
        } finally {
            activeProcess.compareAndSet(process, null)
        }
    }

    override fun cancelActive() {
        activeProcess.getAndSet(null)?.let { proc ->
            runCatching { proc.destroyForcibly() }
        }
    }

    private fun resolveFile(uriOrPath: String): File? {
        return runCatching {
            if (uriOrPath.startsWith("file:", ignoreCase = true)) {
                File(URI(uriOrPath))
            } else {
                File(uriOrPath)
            }
        }.getOrNull()
    }
}
