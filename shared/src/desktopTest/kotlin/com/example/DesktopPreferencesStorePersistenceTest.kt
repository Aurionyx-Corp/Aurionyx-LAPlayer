package com.example

import com.example.data.prefs.DesktopPreferencesStore
import com.example.data.prefs.DesktopSettings
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopPreferencesStorePersistenceTest {

    @Test
    fun `settings update is readable after successful atomic save`() {
        val configDir = Files.createTempDirectory("laplayer_settings_atomic_success_")
        try {
            val store = DesktopPreferencesStore(configDir.toFile())
            val updated = store.update { it.copy(volume = 0.42f, libraryFolders = listOf("C:/Music")) }

            assertEquals(0.42f, updated.volume)
            assertEquals(0.42f, store.load().volume)
            assertEquals(listOf("C:/Music"), store.load().libraryFolders)
            assertTrue(Files.exists(configDir.resolve("settings.properties")))
            assertEquals(0, Files.list(configDir).use { stream ->
                stream.filter { it.fileName.toString().endsWith(".tmp") }.count()
            })
        } finally {
            configDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `malformed properties file fails explicitly instead of loading defaults`() {
        val configDir = Files.createTempDirectory("laplayer_settings_corrupt_")
        try {
            Files.writeString(configDir.resolve("settings.properties"), "invalid=\\uZZZZ")
            assertFailsWith<IOException> {
                DesktopPreferencesStore(configDir.toFile()).load()
            }
        } finally {
            configDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `failed save does not overwrite a non-directory config location`() {
        val parent = Files.createTempDirectory("laplayer_settings_blocked_parent_")
        val configPath = parent.resolve("not-a-directory")
        val sentinel = "keep-existing-data".toByteArray()
        try {
            Files.write(configPath, sentinel)
            val error = assertFailsWith<IOException> {
                DesktopPreferencesStore(configPath.toFile()).update { it.copy(volume = 0.1f) }
            }

            assertTrue(error.message.orEmpty().contains("settings", ignoreCase = true))
            assertTrue(Files.readAllBytes(configPath).contentEquals(sentinel))
        } finally {
            parent.toFile().deleteRecursively()
        }
    }

    @Test
    fun `failed replacement leaves existing settings target untouched`() {
        val configDir = Files.createTempDirectory("laplayer_settings_replace_failure_")
        val settingsTarget = Files.createDirectory(configDir.resolve("settings.properties"))
        val sentinel = settingsTarget.resolve("preserve.txt")
        try {
            Files.writeString(sentinel, "preserve")
            assertFailsWith<IOException> {
                DesktopPreferencesStore(configDir.toFile()).save(DesktopSettings(volume = 0.15f))
            }

            assertEquals("preserve", Files.readString(sentinel))
            assertFalse(Files.exists(configDir.resolve("settings-")))
            assertEquals(1L, Files.list(configDir).use { stream ->
                stream.filter { it.fileName.toString().endsWith(".tmp") }.count()
            })
        } finally {
            configDir.toFile().deleteRecursively()
        }
    }
}
