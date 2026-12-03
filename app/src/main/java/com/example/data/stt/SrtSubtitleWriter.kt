package com.example.data.stt

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.subtitles.SubtitleCue
import com.example.domain.model.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Formats, parses, persists (via MediaStore Documents/LAPlayer/Subtitles),
 * and auto-attaches generated .srt subtitles to audio and video items.
 */
object SrtSubtitleWriter {

    private const val PREFS_NAME = "laplayer_srt_attachments"
    private const val KEY_PREFIX = "srt_uri_"
    private const val KEY_LANG_PREFIX = "srt_lang_"

    private val srtTimestampRegex = Regex(
        """(\d{2}):(\d{2}):(\d{2})[,.](\d{3})\s*-->\s*(\d{2}):(\d{2}):(\d{2})[,.](\d{3})"""
    )

    fun formatSrtTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val minutes = (safe % 3_600_000L) / 60_000L
        val seconds = (safe % 60_000L) / 1_000L
        val millis = safe % 1_000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, seconds, millis)
    }

    fun parseSrtTimestamp(hours: String, minutes: String, seconds: String, millis: String): Long {
        val h = hours.toLongOrNull() ?: 0L
        val m = minutes.toLongOrNull() ?: 0L
        val s = seconds.toLongOrNull() ?: 0L
        val ms = millis.toLongOrNull() ?: 0L
        return ((h * 3600L + m * 60L + s) * 1000L) + ms
    }

    fun serializeCuesToSrt(
        cues: List<SubtitleCue>,
        language: AppLanguage,
        useTranslatedText: Boolean = false
    ): String {
        val sb = StringBuilder()
        cues.forEachIndexed { idx, cue ->
            sb.append(idx + 1).append('\n')
            sb.append(formatSrtTimestamp(cue.startMs))
                .append(" --> ")
                .append(formatSrtTimestamp(cue.endMs.coerceAtLeast(cue.startMs + 200L)))
                .append('\n')
            sb.append(cue.getTextForLanguage(language, useTranslatedText).trim())
                .append("\n\n")
        }
        return sb.toString()
    }

    fun parseSrtToCues(
        srtContent: String,
        targetLanguage: AppLanguage = AppLanguage.ENGLISH
    ): List<SubtitleCue> {
        val normalized = srtContent.replace("\r\n", "\n").trim()
        if (normalized.isEmpty()) return emptyList()

        val blocks = normalized.split(Regex("\n\\s*\n"))
        val cues = mutableListOf<SubtitleCue>()
        var autoId = 1

        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
            if (lines.size < 2) continue

            val matchIdx = lines.indexOfFirst { srtTimestampRegex.containsMatchIn(it) }
            if (matchIdx < 0) continue

            val match = srtTimestampRegex.find(lines[matchIdx]) ?: continue
            val startMs = parseSrtTimestamp(
                match.groupValues[1],
                match.groupValues[2],
                match.groupValues[3],
                match.groupValues[4]
            )
            val endMs = parseSrtTimestamp(
                match.groupValues[5],
                match.groupValues[6],
                match.groupValues[7],
                match.groupValues[8]
            )
            val text = lines.drop(matchIdx + 1).joinToString("\n").trim()
            if (text.isNotEmpty()) {
                cues.add(
                    SubtitleCue(
                        id = autoId++,
                        startMs = startMs,
                        endMs = endMs.coerceAtLeast(startMs + 250L),
                        originalText = text,
                        translations = mapOf(targetLanguage to text)
                    )
                )
            }
        }
        return cues
    }

    suspend fun saveSrtToMediaStore(
        context: Context,
        mediaId: String,
        displayTitle: String,
        cues: List<SubtitleCue>,
        language: AppLanguage,
        useTranslatedText: Boolean = false
    ): Uri = withContext(Dispatchers.IO) {
        val safeBase = displayTitle
            .substringBeforeLast('.')
            .replace(Regex("""[^a-zA-Z0-9_\-\p{L} ]+"""), "_")
            .trim()
            .ifBlank { "LAPlayer_Subtitles" }
        val fileName = "${safeBase}_${language.code}.srt"
        val srtBody = serializeCuesToSrt(cues, language, useTranslatedText)

        val savedUri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/x-subrip")
                put(
                    MediaStore.MediaColumns.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOCUMENTS}/LAPlayer/Subtitles"
                )
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("MediaStore failed to allocate SRT entry")

            resolver.openOutputStream(uri)?.use { out ->
                out.write(srtBody.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Failed to open MediaStore SRT output stream")

            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } else {
            @Suppress("DEPRECATION")
            val docsRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
            val subDir = File(docsRoot, "LAPlayer/Subtitles").apply { mkdirs() }
            val outFile = File(subDir, fileName)
            outFile.writeText(srtBody, Charsets.UTF_8)
            Uri.fromFile(outFile)
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PREFIX + mediaId, savedUri.toString())
            .putString(KEY_LANG_PREFIX + mediaId, language.code)
            .apply()

        savedUri
    }

    suspend fun loadAttachedSrtCues(
        context: Context,
        mediaId: String
    ): Pair<Uri, List<SubtitleCue>>? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val uriStr = prefs.getString(KEY_PREFIX + mediaId, null) ?: return@withContext null
        val lang = AppLanguage.fromCode(prefs.getString(KEY_LANG_PREFIX + mediaId, "en") ?: "en")
        val uri = Uri.parse(uriStr)
        val text = runCatching {
            when (uri.scheme?.lowercase()) {
                "file" -> File(uri.path ?: return@runCatching null).readText(Charsets.UTF_8)
                else -> context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                    it.readText()
                }
            }
        }.getOrNull() ?: return@withContext null

        val cues = parseSrtToCues(text, lang)
        if (cues.isEmpty()) null else uri to cues
    }
}
