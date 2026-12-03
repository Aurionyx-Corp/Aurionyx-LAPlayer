package com.example.data.translate

import com.example.domain.model.AppLanguage

enum class TranslationFailureReason {
    NETWORK_OR_MODEL_UNAVAILABLE,
    UNSUPPORTED_LANGUAGE,
    CANCELLED
}

sealed interface TranslationOutcome {
    data class Success(
        val translatedText: String,
        val source: AppLanguage,
        val target: AppLanguage
    ) : TranslationOutcome

    data class OfflineFallback(
        val translatedText: String,
        val source: AppLanguage,
        val target: AppLanguage,
        val usedPartialGlossary: Boolean,
        val reason: TranslationFailureReason
    ) : TranslationOutcome

    data class UnsupportedLanguage(
        val originalText: String,
        val unsupportedLanguage: AppLanguage
    ) : TranslationOutcome

    data class Failure(
        val originalText: String,
        val reason: TranslationFailureReason = TranslationFailureReason.NETWORK_OR_MODEL_UNAVAILABLE
    ) : TranslationOutcome
}

/**
 * Built-in zero-network local glossary supporting all 8 LAPlayer languages (including Kazakh)
 * on both Android and Windows Desktop so ALKeyboard inline translation works autonomously.
 */
object OfflineGlossary {

