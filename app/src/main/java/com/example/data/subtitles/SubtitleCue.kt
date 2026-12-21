package com.example.data.subtitles

import com.example.domain.model.AppLanguage

data class SubtitleCue(
    val id: Int,
    val startMs: Long,
    val endMs: Long,
    val originalText: String,
    val translations: Map<AppLanguage, String>
) {
    fun getTextForLanguage(language: AppLanguage, isAutoTranslate: Boolean): String =
        if (isAutoTranslate) translations[language] ?: originalText else originalText
}
