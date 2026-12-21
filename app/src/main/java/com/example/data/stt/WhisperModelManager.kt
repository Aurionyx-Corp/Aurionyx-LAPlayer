package com.example.data.stt

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.preferences.PlayerPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed interface WhisperModelState {
    data object NotInstalled : WhisperModelState
    data class Downloading(val progressPercent: Int) : WhisperModelState
    data object Importing : WhisperModelState
    data class Ready(
        val modelName: String,
        val filePath: String,
        val sizeBytes: Long,
        val sha256: String
    ) : WhisperModelState
    data class Error(val message: String) : WhisperModelState
}

object WhisperModelManager {

    val WHISPER_TINY_MIRROR_URLS = listOf(
        "https://huggingface.co/litert-community/whisper-tiny/resolve/d92f0ee/whisper_tiny_30s_f32.tflite",
        "https://huggingface.co/cik009/whisper/resolve/main/whisper-tiny.tflite",
        "https://raw.githubusercontent.com/moonshine-ai/openai-whisper/main/models/whisper-tiny.tflite",
        "https://raw.githubusercontent.com/usefulsensors/openai-whisper/main/models/whisper-tiny.tflite"
    )

    const val DEFAULT_WHISPER_TINY_URL =
        "https://huggingface.co/litert-community/whisper-tiny/resolve/main/whisper_tiny_30s_f32.tflite"
    const val DEFAULT_MODEL_FILE_NAME = "whisper-tiny.tflite"
    const val MODELS_DIR_NAME = "whisper_models"
    private const val MAX_MODEL_FILE_BYTES = 512L * 1024L * 1024L
    // SHA-256 published by the verified LiteRT Community model revision d92f0ee.
    private const val EXPECTED_MODEL_SHA256 = "0c8f0e2a1855909a0c027b4ac3c586fdd299e2b47bf1a4fdab51191bca1e0e89"

    private val _state = MutableStateFlow<WhisperModelState>(WhisperModelState.NotInstalled)
    val state: StateFlow<WhisperModelState> = _state.asStateFlow()

    private val downloadClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Checks FlatBuffers TFLite magic identifier "TFL3" at byte offset 4..7.
     */
    fun isValidTfliteHeader(headerBytes: ByteArray): Boolean {
        if (headerBytes.size < 8) return false
        return headerBytes[4] == 'T'.code.toByte() &&
            headerBytes[5] == 'F'.code.toByte() &&
            headerBytes[6] == 'L'.code.toByte() &&
            headerBytes[7] == '3'.code.toByte()
    }

    fun getModelsDirectory(context: Context): File {
        val dir = File(context.filesDir, MODELS_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun inspectInstalledModel(
        context: Context,
        preferredPath: String? = null
    ): WhisperModelState {
        val candidates = buildList {
            if (!preferredPath.isNullOrBlank()) {
                add(File(preferredPath))
            }
            val modelsDir = getModelsDirectory(context)
            add(File(modelsDir, DEFAULT_MODEL_FILE_NAME))
            modelsDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".tflite", ignoreCase = true) }
                ?.sortedByDescending { it.lastModified() }
                ?.forEach { add(it) }
        }

        val readyFile = candidates.firstOrNull { file ->
            file.exists() && file.isFile && file.length() > 1024L && verifyFileHeader(file)
        }

        val resolved = if (readyFile != null) {
            WhisperModelState.Ready(
                modelName = readyFile.name,
                filePath = readyFile.absolutePath,
                sizeBytes = readyFile.length(),
                sha256 = computeSha256(readyFile).take(16)
            )
        } else {
            WhisperModelState.NotInstalled
        }
        _state.value = resolved
        return resolved
    }

    suspend fun downloadDefaultModel(
        context: Context,
        modelUrl: String = DEFAULT_WHISPER_TINY_URL,
        onProgress: (Int) -> Unit = {}
    ): Result<WhisperModelState.Ready> {
        val urls = (listOf(modelUrl) + WHISPER_TINY_MIRROR_URLS).filter { it.isNotBlank() }.distinct()
        return downloadDefaultModelFromUrls(
            context = context,
            urls = urls,
            client = downloadClient,
            onProgress = onProgress
        )
    }

