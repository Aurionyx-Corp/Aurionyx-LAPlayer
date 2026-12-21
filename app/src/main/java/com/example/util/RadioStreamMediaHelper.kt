@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.example.util

import android.net.Uri
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.example.domain.model.RadioStation
import com.example.domain.model.Track
import com.example.presentation.localization.AppStrings

/**
 * Configures and prepares live Internet Radio streams on ExoPlayer using
 * ProgressiveMediaSource or HlsMediaSource with cleartext HTTP support,
 * cross-protocol redirects, and LiveConfiguration (no duration, continuous live buffering).
 *
 * Keeps LiquidAudioEngine and its DSP chain untouched.
 */
@androidx.media3.common.util.UnstableApi
object RadioStreamMediaHelper {

    private const val TAG = "RadioStreamMediaHelper"

    private val httpDataSourceFactory: DefaultHttpDataSource.Factory by lazy {
        DefaultHttpDataSource.Factory()
            .setUserAgent("LAPlayer/3.0 (Android; ExoPlayer)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setDefaultRequestProperties(
                mapOf(
                    "Icy-MetaData" to "1",
                    "Connection" to "keep-alive"
                )
            )
    }

    fun normalizeStreamUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            else -> "http://$trimmed"
        }
    }

    fun isHlsStream(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains(".m3u8") || lower.contains("format=hls") || lower.contains("/hls/")
    }

    @OptIn(UnstableApi::class)
    fun buildLiveMediaSource(track: Track): MediaSource {
        val normalizedUrl = normalizeStreamUrl(track.uri)
        val uri = Uri.parse(normalizedUrl)

        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .build()

        val liveConfig = MediaItem.LiveConfiguration.Builder()
            .setTargetOffsetMs(3_000L)
            .setMinPlaybackSpeed(1.0f)
            .setMaxPlaybackSpeed(1.0f)
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setMediaMetadata(metadata)
            .setLiveConfiguration(liveConfig)
            .build()

        return if (isHlsStream(normalizedUrl)) {
            HlsMediaSource.Factory(httpDataSourceFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItem)
        } else {
            // Standard audio streams (MP3 / AAC / OGG / FLAC / Icecast / Shoutcast)
            // Use ProgressiveMediaSource (never deprecated ExtractorMediaSource)
            ProgressiveMediaSource.Factory(httpDataSourceFactory)
                .createMediaSource(mediaItem)
        }
    }

    @OptIn(UnstableApi::class)
    fun playRadioStream(exoPlayer: ExoPlayer, track: Track) {
        val mediaSource = buildLiveMediaSource(track)
        Log.d(TAG, "Starting live radio stream via ${mediaSource.javaClass.simpleName}: ${track.uri}")
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        exoPlayer.play()
    }

    @OptIn(UnstableApi::class)
    fun prepareRadioStreamPaused(exoPlayer: ExoPlayer, track: Track) {
        val mediaSource = buildLiveMediaSource(track)
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = false
    }

    fun buildDefaultStations(strings: AppStrings): List<RadioStation> = listOf(
        RadioStation(
            id = 1001L,
            name = "Groove Salad (Lofi & Chill)",
            streamUrl = "https://ice1.somafm.com/groovesalad-128-mp3",
            genre = strings.radioLofiGenre,
            country = "Global",
            bitrate = "128 kbps",
            isFavorite = true
        ),
        RadioStation(
            id = 1002L,
            name = "Drone Zone (Deep Ambient)",
            streamUrl = "https://ice1.somafm.com/dronezone-128-mp3",
            genre = strings.radioAmbientGenre,
            country = "Global",
            bitrate = "128 kbps",
            isFavorite = false
        ),
        RadioStation(
            id = 1003L,
            name = "Fluid (Liquid DnB & Beats)",
            streamUrl = "https://ice1.somafm.com/fluid-128-mp3",
            genre = strings.radioDnbGenre,
            country = "Global",
            bitrate = "128 kbps",
            isFavorite = false
        ),
        RadioStation(
            id = 1004L,
            name = "Sonic Universe (Nu-Jazz)",
            streamUrl = "https://ice1.somafm.com/sonicuniverse-128-mp3",
            genre = strings.radioJazzGenre,
            country = "Global",
            bitrate = "128 kbps",
            isFavorite = false
        ),
        RadioStation(
            id = 1005L,
            name = "Lush (Vocal & Dreamy)",
            streamUrl = "https://ice1.somafm.com/lush-128-mp3",
            genre = strings.radioClassicalGenre,
            country = "Global",
            bitrate = "128 kbps",
            isFavorite = false
        ),
        RadioStation(
            id = 1006L,
            name = "Zeno Lofi Radio",
            streamUrl = "https://stream.zeno.fm/0r0xa792kwzuv",
            genre = strings.radioLofiGenre,
            country = "Global",
            bitrate = "192 kbps",
            isFavorite = false
        )
    )
}
