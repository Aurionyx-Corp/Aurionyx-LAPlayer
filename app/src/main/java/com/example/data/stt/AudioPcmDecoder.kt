package com.example.data.stt

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.min

/**
 * Decodes local audio or video media URIs into mono 16kHz Float32 PCM using MediaExtractor + MediaCodec
 * cleanly on Dispatchers.IO without UI-thread blocking.
 */
object AudioPcmDecoder {

    private const val MAX_OUTPUT_SAMPLES = 16_000 * 60 * 30 // Up to 30 min continuous mono 16kHz

    suspend fun decodeTo16kMono(
        context: Context,
        mediaUri: Uri,
        onProgress: (Float) -> Unit = {}
    ): FloatArray = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            when (mediaUri.scheme?.lowercase()) {
                "file", null -> {
                    val path = mediaUri.path ?: mediaUri.toString()
                    extractor.setDataSource(path)
                }
                else -> extractor.setDataSource(context, mediaUri, null)
            }

            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || inputFormat == null) {
                throw IllegalStateException("No audio track found in media source")
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Missing audio MIME type")
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
            } else {
                60_000_000L
            }

            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channelCount = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(inputFormat, null, null, 0)
                start()
            }

            val bufferInfo = MediaCodec.BufferInfo()
            val decodedChunks = ArrayList<FloatArray>()
            var totalOutSamples = 0
            var inputDone = false
            var outputDone = false
            var isFloatPcm = false

            while (!outputDone && totalOutSamples < MAX_OUTPUT_SAMPLES) {
                coroutineContext.ensureActive()

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        val sampleSize = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inIdx,
                                0,
                                0,
                                0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                            codec.queueInputBuffer(inIdx, 0, sampleSize, ptsUs, 0)
                            extractor.advance()
                            onProgress((ptsUs.toFloat() / durationUs.toFloat()).coerceIn(0f, 0.95f))
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N &&
                            outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)
                        ) {
                            isFloatPcm = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING) ==
                                AudioFormat.ENCODING_PCM_FLOAT
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val chunkBytes = ByteArray(bufferInfo.size)
                            outBuf.get(chunkBytes)

                            val monoChunk = decodeBufferToMonoFloat(
                                bytes = chunkBytes,
                                channelCount = channelCount,
                                isFloatPcm = isFloatPcm
                            )
                            val resampled = resampleTo16kMono(monoChunk, sampleRate)
                            if (resampled.isNotEmpty()) {
                                val allowed = min(resampled.size, MAX_OUTPUT_SAMPLES - totalOutSamples)
                                if (allowed > 0) {
                                    decodedChunks.add(
                                        if (allowed == resampled.size) resampled else resampled.copyOf(allowed)
                                    )
                                    totalOutSamples += allowed
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            onProgress(1f)
            val result = FloatArray(totalOutSamples)
            var cursor = 0
            for (chunk in decodedChunks) {
                chunk.copyInto(result, cursor)
                cursor += chunk.size
            }
            result
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    internal fun decodeBufferToMonoFloat(
        bytes: ByteArray,
        channelCount: Int,
        isFloatPcm: Boolean
    ): FloatArray {
        val safeChannels = channelCount.coerceAtLeast(1)
        val buf = java.nio.ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return if (isFloatPcm) {
            val totalFloats = bytes.size / 4
            val frameCount = totalFloats / safeChannels
            FloatArray(frameCount) {
                var sum = 0f
                for (c in 0 until safeChannels) {
                    sum += buf.float
                }
                (sum / safeChannels).coerceIn(-1f, 1f)
            }
        } else {
            val totalShorts = bytes.size / 2
            val frameCount = totalShorts / safeChannels
            FloatArray(frameCount) {
                var sum = 0f
                for (c in 0 until safeChannels) {
                    sum += (buf.short / 32768f)
                }
                (sum / safeChannels).coerceIn(-1f, 1f)
            }
        }
    }

    internal fun resampleTo16kMono(monoInput: FloatArray, sourceSampleRate: Int): FloatArray {
        if (monoInput.isEmpty()) return FloatArray(0)
        if (sourceSampleRate == MelSpectrogramExtractor.SAMPLE_RATE || sourceSampleRate <= 0) {
            return monoInput
        }
        val ratio = sourceSampleRate.toDouble() / MelSpectrogramExtractor.SAMPLE_RATE.toDouble()
        val outLen = ((monoInput.size / ratio).toInt()).coerceAtLeast(1)
        return FloatArray(outLen) { i ->
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, monoInput.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, monoInput.lastIndex)
            val frac = (srcPos - idx0).toFloat()
            monoInput[idx0] * (1f - frac) + monoInput[idx1] * frac
        }
    }
}
