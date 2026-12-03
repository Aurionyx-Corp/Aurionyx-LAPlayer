package com.example.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AppLanguage
import com.example.domain.performance.DevicePerformanceTier
import com.example.domain.performance.LocalPerformanceProfile
import com.example.ime.engine.AutocorrectUndoRecord
import com.example.ime.engine.ClipboardEntry
import com.example.ime.engine.KeyboardErgonomicsConfig
import com.example.ime.engine.KeyboardNotice
import com.example.ime.engine.KeyboardNoticeAction
import com.example.ime.engine.KeyboardToolbarPanel
import com.example.ime.engine.OneHandedSide
import com.example.ime.engine.PersonalDictionaryStore
import com.example.ime.engine.PredictionCandidate
import com.example.ime.engine.PredictionResult
import com.example.ime.engine.SmartTypingLogic
import com.example.ime.lang.ScriptFamily
import com.example.ime.lang.ScriptInputComposer
import com.example.ime.lang.WorldLanguageCatalog
import com.example.presentation.components.keyboard.DiacriticPopupOverlay
import com.example.presentation.components.keyboard.DiacriticPopupState
import com.example.presentation.components.keyboard.FloatingKeyPetalOverlay
import com.example.presentation.components.keyboard.GlideTrailCanvasOverlay
import com.example.presentation.components.keyboard.KeyPetalState
import com.example.presentation.components.keyboard.KeyboardClipboardPanel
import com.example.presentation.components.keyboard.KeyboardCursorEditPanel
import com.example.presentation.components.keyboard.KeyboardEmojiPanel
import com.example.presentation.components.keyboard.PredictionCandidatesStrip
import com.example.presentation.localization.AppStrings
import com.example.presentation.platform.platformIsTestRuntime
import com.example.presentation.platform.platformNavigationBarsPadding
import com.example.presentation.platform.rememberPlatformKeyClickFeedback
import com.example.presentation.theme.LocalLiquidColors
import com.example.util.currentTimeMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class KeyboardLayoutMode(val code: String, val displayLabel: String) {
    EN("EN", "English"),
    PL("PL", "Polski"),
    RU("RU", "Русский"),
    BE("BE", "Беларуская"),
    UK("UK", "Українська"),
    KK("KK", "Қазақша"),
    BG("BG", "Български");

    fun next(): KeyboardLayoutMode {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }
}

sealed interface KeyboardVoiceState {
    data object Idle : KeyboardVoiceState
    data class Listening(val amplitude: Float = 0f) : KeyboardVoiceState
    data object Transcribing : KeyboardVoiceState
}

data class KeyboardTranslatorUiState(
    val isExpanded: Boolean = false,
    val sourceLanguage: AppLanguage = AppLanguage.ENGLISH,
    val targetLanguage: AppLanguage = AppLanguage.RUSSIAN,
    val isTranslating: Boolean = false,
    val previewText: String = "",
    val noticeText: String? = null,
    val notice: KeyboardNotice? = null
)

fun defaultKeyboardLayoutFor(language: AppLanguage): KeyboardLayoutMode = when (language) {
    AppLanguage.RUSSIAN -> KeyboardLayoutMode.RU
    AppLanguage.BELARUSIAN -> KeyboardLayoutMode.BE
    AppLanguage.UKRAINIAN -> KeyboardLayoutMode.UK
    AppLanguage.POLISH -> KeyboardLayoutMode.PL
    AppLanguage.KAZAKH -> KeyboardLayoutMode.KK
    AppLanguage.BULGARIAN -> KeyboardLayoutMode.BG
    AppLanguage.ENGLISH, AppLanguage.CHINESE -> KeyboardLayoutMode.EN
}

fun keyboardLayoutToAppLanguage(layout: KeyboardLayoutMode): AppLanguage = when (layout) {
    KeyboardLayoutMode.EN -> AppLanguage.ENGLISH
    KeyboardLayoutMode.PL -> AppLanguage.POLISH
    KeyboardLayoutMode.RU -> AppLanguage.RUSSIAN
    KeyboardLayoutMode.BE -> AppLanguage.BELARUSIAN
    KeyboardLayoutMode.UK -> AppLanguage.UKRAINIAN
    KeyboardLayoutMode.KK -> AppLanguage.KAZAKH
    KeyboardLayoutMode.BG -> AppLanguage.BULGARIAN
}

fun defaultLanguageIdFor(layout: KeyboardLayoutMode, appLang: AppLanguage? = null): String {
    if (appLang == AppLanguage.CHINESE) return "zh"
    return when (layout) {
        KeyboardLayoutMode.EN -> "en"
        KeyboardLayoutMode.PL -> "pl"
        KeyboardLayoutMode.RU -> "ru"
        KeyboardLayoutMode.BE -> "be"
        KeyboardLayoutMode.UK -> "uk"
        KeyboardLayoutMode.KK -> "kk"
        KeyboardLayoutMode.BG -> "bg"
    }
}

fun layoutModeForWorldId(languageId: String): KeyboardLayoutMode = when (languageId) {
    "pl" -> KeyboardLayoutMode.PL
    "ru" -> KeyboardLayoutMode.RU
    "be" -> KeyboardLayoutMode.BE
    "uk" -> KeyboardLayoutMode.UK
    "kk" -> KeyboardLayoutMode.KK
    "bg" -> KeyboardLayoutMode.BG
    else -> KeyboardLayoutMode.EN
}

@Stable
class HarmonyKeyboardController(initialLayout: KeyboardLayoutMode) {
    var isVisible by mutableStateOf(false)
        private set

    var activeFieldKey by mutableStateOf<String?>(null)
        private set

    var layoutMode by mutableStateOf(initialLayout)
        private set

    var activeLanguageId by mutableStateOf(defaultLanguageIdFor(initialLayout))
        private set

    var activeLanguageIds by mutableStateOf(listOf("en", "pl", "ru"))
        private set

    var isShiftOn by mutableStateOf(false)
        private set

    var isSymbolsMode by mutableStateOf(false)
        private set

    var actionLabel by mutableStateOf("")
        private set

    var numericOnly by mutableStateOf(false)
        private set

    var isPrivateField by mutableStateOf(false)
        private set

    var currentFieldText by mutableStateOf("")
        private set

    var cursorIndex by mutableIntStateOf(0)
        private set

    var undoRecord by mutableStateOf<AutocorrectUndoRecord?>(null)
        private set

    var ergonomics by mutableStateOf(KeyboardErgonomicsConfig())
        private set

    var typewriterAnimationEnabled by mutableStateOf(true)
        private set

    var imeTranslateSourceCode by mutableStateOf(AppLanguage.ENGLISH.code)
        private set

    var imeTranslateTargetCode by mutableStateOf(AppLanguage.RUSSIAN.code)
        private set

    var imeRecentEmojis by mutableStateOf<List<String>>(emptyList())
        private set

    private var onValueChange: ((String) -> Unit)? = null
    private var onDone: (() -> Unit)? = null
    private var clearFocusCallback: (() -> Unit)? = null
    private var lastDismissedFieldKey: String? = null
    private var lastDismissedTimeMs: Long = 0L
    private var lastSpaceTimeMs: Long = 0L

    fun syncWithAppLanguage(language: AppLanguage) {
        layoutMode = defaultKeyboardLayoutFor(language)
        activeLanguageId = defaultLanguageIdFor(layoutMode, language)
    }

    fun syncErgonomicsConfig(
        config: KeyboardErgonomicsConfig,
        typewriterEnabled: Boolean,
        translateSourceCode: String,
        translateTargetCode: String,
        recentEmojis: List<String>
    ) {
        activeLanguageIds = config.activeLanguageIds
        typewriterAnimationEnabled = typewriterEnabled
        imeTranslateSourceCode = translateSourceCode
        imeTranslateTargetCode = translateTargetCode
        imeRecentEmojis = recentEmojis
        ergonomics = config
        if (activeLanguageId !in config.activeLanguageIds && config.activeLanguageIds.isNotEmpty()) {
            activeLanguageId = config.activeLanguageIds.first()
            layoutMode = layoutModeForWorldId(activeLanguageId)
        }
    }

    fun attachClearFocus(callback: () -> Unit) {
        clearFocusCallback = callback
    }

    fun attachField(
        fieldKey: String,
        value: String,
        onValueChange: (String) -> Unit,
        actionLabel: String,
        numericOnly: Boolean,
        isPrivateField: Boolean = false,
        onDone: (() -> Unit)?
    ) {
        val elapsedSinceDismiss = currentTimeMillis() - lastDismissedTimeMs
        if (fieldKey == lastDismissedFieldKey && elapsedSinceDismiss in 0L..250L) {
            return
        }
        lastDismissedFieldKey = null
        activeFieldKey = fieldKey
        this.currentFieldText = value
        this.cursorIndex = value.length
        this.onValueChange = onValueChange
        this.actionLabel = actionLabel
        this.numericOnly = numericOnly
        this.isPrivateField = isPrivateField
        this.isSymbolsMode = numericOnly
        this.onDone = onDone
        this.undoRecord = null
        this.isVisible = true
    }

