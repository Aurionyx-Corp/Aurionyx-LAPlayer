package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import com.example.data.preferences.PlayerSettings
import com.example.data.security.AurionyxCryptoManager
import com.example.domain.audio.EqualizerSpec
import com.example.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

class EncryptedPassphraseRequiredException : Exception("Encrypted backup passphrase required")

data class ExportResult(
    val file: File,
    val filePath: String,
    val sizeBytes: Long,
    val playlistCount: Int,
    val presetCount: Int,
    val pinCount: Int = 0,
    val isEncrypted: Boolean = true
)

data class BackupPlaylist(
    val name: String,
    val description: String = "",
    val isSmart: Boolean = false,
    val smartType: String? = null,
    val smartCriteria: String? = null,
    val smartLimit: Int = 100,
    val trackUris: List<String> = emptyList(),
    val trackTitles: List<String> = emptyList()
)

data class BackupData(
    val userProfile: UserProfile,
    val theme: AppTheme,
    val uiStyle: UiStyle = UiStyle.LIQUID_GLASS,
    val language: AppLanguage,
    val clarityMode: Boolean,
    val autoDownloadCovers: Boolean,
    val visualizerMode: VisualizerMode,
    val isLiquidBackgroundEnabled: Boolean,
    val isAudioReactiveEnabled: Boolean,
    val volume: Float,
    val speed: Float,
    val pitch: Float,
    val repeatMode: RepeatMode,
    val isShuffle: Boolean,
    val equalizerPreset: String,
    val equalizerGains: List<Float>,
    val preampDb: Float = 0f,
    val bassBoost: Int,
    val virtualizer: Int,
    val replayGain: Boolean,
    val crossfadeSeconds: Int,
    val noiseSuppressorEnabled: Boolean = false,
    val softwareNoiseReductionLevel: Float = 0.0f,
    val customMusicFolders: Set<String>,
    val customPresets: List<EqualizerPreset>,
    val playlists: List<BackupPlaylist>,
    val favoriteTrackUris: List<String>,
    val audioPins: List<AudioPin> = emptyList()
)

object ProfileBackupManager {
    private const val MAX_BACKUP_FILE_BYTES = 100 * 1024 * 1024

