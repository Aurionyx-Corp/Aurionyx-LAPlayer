package com.example.data.adapters

import android.content.Context
import android.net.Uri
import com.example.data.scanner.AudioScanner
import com.example.domain.model.Track
import com.example.domain.scanner.FileScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class AndroidFileScanner(
    private val context: Context
) : FileScanner {

    private val scanner = AudioScanner(context.applicationContext)

    override suspend fun scanLibrary(roots: List<String>): List<Track> = withContext(Dispatchers.IO) {
        val collected = mutableListOf<Track>()
        collected += scanner.scanDeviceAudio()
        if (roots.isNotEmpty()) {
            val safUris = roots.filter { it.startsWith("content://") }.mapNotNull {
                runCatching { Uri.parse(it) }.getOrNull()
            }
            if (safUris.isNotEmpty()) {
                collected += scanner.scanMultipleSafFolders(safUris)
            }
            roots.filterNot { it.startsWith("content://") }.forEach { folderPath ->
                collected += scanLocalFolder(folderPath)
            }
        }
        collected.distinctBy { it.uri }
    }

    override suspend fun scanFolder(folderLocation: String): List<Track> = withContext(Dispatchers.IO) {
        if (folderLocation.startsWith("content://")) {
            val uri = runCatching { Uri.parse(folderLocation) }.getOrNull() ?: return@withContext emptyList()
            scanner.scanSafFolder(uri)
        } else {
            scanLocalFolder(folderLocation)
        }
    }

    override suspend fun verifyTrackExists(uriOrPath: String): Boolean = withContext(Dispatchers.IO) {
        if (uriOrPath.isBlank()) return@withContext false
        if (uriOrPath.startsWith("http://") || uriOrPath.startsWith("https://")) return@withContext true
        return@withContext try {
            when {
                uriOrPath.startsWith("content://") -> {
                    context.contentResolver.openAssetFileDescriptor(Uri.parse(uriOrPath), "r")?.use { true } ?: false
                }
                uriOrPath.startsWith("file://") -> {
                    val path = Uri.parse(uriOrPath).path ?: return@withContext false
                    File(path).exists()
                }
                else -> File(uriOrPath).exists()
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun scanLocalFolder(folderLocation: String): List<Track> {
        val cleanPath = if (folderLocation.startsWith("file://")) {
            Uri.parse(folderLocation).path ?: folderLocation.removePrefix("file://")
        } else {
            folderLocation
        }
        val dir = File(cleanPath)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val supported = setOf("mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "alac")
        return dir.walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in supported }
            .map { file ->
                val uri = Uri.fromFile(file).toString()
                Track(
                    id = "file_${uri.hashCode().toUInt()}",
                    title = file.nameWithoutExtension.ifBlank { file.name },
                    artist = "Unknown Artist",
                    album = file.parentFile?.name ?: "Music",
                    durationMs = 0L,
                    uri = uri,
                    folderName = file.parentFile?.name ?: "Music",
                    format = file.extension.uppercase(),
                    fileSize = file.length(),
                    dateAdded = file.lastModified()
                )
            }
            .toList()
    }
}
