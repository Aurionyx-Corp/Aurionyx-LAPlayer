package com.example.ime.lang

enum class ScriptFamily {
    LATIN_QWERTY,
    LATIN_QWERTZ,
    LATIN_AZERTY,
    CYRILLIC,
    ARABIC_RTL,
    HEBREW_RTL,
    DEVANAGARI,
    HANGUL,
    KANA_ROMAJI,
    PINYIN,
    GREEK,
    GEORGIAN,
    ARMENIAN,
    THAI
}

data class WeightedWord(
    val word: String,
    val weight: Int
)

data class KeyboardLanguageSpec(
    val id: String,
    val shortCode: String,
    val localeTag: String,
    val englishName: String,
    val nativeName: String,
    val scriptFamily: ScriptFamily,
    val isRtl: Boolean = false,
    val isBundledTop25: Boolean = true,
    val packSizeKb: Int = 180,
    val row1: List<String>,
    val row2: List<String>,
    val row3: List<String>,
    val quickAccents: List<String> = emptyList(),
    val diacriticsMap: Map<String, List<String>> = emptyMap(),
    val coreWords: List<WeightedWord> = emptyList(),
    val bigrams: Map<String, List<String>> = emptyMap()
)

sealed interface LanguagePackStatus {
    data object BundledReady : LanguagePackStatus
    data object NotDownloaded : LanguagePackStatus
    data class Downloading(val progressPercent: Int) : LanguagePackStatus
    data object Downloaded : LanguagePackStatus
    data class Error(val message: String) : LanguagePackStatus
}

object WorldLanguageCatalog {

    private val latinQwertyRow1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
    private val latinQwertyRow2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
    private val latinQwertyRow3 = listOf("z", "x", "c", "v", "b", "n", "m")

    private val latinQwertzRow1 = listOf("q", "w", "e", "r", "t", "z", "u", "i", "o", "p")
    private val latinQwertzRow2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
    private val latinQwertzRow3 = listOf("y", "x", "c", "v", "b", "n", "m")

    private val latinAzertyRow1 = listOf("a", "z", "e", "r", "t", "y", "u", "i", "o", "p")
    private val latinAzertyRow2 = listOf("q", "s", "d", "f", "g", "h", "j", "k", "l", "m")
    private val latinAzertyRow3 = listOf("w", "x", "c", "v", "b", "n", "'")

    val baseLatinDiacritics: Map<String, List<String>> = mapOf(
        "q" to listOf("1"),
        "w" to listOf("2"),
        "e" to listOf("3", "è", "é", "ê", "ë", "ē", "ę", "ě"),
        "r" to listOf("4", "ř", "ŕ"),
        "t" to listOf("5", "þ", "ť", "ț"),
        "y" to listOf("6", "ý", "ÿ"),
        "u" to listOf("7", "ù", "ú", "û", "ü", "ū", "ů"),
        "i" to listOf("8", "ì", "í", "î", "ï", "ī", "į"),
        "o" to listOf("9", "ò", "ó", "ô", "õ", "ö", "ø", "ō"),
        "p" to listOf("0"),
        "a" to listOf("à", "á", "â", "ã", "ä", "å", "æ", "ā", "ą"),
        "s" to listOf("ß", "ś", "š", "ş", "ș"),
        "d" to listOf("ď", "đ", "ð"),
        "g" to listOf("ğ", "ģ"),
        "c" to listOf("ç", "ć", "č"),
        "z" to listOf("ź", "ż", "ž"),
        "n" to listOf("ñ", "ń", "ň"),
        "l" to listOf("ł", "ľ", "ļ")
    )

    private val cyrillicDiacritics: Map<String, List<String>> = mapOf(
        "е" to listOf("ё", "є", "э"),
        "и" to listOf("і", "ї", "й"),
        "у" to listOf("ў", "ү", "ұ"),
        "г" to listOf("ґ", "ғ"),
        "к" to listOf("қ"),
        "н" to listOf("ң"),
        "а" to listOf("ә"),
        "о" to listOf("ө"),
        "ь" to listOf("ъ")
    )

    private val arabicRow1 = listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج")
    private val arabicRow2 = listOf("ش", "س", "ي", "ب", "ل", "ا", "ت", "ن", "م", "ك", "ط")
    private val arabicRow3 = listOf("ئ", "ء", "ؤ", "ر", "لا", "ى", "ة", "و", "ز", "ظ")