    /**
     * Serializes full user profile, playlists, equalizer, themes, and Audio Pins into JSON
     * for both AES-256-GCM encrypted .lapprofile backups and the local security vault.
     */
    fun serializePayloadJson(
        userProfile: UserProfile,
        settings: PlayerSettings,
        customPresets: List<EqualizerPreset>,
        playlistsWithTracks: List<Pair<Playlist, List<Track>>>,
        favoriteTrackUris: List<String>,
        audioPins: List<AudioPin>
    ): String {
        val root = JSONObject()
        root.put("version", 2)
        root.put("appName", "LAPlayer")
        root.put("ecosystem", "Aurionyx")
        root.put("appVersion", "5.0.0")
        root.put("exportTimestamp", System.currentTimeMillis())

        // 1. User Profile
        val profileObj = JSONObject().apply {
            put("displayName", userProfile.displayName)
            put("profileName", userProfile.email)
            put("avatarPreset", userProfile.avatarPreset)
            if (userProfile.avatarUri != null) {
                put("avatarUri", userProfile.avatarUri)
            }
        }
        root.put("profile", profileObj)

        // 2. Settings & Themes
        val settingsObj = JSONObject().apply {
            put("theme", settings.theme.id)
            put("uiStyle", settings.uiStyle.id)
            put("language", settings.language.code)
            put("clarityMode", settings.clarityMode)
            put("autoDownloadCovers", settings.autoDownloadCovers)
            put("visualizerMode", settings.visualizerMode.name)
            put("isLiquidBackgroundEnabled", settings.isLiquidBackgroundEnabled)
            put("isAudioReactiveEnabled", settings.isAudioReactiveEnabled)
            put("volume", settings.volume.toDouble())
            put("speed", settings.speed.toDouble())
            put("pitch", settings.pitch.toDouble())
            put("repeatMode", settings.repeatMode.name)
            put("isShuffle", settings.isShuffle)
            put("equalizerPreset", settings.equalizerPreset)
            put("equalizerGains", JSONArray(EqualizerSpec.resampleTo10Bands(settings.equalizerGains)))
            put("preampDb", settings.preampDb.toDouble())
            put("bassBoost", settings.bassBoost)
            put("virtualizer", settings.virtualizer)
            put("replayGain", settings.replayGainEnabled)
            put("crossfadeSeconds", settings.crossfadeSeconds)
            put("noiseSuppressorEnabled", settings.noiseSuppressorEnabled)
            put("softwareNoiseReductionLevel", settings.softwareNoiseReductionLevel.toDouble())

            val foldersArray = JSONArray()
            settings.customMusicFolders.forEach { foldersArray.put(it) }
            put("customMusicFolders", foldersArray)
        }
        root.put("settings", settingsObj)

        // 3. Custom EQ Presets
        val presetsArray = JSONArray()
        customPresets.forEach { preset ->
            val pObj = JSONObject().apply {
                put("name", preset.name)
                put("gains", JSONArray(preset.gains))
            }
            presetsArray.put(pObj)
        }
        root.put("customEqualizerPresets", presetsArray)

        // 4. Playlists
        val playlistsArray = JSONArray()
        playlistsWithTracks.forEach { (playlist, tracks) ->
            val plObj = JSONObject().apply {
                put("name", playlist.name)
                put("description", playlist.description)
                put("isSmart", playlist.isSmart)
                put("smartType", playlist.smartType ?: "")
                put("smartCriteria", playlist.smartCriteria ?: "")
                put("smartLimit", playlist.smartLimit)

                val urisArray = JSONArray()
                val titlesArray = JSONArray()
                tracks.forEach { trk ->
                    urisArray.put(trk.uri)
                    titlesArray.put(trk.title)
                }
                put("trackUris", urisArray)
                put("trackTitles", titlesArray)
            }
            playlistsArray.put(plObj)
        }
        root.put("playlists", playlistsArray)

        // 5. Favorites
        val favsArray = JSONArray()
        favoriteTrackUris.forEach { favsArray.put(it) }
        root.put("favoriteTrackUris", favsArray)

        // 6. Audio Pins & LDock Linked PDFs
        val pinsArray = JSONArray()
        audioPins.forEach { pin ->
            val pinObj = JSONObject().apply {
                put("trackId", pin.trackId)
                put("trackTitle", pin.trackTitle)
                put("trackArtist", pin.trackArtist)
                put("trackUri", pin.trackUri)
                put("timestampMs", pin.timestampMs)
                put("label", pin.label)
                put("note", pin.note)
                if (!pin.ldockDocUri.isNullOrBlank()) put("ldockDocUri", pin.ldockDocUri)
                if (!pin.ldockDocTitle.isNullOrBlank()) put("ldockDocTitle", pin.ldockDocTitle)
                put("ldockPage", pin.ldockPage)
                put("createdAt", pin.createdAt)
            }
            pinsArray.put(pinObj)
        }
        root.put("audioPins", pinsArray)

        return root.toString(2)
    }

