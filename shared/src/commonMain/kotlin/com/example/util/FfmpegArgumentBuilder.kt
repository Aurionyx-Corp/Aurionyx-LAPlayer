package com.example.util

import com.example.domain.model.AudioExportFormat

object FfmpegArgumentBuilder {

    private val durationRegex = Regex("""Duration:\s*(\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?""")

    fun resolveCleanExtension(uriOrPath: String, formatFallback: String): String {
        val cleanedUri = uriOrPath
            .substringBefore('?')
            .substringBefore('#')
        val lastSegment = cleanedUri.substringAfterLast('/', cleanedUri)
        val ext = lastSegment
            .substringAfterLast('.', "")
            .lowercase()
            .filter { it.isLetterOrDigit() }
        if (ext.length in 2..5) {
            return ext
        }
        val fromFormat = formatFallback
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .take(5)
        return if (fromFormat.length in 2..5) fromFormat else "audio"
    }

    fun buildArguments(
        inputPath: String,
        outputPath: String,
        targetFormat: AudioExportFormat,
        bitrateKbps: Int
    ): Array<String> {
        val safeBitrate = bitrateKbps.coerceIn(96, 320)
        val args = mutableListOf(
            "-y",
            "-i", inputPath,
            "-vn"
        )
        when (targetFormat) {
            AudioExportFormat.FLAC -> args.addAll(listOf("-c:a", "flac"))
            AudioExportFormat.MP3 -> args.addAll(listOf("-c:a", "libmp3lame", "-b:a", "${safeBitrate}k"))
            AudioExportFormat.WAV -> args.addAll(listOf("-c:a", "pcm_s16le"))
            AudioExportFormat.M4A -> args.addAll(listOf("-c:a", "aac", "-b:a", "${safeBitrate}k"))
            AudioExportFormat.OGG -> args.addAll(listOf("-c:a", "libvorbis", "-b:a", "${safeBitrate}k"))
        }
        args.add(outputPath)
        return args.toTypedArray()
    }

    fun parseDurationMsFromLog(line: String): Long? {
        val match = durationRegex.find(line) ?: return null
        val hours = match.groupValues[1].toLongOrNull() ?: return null
        val mins = match.groupValues[2].toLongOrNull() ?: return null
        val secs = match.groupValues[3].toLongOrNull() ?: return null
        val fracStr = match.groupValues[4]
        val fracMs = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return ((hours * 3600L + mins * 60L + secs) * 1000L) + fracMs
    }
}