    fun syncField(
        fieldKey: String,
        value: String,
        onValueChange: (String) -> Unit,
        actionLabel: String,
        numericOnly: Boolean,
        isPrivateField: Boolean = false,
        onDone: (() -> Unit)?
    ) {
        if (activeFieldKey == fieldKey) {
            this.currentFieldText = value
            this.cursorIndex = cursorIndex.coerceIn(0, value.length)
            this.onValueChange = onValueChange
            this.actionLabel = actionLabel
            this.numericOnly = numericOnly
            this.isPrivateField = isPrivateField
            this.onDone = onDone
        }
    }

    fun reopenIfFocused(fieldKey: String) {
        if (activeFieldKey == fieldKey && !isVisible) {
            lastDismissedFieldKey = null
            isVisible = true
        }
    }

    fun selectLanguageId(languageId: String) {
        isSymbolsMode = false
        activeLanguageId = languageId
        layoutMode = layoutModeForWorldId(languageId)
    }

    fun cycleLayout(step: Int = 1) {
        isSymbolsMode = false
        val trio = activeLanguageIds.distinct()
        if (trio.size > 1 && activeLanguageId in trio) {
            val cur = trio.indexOf(activeLanguageId)
            val nextIdx = ((cur + step) % trio.size + trio.size) % trio.size
            selectLanguageId(trio[nextIdx])
        } else {
            layoutMode = layoutMode.next()
            activeLanguageId = defaultLanguageIdFor(layoutMode)
        }
    }

    fun toggleShift() {
        isShiftOn = !isShiftOn
    }

    fun toggleSymbols() {
        isSymbolsMode = !isSymbolsMode
    }

    fun updateOneHandedSide(side: OneHandedSide) {
        ergonomics = ergonomics.copy(oneHandedSide = side)
    }

    fun inputCharacter(rawChar: String) {
        val spec = WorldLanguageCatalog.get(activeLanguageId)
        val safeCursor = cursorIndex.coerceIn(0, currentFieldText.length)
        val prefix = currentFieldText.substring(0, safeCursor)
        val suffix = currentFieldText.substring(safeCursor)
        undoRecord = null

        if (spec.scriptFamily == ScriptFamily.HANGUL && rawChar.length == 1 && ScriptInputComposer.isHangulJamo(rawChar[0])) {
            val trailing = prefix.lastOrNull()
            val (replaceCount, append) = ScriptInputComposer.composeHangul(trailing, rawChar[0])
            val trimmedPrefix = if (replaceCount > 0) prefix.dropLast(replaceCount) else prefix
            val updated = trimmedPrefix + append + suffix
            currentFieldText = updated
            cursorIndex = trimmedPrefix.length + append.length
            onValueChange?.invoke(updated)
            return
        }

        val (deleteCount, sanitizedChar) = SmartTypingLogic.applySmartPunctuation(prefix, rawChar)
        val effectivePrefix = if (deleteCount > 0) prefix.dropLast(deleteCount) else prefix
        val text = if (isShiftOn && !isSymbolsMode) sanitizedChar.uppercase() else sanitizedChar
        val updated = effectivePrefix + text + suffix
        currentFieldText = updated
        cursorIndex = effectivePrefix.length + text.length
        onValueChange?.invoke(updated)
        if (isShiftOn && !isSymbolsMode) {
            isShiftOn = false
        }
    }

    fun applyPredictionCandidate(
        candidate: PredictionCandidate,
        personalDict: PersonalDictionaryStore
    ) {
        val safeCursor = cursorIndex.coerceIn(0, currentFieldText.length)
        val prefix = currentFieldText.substring(0, safeCursor)
        val suffix = currentFieldText.substring(safeCursor)
        val token = SmartTypingLogic.extractTrailingWordToken(prefix)
        val prevWord = SmartTypingLogic.extractPreviousWord(prefix)
        val twoWordsBack = SmartTypingLogic.extractPreviousTwoWords(prefix)?.first
        val base = if (token.isNotEmpty()) prefix.dropLast(token.length) else prefix
        val needsSpace = candidate.isScriptConversion.not() && !suffix.startsWith(" ")
        val inserted = candidate.word + if (needsSpace) " " else ""
        val updated = base + inserted + suffix
        currentFieldText = updated
        cursorIndex = base.length + inserted.length
        onValueChange?.invoke(updated)
        personalDict.learnWord(candidate.word, prevWord, isPrivateField, twoWordsBack)
        undoRecord = if (token.isNotEmpty() && !token.equals(candidate.word, ignoreCase = true)) {
            AutocorrectUndoRecord(token, candidate.word, if (needsSpace) " " else "")
        } else null
    }

    fun undoLastAutocorrect(): Boolean {
        val rec = undoRecord ?: return false
        val safeCursor = cursorIndex.coerceIn(0, currentFieldText.length)
        val prefix = currentFieldText.substring(0, safeCursor)
        val suffix = currentFieldText.substring(safeCursor)
        val expected = rec.correctedToken + rec.appendedSeparator
        if (prefix.endsWith(expected)) {
            val restoredPrefix = prefix.dropLast(expected.length) + rec.originalToken + rec.appendedSeparator
            currentFieldText = restoredPrefix + suffix
            cursorIndex = restoredPrefix.length
            undoRecord = null
            onValueChange?.invoke(currentFieldText)
            return true
        }
        undoRecord = null
        return false
    }

    suspend fun inputTextWithTypewriter(
        textToInsert: String,
        replaceExisting: Boolean = false,
        animateTypewriter: Boolean = typewriterAnimationEnabled
    ) {
        val clean = textToInsert.trim()
        if (clean.isEmpty()) return
        val base = if (replaceExisting) {
            ""
        } else if (currentFieldText.isNotEmpty() && !currentFieldText.endsWith(" ")) {
            "$currentFieldText "
        } else {
            currentFieldText
        }
        if (!animateTypewriter) {
            val updated = base + clean
            currentFieldText = updated
            cursorIndex = updated.length
            onValueChange?.invoke(updated)
            return
        }
        currentFieldText = base
        cursorIndex = base.length
        onValueChange?.invoke(base)
        streamTypewriterCharacters(clean, charDelayMs = 24L) { ch ->
            val updated = currentFieldText + ch
            currentFieldText = updated
            cursorIndex = updated.length
            onValueChange?.invoke(updated)
        }
    }

    fun inputSpace(
        autocorrectPrimary: PredictionCandidate? = null,
        personalDict: PersonalDictionaryStore? = null
    ) {
        val now = currentTimeMillis()
        val safeCursor = cursorIndex.coerceIn(0, currentFieldText.length)
        val prefix = currentFieldText.substring(0, safeCursor)
        val suffix = currentFieldText.substring(safeCursor)

        if (SmartTypingLogic.shouldDoubleSpaceBecomePeriod(prefix, lastSpaceTimeMs, now)) {
            val replacedPrefix = prefix.dropLast(1) + ". "
            currentFieldText = replacedPrefix + suffix
            cursorIndex = replacedPrefix.length
            lastSpaceTimeMs = 0L
            undoRecord = null
            isShiftOn = true
            onValueChange?.invoke(currentFieldText)
            return
        }

        val token = SmartTypingLogic.extractTrailingWordToken(prefix)
        val prevWord = SmartTypingLogic.extractPreviousWord(prefix)
        val twoWordsBack = SmartTypingLogic.extractPreviousTwoWords(prefix)?.first
        val effectiveAutocorrect = if (ergonomics.autocorrectEnabled) {
            autocorrectPrimary
        } else {
            null
        }
        if (effectiveAutocorrect != null && token.isNotEmpty() &&
            !effectiveAutocorrect.word.equals(token, ignoreCase = false)
        ) {
            val base = prefix.dropLast(token.length)
            val updatedPrefix = "$base${effectiveAutocorrect.word} "
            currentFieldText = updatedPrefix + suffix
            cursorIndex = updatedPrefix.length
            undoRecord = AutocorrectUndoRecord(token, effectiveAutocorrect.word, " ")
            lastSpaceTimeMs = now
            personalDict?.learnWord(effectiveAutocorrect.word, prevWord, isPrivateField, twoWordsBack)
            onValueChange?.invoke(currentFieldText)
            return
        }

        if (token.isNotEmpty() && ergonomics.advancedModeEnabled) {
            personalDict?.learnWord(token, prevWord, isPrivateField, twoWordsBack)
        }
        val updatedPrefix = "$prefix "
        currentFieldText = updatedPrefix + suffix
        cursorIndex = updatedPrefix.length
        lastSpaceTimeMs = now
        undoRecord = null
        onValueChange?.invoke(currentFieldText)
    }

    fun moveCursorHorizontal(delta: Int) {
        if (currentFieldText.isEmpty()) {
            cursorIndex = 0
            return
        }
        cursorIndex = (cursorIndex + delta).coerceIn(0, currentFieldText.length)
    }

    fun insertPlainText(text: String) {
        if (text.isEmpty()) return
        val safeCursor = cursorIndex.coerceIn(0, currentFieldText.length)
        val prefix = currentFieldText.substring(0, safeCursor)
        val suffix = currentFieldText.substring(safeCursor)
        val updated = prefix + text + suffix
        currentFieldText = updated
        cursorIndex = prefix.length + text.length
        onValueChange?.invoke(updated)
    }

