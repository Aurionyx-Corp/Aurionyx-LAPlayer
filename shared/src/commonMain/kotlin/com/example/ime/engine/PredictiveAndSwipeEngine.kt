package com.example.ime.engine

import androidx.compose.ui.geometry.Offset
import com.example.ime.lang.KeyboardLanguageSpec
import com.example.ime.lang.ScriptFamily
import com.example.ime.lang.ScriptInputComposer
import com.example.ime.lang.WeightedWord
import com.example.ime.lang.WorldLanguageCatalog
import com.example.util.PlatformLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

data class PredictionCandidate(
    val word: String,
    val sourceLanguageId: String,
    val isAutocorrectPrimary: Boolean = false,
    val isPersonalWord: Boolean = false,
    val isScriptConversion: Boolean = false
)

data class PredictionResult(
    val primaryAutocorrect: PredictionCandidate? = null,
    val slots: List<PredictionCandidate> = emptyList()
)

data class AutocorrectUndoRecord(
    val originalToken: String,
    val correctedToken: String,
    val appendedSeparator: String
)

data class PersonalDictSnapshot(
    val words: Map<String, Int> = emptyMap(),
    val bigrams: Map<String, List<String>> = emptyMap(),
    val trigrams: Map<String, List<String>> = emptyMap()
)

interface PersonalDictionaryStorage {
    fun load(): PersonalDictSnapshot?
    fun save(snapshot: PersonalDictSnapshot)
}

/**
 * Persisted personal dictionary & user bigram/trigram frequencies.
 * Privacy-first: blocks learning whenever [isPrivateLearningDisabled] is true.
 */
class PersonalDictionaryStore(
    private val storage: PersonalDictionaryStorage? = null
) {
    private val lock = PlatformLock()
    private val wordFreq = HashMap<String, Int>()
    private val userBigrams = HashMap<String, MutableList<String>>()
    private val userTrigrams = HashMap<String, MutableList<String>>()

    @Volatile
    private var loaded = false

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val persistMutex = Mutex()

    @Volatile
    private var persistPending = false

    fun ensureLoaded() {
        if (loaded) return
        lock.sync {
            if (loaded) return
            val snapshot = runCatching { storage?.load() }.getOrNull()
            if (snapshot != null) {
                snapshot.words.forEach { (k, v) ->
                    wordFreq[k] = v.coerceAtLeast(1)
                }
                snapshot.bigrams.forEach { (prev, list) ->
                    val cleaned = list.filter { it.isNotBlank() }.toMutableList()
                    if (cleaned.isNotEmpty()) userBigrams[prev] = cleaned
                }
                snapshot.trigrams.forEach { (pairKey, list) ->
                    val cleaned = list.filter { it.isNotBlank() }.toMutableList()
                    if (cleaned.isNotEmpty()) userTrigrams[pairKey] = cleaned
                }
            }
            loaded = true
        }
    }

    fun learnWord(
        word: String,
        previousWord: String?,
        isPrivateLearningDisabled: Boolean,
        twoWordsBack: String? = null
    ) {
        if (isPrivateLearningDisabled) return
        val clean = word.trim()
        if (clean.length < 2 || clean.length > 32) return
        if (clean.all { it.isDigit() } || clean.any { !it.isLetter() && it != '\'' && it != '-' }) return
        ensureLoaded()

        lock.sync {
            val key = clean.lowercase()
            val prevCount = wordFreq[key] ?: 0
            wordFreq[key] = (prevCount + 1).coerceAtMost(1000)

            val prevClean = previousWord?.trim()?.lowercase().orEmpty()
            if (prevClean.length >= 2 && prevClean.all { it.isLetter() }) {
                val list = userBigrams.getOrPut(prevClean) { mutableListOf() }
                list.remove(clean)
                list.add(0, clean)
                if (list.size > 6) list.removeAt(list.lastIndex)

                val prev2Clean = twoWordsBack?.trim()?.lowercase().orEmpty()
                if (prev2Clean.length >= 2 && prev2Clean.all { it.isLetter() }) {
                    val triKey = "$prev2Clean|$prevClean"
                    val triList = userTrigrams.getOrPut(triKey) { mutableListOf() }
                    triList.remove(clean)
                    triList.add(0, clean)
                    if (triList.size > 4) triList.removeAt(triList.lastIndex)
                }
            }
        }
        persistAsyncSafe()
    }

    fun forgetWord(word: String) {
        ensureLoaded()
        val key = word.trim().lowercase()
        lock.sync {
            wordFreq.remove(key)
            userBigrams.remove(key)
            userBigrams.values.forEach { list ->
                list.removeAll { it.equals(word, ignoreCase = true) }
            }
            userTrigrams.keys.filter { it.startsWith("$key|") || it.endsWith("|$key") }.forEach {
                userTrigrams.remove(it)
            }
            userTrigrams.values.forEach { list ->
                list.removeAll { it.equals(word, ignoreCase = true) }
            }
        }
        persistAsyncSafe()
    }

    fun snapshotWords(): Map<String, Int> {
        ensureLoaded()
        return lock.sync { wordFreq.toMap() }
    }

    fun getBigramNext(prevWord: String): List<String> {
        ensureLoaded()
        return lock.sync { userBigrams[prevWord.lowercase()]?.toList().orEmpty() }
    }

    fun getTrigramNext(w1: String, w2: String): List<String> {
        ensureLoaded()
        val key = "${w1.trim().lowercase()}|${w2.trim().lowercase()}"
        return lock.sync { userTrigrams[key]?.toList().orEmpty() }
    }

    private fun persistAsyncSafe() {
        val backing = storage ?: return
        val wasQueued = lock.sync {
            val prev = persistPending
            persistPending = true
            prev
        }
        if (wasQueued) return

        ioScope.launch {
            persistMutex.withLock {
                while (true) {
                    val shouldRun = lock.sync {
                        val pending = persistPending
                        persistPending = false
                        pending
                    }
                    if (!shouldRun) break
                    val snapshot = lock.sync {
                        PersonalDictSnapshot(
                            words = wordFreq.entries.sortedByDescending { it.value }.take(800)
                                .associate { it.key to it.value },
                            bigrams = userBigrams.entries.take(300)
                                .associate { it.key to it.value.toList() },
                            trigrams = userTrigrams.entries.take(300)
                                .associate { it.key to it.value.toList() }
                        )
                    }
                    runCatching { backing.save(snapshot) }
                }
            }
        }
    }
}