    private val hebrewRow1 = listOf("ק", "ר", "א", "ט", "ו", "ן", "ם", "פ")
    private val hebrewRow2 = listOf("ש", "ד", "ג", "כ", "ע", "י", "ח", "ל", "ך", "ף")
    private val hebrewRow3 = listOf("ז", "ס", "ב", "ה", "נ", "מ", "צ", "ת", "ץ")

    private val devanagariRow1 = listOf("ौ", "ै", "ा", "ी", "ू", "ब", "ह", "ग", "द", "ज", "ड")
    private val devanagariRow2 = listOf("ो", "े", "्", "ि", "ु", "प", "र", "क", "त", "च", "ट")
    private val devanagariRow3 = listOf("ं", "म", "न", "व", "ल", "स", "य", "श", "ष")

    private val hangulRow1 = listOf("ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅅ", "ㅛ", "ㅕ", "ㅑ", "ㅐ", "ㅔ")
    private val hangulRow2 = listOf("ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅎ", "ㅗ", "ㅓ", "ㅏ", "ㅣ")
    private val hangulRow3 = listOf("ㅋ", "ㅌ", "ㅊ", "ㅍ", "ㅠ", "ㅜ", "ㅡ")

    private val greekRow1 = listOf("ς", "ε", "ρ", "τ", "υ", "θ", "ι", "ο", "π")
    private val greekRow2 = listOf("α", "σ", "δ", "φ", "γ", "η", "ξ", "κ", "λ")
    private val greekRow3 = listOf("ζ", "χ", "ψ", "ω", "β", "ν", "μ")

    private val georgianRow1 = listOf("ქ", "წ", "ე", "რ", "ტ", "ყ", "უ", "ი", "ო", "პ")
    private val georgianRow2 = listOf("ა", "ს", "დ", "ფ", "გ", "ჰ", "ჯ", "კ", "ლ")
    private val georgianRow3 = listOf("ზ", "ხ", "ც", "ვ", "ბ", "ნ", "მ")

    private val armenianRow1 = listOf("է", "թ", "փ", "ձ", "ջ", "ր", "չ", "ճ", "ժ", "ծ")
    private val armenianRow2 = listOf("ք", "ո", "ե", "ռ", "տ", "ը", "ւ", "ի", "օ", "պ")
    private val armenianRow3 = listOf("ա", "ս", "դ", "ֆ", "գ", "հ", "յ", "կ", "լ")

    private val thaiRow1 = listOf("ไ", "ำ", "พ", "ะ", "ั", "ี", "ร", "น", "ย", "บ", "ล")
    private val thaiRow2 = listOf("ฟ", "ห", "ก", "ด", "เ", "้", "่", "า", "ส", "ว", "ง")
    private val thaiRow3 = listOf("ผ", "ป", "แ", "อ", "ิ", "ื", "ท", "ม", "ใ", "ฝ")

    private fun w(vararg pairs: Pair<String, Int>): List<WeightedWord> =
        pairs.map { WeightedWord(it.first, it.second) }

