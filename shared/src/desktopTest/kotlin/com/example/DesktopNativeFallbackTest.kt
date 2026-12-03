package com.example

import com.example.data.audio.ResilientDesktopAudioEngine
import com.example.data.prefs.DesktopPreferencesStore
import com.example.data.runtime.DesktopNativeLocator
import com.example.data.runtime.DesktopNativeRuntimeManager
import com.example.domain.audio.EngineBackendType
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopNativeFallbackTest {

    @Test
    fun `missing libvlc and ffmpeg never crashes and selects safe fallback backend`() = runTest {
        val tempRoot = Files.createTempDirectory("laplayer_missing_natives_")
        val prefsDir = Files.createTempDirectory("laplayer_prefs_")
        try {
            val prefsStore = DesktopPreferencesStore(prefsDir.toFile())
            val engine = ResilientDesktopAudioEngine(prefsStore)
            val runtimeManager = DesktopNativeRuntimeManager(prefsStore) { probe ->
                engine.switchForVlcProbe(probe)
            }

            val vlcProbe = DesktopNativeLocator.probeVlc(
                customDir = tempRoot.toString(),
                windowsOs = true,
                pathEnv = ""
            )
            assertFalse(vlcProbe.available)

            val ffmpegProbe = DesktopNativeLocator.probeFfmpeg(
                customPathOrDir = tempRoot.toString(),
                windowsOs = true,
                pathEnv = ""
            )
            assertFalse(ffmpegProbe.available)

            val backend = engine.switchForVlcProbe(vlcProbe)
            assertEquals(EngineBackendType.DESKTOP_JAVASOUND_FALLBACK, backend)
            assertEquals(EngineBackendType.DESKTOP_JAVASOUND_FALLBACK, engine.activeBackend)
            runtimeManager.updateActiveBackend(backend)
            assertEquals(EngineBackendType.DESKTOP_JAVASOUND_FALLBACK, runtimeManager.status.value.activeBackend)

            engine.release()
        } finally {
            prefsDir.toFile().deleteRecursively()
            tempRoot.toFile().deleteRecursively()
        }
    }

    @Test
    fun `windows locator detects bundled libvlc dll with plugins and ffmpeg exe`() {
        val resourcesDir = Files.createTempDirectory("laplayer_win_res_")
        try {
            val vlcDir = Files.createDirectories(resourcesDir.resolve("windows/vlc"))
            Files.createFile(vlcDir.resolve("libvlc.dll"))
            Files.createDirectories(vlcDir.resolve("plugins"))

            val ffmpegDir = Files.createDirectories(resourcesDir.resolve("windows/ffmpeg"))
            val ffmpegExe = Files.createFile(ffmpegDir.resolve("ffmpeg.exe"))

            val vlcProbe = DesktopNativeLocator.probeVlc(
                customDir = null,
                extraRoots = listOf(resourcesDir),
                windowsOs = true,
                pathEnv = ""
            )
            assertTrue(vlcProbe.available)
            assertEquals(vlcDir.toAbsolutePath().toString(), vlcProbe.libraryDirectory)
            assertEquals(vlcDir.resolve("plugins").toAbsolutePath().toString(), vlcProbe.pluginsDirectory)

            val ffmpegProbe = DesktopNativeLocator.probeFfmpeg(
                customPathOrDir = null,
                extraRoots = listOf(resourcesDir),
                windowsOs = true,
                pathEnv = ""
            )
            assertTrue(ffmpegProbe.available)
            assertEquals(ffmpegExe.toAbsolutePath().toString(), ffmpegProbe.executablePath)
        } finally {
            resourcesDir.toFile().deleteRecursively()
        }
    }
}