    internal suspend fun downloadDefaultModelFromUrls(
        context: Context,
        urls: List<String>,
        client: OkHttpClient = downloadClient,
        onProgress: (Int) -> Unit = {},
        expectedSha256: String = EXPECTED_MODEL_SHA256
    ): Result<WhisperModelState.Ready> = withContext(Dispatchers.IO) {
        _state.value = WhisperModelState.Downloading(0)
        onProgress(0)
        val modelsDir = getModelsDirectory(context)
        val partFile = File(modelsDir, "$DEFAULT_MODEL_FILE_NAME.part")
        val targetFile = File(modelsDir, DEFAULT_MODEL_FILE_NAME)

        var lastError: Throwable? = null
        val failureReasons = mutableListOf<String>()

        for (url in urls) {
            try {
                val ready = downloadSingleMirror(
                    context = context,
                    client = client,
                    modelUrl = url,
                    partFile = partFile,
                    targetFile = targetFile,
                    onProgress = onProgress,
                    expectedSha256 = expectedSha256
                )
                return@withContext Result.success(ready)
            } catch (t: Throwable) {
                if (partFile.exists()) partFile.delete()
                lastError = t
                failureReasons.add(t.localizedMessage ?: t.javaClass.simpleName)
            }
        }

        val summary = failureReasons.lastOrNull()?.takeIf { it.isNotBlank() } ?: "All mirrors unavailable"
        val userFacingMsg = "Mirrors unavailable ($summary). Import a local .tflite file."
        _state.value = WhisperModelState.Error(userFacingMsg)
        Result.failure(lastError ?: IllegalStateException(userFacingMsg))
    }

    private suspend fun downloadSingleMirror(
        context: Context,
        client: OkHttpClient,
        modelUrl: String,
        partFile: File,
        targetFile: File,
        onProgress: (Int) -> Unit,
        expectedSha256: String
    ): WhisperModelState.Ready {
        val request = Request.Builder()
            .url(modelUrl)
            .header("User-Agent", "LAPlayer/5 NEXT Android")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val body = response.body ?: throw IllegalStateException("Empty download body")
            val totalBytes = body.contentLength()
            if (totalBytes > MAX_MODEL_FILE_BYTES) {
                throw IllegalArgumentException("Whisper model exceeds the 512 MiB safety limit")
            }
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16 * 1024)
            var downloaded = 0L
            var lastReportedPct = -1

            if (partFile.exists()) partFile.delete()
            body.byteStream().use { input ->
                FileOutputStream(partFile).use { output ->
                    var firstChunkChecked = false
                    val headerAcc = ByteArray(8)
                    var headerLen = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        if (!firstChunkChecked && headerLen < 8) {
                            val toCopy = minOf(8 - headerLen, read)
                            System.arraycopy(buffer, 0, headerAcc, headerLen, toCopy)
                            headerLen += toCopy
                            if (headerLen == 8) {
                                firstChunkChecked = true
                                if (!isValidTfliteHeader(headerAcc)) {
                                    throw IllegalArgumentException("Invalid .tflite header")
                                }
                            }
                        }
                        if (downloaded + read > MAX_MODEL_FILE_BYTES) {
                            throw IllegalArgumentException("Whisper model exceeds the 512 MiB safety limit")
                        }
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                _state.value = WhisperModelState.Downloading(pct)
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                }
            }

            if (!verifyFileHeader(partFile)) {
                partFile.delete()
                throw IllegalArgumentException("Invalid TFLite header in downloaded file")
            }

            if (downloaded == 0L || (totalBytes > 0L && downloaded != totalBytes)) {
                throw IllegalArgumentException("Whisper model download was incomplete")
            }
            val actualSha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (!actualSha256.equals(expectedSha256, ignoreCase = true)) {
                partFile.delete()
                throw IllegalArgumentException("Whisper model SHA-256 verification failed")
            }

            replaceModelFileSafely(partFile, targetFile)