    val allLanguages: List<KeyboardLanguageSpec> = listOf(
        // === BUNDLED TOP 25 ===
        KeyboardLanguageSpec(
            id = "en", shortCode = "EN", localeTag = "en-US",
            englishName = "English", nativeName = "English",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = true, packSizeKb = 240,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            diacriticsMap = baseLatinDiacritics,
            coreWords = w(
                "the" to 990, "and" to 940, "you" to 920, "for" to 890, "that" to 880,
                "with" to 860, "this" to 850, "have" to 840, "from" to 820, "they" to 800,
                "hello" to 850, "hi" to 830, "music" to 870, "player" to 840, "audio" to 830,
                "sound" to 810, "track" to 805, "album" to 790, "playlist" to 780, "video" to 800,
                "listen" to 770, "great" to 760, "today" to 750, "thanks" to 780, "thank" to 775,
                "please" to 765, "good" to 820, "morning" to 740, "night" to 740, "world" to 760,
                "time" to 810, "love" to 800, "favorite" to 730, "radio" to 760, "equalizer" to 720,
                "subtitles" to 710, "translate" to 740, "keyboard" to 760, "voice" to 750,
                "search" to 790, "share" to 740, "happy" to 730, "ready" to 720, "offline" to 735
            ),
            bigrams = mapOf(
                "hello" to listOf("world", "there", "friend"),
                "thank" to listOf("you"),
                "good" to listOf("morning", "night", "music"),
                "listen" to listOf("to"),
                "favorite" to listOf("track", "album", "playlist")
            )
        ),
        KeyboardLanguageSpec(
            id = "ru", shortCode = "RU", localeTag = "ru-RU",
            englishName = "Russian", nativeName = "Русский",
            scriptFamily = ScriptFamily.CYRILLIC, isBundledTop25 = true, packSizeKb = 260,
            row1 = listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х"),
            row2 = listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"),
            row3 = listOf("я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "ъ", "ё"),
            diacriticsMap = cyrillicDiacritics,
            coreWords = w(
                "привет" to 960, "как" to 950, "дела" to 920, "спасибо" to 910, "музыка" to 900,
                "плеер" to 860, "трек" to 850, "звук" to 840, "песня" to 830, "альбом" to 810,
                "плейлист" to 800, "хорошо" to 880, "отлично" to 830, "сегодня" to 820,
                "завтра" to 790, "пожалуйста" to 820, "да" to 850, "нет" to 850, "ок" to 840,
                "радио" to 800, "видео" to 820, "субтитры" to 770, "перевод" to 790,
                "клавиатура" to 810, "голос" to 780, "поиск" to 810, "люблю" to 790,
                "вечер" to 760, "утро" to 770, "ночь" to 760, "друг" to 780, "работа" to 770
            ),
            bigrams = mapOf(
                "привет" to listOf("как", "мир", "друг"),
                "как" to listOf("дела", "ты", "настроение"),
                "доброе" to listOf("утро"),
                "спокойной" to listOf("ночи")
            )
        ),
        KeyboardLanguageSpec(
            id = "pl", shortCode = "PL", localeTag = "pl-PL",
            englishName = "Polish", nativeName = "Polski",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = true, packSizeKb = 210,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("ą", "ć", "ę", "ł", "ń", "ó", "ś", "ź", "ż"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w(
                "cześć" to 920, "dziękuję" to 900, "proszę" to 880, "muzyka" to 890, "utwór" to 840,
                "dźwięk" to 830, "dobrze" to 860, "świetnie" to 820, "dzisiaj" to 810, "tak" to 850,
                "nie" to 850, "album" to 790, "wideo" to 780, "radio" to 790, "klawiatura" to 770
            ),
            bigrams = mapOf("dzień" to listOf("dobry"), "dziękuję" to listOf("bardzo"))
        ),
        KeyboardLanguageSpec(
            id = "uk", shortCode = "UK", localeTag = "uk-UA",
            englishName = "Ukrainian", nativeName = "Українська",
            scriptFamily = ScriptFamily.CYRILLIC, isBundledTop25 = true, packSizeKb = 210,
            row1 = listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х", "ї"),
            row2 = listOf("ф", "і", "в", "а", "п", "р", "о", "л", "д", "ж", "є"),
            row3 = listOf("я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "ґ"),
            diacriticsMap = cyrillicDiacritics,
            coreWords = w(
                "привіт" to 930, "дякую" to 910, "музика" to 890, "пісня" to 860, "добре" to 870,
                "будь" to 840, "ласка" to 840, "звук" to 820, "відео" to 810, "сьогодні" to 800
            ),
            bigrams = mapOf("будь" to listOf("ласка"), "доброго" to listOf("ранку", "дня"))
        ),
        KeyboardLanguageSpec(
            id = "be", shortCode = "BE", localeTag = "be-BY",
            englishName = "Belarusian", nativeName = "Беларуская",
            scriptFamily = ScriptFamily.CYRILLIC, isBundledTop25 = true, packSizeKb = 190,
            row1 = listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "ў", "з", "х"),
            row2 = listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"),
            row3 = listOf("я", "ч", "с", "м", "і", "т", "ь", "б", "ю", "'", "ё"),
            diacriticsMap = cyrillicDiacritics,
            coreWords = w("прывітанне" to 900, "дзякуй" to 890, "музыка" to 880, "добра" to 860, "гук" to 830)
        ),
        KeyboardLanguageSpec(
            id = "kk", shortCode = "KK", localeTag = "kk-KZ",
            englishName = "Kazakh", nativeName = "Қазақша",
            scriptFamily = ScriptFamily.CYRILLIC, isBundledTop25 = true, packSizeKb = 190,
            row1 = listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х"),
            row2 = listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"),
            row3 = listOf("я", "ч", "с", "м", "и", "т", "ь", "б", "ю", "ъ"),
            quickAccents = listOf("ә", "і", "ң", "ғ", "ү", "ұ", "қ", "ө", "һ"),
            diacriticsMap = cyrillicDiacritics,
            coreWords = w("сәлем" to 910, "рахмет" to 900, "музыка" to 870, "жақсы" to 860, "әуен" to 830)
        ),
        KeyboardLanguageSpec(
            id = "bg", shortCode = "BG", localeTag = "bg-BG",
            englishName = "Bulgarian", nativeName = "Български",
            scriptFamily = ScriptFamily.CYRILLIC, isBundledTop25 = true, packSizeKb = 190,
            row1 = listOf("я", "в", "е", "р", "т", "ъ", "у", "и", "о", "п", "ш", "щ"),
            row2 = listOf("а", "с", "д", "ф", "г", "х", "й", "к", "л", "ю"),
            row3 = listOf("з", "ь", "ц", "ж", "б", "н", "м", "ч"),
            diacriticsMap = cyrillicDiacritics,
            coreWords = w("здравей" to 910, "благодаря" to 890, "музика" to 880, "добре" to 860, "песен" to 830)
        ),
        KeyboardLanguageSpec(
            id = "zh", shortCode = "拼", localeTag = "zh-CN",
            englishName = "Chinese (Pinyin)", nativeName = "中文 (拼音)",
            scriptFamily = ScriptFamily.PINYIN, isBundledTop25 = true, packSizeKb = 320,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("你好" to 950, "谢谢" to 920, "音乐" to 910, "播放器" to 880, "喜欢" to 870, "早上好" to 850)
        ),
        KeyboardLanguageSpec(
            id = "de_qwertz", shortCode = "DE", localeTag = "de-DE",
            englishName = "German (QWERTZ)", nativeName = "Deutsch",
            scriptFamily = ScriptFamily.LATIN_QWERTZ, isBundledTop25 = true, packSizeKb = 220,
            row1 = latinQwertzRow1, row2 = latinQwertzRow2, row3 = latinQwertzRow3,
            quickAccents = listOf("ä", "ö", "ü", "ß"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("hallo" to 930, "danke" to 910, "musik" to 890, "bitte" to 880, "gut" to 870, "klang" to 820)
        ),
        KeyboardLanguageSpec(
            id = "fr_azerty", shortCode = "FR", localeTag = "fr-FR",
            englishName = "French (AZERTY)", nativeName = "Français",
            scriptFamily = ScriptFamily.LATIN_AZERTY, isBundledTop25 = true, packSizeKb = 220,
            row1 = latinAzertyRow1, row2 = latinAzertyRow2, row3 = latinAzertyRow3,
            quickAccents = listOf("é", "è", "ê", "à", "ç", "ù", "ô"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("bonjour" to 940, "merci" to 920, "musique" to 900, "salut" to 880, "son" to 850, "oui" to 870)
        ),
        KeyboardLanguageSpec(
            id = "es", shortCode = "ES", localeTag = "es-ES",
            englishName = "Spanish", nativeName = "Español",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = true, packSizeKb = 220,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("á", "é", "í", "ó", "ú", "ñ", "¿", "¡"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("hola" to 950, "gracias" to 930, "música" to 900, "buenos" to 870, "días" to 860, "canción" to 840)
        ),
        KeyboardLanguageSpec(
            id = "pt", shortCode = "PT", localeTag = "pt-BR",
            englishName = "Portuguese", nativeName = "Português",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = true, packSizeKb = 210,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("á", "â", "ã", "ç", "é", "ê", "ó", "õ"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("olá" to 930, "obrigado" to 910, "música" to 890, "bom" to 870, "som" to 840)
        ),
        KeyboardLanguageSpec(
            id = "it", shortCode = "IT", localeTag = "it-IT",
            englishName = "Italian", nativeName = "Italiano",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = true, packSizeKb = 200,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("à", "è", "é", "ì", "ò", "ù"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("ciao" to 940, "grazie" to 920, "musica" to 900, "buongiorno" to 870, "suono" to 840)
        ),
        KeyboardLanguageSpec(
            id = "tr", shortCode = "TR", localeTag = "tr-TR",
            englishName = "Turkish", nativeName = "Türkçe",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = true, packSizeKb = 200,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("ç", "ğ", "ı", "ö", "ş", "ü"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("merhaba" to 930, "teşekkürler" to 900, "müzik" to 890, "güzel" to 860, "ses" to 840)
        ),
        KeyboardLanguageSpec(
            id = "ar", shortCode = "AR", localeTag = "ar",
            englishName = "Arabic (RTL)", nativeName = "العربية",
            scriptFamily = ScriptFamily.ARABIC_RTL, isRtl = true, isBundledTop25 = true, packSizeKb = 240,
            row1 = arabicRow1, row2 = arabicRow2, row3 = arabicRow3,
            diacriticsMap = mapOf("ا" to listOf("أ", "إ", "آ", "ى"), "ه" to listOf("ة")),
            coreWords = w("مرحبا" to 940, "شكرا" to 920, "موسيقى" to 900, "صوت" to 860, "أغنية" to 840, "سلام" to 880)
        ),
        KeyboardLanguageSpec(
            id = "he", shortCode = "HE", localeTag = "he",
            englishName = "Hebrew (RTL)", nativeName = "עברית",
            scriptFamily = ScriptFamily.HEBREW_RTL, isRtl = true, isBundledTop25 = true, packSizeKb = 200,
            row1 = hebrewRow1, row2 = hebrewRow2, row3 = hebrewRow3,
            coreWords = w("שלום" to 940, "תודה" to 910, "מוזיקה" to 890, "שיר" to 850, "בוקר" to 840)
        ),
        KeyboardLanguageSpec(
            id = "hi", shortCode = "HI", localeTag = "hi-IN",
            englishName = "Hindi (Devanagari)", nativeName = "हिन्दी",
            scriptFamily = ScriptFamily.DEVANAGARI, isBundledTop25 = true, packSizeKb = 230,
            row1 = devanagariRow1, row2 = devanagariRow2, row3 = devanagariRow3,
            coreWords = w("नमस्ते" to 940, "धन्यवाद" to 910, "संगीत" to 890, "गाना" to 870, "अच्छा" to 850)
        ),
        KeyboardLanguageSpec(
            id = "ko", shortCode = "한", localeTag = "ko-KR",
            englishName = "Korean (Hangul)", nativeName = "한국어",
            scriptFamily = ScriptFamily.HANGUL, isBundledTop25 = true, packSizeKb = 220,
            row1 = hangulRow1, row2 = hangulRow2, row3 = hangulRow3,
            diacriticsMap = mapOf(
                "ㅂ" to listOf("ㅃ"), "ㅈ" to listOf("ㅉ"), "ㄷ" to listOf("ㄸ"),
                "ㄱ" to listOf("ㄲ"), "ㅅ" to listOf("ㅆ"), "ㅐ" to listOf("ㅒ"), "ㅔ" to listOf("ㅖ")
            ),
            coreWords = w("안녕하세요" to 950, "감사합니다" to 930, "음악" to 900, "노래" to 870, "사랑" to 860)
        ),
        KeyboardLanguageSpec(
            id = "ja", shortCode = "あ", localeTag = "ja-JP",
            englishName = "Japanese (Kana/Romaji)", nativeName = "日本語",
            scriptFamily = ScriptFamily.KANA_ROMAJI, isBundledTop25 = true, packSizeKb = 280,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("こんにちは" to 940, "ありがとう" to 920, "音楽" to 900, "おんがく" to 890, "東京" to 860)
        ),
        KeyboardLanguageSpec(
            id = "el", shortCode = "ΕΛ", localeTag = "el-GR",
            englishName = "Greek", nativeName = "Ελληνικά",
            scriptFamily = ScriptFamily.GREEK, isBundledTop25 = true, packSizeKb = 190,
            row1 = greekRow1, row2 = greekRow2, row3 = greekRow3,
            diacriticsMap = mapOf("α" to listOf("ά"), "ε" to listOf("έ"), "η" to listOf("ή"), "ι" to listOf("ί"), "ο" to listOf("ό"), "υ" to listOf("ύ"), "ω" to listOf("ώ")),
            coreWords = w("γεια" to 930, "ευχαριστώ" to 910, "μουσική" to 890, "ήχος" to 860, "καλημέρα" to 850)
        ),
        KeyboardLanguageSpec(
            id = "ka", shortCode = "ქა", localeTag = "ka-GE",
            englishName = "Georgian", nativeName = "ქართული",
            scriptFamily = ScriptFamily.GEORGIAN, isBundledTop25 = true, packSizeKb = 190,
            row1 = georgianRow1, row2 = georgianRow2, row3 = georgianRow3,
            diacriticsMap = mapOf("წ" to listOf("ჭ"), "ტ" to listOf("თ"), "რ" to listOf("ღ"), "ჯ" to listOf("ჟ"), "ზ" to listOf("ძ"), "ც" to listOf("ჩ")),
            coreWords = w("გამარჯობა" to 930, "მადლობა" to 910, "მუსიკა" to 890, "სიმღერა" to 860)
        ),
        KeyboardLanguageSpec(
            id = "hy", shortCode = "ՀԱ", localeTag = "hy-AM",
            englishName = "Armenian", nativeName = "Հայերեն",
            scriptFamily = ScriptFamily.ARMENIAN, isBundledTop25 = true, packSizeKb = 190,
            row1 = armenianRow1, row2 = armenianRow2, row3 = armenianRow3,
            diacriticsMap = mapOf("ա" to listOf("ր", "ց"), "ս" to listOf("շ"), "կ" to listOf("խ", "ղ"), "տ" to listOf("դ")),
            coreWords = w("բարև" to 930, "շնորհակալություն" to 900, "երաժշտություն" to 880, "երգ" to 860)
        ),
        KeyboardLanguageSpec(
            id = "th", shortCode = "TH", localeTag = "th-TH",
            englishName = "Thai", nativeName = "ไทย",
            scriptFamily = ScriptFamily.THAI, isBundledTop25 = true, packSizeKb = 210,
            row1 = thaiRow1, row2 = thaiRow2, row3 = thaiRow3,
            coreWords = w("สวัสดี" to 940, "ขอบคุณ" to 910, "เพลง" to 890, "ดนตรี" to 880, "เสียง" to 860)
        ),
        KeyboardLanguageSpec(
            id = "vi", shortCode = "VI", localeTag = "vi-VN",
            englishName = "Vietnamese", nativeName = "Tiếng Việt",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = true, packSizeKb = 200,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("ă", "â", "đ", "ê", "ô", "ơ", "ư"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("xin" to 920, "chào" to 920, "cảm" to 900, "ơn" to 900, "nhạc" to 890)
        ),
        KeyboardLanguageSpec(
            id = "nl", shortCode = "NL", localeTag = "nl-NL",
            englishName = "Dutch", nativeName = "Nederlands",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = true, packSizeKb = 190,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("hallo" to 920, "dank" to 900, "muziek" to 890, "geluid" to 860, "goed" to 870)
        ),

        // === ON-DEMAND WORLD PACKS (RARE / ADDITIONAL LANGUAGES) ===
        KeyboardLanguageSpec(
            id = "sv", shortCode = "SV", localeTag = "sv-SE",
            englishName = "Swedish", nativeName = "Svenska",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = false, packSizeKb = 160,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("å", "ä", "ö"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("hej" to 920, "tack" to 900, "musik" to 880, "bra" to 860)
        ),
        KeyboardLanguageSpec(
            id = "no", shortCode = "NO", localeTag = "nb-NO",
            englishName = "Norwegian", nativeName = "Norsk",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = false, packSizeKb = 160,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("æ", "ø", "å"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("hei" to 920, "takk" to 900, "musikk" to 880, "lyd" to 850)
        ),
        KeyboardLanguageSpec(
            id = "fi", shortCode = "FI", localeTag = "fi-FI",
            englishName = "Finnish", nativeName = "Suomi",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = false, packSizeKb = 165,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("ä", "ö", "å"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("moi" to 910, "kiitos" to 900, "musiikki" to 880, "ääni" to 850)
        ),
        KeyboardLanguageSpec(
            id = "cs", shortCode = "CS", localeTag = "cs-CZ",
            englishName = "Czech", nativeName = "Čeština",
            scriptFamily = ScriptFamily.LATIN_QWERTZ, isBundledTop25 = false, packSizeKb = 175,
            row1 = latinQwertzRow1, row2 = latinQwertzRow2, row3 = latinQwertzRow3,
            quickAccents = listOf("č", "ř", "š", "ž", "ě", "ý", "á", "í"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("ahoj" to 920, "děkuji" to 900, "hudba" to 880, "zvuk" to 860)
        ),
        KeyboardLanguageSpec(
            id = "ro", shortCode = "RO", localeTag = "ro-RO",
            englishName = "Romanian", nativeName = "Română",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = false, packSizeKb = 170,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("ă", "â", "î", "ș", "ț"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("salut" to 920, "mulțumesc" to 900, "muzică" to 880, "sunet" to 850)
        ),
        KeyboardLanguageSpec(
            id = "hu", shortCode = "HU", localeTag = "hu-HU",
            englishName = "Hungarian", nativeName = "Magyar",
            scriptFamily = ScriptFamily.LATIN_QWERTZ, isBundledTop25 = false, packSizeKb = 170,
            row1 = latinQwertzRow1, row2 = latinQwertzRow2, row3 = latinQwertzRow3,
            quickAccents = listOf("á", "é", "í", "ó", "ö", "ő", "ú", "ü", "ű"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("szia" to 920, "köszönöm" to 900, "zene" to 880, "hang" to 860)
        ),
        KeyboardLanguageSpec(
            id = "fa", shortCode = "FA", localeTag = "fa-IR",
            englishName = "Persian (RTL)", nativeName = "فارسی",
            scriptFamily = ScriptFamily.ARABIC_RTL, isRtl = true, isBundledTop25 = false, packSizeKb = 185,
            row1 = arabicRow1, row2 = arabicRow2, row3 = arabicRow3,
            quickAccents = listOf("پ", "چ", "ژ", "گ"),
            coreWords = w("سلام" to 930, "ممنون" to 900, "موسیقی" to 880, "آهنگ" to 860)
        ),
        KeyboardLanguageSpec(
            id = "id", shortCode = "ID", localeTag = "id-ID",
            englishName = "Indonesian", nativeName = "Bahasa Indonesia",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = false, packSizeKb = 155,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("halo" to 930, "terima" to 900, "kasih" to 900, "musik" to 880, "lagu" to 860)
        ),
        KeyboardLanguageSpec(
            id = "az", shortCode = "AZ", localeTag = "az-AZ",
            englishName = "Azerbaijani", nativeName = "Azərbaycanca",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = false, packSizeKb = 165,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("ə", "ç", "ğ", "ı", "ö", "ş", "ü"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("salam" to 930, "təşəkkür" to 900, "musiqi" to 880, "səs" to 860)
        ),
        KeyboardLanguageSpec(
            id = "uz", shortCode = "UZ", localeTag = "uz-UZ",
            englishName = "Uzbek", nativeName = "Oʻzbekcha",
            scriptFamily = ScriptFamily.LATIN_QWERTY, isBundledTop25 = false, packSizeKb = 160,
            row1 = latinQwertyRow1, row2 = latinQwertyRow2, row3 = latinQwertyRow3,
            quickAccents = listOf("ʻ", "ʼ"),
            diacriticsMap = baseLatinDiacritics,
            coreWords = w("salom" to 930, "rahmat" to 910, "musiqa" to 880, "yaxshi" to 860)
        )
    )

    val byId: Map<String, KeyboardLanguageSpec> = allLanguages.associateBy { it.id }

    fun get(id: String): KeyboardLanguageSpec = byId[id] ?: byId["en"]!!

    fun findByLocalePrefix(prefix: String): KeyboardLanguageSpec? {
        val clean = prefix.lowercase().substringBefore('-').substringBefore('_')
        return when (clean) {
            "de" -> byId["de_qwertz"]
            "fr" -> byId["fr_azerty"]
            else -> byId[clean] ?: allLanguages.firstOrNull {
                it.localeTag.lowercase().startsWith("$clean-") || it.id.equals(clean, ignoreCase = true)
            }
        }
    }
}