object PredictiveAndSwipeEngine {

    private val cacheLock = PlatformLock()
    private val keyPositionsCache = HashMap<String, Map<String, Pair<Float, Float>>>()

    suspend fun predict(
        composingWord: String,
        previousWord: String?,
        primaryLanguageId: String,
        activeLanguageIds: List<String>,
        personalDict: PersonalDictionaryStore,
        autocorrectEnabled: Boolean,
        isPrivateLearningDisabled: Boolean,
        twoWordsBack: String? = null,
        heightScale: Float = 1.0f,
        oneHandedSide: OneHandedSide = OneHandedSide.OFF,
        wordProvider: (String) -> List<WeightedWord> = { WorldLanguageCatalog.get(it).coreWords }
    ): PredictionResult = withContext(Dispatchers.Default) {
        val cleanToken = composingWord.trim()
        val primarySpec = WorldLanguageCatalog.get(primaryLanguageId)
        val trioIds = (listOf(primaryLanguageId) + activeLanguageIds)
            .distinct()
            .take(3)

        if (cleanToken.isEmpty()) {
            val prev = previousWord?.trim()?.lowercase().orEmpty()
            val prev2 = twoWordsBack?.trim()?.lowercase().orEmpty()
            val userTriNext = if (isPrivateLearningDisabled || prev.isEmpty() || prev2.isEmpty()) {
                emptyList()
            } else {
                personalDict.getTrigramNext(prev2, prev)
            }
            val userNext = if (isPrivateLearningDisabled || prev.isEmpty()) {
                emptyList()
            } else {
                personalDict.getBigramNext(prev)
            }
            val corpusNext = if (prev.isNotEmpty()) {
                trioIds.flatMap { langId ->
                    WorldLanguageCatalog.get(langId).bigrams[prev].orEmpty()
                        .map { PredictionCandidate(word = it, sourceLanguageId = langId) }
                }
            } else {
                emptyList()
            }
            val fallbackStarters = if (prev.isEmpty()) {
                wordProvider(primaryLanguageId)
                    .take(3)
                    .map { PredictionCandidate(word = it.word, sourceLanguageId = primaryLanguageId) }
            } else emptyList()

            val combined = ((userTriNext + userNext).map {
                PredictionCandidate(it, primaryLanguageId, isPersonalWord = true)
            } + corpusNext + fallbackStarters)
                .distinctBy { it.word.lowercase() }
                .take(3)
            return@withContext PredictionResult(primaryAutocorrect = null, slots = combined)
        }

        if (primarySpec.scriptFamily == ScriptFamily.PINYIN && cleanToken.all { it in 'a'..'z' || it in 'A'..'Z' }) {
            val hanzi = ScriptInputComposer.getPinyinCandidates(cleanToken).mapIndexed { idx, cand ->
                PredictionCandidate(
                    word = cand,
                    sourceLanguageId = primaryLanguageId,
                    isAutocorrectPrimary = idx == 0,
                    isScriptConversion = true
                )
            }
            if (hanzi.isNotEmpty()) {
                return@withContext PredictionResult(primaryAutocorrect = hanzi.firstOrNull(), slots = hanzi)
            }
        }
        if (primarySpec.scriptFamily == ScriptFamily.KANA_ROMAJI && cleanToken.all { it in 'a'..'z' || it in 'A'..'Z' }) {
            val kana = ScriptInputComposer.getKanaCandidates(cleanToken).mapIndexed { idx, cand ->
                PredictionCandidate(
                    word = cand,
                    sourceLanguageId = primaryLanguageId,
                    isAutocorrectPrimary = idx == 0,
                    isScriptConversion = true
                )
            }
            if (kana.isNotEmpty()) {
                return@withContext PredictionResult(primaryAutocorrect = kana.firstOrNull(), slots = kana)
            }
        }

        val lower = cleanToken.lowercase()
        val keyCoords = normalizedKeyPositionsFor(primarySpec, heightScale, oneHandedSide)
        val personalWords = if (isPrivateLearningDisabled) emptyMap() else personalDict.snapshotWords()

        data class Scored(
            val candidate: PredictionCandidate,
            val score: Float,
            val editDist: Float,
            val exactMatch: Boolean
        )

        val candidates = ArrayList<Scored>(64)
        val maxDist = maxAllowedDistance(lower.length)

        personalWords.forEach { (word, freq) ->
            currentCoroutineContext().ensureActive()
            val wLower = word.lowercase()
            val isPrefix = wLower.startsWith(lower)
            if (!isPrefix && abs(lower.length - wLower.length) > 2) return@forEach
            val dist = if (wLower == lower) 0f else weightedProximityEditDistance(lower, wLower, keyCoords)
            if (isPrefix || dist <= maxDist) {
                val boost = 320f + (freq * 18f)
                val score = (if (isPrefix) 600f else 420f) + boost - (dist * 190f)
                candidates.add(
                    Scored(
                        candidate = PredictionCandidate(
                            word = preserveInitialCase(cleanToken, word),
                            sourceLanguageId = primaryLanguageId,
                            isPersonalWord = true
                        ),
                        score = score,
                        editDist = dist,
                        exactMatch = wLower == lower
                    )
                )
            }
        }

        trioIds.forEachIndexed { langIdx, langId ->
            currentCoroutineContext().ensureActive()
            val langBoost = when (langIdx) {
                0 -> 90f
                1 -> 45f
                else -> 25f
            }
            val words = wordProvider(langId)
            val coords = if (langIdx == 0) keyCoords else normalizedKeyPositionsFor(WorldLanguageCatalog.get(langId), heightScale, oneHandedSide)
            words.forEach { entry ->
                currentCoroutineContext().ensureActive()
                val targetLower = entry.word.lowercase()
                val exact = targetLower == lower
                val isPrefix = targetLower.startsWith(lower)
                if (!exact && !isPrefix && abs(lower.length - targetLower.length) > 2) return@forEach
                val dist = if (exact) 0f else weightedProximityEditDistance(lower, targetLower, coords)
                if (exact || isPrefix || dist <= maxDist) {
                    val base = when {
                        exact -> 950f
                        isPrefix -> 640f - ((targetLower.length - lower.length) * 14f)
                        else -> 510f - (dist * 210f)
                    }
                    val total = base + langBoost + (entry.weight * 0.25f)
                    candidates.add(
                        Scored(
                            candidate = PredictionCandidate(
                                word = preserveInitialCase(cleanToken, entry.word),
                                sourceLanguageId = langId
                            ),
                            score = total,
                            editDist = dist,
                            exactMatch = exact
                        )
                    )
                }
            }
        }

        val sorted = candidates
            .sortedByDescending { it.score }
            .distinctBy { it.candidate.word.lowercase() }

        val top = sorted.firstOrNull()
        val hasExactTypedWord = sorted.any { it.exactMatch }
        val shouldAutocorrect = autocorrectEnabled &&
            cleanToken.length >= 3 &&
            !hasExactTypedWord &&
            top != null &&
            top.editDist in 0.01f..maxAllowedDistance(lower.length) &&
            !top.candidate.word.equals(cleanToken, ignoreCase = true)

        val autocorrectCandidate = if (shouldAutocorrect && top != null) {
            top.candidate.copy(isAutocorrectPrimary = true)
        } else null

        val rawSlots = sorted.take(3).map {
            if (autocorrectCandidate != null && it.candidate.word == autocorrectCandidate.word) {
                autocorrectCandidate
            } else {
                it.candidate
            }
        }.toMutableList()

        val arranged = if (rawSlots.size == 3) {
            listOf(rawSlots[1], rawSlots[0], rawSlots[2])
        } else {
            rawSlots
        }

        PredictionResult(
            primaryAutocorrect = autocorrectCandidate,
            slots = arranged
        )
    }