    fun backspace() {
        if (undoLastAutocorrect()) return
        val safeCursor = cursorIndex.coerceIn(0, currentFieldText.length)
        if (safeCursor <= 0) return
        val prefix = currentFieldText.substring(0, safeCursor)
        val suffix = currentFieldText.substring(safeCursor)

        val spec = WorldLanguageCatalog.get(activeLanguageId)
        val trailing = prefix.lastOrNull()
        if (spec.scriptFamily == ScriptFamily.HANGUL && trailing != null && ScriptInputComposer.isHangulSyllable(trailing)) {
            val decomposed = ScriptInputComposer.backspaceHangulSyllable(trailing)
            val nextPrefix = if (decomposed != null) prefix.dropLast(1) + decomposed else prefix.dropLast(1)
            currentFieldText = nextPrefix + suffix
            cursorIndex = nextPrefix.length
            onValueChange?.invoke(currentFieldText)
            return
        }

        val nextPrefix = prefix.dropLast(1)
        currentFieldText = nextPrefix + suffix
        cursorIndex = nextPrefix.length
        onValueChange?.invoke(currentFieldText)
    }

    fun deleteWordsBeforeCursor(wordCount: Int): Int {
        if (wordCount <= 0) return 0
        val safeCursor = cursorIndex.coerceIn(0, currentFieldText.length)
        if (safeCursor <= 0) return 0
        val prefix = currentFieldText.substring(0, safeCursor)
        val suffix = currentFieldText.substring(safeCursor)
        val deleteLen = SmartTypingLogic.computeWordDeleteLength(prefix, wordCount)
        if (deleteLen <= 0) return 0
        val nextPrefix = prefix.dropLast(deleteLen)
        undoRecord = null
        currentFieldText = nextPrefix + suffix
        cursorIndex = nextPrefix.length
        onValueChange?.invoke(currentFieldText)
        return deleteLen
    }

    fun clearAllText() {
        currentFieldText = ""
        cursorIndex = 0
        undoRecord = null
        onValueChange?.invoke("")
    }

    fun submit() {
        onDone?.invoke()
        dismiss()
    }

    fun dismiss() {
        lastDismissedFieldKey = activeFieldKey
        lastDismissedTimeMs = currentTimeMillis()
        isVisible = false
        clearFocusCallback?.invoke()
    }
}

val LocalHarmonyKeyboardController = staticCompositionLocalOf<HarmonyKeyboardController?> { null }
val LocalHarmonyKeyboardEnabled = staticCompositionLocalOf { true }

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HarmonyKeyboardTextFieldScope(
    content: @Composable () -> Unit
) {
    val keyboardEnabled = LocalHarmonyKeyboardEnabled.current
    if (platformIsTestRuntime() || !keyboardEnabled) {
        content()
    } else {
        InterceptPlatformTextInput(
            interceptor = { _, _ ->
                awaitCancellation()
            },
            content = content
        )
    }
}

fun Modifier.harmonyKeyboardField(
    fieldKey: String,
    value: String,
    onValueChange: (String) -> Unit,
    actionLabel: String = "",
    numericOnly: Boolean = false,
    isPrivateField: Boolean = false,
    onDone: (() -> Unit)? = null
): Modifier = composed {
    val keyboardEnabled = LocalHarmonyKeyboardEnabled.current
    val controller = LocalHarmonyKeyboardController.current
    if (controller == null || !keyboardEnabled) return@composed this

    SideEffect {
        controller.syncField(
            fieldKey = fieldKey,
            value = value,
            onValueChange = onValueChange,
            actionLabel = actionLabel,
            numericOnly = numericOnly,
            isPrivateField = isPrivateField,
            onDone = onDone
        )
    }

    this
        .onFocusChanged { focusState ->
            if (focusState.isFocused) {
                controller.attachField(
                    fieldKey = fieldKey,
                    value = value,
                    onValueChange = onValueChange,
                    actionLabel = actionLabel,
                    numericOnly = numericOnly,
                    isPrivateField = isPrivateField,
                    onDone = onDone
                )
            }
        }
        .pointerInput(fieldKey) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                controller.reopenIfFocused(fieldKey)
            }
        }
}

/**
 * Shared HarmonyOS + Apple iOS frosted-glass keyboard console (ALKeyboard — Aurionyx Liquid Keyboard)
 * rendered identically across Android overlays, ALKeyboardService, and Windows Desktop.
 */
