package com.example.domain.repository

import com.example.domain.model.Playlist
import com.example.domain.model.Track
import kotlinx.coroutines.flow.Flow

interface AudioRepository {
    fun getAllTracks(): Flow<List<Track>>
    fun getPlaylists(): Flow<List<Playlist>>
    fun getTracksForPlaylist(playlistId: Long): Flow<List<Track>>
    fun getTracksForPlaylist(playlist: Playlist): Flow<List<Track>>
    fun getAvailableGenres(): Flow<List<String>>

    suspend fun scanLocalAudio(): Int
    suspend fun scanFolder(folderUri: String): Int
    suspend fun scanCustomFolders(folderUris: Collection<String>): Int
    suspend fun cleanUpMissingTracks(): Int
    suspend fun getAllTracksDirect(): List<Track>
    suspend fun getAllPlaylistsWithTracks(): List<Pair<Playlist, List<Track>>>
    suspend fun restorePlaylistsAndFavorites(
        playlists: List<Pair<String, List<String>>>,
        favoriteUris: List<String>
    )
    suspend fun saveTracks(tracks: List<Track>)
    suspend fun updateTrackTags(
        trackId: String,
        title: String,
        artist: String,
        album: String,
        genre: String,
        year: String,
        trackNumber: Int
    )
    suspend fun setCustomArtwork(trackId: String, imageUri: String): String?
    suspend fun toggleFavorite(trackId: String): Boolean
    suspend fun recordPlay(trackId: String)
    suspend fun deleteTrackPermanently(trackId: String, uriString: String): Boolean

    suspend fun createPlaylist(name: String, description: String = ""): Long
    suspend fun createSmartPlaylist(
        name: String,
        description: String = "",
        smartType: String,
        criteria: String? = null,
        limit: Int = 100
    ): Long
    suspend fun ensureDefaultSmartPlaylists(suppressedSmartTypes: Set<String> = emptySet())
    suspend fun getPlaylistSmartType(playlistId: Long): String?
    suspend fun renamePlaylist(playlistId: Long, newName: String)
    suspend fun deletePlaylist(playlistId: Long)
    suspend fun addTrackToPlaylist(playlistId: Long, trackId: String)
    suspend fun addTracksToPlaylist(playlistId: Long, trackIds: List<String>)
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String)
    suspend fun reorderPlaylistTracks(playlistId: Long, trackIds: List<String>)
}
