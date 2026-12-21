package com.example.data.prefs

import com.example.domain.audio.EqualizerSpec
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

data class DesktopSettings(
    val customVlcDir: String? = null,
    val customFfmpegPath: String? = null,
    val libraryFolders: List<String> = emptyList(),
    val theme: AppTheme = AppTheme.DEEP_OCEAN,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val equalizerPresetName: String = "Flat",
    val equalizerGains10: List<Float> = EqualizerSpec.flatGains(),
    val preampDb: Float = 0f,
    val bassBoostPercent: Int = 20,
    val clarityMode: Boolean = false,
    val gaplessEnabled: Boolean = true,
    val volume: Float = 0.85f,
    val showInAppKeyboard: Boolean = false
)

class DesktopPreferencesStore(
    private val configDir: File = defaultConfigDir()
) {
    private val settingsFile = File(configDir, "settings.properties")
    private val lock = Any()

    companion object {
        fun defaultConfigDir(): File {
            val os = System.getProperty("os.name").orEmpty().lowercase()
            val base = when {
                os.contains("win") -> System.getenv("APPDATA")?.takeIf { it.isNotBlank() }?.let(::File)
                    ?: File(System.getProperty("user.home"), "AppData/Roaming")
                os.contains("mac") -> File(System.getProperty("user.home"), "Library/Application Support")
                else -> System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() }?.let(::File)
                    ?: File(System.getProperty("user.home"), ".config")
            }
            return File(base, "LAPlayer")
        }
    }

    fun load(): DesktopSettings = synchronized(lock) {
        if (!Files.exists(settingsFile.toPath())) return@synchronized DesktopSettings()
        if (!Files.isRegularFile(settingsFile.toPath())) {
            throw IOException("LAPlayer settings path is not a regular file: $settingsFile")
        }

        val props = Properties()
        try {
            settingsFile.inputStream().use { props.load(it) }
        } catch (error: Exception) {
            throw IOException("Unable to read LAPlayer settings from $settingsFile", error)
        }

        val gains = props.getProperty("eq_gains", "")
            .split(',')
            .mapNotNull { it.trim().toFloatOrNull() }
            .let { if (it.isEmpty()) EqualizerSpec.flatGains() else EqualizerSpec.resampleTo10Bands(it) }

        val folders = props.getProperty("library_folders", "")
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        return@synchronized DesktopSettings(
            customVlcDir = props.getProperty("custom_vlc_dir")?.takeIf { it.isNotBlank() },
            customFfmpegPath = props.getProperty("custom_ffmpeg_path")?.takeIf { it.isNotBlank() },
            libraryFolders = folders,
            theme = AppTheme.fromId(props.getProperty("theme_id", AppTheme.DEEP_OCEAN.id)),
            language = AppLanguage.fromCode(props.getProperty("language_code", AppLanguage.ENGLISH.code)),
            equalizerPresetName = props.getProperty("eq_preset", "Flat").ifBlank { "Flat" },
            equalizerGains10 = gains,
            preampDb = EqualizerSpec.clampPreamp(props.getProperty("preamp_db", "0")?.toFloatOrNull() ?: 0f),
            bassBoostPercent = (props.getProperty("bass_boost", "20")?.toIntOrNull() ?: 20).coerceIn(0, 100),
            clarityMode = props.getProperty("clarity_mode", "false").toBoolean(),
            gaplessEnabled = props.getProperty("gapless_enabled", "true").toBoolean(),
            volume = (props.getProperty("volume", "0.85")?.toFloatOrNull() ?: 0.85f).coerceIn(0f, 1f),
            showInAppKeyboard = props.getProperty("show_in_app_keyboard", "false").toBoolean()
        )
    }

    fun resetToDefaultsPreservingBackup(): DesktopSettings = synchronized(lock) {
        if (Files.exists(settingsFile.toPath())) {
            if (!Files.isRegularFile(settingsFile.toPath())) {
                throw IOException("Cannot back up the existing LAPlayer settings path: $settingsFile")
            }
            val backup = Files.createTempFile(configDir.toPath(), "settings-corrupt-", ".bak")
            try {
                Files.copy(settingsFile.toPath(), backup, StandardCopyOption.REPLACE_EXISTING)
            } catch (error: Exception) {
                runCatching { Files.deleteIfExists(backup) }
                throw IOException("Unable to back up the unreadable LAPlayer settings file", error)
            }
        }
        DesktopSettings().also(::save)
    }

    fun update(transform: (DesktopSettings) -> DesktopSettings): DesktopSettings = synchronized(lock) {
        val updated = transform(load())
        save(updated)
        updated
    }

    fun save(settings: DesktopSettings) = synchronized(lock) {
        val directory = configDir.toPath()
        Files.createDirectories(directory)
        if (!Files.isDirectory(directory)) {
            throw IOException("LAPlayer settings directory is unavailable: $configDir")
        }

        val props = Properties().apply {
            settings.customVlcDir?.takeIf { it.isNotBlank() }?.let { setProperty("custom_vlc_dir", it) }
            settings.customFfmpegPath?.takeIf { it.isNotBlank() }?.let { setProperty("custom_ffmpeg_path", it) }
            setProperty("library_folders", settings.libraryFolders.joinToString("\n"))
            setProperty("theme_id", settings.theme.id)
            setProperty("language_code", settings.language.code)
            setProperty("eq_preset", settings.equalizerPresetName)
            setProperty("eq_gains", EqualizerSpec.resampleTo10Bands(settings.equalizerGains10).joinToString(","))
            setProperty("preamp_db", EqualizerSpec.clampPreamp(settings.preampDb).toString())
            setProperty("bass_boost", settings.bassBoostPercent.coerceIn(0, 100).toString())
            setProperty("clarity_mode", settings.clarityMode.toString())
            setProperty("gapless_enabled", settings.gaplessEnabled.toString())
            setProperty("volume", settings.volume.coerceIn(0f, 1f).toString())
            setProperty("show_in_app_keyboard", settings.showInAppKeyboard.toString())
        }

        var temporaryFile: java.nio.file.Path? = null
        try {
            temporaryFile = Files.createTempFile(directory, "settings-", ".tmp")
            Files.newOutputStream(temporaryFile).use { output ->
                props.store(output, "LAPlayer Desktop Settings")
                output.flush()
            }
            try {
                Files.move(
                    temporaryFile,
                    settingsFile.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING
                )
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    temporaryFile,
                    settingsFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
            }
        } catch (error: Exception) {
            throw IOException("Unable to save LAPlayer settings to $settingsFile", error)
        } finally {
            temporaryFile?.let { runCatching { Files.deleteIfExists(it) } }
        }
    }
}
