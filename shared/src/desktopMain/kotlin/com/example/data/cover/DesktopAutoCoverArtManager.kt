package com.example.data.cover

import com.example.domain.model.Track
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO

/**
 * Desktop counterpart to the Android automatic cover resolver.
 * Existing folder artwork always wins; online artwork is fetched only when none exists.
 */
class DesktopAutoCoverArtManager {
    private val client = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonAdapter = Moshi.Builder().build().adapter(Map::class.java)
    private val cacheDir = File(
        System.getProperty("user.home"),
        ".aurionyx/LAPlayer/covers"
    ).apply { mkdirs() }

    suspend fun searchAndDownloadCover(track: Track): String? = withContext(Dispatchers.IO) {
        if (!track.albumArtUri.isNullOrBlank()) return@withContext track.albumArtUri

        val artist = cleanSearchTerm(track.artist)
        val title = cleanSearchTerm(track.title, preserveVersionMarkers = true)
        if (isGenericArtist(artist) || isGenericTitle(title)) return@withContext null

        val cacheKey = sha256("$artist|$title")
        val targetFile = File(cacheDir, "$cacheKey.jpg")
        val noResultFile = File(cacheDir, "$cacheKey.none")
        if (targetFile.isFile && targetFile.length() > 0L) {
            return@withContext targetFile.toURI().toString()
        }
        if (noResultFile.exists()) return@withContext null

        try {
            val artworkUrl = searchItunes(artist, title)
            if (artworkUrl.isNullOrBlank()) {
                runCatching { noResultFile.createNewFile() }
                return@withContext null
            }

            val highResolutionUrl = artworkUrl
                .replace("100x100bb.jpg", "600x600bb.jpg")
                .replace("100x100bb.png", "600x600bb.png")
                .replace("60x60bb.jpg", "600x600bb.jpg")

            val imageRequest = Request.Builder()
                .url(highResolutionUrl)
                .header("User-Agent", "LAPlayer/5-NEXT")
                .build()

            client.newCall(imageRequest).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val bytes = response.body?.bytes() ?: return@withContext null
                val image = ImageIO.read(ByteArrayInputStream(bytes)) ?: return@withContext null
                if (!ImageIO.write(image, "jpg", targetFile)) return@withContext null
            }

            targetFile.toURI().toString()
        } catch (_: Exception) {
            // Network errors are not negatively cached; a later scan can retry.
            null
        }
    }

    private fun searchItunes(artist: String, title: String): String? {
        val query = URLEncoder.encode("$artist $title", "UTF-8")
        val request = Request.Builder()
            .url("https://itunes.apple.com/search?term=$query&media=music&entity=song&limit=10")
            .header("User-Agent", "LAPlayer/5-NEXT")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val payload = response.body?.string()?.let(jsonAdapter::fromJson) ?: return null
            val results = payload["results"] as? List<*> ?: return null

            var bestUrl: String? = null
            var bestScore = 0f
            for (raw in results) {
                val item = raw as? Map<*, *> ?: continue
                val resultArtist = item["artistName"] as? String ?: continue
                val resultTitle = item["trackName"] as? String ?: continue
                val artistScore = similarity(artist, resultArtist)
                val titleScore = similarity(title, resultTitle)
                val score = (artistScore + titleScore) / 2f
                if (artistScore >= 0.88f && titleScore >= 0.88f && score >= 0.90f && score > bestScore) {
                    val artwork = item["artworkUrl100"] as? String
                    if (!artwork.isNullOrBlank()) {
                        bestUrl = artwork
                        bestScore = score
                    }
                }
            }
            return bestUrl
        }
    }

    private fun cleanSearchTerm(value: String?, preserveVersionMarkers: Boolean = false): String {
        if (value == null) return ""
        val marker = Regex(
            "(?i)\\b(remix|live|acoustic|instrumental|radio edit|extended|sped up|slowed|version|mix|edit)\\b"
        )
        return value
            .replace(Regex("\\[(.*?)]")) { match ->
                if (preserveVersionMarkers && marker.containsMatchIn(match.value)) " " + match.groupValues[1] + " " else ""
            }
            .replace(Regex("\\((.*?)\\)")) { match ->
                if (preserveVersionMarkers && marker.containsMatchIn(match.value)) " " + match.groupValues[1] + " " else ""
            }
            .replace(Regex("(?i)\\s+(feat\\.?|ft\\.?)\\s+.*$"), "")
            .replace(Regex("[\\s_-]+"), " ")
            .trim()
    }

    private fun isGenericArtist(value: String): Boolean =
        value.isBlank() || value.equals("unknown", true) ||
            value.equals("unknown artist", true) || value.equals("local library", true) ||
            value.equals("various artists", true) || value.equals("soundtrack", true) ||
            value.equals("ost", true)

    private fun isGenericTitle(value: String): Boolean =
        value.isBlank() || value.equals("untitled", true) ||
            value.matches(Regex("(?i)(track|audio)[ _-]?\\d+"))

    private fun similarity(first: String, second: String): Float {
        val a = normalize(first)
        val b = normalize(second)
        if (a == b) return 1f
        if (a.isEmpty() || b.isEmpty()) return 0f
        if (a.contains(b) || b.contains(a)) {
            return (minOf(a.length, b.length).toFloat() / maxOf(a.length, b.length)).coerceAtLeast(0.85f)
        }
        val previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var diagonal = previous[0]
            previous[0] = i
            for (j in 1..b.length) {
                val old = previous[j]
                previous[j] = if (a[i - 1] == b[j - 1]) diagonal
                else minOf(diagonal, previous[j - 1], previous[j]) + 1
                diagonal = old
            }
        }
        return (1f - previous[b.length].toFloat() / maxOf(a.length, b.length)).coerceIn(0f, 1f)
    }

    private fun normalize(value: String): String =
        value.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