    suspend fun recognizeSwipePath(
        pathPoints: List<Offset>,
        keyCenters: Map<String, Offset>,
        primaryLanguageId: String,
        activeLanguageIds: List<String>,
        personalDict: PersonalDictionaryStore,
        wordProvider: (String) -> List<WeightedWord> = { WorldLanguageCatalog.get(it).coreWords }
    ): List<PredictionCandidate> = withContext(Dispatchers.Default) {
        if (pathPoints.size < 3 || keyCenters.isEmpty()) return@withContext emptyList()

        val touchedKeys = ArrayList<String>(16)
        val thresholdPx = estimateKeyRadius(keyCenters) * 1.35f
        val thresholdSq = thresholdPx * thresholdPx
        val centerEntries = keyCenters.entries.toList()
        pathPoints.forEach { pt ->
            var bestKey: String? = null
            var bestDistSq = Float.MAX_VALUE
            for (i in centerEntries.indices) {
                val e = centerEntries[i]
                val dx = e.value.x - pt.x
                val dy = e.value.y - pt.y
                val dSq = dx * dx + dy * dy
                if (dSq < bestDistSq) {
                    bestDistSq = dSq
                    bestKey = e.key
                }
            }
            if (bestKey != null && bestDistSq <= thresholdSq) {
                val ch = bestKey.lowercase()
                if (touchedKeys.lastOrNull() != ch) {
                    touchedKeys.add(ch)
                }
            }
        }
        if (touchedKeys.isEmpty()) return@withContext emptyList()

        val firstCenter = pathPoints.first()
        val lastCenter = pathPoints.last()
        val firstNearestKey = centerEntries.minByOrNull {
            val dx = it.value.x - firstCenter.x
            val dy = it.value.y - firstCenter.y
            dx * dx + dy * dy
        }?.key?.lowercase()
        val lastNearestKey = centerEntries.minByOrNull {
            val dx = it.value.x - lastCenter.x
            val dy = it.value.y - lastCenter.y
            dx * dx + dy * dy
        }?.key?.lowercase()

        val trioIds = (listOf(primaryLanguageId) + activeLanguageIds).distinct().take(3)
        val sampledPath = resamplePath(pathPoints, 16)

        val scored = ArrayList<Pair<PredictionCandidate, Float>>()
        val personalWords = personalDict.snapshotWords().keys.map { WeightedWord(it, 820) }

        trioIds.forEachIndexed { idx, langId ->
            currentCoroutineContext().ensureActive()
            val words = if (idx == 0) {
                wordProvider(langId) + personalWords
            } else {
                wordProvider(langId)
            }
            words.distinctBy { it.word.lowercase() }.forEach { entry ->
                currentCoroutineContext().ensureActive()
                val word = entry.word.lowercase()
                if (word.length < 2) return@forEach
                val wordCenters = word.mapNotNull { keyCenters[it.toString()] ?: keyCenters[it.uppercase()] }
                if (wordCenters.size < (word.length * 0.6f)) return@forEach

                val startDist = firstNearestKey?.let {
                    val wc = keyCenters[word.first().toString()] ?: return@let 999f
                    val fc = keyCenters[it] ?: return@let 999f
                    hypot(wc.x - fc.x, wc.y - fc.y)
                } ?: 0f
                val endDist = lastNearestKey?.let {
                    val wc = keyCenters[word.last().toString()] ?: return@let 999f
                    val lc = keyCenters[it] ?: return@let 999f
                    hypot(wc.x - lc.x, wc.y - lc.y)
                } ?: 0f

                if (startDist > thresholdPx * 1.9f || endDist > thresholdPx * 1.9f) return@forEach

                val idealPath = resamplePath(wordCenters, 16)
                val dtwScore = averagePairwiseDistance(sampledPath, idealPath) / thresholdPx.coerceAtLeast(24f)
                val subseqRatio = orderedOverlapRatio(word, touchedKeys)
                val langBonus = if (idx == 0) 0.25f else 0f
                val total = (subseqRatio * 3.0f) + (entry.weight / 1000f) + langBonus - dtwScore - ((startDist + endDist) / (thresholdPx * 4f))
                if (total > 0.2f) {
                    scored.add(PredictionCandidate(entry.word, langId) to total)
                }
            }
        }

        scored.sortedByDescending { it.second }
            .distinctBy { it.first.word.lowercase() }
            .take(3)
            .map { it.first }
    }