    val glossaryRows: List<Map<AppLanguage, String>> = listOf(
        mapOf(
            AppLanguage.ENGLISH to "hello",
            AppLanguage.RUSSIAN to "привет",
            AppLanguage.UKRAINIAN to "привіт",
            AppLanguage.BELARUSIAN to "прывітанне",
            AppLanguage.POLISH to "cześć",
            AppLanguage.KAZAKH to "сәлем",
            AppLanguage.BULGARIAN to "здравей",
            AppLanguage.CHINESE to "你好"
        ),
        mapOf(
            AppLanguage.ENGLISH to "hi",
            AppLanguage.RUSSIAN to "привет",
            AppLanguage.UKRAINIAN to "привіт",
            AppLanguage.BELARUSIAN to "прывітанне",
            AppLanguage.POLISH to "hej",
            AppLanguage.KAZAKH to "сәлем",
            AppLanguage.BULGARIAN to "здрасти",
            AppLanguage.CHINESE to "嗨"
        ),
        mapOf(
            AppLanguage.ENGLISH to "thank you",
            AppLanguage.RUSSIAN to "спасибо",
            AppLanguage.UKRAINIAN to "дякую",
            AppLanguage.BELARUSIAN to "дзякуй",
            AppLanguage.POLISH to "dziękuję",
            AppLanguage.KAZAKH to "рахмет",
            AppLanguage.BULGARIAN to "благодаря",
            AppLanguage.CHINESE to "谢谢"
        ),
        mapOf(
            AppLanguage.ENGLISH to "thanks",
            AppLanguage.RUSSIAN to "спасибо",
            AppLanguage.UKRAINIAN to "дякую",
            AppLanguage.BELARUSIAN to "дзякуй",
            AppLanguage.POLISH to "dzięki",
            AppLanguage.KAZAKH to "рахмет",
            AppLanguage.BULGARIAN to "мерси",
            AppLanguage.CHINESE to "谢谢"
        ),
        mapOf(
            AppLanguage.ENGLISH to "please",
            AppLanguage.RUSSIAN to "пожалуйста",
            AppLanguage.UKRAINIAN to "будь ласка",
            AppLanguage.BELARUSIAN to "калі ласка",
            AppLanguage.POLISH to "proszę",
            AppLanguage.KAZAKH to "өтінемін",
            AppLanguage.BULGARIAN to "моля",
            AppLanguage.CHINESE to "请"
        ),
        mapOf(
            AppLanguage.ENGLISH to "yes",
            AppLanguage.RUSSIAN to "да",
            AppLanguage.UKRAINIAN to "так",
            AppLanguage.BELARUSIAN to "так",
            AppLanguage.POLISH to "tak",
            AppLanguage.KAZAKH to "иә",
            AppLanguage.BULGARIAN to "да",
            AppLanguage.CHINESE to "是"
        ),
        mapOf(
            AppLanguage.ENGLISH to "no",
            AppLanguage.RUSSIAN to "нет",
            AppLanguage.UKRAINIAN to "ні",
            AppLanguage.BELARUSIAN to "не",
            AppLanguage.POLISH to "nie",
            AppLanguage.KAZAKH to "жоқ",
            AppLanguage.BULGARIAN to "не",
            AppLanguage.CHINESE to "不"
        ),
        mapOf(
            AppLanguage.ENGLISH to "good",
            AppLanguage.RUSSIAN to "хорошо",
            AppLanguage.UKRAINIAN to "добре",
            AppLanguage.BELARUSIAN to "добра",
            AppLanguage.POLISH to "dobrze",
            AppLanguage.KAZAKH to "жақсы",
            AppLanguage.BULGARIAN to "добре",
            AppLanguage.CHINESE to "好"
        ),
        mapOf(
            AppLanguage.ENGLISH to "music",
            AppLanguage.RUSSIAN to "музыка",
            AppLanguage.UKRAINIAN to "музика",
            AppLanguage.BELARUSIAN to "музыка",
            AppLanguage.POLISH to "muzyka",
            AppLanguage.KAZAKH to "музыка",
            AppLanguage.BULGARIAN to "музика",
            AppLanguage.CHINESE to "音乐"
        ),
        mapOf(
            AppLanguage.ENGLISH to "song",
            AppLanguage.RUSSIAN to "песня",
            AppLanguage.UKRAINIAN to "пісня",
            AppLanguage.BELARUSIAN to "песня",
            AppLanguage.POLISH to "piosenka",
            AppLanguage.KAZAKH to "ән",
            AppLanguage.BULGARIAN to "песен",
            AppLanguage.CHINESE to "歌曲"
        ),
        mapOf(
            AppLanguage.ENGLISH to "track",
            AppLanguage.RUSSIAN to "трек",
            AppLanguage.UKRAINIAN to "трек",
            AppLanguage.BELARUSIAN to "трэк",
            AppLanguage.POLISH to "utwór",
            AppLanguage.KAZAKH to "трек",
            AppLanguage.BULGARIAN to "песен",
            AppLanguage.CHINESE to "曲目"
        ),
        mapOf(
            AppLanguage.ENGLISH to "audio",
            AppLanguage.RUSSIAN to "аудио",
            AppLanguage.UKRAINIAN to "аудіо",
            AppLanguage.BELARUSIAN to "аўдыя",
            AppLanguage.POLISH to "dźwięk",
            AppLanguage.KAZAKH to "аудио",
            AppLanguage.BULGARIAN to "аудио",
            AppLanguage.CHINESE to "音频"
        ),
        mapOf(
            AppLanguage.ENGLISH to "video",
            AppLanguage.RUSSIAN to "видео",
            AppLanguage.UKRAINIAN to "відео",
            AppLanguage.BELARUSIAN to "відэа",
            AppLanguage.POLISH to "wideo",
            AppLanguage.KAZAKH to "бейне",
            AppLanguage.BULGARIAN to "видео",
            AppLanguage.CHINESE to "视频"
        ),
        mapOf(
            AppLanguage.ENGLISH to "radio",
            AppLanguage.RUSSIAN to "радио",
            AppLanguage.UKRAINIAN to "радіо",
            AppLanguage.BELARUSIAN to "радыё",
            AppLanguage.POLISH to "radio",
            AppLanguage.KAZAKH to "радио",
            AppLanguage.BULGARIAN to "радио",
            AppLanguage.CHINESE to "广播"
        ),
        mapOf(
            AppLanguage.ENGLISH to "sound",
            AppLanguage.RUSSIAN to "звук",
            AppLanguage.UKRAINIAN to "звук",
            AppLanguage.BELARUSIAN to "гук",
            AppLanguage.POLISH to "dźwięk",
            AppLanguage.KAZAKH to "дыбыс",
            AppLanguage.BULGARIAN to "звук",
            AppLanguage.CHINESE to "声音"
        ),
        mapOf(
            AppLanguage.ENGLISH to "search",
            AppLanguage.RUSSIAN to "поиск",
            AppLanguage.UKRAINIAN to "пошук",
            AppLanguage.BELARUSIAN to "пошук",
            AppLanguage.POLISH to "szukaj",
            AppLanguage.KAZAKH to "іздеу",
            AppLanguage.BULGARIAN to "търсене",
            AppLanguage.CHINESE to "搜索"
        ),
        mapOf(
            AppLanguage.ENGLISH to "settings",
            AppLanguage.RUSSIAN to "настройки",
            AppLanguage.UKRAINIAN to "налаштування",
            AppLanguage.BELARUSIAN to "налады",
            AppLanguage.POLISH to "ustawienia",
            AppLanguage.KAZAKH to "баптаулар",
            AppLanguage.BULGARIAN to "настройки",
            AppLanguage.CHINESE to "设置"
        ),
        mapOf(
            AppLanguage.ENGLISH to "play",
            AppLanguage.RUSSIAN to "играть",
            AppLanguage.UKRAINIAN to "грати",
            AppLanguage.BELARUSIAN to "граць",
            AppLanguage.POLISH to "odtwórz",
            AppLanguage.KAZAKH to "ойнату",
            AppLanguage.BULGARIAN to "пусни",
            AppLanguage.CHINESE to "播放"
        ),
        mapOf(
            AppLanguage.ENGLISH to "pause",
            AppLanguage.RUSSIAN to "пауза",
            AppLanguage.UKRAINIAN to "пауза",
            AppLanguage.BELARUSIAN to "паўза",
            AppLanguage.POLISH to "pauza",
            AppLanguage.KAZAKH to "кідірту",
            AppLanguage.BULGARIAN to "пауза",
            AppLanguage.CHINESE to "暂停"
        ),
        mapOf(
            AppLanguage.ENGLISH to "love",
            AppLanguage.RUSSIAN to "любовь",
            AppLanguage.UKRAINIAN to "кохання",
            AppLanguage.BELARUSIAN to "каханне",
            AppLanguage.POLISH to "miłość",
            AppLanguage.KAZAKH to "махаббат",
            AppLanguage.BULGARIAN to "любов",
            AppLanguage.CHINESE to "爱"
        ),
        mapOf(
            AppLanguage.ENGLISH to "night",
            AppLanguage.RUSSIAN to "ночь",
            AppLanguage.UKRAINIAN to "ніч",
            AppLanguage.BELARUSIAN to "ноч",
            AppLanguage.POLISH to "noc",
            AppLanguage.KAZAKH to "түн",
            AppLanguage.BULGARIAN to "нощ",
            AppLanguage.CHINESE to "夜晚"
        ),
        mapOf(
            AppLanguage.ENGLISH to "morning",
            AppLanguage.RUSSIAN to "утро",
            AppLanguage.UKRAINIAN to "ранок",
            AppLanguage.BELARUSIAN to "раніца",
            AppLanguage.POLISH to "rano",
            AppLanguage.KAZAKH to "таң",
            AppLanguage.BULGARIAN to "сутрин",
            AppLanguage.CHINESE to "早上"
        ),
        mapOf(
            AppLanguage.ENGLISH to "favorite",
            AppLanguage.RUSSIAN to "избранное",
            AppLanguage.UKRAINIAN to "вибране",
            AppLanguage.BELARUSIAN to "абранае",
            AppLanguage.POLISH to "ulubione",
            AppLanguage.KAZAKH to "таңдаулы",
            AppLanguage.BULGARIAN to "любими",
            AppLanguage.CHINESE to "收藏"
        ),
        mapOf(
            AppLanguage.ENGLISH to "help",
            AppLanguage.RUSSIAN to "помощь",
            AppLanguage.UKRAINIAN to "допомога",
            AppLanguage.BELARUSIAN to "дапамога",
            AppLanguage.POLISH to "pomoc",
            AppLanguage.KAZAKH to "көмек",
            AppLanguage.BULGARIAN to "помощ",
            AppLanguage.CHINESE to "帮助"
        ),
        mapOf(
            AppLanguage.ENGLISH to "good morning",
            AppLanguage.RUSSIAN to "доброе утро",
            AppLanguage.UKRAINIAN to "доброго ранку",
            AppLanguage.BELARUSIAN to "добрай раніцы",
            AppLanguage.POLISH to "dzień dobry",
            AppLanguage.KAZAKH to "қайырлы таң",
            AppLanguage.BULGARIAN to "добро утро",
            AppLanguage.CHINESE to "早上好"
        ),
        mapOf(
            AppLanguage.ENGLISH to "good night",
            AppLanguage.RUSSIAN to "спокойной ночи",
            AppLanguage.UKRAINIAN to "на добраніч",
            AppLanguage.BELARUSIAN to "добрай ночы",
            AppLanguage.POLISH to "dobranoc",
            AppLanguage.KAZAKH to "қайырлы түн",
            AppLanguage.BULGARIAN to "лека нощ",
            AppLanguage.CHINESE to "晚安"
        )
    )

