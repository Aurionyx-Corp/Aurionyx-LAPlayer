package com.example.data.repository

import android.net.Uri
import com.example.data.local.dao.VideoDao
import com.example.data.local.entity.VideoEntity
import com.example.data.local.entity.VideoPlaylistEntity
import com.example.data.local.entity.VideoPlaylistItemEntity
import com.example.data.scanner.VideoScanner
import com.example.domain.model.Video
import com.example.domain.model.VideoPlaylist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID

interface VideoRepository {
    fun getAllVideos(): Flow<List<Video>>
    fun getVideoPlaylists(): Flow<List<VideoPlaylist>>
    fun getVideosForPlaylist(playlistId: String): Flow<List<Video>>
    suspend fun scanLocalVideos(): List<Video>
    suspend fun scanFolder(uri: Uri): List<Video>
    suspend fun updateLastPosition(videoId: String, positionMs: Long)
    suspend fun toggleFavorite(videoId: String)
    suspend fun deleteVideo(videoId: String)
    suspend fun createVideoPlaylist(name: String): String
    suspend fun deleteVideoPlaylist(id: String)
    suspend fun addVideoToPlaylist(playlistId: String, videoId: String)
    suspend fun removeVideoFromPlaylist(playlistId: String, videoId: String)
}

class VideoRepositoryImpl(
    private val videoDao: VideoDao,
    private val scanner: VideoScanner
) : VideoRepository {

    override fun getAllVideos(): Flow<List<Video>> {
        return videoDao.getAllVideos().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getVideoPlaylists(): Flow<List<VideoPlaylist>> {
        return videoDao.getAllVideoPlaylists().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getVideosForPlaylist(playlistId: String): Flow<List<Video>> {
        return videoDao.getVideosForPlaylist(playlistId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun scanLocalVideos(): List<Video> = withContext(Dispatchers.IO) {
        val scanned = scanner.scanDeviceVideos()
        if (scanned.isNotEmpty()) {
            videoDao.insertVideos(scanned.map { VideoEntity.fromDomain(it) })
        }
        scanned
    }

    override suspend fun scanFolder(uri: Uri): List<Video> = withContext(Dispatchers.IO) {
        val scanned = scanner.scanFolder(uri)
        if (scanned.isNotEmpty()) {
            videoDao.insertVideos(scanned.map { VideoEntity.fromDomain(it) })
        }
        scanned
    }

    override suspend fun updateLastPosition(videoId: String, positionMs: Long) = withContext(Dispatchers.IO) {
        videoDao.updateLastPosition(videoId, positionMs)
    }

    override suspend fun toggleFavorite(videoId: String) = withContext(Dispatchers.IO) {
        videoDao.toggleFavorite(videoId)
    }

    override suspend fun deleteVideo(videoId: String) = withContext(Dispatchers.IO) {
        videoDao.deleteVideo(videoId)
    }

    override suspend fun createVideoPlaylist(name: String): String = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        videoDao.insertVideoPlaylist(
            VideoPlaylistEntity(
                id = id,
                name = name,
                createdAt = System.currentTimeMillis()
            )
        )
        id
    }

    override suspend fun deleteVideoPlaylist(id: String) = withContext(Dispatchers.IO) {
        videoDao.deleteVideoPlaylist(id)
    }

    override suspend fun addVideoToPlaylist(playlistId: String, videoId: String) = withContext(Dispatchers.IO) {
        videoDao.addVideoToPlaylist(VideoPlaylistItemEntity(playlistId, videoId))
    }

    override suspend fun removeVideoFromPlaylist(playlistId: String, videoId: String) = withContext(Dispatchers.IO) {
        videoDao.removeVideoFromPlaylist(playlistId, videoId)
    }
}
