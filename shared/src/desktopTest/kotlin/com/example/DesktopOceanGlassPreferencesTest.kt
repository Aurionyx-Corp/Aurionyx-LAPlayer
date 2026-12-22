package com.example

import com.example.data.prefs.DesktopPreferencesStore
import com.example.data.prefs.DesktopSettings
import com.example.domain.model.AppTheme
import java.nio.file.Files
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopOceanGlassPreferencesTest {

    @Test
    fun `fresh desktop settings default to Ocean Glass`() {
        val settings = DesktopSettings()

        assertEquals(AppTheme.DEEP_OCEAN, settings.theme)
        assertEquals("deep_ocean", settings.theme.id)
        assertEquals("Ocean Glass", settings.theme.displayName)
    }

    @Test
    fun `missing legacy theme preference migrates to Ocean Glass without destructive reset`() {
        val configDir = Files.createTempDirectory("laplayer_ocean_glass_missing_theme_")
        try {
            val properties = Properties().apply {
                setProperty("language_code", "uk")
                setProperty("volume", "0.65")
                setProperty("library_folders", "C:/Music")
            }
            Files.newOutputStream(configDir.resolve("settings.properties")).use {
                properties.store(it, "legacy LAPlayer settings")
            }

            val loaded = DesktopPreferencesStore(configDir.toFile()).load()

            assertEquals(AppTheme.DEEP_OCEAN, loaded.theme)
            assertEquals("uk", loaded.language.code)
            assertEquals(0.65f, loaded.volume)
            assertEquals(listOf("C:/Music"), loaded.libraryFolders)
        } finally {
            configDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `unknown theme id falls back to Ocean Glass while explicit saved themes remain intact`() {
        val configDir = Files.createTempDirectory("laplayer_ocean_glass_theme_ids_")
        try {
            val settingsFile = configDir.resolve("settings.properties")
            val invalid = Properties().apply { setProperty("theme_id", "removed_theme_id") }
            Files.newOutputStream(settingsFile).use { invalid.store(it, "invalid theme fixture") }
            assertEquals(AppTheme.DEEP_OCEAN, DesktopPreferencesStore(configDir.toFile()).load().theme)

            val store = DesktopPreferencesStore(configDir.toFile())
            store.save(DesktopSettings(theme = AppTheme.WATER_ON_SAND))
            assertEquals(AppTheme.WATER_ON_SAND, store.load().theme)
        } finally {
            configDir.toFile().deleteRecursively()
        }
    }
}