    private fun estimateKeyRadius(keyCenters: Map<String, Offset>): Float {
        if (keyCenters.size < 2) return 48f
        val xs = keyCenters.values.map { it.x }.sorted()
        val diffs = xs.zipWithNext().mapNotNull { (a, b) -> val d = b - a; if (d > 8f) d else null }
        return (diffs.minOrNull() ?: 60f) * 0.6f
    }

    private fun resamplePath(points: List<Offset>, count: Int): List<Offset> {
        if (points.size <= 1) return List(count) { points.firstOrNull() ?: Offset.Zero }
        val result = ArrayList<Offset>(count)
        for (i in 0 until count) {
            val t = i.toFloat() / (count - 1).coerceAtLeast(1)
            val fIdx = t * (points.size - 1)
            val idx0 = fIdx.toInt().coerceIn(0, points.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, points.lastIndex)
            val frac = fIdx - idx0
            val p0 = points[idx0]
            val p1 = points[idx1]
            result.add(Offset(p0.x + (p1.x - p0.x) * frac, p0.y + (p1.y - p0.y) * frac))
        }
        return result
    }

    private fun averagePairwiseDistance(a: List<Offset>, b: List<Offset>): Float {
        val n = min(a.size, b.size)
        if (n == 0) return 999f
        var sum = 0f
        for (i in 0 until n) {
            sum += hypot(a[i].x - b[i].x, a[i].y - b[i].y)
        }
        return sum / n
    }

