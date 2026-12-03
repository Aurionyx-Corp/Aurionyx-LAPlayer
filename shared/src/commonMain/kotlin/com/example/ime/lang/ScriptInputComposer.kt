package com.example.ime.lang

/**
 * Handles real-time input composition for non-spacing and phonetic world scripts:
 * - Hangul 2-Set Jamo -> Syllable automaton (Choseong + Jungseong + Jongseong)
 * - Japanese Romaji -> Hiragana / Katakana live stream + word suggestions
 * - Chinese Pinyin -> Hanzi candidate generation
 */
object ScriptInputComposer {

    // === 1. HANGUL 2-SET AUTOMATON ===
    private val CHOSEONG = listOf(
        'ㄱ', 'ㄲ', 'ㄴ', 'ㄷ', 'ㄸ', 'ㄹ', 'ㅁ', 'ㅂ', 'ㅃ', 'ㅅ',
        'ㅆ', 'ㅇ', 'ㅈ', 'ㅉ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    )
    private val JUNGSEONG = listOf(
        'ㅏ', 'ㅐ', 'ㅑ', 'ㅒ', 'ㅓ', 'ㅔ', 'ㅕ', 'ㅖ', 'ㅗ', 'ㅘ',
        'ㅙ', 'ㅚ', 'ㅛ', 'ㅜ', 'ㅝ', 'ㅞ', 'ㅟ', 'ㅠ', 'ㅡ', 'ㅢ', 'ㅣ'
    )
    private val JONGSEONG = listOf(
        '\u0000', 'ㄱ', 'ㄲ', 'ㄳ', 'ㄴ', 'ㄵ', 'ㄶ', 'ㄷ', 'ㄹ', 'ㄺ',
        'ㄻ', 'ㄼ', 'ㄽ', 'ㄾ', 'ㄿ', 'ㅀ', 'ㅁ', 'ㅂ', 'ㅄ', 'ㅅ',
        'ㅆ', 'ㅇ', 'ㅈ', 'ㅊ', 'ㅋ', 'ㅌ', 'ㅍ', 'ㅎ'
    )

    private val COMPOUND_VOWELS = mapOf(
        Pair('ㅗ', 'ㅏ') to 'ㅘ', Pair('ㅗ', 'ㅐ') to 'ㅙ', Pair('ㅗ', 'ㅣ') to 'ㅚ',
        Pair('ㅜ', 'ㅓ') to 'ㅝ', Pair('ㅜ', 'ㅔ') to 'ㅞ', Pair('ㅜ', 'ㅣ') to 'ㅟ',
        Pair('ㅡ', 'ㅣ') to 'ㅢ'
    )

    private val COMPOUND_FINALS = mapOf(
        Pair('ㄱ', 'ㅅ') to 'ㄳ', Pair('ㄴ', 'ㅈ') to 'ㄵ', Pair('ㄴ', 'ㅎ') to 'ㄶ',
        Pair('ㄹ', 'ㄱ') to 'ㄺ', Pair('ㄹ', 'ㅁ') to 'ㄻ', Pair('ㄹ', 'ㅂ') to 'ㄼ',
        Pair('ㄹ', 'ㅅ') to 'ㄽ', Pair('ㄹ', 'ㅌ') to 'ㄾ', Pair('ㄹ', 'ㅍ') to 'ㄿ',
        Pair('ㄹ', 'ㅎ') to 'ㅀ', Pair('ㅂ', 'ㅅ') to 'ㅄ'
    )

    private val SPLIT_FINALS = COMPOUND_FINALS.entries.associate { it.value to it.key }
    private val SPLIT_VOWELS = COMPOUND_VOWELS.entries.associate { it.value to it.key }

    fun isHangulSyllable(ch: Char): Boolean = ch.code in 0xAC00..0xD7A3

    fun isHangulJamo(ch: Char): Boolean = ch in CHOSEONG || ch in JUNGSEONG

    fun composeHangul(trailingChar: Char?, jamoChar: Char): Pair<Int, String> {
        if (trailingChar == null) return 0 to jamoChar.toString()
        val isVowel = jamoChar in JUNGSEONG
        val isCons = jamoChar in CHOSEONG

        if (trailingChar in CHOSEONG && isVowel) {
            val l = CHOSEONG.indexOf(trailingChar)
            val v = JUNGSEONG.indexOf(jamoChar)
            val syllable = (0xAC00 + (l * 21 + v) * 28).toChar()
            return 1 to syllable.toString()
        }

        if (isHangulSyllable(trailingChar)) {
            val code = trailingChar.code - 0xAC00
            val l = code / (21 * 28)
            val v = (code % (21 * 28)) / 28
            val t = code % 28

            if (t == 0) {
                if (isVowel) {
                    val combinedVowel = COMPOUND_VOWELS[JUNGSEONG[v] to jamoChar]
                    if (combinedVowel != null) {
                        val nv = JUNGSEONG.indexOf(combinedVowel)
                        val updated = (0xAC00 + (l * 21 + nv) * 28).toChar()
                        return 1 to updated.toString()
                    }
                    return 0 to jamoChar.toString()
                }
                if (isCons) {
                    val finalIdx = JONGSEONG.indexOf(jamoChar)
                    if (finalIdx > 0) {
                        val updated = (0xAC00 + (l * 21 + v) * 28 + finalIdx).toChar()
                        return 1 to updated.toString()
                    }
                }
            } else {
                val existingFinal = JONGSEONG[t]
                if (isVowel) {
                    val split = SPLIT_FINALS[existingFinal]
                    val (stayFinalIdx, nextInitialChar) = if (split != null) {
                        JONGSEONG.indexOf(split.first) to split.second
                    } else {
                        0 to existingFinal
                    }
                    val trimmedPrev = (0xAC00 + (l * 21 + v) * 28 + stayFinalIdx).toChar()
                    val nl = CHOSEONG.indexOf(nextInitialChar)
                    val nv = JUNGSEONG.indexOf(jamoChar)
                    if (nl >= 0 && nv >= 0) {
                        val nextSyl = (0xAC00 + (nl * 21 + nv) * 28).toChar()
                        return 1 to "$trimmedPrev$nextSyl"
                    }
                } else if (isCons) {
                    val compound = COMPOUND_FINALS[existingFinal to jamoChar]
                    if (compound != null) {
                        val nt = JONGSEONG.indexOf(compound)
                        if (nt > 0) {
                            val updated = (0xAC00 + (l * 21 + v) * 28 + nt).toChar()
                            return 1 to updated.toString()
                        }
                    }
                }
            }
        }
        return 0 to jamoChar.toString()
    }

    fun backspaceHangulSyllable(ch: Char): Char? {
        if (!isHangulSyllable(ch)) return null
        val code = ch.code - 0xAC00
        val l = code / (21 * 28)
        val v = (code % (21 * 28)) / 28
        val t = code % 28
        if (t != 0) {
            val existingFinal = JONGSEONG[t]
            val split = SPLIT_FINALS[existingFinal]
            val nt = if (split != null) JONGSEONG.indexOf(split.first) else 0
            return (0xAC00 + (l * 21 + v) * 28 + nt).toChar()
        }
        val currentVowel = JUNGSEONG[v]
        val splitVowel = SPLIT_VOWELS[currentVowel]
        if (splitVowel != null) {
            val nv = JUNGSEONG.indexOf(splitVowel.first)
            return (0xAC00 + (l * 21 + nv) * 28).toChar()
        }
        return CHOSEONG[l]
    }

    // === 2. ROMAJI -> HIRAGANA CONVERTER ===
    private val romajiTable = linkedMapOf(
        "kya" to "きゃ", "kyu" to "きゅ", "kyo" to "きょ",
        "sha" to "しゃ", "shu" to "しゅ", "sho" to "しょ",
        "cha" to "ちゃ", "chu" to "ちゅ", "cho" to "ちょ",
        "nya" to "にゃ", "nyu" to "にゅ", "nyo" to "にょ",
        "hya" to "ひゃ", "hyu" to "ひゅ", "hyo" to "ひょ",
        "mya" to "みゃ", "myu" to "みゅ", "myo" to "みょ",
        "rya" to "りゃ", "ryu" to "りゅ", "ryo" to "りょ",
        "gya" to "ぎゃ", "gyu" to "ぎゅ", "gyo" to "ぎょ",
        "ja" to "じゃ", "ju" to "じゅ", "jo" to "じょ",
        "shi" to "し", "chi" to "ち", "tsu" to "つ", "fu" to "ふ",
        "ka" to "か", "ki" to "き", "ku" to "く", "ke" to "け", "ko" to "こ",
        "sa" to "さ", "su" to "す", "se" to "せ", "so" to "そ",
        "ta" to "た", "ti" to "ち", "te" to "て", "to" to "と",
        "na" to "な", "ni" to "に", "nu" to "ぬ", "ne" to "ね", "no" to "の",
        "ha" to "は", "hi" to "ひ", "he" to "へ", "ho" to "ほ",
        "ma" to "ま", "mi" to "み", "mu" to "む", "me" to "め", "mo" to "も",
        "ya" to "や", "yu" to "ゆ", "yo" to "よ",
        "ra" to "ら", "ri" to "り", "ru" to "る", "re" to "れ", "ro" to "ろ",
        "wa" to "わ", "wo" to "を", "nn" to "ん",
        "ga" to "が", "gi" to "ぎ", "gu" to "ぐ", "ge" to "げ", "go" to "ご",
        "za" to "ざ", "ji" to "じ", "zu" to "ず", "ze" to "ぜ", "zo" to "ぞ",
        "da" to "だ", "de" to "で", "do" to "ど",
        "ba" to "ば", "bi" to "び", "bu" to "ぶ", "be" to "べ", "bo" to "ぼ",
        "pa" to "ぱ", "pi" to "ぴ", "pu" to "ぷ", "pe" to "ぺ", "po" to "ぽ",
        "a" to "あ", "i" to "い", "u" to "う", "e" to "え", "o" to "お"
    )

    private val kanaLexicon = mapOf(
        "kon" to listOf("こんにちは", "こんばんは", "今"),
        "ari" to listOf("ありがとう", "ありがとうございます"),
        "on" to listOf("音楽", "おんがく", "音声"),
        "to" to listOf("東京", "ともだち"),
        "oha" to listOf("おはよう", "おはようございます"),
        "su" to listOf("好き", "素晴らしい"),
        "ki" to listOf("曲", "聴く", "綺麗")
    )

    fun convertRomajiToKana(input: String): String {
        val src = input.lowercase()
        val out = StringBuilder()
        var idx = 0
        while (idx < src.length) {
            if (idx + 1 < src.length && src[idx] == src[idx + 1] && src[idx] !in "aeioun") {
                out.append('っ')
                idx++
                continue
            }
            var matched = false
            for (len in 3 downTo 1) {
                if (idx + len <= src.length) {
                    val sub = src.substring(idx, idx + len)
                    val kana = romajiTable[sub]
                    if (kana != null) {
                        out.append(kana)
                        idx += len
                        matched = true
                        break
                    }
                }
            }
            if (!matched) {
                if (src[idx] == 'n' && idx + 1 < src.length && src[idx + 1] !in "aeiouy") {
                    out.append('ん')
                } else {
                    out.append(src[idx])
                }
                idx++
            }
        }
        return out.toString()
    }

    fun getKanaCandidates(romaji: String): List<String> {
        val clean = romaji.lowercase().trim()
        if (clean.isEmpty()) return emptyList()
        val liveKana = convertRomajiToKana(clean)
        val extra = kanaLexicon.entries
            .filter { clean.startsWith(it.key) || it.key.startsWith(clean) }
            .flatMap { it.value }
        return (listOf(liveKana) + extra).distinct().take(3)
    }

    // === 3. PINYIN -> HANZI CANDIDATES ===
    private val pinyinLexicon: LinkedHashMap<String, List<String>> = linkedMapOf(
        "ni" to listOf("你", "你好", "泥"),
        "nihao" to listOf("你好", "您好"),
        "hao" to listOf("好", "号", "好的"),
        "wo" to listOf("我", "我们", "卧"),
        "women" to listOf("我们", "我门"),
        "ta" to listOf("他", "她", "它"),
        "xie" to listOf("谢谢", "写", "些"),
        "xiexie" to listOf("谢谢", "感谢"),
        "yin" to listOf("音乐", "音", "音频"),
        "yinyue" to listOf("音乐", "音悦"),
        "yue" to listOf("月", "乐", "音乐"),
        "ge" to listOf("歌", "歌曲", "个"),
        "gequ" to listOf("歌曲", "歌区"),
        "ting" to listOf("听", "停", "挺"),
        "ai" to listOf("爱", "爱好", "哎"),
        "zhong" to listOf("中国", "中文", "中"),
        "zhongwen" to listOf("中文", "中问"),
        "bo" to listOf("播放", "播放器", "波"),
        "bofang" to listOf("播放", "播放器"),
        "shi" to listOf("是", "时", "视频"),
        "shipin" to listOf("视频", "食品"),
        "zao" to listOf("早上好", "早", "早安"),
        "wan" to listOf("晚上好", "晚安", "玩"),
        "mei" to listOf("没关系", "美", "每"),
        "shiye" to listOf("事业"),
        "de" to listOf("的", "得", "地"),
        "le" to listOf("了", "乐"),
        "ma" to listOf("吗", "嘛", "妈"),
        "bu" to listOf("不", "不是", "步")
    )

    fun getPinyinCandidates(pinyin: String): List<String> {
        val clean = pinyin.lowercase().trim()
        if (clean.isEmpty()) return emptyList()
        val exact = pinyinLexicon[clean].orEmpty()
        val prefixMatches = pinyinLexicon.entries
            .filter { it.key != clean && it.key.startsWith(clean) }
            .flatMap { it.value }
        return (exact + prefixMatches + listOf(clean)).distinct().take(3)
    }
}
