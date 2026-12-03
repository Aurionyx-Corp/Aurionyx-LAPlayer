package com.example.domain.audio

import com.example.domain.model.EqualizerPreset
import com.example.domain.model.Track
import kotlinx.coroutines.flow.StateFlow

object EqualizerSpec {
    const val BAND_COUNT = 10
    const val MIN_GAIN_DB = -15f
    const val MAX_GAIN_DB = 15f
    const val MIN_PREAMP_DB = -15f
    const val MAX_PREAMP_DB = 15f

    val BAND_FREQUENCIES_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
    val BAND_LABELS = listOf("31 Hz", "62 Hz", "125 Hz", "250 Hz", "500 Hz", "1 kHz", "2 kHz", "4 kHz", "8 kHz", "16 kHz")
    val BAND_SHORT_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

    fun flatGains(): List<Float> = List(BAND_COUNT) { 0f }

    fun clampGain(gainDb: Float): Float =
        if (gainDb.isFinite()) gainDb.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB) else 0f

    fun clampPreamp(preampDb: Float): Float =
        if (preampDb.isFinite()) preampDb.coerceIn(MIN_PREAMP_DB, MAX_PREAMP_DB) else 0f

    /**
     * Deterministically converts legacy 20-band or arbitrary gain arrays into unified 10 ISO bands
     * so upgrading users keep their tuned frequency curves without loss.
     */
    fun resampleTo10Bands(gains: List<Float>): List<Float> {
        if (gains.isEmpty()) return flatGains()
        if (gains.size == BAND_COUNT) {
            return gains.map { clampGain(it) }
        }
        if (gains.size == 20) {
            return List(BAND_COUNT) { idx ->
                val a = gains[idx * 2].let { if (it.isFinite()) it else 0f }
                val b = gains[idx * 2 + 1].let { if (it.isFinite()) it else a }
                ((a + b) * 0.5f).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
            }
        }
        val lastIdx = gains.lastIndex
        return List(BAND_COUNT) { idx ->
            val pos = (idx.toFloat() / (BAND_COUNT - 1).coerceAtLeast(1)) * lastIdx
            val lo = pos.toInt().coerceIn(0, lastIdx)
            val hi = (lo + 1).coerceIn(0, lastIdx)
            val frac = pos - lo
            val gLo = gains[lo].let { if (it.isFinite()) it else 0f }
            val gHi = gains[hi].let { if (it.isFinite()) it else gLo }
            (gLo + (gHi - gLo) * frac).coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)
        }
    }
}

