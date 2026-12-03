package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.Playlist
import com.example.domain.model.RadioStation
import com.example.domain.model.Track

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val uri: String,
    val folderName: String = "Music",
    val albumArtUri: String? = null,
    val albumArtRes: Int? = null,
    val genre: String = "Unknown",
    val year: String = "",
    val trackNumber: Int = 1,
    val bitrate: Int = 320,
    val sampleRate: Int = 44100,
    val format: String = "MP3",
    val fileSize: Long = 0,
    val dateAdded: Long = System.currentTimeMillis(),
    val playCount: Int = 0,
    val isFavorite: Boolean = false,
    val isCueVirtual: Boolean = false,
    val cueStartMs: Long = 0,
    val isRadioStream: Boolean = false,
    val lyrics: String? = null
) {
    fun toDomain(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        uri = uri,
        folderName = folderName,
        albumArtUri = albumArtUri,
        albumArtRes = albumArtRes,
        genre = genre,
        year = year,
        trackNumber = trackNumber,
        bitrate = bitrate,
        sampleRate = sampleRate,
        format = format,
        fileSize = fileSize,
        dateAdded = dateAdded,
        playCount = playCount,
        isFavorite = isFavorite,
        isCueVirtual = isCueVirtual,
        cueStartMs = cueStartMs,
        isRadioStream = isRadioStream,
        lyrics = lyrics
    )

    companion object {
        fun fromDomain(track: Track): TrackEntity = TrackEntity(
            id = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.durationMs,
            uri = track.uri,
            folderName = track.folderName,
            albumArtUri = track.albumArtUri,
            albumArtRes = track.albumArtRes,
            genre = track.genre,
            year = track.year,
            trackNumber = track.trackNumber,
            bitrate = track.bitrate,
            sampleRate = track.sampleRate,
            format = track.format,
            fileSize = track.fileSize,
            dateAdded = track.dateAdded,
            playCount = track.playCount,
            isFavorite = track.isFavorite,
            isCueVirtual = track.isCueVirtual,
            cueStartMs = track.cueStartMs,
            isRadioStream = track.isRadioStream,
            lyrics = track.lyrics
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val isSmart: Boolean = false,
    val smartType: String? = null, // "genre", "play_count", "date_added", "favorites"
    val smartCriteria: String? = null, // e.g. genre name like "Rock", min play count "1", or days "30"
    val smartLimit: Int = 100,
    val createdAt: Long = System.currentTimeMillis(),
    val coverRes: Int? = null
) {
    fun toDomain(trackCount: Int): Playlist = Playlist(
        id = id,
        name = name,
        description = description,
        trackCount = trackCount,
        isSmart = isSmart,
        smartType = smartType,
        smartCriteria = smartCriteria,
        smartLimit = smartLimit,
        createdAt = createdAt,
        coverRes = coverRes
    )

    companion object {
        fun fromDomain(playlist: Playlist): PlaylistEntity = PlaylistEntity(
            id = playlist.id,
            name = playlist.name,
            description = playlist.description,
            isSmart = playlist.isSmart,
            smartType = playlist.smartType,
            smartCriteria = playlist.smartCriteria,
            smartLimit = playlist.smartLimit,
            createdAt = playlist.createdAt,
            coverRes = playlist.coverRes
        )
    }
}

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: String,
    val sortOrder: Int = 0
)

@Entity(tableName = "radio_stations")
data class RadioStationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val streamUrl: String,
    val genre: String,
    val country: String = "Global",
    val bitrate: String = "192 kbps",
    val isFavorite: Boolean = false
) {
    fun toDomain(): RadioStation = RadioStation(
        id = id,
        name = name,
        streamUrl = streamUrl,
        genre = genre,
        country = country,
        bitrate = bitrate,
        isFavorite = isFavorite
    )

    companion object {
        fun fromDomain(station: RadioStation): RadioStationEntity = RadioStationEntity(
            id = station.id,
            name = station.name,
            streamUrl = station.streamUrl,
            genre = station.genre,
            country = station.country,
            bitrate = station.bitrate,
            isFavorite = station.isFavorite
        )
    }
}

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: String,
    val playedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val id: String,
    val title: String,
    val filePath: String,
    val duration: Long,
    val resolution: String? = null,
    val thumbnailPath: String? = null,
    val lastPosition: Long = 0,
    val isFavorite: Boolean = false,
    val folderName: String = "Videos",
    val sizeBytes: Long = 0,
    val dateAdded: Long = System.currentTimeMillis()
) {
    fun toDomain(): com.example.domain.model.Video = com.example.domain.model.Video(
        id = id,
        title = title,
        filePath = filePath,
        duration = duration,
        resolution = resolution,
        thumbnailPath = thumbnailPath,
        lastPosition = lastPosition,
        isFavorite = isFavorite,
        folderName = folderName,
        sizeBytes = sizeBytes,
        dateAdded = dateAdded
    )

    companion object {
        fun fromDomain(video: com.example.domain.model.Video): VideoEntity = VideoEntity(
            id = video.id,
            title = video.title,
            filePath = video.filePath,
            duration = video.duration,
            resolution = video.resolution,
            thumbnailPath = video.thumbnailPath,
            lastPosition = video.lastPosition,
            isFavorite = video.isFavorite,
            folderName = video.folderName,
            sizeBytes = video.sizeBytes,
            dateAdded = video.dateAdded
        )
    }
}

