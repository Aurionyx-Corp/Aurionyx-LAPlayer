package com.example.domain.model

import com.example.util.currentTimeMillis

enum class AppTheme(
    val id: String,
    val displayName: String,
    val mood: String,
    val culturalLanguage: AppLanguage? = null
) {
    WATER_ON_SAND("water_on_sand", "Water on Sand", "Calm Liquid"),
    DEEP_OCEAN("deep_ocean", "Ocean Glass", "Abyssal Calm"),
    COFFEE_CREAM("coffee_cream", "Coffee & Cream", "Warm Cozy"),
    WINE_ROSE("wine_rose", "Wine & Rose", "Rich Velvet"),
    MINT_WATER("mint_water", "Mint & Water", "Fresh Pure"),
    SUNSET_LIQUID("sunset_liquid", "Sunset Liquid", "Golden Horizon"),
    COSMIC_FLUID("cosmic_fluid", "Cosmic Fluid", "Astral Flow"),
    // 8 Exclusive Cultural Heritage Editions
    CULTURAL_RUSSIA("cultural_russia", "Gzhel Porcelain", "Cobalt Glaze • RU", AppLanguage.RUSSIAN),
    CULTURAL_BELARUS("cultural_belarus", "Rushnyk Linen", "Madder Weave • BE", AppLanguage.BELARUSIAN),
    CULTURAL_UKRAINE("cultural_ukraine", "Petrykivka Azure", "Ochre Botanical • UK", AppLanguage.UKRAINIAN),
    CULTURAL_ENGLAND("cultural_england", "Savile Heritage", "Brass Tartan • EN", AppLanguage.ENGLISH),
    CULTURAL_POLAND("cultural_poland", "Baltic Amber", "Cognac Inlay • PL", AppLanguage.POLISH),
    CULTURAL_KAZAKHSTAN("cultural_kazakhstan", "Steppe Turquoise", "Gold Filigree • KK", AppLanguage.KAZAKH),
    CULTURAL_BULGARIA("cultural_bulgaria", "Rose Valley", "Damask Silk • BG", AppLanguage.BULGARIAN),
    CULTURAL_CHINA("cultural_china", "Imperial Lacquer", "Xiangyun Bronze • ZH", AppLanguage.CHINESE),
    // Preserved themes
    AQUA_GLASS("aqua_glass", "Aqua Glass", "Fresh"),
    AMBER_GLOW("amber_glow", "Amber Glow", "Cozy"),
    VIOLET_DREAM("violet_dream", "Violet Dream", "Mystical"),
    OBSIDIAN("obsidian", "Obsidian", "OLED Pure"),
    ROSE_QUARTZ("rose_quartz", "Rose Quartz", "Soft"),
    NEON_PULSE("neon_pulse", "Neon Pulse", "Cyberpunk"),
    FOREST_NIGHT("forest_night", "Forest Night", "Nature"),
    SUNSET_GLOW("sunset_glow", "Sunset Glow", "Warm"),
    ARCTIC_ICE("arctic_ice", "Arctic Ice", "Cold"),
    ROYAL_GOLD("royal_gold", "Royal Gold", "Premium"),
    ADAPTIVE("adaptive", "Adaptive Art", "Dynamic");

    companion object {
        fun fromId(id: String): AppTheme {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: WATER_ON_SAND
        }
    }
}

enum class AppLanguage(val code: String, val displayName: String, val nativeName: String) {
    RUSSIAN("ru", "Russian", "Русский"),
    BELARUSIAN("be", "Belarusian", "Беларуская"),
    UKRAINIAN("uk", "Ukrainian", "Українська"),
    ENGLISH("en", "English", "English"),
    POLISH("pl", "Polish", "Polski"),
    KAZAKH("kk", "Kazakh", "Қазақша"),
    BULGARIAN("bg", "Bulgarian", "Български"),
    CHINESE("zh", "Chinese", "中文");

