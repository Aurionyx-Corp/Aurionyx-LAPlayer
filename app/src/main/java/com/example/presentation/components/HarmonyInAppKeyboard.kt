package com.example.presentation.components

import android.Manifest
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.preferences.PlayerPreferences
import com.example.data.preferences.PlayerSettings
import com.example.data.stt.MicPcmRecorder
import com.example.data.stt.WhisperModelNotInstalledException
import com.example.data.stt.WhisperSttEngine
import com.example.data.translate.OfflineTranslator
import com.example.data.translate.TranslationOutcome
import com.example.domain.model.AppLanguage
import com.example.ime.engine.KeyboardErgonomicsConfig
import com.example.ime.engine.KeyboardNotice
import com.example.ime.engine.KeyboardNoticeAction
import com.example.ime.engine.KeyboardToolbarPanel
import com.example.ime.engine.PersonalDictionaryStore
import com.example.ime.engine.PredictiveAndSwipeEngine
import com.example.ime.engine.PredictionResult
import com.example.ime.engine.SmartClipboardManager
import com.example.ime.engine.SmartTypingLogic
import com.example.ime.engine.copyToSystemClipboard
import com.example.ime.engine.predict
import com.example.ime.engine.recognizeSwipePath
import com.example.ime.engine.startMonitoring
import com.example.presentation.localization.AppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

fun HarmonyKeyboardController.syncWithSettings(settings: PlayerSettings) {
    syncErgonomicsConfig(
        config = KeyboardErgonomicsConfig(
            heightScale = settings.imeKeyboardHeightScale,
            oneHandedSide = settings.imeOneHandedSide,
            numberRowEnabled = settings.imeNumberRowEnabled,
            keyPetalEnabled = settings.imeKeyPetalEnabled,
            hapticsEnabled = settings.imeHapticsEnabled,
            soundClickEnabled = settings.imeSoundClickEnabled,
            autocorrectEnabled = settings.imeAutocorrectEnabled,
            swipeTypingEnabled = settings.imeSwipeTypingEnabled,
            activeLanguageIds = settings.imeActiveLanguageIds,
            advancedModeEnabled = settings.imeAdvancedModeEnabled,
            clipboardHistoryEnabled = settings.imeClipboardHistoryEnabled
        ),
        typewriterEnabled = settings.typewriterAnimationEnabled,
        translateSourceCode = settings.imeTranslateSourceCode,
        translateTargetCode = settings.imeTranslateTargetCode,
        recentEmojis = settings.imeRecentEmojis
    )
}

@Composable
fun HarmonyKeyboardHost(
    appLanguage: AppLanguage,
    controller: HarmonyKeyboardController = remember {
        HarmonyKeyboardController(defaultKeyboardLayoutFor(appLanguage))
    },
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    val focusManager = LocalFocusManager.current
    val context = LocalContext.current
    val preferences = remember(context) { PlayerPreferences(context.applicationContext) }
    val settings by preferences.settingsFlow.collectAsStateWithLifecycle(initialValue = PlayerSettings())

    LaunchedEffect(enabled) {
        if (!enabled && controller.isVisible) {
            controller.dismiss()
        }
    }

    LaunchedEffect(appLanguage) {
        controller.syncWithAppLanguage(appLanguage)
    }

    LaunchedEffect(settings) {
        controller.syncWithSettings(settings)
    }

    DisposableEffect(controller, focusManager) {
        controller.attachClearFocus {
            focusManager.clearFocus(force = true)
        }
        onDispose { }
    }

    BackHandler(enabled = enabled && controller.isVisible) {
        controller.dismiss()
    }

    CompositionLocalProvider(
        LocalHarmonyKeyboardController provides controller,
        LocalHarmonyKeyboardEnabled provides enabled
    ) {
        content()
    }
}

