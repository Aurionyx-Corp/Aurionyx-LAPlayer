package com.example.data.repository

import android.net.Uri
import com.example.data.local.dao.PlaylistDao
import com.example.data.local.dao.TrackDao
import com.example.data.local.entity.PlayHistoryEntity
import com.example.data.local.entity.PlaylistEntity
import com.example.data.local.entity.PlaylistTrackCrossRef
import com.example.data.local.entity.TrackEntity
import com.example.data.scanner.AudioScanner
import com.example.domain.model.Playlist
import com.example.domain.model.Track
import com.example.domain.repository.AudioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import android.util.Log

class AudioRepositoryImpl(
    private val trackDao: TrackDao,
    private val playlistDao: PlaylistDao,
    private val scanner: AudioScanner
) : AudioRepository {

    override fun getAllTracks(): Flow<List<Track>> {
        return trackDao.getAllTracks().map { list ->
            list.map { it.toDomain() }
        }.flowOn(Dispatchers.IO)
    }

    override fun getPlaylists(): Flow<List<Playlist>> {
        return playlistDao.getAllPlaylists().map { list ->
            list.map { entity ->
                val count = if (entity.isSmart) {
                    calculateSmartPlaylistCount(entity)
                } else {
                    playlistDao.getPlaylistTrackCount(entity.id)
                }
                entity.toDomain(count)
            }
        }.flowOn(Dispatchers.IO)
    }

    private suspend fun calculateSmartPlaylistCount(entity: PlaylistEntity): Int {
        return when (entity.smartType?.lowercase()) {
            "genre" -> {
                val genre = entity.smartCriteria ?: ""
                trackDao.getTrackCountByGenre(genre).coerceAtMost(entity.smartLimit)
            }
            "play_count" -> {
                val minPlayCount = entity.smartCriteria?.toIntOrNull() ?: 1
                trackDao.getTrackCountByMinPlayCount(minPlayCount).coerceAtMost(entity.smartLimit)
            }
            "date_added" -> {
                val days = entity.smartCriteria?.toLongOrNull() ?: 30L
                val since = System.currentTimeMillis() - days * 24 * 60 * 60 * 1000L
                trackDao.getTrackCountByDateAdded(since).coerceAtMost(entity.smartLimit)
            }
            "favorites" -> {
                trackDao.getFavoriteTrackCount().coerceAtMost(entity.smartLimit)
            }
            else -> playlistDao.getPlaylistTrackCount(entity.id)
        }
    }

    override fun getTracksForPlaylist(playlistId: Long): Flow<List<Track>> {
        return playlistDao.getTracksForPlaylist(playlistId).map { list ->
            list.map { it.toDomain() }
        }.flowOn(Dispatchers.IO)
    }

    override fun getTracksForPlaylist(playlist: Playlist): Flow<List<Track>> {
        if (!playlist.isSmart) {
            return getTracksForPlaylist(playlist.id)
        }
        val limit = playlist.smartLimit.coerceAtLeast(1)
        val flowEntities: Flow<List<TrackEntity>> = when (playlist.smartType?.lowercase()) {
            "genre" -> {
                val genre = playlist.smartCriteria ?: ""
                trackDao.getTracksByGenre(genre, limit)
            }
            "play_count" -> {
                val minPlayCount = playlist.smartCriteria?.toIntOrNull() ?: 1
                trackDao.getTracksByMinPlayCount(minPlayCount, limit)
            }
            "date_added" -> {
                val days = playlist.smartCriteria?.toLongOrNull() ?: 30L
                val since = System.currentTimeMillis() - days * 24 * 60 * 60 * 1000L
                trackDao.getTracksByDateAdded(since, limit)
            }
            "favorites" -> {
                trackDao.getFavoriteTracks(limit)
            }
            else -> playlistDao.getTracksForPlaylist(playlist.id)
        }
        return flowEntities.map { list -> list.map { it.toDomain() } }.flowOn(Dispatchers.IO)
    }

    override fun getAvailableGenres(): Flow<List<String>> {
        return trackDao.getAllGenres().flowOn(Dispatchers.IO)
    }

    override suspend fun scanLocalAudio(): Int = withContext(Dispatchers.IO) {
        val scanned = scanner.scanDeviceAudio()
        val count = if (scanned.isNotEmpty()) {
            val entities = scanned.map { TrackEntity.fromDomain(it) }
            trackDao.insertTracks(entities)
            scanned.size
        } else {
            val existingCount = trackDao.getTrackCount()
            if (existingCount == 0) {
                val demoTracks = com.example.data.engine.DemoTrackGenerator.ensureDemoTracks(scanner.context)
                if (demoTracks.isNotEmpty()) {
                    trackDao.insertTracks(demoTracks.map { TrackEntity.fromDomain(it) })
                    demoTracks.size
                } else 0
            } else {
                existingCount
            }
        }
        cleanUpMissingTracks()
        count
    }

    override suspend fun scanFolder(folderUri: String): Int = withContext(Dispatchers.IO) {
        try {
            val parsedUri = Uri.parse(folderUri)
            val scanned = scanner.scanSafFolder(parsedUri)
            if (scanned.isNotEmpty()) {
                val entities = scanned.map { TrackEntity.fromDomain(it) }
                trackDao.insertTracks(entities)
            }
            cleanUpMissingTracks()
            scanned.size
        } catch (e: Exception) {
            Log.e("AudioRepository", "Error scanning folder: $folderUri", e)
            0
        }
    }

    override suspend fun scanCustomFolders(folderUris: Collection<String>): Int = withContext(Dispatchers.IO) {
        if (folderUris.isEmpty()) return@withContext 0
        try {
            val parsedUris = folderUris.mapNotNull { raw ->
                runCatching { Uri.parse(raw) }.getOrNull()
            }
            val scanned = scanner.scanMultipleSafFolders(parsedUris)
            if (scanned.isNotEmpty()) {
                val entities = scanned.map { TrackEntity.fromDomain(it) }
                trackDao.insertTracks(entities)
            }
            cleanUpMissingTracks()
            scanned.size
        } catch (e: Exception) {
            Log.e("AudioRepository", "Error scanning custom folders", e)
            0
        }
    }

    override suspend fun cleanUpMissingTracks(): Int = withContext(Dispatchers.IO) {
        try {
            val allTracks = trackDao.getAllTracksList()
            if (allTracks.isEmpty()) return@withContext 0
            val missingIds = mutableListOf<String>()

            for (track in allTracks) {
                try {
                    if (!isTrackFileExisting(track)) {
                        missingIds.add(track.id)
                    }
                } catch (e: Exception) {
                    Log.w("AudioRepository", "Error checking if track ${track.id} exists", e)
                }
            }

            if (missingIds.isNotEmpty()) {
                trackDao.deleteTracksByIds(missingIds)
                playlistDao.removeTracksFromAllPlaylists(missingIds)
            }
            missingIds.size
        } catch (e: Exception) {
            Log.e("AudioRepository", "Error cleaning up missing tracks", e)
            0
        }
    }

    private fun isTrackFileExisting(track: TrackEntity): Boolean {
        if (track.isRadioStream) return true
        val uriStr = track.uri
        if (uriStr.isBlank()) return false
        if (uriStr.startsWith("android.resource://")) return true

        try {
            if (uriStr.startsWith("file://")) {
                val path = Uri.parse(uriStr).path ?: ""
                return if (path.isNotEmpty()) java.io.File(path).exists() else false
            }

            if (uriStr.startsWith("/")) {
                return java.io.File(uriStr).exists()
            }

            if (uriStr.startsWith("content://")) {
                val uri = Uri.parse(uriStr)
                return try {
                    val pfd = scanner.context.contentResolver.openAssetFileDescriptor(uri, "r")
                    val exists = pfd != null && (pfd.length >= 0 || pfd.fileDescriptor.valid())
                    pfd?.close()
                    exists
                } catch (e: SecurityException) {
                    // SecurityException means URI permission was revoked or lost - track is missing
                    false
                } catch (e: Exception) {
                    try {
                        scanner.context.contentResolver.query(
                            uri,
                            arrayOf(android.provider.MediaStore.MediaColumns._ID),
                            null,
                            null,
                            null
                        )?.use { c ->
                            c.moveToFirst()
                        } ?: false
                    } catch (e2: Exception) {
                        false
                    }
                }
            }

            return try {
                java.io.File(uriStr).exists()
            } catch (_: Exception) {
                false
            }
        } catch (_: Exception) {
            return false
        }
    }

    override suspend fun getAllTracksDirect(): List<Track> = withContext(Dispatchers.IO) {
        trackDao.getAllTracksList().map { it.toDomain() }
    }

    override suspend fun getAllPlaylistsWithTracks(): List<Pair<Playlist, List<Track>>> = withContext(Dispatchers.IO) {
        val playlistEntities = playlistDao.getAllPlaylistsList()
        val allTracksMap = trackDao.getAllTracksList().associateBy { it.id }

        playlistEntities.map { entity ->
            val refs = playlistDao.getPlaylistTrackRefs(entity.id)
            val tracks = refs.sortedBy { it.sortOrder }.mapNotNull { allTracksMap[it.trackId]?.toDomain() }
            val count = if (entity.isSmart) calculateSmartPlaylistCount(entity) else tracks.size
            Pair(entity.toDomain(count), tracks)
        }
    }

    override suspend fun restorePlaylistsAndFavorites(
        playlists: List<Pair<String, List<String>>>,
        favoriteUris: List<String>
    ) = withContext(Dispatchers.IO) {
        if (favoriteUris.isNotEmpty()) {
            trackDao.setFavoritesByUris(favoriteUris)
        }

        val allTracks = trackDao.getAllTracksList()
        val trackByUri = allTracks.associateBy { it.uri }
        val existingPlaylists = playlistDao.getAllPlaylistsList().associateBy { it.name.lowercase() }

        for ((playlistName, trackUris) in playlists) {
            val playlistId = existingPlaylists[playlistName.lowercase()]?.id
                ?: playlistDao.insertPlaylist(
                    PlaylistEntity(
                        name = playlistName,
                        createdAt = System.currentTimeMillis()
                    )
                )

            val refs = trackUris.mapIndexedNotNull { index, uri ->
                val track = trackByUri[uri]
                if (track != null) {
                    PlaylistTrackCrossRef(
                        playlistId = playlistId,
                        trackId = track.id,
                        sortOrder = index
                    )
                } else null
            }
            if (refs.isNotEmpty()) {
                playlistDao.insertPlaylistTracks(refs)
            }
        }
    }

    override suspend fun saveTracks(tracks: List<Track>) = withContext(Dispatchers.IO) {
        trackDao.insertTracks(tracks.map { TrackEntity.fromDomain(it) })
    }

    override suspend fun updateTrackTags(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: String,
        trackNumber: Int
    ) = withContext(Dispatchers.IO) {
        trackDao.updateTrackTags(trackId, title, artist, album, genre, year, trackNumber)
    }

    override suspend fun setCustomArtwork(trackId: String, imageUri: String): String? = withContext(Dispatchers.IO) {
        val parsedUri = Uri.parse(imageUri)
        val savedPath = scanner.saveCustomArtwork(trackId, parsedUri)
        if (savedPath != null) {
            trackDao.updateTrackArtwork(trackId, savedPath)
        }
        savedPath
    }

    override suspend fun toggleFavorite(trackId: String): Boolean = withContext(Dispatchers.IO) {
        trackDao.toggleFavorite(trackId)
        val track = trackDao.getTrackById(trackId)
        track?.isFavorite ?: false
    }

    override suspend fun recordPlay(trackId: String) = withContext(Dispatchers.IO) {
        trackDao.incrementPlayCount(trackId)
        trackDao.insertPlayHistory(PlayHistoryEntity(trackId = trackId))
    }

    override suspend fun deleteTrackPermanently(trackId: String, uriString: String): Boolean = withContext(Dispatchers.IO) {
        val deletedFromDisk = scanner.deleteAudioFile(uriString)
        trackDao.deleteTrack(trackId)
        playlistDao.removeTrackFromAllPlaylists(trackId)
        deletedFromDisk
    }

    override suspend fun createPlaylist(name: String, description: String): Long = withContext(Dispatchers.IO) {
        playlistDao.insertPlaylist(
            PlaylistEntity(
                name = name,
                description = description
            )
        )
    }

    override suspend fun createSmartPlaylist(
        name: String,
        description: String,
        smartType: String,
        criteria: String?,
        limit: Int
    ): Long = withContext(Dispatchers.IO) {
        playlistDao.insertPlaylist(
            PlaylistEntity(
                name = name,
                description = description,
                isSmart = true,
                smartType = smartType,
                smartCriteria = criteria,
                smartLimit = limit
            )
        )
    }

    override suspend fun ensureDefaultSmartPlaylists(suppressedSmartTypes: Set<String>) = withContext(Dispatchers.IO) {
        // 1. Most Played
        if ("play_count" !in suppressedSmartTypes && playlistDao.getSmartPlaylistByType("play_count") == null) {
            playlistDao.insertPlaylist(
                PlaylistEntity(
                    name = "Часто слушаемые",
                    description = "Треки с наибольшим числом прослушиваний",
                    isSmart = true,
                    smartType = "play_count",
                    smartCriteria = "1",
                    smartLimit = 50
                )
            )
        }
        // 2. Recently Added
        if ("date_added" !in suppressedSmartTypes && playlistDao.getSmartPlaylistByType("date_added") == null) {
            playlistDao.insertPlaylist(
                PlaylistEntity(
                    name = "Недавно добавленные",
                    description = "Новые треки за последние 30 дней",
                    isSmart = true,
                    smartType = "date_added",
                    smartCriteria = "30",
                    smartLimit = 50
                )
            )
        }
        // 3. Favorites
        if ("favorites" !in suppressedSmartTypes && playlistDao.getSmartPlaylistByType("favorites") == null) {
            playlistDao.insertPlaylist(
                PlaylistEntity(
                    name = "Любимые треки",
                    description = "Отмеченные треки",
                    isSmart = true,
                    smartType = "favorites",
                    smartCriteria = null,
                    smartLimit = 100
                )
            )
        }
    }

    override suspend fun getPlaylistSmartType(playlistId: Long): String? = withContext(Dispatchers.IO) {
        val pl = playlistDao.getPlaylistById(playlistId)
        if (pl?.isSmart == true) pl.smartType else null
    }

    override suspend fun renamePlaylist(playlistId: Long, newName: String) = withContext(Dispatchers.IO) {
        playlistDao.renamePlaylist(playlistId, newName)
    }

    override suspend fun deletePlaylist(playlistId: Long) = withContext(Dispatchers.IO) {
        playlistDao.clearPlaylistTracks(playlistId)
        playlistDao.deletePlaylist(playlistId)
    }

    override suspend fun addTrackToPlaylist(playlistId: Long, trackId: String) = withContext(Dispatchers.IO) {
        val currentCount = playlistDao.getPlaylistTrackCount(playlistId)
        playlistDao.insertPlaylistTrack(
            PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = trackId,
                sortOrder = currentCount
            )
        )
    }

    override suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>) = withContext(Dispatchers.IO) {
        val currentCount = playlistDao.getPlaylistTrackCount(playlistId)
        val refs = trackIds.mapIndexed { index, trackId ->
            PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = trackId,
                sortOrder = currentCount + index
            )
        }
        playlistDao.insertPlaylistTracks(refs)
    }

    override suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) = withContext(Dispatchers.IO) {
        playlistDao.removeTrackFromPlaylist(playlistId, trackId)
    }

    override suspend fun reorderPlaylistTracks(playlistId: Long, trackIds: List<String>) = withContext(Dispatchers.IO) {
        playlistDao.clearPlaylistTracks(playlistId)
        trackIds.forEachIndexed { index, id ->
            playlistDao.insertPlaylistTrack(
                PlaylistTrackCrossRef(
                    playlistId = playlistId,
                    trackId = id,
                    sortOrder = index
                )
            )
        }
    }
}
