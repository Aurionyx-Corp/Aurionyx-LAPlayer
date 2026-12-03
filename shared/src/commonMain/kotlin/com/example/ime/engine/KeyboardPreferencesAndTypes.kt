package com.example.ime.engine

enum class OneHandedSide(val id: String) {
    OFF("off"),
    LEFT("left"),
    RIGHT("right");

    companion object {
        fun fromId(id: String): OneHandedSide =
            entries.firstOrNull { it.id == id } ?: OFF
    }
}

enum class KeyboardToolbarPanel {
    PREDICTIONS,
    CLIPBOARD,
    CURSOR_EDIT,
    EMOJI,
    TRANSLATOR
}

enum class KeyboardNoticeAction {
    RETRY_VOICE,
    OPEN_MIC_PERMISSION,
    RETRY_TRANSLATE,
    USE_LOCAL_TRANSLATOR
}

data class KeyboardNotice(
    val message: String,
    val action: KeyboardNoticeAction? = null,
    val isError: Boolean = false
)

data class KeyboardErgonomicsConfig(
    val heightScale: Float = 1.0f,
    val oneHandedSide: OneHandedSide = OneHandedSide.OFF,
    val numberRowEnabled: Boolean = false,
    val keyPetalEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val soundClickEnabled: Boolean = false,
    val autocorrectEnabled: Boolean = true,
    val swipeTypingEnabled: Boolean = true,
    val activeLanguageIds: List<String> = listOf("en", "pl", "ru"),
    val advancedModeEnabled: Boolean = false,
    val clipboardHistoryEnabled: Boolean = true
)

data class EmojiItem(
    val glyph: String,
    val keywords: String
)

enum class EmojiCategory(val id: String, val iconGlyph: String, val labelEn: String, val labelRu: String) {
    RECENT("recent", "🕒", "Recent", "Недавние"),
    SMILEYS("smileys", "😊", "Smileys", "Смайлы"),
    MUSIC("music", "🎧", "Audio", "Музыка"),
    HEARTS("hearts", "✨", "Vibe", "Символы"),
    GESTURES("gestures", "👍", "Hands", "Жесты"),
    OBJECTS("objects", "⌨️", "Tech", "Техника"),
    KAOMOJI("kaomoji", "(✧ω✧)", "Kaomoji", "Каомодзи")
}

object EmojiKaomojiCatalog {
    val emojisByCategory: Map<EmojiCategory, List<EmojiItem>> = mapOf(
        EmojiCategory.SMILEYS to listOf(
            EmojiItem("😊", "smile happy blush"),
            EmojiItem("😂", "laugh lol joy"),
            EmojiItem("🥰", "love heart smile"),
            EmojiItem("😎", "cool sunglasses"),
            EmojiItem("🤩", "star amazed wow"),
            EmojiItem("🥳", "party celebrate"),
            EmojiItem("🤔", "think hmm"),
            EmojiItem("😉", "wink"),
            EmojiItem("😌", "calm chill peace"),
            EmojiItem("🥹", "touched happy"),
            EmojiItem("😴", "sleep chill"),
            EmojiItem("🤯", "mind blown")
        ),
        EmojiCategory.MUSIC to listOf(
            EmojiItem("🎧", "headphones music listen audio"),
            EmojiItem("🎵", "music note song"),
            EmojiItem("🎶", "notes melody music"),
            EmojiItem("🎙️", "mic microphone voice"),
            EmojiItem("🎹", "piano synth keys"),
            EmojiItem("🎸", "guitar rock"),
            EmojiItem("🥁", "drums beat"),
            EmojiItem("📻", "radio stream"),
            EmojiItem("💿", "cd album disc"),
            EmojiItem("🔊", "volume speaker loud"),
            EmojiItem("🎬", "video film cinema"),
            EmojiItem("🎼", "score classical")
        ),
        EmojiCategory.HEARTS to listOf(
            EmojiItem("✨", "sparkle glow magic"),
            EmojiItem("🔥", "fire lit hot"),
            EmojiItem("💎", "gem crystal diamond"),
            EmojiItem("❤️", "heart love red"),
            EmojiItem("🩵", "heart cyan glass ice"),
            EmojiItem("🖤", "heart black obsidian"),
            EmojiItem("⚡", "bolt fast energy"),
            EmojiItem("🌙", "moon night"),
            EmojiItem("🌊", "wave liquid water"),
            EmojiItem("⭐", "star favorite"),
            EmojiItem("🕊️", "peace dove"),
            EmojiItem("❄️", "frost snow ice")
        ),
        EmojiCategory.GESTURES to listOf(
            EmojiItem("👍", "thumbs up ok good"),
            EmojiItem("👏", "clap applause"),
            EmojiItem("🙏", "thanks please pray"),
            EmojiItem("👌", "ok perfect"),
            EmojiItem("✌️", "peace victory"),
            EmojiItem("🤝", "handshake deal"),
            EmojiItem("💪", "strong power"),
            EmojiItem("🫶", "heart hands love"),
            EmojiItem("👋", "wave hi hello"),
            EmojiItem("🫰", "finger heart"),
            EmojiItem("☝️", "point up"),
            EmojiItem("🙌", "celebrate hands")
        ),
        EmojiCategory.OBJECTS to listOf(
            EmojiItem("⌨️", "keyboard type"),
            EmojiItem("📱", "phone mobile"),
            EmojiItem("💻", "laptop code"),
            EmojiItem("🔒", "lock secure privacy"),
            EmojiItem("🔑", "key password"),
            EmojiItem("📋", "clipboard copy"),
            EmojiItem("🌍", "world globe language"),
            EmojiItem("🗣️", "speak voice"),
            EmojiItem("💬", "chat message"),
            EmojiItem("📝", "note write text"),
            EmojiItem("⏱️", "timer clock"),
            EmojiItem("🚀", "rocket launch fast")
        ),
        EmojiCategory.KAOMOJI to listOf(
            EmojiItem("(｡•̀ᴗ-)✧", "wink star kaomoji"),
            EmojiItem("♪(´▽｀)", "music sing happy"),
            EmojiItem("(っ˘ω˘ς)", "calm sleep chill"),
            EmojiItem("(✧ω✧)", "sparkle excited"),
            EmojiItem("(╯°□°）╯", "flip energy"),
            EmojiItem("¯\\_(ツ)_/¯", "shrug dunno"),
            EmojiItem("(づ｡◕‿‿◕｡)づ", "hug love"),
            EmojiItem("(•̀ᴗ•́)و ̑̑", "cheer power"),
            EmojiItem("(¬‿¬)", "smirk"),
            EmojiItem("٩(◕‿◕｡)۶", "happy dance")
        )
    )

    fun filter(category: EmojiCategory, query: String): List<EmojiItem> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) {
            return emojisByCategory[category].orEmpty()
        }
        return emojisByCategory.values.flatten().filter {
            it.keywords.contains(clean) || it.glyph.contains(clean)
        }.distinctBy { it.glyph }
    }
}
