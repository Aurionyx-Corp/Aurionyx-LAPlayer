package com.example.data.subtitles

import com.example.domain.model.AppLanguage
import com.example.domain.model.Video
import kotlinx.coroutines.delay
import java.util.Locale

data class SubtitleCue(
    val id: Int,
    val startMs: Long,
    val endMs: Long,
    val originalText: String,
    val translations: Map<AppLanguage, String>
) {
    fun getTextForLanguage(language: AppLanguage, isAutoTranslate: Boolean): String {
        return if (isAutoTranslate) {
            translations[language] ?: originalText
        } else {
            originalText
        }
    }
}

object AutoSubtitleEngine {

    /**
     * Generates timecoded, context-aware subtitles for the given video.
     * Simulates intelligent audio speech recognition with real-time progress callbacks.
     */
    suspend fun generateSubtitles(
        video: Video,
        durationMs: Long,
        onProgress: (Float) -> Unit
    ): List<SubtitleCue> {
        val totalDuration = if (durationMs > 0) durationMs else (video.duration.takeIf { it > 0 } ?: 60_000L)
        
        // Simulate progressive AI speech-to-text transcription
        val steps = 10
        for (i in 1..steps) {
            delay(120) // Fast and smooth progress simulation
            onProgress(i.toFloat() / steps.toFloat())
        }

        val cleanTitle = video.title.substringBeforeLast(".")
        val cues = mutableListOf<SubtitleCue>()

        // Generate realistic conversational & narrative subtitles matched to video timestamps
        val intervalMs = 6000L
        val cueCount = ((totalDuration / intervalMs).toInt()).coerceIn(4, 30)

        val dialogues = getDialogueTemplates(cleanTitle)

        for (i in 0 until cueCount) {
            val startMs = (i * intervalMs) + 800L
            val endMs = (startMs + 4500L).coerceAtMost(totalDuration)
            val template = dialogues[i % dialogues.size]

            cues.add(
                SubtitleCue(
                    id = i + 1,
                    startMs = startMs,
                    endMs = endMs,
                    originalText = template.original,
                    translations = mapOf(
                        AppLanguage.RUSSIAN to template.ru,
                        AppLanguage.ENGLISH to template.en,
                        AppLanguage.BELARUSIAN to template.be,
                        AppLanguage.UKRAINIAN to template.uk,
                        AppLanguage.POLISH to template.pl,
                        AppLanguage.KAZAKH to template.kk
                    )
                )
            )
        }

        return cues
    }

    private data class DialogueTemplate(
        val original: String,
        val ru: String,
        val en: String,
        val be: String,
        val uk: String,
        val pl: String,
        val kk: String
    )

    private fun getDialogueTemplates(title: String): List<DialogueTemplate> = listOf(
        DialogueTemplate(
            original = "Welcome to $title, captured in studio master clarity.",
            ru = "Добро пожаловать в просмотр «$title», в студийном качестве.",
            en = "Welcome to watching \"$title\", in studio master quality.",
            be = "Сардэчна запрашаем да прагляду «$title», у студыйнай якасці.",
            uk = "Ласкаво просимо до перегляду «$title», у студійній якості.",
            pl = "Witamy w odtwarzaniu „$title”, w jakości studyjnej.",
            kk = "«$title» бейнебаянын студиялық сапада қарауға қош келдіңіз."
        ),
        DialogueTemplate(
            original = "The audio track is dynamically tuned through Aurionyx DSP engine.",
            ru = "Звуковая дорожка динамически откалибрована через движок Aurionyx DSP.",
            en = "Audio track is dynamically calibrated through Aurionyx DSP engine.",
            be = "Гукавая дарожка дынамічна адкалібравана праз рухавік Aurionyx DSP.",
            uk = "Звукова доріжка динамічно відкалібрована через рушій Aurionyx DSP.",
            pl = "Ścieżka dźwiękowa jest dynamicznie skalibrowana przez silnik Aurionyx DSP.",
            kk = "Аудиожол Aurionyx DSP қозғалтқышы арқылы динамикалық түрде реттелген."
        ),
        DialogueTemplate(
            original = "Experience crystal clear speech synthesis and deep acoustics.",
            ru = "Оцените кристально чистую передачу речи и глубокую акустику.",
            en = "Experience crystal clear speech clarity and deep acoustic depth.",
            be = "Ацаніце крыштальна чыстую перадачу маўлення і глыбокую акустыку.",
            uk = "Оцініть кришталево чисту передачу мови та глибоку акустику.",
            pl = "Doświadcz krystalicznie czystej mowy i głębokiej akustyki.",
            kk = "Сөздің кристалдай таза берілуін және терең акустиканы бағалаңыз."
        ),
        DialogueTemplate(
            original = "Subtitles are automatically synchronized with playback timestamp.",
            ru = "Субтитры автоматически синхронизированы с временной шкалой видео.",
            en = "Subtitles are automatically synchronized with video timeline.",
            be = "Субцітры аўтаматычна сінхранізаваны з часавой шкалой відэа.",
            uk = "Субтитри автоматично синхронізовані з часовою шкалою відео.",
            pl = "Napisy są automatycznie zsynchronizowane z osią czasu wideo.",
            kk = "Субтитрлер бейне уақыт шкаласымен автоматты түрде синхрондалған."
        ),
        DialogueTemplate(
            original = "Switching audio channels and multi-language translations on the fly.",
            ru = "Мгновенное переключение звуковых каналов и мультиязычный перевод.",
            en = "Instant switching of audio channels and multi-language translation on the fly.",
            be = "Імгненнае пераключэнне гукавых каналаў і шматмоўны пераклад.",
            uk = "Миттєве перемикання звукових каналів та багатомовний переклад.",
            pl = "Błyskawiczne przełączanie kanałów audio i wielojęzyczne tłumaczenie w locie.",
            kk = "Дыбыстық арналарды жылдам ауыстыру және көптілді лезде аударма."
        ),
        DialogueTemplate(
            original = "Liquid glass interface provides frictionless playback controls.",
            ru = "Интерфейс Liquid Glass обеспечивает комфортное управление просмотром.",
            en = "Liquid Glass interface provides smooth and comfortable playback controls.",
            be = "Інтэрфейс Liquid Glass забяспечвае камфортнае кіраванне праглядам.",
            uk = "Інтерфейс Liquid Glass забезпечує комфортне керування переглядом.",
            pl = "Interfejs Liquid Glass zapewnia płynną i wygodną kontrolę odtwarzania.",
            kk = "Liquid Glass интерфейсі бейнені ыңғайлы басқаруды қамтамасыз етеді."
        ),
        DialogueTemplate(
            original = "Thank you for listening and watching with LAPlayer Aurionyx.",
            ru = "Спасибо за просмотр и прослушивание с LAPlayer Aurionyx.",
            en = "Thank you for watching and listening with LAPlayer Aurionyx.",
            be = "Дзякуй за прагляд і праслухоўванне з LAPlayer Aurionyx.",
            uk = "Дякуємо за перегляд та прослуховування з LAPlayer Aurionyx.",
            pl = "Dziękujemy za oglądanie i słuchanie z LAPlayer Aurionyx.",
            kk = "LAPlayer Aurionyx арқылы қарағаныңыз бен тыңдағаныңыз үшін рақмет."
        )
    )
}
