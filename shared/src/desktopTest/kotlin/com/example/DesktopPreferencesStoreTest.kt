package com.example

import com.example.data.prefs.DesktopPreferencesStore
import com.example.data.prefs.DesktopSettings
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopPreferencesStoreTest {

    @Test
    fun `stores and restores playback speed and pitch`() {
        val configDir = Files.createTempDirectory("laplayer_desktop_prefs_")
        try {
            val store = DesktopPreferencesStore(configDir.toFile())
            store.save(DesktopSettings(speed = 1.75f, pitchSemitones = -3f))

            val loaded = store.load()

            assertEquals(1.75f, loaded.speed)
            assertEquals(-3f, loaded.pitchSemitones)
        } finally {
            configDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun `clamps persisted playback speed and pitch`() {
        val configDir = Files.createTempDirectory("laplayer_desktop_prefs_")
        try {
            val store = DesktopPreferencesStore(configDir.toFile())
            store.save(DesktopSettings(speed = 9f, pitchSemitones = -20f))

            val loaded = store.load()

            assertEquals(3f, loaded.speed)
            assertEquals(-12f, loaded.pitchSemitones)
        } finally {
            configDir.toFile().deleteRecursively()
        }
    }
}
