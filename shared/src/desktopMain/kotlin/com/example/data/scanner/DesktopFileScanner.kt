package com.example.data.scanner

import com.example.data.cue.CueSheetParser
import com.example.data.cue.parseFile
import com.example.domain.model.Track
import com.example.domain.scanner.FileScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import javax.sound.sampled.AudioSystem
import kotlin.math.roundToLong

class DesktopFileScanner : FileScanner {

    private val audioExtensions = setOf("flac", "wav", "alac", "m4a", "opus", "ogg", "mp3", "aac")
    private val coverNames = listOf("cover.jpg", "cover.png", "folder.jpg", "folder.png", "front.jpg", "album.jpg")

    override suspend fun scanLibrary(roots: List<String>): List<Track> = withContext(Dispatchers.IO) {
        val effectiveRoots = roots.filter { it.isNotBlank() }.ifEmpty {
            listOfNotNull(defaultMusicDirectory()?.toString())
        }
        val tracks = mutableListOf<Track>()
        for (root in effectiveRoots) {
            tracks += scanFolder(root)
        }
        tracks.distinctBy { it.uri }.sortedBy { it.title.lowercase() }
    }

    override suspend fun scanFolder(folderLocation: String): List<Track> = withContext(Dispatchers.IO) {
        require(folderLocation.isNotBlank()) { "Music folder path must not be blank." }
        val cleanPath = try {
            if (folderLocation.startsWith("file:", ignoreCase = true)) {
                Paths.get(URI(folderLocation))
            } else {
                Paths.get(folderLocation)
            }
        } catch (error: Exception) {
            throw IOException("Invalid music folder path: $folderLocation", error)
        }

        if (!Files.exists(cleanPath)) {
            throw IOException("Music folder does not exist or is unavailable: $cleanPath")
        }
        if (!Files.isDirectory(cleanPath)) {
            throw IOException("Music folder path is not a directory: $cleanPath")
        }
        if (!Files.isReadable(cleanPath)) {
            throw IOException("Music folder is not readable: $cleanPath")
        }

        val found = mutableListOf<Track>()
        val cueFiles = mutableListOf<Path>()

        // Do not suppress traversal failures: callers must be able to preserve the
        // previously loaded library instead of replacing it with an incomplete scan.
        Files.walk(cleanPath).use { stream ->
            val it = stream.iterator()
            while (it.hasNext()) {
                val p = it.next()
                if (!Files.isRegularFile(p)) continue
                val name = p.fileName.toString()
                val ext = name.substringAfterLast('.', "").lowercase()
                if (ext == "cue") {
                    cueFiles.add(p)
                } else if (ext in audioExtensions) {
                    found += buildTrackFromPath(p, ext)
                }
            }
        }

        // Expand neighboring .cue virtual tracks if matching image audio exists
        for (cuePath in cueFiles) {
            runCatching {
                val parsed = CueSheetParser.parseFile(cuePath)
                val parentDir = cuePath.parent ?: continue
                val audioRefName = parsed.audioFileName.ifBlank { continue }
                val audioFile = parentDir.resolve(audioRefName)
                if (Files.isRegularFile(audioFile)) {
                    val audioUri = audioFile.toUri().toString()
                    val folderCover = findFolderArtworkUri(parentDir)
                    val totalDurationMs = probeWavDurationMs(audioFile)
                    val virtuals = parsed.tracks.map { ct ->
                        val computedDuration = ct.endOffsetMs?.let { (it - ct.startOffsetMs).coerceAtLeast(0L) }
                            ?: if (totalDurationMs > ct.startOffsetMs) totalDurationMs - ct.startOffsetMs else 0L
                        Track(
                            id = "cue_${cuePath.toAbsolutePath().toString().hashCode().toUInt()}_${ct.trackNumber}",
                            title = ct.title,
                            artist = ct.performer.ifBlank { parsed.albumPerformer },
                            album = parsed.albumTitle,
                            durationMs = computedDuration,
                            uri = audioUri,
                            folderName = parentDir.fileName?.toString() ?: "Music",
                            albumArtUri = folderCover,
                            trackNumber = ct.trackNumber,
                            format = "CUE",
                            isCueVirtual = true,
                            cueStartMs = ct.startOffsetMs
                        )
                    }
                    found += virtuals
                }
            }
        }

        found.distinctBy { it.id + "|" + it.uri }.sortedBy { it.title.lowercase() }
    }

    override suspend fun verifyTrackExists(uriOrPath: String): Boolean = withContext(Dispatchers.IO) {
        if (uriOrPath.isBlank()) return@withContext false
        if (uriOrPath.startsWith("http://", ignoreCase = true) ||
            uriOrPath.startsWith("https://", ignoreCase = true)
        ) {
            return@withContext true
        }
        return@withContext runCatching {
            val f = if (uriOrPath.startsWith("file:", ignoreCase = true)) {
                File(URI(uriOrPath))
            } else {
                File(uriOrPath)
            }
            f.exists() && f.isFile
        }.getOrDefault(false)
    }

    private fun buildTrackFromPath(path: Path, ext: String): Track {
        val file = path.toFile()
        val uri = path.toUri().toString()
        val folderDir = path.parent
        val folderName = folderDir?.fileName?.toString() ?: "Music"
        val baseName = file.nameWithoutExtension.ifBlank { file.name }

        val (parsedArtist, parsedTitle) = parseArtistAndTitle(baseName)
        val durationMs = if (ext == "wav") probeWavDurationMs(path) else 0L
        val folderCoverUri = folderDir?.let(::findFolderArtworkUri)

        return Track(
            id = "win_${uri.hashCode().toUInt()}",
            title = parsedTitle,
            artist = parsedArtist,
            album = folderName,
            durationMs = durationMs,
            uri = uri,
            folderName = folderName,
            albumArtUri = folderCoverUri,
            genre = "Desktop Audio",
            format = ext.uppercase(),
            fileSize = runCatching { Files.size(path) }.getOrDefault(0L),
            dateAdded = runCatching { Files.getLastModifiedTime(path).toMillis() }.getOrDefault(System.currentTimeMillis())
        )
    }

    private fun parseArtistAndTitle(rawBaseName: String): Pair<String, String> {
        val trimmed = rawBaseName.replaceFirst(Regex("^\\d{1,3}[._\\-\\s]+"), "").trim()
        val sep = " - "
        return if (trimmed.contains(sep)) {
            val artist = trimmed.substringBefore(sep).trim().ifBlank { "Unknown Artist" }
            val title = trimmed.substringAfter(sep).trim().ifBlank { trimmed }
            artist to title
        } else {
            "Local Library" to trimmed.ifBlank { rawBaseName }
        }
    }

    private fun findFolderArtworkUri(folder: Path): String? {
        for (candidateName in coverNames) {
            val direct = folder.resolve(candidateName)
            if (Files.isRegularFile(direct)) {
                return direct.toUri().toString()
            }
        }
        return null
    }

    private fun probeWavDurationMs(path: Path): Long {
        return runCatching {
            AudioSystem.getAudioInputStream(path.toFile()).use { stream ->
                val frames = stream.frameLength
                val rate = stream.format.frameRate
                if (frames > 0L && rate > 0f) {
                    ((frames * 1000.0) / rate).roundToLong()
                } else 0L
            }
        }.getOrDefault(0L)
    }

    private fun defaultMusicDirectory(): Path? {
        val home = System.getProperty("user.home") ?: return null
        val music = Paths.get(home, "Music")
        return if (Files.exists(music) && Files.isDirectory(music)) music else null
    }
}