object BuiltInEqualizerPresets {
    val all: List<EqualizerPreset> = listOf(
        EqualizerPreset(
            name = "Volume Bass",
            gains = EqualizerSpec.resampleTo10Bands(
                listOf(15f, 15f, 15f, 15f, 9f, 9f, 9f, 2f, 2f, 2f, 2f, -5f, -5f, -5f, -5f, -5f, -5f, -5f, -5f, -5f)
            ),
            description = null,
            isRecommended = true
        ),
        EqualizerPreset(
            name = "Aurionyx Liquid Master",
            gains = EqualizerSpec.resampleTo10Bands(
                listOf(3f, 4f, 3.5f, 2f, 1f, 0f, 0.5f, 1f, 1.5f, 2f, 2.5f, 3f, 3.5f, 4f, 4.5f, 5f, 4.5f, 4f, 3.5f, 3f)
            )
        ),
        EqualizerPreset("Flat", EqualizerSpec.flatGains()),
        EqualizerPreset(
            name = "Heavy Bass",
            gains = EqualizerSpec.resampleTo10Bands(
                listOf(8f, 7.5f, 7f, 6f, 4.5f, 3f, 1.5f, 0.5f, 0f, 0f, 0f, 0f, 0.5f, 1f, 1.5f, 2f, 2f, 1.5f, 1f, 0.5f)
            )
        ),
        EqualizerPreset(
            name = "Rock",
            gains = EqualizerSpec.resampleTo10Bands(
                listOf(5f, 4.5f, 3.5f, 1.5f, -0.5f, -1.5f, -0.5f, 1.5f, 3f, 4.5f, 5f, 5.5f, 6f, 5f, 4.5f, 4f, 3.5f, 3f, 2.5f, 2f)
            )
        ),
        EqualizerPreset(
            name = "Pop",
            gains = EqualizerSpec.resampleTo10Bands(
                listOf(-1f, 0f, 1.5f, 3f, 4.5f, 4.5f, 3f, 1.5f, 0f, -0.5f, 0f, 1.5f, 3f, 4f, 5f, 4.5f, 4f, 3f, 2f, 1f)
            )
        ),
        EqualizerPreset(
            name = "Electro",
            gains = EqualizerSpec.resampleTo10Bands(
                listOf(6f, 5.5f, 4f, 2f, 0f, -1f, 0f, 1.5f, 3f, 4.5f, 5.5f, 6f, 6.5f, 7f, 6.5f, 5.5f, 5f, 4.5f, 4f, 3.5f)
            )
        ),
        EqualizerPreset(
            name = "Jazz",
            gains = EqualizerSpec.resampleTo10Bands(
                listOf(3f, 2.5f, 2f, 1f, 1.5f, 2f, 1.5f, 0.5f, 0f, 1f, 2f, 3f, 3.5f, 4f, 3.5f, 3f, 2.5f, 2f, 1.5f, 1f)
            )
        ),
        EqualizerPreset(
            name = "Classical",
            gains = EqualizerSpec.resampleTo10Bands(
                listOf(4f, 3.5f, 3f, 2.5f, 2f, 1f, -0.5f, -0.5f, 0f, 1f, 2f, 3f, 4f, 4.5f, 5f, 4.5f, 4f, 3.5f, 3f, 2.5f)
            )
        ),
        EqualizerPreset(
            name = "Acoustic",
            gains = EqualizerSpec.resampleTo10Bands(
                listOf(3.5f, 3f, 2f, 1f, 1.5f, 2f, 2.5f, 3f, 3.5f, 3.5f, 3f, 3.5f, 4f, 4.5f, 4f, 3.5f, 3f, 2.5f, 2f, 1.5f)
            )
        ),
        EqualizerPreset(
            name = "Vocal Boost",
            gains = EqualizerSpec.resampleTo10Bands(
                listOf(-2f, -2f, -1f, 0.5f, 2f, 3.5f, 5f, 5.5f, 5f, 4f, 3f, 2f, 1.5f, 1f, 0.5f, 0f, -0.5f, -1f, -1.5f, -2f)
            )
        )
    )
}

enum class EngineBackendType {
    ANDROID_MEDIA3,
    DESKTOP_VLC_WASAPI,
    DESKTOP_JAVASOUND_FALLBACK
}

data class AudioEngineState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val queueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val gaplessEnabled: Boolean = true,
    val backendType: EngineBackendType = EngineBackendType.ANDROID_MEDIA3,
    val errorMessage: String? = null
)

data class AudioEngineCapabilities(
    val supportsGapless: Boolean = true,
    val supportsNativeEq: Boolean = true,
    val supportsPreamp: Boolean = true,
    val supportsVariablePitch: Boolean = true,
    val backendType: EngineBackendType = EngineBackendType.ANDROID_MEDIA3
)

interface AudioEngine {
    val state: StateFlow<AudioEngineState>
    val equalizerBands: StateFlow<List<Float>>
    val preampDb: StateFlow<Float>
    val bassBoostPercent: StateFlow<Int>
    val amplitudeSpectrum: StateFlow<List<Float>>
    val capabilities: AudioEngineCapabilities

    suspend fun setQueue(tracks: List<Track>, startIndex: Int = 0, playImmediately: Boolean = true)
    suspend fun play()
    suspend fun pause()
    suspend fun seekTo(positionMs: Long)
    suspend fun skipNext()
    suspend fun skipPrevious()
    suspend fun setGaplessEnabled(enabled: Boolean)
    suspend fun setVolume(volume: Float)
    suspend fun setSpeedAndPitch(speed: Float, pitchSemitones: Float)
    suspend fun setEqualizerGains(gains10: List<Float>)
    suspend fun setPreampDb(gainDb: Float)
    suspend fun setBassBoost(percent: Int)
    suspend fun setClarityMode(enabled: Boolean)
    fun release()
}
