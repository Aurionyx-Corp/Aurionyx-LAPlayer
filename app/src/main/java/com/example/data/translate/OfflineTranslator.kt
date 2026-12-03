package com.example.data.translate

import com.example.domain.model.AppLanguage
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object OfflineTranslator {

    private val cachedTranslators = ConcurrentHashMap<String, Translator>()

    fun toMlKitLanguageCode(language: AppLanguage): String? = when (language) {
        AppLanguage.RUSSIAN -> TranslateLanguage.RUSSIAN
        AppLanguage.BELARUSIAN -> TranslateLanguage.BELARUSIAN
        AppLanguage.UKRAINIAN -> TranslateLanguage.UKRAINIAN
        AppLanguage.ENGLISH -> TranslateLanguage.ENGLISH
        AppLanguage.POLISH -> TranslateLanguage.POLISH
        AppLanguage.BULGARIAN -> TranslateLanguage.BULGARIAN
        AppLanguage.CHINESE -> TranslateLanguage.CHINESE
        AppLanguage.KAZAKH -> null
    }

    fun isTranslationPairSupported(source: AppLanguage, target: AppLanguage): Boolean {
        return toMlKitLanguageCode(source) != null && toMlKitLanguageCode(target) != null
    }

    fun firstUnsupportedLanguage(source: AppLanguage, target: AppLanguage): AppLanguage? {
        return when {
            toMlKitLanguageCode(source) == null -> source
            toMlKitLanguageCode(target) == null -> target
            else -> null
        }
    }

    fun translateWithLocalFallback(
        text: String,
        source: AppLanguage,
        target: AppLanguage
    ): Pair<String, Boolean>? = OfflineGlossary.translateWithLocalFallback(text, source, target)

    suspend fun translate(
        text: String,
        source: AppLanguage,
        target: AppLanguage,
        allowCellularDownload: Boolean = true
    ): TranslationOutcome = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return@withContext TranslationOutcome.Success("", source, target)
        }
        if (source == target) {
            return@withContext TranslationOutcome.Success(text, source, target)
        }

        val srcCode = toMlKitLanguageCode(source)
        val dstCode = toMlKitLanguageCode(target)
        if (srcCode == null || dstCode == null) {
            val local = translateWithLocalFallback(trimmed, source, target)
            return@withContext if (local != null) {
                TranslationOutcome.OfflineFallback(
                    translatedText = local.first,
                    source = source,
                    target = target,
                    usedPartialGlossary = local.second,
                    reason = TranslationFailureReason.UNSUPPORTED_LANGUAGE
                )
            } else {
                TranslationOutcome.UnsupportedLanguage(
                    originalText = text,
                    unsupportedLanguage = if (srcCode == null) source else target
                )
            }
        }

        try {
            val translator = getOrCreateTranslator(srcCode, dstCode)
            val conditions = DownloadConditions.Builder()
                .apply {
                    if (!allowCellularDownload) {
                        requireWifi()
                    }
                }
                .build()
            translator.downloadModelIfNeeded(conditions).awaitTask()
            val translated = translator.translate(text).awaitTask()
            TranslationOutcome.Success(translated, source, target)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            val local = translateWithLocalFallback(trimmed, source, target)
            if (local != null) {
                TranslationOutcome.OfflineFallback(
                    translatedText = local.first,
                    source = source,
                    target = target,
                    usedPartialGlossary = local.second,
                    reason = TranslationFailureReason.NETWORK_OR_MODEL_UNAVAILABLE
                )
            } else {
                TranslationOutcome.Failure(
                    originalText = text,
                    reason = TranslationFailureReason.NETWORK_OR_MODEL_UNAVAILABLE
                )
            }
        }
    }

    suspend fun getDownloadedLanguages(): Set<AppLanguage> = withContext(Dispatchers.IO) {
        try {
            val manager = RemoteModelManager.getInstance()
            val remoteModels = manager.getDownloadedModels(TranslateRemoteModel::class.java).awaitTask()
            val downloadedCodes = remoteModels.map { it.language }.toSet()
            AppLanguage.entries.filterTo(mutableSetOf()) { lang ->
                val mlCode = toMlKitLanguageCode(lang)
                mlCode != null && downloadedCodes.contains(mlCode)
            }
        } catch (_: Throwable) {
            emptySet()
        }
    }

    suspend fun downloadLanguagePack(
        language: AppLanguage,
        requireWifi: Boolean = false
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        val code = toMlKitLanguageCode(language)
            ?: return@withContext Result.failure(
                UnsupportedOperationException("ML Kit offline pack unavailable for ${language.nativeName}")
            )
        try {
            val model = TranslateRemoteModel.Builder(code).build()
            val conditions = DownloadConditions.Builder()
                .apply {
                    if (requireWifi) requireWifi()
                }
                .build()
            RemoteModelManager.getInstance().download(model, conditions).awaitTask()
            Result.success(true)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun deleteLanguagePack(language: AppLanguage): Result<Boolean> = withContext(Dispatchers.IO) {
        val code = toMlKitLanguageCode(language)
            ?: return@withContext Result.success(false)
        try {
            val model = TranslateRemoteModel.Builder(code).build()
            RemoteModelManager.getInstance().deleteDownloadedModel(model).awaitTask()
            Result.success(true)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    fun close() {
        cachedTranslators.values.forEach { translator ->
            runCatching { translator.close() }
        }
        cachedTranslators.clear()
    }

    private fun getOrCreateTranslator(srcCode: String, dstCode: String): Translator {
        val key = "${srcCode}_$dstCode"
        return cachedTranslators.getOrPut(key) {
            val options = TranslatorOptions.Builder()
                .setSourceLanguage(srcCode)
                .setTargetLanguage(dstCode)
                .build()
            Translation.getClient(options)
        }
    }

    private suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result ->
            if (cont.isActive) cont.resume(result)
        }
        addOnFailureListener { exc ->
            if (cont.isActive) cont.resumeWithException(exc)
        }
        addOnCanceledListener {
            if (cont.isActive) cont.cancel()
        }
    }
}
