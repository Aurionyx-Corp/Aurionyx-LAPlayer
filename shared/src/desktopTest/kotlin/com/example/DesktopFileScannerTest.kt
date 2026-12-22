package com.example

import com.example.data.scanner.DesktopFileScanner
import kotlinx.coroutines.test.runTest
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import java.io.IOException
import kotlin.test.assertTrue

class DesktopFileScannerTest {

    @Test
    fun `scans local folder for flac wav mp3 opus and cover artwork`() = runTest {
        val root = Files.createTempDirectory("laplayer_scan_test_")
        try {
            val albumDir = Files.createDirectories(root.resolve("Aurora Album"))
            val flacFile = Files.createFile(albumDir.resolve("01 - Artist One - Crystal Sound.flac"))
            val mp3File = Files.createFile(albumDir.resolve("Night Drive.mp3"))
            Files.createFile(albumDir.resolve("cover.jpg"))
            Files.createFile(albumDir.resolve("readme.txt"))

            val scanner = DesktopFileScanner()
            val scanned = scanner.scanFolder(root.toString())

            assertEquals(2, scanned.size)
            assertTrue(scanned.any { it.format == "FLAC" && it.artist == "Artist One" && it.title == "Crystal Sound" })
            assertTrue(scanned.any { it.format == "MP3" && it.title == "Night Drive" })
            assertTrue(scanned.all { it.albumArtUri?.endsWith("cover.jpg") == true })

            assertTrue(scanner.verifyTrackExists(flacFile.toUri().toString()))
            assertTrue(scanner.verifyTrackExists(mp3File.toAbsolutePath().toString()))
            assertFalse(scanner.verifyTrackExists(root.resolve("nonexistent.flac").toString()))
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
