package com.example.data.adapters

import android.content.Context
import com.example.LAPlayerApplication
import com.example.domain.converter.AudioBatchConverter
import com.example.domain.converter.ConvertedAudioResult
import com.example.domain.model.AppLanguage
import com.example.domain.model.AudioExportFormat
import com.example.domain.model.Track
import com.example.presentation.localization.LocalizedStrings
import com.example.util.FlacConverter

class AndroidBatchConverterAdapter(
    private val context: Context,
    private val languageProvider: () -> AppLanguage = { AppLanguage.ENGLISH }
) : AudioBatchConverter {

    override suspend fun isConverterReady(): Boolean {
        return LAPlayerApplication.ensureFfmpegInitialized()
    }

    override suspend fun convertTrack(
        track: Track,
        targetFormat: AudioExportFormat,
        bitrateKbps: Int,
        outputDirectory: String?,
        onProgress: (percent: Int) -> Unit,
        isCancelled: () -> Boolean
    ): ConvertedAudioResult {
        val result = FlacConverter.convertAudio(
            context = context.applicationContext,
            track = track,
            targetFormat = targetFormat,
            bitrateKbps = bitrateKbps,
            strings = LocalizedStrings.get(languageProvider()),
            onProgress = onProgress,
            isCancelled = isCancelled
        )
        return ConvertedAudioResult(
            fileName = result.fileName,
            outputPathOrUri = result.uriString,
            trackId = result.trackId,
            fileSizeBytes = result.fileSize,
            format = result.format,
            bitrateKbps = result.bitrateKbps
        )
    }

    override fun cancelActive() {
        FlacConverter.cancelActiveConversion()
    }
}
