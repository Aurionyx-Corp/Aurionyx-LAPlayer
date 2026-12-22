package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.stt.AudioPcmDecoder
import com.example.data.stt.MelSpectrogramExtractor
import com.example.data.stt.SrtSubtitleWriter
import com.example.data.stt.WhisperModelManager
import com.example.data.stt.WhisperModelState
import com.example.data.stt.WhisperStage
import com.example.data.stt.WhisperSttEngine
import com.example.data.subtitles.SubtitleCue
import com.example.domain.model.AppLanguage
import com.example.presentation.localization.LocalizedStrings
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WhisperAndSrtEngineTest {

    @Test
    fun melSpectrogram_computes80x3000FiniteTensorAndSegmentsSpeechWindows() {
        val sampleRate = MelSpectrogramExtractor.SAMPLE_RATE
        // 2.5 seconds: 0.4s silence + 1.6s 440Hz tone + 0.5s silence
        val totalSamples = (sampleRate * 2.5).toInt()
        val pcm = FloatArray(totalSamples)
        val speechStart = (sampleRate * 0.4).toInt()
        val speechEnd = (sampleRate * 2.0).toInt()
        for (i in speechStart until speechEnd) {
            pcm[i] = (0.35 * sin(2.0 * PI * 440.0 * i / sampleRate)).toFloat()
        }

        val mel = MelSpectrogramExtractor.computeLogMelSpectrogram30s(pcm)
        assertEquals(MelSpectrogramExtractor.N_MELS * MelSpectrogramExtractor.N_FRAMES, mel.size)
        assertTrue(mel.all { it.isFinite() })

        val windows = MelSpectrogramExtractor.segmentSpeechWindows(pcm)
        assertTrue("Expected at least one detected speech window", windows.isNotEmpty())
        assertTrue(windows.first().first < windows.first().second)
    }

    @Test
    fun audioPcmDecoder_convertsPcm16StereoAndResamplesTo16kMono() {
        // Stereo 16-bit PCM interleaved frames: [16384, -16384] -> average 0.0f; [16384, 16384] -> ~0.5f
        val samples = shortArrayOf(16384, -16384, 16384, 16384)
        val bytes = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN).apply {
            samples.forEach { putShort(it) }
        }.array()

        val mono = AudioPcmDecoder.decodeBufferToMonoFloat(bytes, channelCount = 2, isFloatPcm = false)
        assertEquals(2, mono.size)
        assertEquals(0f, mono[0], 0.001f)
        assertEquals(0.5f, mono[1], 0.002f)

        // 48kHz -> 16kHz downsample should reduce sample count by ~3x
        val highRate = FloatArray(4800) { idx -> (idx % 100) / 100f }
        val resampled = AudioPcmDecoder.resampleTo16kMono(highRate, sourceSampleRate = 48_000)
        assertEquals(1600, resampled.size)
    }

    @Test
    fun whisperModelManager_validatesTfliteFlatBufferHeader() {
        val validHeader = byteArrayOf(
            0x1C, 0x00, 0x00, 0x00,
            'T'.code.toByte(), 'F'.code.toByte(), 'L'.code.toByte(), '3'.code.toByte(),
            0x00, 0x00
        )
        val invalidHeader = byteArrayOf(
            0x00, 0x00, 0x00, 0x00,
            'J'.code.toByte(), 'S'.code.toByte(), 'O'.code.toByte(), 'N'.code.toByte()
        )
        assertTrue(WhisperModelManager.isValidTfliteHeader(validHeader))
        assertFalse(WhisperModelManager.isValidTfliteHeader(invalidHeader))
        assertFalse(WhisperModelManager.isValidTfliteHeader(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun whisperModelManager_failsOverOn404ToNextMirrorAndEmitsErrorWhenAllFail() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val validTflitePayload = ByteArray(2048).apply {
            this[0] = 0x1C
            this[4] = 'T'.code.toByte()
            this[5] = 'F'.code.toByte()
            this[6] = 'L'.code.toByte()
            this[7] = '3'.code.toByte()
        }

        val failoverClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val url = chain.request().url.toString()
                if (url.contains("mirror-404")) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(404)
                        .message("Not Found")
                        .body("404".toResponseBody("text/plain".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(validTflitePayload.toResponseBody("application/octet-stream".toMediaType()))
                        .build()
                }
            }
            .build()

        val result = WhisperModelManager.downloadDefaultModelFromUrls(
            context = context,
            urls = listOf(
                "https://example.invalid/mirror-404/whisper.tflite",
                "https://example.invalid/mirror-ok/whisper.tflite"
            ),
            client = failoverClient,
            expectedSha256 = MessageDigest.getInstance("SHA-256")
                .digest(validTflitePayload)
                .joinToString("") { "%02x".format(it) }
        )
        assertTrue("Expected mirror failover to succeed", result.isSuccess)
        val ready = result.getOrThrow()
        assertTrue(File(ready.filePath).exists())
        assertEquals(2048L, ready.sizeBytes)

        val allFailClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(404)
                    .message("Not Found")
                    .body("404".toResponseBody("text/plain".toMediaType()))
                    .build()
            }
            .build()

        val failResult = WhisperModelManager.downloadDefaultModelFromUrls(
            context = context,
            urls = listOf(
                "https://example.invalid/mirror-404-a/whisper.tflite",
                "https://example.invalid/mirror-404-b/whisper.tflite"
            ),
            client = allFailClient
        )
        assertTrue(failResult.isFailure)
        assertTrue(WhisperModelManager.state.value is WhisperModelState.Error)
    }

    @Test
    fun whisperSttEngine_buildsAll8LanguagePromptsAndDecodesTokensCleanly() {
        val seenLangTokens = AppLanguage.entries.map { lang ->
            val prompt = WhisperSttEngine.buildWhisperInitialPromptTokens(lang)
            assertEquals(WhisperSttEngine.TOKEN_SOT, prompt[0])
            assertEquals(WhisperSttEngine.TOKEN_TRANSCRIBE, prompt[2])
            assertEquals(WhisperSttEngine.TOKEN_NOTIMESTAMPS, prompt[3])
            prompt[1]
        }.toSet()
        assertEquals(8, seenLangTokens.size)

        val strings = LocalizedStrings.get(AppLanguage.ENGLISH)
        assertTrue(
            WhisperSttEngine.formatWhisperStageMessage(WhisperStage.DECODING_AUDIO, strings).isNotBlank()
        )
        assertTrue(
            WhisperSttEngine.formatWhisperStageMessage(WhisperStage.TRANSCRIBING, strings).isNotBlank()
        )
        assertTrue(
            WhisperSttEngine.formatWhisperStageMessage(WhisperStage.SAVING_SRT, strings).isNotBlank()
        )

        // Decode ASCII token stream ending at EOT
        val tokens = intArrayOf(
            WhisperSttEngine.TOKEN_SOT,
            'H'.code, 'i'.code, 220, 'L'.code, 'A'.code,
            WhisperSttEngine.TOKEN_EOT,
            'X'.code
        )
        assertEquals("Hi LA", WhisperSttEngine.decodeWhisperTokens(tokens))

        // Regression: uniform/zeroed logits repeatedly picking token 0 ("!") must not emit "!!!!!"
        assertEquals("", WhisperSttEngine.decodeWhisperTokens(intArrayOf(0, 0, 0, 0, 0)))

        // Transcript sanitizer strips pure punctuation hallucinations and collapses exclamation floods
        assertEquals("", WhisperSttEngine.sanitizeTranscriptText("!!!!!!"))
        assertEquals("", WhisperSttEngine.sanitizeTranscriptText("... --- !!!"))
        assertEquals("Hello!", WhisperSttEngine.sanitizeTranscriptText("Hello!!!!!!"))

        // Speech activity guard rejects silence and sub-220ms blips, accepts sustained signal
        assertFalse(WhisperSttEngine.hasSpeechActivity(FloatArray(16_000)))
        val shortTapPcm = FloatArray(2_000) { idx ->
            (0.4 * sin(2.0 * PI * 440.0 * idx / 16_000)).toFloat()
        }
        assertFalse(WhisperSttEngine.hasSpeechActivity(shortTapPcm))
        val speechTonePcm = FloatArray(16_000) { idx ->
            (0.25 * sin(2.0 * PI * 440.0 * idx / 16_000)).toFloat()
        }
        assertTrue(WhisperSttEngine.hasSpeechActivity(speechTonePcm))
    }

    @Test
    fun srtSubtitleWriter_formatsAndRoundTripsTimestampsAndCues() {
        assertEquals("00:00:01,250", SrtSubtitleWriter.formatSrtTimestamp(1250L))
        assertEquals("01:02:03,456", SrtSubtitleWriter.formatSrtTimestamp(3_723_456L))
        assertEquals(3_723_456L, SrtSubtitleWriter.parseSrtTimestamp("01", "02", "03", "456"))

        val cues = listOf(
            SubtitleCue(
                id = 1,
                startMs = 500L,
                endMs = 2_300L,
                originalText = "Hello LAPlayer 4.0",
                translations = mapOf(AppLanguage.RUSSIAN to "Привет LAPlayer 4.0")
            ),
            SubtitleCue(
                id = 2,
                startMs = 3_000L,
                endMs = 5_850L,
                originalText = "Offline Whisper active",
                translations = mapOf(AppLanguage.RUSSIAN to "Офлайн Whisper активен")
            )
        )

        val serializedOriginal = SrtSubtitleWriter.serializeCuesToSrt(
            cues = cues,
            language = AppLanguage.ENGLISH,
            useTranslatedText = false
        )
        val parsed = SrtSubtitleWriter.parseSrtToCues(serializedOriginal, AppLanguage.ENGLISH)
        assertEquals(2, parsed.size)
        assertEquals(500L, parsed[0].startMs)
        assertEquals(2_300L, parsed[0].endMs)
        assertEquals("Hello LAPlayer 4.0", parsed[0].originalText)
        assertEquals(3_000L, parsed[1].startMs)
        assertEquals(5_850L, parsed[1].endMs)
        assertEquals("Offline Whisper active", parsed[1].originalText)

        val serializedRu = SrtSubtitleWriter.serializeCuesToSrt(
            cues = cues,
            language = AppLanguage.RUSSIAN,
            useTranslatedText = true
        )
        val parsedRu = SrtSubtitleWriter.parseSrtToCues(serializedRu, AppLanguage.RUSSIAN)
        assertEquals("Привет LAPlayer 4.0", parsedRu[0].originalText)
    }
}
