package com.example.ime

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodSubtype
import android.view.inputmethod.InputMethodManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.data.preferences.PlayerPreferences
import com.example.data.preferences.PlayerSettings
import com.example.data.stt.MicPcmRecorder
import com.example.data.stt.WhisperModelNotInstalledException
import com.example.data.stt.WhisperSttEngine
import com.example.data.translate.OfflineTranslator
import com.example.data.translate.TranslationOutcome
import com.example.domain.model.AppLanguage
import com.example.ime.engine.AutocorrectUndoRecord
import com.example.ime.engine.KeyboardErgonomicsConfig
import com.example.ime.engine.KeyboardNotice
import com.example.ime.engine.KeyboardNoticeAction
import com.example.ime.engine.KeyboardToolbarPanel
import com.example.ime.engine.OneHandedSide
import com.example.ime.engine.PersonalDictionaryStore
import com.example.ime.engine.PredictionCandidate
import com.example.ime.engine.PredictionResult
import com.example.ime.engine.PredictiveAndSwipeEngine
import com.example.ime.engine.SmartClipboardManager
import com.example.ime.engine.SmartTypingLogic
import com.example.ime.engine.copyToSystemClipboard
import com.example.ime.engine.isPrivateInput
import com.example.ime.engine.predict
import com.example.ime.engine.recognizeSwipePath
import com.example.ime.engine.startMonitoring
import com.example.ime.lang.ScriptFamily
import com.example.ime.lang.ScriptInputComposer
import com.example.ime.lang.WorldLanguageCatalog
import com.example.ime.lang.WorldLanguagePackManager
import com.example.presentation.components.KeyboardLayoutMode
import com.example.presentation.components.KeyboardTranslatorUiState
import com.example.presentation.components.KeyboardVoiceState
import com.example.presentation.components.MatteGlassKeyboardConsole
import com.example.presentation.components.defaultKeyboardLayoutFor
import com.example.presentation.components.keyboardLayoutToAppLanguage
import com.example.presentation.components.layoutModeForWorldId
import com.example.presentation.components.streamTypewriterCharacters
import com.example.presentation.localization.AppStrings
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.theme.LiquidGlassTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * ALKeyboard ("Aurionyx Liquid Keyboard") System Input Method Service (IME) built with
 * iOS clarity & HarmonyOS frosted-glass Compose UI, global world scripts, 3-language
 * simultaneous predictive/Glide typing, offline Whisper voice dictation, inline translator
 * with offline fallback, smart clipboard (20 / 60s OTP), and strict privacy mode.
 */