@Composable
fun HarmonyInAppKeyboardOverlay(
    controller: HarmonyKeyboardController,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { PlayerPreferences(context.applicationContext) }
    val recorder = remember { MicPcmRecorder() }
    val personalDict = remember(context) { PersonalDictionaryStore(context.applicationContext) }
    val clipboardManager = remember { SmartClipboardManager() }
    val clipboardEntries by clipboardManager.entries.collectAsStateWithLifecycle()

    val isMicRecording by recorder.isRecording.collectAsStateWithLifecycle()
    val micAmplitude by recorder.amplitude.collectAsStateWithLifecycle()
    var isTranscribing by remember { mutableStateOf(false) }
    var lastMicToggleUptimeMs by remember { mutableLongStateOf(0L) }
    var recordingStartedUptimeMs by remember { mutableLongStateOf(0L) }
    var activePanel by remember { mutableStateOf(KeyboardToolbarPanel.PREDICTIONS) }
    var predictionResult by remember { mutableStateOf(PredictionResult()) }
    var isSelectMode by remember { mutableStateOf(false) }

    var translatorState by remember {
        mutableStateOf(
            KeyboardTranslatorUiState(
                sourceLanguage = AppLanguage.fromCode(controller.imeTranslateSourceCode),
                targetLanguage = AppLanguage.fromCode(controller.imeTranslateTargetCode)
            )
        )
    }
    var typewriterJob by remember { mutableStateOf<Job?>(null) }
    var micTranscriptionJob by remember { mutableStateOf<Job?>(null) }
    val latestIsVisible by rememberUpdatedState(controller.isVisible)
    val latestFieldKey by rememberUpdatedState(controller.activeFieldKey)

    LaunchedEffect(controller.imeTranslateSourceCode, controller.imeTranslateTargetCode) {
        translatorState = translatorState.copy(
            sourceLanguage = AppLanguage.fromCode(controller.imeTranslateSourceCode),
            targetLanguage = AppLanguage.fromCode(controller.imeTranslateTargetCode)
        )
    }

    val shouldMonitorClipboard = controller.isVisible &&
        controller.ergonomics.advancedModeEnabled &&
        controller.ergonomics.clipboardHistoryEnabled
    LaunchedEffect(shouldMonitorClipboard) {
        if (shouldMonitorClipboard) {
            clipboardManager.startMonitoring(context.applicationContext, scope)
        } else {
            clipboardManager.stopMonitoring()
        }
    }

    LaunchedEffect(controller.ergonomics.advancedModeEnabled) {
        if (!controller.ergonomics.advancedModeEnabled &&
            (activePanel == KeyboardToolbarPanel.CLIPBOARD ||
                activePanel == KeyboardToolbarPanel.CURSOR_EDIT ||
                activePanel == KeyboardToolbarPanel.EMOJI)
        ) {
            activePanel = KeyboardToolbarPanel.PREDICTIONS
        }
    }

    LaunchedEffect(
        controller.ergonomics.advancedModeEnabled,
        controller.currentFieldText,
        controller.cursorIndex,
        controller.activeLanguageId,
        controller.activeLanguageIds,
        controller.ergonomics.autocorrectEnabled,
        controller.ergonomics.heightScale,
        controller.ergonomics.oneHandedSide,
        controller.isPrivateField
    ) {
        if (!controller.ergonomics.advancedModeEnabled) {
            predictionResult = PredictionResult()
            return@LaunchedEffect
        }
        val safeCursor = controller.cursorIndex.coerceIn(0, controller.currentFieldText.length)
        val before = controller.currentFieldText.substring(0, safeCursor)
        val token = SmartTypingLogic.extractTrailingWordToken(before)
        if (token.isNotEmpty()) {
            delay(55L)
        }
        val prev = SmartTypingLogic.extractPreviousWord(before)
        val prev2 = SmartTypingLogic.extractPreviousTwoWords(before)?.first
        predictionResult = PredictiveAndSwipeEngine.predict(
            context = context.applicationContext,
            composingWord = token,
            previousWord = prev,
            primaryLanguageId = controller.activeLanguageId,
            activeLanguageIds = controller.activeLanguageIds,
            personalDict = personalDict,
            autocorrectEnabled = controller.ergonomics.autocorrectEnabled,
            isPrivateLearningDisabled = controller.isPrivateField,
            twoWordsBack = prev2,
            heightScale = controller.ergonomics.heightScale,
            oneHandedSide = controller.ergonomics.oneHandedSide
        )
    }

    LaunchedEffect(controller.isVisible) {
        if (!controller.isVisible) {
            micTranscriptionJob?.cancel()
            micTranscriptionJob = null
            isTranscribing = false
            if (recorder.isRecording.value) {
                recorder.stopAndGetPcm()
            }
        }
    }

    val startVoiceCapture = remember(recorder, scope, context, strings) {
        {
            if (recorder.start(context)) {
                recordingStartedUptimeMs = SystemClock.uptimeMillis()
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
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceCapture()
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
    }

    val runInlineTranslate: () -> Unit = {
        val sourceText = controller.currentFieldText.trim()
        if (sourceText.isEmpty()) {
            translatorState = translatorState.copy(
                isTranslating = false,
                previewText = "",
                noticeText = strings.translatorEmptyInputNotice,
                notice = KeyboardNotice(strings.translatorEmptyInputNotice)
            )
        } else {
            translatorState = translatorState.copy(isTranslating = true, noticeText = null, notice = null)
            scope.launch {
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
    }

    DisposableEffect(Unit) {
        onDispose {
            micTranscriptionJob?.cancel()
            typewriterJob?.cancel()
            recorder.release()
            clipboardManager.stopMonitoring()
        }
    }

    val voiceState = when {
        isTranscribing -> KeyboardVoiceState.Transcribing
        isMicRecording -> KeyboardVoiceState.Listening(micAmplitude)
        else -> KeyboardVoiceState.Idle
    }

    AnimatedVisibility(
        visible = controller.isVisible,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(0.8f, Spring.StiffnessMediumLow)
        ) + fadeIn(spring(0.8f, Spring.StiffnessMediumLow)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = spring(0.8f, Spring.StiffnessMediumLow)
        ) + fadeOut(spring(0.8f, Spring.StiffnessMediumLow)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("harmony_in_app_keyboard")
    ) {
        MatteGlassKeyboardConsole(
            layoutMode = controller.layoutMode,
            isShiftOn = controller.isShiftOn,
            isSymbolsMode = controller.isSymbolsMode,
            actionLabel = controller.actionLabel,
            strings = strings,
            voiceState = voiceState,
            translatorState = translatorState,
            showImeSwitchButton = false,
            languageId = controller.activeLanguageId,
            activeLanguageIds = controller.activeLanguageIds,
            ergonomics = controller.ergonomics,
            predictionResult = predictionResult,
            undoRecord = controller.undoRecord,
            isPrivateLearningDisabled = controller.isPrivateField,
            clipboardEntries = clipboardEntries,
            activePanel = activePanel,
            isSelectMode = isSelectMode,
            recentEmojis = controller.imeRecentEmojis,
            onCharKey = { controller.inputCharacter(it) },
            onSpace = {
                val primary = if (controller.ergonomics.advancedModeEnabled) predictionResult.primaryAutocorrect else null
                controller.inputSpace(primary, personalDict)
            },
            onBackspace = { controller.backspace() },
            onBackspaceSwipeDeleteWords = { count -> controller.deleteWordsBeforeCursor(count) },
            onToggleShift = { controller.toggleShift() },
            onToggleSymbols = { controller.toggleSymbols() },
            onCycleLayout = { controller.cycleLayout(1) },
            onSelectLanguageId = { controller.selectLanguageId(it) },
            onSpaceQuickFlickLanguage = { dir -> controller.cycleLayout(dir) },
            onSpaceCursorScrub = { step -> controller.moveCursorHorizontal(step) },
            onSelectPrediction = { cand -> controller.applyPredictionCandidate(cand, personalDict) },
            onForgetPersonalWord = { cand ->
                personalDict.forgetWord(cand.word)
                val msg = "${strings.keyboardForgetWordHint}: ${cand.word}"
                translatorState = translatorState.copy(noticeText = msg, notice = KeyboardNotice(msg))
            },
            onUndoAutocorrect = { controller.undoLastAutocorrect() },
            onSwipeWordRecognized = { path, centers ->
                if (!controller.ergonomics.advancedModeEnabled) return@MatteGlassKeyboardConsole
                scope.launch {
                    val matches = PredictiveAndSwipeEngine.recognizeSwipePath(
                        context = context.applicationContext,
                        pathPoints = path,
                        keyCenters = centers,
                        primaryLanguageId = controller.activeLanguageId,
                        activeLanguageIds = controller.activeLanguageIds,
                        personalDict = personalDict
                    )
                    val top = matches.firstOrNull()
                    if (top != null) {
                        personalDict.learnWord(top.word, null, controller.isPrivateField)
                        typewriterJob?.cancel()
                        typewriterJob = scope.launch {
                            controller.inputTextWithTypewriter(top.word, replaceExisting = false)
                        }
                    }
                }
            },
            onPanelChange = { nextPanel ->
                activePanel = if (activePanel == nextPanel) KeyboardToolbarPanel.PREDICTIONS else nextPanel
                translatorState = translatorState.copy(isExpanded = activePanel == KeyboardToolbarPanel.TRANSLATOR)
            },
            onOneHandedSideChange = { side ->
                controller.updateOneHandedSide(side)
                scope.launch(Dispatchers.IO) {
                    preferences.updateImeOneHandedSide(side)
                }
            },
            onCursorMove = { dx, _ -> controller.moveCursorHorizontal(dx) },
            onEditAction = { action ->
                when (action) {
                    "toggle_select" -> isSelectMode = !isSelectMode
                    "select_all" -> isSelectMode = true
                    "copy" -> if (controller.currentFieldText.isNotEmpty()) {
                        clipboardManager.copyToSystemClipboard(context, controller.currentFieldText)
                        clipboardManager.addClip(controller.currentFieldText, controller.isPrivateField)
                    }
                    "cut" -> if (controller.currentFieldText.isNotEmpty()) {
                        clipboardManager.copyToSystemClipboard(context, controller.currentFieldText)
                        clipboardManager.addClip(controller.currentFieldText, controller.isPrivateField)
                        controller.clearAllText()
                    }
                    "paste" -> {
                        val latest = clipboardEntries.firstOrNull()?.text.orEmpty()
                        if (latest.isNotEmpty()) controller.insertPlainText(latest)
                    }
                }
            },
            onPasteClipboardEntry = { entry ->
                controller.insertPlainText(entry.text)
                activePanel = KeyboardToolbarPanel.PREDICTIONS
            },
            onToggleClipboardPin = { clipboardManager.togglePin(it) },
            onDeleteClipboardEntry = { clipboardManager.deleteEntry(it) },
            onClearClipboard = { clipboardManager.clearUnpinned() },
            onEmojiUsed = { glyph ->
                scope.launch(Dispatchers.IO) {
                    preferences.recordImeRecentEmoji(glyph)
                }
            },
            onSubmit = { controller.submit() },
            onCollapse = { controller.dismiss() },
            onSwitchSystemIme = {},
            onMicClick = {
                val nowUptime = SystemClock.uptimeMillis()
                if (nowUptime - lastMicToggleUptimeMs < 350L) return@MatteGlassKeyboardConsole
                lastMicToggleUptimeMs = nowUptime
                if (isTranscribing) return@MatteGlassKeyboardConsole
                if (isMicRecording) {
                    val captureDurationMs = nowUptime - recordingStartedUptimeMs
                    val capturedFieldKey = controller.activeFieldKey
                    isTranscribing = true
                    micTranscriptionJob?.cancel()
                    micTranscriptionJob = scope.launch {
                        try {
                            val pcm = recorder.stopAndGetPcm()
                            if (captureDurationMs < 250L || !WhisperSttEngine.hasSpeechActivity(pcm)) {
                                if (latestIsVisible) {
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
                            val hintLang = keyboardLayoutToAppLanguage(controller.layoutMode)
                            val res = WhisperSttEngine.transcribeMicPcm(
                                context = context,
                                pcm16k = pcm,
                                languageHint = hintLang
                            )
                            if (!isActive || !latestIsVisible || latestFieldKey != capturedFieldKey) {
                                return@launch
                            }
                            res.onSuccess { spoken ->
                                val cleanSpoken = WhisperSttEngine.sanitizeTranscriptText(spoken)
                                if (cleanSpoken.isNotBlank()) {
                                    translatorState = translatorState.copy(noticeText = null, notice = null)
                                    typewriterJob?.cancel()
                                    typewriterJob = scope.launch {
                                        controller.inputTextWithTypewriter(cleanSpoken, replaceExisting = false)
                                    }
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
                    if (MicPcmRecorder.hasRecordPermission(context)) {
                        startVoiceCapture()
                    } else {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            },
            onToggleTranslator = {
                val nextExpanded = !translatorState.isExpanded
                translatorState = translatorState.copy(isExpanded = nextExpanded, noticeText = null, notice = null)
                activePanel = if (nextExpanded) KeyboardToolbarPanel.TRANSLATOR else KeyboardToolbarPanel.PREDICTIONS
            },
            onSelectSourceLanguage = { lang ->
                val target = translatorState.targetLanguage
                val msg = if (lang == AppLanguage.KAZAKH) strings.translationKazakhOfflineNote else null
                translatorState = translatorState.copy(
                    sourceLanguage = lang,
                    noticeText = msg,
                    notice = msg?.let { KeyboardNotice(it, KeyboardNoticeAction.USE_LOCAL_TRANSLATOR) }
                )
                scope.launch(Dispatchers.IO) {
                    preferences.updateImeTranslationPair(lang, target)
                }
            },
            onSelectTargetLanguage = { lang ->
                val source = translatorState.sourceLanguage
                val msg = if (lang == AppLanguage.KAZAKH) strings.translationKazakhOfflineNote else null
                translatorState = translatorState.copy(
                    targetLanguage = lang,
                    noticeText = msg,
                    notice = msg?.let { KeyboardNotice(it, KeyboardNoticeAction.USE_LOCAL_TRANSLATOR) }
                )
                scope.launch(Dispatchers.IO) {
                    preferences.updateImeTranslationPair(source, lang)
                }
            },
            onSwapTranslationLanguages = {
                val newSource = translatorState.targetLanguage
                val newTarget = translatorState.sourceLanguage
                translatorState = translatorState.copy(
                    sourceLanguage = newSource,
                    targetLanguage = newTarget,
                    noticeText = null,
                    notice = null
                )
                scope.launch(Dispatchers.IO) {
                    preferences.updateImeTranslationPair(newSource, newTarget)
                }
            },
            onRunTranslate = runInlineTranslate,
            onInsertTranslation = { translated ->
                if (translated.isNotBlank()) {
                    typewriterJob?.cancel()
                    typewriterJob = scope.launch {
                        controller.inputTextWithTypewriter(
                            textToInsert = translated,
                            replaceExisting = true,
                            animateTypewriter = controller.typewriterAnimationEnabled
                        )
                    }
                }
            },
            onDismissNotice = {
                translatorState = translatorState.copy(noticeText = null, notice = null)
            },
            onNoticeAction = { action ->
                when (action) {
                    KeyboardNoticeAction.RETRY_VOICE,
                    KeyboardNoticeAction.OPEN_MIC_PERMISSION -> {
                        translatorState = translatorState.copy(noticeText = null, notice = null)
                        if (MicPcmRecorder.hasRecordPermission(context)) {
                            startVoiceCapture()
                        } else {
                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                    KeyboardNoticeAction.RETRY_TRANSLATE -> runInlineTranslate()
                    KeyboardNoticeAction.USE_LOCAL_TRANSLATOR -> {
                        val sourceText = controller.currentFieldText.trim()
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
        )
    }
}
