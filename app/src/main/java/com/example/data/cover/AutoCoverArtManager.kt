package com.example.data.cover

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.example.data.local.dao.TrackDao
import com.example.domain.model.Track
import com.example.util.EmbeddedArtworkHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class AutoCoverArtManager(
    private val context: Context,
    private val trackDao: TrackDao
) {
    companion object {
        private val sharedClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .build()
        }
    }

    private val client: OkHttpClient
        get() = sharedClient

    private val downloadedCoversDir = File(context.filesDir, "downloaded_covers").apply {
        if (!exists()) mkdirs()
    }

    private val embeddedCoversDir = File(context.filesDir, "embedded_covers").apply {
        if (!exists()) mkdirs()
    }

    // In-memory cache of resolved art URIs
    private val memoryCache = ConcurrentHashMap<String, String>()

    suspend fun searchAndDownloadCover(track: Track): String? = withContext(Dispatchers.IO) {
        try {
            // Priority 4: Clear broken/mismatched cover cache on first launch after update
            ensureCacheClearedOnce()

            // 1. If user has manually set a custom cover, never overwrite
            if (track.albumArtUri?.contains("custom_") == true || track.albumArtUri?.contains("custom_covers") == true) {
                return@withContext track.albumArtUri
            }

            // If track already has local art that actually exists on disk, keep it
            val existingArtUri = track.albumArtUri
            if (!existingArtUri.isNullOrEmpty()) {
                val path = existingArtUri.removePrefix("file://")
                val f = File(path)
                if (f.exists() && f.length() > 0) {
                    return@withContext existingArtUri
                }
            }

            val cleanArtist = cleanSearchTerm(track.artist)
            val cleanTitle = cleanSearchTerm(track.title, preserveVersionMarkers = true)
            val cacheKey = "${track.id}|${cleanArtist}|${cleanTitle}"
            memoryCache[cacheKey]?.let { return@withContext it }

            // 2. Check local folder first (cover.jpg, folder.jpg, front.jpg, album.jpg, etc.)
            val localFolderCover = checkLocalFolderCover(track)
            if (localFolderCover != null) {
                trackDao.updateTrackArtwork(track.id, localFolderCover)
                memoryCache[cacheKey] = localFolderCover
                return@withContext localFolderCover
            }

            // 3. Check embedded ID3 tags
            val embeddedCover = checkEmbeddedId3Picture(track)
            if (embeddedCover != null) {
                trackDao.updateTrackArtwork(track.id, embeddedCover)
                memoryCache[cacheKey] = embeddedCover
                return@withContext embeddedCover
            }

            // 4. Online Search (iTunes) strictly if Artist and Title match accurately (90%+)
            // Do not assign covers to "Unknown Artist" or generic titles
            if (isGenericArtist(cleanArtist) || isGenericTitle(cleanTitle)) {
                return@withContext null
            }

            val safeFileKey = "${cleanArtist}_${cleanTitle}"
                .replace("[^a-zA-Z0-9_-]".toRegex(), "_")
                .take(60)

            val targetFile = File(downloadedCoversDir, "cover_$safeFileKey.jpg")
            if (targetFile.exists() && targetFile.length() > 0) {
                val localUri = "file://${targetFile.absolutePath}"
                trackDao.updateTrackArtwork(track.id, localUri)
                memoryCache[cacheKey] = localUri
                return@withContext localUri
            }

            // Search online only with 90%+ similarity match
            val artworkUrl = searchItunesAccurate(cleanArtist, cleanTitle) ?: return@withContext null

            // High-resolution cover art (500x500)
            val highResUrl = artworkUrl
                .replace("100x100bb.jpg", "500x500bb.jpg")
                .replace("100x100bb.png", "500x500bb.png")
                .replace("60x60bb.jpg", "500x500bb.jpg")

            val request = Request.Builder()
                .url(highResUrl)
                .header("User-Agent", "LAPlayer/5-NEXT")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bytes = response.body?.bytes() ?: return@withContext null
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
                val scaled = if (bitmap.width != 500 || bitmap.height != 500) {
                    Bitmap.createScaledBitmap(bitmap, 500, 500, true)
                } else {
                    bitmap
                }

                FileOutputStream(targetFile).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }

                val localUri = "file://${targetFile.absolutePath}"
                trackDao.updateTrackArtwork(track.id, localUri)
                memoryCache[cacheKey] = localUri
                Log.d("AutoCoverArtManager", "Accurate 90%+ cover downloaded: ${track.title} -> $localUri")
                return@withContext localUri
            }
        } catch (e: Exception) {
            Log.w("AutoCoverArtManager", "Failed to resolve cover for ${track.title}: ${e.message}")
            null
        }
    }

    /**
     * Checks track's containing folder for cover.jpg, folder.jpg, front.jpg, album.jpg, etc.
     */
    private fun checkLocalFolderCover(track: Track): String? {
        try {
            val fileCandidate = when {
                track.uri.startsWith("file://") -> File(track.uri.removePrefix("file://"))
                track.uri.startsWith("/") -> File(track.uri)
                else -> null
            }

            val parentDir = fileCandidate?.parentFile ?: return null
            if (!parentDir.exists() || !parentDir.isDirectory) return null

            val standardCoverNames = listOf(
                "cover.jpg", "cover.jpeg", "cover.png",
                "folder.jpg", "folder.jpeg", "folder.png",
                "front.jpg", "front.jpeg", "front.png",
                "album.jpg", "album.jpeg", "album.png",
                "artwork.jpg", "artwork.png"
            )

            val dirFiles = parentDir.listFiles() ?: return null
            for (f in dirFiles) {
                if (f.isFile && f.length() > 0) {
                    val nameLower = f.name.lowercase()
                    if (standardCoverNames.contains(nameLower)) {
                        return "file://${f.absolutePath}"
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("AutoCoverArtManager", "Local folder cover check error: ${e.message}")
        }
        return null
    }

    /**
     * Checks embedded ID3 tag picture using MediaMetadataRetriever.
     */
    private fun checkEmbeddedId3Picture(track: Track): String? {
        val safeKey = track.id.replace("[^a-zA-Z0-9_-]".toRegex(), "_").take(50)
        val targetFile = File(embeddedCoversDir, "embedded_$safeKey.jpg")
        if (targetFile.exists() && targetFile.length() > 0) {
            return "file://${targetFile.absolutePath}"
        }
        val noArtFile = File(embeddedCoversDir, "no_art_$safeKey")
        if (noArtFile.exists()) {
            return null
        }

        // Avoid invoking MediaMetadataRetriever if audio file has no embedded picture tags
        if (!EmbeddedArtworkHelper.hasEmbeddedArtwork(context, track.uri)) {
            try { noArtFile.createNewFile() } catch (_: Exception) {}
            return null
        }

        val mmr = MediaMetadataRetriever()
        try {
            if (track.uri.startsWith("content://")) {
                mmr.setDataSource(context, Uri.parse(track.uri))
            } else {
                val path = track.uri.removePrefix("file://")
                val f = File(path)
                if (f.exists()) {
                    mmr.setDataSource(f.absolutePath)
                } else {
                    return null
                }
            }

            val picture = mmr.embeddedPicture
            if (picture != null && picture.isNotEmpty()) {
                FileOutputStream(targetFile).use { it.write(picture) }
                return "file://${targetFile.absolutePath}"
            } else {
                try { noArtFile.createNewFile() } catch (_: Exception) {}
            }
        } catch (_: Exception) {
            try { noArtFile.createNewFile() } catch (_: Exception) {}
        } finally {
            try { mmr.release() } catch (_: Exception) {}
        }
        return null
    }

    /**
     * Searches iTunes Search API and verifies that artist and title match at least 90%.
     */
    private fun searchItunesAccurate(artist: String, title: String): String? {
        try {
            val query = "$artist $title".trim()
            val encoded = URLEncoder.encode(query, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=10"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "LAPlayer/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bodyStr = response.body?.string() ?: return null
                val json = JSONObject(bodyStr)
                val results = json.optJSONArray("results") ?: return null

                var bestArtwork: String? = null
                var bestScore = 0f
                for (i in 0 until results.length()) {
                    val item = results.getJSONObject(i)
                    val resultArtist = item.optString("artistName", "")
                    val resultTitle = item.optString("trackName", "")

                    val simArtist = calculateSimilarity(artist, resultArtist)
                    val simTitle = calculateSimilarity(title, resultTitle)
                    val score = (simArtist + simTitle) / 2.0f

                    // Require a strong match for BOTH artist and title. This avoids
                    // assigning the wrong album/edition to tracks with similar names.
                    if (simArtist >= 0.88f && simTitle >= 0.88f && score >= 0.90f && score > bestScore) {
                        val artwork = item.optString("artworkUrl100", "")
                        if (artwork.isNotBlank()) {
                            bestArtwork = artwork
                            bestScore = score
                        }
                    }
                }
                return bestArtwork
            }
        } catch (e: Exception) {
            Log.w("AutoCoverArtManager", "iTunes accurate search error: ${e.message}")
        }
        return null
    }

    private fun calculateSimilarity(s1: String, s2: String): Float {
        val a = s1.trim().lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")
        val b = s2.trim().lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")
        if (a == b) return 1.0f
        if (a.isEmpty() || b.isEmpty()) return 0.0f
        if (a.contains(b) || b.contains(a)) {
            val minLen = minOf(a.length, b.length).toFloat()
            val maxLen = maxOf(a.length, b.length).toFloat()
            return (minLen / maxLen).coerceAtLeast(0.85f)
        }
        val dist = levenshteinDistance(a, b)
        val maxLen = maxOf(a.length, b.length)
        return (1.0f - (dist.toFloat() / maxLen.toFloat())).coerceIn(0f, 1f)
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val dp = IntArray(s2.length + 1) { it }
        for (i in 1..s1.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..s2.length) {
                val temp = dp[j]
                dp[j] = if (s1[i - 1] == s2[j - 1]) prev else minOf(prev, dp[j - 1], dp[j]) + 1
                prev = temp
            }
        }
        return dp[s2.length]
    }

    private fun isGenericArtist(artist: String): Boolean {
        val low = artist.trim().lowercase()
        return low.isBlank() || low == "unknown" || low == "unknown artist" ||
                low == "<unknown>" || low == "неизвестный исполнитель" ||
                low == "various artists" || low == "va" || low == "soundtrack" || low == "ost"
    }

    private fun isGenericTitle(title: String): Boolean {
        val low = title.trim().lowercase()
        return low.isBlank() || low.startsWith("track ") || low.startsWith("audio ") ||
                low.startsWith("sound ") || low.startsWith("voice ") || low == "untitled" ||
                low.matches(Regex("track[ _-]?\\d+")) || low.matches(Regex("audio[ _-]?\\d+"))
    }

    private fun cleanSearchTerm(term: String?, preserveVersionMarkers: Boolean = false): String {
        if (term == null) return ""
        val versionMarker = Regex(
            "(?i)\\b(remix|live|acoustic|instrumental|radio edit|extended|sped up|slowed|version|mix|edit)\\b"
        )
        return term
            .replace(Regex("\\[(.*?)]")) { match ->
                if (preserveVersionMarkers && versionMarker.containsMatchIn(match.value)) " ${match.groupValues[1]} " else ""
            }
            .replace(Regex("\\((.*?)\\)")) { match ->
                if (preserveVersionMarkers && versionMarker.containsMatchIn(match.value)) " ${match.groupValues[1]} " else ""
            }
            .replace(Regex("(?i)\\s+(feat\\.?|ft\\.?)\\s+.*$"), "")
            .replace(Regex("[\\s_-]+"), " ")
            .trim()
    }

    private suspend fun ensureCacheClearedOnce() {
        val prefs = context.getSharedPreferences("cover_cache_prefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("cleared_v6", false)) {
            try {
                downloadedCoversDir.listFiles()?.forEach { file ->
                    if (file.isFile && !file.delete()) {
                        throw IllegalStateException("Could not delete cached cover: ${file.name}")
                    }
                }
                trackDao.clearDownloadedCoversArtwork()
                prefs.edit().putBoolean("cleared_v6", true).apply()
                Log.d("AutoCoverArtManager", "Old mismatched cover cache cleared successfully.")
            } catch (e: Exception) {
                // Keep the migration pending so the next lookup can retry it.
                Log.w("AutoCoverArtManager", "Error clearing old cover cache; will retry: ${e.message}")
            }
        }
    }
}
