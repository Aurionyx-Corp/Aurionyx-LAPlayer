package com.example.ime.engine

import android.content.Context
import androidx.compose.ui.geometry.Offset
import com.example.ime.lang.WorldLanguagePackManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class AndroidPersonalDictionaryStorage(context: Context) : PersonalDictionaryStorage {
    private val file = File(context.filesDir, "ime_personal_dict.json")

    override fun load(): PersonalDictSnapshot? {
        if (!file.exists()) return null
        val obj = JSONObject(file.readText(Charsets.UTF_8))
        val words = HashMap<String, Int>()
        val wordsObj = obj.optJSONObject("words") ?: JSONObject()
        wordsObj.keys().forEach { k ->
            words[k] = wordsObj.optInt(k, 1).coerceAtLeast(1)
        }
        val bigrams = HashMap<String, List<String>>()
        val biObj = obj.optJSONObject("bigrams") ?: JSONObject()
        biObj.keys().forEach { prev ->
            val arr = biObj.optJSONArray(prev) ?: return@forEach
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val next = arr.optString(i)
                    if (next.isNotBlank()) add(next)
                }
            }
            if (list.isNotEmpty()) bigrams[prev] = list
        }
        val trigrams = HashMap<String, List<String>>()
        val triObj = obj.optJSONObject("trigrams") ?: JSONObject()
        triObj.keys().forEach { pairKey ->
            val arr = triObj.optJSONArray(pairKey) ?: return@forEach
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val next = arr.optString(i)
                    if (next.isNotBlank()) add(next)
                }
            }
            if (list.isNotEmpty()) trigrams[pairKey] = list
        }
        return PersonalDictSnapshot(words = words, bigrams = bigrams, trigrams = trigrams)
    }

    override fun save(snapshot: PersonalDictSnapshot) {
        val obj = JSONObject()
        val wordsObj = JSONObject()
        snapshot.words.forEach { (k, v) -> wordsObj.put(k, v) }
        val biObj = JSONObject()
        snapshot.bigrams.forEach { (k, v) -> biObj.put(k, JSONArray(v)) }
        val triObj = JSONObject()
        snapshot.trigrams.forEach { (k, v) -> triObj.put(k, JSONArray(v)) }
        obj.put("words", wordsObj)
        obj.put("bigrams", biObj)
        obj.put("trigrams", triObj)
        file.writeText(obj.toString(), Charsets.UTF_8)
    }
}

fun PersonalDictionaryStore(context: Context?): PersonalDictionaryStore =
    PersonalDictionaryStore(storage = context?.let { AndroidPersonalDictionaryStorage(it) })

suspend fun PredictiveAndSwipeEngine.predict(
    context: Context?,
    composingWord: String,
    previousWord: String?,
    primaryLanguageId: String,
    activeLanguageIds: List<String>,
    personalDict: PersonalDictionaryStore,
    autocorrectEnabled: Boolean,
    isPrivateLearningDisabled: Boolean,
    twoWordsBack: String? = null,
    heightScale: Float = 1.0f,
    oneHandedSide: OneHandedSide = OneHandedSide.OFF
): PredictionResult = predict(
    composingWord = composingWord,
    previousWord = previousWord,
    primaryLanguageId = primaryLanguageId,
    activeLanguageIds = activeLanguageIds,
    personalDict = personalDict,
    autocorrectEnabled = autocorrectEnabled,
    isPrivateLearningDisabled = isPrivateLearningDisabled,
    twoWordsBack = twoWordsBack,
    heightScale = heightScale,
    oneHandedSide = oneHandedSide,
    wordProvider = { langId -> WorldLanguagePackManager.getWordsForLanguage(context, langId) }
)

suspend fun PredictiveAndSwipeEngine.recognizeSwipePath(
    context: Context?,
    pathPoints: List<Offset>,
    keyCenters: Map<String, Offset>,
    primaryLanguageId: String,
    activeLanguageIds: List<String>,
    personalDict: PersonalDictionaryStore
): List<PredictionCandidate> = recognizeSwipePath(
    pathPoints = pathPoints,
    keyCenters = keyCenters,
    primaryLanguageId = primaryLanguageId,
    activeLanguageIds = activeLanguageIds,
    personalDict = personalDict,
    wordProvider = { langId -> WorldLanguagePackManager.getWordsForLanguage(context, langId) }
)
