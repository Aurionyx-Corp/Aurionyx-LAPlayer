package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.domain.model.AppLanguage
import com.example.domain.model.Track
import com.example.presentation.localization.AppStrings
import com.example.presentation.localization.LocalizedStrings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object AudioShareUtils {

    private const val TAG = "AudioShareUtils"

    /**
     * Shares the given track with other apps using FileProvider and an Intent chooser.
     */
    fun shareTrack(
        context: Context,
        track: Track?,
        chooserTitle: String? = null,
        strings: AppStrings = LocalizedStrings.get(AppLanguage.fromCode(Locale.getDefault().language))
    ) {
        val resolvedTitle = chooserTitle ?: strings.shareAudio
        if (track == null) {
            Toast.makeText(context, strings.shareNoAudioError, Toast.LENGTH_SHORT).show()
            return
        }

        // Radio streams are shared as text URLs
        if (track.isRadioStream) {
            shareRadioStream(context, track, resolvedTitle)
            return
        }

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val shareUri = resolveShareableUri(context, track)
                val mimeType = getMimeType(track)

                withContext(Dispatchers.Main) {
                    if (shareUri != null) {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = mimeType
                            putExtra(Intent.EXTRA_STREAM, shareUri)
                            putExtra(Intent.EXTRA_SUBJECT, "${track.artist} - ${track.title}")
                            putExtra(Intent.EXTRA_TEXT, "${track.artist} - ${track.title}")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }

                        val chooser = Intent.createChooser(shareIntent, resolvedTitle).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(chooser)
                    } else {
                        Toast.makeText(context, strings.sharePrepareError, Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error sharing audio file: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    val reason = e.localizedMessage ?: strings.errorUnknown
                    Toast.makeText(
                        context,
                        String.format(strings.shareCannotErrorFormat, reason),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun shareRadioStream(context: Context, track: Track, chooserTitle: String) {
        val shareText = "${track.title}\n${track.uri}"
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, track.title)
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private suspend fun resolveShareableUri(context: Context, track: Track): Uri? = withContext(Dispatchers.IO) {
        val authority = "${context.packageName}.provider"

        // 1. Check if track.uri points directly to a local file on disk
        val rawUri = track.uri
        val localFile = when {
            rawUri.startsWith("file://") -> {
                val path = Uri.parse(rawUri).path
                if (path != null) File(path) else null
            }
            rawUri.startsWith("/") -> File(rawUri)
            else -> null
        }

        if (localFile != null && localFile.exists() && localFile.canRead()) {
            try {
                return@withContext FileProvider.getUriForFile(context, authority, localFile)
            } catch (e: Exception) {
                Log.w(TAG, "Direct FileProvider lookup failed, falling back to cache copy: ${e.message}")
            }
        }

        // 2. If it's a content:// URI from MediaStore or SAF, copy to share cache with a clean filename
        try {
            val sourceUri = Uri.parse(rawUri)
            val extension = getExtensionForFormat(track.format, track.title)
            val safeArtist = track.artist.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
            val safeTitle = track.title.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
            val fileName = if (safeArtist.isNotBlank() && safeArtist != "Unknown Artist") {
                "$safeArtist - $safeTitle.$extension"
            } else {
                "$safeTitle.$extension"
            }

            val cacheDir = File(context.cacheDir, "shared_audio").apply { mkdirs() }
            val cachedFile = File(cacheDir, fileName)

            // Stream from contentResolver
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(cachedFile).use { output ->
                    input.copyTo(output)
                }
            }

            if (cachedFile.exists() && cachedFile.length() > 0) {
                return@withContext FileProvider.getUriForFile(context, authority, cachedFile)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create share cache file: ${e.message}", e)
        }

        // 3. Last resort: if it's already a valid content:// URI, attempt direct share
        if (rawUri.startsWith("content://")) {
            return@withContext Uri.parse(rawUri)
        }

        null
    }

    private fun getMimeType(track: Track): String {
        return when (track.format.uppercase()) {
            "MP3" -> "audio/mpeg"
            "FLAC" -> "audio/flac"
            "WAV" -> "audio/wav"
            "OGG" -> "audio/ogg"
            "M4A", "AAC" -> "audio/mp4"
            "OPUS" -> "audio/opus"
            else -> "audio/*"
        }
    }

    private fun getExtensionForFormat(format: String, title: String): String {
        val lowerFormat = format.lowercase()
        if (lowerFormat in listOf("mp3", "flac", "wav", "ogg", "m4a", "aac", "opus")) {
            return lowerFormat
        }
        val dotIndex = title.lastIndexOf('.')
        if (dotIndex != -1 && dotIndex < title.length - 1) {
            val ext = title.substring(dotIndex + 1).lowercase()
            if (ext.length in 2..5) return ext
        }
        return "mp3"
    }
}
