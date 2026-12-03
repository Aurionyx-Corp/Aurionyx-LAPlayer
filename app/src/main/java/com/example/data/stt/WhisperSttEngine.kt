package com.example.data.stt

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.data.subtitles.SubtitleCue
import com.example.data.translate.OfflineTranslator
import com.example.data.translate.TranslationOutcome
import com.example.domain.model.AppLanguage
import com.example.presentation.localization.AppStrings
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.ai.edge.litert.LiteRtException
import com.google.ai.edge.litert.TensorBuffer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.Executors

class WhisperModelNotInstalledException(
    message: String = "Offline Whisper .tflite model is not installed"
) : IllegalStateException(message)

class WhisperNoSpeechDetectedException(
    message: String = "No speech detected in audio"
) : IllegalStateException(message)

enum class WhisperStage {
    DECODING_AUDIO,
    TRANSCRIBING,
    SAVING_SRT
}

data class WhisperSrtResult(
    val srtUri: Uri,
    val fileName: String,
    val cues: List<SubtitleCue>
)

object WhisperSttEngine {

    private const val TAG = "WhisperSttEngine"
    const val WHISPER_SAMPLE_RATE = 16_000
    const val WHISPER_MEL_ELEMENTS = MelSpectrogramExtractor.N_MELS * MelSpectrogramExtractor.N_FRAMES

    // Standard OpenAI Whisper multilingual special token IDs
    const val TOKEN_EOT = 50257
    const val TOKEN_SOT = 50258
    const val TOKEN_TRANSCRIBE = 50359
    const val TOKEN_NOTIMESTAMPS = 50363

