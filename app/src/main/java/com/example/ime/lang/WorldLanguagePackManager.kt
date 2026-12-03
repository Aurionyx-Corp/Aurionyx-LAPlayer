package com.example.ime.lang

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

object WorldLanguagePackManager {
    private const val PACK_DIR = "ime_language_packs"

    private val _packStatuses = MutableStateFlow<Map<String, LanguagePackStatus>>(
        WorldLanguageCatalog.allLanguages.associate { spec ->
            spec.id to if (spec.isBundledTop25) {
                LanguagePackStatus.BundledReady
            } else {
                LanguagePackStatus.NotDownloaded
            }
        }
    )
    val packStatuses: StateFlow<Map<String, LanguagePackStatus>> = _packStatuses.asStateFlow()

    private val downloadedWordsCache = HashMap<String, List<WeightedWord>>()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }

    fun refreshCachedPackStates(context: Context) {
        val dir = File(context.filesDir, PACK_DIR)
        _packStatuses.update { current ->
            current.toMutableMap().apply {
                WorldLanguageCatalog.allLanguages.forEach { spec ->
                    if (!spec.isBundledTop25) {
                        val file = File(dir, "${spec.id}.json")
                        this[spec.id] = if (file.exists() && file.length() > 16L) {
                            LanguagePackStatus.Downloaded
                        } else {
                            LanguagePackStatus.NotDownloaded
                        }
                    }
                }
            }
        }
    }

    suspend fun downloadLanguagePack(
        context: Context,
        languageId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val spec = WorldLanguageCatalog.byId[languageId]
            ?: return@withContext Result.failure(IllegalArgumentException("Unknown language: $languageId"))
        if (spec.isBundledTop25) {
            return@withContext Result.success(Unit)
        }

        _packStatuses.update { it + (languageId to LanguagePackStatus.Downloading(15)) }
        val dir = File(context.filesDir, PACK_DIR).apply { mkdirs() }
        val targetFile = File(dir, "${spec.id}.json")

        val remoteWords = tryDownloadCompactLexicon(spec)
        _packStatuses.update { it + (languageId to LanguagePackStatus.Downloading(75)) }

        val mergedWords = (remoteWords + spec.coreWords)
            .distinctBy { it.word }
            .sortedByDescending { it.weight }

        val jsonObj = JSONObject().apply {
            put("id", spec.id)
            put("version", 1)
            put("words", JSONArray().apply {
                mergedWords.forEach { entry ->
                    put(JSONObject().apply {
                        put("w", entry.word)
                        put("f", entry.weight)
                    })
                }
            })
        }
        targetFile.writeText(jsonObj.toString(), Charsets.UTF_8)
        downloadedWordsCache[languageId] = mergedWords
        _packStatuses.update { it + (languageId to LanguagePackStatus.Downloaded) }
        Result.success(Unit)
    }

    suspend fun removeDownloadedPack(context: Context, languageId: String) = withContext(Dispatchers.IO) {
        val spec = WorldLanguageCatalog.byId[languageId] ?: return@withContext
        if (spec.isBundledTop25) return@withContext
        File(File(context.filesDir, PACK_DIR), "${spec.id}.json").delete()
        downloadedWordsCache.remove(languageId)
        _packStatuses.update { it + (languageId to LanguagePackStatus.NotDownloaded) }
    }

    fun getWordsForLanguage(context: Context?, languageId: String): List<WeightedWord> {
        val spec = WorldLanguageCatalog.get(languageId)
        if (spec.isBundledTop25) return spec.coreWords

        downloadedWordsCache[languageId]?.let { return it }
        if (context != null) {
            val file = File(File(context.filesDir, PACK_DIR), "${spec.id}.json")
            if (file.exists()) {
                runCatching {
                    val obj = JSONObject(file.readText(Charsets.UTF_8))
                    val arr = obj.optJSONArray("words") ?: JSONArray()
                    val parsed = buildList(arr.length()) {
                        for (i in 0 until arr.length()) {
                            val item = arr.optJSONObject(i) ?: continue
                            val word = item.optString("w")
                            val freq = item.optInt("f", 500)
                            if (word.isNotBlank()) add(WeightedWord(word, freq))
                        }
                    }
                    if (parsed.isNotEmpty()) {
                        downloadedWordsCache[languageId] = parsed
                        return parsed
                    }
                }
            }
        }
        return spec.coreWords
    }

    private fun tryDownloadCompactLexicon(spec: KeyboardLanguageSpec): List<WeightedWord> {
        return runCatching {
            val url = "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/${spec.id.substringBefore('_')}/${spec.id.substringBefore('_')}_50k.txt"
            val req = Request.Builder().url(url).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val body = resp.body?.charStream()?.buffered() ?: return emptyList()
                val results = ArrayList<WeightedWord>(400)
                var lineCount = 0
                while (lineCount < 400) {
                    val line = body.readLine() ?: break
                    val parts = line.trim().split(' ')
                    if (parts.size >= 2) {
                        val word = parts[0].trim()
                        val freq = (parts[1].toLongOrNull() ?: 100L).coerceAtMost(999L).toInt()
                        if (word.length in 2..18) {
                            results.add(WeightedWord(word, freq))
                            lineCount++
                        }
                    }
                }
                results
            }
        }.getOrDefault(emptyList())
    }
}