    private fun orderedOverlapRatio(word: String, touchedKeys: List<String>): Float {
        var tIdx = 0
        var hits = 0
        word.forEach { ch ->
            val target = ch.toString()
            while (tIdx < touchedKeys.size) {
                if (touchedKeys[tIdx] == target) {
                    hits++
                    tIdx++
                    break
                }
                tIdx++
            }
        }
        return hits.toFloat() / word.length.coerceAtLeast(1)
    }

    private fun maxAllowedDistance(len: Int): Float = when {
        len <= 3 -> 0.85f
        len <= 5 -> 1.45f
        else -> 2.15f
    }

    private fun preserveInitialCase(typed: String, suggestion: String): String {
        return if (typed.firstOrNull()?.isUpperCase() == true && suggestion.isNotEmpty()) {
            suggestion.replaceFirstChar { it.uppercase() }
        } else {
            suggestion
        }
    }

    fun normalizedKeyPositionsFor(
        spec: KeyboardLanguageSpec,
        heightScale: Float = 1.0f,
        oneHandedSide: OneHandedSide = OneHandedSide.OFF
    ): Map<String, Pair<Float, Float>> {
        val safeScale = (if (heightScale.isFinite()) heightScale else 1.0f).coerceIn(0.85f, 1.25f)
        val cacheKey = "${spec.id}|$safeScale|${oneHandedSide.name}"
        cacheLock.sync {
            keyPositionsCache[cacheKey]
        }?.let { return it }

        val map = HashMap<String, Pair<Float, Float>>()
        val xWidthFactor = if (oneHandedSide == OneHandedSide.OFF) 1.0f else 0.84f
        val xOffset = when (oneHandedSide) {
            OneHandedSide.LEFT -> 0.0f
            OneHandedSide.RIGHT -> 0.16f
            OneHandedSide.OFF -> 0.0f
        }
        listOf(spec.row1, spec.row2, spec.row3).forEachIndexed { rowIdx, row ->
            val len = row.size.coerceAtLeast(1)
            val staggerShift = if (rowIdx == 1 && len < 10) 0.04f else if (rowIdx == 2) 0.12f else 0f
            val rowWidth = if (rowIdx == 2) 0.76f else 1.0f
            row.forEachIndexed { colIdx, key ->
                val baseX = staggerShift + ((colIdx + 0.5f) / len) * rowWidth
                val x = xOffset + baseX * xWidthFactor
                val y = rowIdx.toFloat() * safeScale
                map[key.lowercase()] = x to y
            }
        }
        cacheLock.sync {
            if (keyPositionsCache.size < 64) {
                keyPositionsCache[cacheKey] = map
            }
        }
        return map
    }