    companion object {
        fun fromCode(code: String): AppLanguage {
            return entries.find { it.code.equals(code, ignoreCase = true) } ?: ENGLISH
        }
    }
}

enum class UiStyle(val id: String, val displayName: String) {
    LIQUID_GLASS("liquid_glass", "Liquid Glass"),
    AIMP_CLASSIC("aimp_classic", "AIMP Classic");

    companion object {
        fun fromId(id: String): UiStyle {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: LIQUID_GLASS
        }
    }
}

enum class AppDestination {
    LIBRARY,
    VIDEO,
    RADIO,
    EQUALIZER,
    SETTINGS,
    PROFILE
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class VisualizerMode {
    LIQUID_WAVE,
    NEON_BARS,
    RADIAL_AURA
}

enum class SortMode {
    TITLE_ASC,
    TITLE_DESC,
    ARTIST_ASC,
    ALBUM_ASC,
    DURATION_DESC,
    DATE_ADDED_DESC,
    PLAY_COUNT_DESC
}

data class Track(
    val id: String,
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
    val dateAdded: Long = currentTimeMillis(),
    val playCount: Int = 0,
    val isFavorite: Boolean = false,
    val isCueVirtual: Boolean = false,
    val cueStartMs: Long = 0,
    val isRadioStream: Boolean = false,
    val lyrics: String? = null
)

enum class SmartPlaylistType(val id: String) {
    GENRE("genre"),
    PLAY_COUNT("play_count"),
    DATE_ADDED("date_added"),
    FAVORITES("favorites")
}

data class Playlist(
    val id: Long = 0,
    val name: String,
    val description: String = "",
    val trackCount: Int = 0,
    val isSmart: Boolean = false,
    val smartType: String? = null, // "genre", "play_count", "date_added", "favorites"
    val smartCriteria: String? = null, // e.g. genre name like "Rock", min play count "1", or days "30"
    val smartLimit: Int = 100,
    val createdAt: Long = currentTimeMillis(),
    val coverRes: Int? = null
)

data class RadioStation(
    val id: Long = 0,
    val name: String,
    val streamUrl: String,
    val genre: String,
    val country: String = "Global",
    val bitrate: String = "192 kbps",
    val isFavorite: Boolean = false
)

data class CueTrack(
    val trackNumber: Int,
    val title: String,
    val performer: String,
    val startOffsetMs: Long,
    val endOffsetMs: Long? = null
)

data class LyricsLine(
    val timestampMs: Long,
    val text: String
)

data class EqualizerBand(
    val bandIndex: Int,
    val centerFreqHz: Int,
    val gainDb: Float // -15.0f to +15.0f
)

data class EqualizerPreset(
    val name: String,
    val gains: List<Float>, // 10 ISO band gains
    val description: String? = null,
    val isRecommended: Boolean = false
)

data class UserProfile(
    val email: String = "cooolget06@gmail.com",
    val displayName: String = "Aurionyx User",
    val avatarPreset: String = "neon_aurora",
    val avatarUri: String? = null,
    val theme: String = "aqua_glass",
    val language: String = "en",
    val isLoggedIn: Boolean = false,
    val memberSince: String = "2026",
    val equalizerPresets: Map<String, List<Float>> = emptyMap(),
    val playlists: List<Playlist> = emptyList(),
    val favorites: List<String> = emptyList(),
    val noiseSuppressorEnabled: Boolean = false,
    val createdAt: Long = currentTimeMillis()
)

data class Video(
    val id: String,
    val title: String,
    val filePath: String,
    val duration: Long,
    val resolution: String? = null,
    val thumbnailPath: String? = null,
    val lastPosition: Long = 0,
    val isFavorite: Boolean = false,
    val folderName: String = "Videos",
    val sizeBytes: Long = 0,
    val dateAdded: Long = currentTimeMillis()
)

data class VideoPlaylist(
    val id: String,
    val name: String,
    val createdAt: Long = currentTimeMillis()
)

data class VideoPlaylistItem(
    val playlistId: String,
    val videoId: String
)

sealed class FileItem {
    abstract val name: String
    abstract val path: String