@Entity(tableName = "video_playlists")
data class VideoPlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): com.example.domain.model.VideoPlaylist = com.example.domain.model.VideoPlaylist(
        id = id,
        name = name,
        createdAt = createdAt
    )

    companion object {
        fun fromDomain(pl: com.example.domain.model.VideoPlaylist): VideoPlaylistEntity = VideoPlaylistEntity(
            id = pl.id,
            name = pl.name,
            createdAt = pl.createdAt
        )
    }
}

@Entity(
    tableName = "video_playlist_items",
    primaryKeys = ["playlistId", "videoId"]
)
data class VideoPlaylistItemEntity(
    val playlistId: String,
    val videoId: String
)

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val email: String,
    val passwordHash: String,
    val displayName: String = "Aurionyx User",
    val avatarPreset: String = "neon_aurora",
    val avatarUri: String? = null,
    val theme: String = "aqua_glass",
    val language: String = "en",
    val equalizerPresetsJson: String = "{}",
    val playlistsJson: String = "[]",
    val favoritesJson: String = "[]",
    val noiseSuppressorEnabled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audio_pins")
data class AudioPinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: String,
    val trackTitle: String,
    val trackArtist: String = "",
    val trackUri: String = "",
    val timestampMs: Long,
    val label: String = "",
    val note: String = "",
    val ldockDocUri: String? = null,
    val ldockDocTitle: String? = null,
    val ldockPage: Int = 1,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): com.example.domain.model.AudioPin = com.example.domain.model.AudioPin(
        id = id,
        trackId = trackId,
        trackTitle = trackTitle,
        trackArtist = trackArtist,
        trackUri = trackUri,
        timestampMs = timestampMs,
        label = label,
        note = note,
        ldockDocUri = ldockDocUri,
        ldockDocTitle = ldockDocTitle,
        ldockPage = ldockPage.coerceAtLeast(1),
        createdAt = createdAt
    )

    companion object {
        fun fromDomain(pin: com.example.domain.model.AudioPin): AudioPinEntity = AudioPinEntity(
            id = pin.id,
            trackId = pin.trackId,
            trackTitle = pin.trackTitle,
            trackArtist = pin.trackArtist,
            trackUri = pin.trackUri,
            timestampMs = pin.timestampMs.coerceAtLeast(0L),
            label = pin.label,
            note = pin.note,
            ldockDocUri = pin.ldockDocUri,
            ldockDocTitle = pin.ldockDocTitle,
            ldockPage = pin.ldockPage.coerceAtLeast(1),
            createdAt = pin.createdAt
        )
    }
}