    /**
     * Exports encrypted profile backup (.lapprofile) using AES-256-GCM + PBKDF2-HMAC-SHA256.
     */
    suspend fun exportEncryptedBackup(
        context: Context,
        passphrase: String,
        userProfile: UserProfile,
        settings: PlayerSettings,
        customPresets: List<EqualizerPreset>,
        playlistsWithTracks: List<Pair<Playlist, List<Track>>>,
        favoriteTrackUris: List<String>,
        audioPins: List<AudioPin> = emptyList()
    ): Result<ExportResult> = withContext(Dispatchers.IO) {
        try {
            val payloadJson = serializePayloadJson(
                userProfile = userProfile,
                settings = settings,
                customPresets = customPresets,
                playlistsWithTracks = playlistsWithTracks,
                favoriteTrackUris = favoriteTrackUris,
                audioPins = audioPins
            )
            val encryptedEnvelope = AurionyxCryptoManager.encryptBackupEnvelope(payloadJson, passphrase)
            val bytes = encryptedEnvelope.toByteArray(Charsets.UTF_8)

            val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
            val fileName = "LAPlayer_Backup_$timeStamp.lapprofile"

            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            val targetFile = try {
                if (downloadsDir != null && (downloadsDir.exists() || downloadsDir.mkdirs())) {
                    File(downloadsDir, fileName).also { file ->
                        FileOutputStream(file).use { it.write(bytes) }
                    }
                } else {
                    val appDocsDir = File(context.filesDir, "backups").apply { if (!exists()) mkdirs() }
                    File(appDocsDir, fileName).also { file ->
                        FileOutputStream(file).use { it.write(bytes) }
                    }
                }
            } catch (_: Throwable) {
                val appDocsDir = File(context.filesDir, "backups").apply { if (!exists()) mkdirs() }
                File(appDocsDir, fileName).also { file ->
                    FileOutputStream(file).use { it.write(bytes) }
                }
            }

            val internalBackupDir = File(context.filesDir, "backups").apply { if (!exists()) mkdirs() }
            val internalCopy = File(internalBackupDir, fileName)
            if (internalCopy.absolutePath != targetFile.absolutePath) {
                FileOutputStream(internalCopy).use { it.write(bytes) }
            }

            Result.success(
                ExportResult(
                    file = if (internalCopy.exists()) internalCopy else targetFile,
                    filePath = targetFile.absolutePath,
                    sizeBytes = targetFile.length(),
                    playlistCount = playlistsWithTracks.size,
                    presetCount = customPresets.size,
                    pinCount = audioPins.size,
                    isEncrypted = true
                )
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Shares exported .laplayer / .lapprofile backup file via standard Android share sheet.
     */
    fun shareBackupFile(context: Context, file: File) {
        try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                file
            )
            val isEncryptedProfile = file.name.endsWith(".lapprofile", ignoreCase = true) || file.name.endsWith(".laplayer", ignoreCase = true)
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = if (isEncryptedProfile) "application/octet-stream" else "application/json"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "LAPlayer Encrypted Backup")
                putExtra(Intent.EXTRA_TEXT, "LAPlayer encrypted backup (${file.name})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(shareIntent, "Share LAPlayer Backup").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Reads and parses encrypted .lapprofile / legacy .laplayer backups, or legacy plaintext .lapprofile JSON from SAF Uri.
     */
    suspend fun importProfile(
        context: Context,
        fileUri: Uri,
        passphrase: String? = null
    ): Result<BackupData> = withContext(Dispatchers.IO) {
        try {
            val rawBytes = context.contentResolver.openInputStream(fileUri)?.use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_BACKUP_FILE_BYTES) { "Backup file is too large" }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            } ?: return@withContext Result.failure(IllegalArgumentException("Cannot read backup file"))
            val rawText = try {
                String(rawBytes, Charsets.UTF_8)
            } finally {
                rawBytes.fill(0)
            }

            val encrypted = AurionyxCryptoManager.isEncryptedBackupEnvelope(rawText)
            if (passphrase.isNullOrBlank()) {
                return@withContext Result.failure(EncryptedPassphraseRequiredException())
            }
            val jsonString = if (encrypted) {
                AurionyxCryptoManager.decryptBackupEnvelope(rawText, passphrase)
            } else {
                rawText
            }
            val backup = parsePayloadJson(jsonString)

            // Legacy plaintext files are never overwritten. Import creates a separate,
            // password-protected copy in app-private storage before returning the data.
            if (!encrypted) {
                require(passphrase.length >= 12) { "Choose a password of at least 12 characters to protect the migrated backup" }
                val backupDir = File(context.filesDir, "backups").apply { if (!exists() && !mkdirs()) error("Cannot create backup directory") }
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val destination = File(backupDir, "LAPlayer_Migrated_${stamp}_${UUID.randomUUID().toString().take(8)}.lapprofile")
                val temporary = File(backupDir, "${destination.name}.tmp")
                val envelope = AurionyxCryptoManager.encryptBackupEnvelope(rawText, passphrase)
                FileOutputStream(temporary).use { it.write(envelope.toByteArray(Charsets.UTF_8)); it.fd.sync() }
                if (!temporary.renameTo(destination)) {
                    temporary.delete()
                    error("Could not safely save the encrypted migrated backup")
                }
            }

            Result.success(backup)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun parsePayloadJson(jsonString: String): BackupData {
        val root = JSONObject(jsonString)

        // 1. Profile
        val profileObj = root.optJSONObject("profile")
        val userProfile = if (profileObj != null) {
            UserProfile(
                displayName = profileObj.optString("displayName", "Aurionyx User"),
                email = profileObj.optString("profileName", profileObj.optString("email", "local-profile")),
                avatarPreset = profileObj.optString("avatarPreset", "lotus_aurionyx"),
                avatarUri = if (profileObj.has("avatarUri")) profileObj.optString("avatarUri").takeIf { it.isNotBlank() } else null,
                isLoggedIn = false
            )
        } else UserProfile()

        // 2. Settings & Themes
        val settingsObj = root.optJSONObject("settings")
        val theme = AppTheme.fromId(settingsObj?.optString("theme", AppTheme.WATER_ON_SAND.id) ?: AppTheme.WATER_ON_SAND.id)
        val uiStyle = UiStyle.fromId(settingsObj?.optString("uiStyle", UiStyle.LIQUID_GLASS.id) ?: UiStyle.LIQUID_GLASS.id)
        val language = AppLanguage.fromCode(settingsObj?.optString("language", AppLanguage.RUSSIAN.code) ?: AppLanguage.RUSSIAN.code)
        val clarityMode = settingsObj?.optBoolean("clarityMode", false) ?: false
        val autoDownloadCovers = settingsObj?.optBoolean("autoDownloadCovers", true) ?: true
        val visMode = try {
            VisualizerMode.valueOf(settingsObj?.optString("visualizerMode", VisualizerMode.LIQUID_WAVE.name) ?: VisualizerMode.LIQUID_WAVE.name)
        } catch (e: Exception) { VisualizerMode.LIQUID_WAVE }
        val isLiquidBg = settingsObj?.optBoolean("isLiquidBackgroundEnabled", true) ?: true
        val isAudioReactive = settingsObj?.optBoolean("isAudioReactiveEnabled", true) ?: true
        val volume = (settingsObj?.optDouble("volume", 0.85)?.toFloat() ?: 0.85f).coerceIn(0f, 1f)
        val speed = (settingsObj?.optDouble("speed", 1.0)?.toFloat() ?: 1.0f).coerceIn(0.25f, 3.0f)
        val pitch = (settingsObj?.optDouble("pitch", 0.0)?.toFloat() ?: 0.0f).coerceIn(-12f, 12f)
        val repeatMode = try {
            RepeatMode.valueOf(settingsObj?.optString("repeatMode", RepeatMode.OFF.name) ?: RepeatMode.OFF.name)
        } catch (e: Exception) { RepeatMode.OFF }
        val isShuffle = settingsObj?.optBoolean("isShuffle", false) ?: false
        val eqPreset = settingsObj?.optString("equalizerPreset", "Aurionyx Liquid Master") ?: "Aurionyx Liquid Master"

        val gainsList = mutableListOf<Float>()
        val gainsArray = settingsObj?.optJSONArray("equalizerGains")
        if (gainsArray != null) {
            for (i in 0 until gainsArray.length()) {
                gainsList.add(gainsArray.optDouble(i, 0.0).toFloat())
            }
        }
        val finalGains = EqualizerSpec.resampleTo10Bands(gainsList)
        val preampDb = EqualizerSpec.clampPreamp(settingsObj?.optDouble("preampDb", 0.0)?.toFloat() ?: 0f)
        val bassBoost = settingsObj?.optInt("bassBoost", 25) ?: 25
        val virtualizer = settingsObj?.optInt("virtualizer", 15) ?: 15
        val replayGain = settingsObj?.optBoolean("replayGain", true) ?: true
        val crossfade = settingsObj?.optInt("crossfadeSeconds", 3) ?: 3
        val noiseSuppressorEnabled = settingsObj?.optBoolean("noiseSuppressorEnabled", false) ?: false
        val softwareNoiseReductionLevel = (settingsObj?.optDouble("softwareNoiseReductionLevel", 0.0)?.toFloat() ?: 0.0f)
            .coerceIn(0f, 1f)

        val customFolders = mutableSetOf<String>()
        val foldersArray = settingsObj?.optJSONArray("customMusicFolders")
        if (foldersArray != null) {
            for (i in 0 until foldersArray.length()) {
                customFolders.add(foldersArray.optString(i))
            }
        }

        // 3. Custom Presets
        val customPresets = mutableListOf<EqualizerPreset>()
        val presetsArray = root.optJSONArray("customEqualizerPresets")
        if (presetsArray != null) {
            for (i in 0 until presetsArray.length()) {
                val pObj = presetsArray.getJSONObject(i)
                val pName = pObj.optString("name", "Custom")
                val pGains = mutableListOf<Float>()
                val pGainsArray = pObj.optJSONArray("gains")
                if (pGainsArray != null) {
                    for (g in 0 until pGainsArray.length()) {
                        pGains.add(pGainsArray.optDouble(g, 0.0).toFloat())
                    }
                }
                customPresets.add(EqualizerPreset(pName, EqualizerSpec.resampleTo10Bands(pGains)))
            }
        }

        // 4. Playlists
        val playlists = mutableListOf<BackupPlaylist>()
        val playlistsArray = root.optJSONArray("playlists")
        if (playlistsArray != null) {
            for (i in 0 until playlistsArray.length()) {
                val plObj = playlistsArray.getJSONObject(i)
                val name = plObj.optString("name", "Playlist")
                val desc = plObj.optString("description", "")
                val isSmart = plObj.optBoolean("isSmart", false)
                val smartType = plObj.optString("smartType").takeIf { it.isNotBlank() }
                val smartCriteria = plObj.optString("smartCriteria").takeIf { it.isNotBlank() }
                val smartLimit = plObj.optInt("smartLimit", 100)

                val uris = mutableListOf<String>()
                val urisArray = plObj.optJSONArray("trackUris")
                if (urisArray != null) {
                    for (u in 0 until urisArray.length()) {
                        uris.add(urisArray.getString(u))
                    }
                }

                val titles = mutableListOf<String>()
                val titlesArray = plObj.optJSONArray("trackTitles")
                if (titlesArray != null) {
                    for (t in 0 until titlesArray.length()) {
                        titles.add(titlesArray.getString(t))
                    }
                }

                playlists.add(
                    BackupPlaylist(
                        name = name,
                        description = desc,
                        isSmart = isSmart,
                        smartType = smartType,
                        smartCriteria = smartCriteria,
                        smartLimit = smartLimit,
                        trackUris = uris,
                        trackTitles = titles
                    )
                )
            }
        }

        // 5. Favorites
        val favorites = mutableListOf<String>()
        val favsArray = root.optJSONArray("favoriteTrackUris")
        if (favsArray != null) {
            for (f in 0 until favsArray.length()) {
                favorites.add(favsArray.getString(f))
            }
        }

        // 6. Audio Pins
        val audioPins = mutableListOf<AudioPin>()
        val pinsArray = root.optJSONArray("audioPins")
        if (pinsArray != null) {
            for (p in 0 until pinsArray.length()) {
                val pinObj = pinsArray.getJSONObject(p)
                audioPins.add(
                    AudioPin(
                        id = 0,
                        trackId = pinObj.optString("trackId", ""),
                        trackTitle = pinObj.optString("trackTitle", ""),
                        trackArtist = pinObj.optString("trackArtist", ""),
                        trackUri = pinObj.optString("trackUri", ""),
                        timestampMs = pinObj.optLong("timestampMs", 0L),
                        label = pinObj.optString("label", ""),
                        note = pinObj.optString("note", ""),
                        ldockDocUri = pinObj.optString("ldockDocUri").takeIf { it.isNotBlank() },
                        ldockDocTitle = pinObj.optString("ldockDocTitle").takeIf { it.isNotBlank() },
                        ldockPage = pinObj.optInt("ldockPage", 1).coerceAtLeast(1),
                        createdAt = pinObj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val backup = BackupData(
            userProfile = userProfile,
            theme = theme,
            uiStyle = uiStyle,
            language = language,
            clarityMode = clarityMode,
            autoDownloadCovers = autoDownloadCovers,
            visualizerMode = visMode,
            isLiquidBackgroundEnabled = isLiquidBg,
            isAudioReactiveEnabled = isAudioReactive,
            volume = volume,
            speed = speed,
            pitch = pitch,
            repeatMode = repeatMode,
            isShuffle = isShuffle,
            equalizerPreset = eqPreset,
            equalizerGains = finalGains,
            preampDb = preampDb,
            bassBoost = bassBoost,
            virtualizer = virtualizer,
            replayGain = replayGain,
            crossfadeSeconds = crossfade,
            noiseSuppressorEnabled = noiseSuppressorEnabled,
            softwareNoiseReductionLevel = softwareNoiseReductionLevel,
            customMusicFolders = customFolders,
            customPresets = customPresets,
            playlists = playlists,
            favoriteTrackUris = favorites,
            audioPins = audioPins
        )
        validateBackupData(backup)
        return backup
    }

    /**
     * Validate the entire parsed document before the caller mutates profile, settings,
     * playlists, favorites, or Audio Pins. Limits also protect restore from hostile JSON.
     */
    private fun validateBackupData(backup: BackupData) {
        require(backup.userProfile.displayName.length <= 120) { "Profile display name is too long" }
        require(backup.userProfile.email.isNotBlank() && backup.userProfile.email.length <= 254) { "Invalid profile identifier" }
        require(backup.equalizerGains.size == 10 && backup.equalizerGains.all { it.isFinite() }) { "Invalid equalizer data" }
        require(backup.volume.isFinite() && backup.speed.isFinite() && backup.pitch.isFinite()) { "Invalid playback settings" }
        require(backup.preampDb.isFinite() && backup.softwareNoiseReductionLevel.isFinite()) { "Invalid audio processing settings" }
        require(backup.customMusicFolders.size <= 512 && backup.customMusicFolders.all { it.length <= 4096 }) { "Too many or invalid music folders" }
        require(backup.customPresets.size <= 256) { "Too many equalizer presets" }
        backup.customPresets.forEach { preset ->
            require(preset.name.isNotBlank() && preset.name.length <= 100) { "Invalid equalizer preset name" }
            require(preset.gains.size == 10 && preset.gains.all { it.isFinite() }) { "Invalid equalizer preset gains" }
        }
        require(backup.playlists.size <= 1000) { "Too many playlists" }
        backup.playlists.forEach { playlist ->
            require(playlist.name.isNotBlank() && playlist.name.length <= 120) { "Invalid playlist name" }
            require(playlist.description.length <= 2000 && playlist.smartLimit in 1..10000) { "Invalid playlist metadata" }
            require(playlist.trackUris.size <= 100000 && playlist.trackUris.all { it.isNotBlank() && it.length <= 4096 }) { "Invalid playlist tracks" }
        }
        require(backup.favoriteTrackUris.size <= 100000 && backup.favoriteTrackUris.all { it.isNotBlank() && it.length <= 4096 }) { "Invalid favorites list" }
        require(backup.audioPins.size <= 100000) { "Too many audio pins" }
        backup.audioPins.forEach { pin ->
            require(pin.trackId.isNotBlank() && pin.trackId.length <= 512) { "Invalid audio pin track identifier" }
            require(pin.timestampMs >= 0L && pin.ldockPage >= 1) { "Invalid audio pin position" }
            require(pin.label.length <= 200 && pin.note.length <= 4000) { "Audio pin text is too long" }
            require((pin.ldockDocUri?.length ?: 0) <= 4096 && (pin.ldockDocTitle?.length ?: 0) <= 500) { "Invalid linked document metadata" }
        }
    }
}
