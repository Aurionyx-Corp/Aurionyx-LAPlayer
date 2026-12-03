package com.example.domain.converter

import com.example.domain.model.AudioExportFormat
import com.example.domain.model.Track

data class ConvertedAudioResult(
    val fileName: String,
    val outputPathOrUri: String,
    val trackId: String,
    val fileSizeBytes: Long,
    val format: AudioExportFormat,
    val bitrateKbps: Int
)

interface AudioBatchConverter {
    suspend fun isConverterReady(): Boolean
    suspend fun convertTrack(
        track: Track,
        targetFormat: AudioExportFormat,
        bitrateKbps: Int,
        outputDirectory: String? = null,
        onProgress: (percent: Int) -> Unit,
        isCancelled: () -> Boolean
    ): ConvertedAudioResult

    fun cancelActive()
}