class ALKeyboardService : InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var preferences: PlayerPreferences
    private lateinit var personalDict: PersonalDictionaryStore
    private val clipboardManager = SmartClipboardManager()
    private val settingsFlow = MutableStateFlow(PlayerSettings())
    private val micRecorder = MicPcmRecorder()

    private var keyboardLayoutMode by mutableStateOf(KeyboardLayoutMode.EN)
    private var activeLanguageId by mutableStateOf("en")
    private var activeLanguageIds by mutableStateOf(listOf("en", "pl", "ru"))
    private var ergonomicsConfig by mutableStateOf(KeyboardErgonomicsConfig())
    private var isShiftOn by mutableStateOf(false)
    private var isSymbolsMode by mutableStateOf(false)
    private var actionLabel by mutableStateOf("")
    private var lastImeActionId by mutableStateOf(EditorInfo.IME_ACTION_DONE)
    private var isPrivateLearningDisabled by mutableStateOf(false)
    private var isTranscribing by mutableStateOf(false)
    private var activePanel by mutableStateOf(KeyboardToolbarPanel.PREDICTIONS)
    private var isSelectMode by mutableStateOf(false)
    private var predictionResult by mutableStateOf(PredictionResult())
    private var undoRecord by mutableStateOf<AutocorrectUndoRecord?>(null)
    private var translatorState by mutableStateOf(KeyboardTranslatorUiState())

    private var streamingCommitJob: Job? = null
    private var predictJob: Job? = null
    private var micTranscriptionJob: Job? = null
    private var lastSpaceUptimeMs: Long = 0L
    private var lastMicToggleUptimeMs: Long = 0L
    private var recordingStartedUptimeMs: Long = 0L
    private var inputSessionToken: Long = 0L
    private var isWindowVisible: Boolean = false

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        preferences = PlayerPreferences(applicationContext)
        personalDict = PersonalDictionaryStore(applicationContext)
        WorldLanguagePackManager.refreshCachedPackStates(applicationContext)

        serviceScope.launch {
            preferences.settingsFlow.collect { latest ->
                settingsFlow.value = latest
                activeLanguageIds = latest.imeActiveLanguageIds
                ergonomicsConfig = KeyboardErgonomicsConfig(
                    heightScale = latest.imeKeyboardHeightScale,
                    oneHandedSide = latest.imeOneHandedSide,
                    numberRowEnabled = latest.imeNumberRowEnabled,
                    keyPetalEnabled = latest.imeKeyPetalEnabled,
                    hapticsEnabled = latest.imeHapticsEnabled,
                    soundClickEnabled = latest.imeSoundClickEnabled,
                    autocorrectEnabled = latest.imeAutocorrectEnabled,
                    swipeTypingEnabled = latest.imeSwipeTypingEnabled,
                    activeLanguageIds = latest.imeActiveLanguageIds,
                    advancedModeEnabled = latest.imeAdvancedModeEnabled,
                    clipboardHistoryEnabled = latest.imeClipboardHistoryEnabled
                )
                if (!latest.imeAdvancedModeEnabled &&
                    (activePanel == KeyboardToolbarPanel.CLIPBOARD ||
                        activePanel == KeyboardToolbarPanel.CURSOR_EDIT ||
                        activePanel == KeyboardToolbarPanel.EMOJI)
                ) {
                    activePanel = KeyboardToolbarPanel.PREDICTIONS
                }
                syncClipboardMonitoringState(latest)
                refreshPredictions()
                if (activeLanguageId !in latest.imeActiveLanguageIds && latest.imeActiveLanguageIds.isNotEmpty()) {
                    selectWorldLanguage(latest.imeActiveLanguageIds.first())
                }
                val source = AppLanguage.fromCode(latest.imeTranslateSourceCode)
                val target = AppLanguage.fromCode(latest.imeTranslateTargetCode)
                translatorState = translatorState.copy(
                    sourceLanguage = source,
                    targetLanguage = target
                )
                actionLabel = resolveLocalizedActionLabel(lastImeActionId, LocalizedStrings.get(latest.language))
            }
        }
    }

    private fun resolveLocalizedActionLabel(
        actionId: Int,
        strings: AppStrings
    ): String = when (actionId) {
        EditorInfo.IME_ACTION_SEARCH -> strings.imeActionSearch
        EditorInfo.IME_ACTION_SEND -> strings.imeActionSend
        EditorInfo.IME_ACTION_GO -> strings.imeActionGo
        EditorInfo.IME_ACTION_NEXT -> strings.imeActionNext
        else -> strings.imeActionDone
    }

    override fun onCreateInputView(): View {
        attachTreeOwners(window?.window?.decorView)
        return ComposeView(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            attachTreeOwners(this)

            setContent {
                val settings by settingsFlow.collectAsStateWithLifecycle()
                val strings = LocalizedStrings.get(settings.language)
                val isRecording by micRecorder.isRecording.collectAsStateWithLifecycle()
                val amplitude by micRecorder.amplitude.collectAsStateWithLifecycle()
                val clipboardEntries by clipboardManager.entries.collectAsStateWithLifecycle()

                val voiceState = when {
                    isTranscribing -> KeyboardVoiceState.Transcribing
                    isRecording -> KeyboardVoiceState.Listening(amplitude)
                    else -> KeyboardVoiceState.Idle
                }

                val offerSwitch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    shouldOfferSwitchingToNextInputMethod()
                } else {
                    true
                }

                LiquidGlassTheme(appTheme = settings.theme) {
                    MatteGlassKeyboardConsole(
                        layoutMode = keyboardLayoutMode,
                        isShiftOn = isShiftOn,
                        isSymbolsMode = isSymbolsMode,
                        actionLabel = actionLabel,
                        strings = strings,
                        voiceState = voiceState,
                        translatorState = translatorState,
                        showImeSwitchButton = offerSwitch,
                        languageId = activeLanguageId,
                        activeLanguageIds = activeLanguageIds,
                        ergonomics = ergonomicsConfig,
                        predictionResult = predictionResult,
                        undoRecord = undoRecord,
                        isPrivateLearningDisabled = isPrivateLearningDisabled,
                        clipboardEntries = clipboardEntries,
                        activePanel = activePanel,
                        isSelectMode = isSelectMode,
                        recentEmojis = settings.imeRecentEmojis,
                        onCharKey = { commitSingleKey(it) },
                        onSpace = { handleSpaceKey() },
                        onBackspace = { handleBackspace() },
                        onBackspaceSwipeDeleteWords = { count -> handleBackspaceSwipeDeleteWords(count) },
                        onToggleShift = { isShiftOn = !isShiftOn },
                        onToggleSymbols = { isSymbolsMode = !isSymbolsMode },
                        onCycleLayout = { cycleActiveLanguage(1) },
                        onSelectLanguageId = { selectWorldLanguage(it) },
                        onSpaceQuickFlickLanguage = { step -> cycleActiveLanguage(step) },
                        onSpaceCursorScrub = { steps -> moveCursorBySteps(steps) },
                        onSelectPrediction = { cand -> applyPredictionCandidate(cand) },
                        onForgetPersonalWord = { cand ->
                            personalDict.forgetWord(cand.word)
                            val msg = "${strings.keyboardForgetWordHint}: ${cand.word}"
                            translatorState = translatorState.copy(
                                noticeText = msg,
                                notice = KeyboardNotice(msg)
                            )
                            refreshPredictions()
                        },
                        onUndoAutocorrect = { tryUndoAutocorrect() },
                        onSwipeWordRecognized = { path, centers -> handleSwipeRecognition(path, centers, settings) },
                        onPanelChange = { nextPanel ->
                            activePanel = if (activePanel == nextPanel) KeyboardToolbarPanel.PREDICTIONS else nextPanel
                            translatorState = translatorState.copy(isExpanded = activePanel == KeyboardToolbarPanel.TRANSLATOR)
                        },
                        onOneHandedSideChange = { side ->
                            ergonomicsConfig = ergonomicsConfig.copy(oneHandedSide = side)
                            serviceScope.launch { preferences.updateImeOneHandedSide(side) }
                        },
                        onCursorMove = { dx, dy ->
                            if (dx != 0) moveCursorBySteps(dx)
                            if (dy < 0) sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_UP)
                            if (dy > 0) sendDownUpKeyEvents(KeyEvent.KEYCODE_DPAD_DOWN)
                        },
                        onEditAction = { action -> handleEditPadAction(action) },
                        onPasteClipboardEntry = { entry ->
                            currentInputConnection?.commitText(entry.text, 1)
                            activePanel = KeyboardToolbarPanel.PREDICTIONS
                            refreshPredictions()
                        },
                        onToggleClipboardPin = { clipboardManager.togglePin(it) },
                        onDeleteClipboardEntry = { clipboardManager.deleteEntry(it) },
                        onClearClipboard = { clipboardManager.clearUnpinned() },
                        onEmojiUsed = { glyph ->
                            serviceScope.launch(Dispatchers.IO) {
                                preferences.recordImeRecentEmoji(glyph)
                            }
                        },
                        onSubmit = { handleEditorAction() },
                        onCollapse = { requestHideSelf(0) },
                        onSwitchSystemIme = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                                switchToNextInputMethod(false)
                            } else {
                                (getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager)
                                    ?.showInputMethodPicker()
                            }
                        },
                        onMicClick = { handleMicToggle(settings, strings) },
                        onToggleTranslator = {
                            val next = !translatorState.isExpanded
                            translatorState = translatorState.copy(
                                isExpanded = next,
                                noticeText = null,
                                notice = null
                            )
                            activePanel = if (next) KeyboardToolbarPanel.TRANSLATOR else KeyboardToolbarPanel.PREDICTIONS
                        },
                        onSelectSourceLanguage = { lang ->
                            updateTranslationPair(lang, translatorState.targetLanguage, strings.translationKazakhOfflineNote)
                        },
                        onSelectTargetLanguage = { lang ->
                            updateTranslationPair(translatorState.sourceLanguage, lang, strings.translationKazakhOfflineNote)
                        },
                        onSwapTranslationLanguages = {
                            updateTranslationPair(
                                translatorState.targetLanguage,
                                translatorState.sourceLanguage,
                                strings.translationKazakhOfflineNote
                            )
                        },
                        onRunTranslate = { handleRunTranslate(strings) },
                        onInsertTranslation = { text -> replaceConnectionTextWithTranslation(text, settings.typewriterAnimationEnabled) },
                        onDismissNotice = { translatorState = translatorState.copy(noticeText = null, notice = null) },
                        onNoticeAction = { action -> handleNoticeAction(action, settings, strings) }
                    )
                }
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        inputSessionToken++
        isPrivateLearningDisabled = SmartTypingLogic.isPrivateInput(info)
        undoRecord = null
        isSelectMode = false

        val actionId = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        lastImeActionId = actionId
        actionLabel = resolveLocalizedActionLabel(
            actionId = actionId,
            strings = LocalizedStrings.get(settingsFlow.value.language)
        )
        val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        isShiftOn = SmartTypingLogic.shouldAutoCapitalize(before) && !isPrivateLearningDisabled
        refreshPredictions()
    }

    override fun onCurrentInputMethodSubtypeChanged(newSubtype: InputMethodSubtype?) {
        super.onCurrentInputMethodSubtypeChanged(newSubtype)
        val localeTag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            newSubtype?.languageTag?.ifBlank { newSubtype.locale }
        } else {
            newSubtype?.locale
        }.orEmpty()
        val langPrefix = localeTag.substringBefore('-').substringBefore('_').lowercase()
        if (langPrefix.isNotBlank()) {
            val matched = WorldLanguageCatalog.findByLocalePrefix(langPrefix)
            if (matched != null) {
                selectWorldLanguage(matched.id)
            } else {
                keyboardLayoutMode = defaultKeyboardLayoutFor(AppLanguage.fromCode(langPrefix))
            }
        }
    }

    private fun syncClipboardMonitoringState(settings: PlayerSettings) {
        if (isWindowVisible && settings.imeAdvancedModeEnabled && settings.imeClipboardHistoryEnabled) {
            clipboardManager.startMonitoring(applicationContext, serviceScope)
        } else {
            clipboardManager.stopMonitoring()
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        isWindowVisible = true
        syncClipboardMonitoringState(settingsFlow.value)
        if (lifecycleRegistry.currentState == Lifecycle.State.CREATED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }
        if (lifecycleRegistry.currentState == Lifecycle.State.STARTED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        isWindowVisible = false
        inputSessionToken++
        micTranscriptionJob?.cancel()
        micTranscriptionJob = null
        isTranscribing = false
        clipboardManager.stopMonitoring()
        if (micRecorder.isRecording.value) {
            micRecorder.release()
        }
        if (lifecycleRegistry.currentState == Lifecycle.State.RESUMED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
        if (lifecycleRegistry.currentState == Lifecycle.State.STARTED) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    override fun onDestroy() {
        predictJob?.cancel()
        micTranscriptionJob?.cancel()
        streamingCommitJob?.cancel()
        clipboardManager.stopMonitoring()
        micRecorder.release()
        serviceScope.cancel()
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        store.clear()
        super.onDestroy()
    }

    private fun attachTreeOwners(target: View?) {
        target ?: return
        target.setViewTreeLifecycleOwner(this)
        target.setViewTreeViewModelStoreOwner(this)
        target.setViewTreeSavedStateRegistryOwner(this)
    }

    private fun selectWorldLanguage(id: String) {
        isSymbolsMode = false
        activeLanguageId = id
        keyboardLayoutMode = layoutModeForWorldId(id)
        refreshPredictions()
    }

    private fun cycleActiveLanguage(step: Int) {
        isSymbolsMode = false
        val trio = activeLanguageIds.distinct()
        if (trio.size > 1 && activeLanguageId in trio) {
            val cur = trio.indexOf(activeLanguageId)
            val nextIdx = ((cur + step) % trio.size + trio.size) % trio.size
            selectWorldLanguage(trio[nextIdx])
        } else {
            keyboardLayoutMode = keyboardLayoutMode.next()
            activeLanguageId = keyboardLayoutToAppLanguage(keyboardLayoutMode).code
            refreshPredictions()
        }
    }

    private fun commitSingleKey(rawKey: String) {
        val ic = currentInputConnection ?: return
        undoRecord = null
        val spec = WorldLanguageCatalog.get(activeLanguageId)

        if (spec.scriptFamily == ScriptFamily.HANGUL && rawKey.length == 1 && ScriptInputComposer.isHangulJamo(rawKey[0])) {
            val prevChar = ic.getTextBeforeCursor(1, 0)?.firstOrNull()
            val (replaceCount, append) = ScriptInputComposer.composeHangul(prevChar, rawKey[0])
            if (replaceCount > 0) {
                ic.deleteSurroundingText(replaceCount, 0)
            }
            ic.commitText(append, 1)
            refreshPredictions()
            return
        }

        val before = ic.getTextBeforeCursor(4, 0)?.toString().orEmpty()
        val (deleteCount, sanitizedKey) = SmartTypingLogic.applySmartPunctuation(before, rawKey)
        if (deleteCount > 0) {
            ic.deleteSurroundingText(deleteCount, 0)
        }

        val out = if (isShiftOn && !isSymbolsMode) sanitizedKey.uppercase() else sanitizedKey
        ic.commitText(out, 1)
        if (isShiftOn && !isSymbolsMode) {
            isShiftOn = false
        }
        refreshPredictions()
    }

    private fun handleSpaceKey() {
        val ic = currentInputConnection ?: return
        val now = SystemClock.uptimeMillis()
        val before = ic.getTextBeforeCursor(80, 0)?.toString().orEmpty()

        if (SmartTypingLogic.shouldDoubleSpaceBecomePeriod(before, lastSpaceUptimeMs, now)) {
            ic.deleteSurroundingText(1, 0)
            ic.commitText(". ", 1)
            lastSpaceUptimeMs = 0L
            undoRecord = null
            isShiftOn = !isPrivateLearningDisabled
            refreshPredictions()
            return
        }

        val token = SmartTypingLogic.extractTrailingWordToken(before)
        val prevWord = SmartTypingLogic.extractPreviousWord(before)
        val twoWordsBack = SmartTypingLogic.extractPreviousTwoWords(before)?.first
        val autoCandidate = if (ergonomicsConfig.advancedModeEnabled && ergonomicsConfig.autocorrectEnabled) {
            predictionResult.primaryAutocorrect
        } else {
            null
        }

        if (autoCandidate != null && token.isNotEmpty() && !autoCandidate.word.equals(token, ignoreCase = false)) {
            ic.deleteSurroundingText(token.length, 0)
            ic.commitText("${autoCandidate.word} ", 1)
            undoRecord = AutocorrectUndoRecord(token, autoCandidate.word, " ")
            personalDict.learnWord(autoCandidate.word, prevWord, isPrivateLearningDisabled, twoWordsBack)
        } else {
            if (token.isNotEmpty() && ergonomicsConfig.advancedModeEnabled) {
                personalDict.learnWord(token, prevWord, isPrivateLearningDisabled, twoWordsBack)
            }
            ic.commitText(" ", 1)
            undoRecord = null
        }

        lastSpaceUptimeMs = now
        refreshPredictions()
    }

    private fun applyPredictionCandidate(cand: PredictionCandidate) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(80, 0)?.toString().orEmpty()
        val after = ic.getTextAfterCursor(1, 0)?.toString().orEmpty()
        val token = SmartTypingLogic.extractTrailingWordToken(before)
        val prevWord = SmartTypingLogic.extractPreviousWord(before)
        val twoWordsBack = SmartTypingLogic.extractPreviousTwoWords(before)?.first
        if (token.isNotEmpty()) {
            ic.deleteSurroundingText(token.length, 0)
        }
        val needsSpace = !cand.isScriptConversion && !after.startsWith(" ")
        val out = cand.word + if (needsSpace) " " else ""
        ic.commitText(out, 1)
        personalDict.learnWord(cand.word, prevWord, isPrivateLearningDisabled, twoWordsBack)
        undoRecord = if (token.isNotEmpty() && !token.equals(cand.word, ignoreCase = true)) {
            AutocorrectUndoRecord(token, cand.word, if (needsSpace) " " else "")
        } else null
        refreshPredictions()
    }

    private fun tryUndoAutocorrect(): Boolean {
        val rec = undoRecord ?: return false
        val ic = currentInputConnection ?: return false
        val expected = rec.correctedToken + rec.appendedSeparator
        val before = ic.getTextBeforeCursor(expected.length, 0)?.toString().orEmpty()
        if (before == expected) {
            ic.deleteSurroundingText(expected.length, 0)
            ic.commitText(rec.originalToken + rec.appendedSeparator, 1)
            undoRecord = null
            refreshPredictions()
            return true
        }
        undoRecord = null
        return false
    }

    private fun handleBackspace() {
        if (tryUndoAutocorrect()) return
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
            refreshPredictions()
            return
        }
        val spec = WorldLanguageCatalog.get(activeLanguageId)
        val prevChar = ic.getTextBeforeCursor(1, 0)?.firstOrNull()
        if (spec.scriptFamily == ScriptFamily.HANGUL && prevChar != null && ScriptInputComposer.isHangulSyllable(prevChar)) {
            val decomposed = ScriptInputComposer.backspaceHangulSyllable(prevChar)
            ic.deleteSurroundingText(1, 0)
            if (decomposed != null) {
                ic.commitText(decomposed.toString(), 1)
            }
            refreshPredictions()
            return
        }
        ic.deleteSurroundingText(1, 0)
        refreshPredictions()
    }

    private fun handleBackspaceSwipeDeleteWords(wordCount: Int) {
        if (wordCount <= 0) return
        val ic = currentInputConnection ?: return
        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            undoRecord = null
            ic.commitText("", 1)
            refreshPredictions()
            return
        }
        val before = ic.getTextBeforeCursor(240, 0)?.toString().orEmpty()
        val delLen = SmartTypingLogic.computeWordDeleteLength(before, wordCount)
        if (delLen > 0) {
            undoRecord = null
            ic.deleteSurroundingText(delLen, 0)
            refreshPredictions()
        }
    }

    private fun moveCursorBySteps(steps: Int) {
        val keyCode = if (steps > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        val count = kotlin.math.abs(steps).coerceAtMost(12)
        if (isSelectMode) {
            val meta = KeyEvent.META_SHIFT_ON
            repeat(count) {
                val now = SystemClock.uptimeMillis()
                currentInputConnection?.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0, meta))
                currentInputConnection?.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0, meta))
            }
        } else {
            repeat(count) { sendDownUpKeyEvents(keyCode) }
        }
        refreshPredictions()
    }

    private fun handleEditPadAction(action: String) {
        val ic = currentInputConnection ?: return
        when (action) {
            "toggle_select" -> isSelectMode = !isSelectMode
            "select_all" -> ic.performContextMenuAction(android.R.id.selectAll)
            "copy" -> ic.performContextMenuAction(android.R.id.copy)
            "cut" -> ic.performContextMenuAction(android.R.id.cut)
            "paste" -> ic.performContextMenuAction(android.R.id.paste)
        }
    }

    private fun handleSwipeRecognition(
        path: List<Offset>,
        centers: Map<String, Offset>,
        settings: PlayerSettings
    ) {
        if (!settings.imeAdvancedModeEnabled) return
        serviceScope.launch {
            val matches = PredictiveAndSwipeEngine.recognizeSwipePath(
                context = applicationContext,
                pathPoints = path,
                keyCenters = centers,
                primaryLanguageId = activeLanguageId,
                activeLanguageIds = activeLanguageIds,
                personalDict = personalDict
            )
            val top = matches.firstOrNull() ?: return@launch
            val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
            val prevWord = SmartTypingLogic.extractPreviousWord(before)
            val twoWordsBack = SmartTypingLogic.extractPreviousTwoWords(before)?.first
            personalDict.learnWord(top.word, prevWord, isPrivateLearningDisabled, twoWordsBack)
            streamCommitToConnection(top.word, settings.typewriterAnimationEnabled)
            predictionResult = PredictionResult(primaryAutocorrect = null, slots = matches)
        }
    }

    private fun refreshPredictions() {
        predictJob?.cancel()
        if (!ergonomicsConfig.advancedModeEnabled) {
            predictionResult = PredictionResult()
            return
        }
        val ic = currentInputConnection
        val before = ic?.getTextBeforeCursor(80, 0)?.toString().orEmpty()
        val token = SmartTypingLogic.extractTrailingWordToken(before)
        val prevWord = SmartTypingLogic.extractPreviousWord(before)
        val prev2Word = SmartTypingLogic.extractPreviousTwoWords(before)?.first
        predictJob = serviceScope.launch {
            if (token.isNotEmpty()) {
                kotlinx.coroutines.delay(55L)
            }
            predictionResult = PredictiveAndSwipeEngine.predict(
                context = applicationContext,
                composingWord = token,
                previousWord = prevWord,
                primaryLanguageId = activeLanguageId,
                activeLanguageIds = activeLanguageIds,
                personalDict = personalDict,
                autocorrectEnabled = ergonomicsConfig.autocorrectEnabled,
                isPrivateLearningDisabled = isPrivateLearningDisabled,
                twoWordsBack = prev2Word,
                heightScale = ergonomicsConfig.heightScale,
                oneHandedSide = ergonomicsConfig.oneHandedSide
            )
        }
    }

    private fun handleEditorAction() {
        val ic = currentInputConnection ?: return
        val editorInfo = currentInputEditorInfo
        val actionId = (editorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        if (actionId != EditorInfo.IME_ACTION_NONE && actionId != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(actionId)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }

    private fun handleMicToggle(
        settings: PlayerSettings,
        strings: AppStrings
    ) {
        val nowUptime = SystemClock.uptimeMillis()
        if (nowUptime - lastMicToggleUptimeMs < 350L) return
        lastMicToggleUptimeMs = nowUptime
        if (isTranscribing) return
        if (micRecorder.isRecording.value) {
            val captureDurationMs = nowUptime - recordingStartedUptimeMs
            val sessionAtStart = inputSessionToken
            isTranscribing = true
            micTranscriptionJob?.cancel()
            micTranscriptionJob = serviceScope.launch {
                try {
                    val pcm = micRecorder.stopAndGetPcm()
                    if (captureDurationMs < 250L || !WhisperSttEngine.hasSpeechActivity(pcm)) {
                        if (isWindowVisible) {
                            translatorState = translatorState.copy(
                                noticeText = strings.keyboardVoiceNoSpeechNotice,
                                notice = KeyboardNotice(
                                    message = strings.keyboardVoiceNoSpeechNotice,
                                    action = KeyboardNoticeAction.RETRY_VOICE,
                                    isError = false
                                )
                            )
                        }
                        return@launch
                    }
                    val res = WhisperSttEngine.transcribeMicPcm(
                        context = applicationContext,
                        pcm16k = pcm,
                        preferredModelPath = settings.whisperModelPath,
                        languageHint = keyboardLayoutToAppLanguage(keyboardLayoutMode)
                    )
                    if (!isActive || !isWindowVisible || inputSessionToken != sessionAtStart) {
                        return@launch
                    }
                    res.onSuccess { text ->
                        val cleanText = WhisperSttEngine.sanitizeTranscriptText(text)
                        if (cleanText.isNotBlank()) {
                            translatorState = translatorState.copy(noticeText = null, notice = null)
                            streamCommitToConnection(cleanText, settings.typewriterAnimationEnabled)
                        } else {
                            translatorState = translatorState.copy(
                                noticeText = strings.keyboardVoiceNoSpeechNotice,
                                notice = KeyboardNotice(
                                    message = strings.keyboardVoiceNoSpeechNotice,
                                    action = KeyboardNoticeAction.RETRY_VOICE,
                                    isError = false
                                )
                            )
                        }
                    }.onFailure { err ->
                        val notice = if (err is WhisperModelNotInstalledException) {
                            KeyboardNotice(strings.whisperModelRequiredNotice, isError = true)
                        } else {
                            KeyboardNotice(
                                message = strings.keyboardVoiceErrorNotice,
                                action = KeyboardNoticeAction.RETRY_VOICE,
                                isError = true
                            )
                        }
                        translatorState = translatorState.copy(
                            noticeText = notice.message,
                            notice = notice
                        )
                    }
                } finally {
                    isTranscribing = false
                }
            }
        } else {
            if (MicPcmRecorder.hasRecordPermission(applicationContext)) {
                if (micRecorder.start(applicationContext)) {
                    recordingStartedUptimeMs = nowUptime
                    translatorState = translatorState.copy(noticeText = null, notice = null)
                } else {
                    translatorState = translatorState.copy(
                        noticeText = strings.micPermissionRequiredForIme,
                        notice = KeyboardNotice(
                            message = strings.micPermissionRequiredForIme,
                            action = KeyboardNoticeAction.OPEN_MIC_PERMISSION,
                            isError = true
                        )
                    )
                }
            } else {
                translatorState = translatorState.copy(
                    noticeText = strings.micPermissionRequiredForIme,
                    notice = KeyboardNotice(
                        message = strings.micPermissionRequiredForIme,
                        action = KeyboardNoticeAction.OPEN_MIC_PERMISSION,
                        isError = true
                    )
                )
                runCatching {
                    val intent = Intent(applicationContext, ImeMicPermissionActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(intent)
                }
            }
        }
    }

    private fun updateTranslationPair(
        source: AppLanguage,
        target: AppLanguage,
        kazakhNote: String
    ) {
        val showKazakhNotice = source == AppLanguage.KAZAKH || target == AppLanguage.KAZAKH
        translatorState = translatorState.copy(
            sourceLanguage = source,
            targetLanguage = target,
            noticeText = if (showKazakhNotice) kazakhNote else null,
            notice = if (showKazakhNotice) {
                KeyboardNotice(kazakhNote, KeyboardNoticeAction.USE_LOCAL_TRANSLATOR, isError = false)
            } else null
        )
        serviceScope.launch {
            preferences.updateImeTranslationPair(source, target)
        }
    }

    private fun extractTranslatableConnectionText(): String {
        val ic = currentInputConnection ?: return ""
        val selected = ic.getSelectedText(0)?.toString().orEmpty()
        return if (selected.isNotBlank()) {
            selected.trim()
        } else {
            val before = ic.getTextBeforeCursor(800, 0)?.toString().orEmpty()
            val after = ic.getTextAfterCursor(800, 0)?.toString().orEmpty()
            (before + after).trim()
        }
    }

    private fun handleRunTranslate(strings: AppStrings) {
        val sourceText = extractTranslatableConnectionText()
        if (sourceText.isEmpty()) {
            translatorState = translatorState.copy(
                isTranslating = false,
                previewText = "",
                noticeText = strings.translatorEmptyInputNotice,
                notice = KeyboardNotice(strings.translatorEmptyInputNotice)
            )
            return
        }

        translatorState = translatorState.copy(isTranslating = true, noticeText = null, notice = null)
        serviceScope.launch {
            val outcome = OfflineTranslator.translate(
                text = sourceText,
                source = translatorState.sourceLanguage,
                target = translatorState.targetLanguage
            )
            translatorState = when (outcome) {
                is TranslationOutcome.Success -> translatorState.copy(
                    isTranslating = false,
                    previewText = outcome.translatedText,
                    noticeText = null,
                    notice = null
                )
                is TranslationOutcome.OfflineFallback -> {
                    val msg = if (outcome.usedPartialGlossary) {
                        strings.keyboardTranslatorPartialNotice
                    } else {
                        strings.keyboardTranslatorFallbackNotice
                    }
                    translatorState.copy(
                        isTranslating = false,
                        previewText = outcome.translatedText,
                        noticeText = msg,
                        notice = KeyboardNotice(
                            message = msg,
                            action = KeyboardNoticeAction.RETRY_TRANSLATE,
                            isError = false
                        )
                    )
                }
                is TranslationOutcome.UnsupportedLanguage -> translatorState.copy(
                    isTranslating = false,
                    previewText = outcome.originalText,
                    noticeText = strings.translationKazakhOfflineNote,
                    notice = KeyboardNotice(
                        message = strings.translationKazakhOfflineNote,
                        action = KeyboardNoticeAction.USE_LOCAL_TRANSLATOR,
                        isError = false
                    )
                )
                is TranslationOutcome.Failure -> translatorState.copy(
                    isTranslating = false,
                    previewText = outcome.originalText,
                    noticeText = strings.offlineTranslationFailedNotice,
                    notice = KeyboardNotice(
                        message = strings.offlineTranslationFailedNotice,
                        action = KeyboardNoticeAction.RETRY_TRANSLATE,
                        isError = true
                    )
                )
            }
        }
    }

    private fun handleNoticeAction(
        action: KeyboardNoticeAction,
        settings: PlayerSettings,
        strings: AppStrings
    ) {
        when (action) {
            KeyboardNoticeAction.RETRY_VOICE,
            KeyboardNoticeAction.OPEN_MIC_PERMISSION -> {
                translatorState = translatorState.copy(noticeText = null, notice = null)
                if (!micRecorder.isRecording.value) {
                    handleMicToggle(settings, strings)
                }
            }
            KeyboardNoticeAction.RETRY_TRANSLATE -> handleRunTranslate(strings)
            KeyboardNoticeAction.USE_LOCAL_TRANSLATOR -> {
                val sourceText = extractTranslatableConnectionText()
                if (sourceText.isEmpty()) {
                    translatorState = translatorState.copy(
                        noticeText = strings.translatorEmptyInputNotice,
                        notice = KeyboardNotice(strings.translatorEmptyInputNotice)
                    )
                    return
                }
                val local = OfflineTranslator.translateWithLocalFallback(
                    text = sourceText,
                    source = translatorState.sourceLanguage,
                    target = translatorState.targetLanguage
                )
                if (local != null) {
                    val msg = if (local.second) {
                        strings.keyboardTranslatorPartialNotice
                    } else {
                        strings.keyboardTranslatorFallbackNotice
                    }
                    translatorState = translatorState.copy(
                        previewText = local.first,
                        noticeText = msg,
                        notice = KeyboardNotice(msg, isError = false)
                    )
                } else {
                    translatorState = translatorState.copy(
                        noticeText = strings.offlineTranslationFailedNotice,
                        notice = KeyboardNotice(strings.offlineTranslationFailedNotice, isError = false)
                    )
                }
            }
        }
    }

    private fun replaceConnectionTextWithTranslation(text: String, animateTypewriter: Boolean) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val ic: InputConnection = currentInputConnection ?: return
        streamingCommitJob?.cancel()
        undoRecord = null

        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            val beforeLen = ic.getTextBeforeCursor(2000, 0)?.length ?: 0
            val afterLen = ic.getTextAfterCursor(2000, 0)?.length ?: 0
            if (beforeLen > 0 || afterLen > 0) {
                ic.deleteSurroundingText(beforeLen, afterLen)
            }
        }
        streamCommitToConnection(clean, animateTypewriter, insertLeadingSpace = false)
    }

    private fun streamCommitToConnection(
        text: String,
        animateTypewriter: Boolean,
        insertLeadingSpace: Boolean = true
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val ic: InputConnection = currentInputConnection ?: return
        streamingCommitJob?.cancel()
        if (!animateTypewriter) {
            ic.commitText(clean, 1)
            refreshPredictions()
            return
        }
        streamingCommitJob = serviceScope.launch {
            val prefix = if (insertLeadingSpace &&
                ic.getTextBeforeCursor(1, 0)?.firstOrNull()?.isWhitespace() == false &&
                ic.getSelectedText(0).isNullOrEmpty()
            ) {
                " "
            } else {
                ""
            }
            if (prefix.isNotEmpty()) {
                currentInputConnection?.commitText(prefix, 1)
            }
            streamTypewriterCharacters(clean, charDelayMs = 24L) { ch ->
                currentInputConnection?.commitText(ch.toString(), 1)
            }
            refreshPredictions()
        }
    }
}
