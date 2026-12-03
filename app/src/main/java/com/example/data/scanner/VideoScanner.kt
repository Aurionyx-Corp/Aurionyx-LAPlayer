package com.example.data.scanner

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.domain.model.Video
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class VideoScanner(private val context: Context) {

    suspend fun scanDeviceVideos(): List<Video> = withContext(Dispatchers.IO) {
        val videos = mutableListOf<Video>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.TITLE,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        )

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        try {
            val cursor: Cursor? = context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )

            cursor?.use { c ->
                val idCol = c.getColumnIndex(MediaStore.Video.Media._ID)
                val titleCol = c.getColumnIndex(MediaStore.Video.Media.TITLE)
                val nameCol = c.getColumnIndex(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = c.getColumnIndex(MediaStore.Video.Media.DURATION)
                val dataCol = c.getColumnIndex(MediaStore.Video.Media.DATA)
                val sizeCol = c.getColumnIndex(MediaStore.Video.Media.SIZE)
                val dateCol = c.getColumnIndex(MediaStore.Video.Media.DATE_ADDED)
                val widthCol = c.getColumnIndex(MediaStore.Video.Media.WIDTH)
                val heightCol = c.getColumnIndex(MediaStore.Video.Media.HEIGHT)

                while (c.moveToNext()) {
                    val id = c.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val rawTitle = if (titleCol != -1) c.getString(titleCol) else null
                    val displayName = if (nameCol != -1) c.getString(nameCol) else null
                    val path = if (dataCol != -1) c.getString(dataCol) ?: contentUri.toString() else contentUri.toString()
                    val duration = if (durCol != -1) c.getLong(durCol) else 0L
                    val size = if (sizeCol != -1) c.getLong(sizeCol) else 0L
                    val dateAdded = if (dateCol != -1) c.getLong(dateCol) * 1000L else System.currentTimeMillis()

                    val width = if (widthCol != -1) c.getInt(widthCol) else 0
                    val height = if (heightCol != -1) c.getInt(heightCol) else 0
                    val resolution = if (width > 0 && height > 0) "${width}x${height}" else null

                    val cleanTitle = rawTitle?.takeIf { it.isNotBlank() }
                        ?: displayName?.substringBeforeLast(".")?.takeIf { it.isNotBlank() }
                        ?: "Video $id"

                    val folderName = try {
                        val file = File(path)
                        file.parentFile?.name ?: "Videos"
                    } catch (_: Exception) {
                        "Videos"
                    }

                    videos.add(
                        Video(
                            id = id.toString(),
                            title = cleanTitle,
                            filePath = contentUri.toString(),
                            duration = duration,
                            resolution = resolution,
                            thumbnailPath = contentUri.toString(),
                            lastPosition = 0L,
                            isFavorite = false,
                            folderName = folderName,
                            sizeBytes = size,
                            dateAdded = dateAdded
                        )
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        videos
    }

    suspend fun scanFolder(treeUri: Uri): List<Video> = withContext(Dispatchers.IO) {
        val videos = mutableListOf<Video>()
        try {
            val rootDoc = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
            scanDocumentDirectory(rootDoc, videos)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        videos
    }

    private fun scanDocumentDirectory(dir: DocumentFile, outList: MutableList<Video>) {
        val files = dir.listFiles()
        for (file in files) {
            if (file.isDirectory) {
                scanDocumentDirectory(file, outList)
            } else if (file.isFile) {
                val mime = file.type ?: ""
                val name = file.name ?: ""
                val isVideoExt = name.endsWith(".mp4", ignoreCase = true) ||
                        name.endsWith(".mkv", ignoreCase = true) ||
                        name.endsWith(".avi", ignoreCase = true) ||
                        name.endsWith(".mov", ignoreCase = true) ||
                        name.endsWith(".wmv", ignoreCase = true) ||
                        name.endsWith(".flv", ignoreCase = true) ||
                        name.endsWith(".webm", ignoreCase = true)

                if (mime.startsWith("video/") || isVideoExt) {
                    val id = file.uri.toString().hashCode().toString()
                    val cleanTitle = name.substringBeforeLast(".")
                    outList.add(
                        Video(
                            id = id,
                            title = cleanTitle,
                            filePath = file.uri.toString(),
                            duration = 0L,
                            resolution = null,
                            thumbnailPath = file.uri.toString(),
                            lastPosition = 0L,
                            isFavorite = false,
                            folderName = dir.name ?: "Folder",
                            sizeBytes = file.length(),
                            dateAdded = file.lastModified()
                        )
                    )
                }
            }
        }
    }
}
