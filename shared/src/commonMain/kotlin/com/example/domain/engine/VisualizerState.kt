package com.example.domain.engine

/**
 * Real-time audio analysis data exposed to Compose UI.
 */
data class VisualizerState(
    val waveform: FloatArray = FloatArray(64) { 0f },
    val fftBands: FloatArray = FloatArray(24) { 0.05f },
    val beatPulse: Float = 0f,
    val bassEnergy: Float = 0f,
    val isBeat: Boolean = false,
    val beatCount: Long = 0L
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false

        other as VisualizerState
        if (!waveform.contentEquals(other.waveform)) return false
        if (!fftBands.contentEquals(other.fftBands)) return false
        if (beatPulse != other.beatPulse) return false
        if (bassEnergy != other.bassEnergy) return false
        if (isBeat != other.isBeat) return false
        if (beatCount != other.beatCount) return false

        return true
    }

    override fun hashCode(): Int {
        var result = waveform.contentHashCode()
        result = 31 * result + fftBands.contentHashCode()
        result = 31 * result + beatPulse.hashCode()
        result = 31 * result + bassEnergy.hashCode()
        result = 31 * result + isBeat.hashCode()
        result = 31 * result + beatCount.hashCode()
        return result
    }
}