    data class Folder(
        override val name: String,
        override val path: String,
        val itemCount: Int = 0
    ) : FileItem()

    data class TrackItem(
        override val name: String,
        override val path: String,
        val track: Track
    ) : FileItem()
}

data class FeedbackMessage(
    val recipient: String = "cooolget06@gmail.com",
    val subject: String = "Feedback: LAPlayer",
    val message: String = "",
    val includeLogs: Boolean = true,
    val appVersion: String = "1.0.0",
    val deviceModel: String = "",
    val androidVersion: String = ""
)

enum class BubblePosition(val id: String) {
    LEFT("left"),
    RIGHT("right");

    companion object {
        fun fromId(id: String): BubblePosition {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: RIGHT
        }
    }
}

enum class BubbleSize(val dp: Int) {
    SMALL(40),
    MEDIUM(56),
    LARGE(72);

    companion object {
        fun fromDp(dp: Int): BubbleSize {
            return entries.find { it.dp == dp } ?: MEDIUM
        }
    }
}

enum class BubbleStyle(val id: String) {
    GLASS("glass"),
    SOLID("solid"),
    MINIMAL("minimal");

    companion object {
        fun fromId(id: String): BubbleStyle {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: GLASS
        }
    }
}

enum class BubbleShowOn(val id: String) {
    ALWAYS("always"),
    ONLY_PLAYING("only_playing"),
    NEVER("never");

    companion object {
        fun fromId(id: String): BubbleShowOn {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: ONLY_PLAYING
        }
    }
}

enum class CameraCutoutPosition(val id: String, val displayName: String) {
    CENTER("center", "Center"),
    LEFT("left", "Left"),
    RIGHT("right", "Right");

    companion object {
        fun fromId(id: String): CameraCutoutPosition {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: CENTER
        }
    }
}

data class BubbleSettings(
    val isEnabled: Boolean = false,
    val position: BubblePosition = BubblePosition.RIGHT,
    val size: BubbleSize = BubbleSize.MEDIUM,
    val transparency: Float = 0.85f, // 0.3f to 0.9f
    val style: BubbleStyle = BubbleStyle.GLASS,
    val showOn: BubbleShowOn = BubbleShowOn.ONLY_PLAYING,
    val cameraPosition: CameraCutoutPosition = CameraCutoutPosition.CENTER,
    val isDynamicDropEnabled: Boolean = true
)

enum class AudioExportFormat(
    val id: String,
    val extension: String,
    val mimeType: String,
    val displayLabel: String,
    val isLossless: Boolean
) {
    FLAC("FLAC", "flac", "audio/flac", "FLAC", true),
    MP3("MP3", "mp3", "audio/mpeg", "MP3", false),
    WAV("WAV", "wav", "audio/wav", "WAV", true),
    M4A("M4A", "m4a", "audio/mp4", "M4A (AAC)", false),
    OGG("OGG", "ogg", "audio/ogg", "OGG", false)
}

data class AudioPin(
    val id: Long = 0,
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
    val createdAt: Long = currentTimeMillis()
)

enum class BiometricAuthMode(val id: String) {
    AUTO("auto"),
    FINGERPRINT("fingerprint"),
    FACE("face");

    companion object {
        fun fromId(id: String): BiometricAuthMode {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: AUTO
        }
    }
}

enum class FingerprintSensorPlacement(val id: String) {
    UNDER_DISPLAY("under_display"),
    SIDE("side"),
    REAR("rear"),
    FACE("face");

    companion object {
        fun fromId(id: String): FingerprintSensorPlacement {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: UNDER_DISPLAY
        }
    }
}

enum class LockoutCharacterStage {
    NONE,
    WARNING_1,
    FROST_2,
    FROZEN_3
}
