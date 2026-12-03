package com.example.data.local.dao

import androidx.room.*
import com.example.data.local.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY title ASC")
    fun getAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT COUNT(*) FROM tracks")
    suspend fun getTrackCount(): Int

    @Query("SELECT * FROM tracks")
    suspend fun getAllTracksList(): List<TrackEntity>

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteTracksByIds(ids: List<String>)

    @Query("UPDATE tracks SET isFavorite = 1 WHERE uri IN (:uris)")
    suspend fun setFavoritesByUris(uris: List<String>)

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): TrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracks(tracks: List<TrackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: TrackEntity)

    @Update
    suspend fun updateTrack(track: TrackEntity)

    @Query("""
        UPDATE tracks 
        SET title = :title, artist = :artist, album = :album, genre = :genre, year = :year, trackNumber = :trackNumber 
        WHERE id = :trackId
    """)
    suspend fun updateTrackTags(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: String,
        trackNumber: Int
    )

    @Query("UPDATE tracks SET albumArtUri = :artworkUri WHERE id = :trackId")
    suspend fun updateTrackArtwork(trackId: String, artworkUri: String)

    @Query("UPDATE tracks SET albumArtUri = NULL WHERE albumArtUri LIKE '%downloaded_covers%'")
    suspend fun clearDownloadedCoversArtwork()

    @Query("UPDATE tracks SET isFavorite = NOT isFavorite WHERE id = :trackId")
    suspend fun toggleFavorite(trackId: String)

    @Query("UPDATE tracks SET playCount = playCount + 1 WHERE id = :trackId")
    suspend fun incrementPlayCount(trackId: String)

    @Insert
    suspend fun insertPlayHistory(history: PlayHistoryEntity)

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun deleteTrack(id: String)

    @Query("DELETE FROM tracks")
    suspend fun deleteAllTracks()

    // Smart Playlist Queries
    @Query("SELECT * FROM tracks WHERE LOWER(genre) = LOWER(:genre) ORDER BY title ASC LIMIT :limit")
    fun getTracksByGenre(genre: String, limit: Int = 100): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE playCount >= :minPlayCount ORDER BY playCount DESC, title ASC LIMIT :limit")
    fun getTracksByMinPlayCount(minPlayCount: Int = 1, limit: Int = 100): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE dateAdded >= :sinceTimestamp ORDER BY dateAdded DESC, title ASC LIMIT :limit")
    fun getTracksByDateAdded(sinceTimestamp: Long, limit: Int = 100): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY dateAdded DESC LIMIT :limit")
    fun getRecentTracks(limit: Int = 50): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY playCount DESC LIMIT :limit")
    fun getMostPlayedTracks(limit: Int = 50): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isFavorite = 1 ORDER BY title ASC LIMIT :limit")
    fun getFavoriteTracks(limit: Int = 100): Flow<List<TrackEntity>>

    @Query("SELECT DISTINCT genre FROM tracks WHERE genre IS NOT NULL AND genre != '' AND genre != 'Unknown' ORDER BY genre ASC")
    fun getAllGenres(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM tracks WHERE LOWER(genre) = LOWER(:genre)")
    suspend fun getTrackCountByGenre(genre: String): Int

    @Query("SELECT COUNT(*) FROM tracks WHERE playCount >= :minPlayCount")
    suspend fun getTrackCountByMinPlayCount(minPlayCount: Int): Int

    @Query("SELECT COUNT(*) FROM tracks WHERE dateAdded >= :sinceTimestamp")
    suspend fun getTrackCountByDateAdded(sinceTimestamp: Long): Int

    @Query("SELECT COUNT(*) FROM tracks WHERE isFavorite = 1")
    suspend fun getFavoriteTrackCount(): Int
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun getAllPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE isSmart = 1")
    fun getSmartPlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists WHERE isSmart = 1 AND smartType = :smartType LIMIT 1")
    suspend fun getSmartPlaylistByType(smartType: String): PlaylistEntity?

    @Query("SELECT * FROM playlists WHERE isSmart = 1 AND smartType = :smartType AND smartCriteria = :criteria LIMIT 1")
    suspend fun getSmartPlaylistByTypeAndCriteria(smartType: String, criteria: String): PlaylistEntity?

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getPlaylistById(id: Long): PlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :id")
    suspend fun renamePlaylist(id: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("SELECT COUNT(*) FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getPlaylistTrackCount(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTrack(ref: PlaylistTrackCrossRef)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(refs: List<PlaylistTrackCrossRef>)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)

    @Query("DELETE FROM playlist_tracks WHERE trackId = :trackId")
    suspend fun removeTrackFromAllPlaylists(trackId: String)

    @Query("""
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId
        ORDER BY pt.sortOrder ASC
    """)
    fun getTracksForPlaylist(playlistId: Long): Flow<List<TrackEntity>>

    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    suspend fun getAllPlaylistsList(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getPlaylistTrackRefs(playlistId: Long): List<PlaylistTrackCrossRef>

    @Query("DELETE FROM playlist_tracks WHERE trackId IN (:ids)")
    suspend fun removeTracksFromAllPlaylists(ids: List<String>)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)
}

@Dao
interface RadioStationDao {
    @Query("SELECT * FROM radio_stations ORDER BY name ASC")
    fun getAllStations(): Flow<List<RadioStationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStation(station: RadioStationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStations(stations: List<RadioStationEntity>)

    @Query("DELETE FROM radio_stations WHERE id = :id")
    suspend fun deleteStation(id: Long)

    @Query("UPDATE radio_stations SET isFavorite = NOT isFavorite WHERE id = :id")
    suspend fun toggleFavorite(id: Long)
}

@Dao
interface VideoDao {
    @Query("SELECT * FROM videos ORDER BY dateAdded DESC")
    fun getAllVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos WHERE id = :id LIMIT 1")
    suspend fun getVideoById(id: String): VideoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideos(videos: List<VideoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideo(video: VideoEntity)

    @Update
    suspend fun updateVideo(video: VideoEntity)

    @Query("UPDATE videos SET lastPosition = :position WHERE id = :id")
    suspend fun updateLastPosition(id: String, position: Long)

    @Query("UPDATE videos SET isFavorite = NOT isFavorite WHERE id = :id")
    suspend fun toggleFavorite(id: String)

    @Query("DELETE FROM videos WHERE id = :id")
    suspend fun deleteVideo(id: String)

    @Query("SELECT * FROM video_playlists ORDER BY createdAt DESC")
    fun getAllVideoPlaylists(): Flow<List<VideoPlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideoPlaylist(playlist: VideoPlaylistEntity)

    @Query("DELETE FROM video_playlists WHERE id = :id")
    suspend fun deleteVideoPlaylist(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addVideoToPlaylist(item: VideoPlaylistItemEntity)

    @Query("DELETE FROM video_playlist_items WHERE playlistId = :playlistId AND videoId = :videoId")
    suspend fun removeVideoFromPlaylist(playlistId: String, videoId: String)

    @Query("""
        SELECT v.* FROM videos v
        INNER JOIN video_playlist_items vpi ON v.id = vpi.videoId
        WHERE vpi.playlistId = :playlistId
        ORDER BY v.title ASC
    """)
    fun getVideosForPlaylist(playlistId: String): Flow<List<VideoEntity>>
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles WHERE email = :email LIMIT 1")
    suspend fun getUserProfile(email: String): UserProfileEntity?

    @Query("SELECT * FROM user_profiles ORDER BY createdAt DESC LIMIT 1")
    suspend fun getLatestProfile(): UserProfileEntity?

    @Query("SELECT * FROM user_profiles ORDER BY createdAt DESC")
    fun getAllProfilesFlow(): Flow<List<UserProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateProfile(profile: UserProfileEntity)

    @Query("DELETE FROM user_profiles WHERE email = :email")
    suspend fun deleteProfile(email: String)
}

@Dao
interface AudioPinDao {
    @Query("SELECT * FROM audio_pins ORDER BY createdAt DESC")
    fun getAllPins(): Flow<List<AudioPinEntity>>

    @Query("SELECT * FROM audio_pins ORDER BY createdAt DESC")
    suspend fun getAllPinsList(): List<AudioPinEntity>

    @Query("SELECT * FROM audio_pins WHERE trackId = :trackId ORDER BY timestampMs ASC")
    fun getPinsForTrack(trackId: String): Flow<List<AudioPinEntity>>

    @Query("SELECT * FROM audio_pins WHERE ldockDocUri IS NOT NULL AND ldockDocUri != '' ORDER BY createdAt DESC")
    fun getLinkedDocumentPins(): Flow<List<AudioPinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPin(pin: AudioPinEntity): Long

    @Update
    suspend fun updatePin(pin: AudioPinEntity)

    @Query("DELETE FROM audio_pins WHERE id = :id")
    suspend fun deletePin(id: Long)
}