            val sha = actualSha256.take(16)
            PlayerPreferences(context.applicationContext).updateWhisperModelPath(targetFile.absolutePath)
            val ready = WhisperModelState.Ready(
                modelName = targetFile.name,
                filePath = targetFile.absolutePath,
                sizeBytes = targetFile.length(),
                sha256 = sha
            )
            _state.value = ready
            onProgress(100)
            return ready
        }
    }

    /**
     * Replace a model in the same directory while preserving the previous copy
     * until the new file has been moved into place. If the move fails, restore
     * the previous file rather than leaving the model path empty.
     */
    private fun replaceModelFileSafely(source: File, target: File) {
        val previous = File(target.parentFile, "${target.name}.previous")
        if (previous.exists() && !previous.delete()) {
            throw IllegalStateException("Unable to clear the previous model backup")
        }
        val hadTarget = target.exists()
        if (hadTarget && !target.renameTo(previous)) {
            throw IllegalStateException("Unable to preserve the currently installed Whisper model")
        }
        if (!source.renameTo(target)) {
            if (hadTarget && previous.exists() && !previous.renameTo(target)) {
                throw IllegalStateException("Model replacement failed and the previous model could not be restored")
            }
            throw IllegalStateException("Unable to install the downloaded Whisper model")
        }
        if (previous.exists()) previous.delete()
    }

    suspend fun importLocalModel(
        context: Context,
        sourceUri: Uri
    ): Result<WhisperModelState.Ready> = withContext(Dispatchers.IO) {
        _state.value = WhisperModelState.Importing
        val modelsDir = getModelsDirectory(context)
        val rawName = resolveDisplayName(context, sourceUri)
            ?.takeIf { it.isNotBlank() }
            ?: "imported_whisper.tflite"
        val sanitizedName = rawName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .let { if (it.endsWith(".tflite", ignoreCase = true)) it else "$it.tflite" }
        val targetFile = File(modelsDir, sanitizedName)
        val tempFile = File(modelsDir, "$sanitizedName.tmp")

        try {
            val resolver = context.contentResolver
            val header = ByteArray(8)
            val digest = MessageDigest.getInstance("SHA-256")
            resolver.openInputStream(sourceUri)?.use { input ->
                val headerRead = input.read(header)
                if (headerRead < 8 || !isValidTfliteHeader(header)) {
                    throw IllegalArgumentException("Selected file is not a valid .tflite model (missing TFL3 header)")
                }
                if (tempFile.exists()) tempFile.delete()
                FileOutputStream(tempFile).use { output ->
                    output.write(header, 0, headerRead)
                    digest.update(header, 0, headerRead)
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        if (tempFile.length() + read > MAX_MODEL_FILE_BYTES) {
                            throw IllegalArgumentException("Imported Whisper model exceeds the 512 MiB safety limit")
                        }
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                    }
                    output.flush()
                }
            } ?: throw IllegalStateException("Unable to open selected .tflite model")

            if (!verifyFileHeader(tempFile) || tempFile.length() <= 1024L) {
                throw IllegalArgumentException("Imported Whisper model is incomplete or invalid")
            }
            replaceModelFileSafely(tempFile, targetFile)

            val sha = digest.digest().joinToString("") { "%02x".format(it) }.take(16)
            PlayerPreferences(context).updateWhisperModelPath(targetFile.absolutePath)
            val ready = WhisperModelState.Ready(
                modelName = targetFile.name,
                filePath = targetFile.absolutePath,
                sizeBytes = targetFile.length(),
                sha256 = sha
            )
            _state.value = ready
            Result.success(ready)
        } catch (t: Throwable) {
            if (tempFile.exists()) tempFile.delete()
            val err = t.localizedMessage ?: "Import failed"
            _state.value = WhisperModelState.Error(err)
            Result.failure(t)
        }
    }

    suspend fun deleteModel(context: Context, preferredPath: String? = null) = withContext(Dispatchers.IO) {
        if (!preferredPath.isNullOrBlank()) {
            runCatching { File(preferredPath).delete() }
        }
        getModelsDirectory(context).listFiles()?.forEach { file ->
            if (file.isFile) {
                runCatching { file.delete() }
            }
        }
        PlayerPreferences(context).updateWhisperModelPath("")
        _state.value = WhisperModelState.NotInstalled
    }

    private fun verifyFileHeader(file: File): Boolean {
        return try {
            FileInputStream(file).use { fis ->
                val header = ByteArray(8)
                val read = fis.read(header)
                read >= 8 && isValidTfliteHeader(header)
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun computeSha256(file: File): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = fis.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (_: Throwable) {
            ""
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                } ?: uri.lastPathSegment?.substringAfterLast('/')
        } catch (_: Throwable) {
            uri.lastPathSegment?.substringAfterLast('/')
        }
    }
}