    private val liteRtExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "LAPlayer-LiteRT-Whisper").apply { isDaemon = true }
    }
    private val liteRtDispatcher = liteRtExecutor.asCoroutineDispatcher()
    private val liteRtEnvironment: Environment by lazy { Environment.create() }

    private var cachedModelPath: String? = null
    private var loadedModel: LoadedWhisperModel? = null
    @Volatile
    private var cachedVocabModelPath: String? = null
    @Volatile
    private var cachedVocabMap: Map<Int, ByteArray> = emptyMap()
    private val whitespaceCollapseRegex = Regex("\\s+")

    fun formatWhisperStageMessage(stage: WhisperStage, strings: AppStrings): String = when (stage) {
        WhisperStage.DECODING_AUDIO -> strings.extractingAudioStage
        WhisperStage.TRANSCRIBING -> strings.transcribingWhisperStage
        WhisperStage.SAVING_SRT -> strings.savingSrtStage
    }

    fun whisperLanguageTokenFor(language: AppLanguage): Int = when (language) {
        AppLanguage.ENGLISH -> 50259
        AppLanguage.CHINESE -> 50260
        AppLanguage.RUSSIAN -> 50263
        AppLanguage.POLISH -> 50269
        AppLanguage.UKRAINIAN -> 50280
        AppLanguage.BULGARIAN -> 50292
        AppLanguage.KAZAKH -> 50316
        AppLanguage.BELARUSIAN -> 50330
    }

    fun buildWhisperInitialPromptTokens(language: AppLanguage): IntArray {
        return intArrayOf(
            TOKEN_SOT,
            whisperLanguageTokenFor(language),
            TOKEN_TRANSCRIBE,
            TOKEN_NOTIMESTAMPS
        )
    }

    private val multiExclamationRegex = Regex("!{2,}")
    private val multiQuestionRegex = Regex("\\?{2,}")
    private val multiDotRegex = Regex("\\.{4,}")
    private val multiOtherPunctRegex = Regex("([,;:])\\1+")
    private val longRepeatCharRegex = Regex("(.)\\1{4,}")

    /**
     * Checks whether a 16kHz PCM buffer is long enough and carries real acoustic energy
     * rather than silence or short accidental mic clicks.
     */
    fun hasSpeechActivity(
        pcm16k: FloatArray,
        minDurationMs: Long = 220L,
        minRms: Float = 0.0045f,
        minPeak: Float = 0.015f
    ): Boolean {
        val minSamples = ((WHISPER_SAMPLE_RATE * minDurationMs) / 1000L).toInt().coerceAtLeast(1)
        if (pcm16k.size < minSamples) return false
        var sumSq = 0.0
        var peak = 0f
        for (s in pcm16k) {
            if (!s.isFinite()) continue
            val absVal = kotlin.math.abs(s)
            if (absVal > peak) peak = absVal
            sumSq += (s * s).toDouble()
        }
        val rms = kotlin.math.sqrt(sumSq / pcm16k.size.toDouble()).toFloat()
        return rms >= minRms && peak >= minPeak
    }

    /**
     * Removes hallucinated punctuation floods (e.g. infinite "!!!!!!" from Whisper token 0)
     * and drops cues/transcriptions that contain zero alphanumeric speech content.
     */
    fun sanitizeTranscriptText(raw: String): String {
        if (raw.isBlank()) return ""
        var cleaned = raw
            .replace("\u0120", " ")
            .replace(whitespaceCollapseRegex, " ")
            .trim()
            .replace(multiExclamationRegex, "!")
            .replace(multiQuestionRegex, "?")
            .replace(multiDotRegex, "...")
            .replace(multiOtherPunctRegex, "$1")
            .replace(longRepeatCharRegex, "")
            .replace(whitespaceCollapseRegex, " ")
            .trim()

        if (cleaned.none { it.isLetterOrDigit() }) {
            return ""
        }
        // Strip leading/trailing isolated punctuation storms while keeping normal sentence ending marks
        cleaned = cleaned.trimStart('!', '?', ',', ';', ':', '-', ' ')
        return cleaned.trim()
    }

    /**
     * Decodes Whisper token IDs into readable UTF-8 text.
     * Special control tokens (>= 50257) are filtered out, EOT ends decoding, and infinite loops are broken.
     */
    fun decodeWhisperTokens(tokens: IntArray, extraVocab: Map<Int, ByteArray> = emptyMap()): String {
        if (tokens.isEmpty()) return ""
        val byteStream = ByteArrayOutputStream(tokens.size * 4)
        var lastToken = Int.MIN_VALUE
        var repeatCount = 0

        for (rawToken in tokens) {
            if (rawToken == TOKEN_EOT) break
            if (rawToken < 0 || rawToken >= TOKEN_EOT - 1) continue

            if (rawToken == lastToken) {
                repeatCount++
                if (rawToken == 0 && repeatCount >= 2) break
                if (repeatCount >= 4) break
            } else {
                lastToken = rawToken
                repeatCount = 1
            }

            val mapped = extraVocab[rawToken]
            if (mapped != null) {
                byteStream.write(mapped)
                continue
            }

            // Byte fallback tokens or printable ASCII tokens
            when {
                rawToken in 33..126 -> byteStream.write(rawToken)
                rawToken in 256..511 -> byteStream.write(rawToken - 256)
                else -> {
                    val ascii = coreByteTokenTable[rawToken]
                    if (ascii != null) {
                        byteStream.write(ascii.toByteArray(Charsets.UTF_8))
                    }
                }
            }
        }
        if (byteStream.size() == 0) return ""
        val rawDecoded = byteStream.toString(Charsets.UTF_8.name())
        return sanitizeTranscriptText(rawDecoded)
    }

    suspend fun transcribeMicPcm(
        context: Context,
        pcm16k: FloatArray,
        preferredModelPath: String = "",
        languageHint: AppLanguage = AppLanguage.ENGLISH
    ): Result<String> {
        if (!hasSpeechActivity(pcm16k)) return Result.success("")
        val modelState = WhisperModelManager.inspectInstalledModel(context, preferredModelPath)
        val readyModel = modelState as? WhisperModelState.Ready
            ?: return Result.failure(WhisperModelNotInstalledException())

        val mel = withContext(Dispatchers.Default) {
            MelSpectrogramExtractor.computeLogMelSpectrogram30s(pcm16k)
        }
        val prompt = buildWhisperInitialPromptTokens(languageHint)
        val rawText = withContext(liteRtDispatcher) {
            val runner = ensureModelLoaded(readyModel.filePath)
            val tokens = runner.inferTokens(mel, prompt)
            val sidecarVocab = loadSidecarVocabIfPresent(readyModel.filePath)
            decodeWhisperTokens(tokens, sidecarVocab)
        }
        return Result.success(sanitizeTranscriptText(rawText))
    }

    suspend fun transcribeAudioFile(
        context: Context,
        mediaUri: Uri,
        mediaId: String,
        displayTitle: String,
        preferredModelPath: String = "",
        languageHint: AppLanguage = AppLanguage.ENGLISH,
        targetTranslationLanguage: AppLanguage? = null,
        onProgress: (Float) -> Unit = {},
        onStageChange: (WhisperStage) -> Unit = {}
    ): Result<WhisperSrtResult> {
        val modelState = WhisperModelManager.inspectInstalledModel(context, preferredModelPath)
        val readyModel = modelState as? WhisperModelState.Ready
            ?: return Result.failure(WhisperModelNotInstalledException())

        return try {
            onStageChange(WhisperStage.DECODING_AUDIO)
            onProgress(0.05f)

            val pcm = AudioPcmDecoder.decodeTo16kMono(context, mediaUri) { frac ->
                onProgress(0.05f + frac * 0.25f)
            }
            if (pcm.isEmpty()) {
                return Result.failure(IllegalStateException("Decoded PCM stream is empty"))
            }

            onStageChange(WhisperStage.TRANSCRIBING)
            val windows = withContext(Dispatchers.Default) {
                MelSpectrogramExtractor.segmentSpeechWindows(pcm)
            }

            val prompt = buildWhisperInitialPromptTokens(languageHint)
            val sidecarVocab = withContext(Dispatchers.IO) {
                loadSidecarVocabIfPresent(readyModel.filePath)
            }

            val cues = ArrayList<SubtitleCue>(windows.size)
            val total = windows.size.coerceAtLeast(1)

            for ((index, window) in windows.withIndex()) {
                currentCoroutineContext().ensureActive()
                val startMs = window.first
                val endMs = window.second
                val mel = withContext(Dispatchers.Default) {
                    val startSample = ((startMs * WHISPER_SAMPLE_RATE) / 1000L).toInt().coerceIn(0, pcm.size)
                    val endSample = minOf(pcm.size, startSample + WHISPER_SAMPLE_RATE * 30)
                    val slice = if (startSample == 0 && endSample == pcm.size) {
                        pcm
                    } else if (startSample < endSample) {
                        pcm.copyOfRange(startSample, endSample)
                    } else {
                        FloatArray(0)
                    }
                    if (!hasSpeechActivity(slice, minDurationMs = 300L, minRms = 0.005f, minPeak = 0.018f)) {
                        null
                    } else {
                        MelSpectrogramExtractor.computeLogMelSpectrogram30s(slice)
                    }
                }

                if (mel == null) {
                    val frac = (index + 1).toFloat() / total.toFloat()
                    onProgress(0.30f + frac * 0.60f)
                    continue
                }

                val decodedText = withContext(liteRtDispatcher) {
                    val runner = ensureModelLoaded(readyModel.filePath)
                    val tokens = runner.inferTokens(mel, prompt)
                    decodeWhisperTokens(tokens, sidecarVocab)
                }
                val cleanText = sanitizeTranscriptText(decodedText)

                if (cleanText.isEmpty()) {
                    val frac = (index + 1).toFloat() / total.toFloat()
                    onProgress(0.30f + frac * 0.60f)
                    continue
                }

                val translations = mutableMapOf<AppLanguage, String>()
                if (targetTranslationLanguage != null &&
                    targetTranslationLanguage != languageHint
                ) {
                    when (val outcome = OfflineTranslator.translate(cleanText, languageHint, targetTranslationLanguage)) {
                        is TranslationOutcome.Success -> translations[targetTranslationLanguage] = outcome.translatedText
                        is TranslationOutcome.OfflineFallback -> translations[targetTranslationLanguage] = outcome.translatedText
                        is TranslationOutcome.UnsupportedLanguage -> translations[targetTranslationLanguage] = cleanText
                        is TranslationOutcome.Failure -> Unit
                    }
                }

                cues.add(
                    SubtitleCue(
                        id = cues.size + 1,
                        startMs = startMs,
                        endMs = endMs.coerceAtLeast(startMs + 600L),
                        originalText = cleanText,
                        translations = translations
                    )
                )

                val frac = (index + 1).toFloat() / total.toFloat()
                onProgress(0.30f + frac * 0.60f)
            }

            if (cues.isEmpty()) {
                return Result.failure(WhisperNoSpeechDetectedException())
            }

            onStageChange(WhisperStage.SAVING_SRT)
            onProgress(0.95f)
            val activeLang = targetTranslationLanguage ?: languageHint
            val useTranslated = targetTranslationLanguage != null && targetTranslationLanguage != languageHint
            val srtUri = SrtSubtitleWriter.saveSrtToMediaStore(
                context = context,
                mediaId = mediaId,
                displayTitle = displayTitle,
                cues = cues,
                language = activeLang,
                useTranslatedText = useTranslated
            )
            val safeBase = displayTitle
                .substringBeforeLast('.')
                .replace(Regex("""[^a-zA-Z0-9_\-\p{L} ]+"""), "_")
                .trim()
                .ifBlank { "LAPlayer_Subtitles" }

            onProgress(1f)
            Result.success(
                WhisperSrtResult(
                    srtUri = srtUri,
                    fileName = "${safeBase}_${activeLang.code}.srt",
                    cues = cues
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.e(TAG, "transcribeAudioFile failed", t)
            Result.failure(t)
        }
    }

    suspend fun unloadModel() = withContext(liteRtDispatcher) {
        runCatching { loadedModel?.close() }
        loadedModel = null
        cachedModelPath = null
    }

    private fun ensureModelLoaded(modelPath: String): LoadedWhisperModel {
        val current = loadedModel
        if (current != null && cachedModelPath == modelPath) {
            return current
        }
        runCatching { current?.close() }
        loadedModel = null
        cachedModelPath = null

        val created = try {
            LoadedWhisperModel(modelPath, Accelerator.GPU)
        } catch (gpuError: LiteRtException) {
            Log.w(TAG, "GPU Whisper graph init failed, falling back to CPU: ${gpuError.message}")
            LoadedWhisperModel(modelPath, Accelerator.CPU)
        } catch (t: Throwable) {
            Log.w(TAG, "GPU init fallback to CPU: ${t.message}")
            LoadedWhisperModel(modelPath, Accelerator.CPU)
        }
        loadedModel = created
        cachedModelPath = modelPath
        return created
    }

    private fun loadSidecarVocabIfPresent(modelPath: String): Map<Int, ByteArray> {
        if (cachedVocabModelPath == modelPath && cachedVocabMap.isNotEmpty()) {
            return cachedVocabMap
        }
        return try {
            val modelFile = File(modelPath)
            val vocabFile = File(modelFile.parentFile, "vocab.txt")
            if (!vocabFile.isFile) {
                cachedVocabModelPath = modelPath
                cachedVocabMap = emptyMap()
                return emptyMap()
            }
            val map = HashMap<Int, ByteArray>(4096)
            vocabFile.useLines(Charsets.UTF_8) { lines ->
                lines.forEachIndexed { idx, line ->
                    if (line.isNotEmpty()) {
                        map[idx] = line.toByteArray(Charsets.UTF_8)
                    }
                }
            }
            cachedVocabModelPath = modelPath
            cachedVocabMap = map
            map
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    private class LoadedWhisperModel(
        modelPath: String,
        accelerator: Accelerator
    ) : AutoCloseable {

        private val model: CompiledModel = CompiledModel.create(
            modelPath,
            if (accelerator == Accelerator.GPU) {
                CompiledModel.Options(Accelerator.GPU, Accelerator.CPU)
            } else {
                CompiledModel.Options(Accelerator.CPU)
            },
            liteRtEnvironment
        )
        private val inputs: MutableList<TensorBuffer> = mutableListOf()
        private val outputs: MutableList<TensorBuffer> = mutableListOf()

        init {
            try {
                inputs += model.createInputBuffers()
                outputs += model.createOutputBuffers()
                if (inputs.isNotEmpty()) {
                    inputs[0].writeFloat(FloatArray(WHISPER_MEL_ELEMENTS))
                    model.run(inputs, outputs)
                }
            } catch (e: Throwable) {
                close()
                throw e
            }
        }

        fun inferTokens(melSpectrogram: FloatArray, promptTokens: IntArray): IntArray {
            if (inputs.isEmpty() || outputs.isEmpty()) return intArrayOf()
            inputs[0].writeFloat(melSpectrogram)
            if (inputs.size > 1) {
                runCatching { inputs[1].writeInt(promptTokens) }
            }
            model.run(inputs, outputs)
            return try {
                outputs[0].readInt()
            } catch (_: Throwable) {
                // Fallback for logits float outputs: take argmax per frame slice if vocab-sized
                val logits = outputs[0].readFloat()
                if (logits.isEmpty()) intArrayOf() else extractGreedyTokens(logits)
            }
        }

        override fun close() {
            (inputs + outputs).forEach { buf ->
                runCatching { buf.close() }
            }
            inputs.clear()
            outputs.clear()
            runCatching { model.close() }
        }

        private fun extractGreedyTokens(logits: FloatArray): IntArray {
            val vocabSize = 51865
            if (logits.size < vocabSize) {
                return IntArray(logits.size) { logits[it].toInt() }
            }
            val steps = logits.size / vocabSize
            val tokens = ArrayList<Int>(steps)
            var lastToken = Int.MIN_VALUE
            var repeatCount = 0

            for (s in 0 until steps) {
                val base = s * vocabSize
                var bestIdx = TOKEN_EOT
                var bestVal = Float.NEGATIVE_INFINITY
                var minVal = Float.POSITIVE_INFINITY
                for (v in 0 until vocabSize) {
                    val score = logits[base + v]
                    if (!score.isFinite()) continue
                    if (score > bestVal) {
                        bestVal = score
                        bestIdx = v
                    }
                    if (score < minVal) {
                        minVal = score
                    }
                }
                // Abort on uniform / zeroed / non-finite logits so token 0 ('!') is never hallucinated
                if (!bestVal.isFinite() || (bestVal - minVal) < 1e-4f) {
                    tokens.add(TOKEN_EOT)
                    break
                }
                if (bestIdx == TOKEN_EOT) {
                    tokens.add(TOKEN_EOT)
                    break
                }
                if (bestIdx == lastToken) {
                    repeatCount++
                    if (repeatCount >= 4 || (bestIdx == 0 && repeatCount >= 2)) {
                        tokens.add(TOKEN_EOT)
                        break
                    }
                } else {
                    lastToken = bestIdx
                    repeatCount = 1
                }
                tokens.add(bestIdx)
            }
            return tokens.toIntArray()
        }
    }

    private val coreByteTokenTable: Map<Int, String> = mapOf(
        0 to "!",
        11 to ",",
        12 to "-",
        13 to ".",
        25 to ":",
        30 to "?",
        64 to "a",
        220 to " ",
        257 to " t",
        258 to " a",
        262 to " the",
        264 to " in",
        281 to " an",
        284 to " to",
        286 to " of",
        290 to " and",
        314 to " I",
        318 to " is",
        340 to " it",
        351 to " with",
        356 to " we",
        373 to " was",
        379 to " at",
        389 to " are",
        416 to " by",
        422 to " from",
        438 to "!",
        484 to " they"
    )
}
