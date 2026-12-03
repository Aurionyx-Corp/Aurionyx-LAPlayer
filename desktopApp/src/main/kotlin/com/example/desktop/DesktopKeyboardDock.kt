package com.example.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.data.translate.OfflineGlossary
import com.example.data.translate.TranslationOutcome
import com.example.domain.model.AppLanguage
import com.example.ime.engine.ClipboardEntry
import com.example.ime.engine.KeyboardNotice
import com.example.ime.engine.KeyboardToolbarPanel
import com.example.ime.engine.PersonalDictSnapshot
import com.example.ime.engine.PersonalDictionaryStorage
import com.example.ime.engine.PersonalDictionaryStore
import com.example.ime.engine.PredictiveAndSwipeEngine
import com.example.ime.engine.PredictionResult
import com.example.ime.engine.SmartClipboardManager
import com.example.ime.engine.SmartTypingLogic
import com.example.ime.engine.copyToDesktopClipboard
import com.example.ime.engine.startDesktopMonitoring
import com.example.presentation.components.HarmonyKeyboardController
import com.example.presentation.components.KeyboardTranslatorUiState
import com.example.presentation.components.KeyboardVoiceState
import com.example.presentation.components.MatteGlassKeyboardConsole
import com.example.presentation.components.defaultKeyboardLayoutFor
import com.example.presentation.components.defaultLanguageIdFor
import com.example.presentation.components.keyboardLayoutToAppLanguage
import com.example.presentation.localization.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DesktopKeyboardDock(
    controller: HarmonyKeyboardController,
    appLanguage: AppLanguage,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val personalDict = remember {
        PersonalDictionaryStore(object : PersonalDictionaryStorage {
            override fun load(): PersonalDictSnapshot? = null
            override fun save(snapshot: PersonalDictSnapshot) = Unit
        })
    }
    val clipboardManager = remember { SmartClipboardManager() }
    LaunchedEffect(Unit) {
        clipboardManager.startDesktopMonitoring(scope)
    }

    val clipboardEntries by clipboardManager.entries.collectAsState()
    var activePanel by remember { mutableStateOf(KeyboardToolbarPanel.PREDICTIONS) }
    var isSelectMode by remember { mutableStateOf(false) }

    var predictionResult by remember { mutableStateOf(PredictionResult()) }
    var translatorState by remember {
        mutableStateOf(
            KeyboardTranslatorUiState(
                sourceLanguage = appLanguage,
                targetLanguage = if (appLanguage == AppLanguage.ENGLISH) AppLanguage.RUSSIAN else AppLanguage.ENGLISH
            )
        )
    }
    val recentEmojis = remember { mutableStateListOf<String>() }

    LaunchedEffect(controller.currentFieldText, controller.cursorIndex, controller.activeLanguageId) {
        val safeCursor = controller.cursorIndex.coerceIn(0, controller.currentFieldText.length)
        val prefix = controller.currentFieldText.substring(0, safeCursor)
        val token = SmartTypingLogic.extractTrailingWordToken(prefix)
        val prevWord = SmartTypingLogic.extractPreviousWord(prefix)
        val twoWordsBack = SmartTypingLogic.extractPreviousTwoWords(prefix)?.first
        predictionResult = PredictiveAndSwipeEngine.predict(
            composingWord = token,
            previousWord = prevWord,
            primaryLanguageId = controller.activeLanguageId,
            activeLanguageIds = controller.activeLanguageIds,
            personalDict = personalDict,
            autocorrectEnabled = controller.ergonomics.autocorrectEnabled,
            isPrivateLearningDisabled = controller.isPrivateField,
            twoWordsBack = twoWordsBack,
            heightScale = controller.ergonomics.heightScale,
            oneHandedSide = controller.ergonomics.oneHandedSide
        )
    }

    AnimatedVisibility(
        visible = controller.isVisible,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                MatteGlassKeyboardConsole(
                    layoutMode = controller.layoutMode,
                    isShiftOn = controller.isShiftOn,
                    isSymbolsMode = controller.isSymbolsMode,
                    actionLabel = controller.actionLabel,
                    strings = strings,
                    voiceState = KeyboardVoiceState.Idle,
                    translatorState = translatorState,
                    showImeSwitchButton = false,
                    onCharKey = { controller.inputCharacter(it) },
                    onSpace = {
                        controller.inputSpace(
                            autocorrectPrimary = predictionResult.primaryAutocorrect,
                            personalDict = personalDict
                        )
                    },
                    onBackspace = { controller.backspace() },
                    onToggleShift = { controller.toggleShift() },
                    onToggleSymbols = { controller.toggleSymbols() },
                    onCycleLayout = { controller.cycleLayout() },
                    onSubmit = { controller.submit() },
                    onCollapse = { controller.dismiss() },
                    onSwitchSystemIme = {},
                    onMicClick = {
                        translatorState = translatorState.copy(
                            notice = KeyboardNotice(message = "Voice typing uses system Android microphone; type or translate offline on Windows.")
                        )
                    },
                    onToggleTranslator = {
                        val opening = !translatorState.isExpanded
                        translatorState = translatorState.copy(
                            isExpanded = opening,
                            sourceLanguage = keyboardLayoutToAppLanguage(controller.layoutMode),
                            notice = null
                        )
                        activePanel = if (opening) KeyboardToolbarPanel.TRANSLATOR else KeyboardToolbarPanel.PREDICTIONS
                    },
                    onSelectSourceLanguage = { src -> translatorState = translatorState.copy(sourceLanguage = src) },
                    onSelectTargetLanguage = { dst -> translatorState = translatorState.copy(targetLanguage = dst) },
                    onSwapTranslationLanguages = {
                        translatorState = translatorState.copy(
                            sourceLanguage = translatorState.targetLanguage,
                            targetLanguage = translatorState.sourceLanguage
                        )
                    },
                    onRunTranslate = {
                        scope.launch {
                            translatorState = translatorState.copy(isTranslating = true, notice = null)
                            val outcome = withContext(Dispatchers.Default) {
                                OfflineGlossary.translateOfflineOutcome(
                                    text = controller.currentFieldText,
                                    source = translatorState.sourceLanguage,
                                    target = translatorState.targetLanguage
                                )
                            }
                            translatorState = when (outcome) {
                                is TranslationOutcome.Success -> translatorState.copy(
                                    isTranslating = false,
                                    previewText = outcome.translatedText
                                )
                                is TranslationOutcome.OfflineFallback -> translatorState.copy(
                                    isTranslating = false,
                                    previewText = outcome.translatedText,
                                    notice = KeyboardNotice(message = strings.keyboardTranslatorFallbackNotice)
                                )
                                is TranslationOutcome.UnsupportedLanguage -> translatorState.copy(
                                    isTranslating = false,
                                    notice = KeyboardNotice(message = strings.keyboardTranslatorFallbackNotice)
                                )
                                is TranslationOutcome.Failure -> translatorState.copy(
                                    isTranslating = false,
                                    notice = KeyboardNotice(message = strings.keyboardTranslatorFallbackNotice)
                                )
                            }
                        }
                    },
                    onInsertTranslation = { text ->
                        controller.clearAllText()
                        controller.insertPlainText(text)
                        translatorState = translatorState.copy(isExpanded = false, previewText = "")
                        activePanel = KeyboardToolbarPanel.PREDICTIONS
                    },
                    onDismissNotice = { translatorState = translatorState.copy(notice = null, noticeText = null) },
                    languageId = controller.activeLanguageId.ifBlank { defaultLanguageIdFor(defaultKeyboardLayoutFor(appLanguage), appLanguage) },
                    activeLanguageIds = listOf("en", "ru", "uk", "be", "pl", "kk", "bg"),
                    ergonomics = controller.ergonomics,
                    predictionResult = predictionResult,
                    undoRecord = controller.undoRecord,
                    isPrivateLearningDisabled = controller.isPrivateField,
                    clipboardEntries = clipboardEntries,
                    activePanel = activePanel,
                    isSelectMode = isSelectMode,
                    recentEmojis = recentEmojis.toList(),
                    onSelectLanguageId = { controller.selectLanguageId(it) },
                    onSelectPrediction = { candidate ->
                        controller.applyPredictionCandidate(candidate, personalDict = personalDict)
                    },
                    onUndoAutocorrect = { controller.undoLastAutocorrect() },
                    onPanelChange = { activePanel = it },
                    onCursorMove = { dx, _ ->
                        controller.moveCursorHorizontal(dx)
                    },
                    onEditAction = { action ->
                        when (action) {
                            "copy" -> {
                                clipboardManager.copyToDesktopClipboard(controller.currentFieldText)
                                clipboardManager.addClip(controller.currentFieldText, fromPrivateField = controller.isPrivateField)
                            }
                            "cut" -> {
                                clipboardManager.copyToDesktopClipboard(controller.currentFieldText)
                                clipboardManager.addClip(controller.currentFieldText, fromPrivateField = controller.isPrivateField)
                                controller.clearAllText()
                            }
                            "paste" -> clipboardEntries.firstOrNull()?.let { entry -> controller.insertPlainText(entry.text) }
                            "select_all" -> isSelectMode = !isSelectMode
                        }
                    },
                    onPasteClipboardEntry = { entry: ClipboardEntry ->
                        controller.insertPlainText(entry.text)
                    },
                    onToggleClipboardPin = { id -> clipboardManager.togglePin(id) },
                    onDeleteClipboardEntry = { id -> clipboardManager.deleteEntry(id) },
                    onClearClipboard = { clipboardManager.clearUnpinned() },
                    onEmojiUsed = { emoji ->
                        controller.insertPlainText(emoji)
                        recentEmojis.remove(emoji)
                        recentEmojis.add(0, emoji)
                        if (recentEmojis.size > 24) recentEmojis.removeAt(recentEmojis.lastIndex)
                    },
                    onBackspaceSwipeDeleteWords = { count -> controller.deleteWordsBeforeCursor(count) }
                )
            }
        }
    }
}
