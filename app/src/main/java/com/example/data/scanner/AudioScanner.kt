package com.example.data.scanner

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.example.domain.model.Track
import com.example.util.EmbeddedArtworkHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import android.util.Log
import java.io.File
import java.io.FileOutputStream

class AudioScanner(val context: Context) {

    /**
     * Scans real audio files found in device MediaStore (Internal / External storage).
     * Extracts tags and embedded album art.
     */
    suspend fun scanDeviceAudio(): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.ALBUM_ID
        )

        val selection = "(${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.MIME_TYPE} LIKE 'audio/%' OR ${MediaStore.Audio.Media.DATA} LIKE '%.mp3' OR ${MediaStore.Audio.Media.DATA} LIKE '%.flac' OR ${MediaStore.Audio.Media.DATA} LIKE '%.wav' OR ${MediaStore.Audio.Media.DATA} LIKE '%.m4a' OR ${MediaStore.Audio.Media.DATA} LIKE '%.ogg' OR ${MediaStore.Audio.Media.DATA} LIKE '%.opus' OR ${MediaStore.Audio.Media.DATA} LIKE '%.aac')"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            val cursor = context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )

            cursor?.use { c ->
                val idCol = c.getColumnIndex(MediaStore.Audio.Media._ID)
                val titleCol = c.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = c.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val durCol = c.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val dataCol = c.getColumnIndex(MediaStore.Audio.Media.DATA)
                val sizeCol = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val dateCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val yearCol = c.getColumnIndex(MediaStore.Audio.Media.YEAR)
                val trackNoCol = c.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val albumIdCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)

                while (c.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val id = if (idCol >= 0) c.getLong(idCol) else continue
                    val title = if (titleCol >= 0) c.getString(titleCol) ?: "Unknown Track" else "Unknown Track"
                    val artist = if (artistCol >= 0) c.getString(artistCol) ?: "Unknown Artist" else "Unknown Artist"
                    val album = if (albumCol >= 0) c.getString(albumCol) ?: "Unknown Album" else "Unknown Album"
                    var duration = if (durCol >= 0) c.getLong(durCol) else 0L
                    val path = if (dataCol >= 0) c.getString(dataCol) ?: "" else ""
                    val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                    val dateAdded = if (dateCol >= 0) c.getLong(dateCol) * 1000L else System.currentTimeMillis()
                    val year = if (yearCol >= 0) c.getString(yearCol) ?: "" else ""
                    val trackNo = if (trackNoCol >= 0) c.getInt(trackNoCol) else 1
                    val albumId = if (albumIdCol >= 0) c.getLong(albumIdCol) else -1L

                    // Attempt retriever if duration is 0
                    if (duration <= 0 && path.isNotEmpty()) {
                        val mmr = MediaMetadataRetriever()
                        try {
                            mmr.setDataSource(path)
                            val dStr = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                            duration = dStr?.toLongOrNull() ?: 0L
                        } catch (_: Exception) {
                            // Keep the indexed duration when metadata extraction is unavailable.
                        } finally {
                            runCatching { mmr.release() }
                        }
                    }

                    if (duration >= 1000 || duration == 0L) { // accept tracks without blocking unindexed durations
                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            id
                        ).toString()

                        val format = if (path.isNotEmpty()) {
                            path.substringAfterLast(".", "MP3").uppercase()
                        } else "MP3"

                        val folderName = if (path.isNotEmpty()) {
                            try {
                                File(path).parentFile?.name ?: "Music"
                            } catch (e: Exception) {
                                "Music"
                            }
                        } else "Music"

                        // Fast MediaStore album art URI (lazy-loaded by Coil with memory+disk cache)
                        val artUri = if (albumId > 0) {
                            ContentUris.withAppendedId(
                                Uri.parse("content://media/external/audio/albumart"),
                                albumId
                            ).toString()
                        } else {
                            extractAndCacheArtwork(contentUri, path, "local_$id")
                        }

                        tracks.add(
                            Track(
                                id = "local_$id",
                                title = cleanString(title, "Track $id"),
                                artist = cleanString(artist, "Unknown Artist"),
                                album = cleanString(album, "Unknown Album"),
                                durationMs = duration,
                                uri = contentUri,
                                folderName = folderName,
                                albumArtUri = artUri,
                                genre = "Audio",
                                year = year,
                                trackNumber = if (trackNo > 0) trackNo else 1,
                                format = format,
                                fileSize = size,
                                dateAdded = dateAdded
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        tracks
    }

    /**
     * Extracts a human-readable folder name from SAF tree URI.
     */
    fun getFolderNameFromTreeUri(folderUri: Uri?): String {
        if (folderUri == null || folderUri == Uri.EMPTY) return "Music"
        return try {
            val docId = DocumentsContract.getTreeDocumentId(folderUri)
            val path = if (docId.contains(":")) docId.substringAfter(":") else docId
            path.trimEnd('/').substringAfterLast('/').ifEmpty {
                folderUri.lastPathSegment ?: "Music"
            }
        } catch (e: Exception) {
            try {
                folderUri.lastPathSegment ?: "Music"
            } catch (_: Exception) {
                "Music"
            }
        }
    }

    /**
     * Scans a specific folder chosen via Storage Access Framework (SAF)
     * using standard DocumentsContract API without external dependencies.
     */
    suspend fun scanSafFolder(folderUri: Uri?): List<Track> = withContext(Dispatchers.IO) {
        if (folderUri == null || folderUri == Uri.EMPTY) return@withContext emptyList()
        val tracks = mutableListOf<Track>()
        try {
            val docId = try {
                DocumentsContract.getTreeDocumentId(folderUri)
            } catch (e: Exception) {
                null
            }
            if (docId.isNullOrEmpty()) return@withContext emptyList()

            val childrenUri = try {
                DocumentsContract.buildChildDocumentsUriUsingTree(folderUri, docId)
            } catch (e: Exception) {
                null
            } ?: return@withContext emptyList()

            val rootFolderName = getFolderNameFromTreeUri(folderUri)
            scanDocumentTree(folderUri, childrenUri, tracks, rootFolderName)
        } catch (e: SecurityException) {
            Log.w("AudioScanner", "SAF Permission lost or denied for $folderUri", e)
            return@withContext emptyList()
        } catch (e: Exception) {
            Log.w("AudioScanner", "Error reading SAF folder: $folderUri", e)
            return@withContext emptyList()
        }
        tracks
    }

    /**
     * Scans multiple folders selected via SAF.
     */
    suspend fun scanMultipleSafFolders(folderUris: Collection<Uri>?): List<Track> = withContext(Dispatchers.IO) {
        if (folderUris.isNullOrEmpty()) return@withContext emptyList()
        val allTracks = mutableListOf<Track>()
        try {
            for (uri in folderUris) {
                currentCoroutineContext().ensureActive()
                try {
                    val tracks = scanSafFolder(uri)
                    allTracks.addAll(tracks)
                } catch (e: SecurityException) {
                    Log.w("AudioScanner", "SecurityException scanning SAF URI $uri", e)
                } catch (e: Exception) {
                    Log.w("AudioScanner", "Failed scanning SAF URI $uri", e)
                }
            }
        } catch (e: Exception) {
            Log.e("AudioScanner", "Failed scanning multiple SAF folders", e)
            return@withContext emptyList()
        }
        allTracks.distinctBy { it.uri }
    }

    private fun scanDocumentTree(
        treeUri: Uri,
        childrenUri: Uri,
        tracks: MutableList<Track>,
        currentFolderName: String = "Music"
    ) {
        val supportedExtensions = setOf("mp3", "flac", "wav", "m4a", "aac", "ogg", "opus")
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        var cursor: Cursor? = null
        try {
            cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
            if (cursor != null) {
                val docIdCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                while (cursor.moveToNext()) {
                    val documentId = if (docIdCol >= 0) cursor.getString(docIdCol) ?: continue else continue
                    val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "" else ""
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        try {
                            val subTreeUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
                            val subFolderName = name.ifBlank { currentFolderName }
                            scanDocumentTree(treeUri, subTreeUri, tracks, subFolderName)
                        } catch (e: Exception) {
                            Log.w("AudioScanner", "Failed scanning subfolder: $name", e)
                        }
                    } else {
                        val ext = name.substringAfterLast(".", "").lowercase()
                        if (ext in supportedExtensions || mime.startsWith("audio/")) {
                            try {
                                val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
                                val track = extractTrackMetadataFromUri(fileUri, name, ext.ifEmpty { "mp3" }, size, currentFolderName)
                                if (track != null) {
                                    tracks.add(track)
                                }
                            } catch (e: Exception) {
                                Log.w("AudioScanner", "Failed to extract metadata for $name", e)
                            }
                        }
                    }
                }
            }
        } catch (e: SecurityException) {
            Log.w("AudioScanner", "SecurityException querying document tree $childrenUri", e)
        } catch (e: Exception) {
            Log.w("AudioScanner", "Exception querying document tree $childrenUri", e)
        } finally {
            try {
                cursor?.close()
            } catch (_: Exception) {}
        }
    }

    private fun extractTrackMetadataFromUri(uri: Uri, fileName: String, format: String, fileSize: Long, folderName: String = "Imported"): Track? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast(".")
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.takeIf { it.isNotBlank() } ?: "Unknown Album"
            val genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE) ?: "Audio"
            val year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR) ?: ""
            val trackNo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                ?.toIntOrNull() ?: 1
            val durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            val durationMs = durationStr?.toLongOrNull() ?: 0L

            val trackId = "saf_${uri.hashCode().toUInt()}"
            val artUri = try {
                cacheEmbeddedArtworkFromRetriever(retriever, trackId)
            } catch (_: Exception) {
                null
            }

            Track(
                id = trackId,
                title = cleanString(title, fileName),
                artist = cleanString(artist, "Unknown Artist"),
                album = cleanString(album, "Unknown Album"),
                durationMs = durationMs,
                uri = uri.toString(),
                folderName = folderName,
                albumArtUri = artUri,
                genre = genre,
                year = year,
                trackNumber = trackNo,
                format = format.uppercase(),
                fileSize = fileSize,
                dateAdded = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.w("AudioScanner", "Could not extract metadata for $uri", e)
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {}
        }
    }

    private fun cacheEmbeddedArtworkFromRetriever(retriever: MediaMetadataRetriever, idKey: String): String? {
        val coversDir = File(context.cacheDir, "covers").apply { if (!exists()) mkdirs() }
        val targetFile = File(coversDir, "art_$idKey.jpg")
        if (targetFile.exists() && targetFile.length() > 0) {
            return "file://${targetFile.absolutePath}"
        }
        val noArtFile = File(coversDir, "no_art_$idKey")
        if (noArtFile.exists()) {
            return null
        }
        val picture = runCatching { retriever.embeddedPicture }.getOrNull()
        if (picture != null && picture.isNotEmpty()) {
            FileOutputStream(targetFile).use { fos -> fos.write(picture) }
            return "file://${targetFile.absolutePath}"
        } else {
            runCatching { noArtFile.createNewFile() }
        }
        return null
    }

    /**
     * Extracts embedded artwork from audio tags using MediaMetadataRetriever
     * and saves to cache file for instant Coil rendering and fast access.
     */
    private fun extractAndCacheArtwork(uriString: String, filePath: String, idKey: String): String? {
        val coversDir = File(context.cacheDir, "covers").apply { if (!exists()) mkdirs() }
        val targetFile = File(coversDir, "art_$idKey.jpg")
        if (targetFile.exists() && targetFile.length() > 0) {
            return "file://${targetFile.absolutePath}"
        }
        val noArtFile = File(coversDir, "no_art_$idKey")
        if (noArtFile.exists()) {
            return null
        }

        val effectiveUri = uriString.ifEmpty { filePath }
        if (!EmbeddedArtworkHelper.hasEmbeddedArtwork(context, effectiveUri)) {
            try { noArtFile.createNewFile() } catch (_: Exception) {}
            return null
        }

        val retriever = MediaMetadataRetriever()
        try {
            if (uriString.startsWith("content://")) {
                retriever.setDataSource(context, Uri.parse(uriString))
            } else if (filePath.isNotEmpty() && File(filePath).exists()) {
                retriever.setDataSource(filePath)
            } else {
                retriever.setDataSource(context, Uri.parse(uriString))
            }

            val picture = retriever.embeddedPicture
            if (picture != null && picture.isNotEmpty()) {
                FileOutputStream(targetFile).use { fos ->
                    fos.write(picture)
                }
                return "file://${targetFile.absolutePath}"
            } else {
                try { noArtFile.createNewFile() } catch (_: Exception) {}
            }
        } catch (_: Exception) {
            try { noArtFile.createNewFile() } catch (_: Exception) {}
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {}
        }
        return null
    }

    /**
     * Copies a user-selected custom cover from Gallery/SAF into internal storage
     * and returns the file:// URI to be stored in Room.
     */
    suspend fun saveCustomArtwork(trackId: String, imageUri: Uri): String? = withContext(Dispatchers.IO) {
        val customDir = File(context.filesDir, "custom_covers").apply { if (!exists()) mkdirs() }
        val targetFile = File(customDir, "custom_${trackId}_${System.currentTimeMillis()}.jpg")

        try {
            context.contentResolver.openInputStream(imageUri)?.use { input ->
                val bitmap = BitmapFactory.decodeStream(input)
                if (bitmap != null) {
                    FileOutputStream(targetFile).use { output ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
                    }
                    return@withContext "file://${targetFile.absolutePath}"
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        null
    }

    /**
     * Deletes a real physical audio file from device storage
     */
    suspend fun deleteAudioFile(uriString: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val uri = Uri.parse(uriString)
            if (uriString.startsWith("content://")) {
                val deletedRows = context.contentResolver.delete(uri, null, null)
                if (deletedRows > 0) return@withContext true
            } else if (uriString.startsWith("file://")) {
                val file = File(uri.path ?: "")
                if (file.exists()) {
                    return@withContext file.delete()
                }
            } else {
                val file = File(uriString)
                if (file.exists()) {
                    return@withContext file.delete()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        false
    }

    private fun cleanString(value: String?, fallback: String): String {
        if (value.isNullOrBlank() || value.equals("<unknown>", ignoreCase = true) || value.equals("unknown", ignoreCase = true)) {
            return fallback
        }
        return value.trim()
    }
}
