package com.example

import com.example.presentation.localization.stringsEn
import com.example.util.RadioStreamMediaHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RadioStreamMediaHelperTest {

    @Test
    fun normalizeStreamUrl_preservesSchemesAndAddsHttpWhenMissing() {
        assertEquals("", RadioStreamMediaHelper.normalizeStreamUrl("   "))
        assertEquals(
            "http://stream.example.com:8000/live",
            RadioStreamMediaHelper.normalizeStreamUrl("  stream.example.com:8000/live  ")
        )
        assertEquals(
            "https://ice1.somafm.com/groovesalad-128-mp3",
            RadioStreamMediaHelper.normalizeStreamUrl("https://ice1.somafm.com/groovesalad-128-mp3")
        )
        assertEquals(
            "http://ice1.somafm.com/dronezone-128-mp3",
            RadioStreamMediaHelper.normalizeStreamUrl("http://ice1.somafm.com/dronezone-128-mp3")
        )
    }

    @Test
    fun isHlsStream_detectsHlsUrlsAndProgressiveUrls() {
        assertTrue(RadioStreamMediaHelper.isHlsStream("https://radio.example.com/live/playlist.m3u8"))
        assertTrue(RadioStreamMediaHelper.isHlsStream("http://radio.example.com/stream?format=hls"))
        assertTrue(RadioStreamMediaHelper.isHlsStream("https://radio.example.com/hls/channel1"))
        assertFalse(RadioStreamMediaHelper.isHlsStream("https://ice1.somafm.com/groovesalad-128-mp3"))
        assertFalse(RadioStreamMediaHelper.isHlsStream("http://stream.zeno.fm/0r0xa792kwzuv"))
    }

    @Test
    fun buildDefaultStations_containsOnlyValidWhitespaceFreeUrls() {
        val stations = RadioStreamMediaHelper.buildDefaultStations(stringsEn)
        assertTrue(stations.isNotEmpty())
        stations.forEach { station ->
            assertTrue(station.name.isNotBlank())
            assertFalse(station.streamUrl.contains(" "))
            assertTrue(
                station.streamUrl.startsWith("http://") ||
                    station.streamUrl.startsWith("https://")
            )
        }
    }
}