    fun translateWithLocalFallback(
        text: String,
        source: AppLanguage,
        target: AppLanguage
    ): Pair<String, Boolean>? {
        val clean = text.trim()
        if (clean.isEmpty()) return "" to false
        if (source == target) return text to false

        val normalizedWhole = clean.lowercase().trimEnd('.', '!', '?', ',')
        val wholeMatch = glossaryRows.firstOrNull { row ->
            row[source]?.equals(normalizedWhole, ignoreCase = true) == true
        }
        if (wholeMatch != null) {
            val mapped = wholeMatch[target]
            if (!mapped.isNullOrBlank()) {
                val matchedPunctuation = if (clean.lastOrNull() in setOf('.', '!', '?')) clean.last().toString() else ""
                val capitalized = if (clean.firstOrNull()?.isUpperCase() == true) {
                    mapped.replaceFirstChar { it.uppercaseChar() }
                } else {
                    mapped
                }
                return (capitalized + matchedPunctuation) to false
            }
        }

        val tokenRegex = Regex("([\\p{L}\\p{N}'’\\-]+)|([^\\p{L}\\p{N}'’\\-]+)")
        var replacedCount = 0
        var totalWordCount = 0
        val out = StringBuilder()

        tokenRegex.findAll(clean).forEach { m ->
            val part = m.value
            val isWord = part.any { it.isLetterOrDigit() }
            if (!isWord) {
                out.append(part)
            } else {
                totalWordCount++
                val row = glossaryRows.firstOrNull { it[source]?.equals(part, ignoreCase = true) == true }
                val mapped = row?.get(target)
                if (!mapped.isNullOrBlank()) {
                    replacedCount++
                    val cased = if (part.firstOrNull()?.isUpperCase() == true) {
                        mapped.replaceFirstChar { it.uppercaseChar() }
                    } else {
                        mapped
                    }
                    out.append(cased)
                } else {
                    out.append(part)
                }
            }
        }

        if (replacedCount == 0) return null
        val isPartial = replacedCount < totalWordCount
        return out.toString() to isPartial
    }

    fun translateOfflineOutcome(
        text: String,
        source: AppLanguage,
        target: AppLanguage
    ): TranslationOutcome {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return TranslationOutcome.Success("", source, target)
        if (source == target) return TranslationOutcome.Success(text, source, target)
        val local = translateWithLocalFallback(trimmed, source, target)
        return if (local != null) {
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