@Composable
fun MatteGlassKeyboardConsole(
    layoutMode: KeyboardLayoutMode,
    isShiftOn: Boolean,
    isSymbolsMode: Boolean,
    actionLabel: String,
    strings: AppStrings,
    voiceState: KeyboardVoiceState,
    translatorState: KeyboardTranslatorUiState,
    showImeSwitchButton: Boolean,
    onCharKey: (String) -> Unit,
    onSpace: () -> Unit,
    onBackspace: () -> Unit,
    onToggleShift: () -> Unit,
    onToggleSymbols: () -> Unit,
    onCycleLayout: () -> Unit,
    onSubmit: () -> Unit,
    onCollapse: () -> Unit,
    onSwitchSystemIme: () -> Unit,
    onMicClick: () -> Unit,
    onToggleTranslator: () -> Unit,
    onSelectSourceLanguage: (AppLanguage) -> Unit,
    onSelectTargetLanguage: (AppLanguage) -> Unit,
    onSwapTranslationLanguages: () -> Unit,
    onRunTranslate: () -> Unit,
    onInsertTranslation: (String) -> Unit,
    onDismissNotice: () -> Unit = {},
    modifier: Modifier = Modifier,
    languageId: String = defaultLanguageIdFor(layoutMode),
    activeLanguageIds: List<String> = listOf("en", "pl", "ru"),
    ergonomics: KeyboardErgonomicsConfig = KeyboardErgonomicsConfig(),
    predictionResult: PredictionResult = PredictionResult(),
    undoRecord: AutocorrectUndoRecord? = null,
    isPrivateLearningDisabled: Boolean = false,
    clipboardEntries: List<ClipboardEntry> = emptyList(),
    activePanel: KeyboardToolbarPanel = KeyboardToolbarPanel.PREDICTIONS,
    isSelectMode: Boolean = false,
    recentEmojis: List<String> = emptyList(),
    onSelectLanguageId: (String) -> Unit = {},
    onSpaceQuickFlickLanguage: (Int) -> Unit = {},
    onSpaceCursorScrub: (Int) -> Unit = {},
    onSelectPrediction: (PredictionCandidate) -> Unit = {},
    onForgetPersonalWord: (PredictionCandidate) -> Unit = {},
    onUndoAutocorrect: () -> Unit = {},
    onSwipeWordRecognized: (List<Offset>, Map<String, Offset>) -> Unit = { _, _ -> },
    onPanelChange: (KeyboardToolbarPanel) -> Unit = {},
    onOneHandedSideChange: (OneHandedSide) -> Unit = {},
    onCursorMove: (Int, Int) -> Unit = { _, _ -> },
    onEditAction: (String) -> Unit = {},
    onPasteClipboardEntry: (ClipboardEntry) -> Unit = {},
    onToggleClipboardPin: (String) -> Unit = {},
    onDeleteClipboardEntry: (String) -> Unit = {},
    onClearClipboard: () -> Unit = {},
    onEmojiUsed: (String) -> Unit = {},
    onBackspaceSwipeDeleteWords: (Int) -> Unit = {},
    onNoticeAction: (KeyboardNoticeAction) -> Unit = {}
) {
    val colors = LocalLiquidColors.current
    val perfProfile = LocalPerformanceProfile.current
    val haptics = LocalHapticFeedback.current
    val playClickSound = rememberPlatformKeyClickFeedback()
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current

    val activeSpec = remember(languageId) { WorldLanguageCatalog.get(languageId) }
    val keyHeight: Dp = (32.dp * ergonomics.heightScale).coerceIn(32.dp, 56.dp)

    val surfaceBg = if (colors.isDark) Color(0xED0D1320) else Color(0xF6F0F4FA)
    val keyBg = if (colors.isDark) Color(0x32FFFFFF) else Color(0xF2FFFFFF)
    val fnKeyBg = if (colors.isDark) Color(0x40FFFFFF) else Color(0xFFDCE4F0)
    val borderColor = Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.44f)
    val drawKeyBevel = perfProfile.tier != DevicePerformanceTier.LITE

    var containerRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var containerWidthPx by remember { mutableIntStateOf(1080) }
    val keyCenters = remember { mutableStateMapOf<String, Offset>() }
    var activePetal by remember { mutableStateOf<KeyPetalState?>(null) }
    var activeDiacriticPopup by remember { mutableStateOf<DiacriticPopupState?>(null) }
    val glidePoints = remember { mutableStateListOf<Offset>() }
    var isGliding by remember { mutableStateOf(false) }
    var showLanguagePickerMenu by remember { mutableStateOf(false) }

    val triggerFeedback: () -> Unit = remember(ergonomics.hapticsEnabled, ergonomics.soundClickEnabled, playClickSound) {
        {
            if (ergonomics.hapticsEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            if (ergonomics.soundClickEnabled) {
                playClickSound()
            }
        }
    }

    val isAdvanced = ergonomics.advancedModeEnabled
    val effectiveSwipeEnabled = isAdvanced && ergonomics.swipeTypingEnabled
    val effectiveClipboardEnabled = isAdvanced && ergonomics.clipboardHistoryEnabled
    val effectiveTranslatorExpanded = translatorState.isExpanded || activePanel == KeyboardToolbarPanel.TRANSLATOR
    val activeNotice = translatorState.notice ?: translatorState.noticeText
        ?.takeIf { it.isNotBlank() }
        ?.let { KeyboardNotice(message = it) }
    val outerAlignment = when (ergonomics.oneHandedSide) {
        OneHandedSide.LEFT -> Alignment.BottomStart
        OneHandedSide.RIGHT -> Alignment.BottomEnd
        OneHandedSide.OFF -> Alignment.BottomCenter
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                containerRootOrigin = coords.positionInRoot()
                containerWidthPx = coords.size.width
            },
        contentAlignment = outerAlignment
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            if (ergonomics.oneHandedSide == OneHandedSide.RIGHT) {
                OneHandedSideRail(
                    strings = strings,
                    fnKeyBg = fnKeyBg,
                    borderColor = borderColor,
                    onExpandFull = { onOneHandedSideChange(OneHandedSide.OFF) },
                    onFlipSide = { onOneHandedSideChange(OneHandedSide.LEFT) }
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (perfProfile.enableCardShadows) {
                            Modifier.shadow(24.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        } else {
                            Modifier
                        }
                    )
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                surfaceBg,
                                if (colors.isDark) Color(0xF6080B12) else Color(0xFCE5ECF5)
                            )
                        )
                    )
                    .border(
                        BorderStroke(1.dp, borderColor),
                        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                        }
                    }
                    .platformNavigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(
                    visible = activeNotice != null,
                    enter = expandVertically(spring(0.8f, Spring.StiffnessMediumLow)) + fadeIn(spring(0.8f, Spring.StiffnessMediumLow)),
                    exit = shrinkVertically(spring(0.8f, Spring.StiffnessMediumLow)) + fadeOut(spring(0.8f, Spring.StiffnessMediumLow))
                ) {
                    val notice = activeNotice
                    if (notice != null) {
                        val noticeBg = if (notice.isError) {
                            colors.accentPink.copy(alpha = 0.16f)
                        } else {
                            colors.primary.copy(alpha = 0.14f)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(noticeBg)
                                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("keyboard_notice_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = notice.message,
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            notice.action?.let { action ->
                                val ctaLabel = when (action) {
                                    KeyboardNoticeAction.RETRY_VOICE,
                                    KeyboardNoticeAction.RETRY_TRANSLATE -> strings.keyboardNoticeRetryLabel
                                    KeyboardNoticeAction.OPEN_MIC_PERMISSION -> strings.voiceTypingStartLabel
                                    KeyboardNoticeAction.USE_LOCAL_TRANSLATOR -> strings.keyboardNoticeLocalModeLabel
                                }
                                Box(
                                    modifier = Modifier
                                        .height(32.dp)
                                        .harmonyElasticPress(pressedScale = 0.95f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.primary.copy(alpha = 0.24f))
                                        .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                        .clickable { onNoticeAction(action) }
                                        .padding(horizontal = 10.dp)
                                        .testTag("keyboard_notice_action_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = ctaLabel,
                                        color = colors.primary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                            IconButton(onClick = onDismissNotice, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("keyboard_utility_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            val micPulseScale by animateFloatAsState(
                                targetValue = when (voiceState) {
                                    is KeyboardVoiceState.Listening -> 1.0f + (voiceState.amplitude.coerceIn(0f, 1f) * 0.12f)
                                    else -> 1.0f
                                },
                                animationSpec = spring(0.8f, Spring.StiffnessMediumLow),
                                label = "kb_mic_pulse"
                            )
                            val isRecordingNow = voiceState is KeyboardVoiceState.Listening
                            val isTranscribingNow = voiceState is KeyboardVoiceState.Transcribing

                            val micInteraction = remember { MutableInteractionSource() }
                            Row(
                                modifier = Modifier
                                    .height(40.dp)
                                    .graphicsLayer {
                                        scaleX = micPulseScale
                                        scaleY = micPulseScale
                                    }
                                    .harmonyElasticPress(
                                        interactionSource = micInteraction,
                                        enabled = !isTranscribingNow,
                                        pressedScale = 0.95f
                                    )
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isRecordingNow) colors.accentPink.copy(alpha = 0.24f) else fnKeyBg)
                                    .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                                    .clickable(
                                        interactionSource = micInteraction,
                                        indication = null,
                                        enabled = !isTranscribingNow
                                    ) {
                                        triggerFeedback()
                                        onMicClick()
                                    }
                                    .padding(horizontal = 8.dp)
                                    .testTag("keyboard_mic_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isTranscribingNow) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = colors.primary
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isRecordingNow) Icons.Default.Stop else Icons.Default.Mic,
                                        contentDescription = strings.voiceTypingStartLabel,
                                        tint = if (isRecordingNow) colors.accentPink else colors.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = when (voiceState) {
                                        KeyboardVoiceState.Idle -> strings.voiceTypingStartLabel
                                        is KeyboardVoiceState.Listening -> strings.voiceTypingListeningLabel
                                        KeyboardVoiceState.Transcribing -> strings.voiceTypingTranscribingLabel
                                    },
                                    color = colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .height(40.dp)
                                    .harmonyElasticPress(pressedScale = 0.95f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (effectiveTranslatorExpanded) colors.primary.copy(alpha = 0.22f) else fnKeyBg)
                                    .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                                    .clickable {
                                        triggerFeedback()
                                        onToggleTranslator()
                                    }
                                    .padding(horizontal = 8.dp)
                                    .testTag("keyboard_translate_btn"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Translate,
                                    contentDescription = strings.translateBtnLabel,
                                    tint = if (effectiveTranslatorExpanded) colors.primary else colors.textPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = strings.translateBtnLabel,
                                    color = colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (showImeSwitchButton) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .harmonyElasticPress(pressedScale = 0.95f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onSwitchSystemIme() }
                                        .testTag("keyboard_ime_switch_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = strings.imeWizardSwitchBtn,
                                        tint = colors.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .harmonyElasticPress(pressedScale = 0.95f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onCollapse() }
                                    .testTag("keyboard_collapse_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = strings.closeLabel,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (isAdvanced) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("keyboard_power_tools_bar"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (effectiveClipboardEnabled) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .harmonyElasticPress(pressedScale = 0.95f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                triggerFeedback()
                                                onPanelChange(KeyboardToolbarPanel.CLIPBOARD)
                                            }
                                            .testTag("keyboard_clipboard_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentPaste,
                                            contentDescription = strings.keyboardClipboardTitle,
                                            tint = if (activePanel == KeyboardToolbarPanel.CLIPBOARD) colors.primary else colors.textPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .harmonyElasticPress(pressedScale = 0.95f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            triggerFeedback()
                                            onPanelChange(KeyboardToolbarPanel.CURSOR_EDIT)
                                        }
                                        .testTag("keyboard_edit_pad_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.OpenWith,
                                        contentDescription = strings.keyboardEditPadTitle,
                                        tint = if (activePanel == KeyboardToolbarPanel.CURSOR_EDIT) colors.primary else colors.textPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .harmonyElasticPress(pressedScale = 0.95f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            triggerFeedback()
                                            onPanelChange(KeyboardToolbarPanel.EMOJI)
                                        }
                                        .testTag("keyboard_emoji_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.EmojiEmotions,
                                        contentDescription = strings.keyboardEmojiLabel,
                                        tint = if (activePanel == KeyboardToolbarPanel.EMOJI) colors.primary else colors.textPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .harmonyElasticPress(pressedScale = 0.95f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            triggerFeedback()
                                            val next = when (ergonomics.oneHandedSide) {
                                                OneHandedSide.OFF -> OneHandedSide.RIGHT
                                                OneHandedSide.RIGHT -> OneHandedSide.LEFT
                                                OneHandedSide.LEFT -> OneHandedSide.OFF
                                            }
                                            onOneHandedSideChange(next)
                                        }
                                        .testTag("keyboard_one_handed_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Dock,
                                        contentDescription = strings.keyboardOneHandedLabel,
                                        tint = if (ergonomics.oneHandedSide != OneHandedSide.OFF) colors.primary else colors.textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(fnKeyBg)
                                    .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${activeSpec.shortCode} • ${activeSpec.nativeName}",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (isAdvanced && activePanel == KeyboardToolbarPanel.PREDICTIONS && !effectiveTranslatorExpanded) {
                    PredictionCandidatesStrip(
                        candidates = predictionResult.slots,
                        undoRecord = undoRecord,
                        isPrivateLearningDisabled = isPrivateLearningDisabled,
                        strings = strings,
                        fnKeyBg = fnKeyBg,
                        borderColor = borderColor,
                        onSelectCandidate = {
                            triggerFeedback()
                            onSelectPrediction(it)
                        },
                        onForgetCandidate = {
                            triggerFeedback()
                            onForgetPersonalWord(it)
                        },
                        onUndoAutocorrect = {
                            triggerFeedback()
                            onUndoAutocorrect()
                        }
                    )
                }

                AnimatedVisibility(
                    visible = effectiveTranslatorExpanded,
                    enter = expandVertically(spring(0.8f, Spring.StiffnessMediumLow)) + fadeIn(spring(0.8f, Spring.StiffnessMediumLow)),
                    exit = shrinkVertically(spring(0.8f, Spring.StiffnessMediumLow)) + fadeOut(spring(0.8f, Spring.StiffnessMediumLow))
                ) {
                    KeyboardTranslatorBar(
                        state = translatorState,
                        strings = strings,
                        fnKeyBg = fnKeyBg,
                        borderColor = borderColor,
                        onSelectSource = onSelectSourceLanguage,
                        onSelectTarget = onSelectTargetLanguage,
                        onSwapLanguages = onSwapTranslationLanguages,
                        onRunTranslate = onRunTranslate,
                        onInsertTranslation = onInsertTranslation
                    )
                }

                val effectivePanel = if (isAdvanced) {
                    if (activePanel == KeyboardToolbarPanel.CLIPBOARD && !effectiveClipboardEnabled) {
                        KeyboardToolbarPanel.PREDICTIONS
                    } else {
                        activePanel
                    }
                } else if (activePanel == KeyboardToolbarPanel.TRANSLATOR) {
                    KeyboardToolbarPanel.TRANSLATOR
                } else {
                    KeyboardToolbarPanel.PREDICTIONS
                }

                when (effectivePanel) {
                    KeyboardToolbarPanel.CLIPBOARD -> {
                        KeyboardClipboardPanel(
                            entries = clipboardEntries,
                            strings = strings,
                            fnKeyBg = fnKeyBg,
                            borderColor = borderColor,
                            onPasteEntry = {
                                triggerFeedback()
                                onPasteClipboardEntry(it)
                            },
                            onTogglePin = onToggleClipboardPin,
                            onDeleteEntry = onDeleteClipboardEntry,
                            onClearUnpinned = onClearClipboard,
                            onClosePanel = { onPanelChange(KeyboardToolbarPanel.PREDICTIONS) }
                        )
                    }

                    KeyboardToolbarPanel.CURSOR_EDIT -> {
                        KeyboardCursorEditPanel(
                            isSelectMode = isSelectMode,
                            strings = strings,
                            fnKeyBg = fnKeyBg,
                            keyBg = keyBg,
                            borderColor = borderColor,
                            onToggleSelectMode = { onEditAction("toggle_select") },
                            onMoveCursorHorizontal = { dx ->
                                triggerFeedback()
                                onCursorMove(dx, 0)
                            },
                            onMoveCursorVertical = { dy ->
                                triggerFeedback()
                                onCursorMove(0, dy)
                            },
                            onSelectAll = { onEditAction("select_all") },
                            onCopy = { onEditAction("copy") },
                            onCut = { onEditAction("cut") },
                            onPaste = { onEditAction("paste") },
                            onBackspace = {
                                triggerFeedback()
                                onBackspace()
                            },
                            onClosePanel = { onPanelChange(KeyboardToolbarPanel.PREDICTIONS) }
                        )
                    }

                    KeyboardToolbarPanel.EMOJI -> {
                        KeyboardEmojiPanel(
                            strings = strings,
                            fnKeyBg = fnKeyBg,
                            keyBg = keyBg,
                            borderColor = borderColor,
                            recentEmojis = recentEmojis,
                            onSelectEmoji = { emoji ->
                                triggerFeedback()
                                onCharKey(emoji)
                                onEmojiUsed(emoji)
                            },
                            onBackspace = {
                                triggerFeedback()
                                onBackspace()
                            },
                            onClosePanel = { onPanelChange(KeyboardToolbarPanel.PREDICTIONS) }
                        )
                    }

                    KeyboardToolbarPanel.PREDICTIONS, KeyboardToolbarPanel.TRANSLATOR -> {
                        AnimatedVisibility(
                            visible = ergonomics.numberRowEnabled && !isSymbolsMode,
                            enter = expandVertically(spring(0.8f, Spring.StiffnessMediumLow)) + fadeIn(spring(0.8f, Spring.StiffnessMediumLow)),
                            exit = shrinkVertically(spring(0.8f, Spring.StiffnessMediumLow)) + fadeOut(spring(0.8f, Spring.StiffnessMediumLow))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("keyboard_number_row"),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0").forEach { digit ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp)
                                            .harmonyElasticPress(pressedScale = 0.95f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(keyBg)
                                            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                            .clickable {
                                                triggerFeedback()
                                                onCharKey(digit)
                                            }
                                            .testTag("keyboard_num_$digit"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = digit,
                                            color = colors.textPrimary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        val quickAccents = if (isSymbolsMode) emptyList() else activeSpec.quickAccents
                        if (quickAccents.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                quickAccents.forEach { ch ->
                                    val label = if (isShiftOn) ch.uppercase() else ch
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(32.dp)
                                            .harmonyElasticPress(pressedScale = 0.95f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(keyBg)
                                            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                            .clickable {
                                                triggerFeedback()
                                                onCharKey(ch)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            color = colors.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        val rowsSpec = remember(activeSpec, isSymbolsMode) {
                            if (isSymbolsMode) {
                                KeyboardRowsSpec(
                                    row1 = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
                                    row2 = listOf("@", "#", "$", "%", "&", "-", "+", "(", ")", "/"),
                                    row3 = listOf("*", "\"", "'", ":", ";", "!", "?", ".", ",")
                                )
                            } else {
                                KeyboardRowsSpec(activeSpec.row1, activeSpec.row2, activeSpec.row3)
                            }
                        }

                        val keyDirection = if (activeSpec.isRtl && !isSymbolsMode) LayoutDirection.Rtl else LayoutDirection.Ltr
                        CompositionLocalProvider(LocalLayoutDirection provides keyDirection) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pointerInput(effectiveSwipeEnabled, isSymbolsMode, activeSpec.id) {
                                        if (!effectiveSwipeEnabled || isSymbolsMode) return@pointerInput
                                        val touchSlop = viewConfig.touchSlop
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                            val startPos = down.position
                                            val startUptime = down.uptimeMillis
                                            var movedFarEnoughForSwipe = false
                                            val collected = mutableListOf(startPos)

                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (!change.pressed) break
                                                val pos = change.position
                                                collected.add(pos)
                                                val dist = hypot(pos.x - startPos.x, pos.y - startPos.y)
                                                val dt = change.uptimeMillis - startUptime
                                                if (!movedFarEnoughForSwipe && dist > touchSlop * 2.5f && dt < 340L && activeDiacriticPopup == null) {
                                                    movedFarEnoughForSwipe = true
                                                    isGliding = true
                                                    activePetal = null
                                                    glidePoints.clear()
                                                    glidePoints.addAll(collected)
                                                } else if (movedFarEnoughForSwipe) {
                                                    glidePoints.add(pos)
                                                }
                                            }
                                            if (movedFarEnoughForSwipe && glidePoints.size >= 4) {
                                                val snapshot = glidePoints.toList()
                                                onSwipeWordRecognized(snapshot, keyCenters.toMap())
                                            }
                                            isGliding = false
                                            glidePoints.clear()
                                        }
                                    },
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                KeyboardCharRow(
                                    keys = rowsSpec.row1,
                                    rowIndex = 0,
                                    uppercase = isShiftOn && !isSymbolsMode,
                                    keyHeight = keyHeight,
                                    keyBg = keyBg,
                                    borderColor = borderColor,
                                    textColor = colors.textPrimary,
                                    diacriticsMap = activeSpec.diacriticsMap,
                                    isSymbolsMode = isSymbolsMode,
                                    isGliding = isGliding,
                                    keyPetalEnabled = ergonomics.keyPetalEnabled,
                                    containerRootOrigin = containerRootOrigin,
                                    onReportKeyCenter = { label, center -> keyCenters[label] = center },
                                    onShowPetal = { if (!isGliding) activePetal = it },
                                    onHidePetal = { activePetal = null },
                                    onShowDiacritics = {
                                        activePetal = null
                                        activeDiacriticPopup = it
                                    },
                                    onUpdateDiacriticIndex = { idx ->
                                        activeDiacriticPopup = activeDiacriticPopup?.copy(highlightedIndex = idx)
                                    },
                                    onDismissDiacriticsCommit = {
                                        val popup = activeDiacriticPopup
                                        activeDiacriticPopup = null
                                        if (popup != null && popup.options.isNotEmpty()) {
                                            val chosen = popup.options[popup.highlightedIndex.coerceIn(0, popup.options.lastIndex)]
                                            triggerFeedback()
                                            onCharKey(chosen)
                                        }
                                    },
                                    onCancelDiacritics = { activeDiacriticPopup = null },
                                    onKeyPress = { ch ->
                                        if (!isGliding) {
                                            triggerFeedback()
                                            onCharKey(ch)
                                        }
                                    }
                                )

                                KeyboardCharRow(
                                    keys = rowsSpec.row2,
                                    rowIndex = 1,
                                    uppercase = isShiftOn && !isSymbolsMode,
                                    keyHeight = keyHeight,
                                    keyBg = keyBg,
                                    borderColor = borderColor,
                                    textColor = colors.textPrimary,
                                    horizontalPadding = if (rowsSpec.row2.size <= 9) 16.dp else 0.dp,
                                    diacriticsMap = activeSpec.diacriticsMap,
                                    isSymbolsMode = isSymbolsMode,
                                    isGliding = isGliding,
                                    keyPetalEnabled = ergonomics.keyPetalEnabled,
                                    containerRootOrigin = containerRootOrigin,
                                    onReportKeyCenter = { label, center -> keyCenters[label] = center },
                                    onShowPetal = { if (!isGliding) activePetal = it },
                                    onHidePetal = { activePetal = null },
                                    onShowDiacritics = {
                                        activePetal = null
                                        activeDiacriticPopup = it
                                    },
                                    onUpdateDiacriticIndex = { idx ->
                                        activeDiacriticPopup = activeDiacriticPopup?.copy(highlightedIndex = idx)
                                    },
                                    onDismissDiacriticsCommit = {
                                        val popup = activeDiacriticPopup
                                        activeDiacriticPopup = null
                                        if (popup != null && popup.options.isNotEmpty()) {
                                            val chosen = popup.options[popup.highlightedIndex.coerceIn(0, popup.options.lastIndex)]
                                            triggerFeedback()
                                            onCharKey(chosen)
                                        }
                                    },
                                    onCancelDiacritics = { activeDiacriticPopup = null },
                                    onKeyPress = { ch ->
                                        if (!isGliding) {
                                            triggerFeedback()
                                            onCharKey(ch)
                                        }
                                    }
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val shiftInteraction = remember { MutableInteractionSource() }
                                    Box(
                                        modifier = Modifier
                                            .weight(1.35f)
                                            .height(keyHeight)
                                            .harmonyElasticPress(interactionSource = shiftInteraction, pressedScale = 0.95f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isShiftOn && !isSymbolsMode) colors.primary.copy(alpha = 0.26f) else fnKeyBg)
                                            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                            .clickable(interactionSource = shiftInteraction, indication = null) {
                                                triggerFeedback()
                                                if (isSymbolsMode) onToggleSymbols() else onToggleShift()
                                            }
                                            .testTag("keyboard_shift_btn"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (isSymbolsMode) {
                                            Text(
                                                text = "ABC",
                                                color = colors.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardCapslock,
                                                contentDescription = strings.keyboardShiftLabel,
                                                tint = if (isShiftOn) colors.primary else colors.textPrimary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    rowsSpec.row3.forEach { rawKey ->
                                        val label = if (isShiftOn && !isSymbolsMode) rawKey.uppercase() else rawKey
                                        KeyboardKeyCap(
                                            label = label,
                                            rawKey = rawKey,
                                            rowIndex = 2,
                                            keyHeight = keyHeight,
                                            keyBg = keyBg,
                                            borderColor = borderColor,
                                            textColor = colors.textPrimary,
                                            diacritics = activeSpec.diacriticsMap[rawKey.lowercase()].orEmpty(),
                                            isSymbolsMode = isSymbolsMode,
                                            isGliding = isGliding,
                                            keyPetalEnabled = ergonomics.keyPetalEnabled,
                                            containerRootOrigin = containerRootOrigin,
                                            modifier = Modifier.weight(1f),
                                            onReportKeyCenter = { center -> keyCenters[rawKey.lowercase()] = center },
                                            onShowPetal = { if (!isGliding) activePetal = it },
                                            onHidePetal = { activePetal = null },
                                            onShowDiacritics = {
                                                activePetal = null
                                                activeDiacriticPopup = it
                                            },
                                            onUpdateDiacriticIndex = { idx ->
                                                activeDiacriticPopup = activeDiacriticPopup?.copy(highlightedIndex = idx)
                                            },
                                            onDismissDiacriticsCommit = {
                                                val popup = activeDiacriticPopup
                                                activeDiacriticPopup = null
                                                if (popup != null && popup.options.isNotEmpty()) {
                                                    val chosen = popup.options[popup.highlightedIndex.coerceIn(0, popup.options.lastIndex)]
                                                    triggerFeedback()
                                                    onCharKey(chosen)
                                                }
                                            },
                                            onCancelDiacritics = { activeDiacriticPopup = null },
                                            onClick = {
                                                if (!isGliding) {
                                                    triggerFeedback()
                                                    onCharKey(rawKey)
                                                }
                                            }
                                        )
                                    }

                                    BackspaceKey(
                                        keyHeight = keyHeight,
                                        keyBg = fnKeyBg,
                                        borderColor = borderColor,
                                        tint = colors.textPrimary,
                                        contentDescription = strings.keyboardBackspaceLabel,
                                        wordDeleteCountFormat = strings.keyboardWordDeleteCountFormat,
                                        drawKeyBevel = drawKeyBevel,
                                        modifier = Modifier.weight(1.35f),
                                        onTriggerFeedback = triggerFeedback,
                                        onBackspace = {
                                            triggerFeedback()
                                            onBackspace()
                                        },
                                        onSwipeDeleteWords = { count ->
                                            triggerFeedback()
                                            onBackspaceSwipeDeleteWords(count)
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val symInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .weight(1.1f)
                                    .height(keyHeight)
                                    .harmonyElasticPress(interactionSource = symInteraction, pressedScale = 0.95f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSymbolsMode) colors.primary.copy(alpha = 0.24f) else fnKeyBg)
                                    .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                    .clickable(interactionSource = symInteraction, indication = null) {
                                        triggerFeedback()
                                        onToggleSymbols()
                                    }
                                    .testTag("keyboard_symbols_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isSymbolsMode) "ABC" else "?123",
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Box(modifier = Modifier.weight(1.15f)) {
                                val globeInteraction = remember { MutableInteractionSource() }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(keyHeight)
                                        .harmonyElasticPress(interactionSource = globeInteraction, pressedScale = 0.95f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(fnKeyBg)
                                        .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                        .clickable(interactionSource = globeInteraction, indication = null) {
                                            triggerFeedback()
                                            onCycleLayout()
                                        }
                                        .pointerInput(Unit) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                                val downUptime = down.uptimeMillis
                                                while (true) {
                                                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                                                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                                    if (!ch.pressed) break
                                                    if (ch.uptimeMillis - downUptime > 420L) {
                                                        showLanguagePickerMenu = true
                                                        break
                                                    }
                                                }
                                            }
                                        }
                                        .testTag("keyboard_layout_switch_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Language,
                                            contentDescription = strings.keyboardLayoutSwitchHint,
                                            tint = colors.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = activeSpec.shortCode,
                                            color = colors.textPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showLanguagePickerMenu,
                                    onDismissRequest = { showLanguagePickerMenu = false }
                                ) {
                                    activeLanguageIds.distinct().forEach { id ->
                                        val itemSpec = WorldLanguageCatalog.get(id)
                                        DropdownMenuItem(
                                            text = { Text("${itemSpec.shortCode} • ${itemSpec.nativeName}") },
                                            onClick = {
                                                showLanguagePickerMenu = false
                                                onSelectLanguageId(id)
                                            }
                                        )
                                    }
                                }
                            }

                            val spaceInteraction = remember { MutableInteractionSource() }
                            val cursorStepPx = with(density) { 16.dp.toPx() }
                            val latestOnSpaceFlick by rememberUpdatedState(onSpaceQuickFlickLanguage)
                            val latestOnSpaceCursor by rememberUpdatedState(onSpaceCursorScrub)
                            val latestFeedback by rememberUpdatedState(triggerFeedback)
                            val spaceLabel = remember(activeSpec, activeLanguageIds) {
                                val others = activeLanguageIds.filter { it != activeSpec.id }
                                    .take(2)
                                    .map { WorldLanguageCatalog.get(it).shortCode }
                                if (others.isEmpty()) {
                                    activeSpec.nativeName
                                } else {
                                    "${activeSpec.nativeName} • ${others.joinToString("·")}"
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(3.15f)
                                    .height(keyHeight)
                                    .harmonyElasticPress(interactionSource = spaceInteraction, pressedScale = 0.95f)
                                    .then(
                                        if (drawKeyBevel) {
                                            Modifier.drawBehind {
                                                drawRoundRect(
                                                    color = if (colors.isDark) Color.Black.copy(alpha = 0.28f) else Color(0x220F172A),
                                                    topLeft = Offset(2f, size.height - 2.dp.toPx()),
                                                    size = Size((size.width - 4f).coerceAtLeast(0f), 2.dp.toPx()),
                                                    cornerRadius = CornerRadius(10.dp.toPx())
                                                )
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(keyBg)
                                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                                    .clickable(interactionSource = spaceInteraction, indication = null) {
                                        latestFeedback()
                                        onSpace()
                                    }
                                    .pointerInput(cursorStepPx) {
                                        val touchSlop = viewConfig.touchSlop
                                        awaitEachGesture {
                                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                            val startX = down.position.x
                                            val startMs = down.uptimeMillis
                                            var lastCursorX = startX
                                            var cursorStepsEmitted = 0

                                            while (true) {
                                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                                val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (!ch.pressed) {
                                                    val totalDx = ch.position.x - startX
                                                    val durationMs = ch.uptimeMillis - startMs
                                                    if (cursorStepsEmitted == 0 &&
                                                        abs(totalDx) > touchSlop * 2f &&
                                                        durationMs <= 210L
                                                    ) {
                                                        ch.consume()
                                                        latestFeedback()
                                                        latestOnSpaceFlick(if (totalDx > 0) 1 else -1)
                                                    }
                                                    break
                                                }
                                                val dxTotal = ch.position.x - startX
                                                val elapsed = ch.uptimeMillis - startMs
                                                if (elapsed > 140L || cursorStepsEmitted > 0 || abs(dxTotal) > cursorStepPx * 2.2f) {
                                                    val deltaSinceLast = ch.position.x - lastCursorX
                                                    if (abs(deltaSinceLast) >= cursorStepPx) {
                                                        val steps = (deltaSinceLast / cursorStepPx).toInt()
                                                        if (steps != 0) {
                                                            ch.consume()
                                                            cursorStepsEmitted += abs(steps)
                                                            lastCursorX += steps * cursorStepPx
                                                            latestFeedback()
                                                            latestOnSpaceCursor(steps)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .testTag("keyboard_space_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SpaceBar,
                                        contentDescription = strings.keyboardSpaceLabel,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = spaceLabel,
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            KeyboardKeyCap(
                                label = ".",
                                rawKey = ".",
                                rowIndex = 3,
                                keyHeight = keyHeight,
                                keyBg = fnKeyBg,
                                borderColor = borderColor,
                                textColor = colors.textPrimary,
                                diacritics = SmartTypingLogic.PERIOD_LONG_PRESS_MARKS,
                                isSymbolsMode = isSymbolsMode,
                                isGliding = isGliding,
                                keyPetalEnabled = false,
                                containerRootOrigin = containerRootOrigin,
                                modifier = Modifier
                                    .weight(0.85f)
                                    .testTag("keyboard_period_btn"),
                                onReportKeyCenter = {},
                                onShowPetal = {},
                                onHidePetal = {},
                                onShowDiacritics = { activeDiacriticPopup = it },
                                onUpdateDiacriticIndex = { idx ->
                                    activeDiacriticPopup = activeDiacriticPopup?.copy(highlightedIndex = idx)
                                },
                                onDismissDiacriticsCommit = {
                                    val popup = activeDiacriticPopup
                                    activeDiacriticPopup = null
                                    if (popup != null && popup.options.isNotEmpty()) {
                                        val chosen = popup.options[popup.highlightedIndex.coerceIn(0, popup.options.lastIndex)]
                                        triggerFeedback()
                                        onCharKey(chosen)
                                    }
                                },
                                onCancelDiacritics = { activeDiacriticPopup = null },
                                onClick = {
                                    triggerFeedback()
                                    onCharKey(".")
                                }
                            )

                            val resolvedActionLabel = actionLabel.ifBlank { strings.imeActionDone }
                            val doneInteraction = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .weight(1.6f)
                                    .height(keyHeight)
                                    .harmonyElasticPress(interactionSource = doneInteraction, pressedScale = 0.95f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.primaryGradient)
                                    .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                    .clickable(interactionSource = doneInteraction, indication = null) {
                                        if (ergonomics.hapticsEnabled) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        onSubmit()
                                    }
                                    .testTag("keyboard_done_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = resolvedActionLabel,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = resolvedActionLabel,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (ergonomics.oneHandedSide == OneHandedSide.LEFT) {
                OneHandedSideRail(
                    strings = strings,
                    fnKeyBg = fnKeyBg,
                    borderColor = borderColor,
                    onExpandFull = { onOneHandedSideChange(OneHandedSide.OFF) },
                    onFlipSide = { onOneHandedSideChange(OneHandedSide.RIGHT) }
                )
            }
        }

        GlideTrailCanvasOverlay(
            points = glidePoints,
            isActive = isGliding,
            modifier = Modifier.matchParentSize()
        )

        FloatingKeyPetalOverlay(
            petalState = activePetal,
            containerWidthPx = containerWidthPx,
            modifier = Modifier.matchParentSize()
        )

        DiacriticPopupOverlay(
            popupState = activeDiacriticPopup,
            containerWidthPx = containerWidthPx,
            onSelectOption = { chosen ->
                activeDiacriticPopup = null
                triggerFeedback()
                onCharKey(chosen)
            },
            modifier = Modifier.matchParentSize()
        )
    }
}

@Composable
private fun OneHandedSideRail(
    strings: AppStrings,
    fnKeyBg: Color,
    borderColor: Color,
    onExpandFull: () -> Unit,
    onFlipSide: () -> Unit
) {
    val colors = LocalLiquidColors.current
    Column(
        modifier = Modifier
            .padding(horizontal = 4.dp, vertical = 16.dp)
            .testTag("keyboard_one_handed_rail"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        IconButton(
            onClick = onExpandFull,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(fnKeyBg)
                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                .testTag("keyboard_one_handed_expand_btn")
        ) {
            Icon(Icons.Default.Fullscreen, contentDescription = strings.keyboardFullWidthLabel, tint = colors.primary)
        }
        IconButton(
            onClick = onFlipSide,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(fnKeyBg)
                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                .testTag("keyboard_one_handed_flip_btn")
        ) {
            Icon(Icons.Default.SwapHoriz, contentDescription = strings.keyboardSwitchHandLabel, tint = colors.textPrimary)
        }
    }
}

@Composable
private fun KeyboardTranslatorBar(
    state: KeyboardTranslatorUiState,
    strings: AppStrings,
    fnKeyBg: Color,
    borderColor: Color,
    onSelectSource: (AppLanguage) -> Unit,
    onSelectTarget: (AppLanguage) -> Unit,
    onSwapLanguages: () -> Unit,
    onRunTranslate: () -> Unit,
    onInsertTranslation: (String) -> Unit
) {
    val colors = LocalLiquidColors.current
    var showSourceMenu by remember { mutableStateOf(false) }
    var showTargetMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(fnKeyBg)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(8.dp)
            .testTag("keyboard_translator_bar"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .harmonyElasticPress(pressedScale = 0.95f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primary.copy(alpha = 0.14f))
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .clickable { showSourceMenu = true }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.sourceLanguage.nativeName,
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DropdownMenu(expanded = showSourceMenu, onDismissRequest = { showSourceMenu = false }) {
                    AppLanguage.entries.forEach { lang ->
                        DropdownMenuItem(
                            text = { Text(lang.nativeName) },
                            onClick = {
                                showSourceMenu = false
                                onSelectSource(lang)
                            }
                        )
                    }
                }
            }

            IconButton(
                onClick = onSwapLanguages,
                modifier = Modifier
                    .size(48.dp)
                    .harmonyElasticPress(pressedScale = 0.95f)
            ) {
                Icon(Icons.Default.SwapHoriz, contentDescription = strings.switchLabel, tint = colors.primary, modifier = Modifier.size(20.dp))
            }

            Box(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .harmonyElasticPress(pressedScale = 0.95f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primary.copy(alpha = 0.14f))
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .clickable { showTargetMenu = true }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.targetLanguage.nativeName,
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DropdownMenu(expanded = showTargetMenu, onDismissRequest = { showTargetMenu = false }) {
                    AppLanguage.entries.forEach { lang ->
                        DropdownMenuItem(
                            text = { Text(lang.nativeName) },
                            onClick = {
                                showTargetMenu = false
                                onSelectTarget(lang)
                            }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .height(48.dp)
                    .harmonyElasticPress(pressedScale = 0.95f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.primaryGradient)
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                    .clickable(enabled = !state.isTranslating) { onRunTranslate() }
                    .padding(horizontal = 12.dp)
                    .testTag("keyboard_run_translate_btn"),
                contentAlignment = Alignment.Center
            ) {
                if (state.isTranslating) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                } else {
                    Text(strings.translateBtnLabel, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }

        if (state.previewText.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black.copy(alpha = 0.18f))
                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HarmonyTypewriterText(
                    text = state.previewText,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("keyboard_translation_preview")
                )

                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .harmonyElasticPress(pressedScale = 0.95f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.primary.copy(alpha = 0.25f))
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .clickable { onInsertTranslation(state.previewText) }
                        .padding(horizontal = 12.dp)
                        .testTag("keyboard_insert_translation_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(strings.insertTranslationBtn, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun KeyboardCharRow(
    keys: List<String>,
    rowIndex: Int,
    uppercase: Boolean,
    keyHeight: Dp,
    keyBg: Color,
    borderColor: Color,
    textColor: Color,
    horizontalPadding: Dp = 0.dp,
    diacriticsMap: Map<String, List<String>>,
    isSymbolsMode: Boolean,
    isGliding: Boolean = false,
    keyPetalEnabled: Boolean,
    containerRootOrigin: Offset,
    onReportKeyCenter: (String, Offset) -> Unit,
    onShowPetal: (KeyPetalState) -> Unit,
    onHidePetal: () -> Unit,
    onShowDiacritics: (DiacriticPopupState) -> Unit,
    onUpdateDiacriticIndex: (Int) -> Unit,
    onDismissDiacriticsCommit: () -> Unit,
    onCancelDiacritics: () -> Unit = {},
    onKeyPress: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        keys.forEach { rawKey ->
            val label = if (uppercase) rawKey.uppercase() else rawKey
            KeyboardKeyCap(
                label = label,
                rawKey = rawKey,
                rowIndex = rowIndex,
                keyHeight = keyHeight,
                keyBg = keyBg,
                borderColor = borderColor,
                textColor = textColor,
                diacritics = diacriticsMap[rawKey.lowercase()].orEmpty(),
                isSymbolsMode = isSymbolsMode,
                isGliding = isGliding,
                keyPetalEnabled = keyPetalEnabled,
                containerRootOrigin = containerRootOrigin,
                modifier = Modifier.weight(1f),
                onReportKeyCenter = { center -> onReportKeyCenter(rawKey.lowercase(), center) },
                onShowPetal = onShowPetal,
                onHidePetal = onHidePetal,
                onShowDiacritics = onShowDiacritics,
                onUpdateDiacriticIndex = onUpdateDiacriticIndex,
                onDismissDiacriticsCommit = onDismissDiacriticsCommit,
                onCancelDiacritics = onCancelDiacritics,
                onClick = { onKeyPress(rawKey) }
            )
        }
    }
}

@Composable
private fun KeyboardKeyCap(
    label: String,
    rawKey: String,
    rowIndex: Int,
    keyHeight: Dp,
    keyBg: Color,
    borderColor: Color,
    textColor: Color,
    diacritics: List<String>,
    isSymbolsMode: Boolean,
    isGliding: Boolean = false,
    keyPetalEnabled: Boolean,
    containerRootOrigin: Offset,
    modifier: Modifier = Modifier,
    onReportKeyCenter: (Offset) -> Unit,
    onShowPetal: (KeyPetalState) -> Unit,
    onHidePetal: () -> Unit,
    onShowDiacritics: (DiacriticPopupState) -> Unit,
    onUpdateDiacriticIndex: (Int) -> Unit,
    onDismissDiacriticsCommit: () -> Unit,
    onCancelDiacritics: () -> Unit = {},
    onClick: () -> Unit
) {
    val colors = LocalLiquidColors.current
    val perfProfile = LocalPerformanceProfile.current
    val interaction = remember { MutableInteractionSource() }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val stepWidthPx = with(density) { 40.dp.toPx() }
    val latestLabel by rememberUpdatedState(label)
    val latestDiacritics by rememberUpdatedState(diacritics)
    val latestIsGliding by rememberUpdatedState(isGliding)
    val drawKeyBevel = perfProfile.tier != DevicePerformanceTier.LITE

    var localCenter by remember { mutableStateOf(Offset.Zero) }
    var localSize by remember { mutableStateOf(IntSize.Zero) }
    var suppressNextClick by remember { mutableStateOf(false) }

    val primaryDigitHint = if (rowIndex == 0 && !isSymbolsMode && diacritics.firstOrNull()?.all { it.isDigit() } == true) {
        diacritics.first()
    } else null

    Box(
        modifier = modifier
            .height(keyHeight)
            .onGloballyPositioned { coords ->
                val topLeft = coords.positionInRoot() - containerRootOrigin
                val center = Offset(topLeft.x + coords.size.width / 2f, topLeft.y + coords.size.height / 2f)
                localCenter = center
                localSize = coords.size
                onReportKeyCenter(center)
            }
            .harmonyElasticPress(interactionSource = interaction, pressedScale = 0.95f)
            .then(
                if (drawKeyBevel) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = if (colors.isDark) Color.Black.copy(alpha = 0.28f) else Color(0x220F172A),
                            topLeft = Offset(2f, size.height - 2.dp.toPx()),
                            size = Size((size.width - 4f).coerceAtLeast(0f), 2.dp.toPx()),
                            cornerRadius = CornerRadius(10.dp.toPx())
                        )
                    }
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(10.dp))
            .background(keyBg)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(interactionSource = interaction, indication = null) {
                if (suppressNextClick) {
                    suppressNextClick = false
                } else if (!latestIsGliding) {
                    onClick()
                }
            }
            .pointerInput(rawKey, latestDiacritics.size, keyPetalEnabled) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    suppressNextClick = false
                    var gestureAborted = false
                    val startX = down.position.x
                    val startY = down.position.y
                    if (keyPetalEnabled && !latestIsGliding) {
                        onShowPetal(KeyPetalState(latestLabel, localCenter, localSize))
                    }
                    var popupActive = false
                    val longPressJob = if (latestDiacritics.isNotEmpty()) {
                        scope.launch {
                            delay(360L)
                            if (latestIsGliding) return@launch
                            popupActive = true
                            suppressNextClick = true
                            onShowDiacritics(
                                DiacriticPopupState(
                                    baseKey = rawKey,
                                    options = latestDiacritics,
                                    anchorCenter = localCenter,
                                    highlightedIndex = 0
                                )
                            )
                        }
                    } else null

                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                gestureAborted = true
                                break
                            }
                            if (latestIsGliding || change.isConsumed) {
                                gestureAborted = true
                                suppressNextClick = true
                                longPressJob?.cancel()
                                break
                            }
                            if (!change.pressed) break
                            if (popupActive && latestDiacritics.isNotEmpty()) {
                                val deltaX = change.position.x - startX
                                val shiftSteps = (deltaX / stepWidthPx).roundToInt()
                                val targetIdx = shiftSteps.coerceIn(0, latestDiacritics.lastIndex)
                                onUpdateDiacriticIndex(targetIdx)
                            } else if (
                                abs(change.position.x - startX) > stepWidthPx * 0.55f ||
                                abs(change.position.y - startY) > stepWidthPx * 0.55f
                            ) {
                                longPressJob?.cancel()
                            }
                        }
                    } catch (ce: CancellationException) {
                        gestureAborted = true
                        suppressNextClick = true
                        throw ce
                    } finally {
                        longPressJob?.cancel()
                        onHidePetal()
                        if (popupActive) {
                            if (gestureAborted) {
                                onCancelDiacritics()
                            } else {
                                onDismissDiacriticsCommit()
                            }
                        }
                    }
                }
            }
            .testTag("keyboard_key_$label"),
        contentAlignment = Alignment.Center
    ) {
        if (primaryDigitHint != null) {
            Text(
                text = primaryDigitHint,
                color = colors.textTertiary,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 2.dp, end = 4.dp)
            )
        }
        Text(
            text = label,
            color = textColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun BackspaceKey(
    keyHeight: Dp,
    keyBg: Color,
    borderColor: Color,
    tint: Color,
    contentDescription: String,
    wordDeleteCountFormat: String,
    drawKeyBevel: Boolean,
    modifier: Modifier = Modifier,
    onTriggerFeedback: () -> Unit,
    onBackspace: () -> Unit,
    onSwipeDeleteWords: (Int) -> Unit
) {
    val colors = LocalLiquidColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val viewConfig = LocalViewConfiguration.current
    val wordStepPx = with(density) { 40.dp.toPx() }
    val latestOnBackspace by rememberUpdatedState(onBackspace)
    val latestOnSwipeDeleteWords by rememberUpdatedState(onSwipeDeleteWords)
    val latestFeedback by rememberUpdatedState(onTriggerFeedback)
    var pendingDeleteWords by remember { mutableIntStateOf(0) }

    Box(
        modifier = modifier
            .height(keyHeight)
            .harmonyElasticPress(pressedScale = 0.95f)
            .then(
                if (drawKeyBevel) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = if (colors.isDark) Color.Black.copy(alpha = 0.28f) else Color(0x220F172A),
                            topLeft = Offset(2f, size.height - 2.dp.toPx()),
                            size = Size((size.width - 4f).coerceAtLeast(0f), 2.dp.toPx()),
                            cornerRadius = CornerRadius(10.dp.toPx())
                        )
                    }
                } else {
                    Modifier
                }
            )
            .clip(RoundedCornerShape(10.dp))
            .background(if (pendingDeleteWords > 0) colors.accentPink.copy(alpha = 0.24f) else keyBg)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
            .pointerInput(wordStepPx) {
                val touchSlop = viewConfig.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val startX = down.position.x
                    var isSwipeDeleting = false
                    var repeatCount = 0
                    var swipeWords = 0
                    pendingDeleteWords = 0

                    val repeatJob = scope.launch {
                        delay(360L)
                        while (isActive) {
                            repeatCount++
                            latestOnBackspace()
                            delay(65L)
                        }
                    }

                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val leftDelta = startX - change.position.x
                            if (!isSwipeDeleting && leftDelta > touchSlop) {
                                isSwipeDeleting = true
                                repeatJob.cancel()
                            }
                            if (isSwipeDeleting) {
                                change.consume()
                                val nextWords = if (leftDelta <= touchSlop * 0.5f) {
                                    0
                                } else {
                                    (leftDelta / wordStepPx).toInt().coerceIn(1, 12)
                                }
                                if (nextWords != swipeWords) {
                                    swipeWords = nextWords
                                    pendingDeleteWords = nextWords
                                    latestFeedback()
                                }
                            }
                        }
                        if (isSwipeDeleting) {
                            if (swipeWords > 0) {
                                latestOnSwipeDeleteWords(swipeWords)
                            }
                        } else if (repeatCount == 0) {
                            latestOnBackspace()
                        }
                    } finally {
                        repeatJob.cancel()
                        pendingDeleteWords = 0
                    }
                }
            }
            .testTag("keyboard_backspace_btn"),
        contentAlignment = Alignment.Center
    ) {
        if (pendingDeleteWords > 0) {
            Text(
                text = wordDeleteCountFormat.replace("%d", pendingDeleteWords.toString()),
                color = colors.accentPink,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier.testTag("keyboard_backspace_swipe_count")
            )
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

private data class KeyboardRowsSpec(
    val row1: List<String>,
    val row2: List<String>,
    val row3: List<String>
)