    fun weightedProximityEditDistance(
        a: String,
        b: String,
        coords: Map<String, Pair<Float, Float>>
    ): Float {
        if (a == b) return 0f
        if (abs(a.length - b.length) > 2) return 4f

        val m = a.length
        val n = b.length
        if (m == 0) return n.toFloat()
        if (n == 0) return m.toFloat()

        var prevPrev = FloatArray(n + 1)
        var prev = FloatArray(n + 1) { j -> j.toFloat() }
        var curr = FloatArray(n + 1)

        for (i in 1..m) {
            curr[0] = i.toFloat()
            val ca = a[i - 1]
            val pa = coords[ca.toString()]
            for (j in 1..n) {
                val cb = b[j - 1]
                val subCost = if (ca == cb) {
                    0f
                } else {
                    val pb = coords[cb.toString()]
                    if (pa != null && pb != null) {
                        val dx = pa.first - pb.first
                        val dy = pa.second - pb.second
                        val dSq = dx * dx + dy * dy
                        if (dSq < 0.0484f) 0.35f else if (dSq < 1.3225f) 0.55f else 1.0f
                    } else {
                        1.0f
                    }
                }
                var best = min(prev[j] + 1f, min(curr[j - 1] + 1f, prev[j - 1] + subCost))
                if (i > 1 && j > 1 && ca == b[j - 2] && a[i - 2] == cb) {
                    best = min(best, prevPrev[j - 2] + 0.45f)
                }
                curr[j] = best
            }
            val tmp = prevPrev
            prevPrev = prev
            prev = curr
            curr = tmp
        }
        return prev[n]
    }
}
