package com.example

import android.content.Context
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.PlayerPreferences
import com.example.data.stt.WhisperModelState
import com.example.domain.model.AppDestination
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.ime.engine.ClipboardEntry
import com.example.ime.engine.KeyboardErgonomicsConfig
import com.example.ime.engine.KeyboardToolbarPanel
import com.example.ime.engine.OneHandedSide
import com.example.ime.engine.PersonalDictionaryStore
import com.example.ime.engine.PredictionCandidate
import com.example.ime.engine.PredictionResult
import com.example.ime.engine.PredictiveAndSwipeEngine
import com.example.ime.engine.SmartClipboardManager
import com.example.ime.engine.SmartTypingLogic
import com.example.ime.engine.isPrivateInput
import com.example.ime.engine.predict
import com.example.ime.engine.recognizeSwipePath
import com.example.ime.lang.LanguagePackStatus
import com.example.ime.lang.ScriptFamily
import com.example.ime.lang.ScriptInputComposer
import com.example.ime.lang.WorldLanguageCatalog
import com.example.ime.lang.WorldLanguagePackManager
import com.example.presentation.components.HarmonyKeyboardController
import com.example.presentation.components.KeyboardLayoutMode
import com.example.presentation.components.KeyboardTranslatorUiState
import com.example.presentation.components.KeyboardVoiceState
import com.example.presentation.components.LiquidBottomNavigation
import com.example.presentation.components.MatteGlassKeyboardConsole
import com.example.presentation.components.OfflineSpeechAndKeyboardSettingsSection
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.screens.EqSettingsSubTab
import com.example.presentation.screens.EqualizerScreen
import com.example.presentation.theme.LiquidGlassTheme
import com.example.presentation.viewmodel.PlayerUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FlagshipKeyboardEngineAndUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val strings = LocalizedStrings.get(AppLanguage.ENGLISH)

    @Test
    fun hybridWorldCatalog_bundlesTop25ScriptsAndCachesRarePackOnDemand() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bundled = WorldLanguageCatalog.allLanguages.filter { it.isBundledTop25 }
        val downloadable = WorldLanguageCatalog.allLanguages.filter { !it.isBundledTop25 }

        assertTrue("Expected at least 25 bundled languages", bundled.size >= 25)
        assertTrue("Expected downloadable rare languages", downloadable.isNotEmpty())

        val families = WorldLanguageCatalog.allLanguages.map { it.scriptFamily }.toSet()
        assertTrue(ScriptFamily.LATIN_QWERTZ in families)
        assertTrue(ScriptFamily.LATIN_AZERTY in families)
        assertTrue(ScriptFamily.ARABIC_RTL in families)
        assertTrue(ScriptFamily.HEBREW_RTL in families)
        assertTrue(ScriptFamily.DEVANAGARI in families)
        assertTrue(ScriptFamily.HANGUL in families)
        assertTrue(ScriptFamily.KANA_ROMAJI in families)
        assertTrue(ScriptFamily.PINYIN in families)
        assertTrue(ScriptFamily.GREEK in families)
        assertTrue(ScriptFamily.GEORGIAN in families)
        assertTrue(ScriptFamily.ARMENIAN in families)
        assertTrue(ScriptFamily.THAI in families)

        val rareId = "sv"
        val packFile = File(File(context.filesDir, "ime_language_packs"), "$rareId.json")
        packFile.delete()
        WorldLanguagePackManager.refreshCachedPackStates(context)
        assertEquals(LanguagePackStatus.NotDownloaded, WorldLanguagePackManager.packStatuses.value[rareId])

        val downloadResult = WorldLanguagePackManager.downloadLanguagePack(context, rareId)
        assertTrue(downloadResult.isSuccess)
        assertTrue(packFile.exists())
        assertEquals(LanguagePackStatus.Downloaded, WorldLanguagePackManager.packStatuses.value[rareId])

        WorldLanguagePackManager.removeDownloadedPack(context, rareId)
        assertEquals(LanguagePackStatus.NotDownloaded, WorldLanguagePackManager.packStatuses.value[rareId])
    }

    @Test
    fun scriptComposers_composeHangulKanaAndPinyinAccurately() {
        // Hangul: ㅎ + ㅏ -> 하 + ㄴ -> 한, then backspace 한 -> 하
        val (rep1, ch1) = ScriptInputComposer.composeHangul('ㅎ', 'ㅏ')
        assertEquals(1, rep1)
        assertEquals("하", ch1)
        val (rep2, ch2) = ScriptInputComposer.composeHangul('하', 'ㄴ')
        assertEquals(1, rep2)
        assertEquals("한", ch2)
        assertEquals('하', ScriptInputComposer.backspaceHangulSyllable('한'))

        // Romaji -> Kana + Kanji suggestions
        assertEquals("おんがく", ScriptInputComposer.convertRomajiToKana("ongaku"))
        assertTrue(ScriptInputComposer.getKanaCandidates("ari").any { it.contains("ありがとう") })

        // Pinyin -> Hanzi
        assertTrue(ScriptInputComposer.getPinyinCandidates("nihao").contains("你好"))
        assertTrue(ScriptInputComposer.getPinyinCandidates("yinyue").contains("音乐"))
    }

    @Test
    fun multilingualPrediction_autocorrectsWithBackspaceUndoAndRespectsPrivacyMode() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dictFile = File(context.filesDir, "ime_personal_dict.json")
        dictFile.delete()
        val personalDict = PersonalDictionaryStore(context)

        // 1. Verify password & no-personalized-learning detection
        val pwdInfo = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        assertTrue(SmartTypingLogic.isPrivateInput(pwdInfo))
        val incognitoInfo = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
        }
        assertTrue(SmartTypingLogic.isPrivateInput(incognitoInfo))

        // 2. Private mode MUST block learning personal words
        personalDict.learnWord("MySecretPassWord", previousWord = null, isPrivateLearningDisabled = true)
        assertFalse(personalDict.snapshotWords().containsKey("mysecretpassword"))

        // 3. Normal mode learns personal word and allows forgetting
        personalDict.learnWord("aurionyx", previousWord = "listen", isPrivateLearningDisabled = false)
        assertTrue(personalDict.snapshotWords().containsKey("aurionyx"))
        personalDict.forgetWord("aurionyx")
        assertFalse(personalDict.snapshotWords().containsKey("aurionyx"))

        // 4. Simultaneous 3-language prediction ("en", "ru", "pl") without switching layouts
        val ruInEnResult = PredictiveAndSwipeEngine.predict(
            context = context,
            composingWord = "прив",
            previousWord = null,
            primaryLanguageId = "en",
            activeLanguageIds = listOf("en", "ru", "pl"),
            personalDict = personalDict,
            autocorrectEnabled = true,
            isPrivateLearningDisabled = false
        )
        assertTrue(ruInEnResult.slots.any { it.word.equals("привет", ignoreCase = true) })

        // 5. Spatial typo autocorrect ("musuc" -> "music") + Backspace undo in controller
        val typoResult = PredictiveAndSwipeEngine.predict(
            context = context,
            composingWord = "musuc",
            previousWord = null,
            primaryLanguageId = "en",
            activeLanguageIds = listOf("en", "ru", "pl"),
            personalDict = personalDict,
            autocorrectEnabled = true,
            isPrivateLearningDisabled = false
        )
        assertEquals("music", typoResult.primaryAutocorrect?.word)

        val controller = HarmonyKeyboardController(KeyboardLayoutMode.EN)
        var fieldVal = "musuc"
        controller.attachField(
            fieldKey = "test",
            value = fieldVal,
            onValueChange = { fieldVal = it },
            actionLabel = "Done",
            numericOnly = false,
            onDone = null
        )
        controller.inputSpace(typoResult.primaryAutocorrect, personalDict)
        assertEquals("music ", fieldVal)
        assertNotNull(controller.undoRecord)

        controller.backspace()
        assertEquals("musuc ", fieldVal)
        assertNull(controller.undoRecord)
    }

    @Test
    fun glideSwipeDecoder_recognizesSwipedWordAcrossKeyCenters() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val personalDict = PersonalDictionaryStore(context)
        val keyCenters = mapOf(
            "m" to Offset(420f, 300f),
            "u" to Offset(360f, 100f),
            "s" to Offset(120f, 200f),
            "i" to Offset(410f, 100f),
            "c" to Offset(220f, 300f)
        )
        val swipePath = listOf(
            Offset(420f, 300f),
            Offset(390f, 200f),
            Offset(360f, 100f),
            Offset(240f, 150f),
            Offset(120f, 200f),
            Offset(265f, 150f),
            Offset(410f, 100f),
            Offset(315f, 200f),
            Offset(220f, 300f)
        )
        val matches = PredictiveAndSwipeEngine.recognizeSwipePath(
            context = context,
            pathPoints = swipePath,
            keyCenters = keyCenters,
            primaryLanguageId = "en",
            activeLanguageIds = listOf("en", "pl", "ru"),
            personalDict = personalDict
        )
        assertTrue("Expected 'music' in swipe matches: $matches", matches.any { it.word == "music" })
    }

    @Test
    fun smartClipboard_enforces20ItemCapAndExpiresSensitiveOtpIn60Seconds() {
        var fakeNow = 1_000_000L
        val clipboard = SmartClipboardManager(timeProvider = { fakeNow })

        // Add sensitive 6-digit OTP code
        clipboard.addClip("482910")
        assertTrue(clipboard.entries.value.first().isSensitive)
        assertNotNull(clipboard.entries.value.first().expiresAtMs)

        // Advance 30s -> still alive
        fakeNow += 30_000L
        clipboard.purgeExpired()
        assertEquals(1, clipboard.entries.value.size)

        // Advance past 60s -> sensitive OTP deleted automatically
        fakeNow += 31_000L
        clipboard.purgeExpired()
        assertTrue(clipboard.entries.value.isEmpty())

        // Add 25 normal clips -> capped strictly at 20 unpinned entries
        for (i in 1..25) {
            clipboard.addClip("Sample clip line $i")
        }
        assertEquals(20, clipboard.entries.value.size)
        assertEquals("Sample clip line 25", clipboard.entries.value.first().text)
    }

    @Test
    fun smartTypingLogic_doubleSpaceBecomesPeriod() {
        assertTrue(
            SmartTypingLogic.shouldDoubleSpaceBecomePeriod(
                beforeCursor = "hello ",
                lastSpaceUptimeMs = 1000L,
                nowMs = 1250L
            )
        )
        assertFalse(
            SmartTypingLogic.shouldDoubleSpaceBecomePeriod(
                beforeCursor = "hello ",
                lastSpaceUptimeMs = 1000L,
                nowMs = 2000L
            )
        )
    }

    @Test
    fun matteGlassKeyboardConsole_rendersPowerPanelsPredictionsAndSpacebarGestures() {
        var activePanel by mutableStateOf(KeyboardToolbarPanel.PREDICTIONS)
        var oneHandedSide by mutableStateOf(OneHandedSide.OFF)
        var cursorMoves = 0
        var flickLangCount = 0

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.WATER_ON_SAND) {
                MatteGlassKeyboardConsole(
                    layoutMode = KeyboardLayoutMode.EN,
                    isShiftOn = false,
                    isSymbolsMode = false,
                    actionLabel = "Done",
                    strings = strings,
                    voiceState = KeyboardVoiceState.Idle,
                    translatorState = KeyboardTranslatorUiState(),
                    showImeSwitchButton = false,
                    languageId = "en",
                    activeLanguageIds = listOf("en", "ru", "ar"),
                    ergonomics = KeyboardErgonomicsConfig(
                        numberRowEnabled = true,
                        oneHandedSide = oneHandedSide,
                        advancedModeEnabled = true,
                        clipboardHistoryEnabled = true
                    ),
                    predictionResult = PredictionResult(
                        primaryAutocorrect = PredictionCandidate("music", "en", isAutocorrectPrimary = true),
                        slots = listOf(
                            PredictionCandidate("musician", "en"),
                            PredictionCandidate("music", "en", isAutocorrectPrimary = true),
                            PredictionCandidate("sound", "en")
                        )
                    ),
                    isPrivateLearningDisabled = true,
                    clipboardEntries = listOf(
                        ClipboardEntry(
                            id = "clip-1",
                            text = "LAPlayer Track Note",
                            createdAtMs = 1_000L
                        )
                    ),
                    activePanel = activePanel,
                    onCharKey = {},
                    onSpace = {},
                    onBackspace = {},
                    onToggleShift = {},
                    onToggleSymbols = {},
                    onCycleLayout = {},
                    onSpaceQuickFlickLanguage = { flickLangCount++ },
                    onSpaceCursorScrub = { cursorMoves += kotlin.math.abs(it) },
                    onPanelChange = { activePanel = it },
                    onOneHandedSideChange = { oneHandedSide = it },
                    onSubmit = {},
                    onCollapse = {},
                    onSwitchSystemIme = {},
                    onMicClick = {},
                    onToggleTranslator = {},
                    onSelectSourceLanguage = {},
                    onSelectTargetLanguage = {},
                    onSwapTranslationLanguages = {},
                    onRunTranslate = {},
                    onInsertTranslation = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        // Prediction strip, private badge, and top number row visible
        composeTestRule.onNodeWithTag("keyboard_predictions_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("keyboard_private_mode_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("keyboard_number_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("keyboard_num_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("keyboard_prediction_slot_1").assertIsDisplayed()

        // Smooth horizontal drag across Spacebar (>16.dp) moves cursor cleanly
        composeTestRule.onNodeWithTag("keyboard_space_btn").performTouchInput {
            down(center)
            advanceEventTime(200L)
            moveBy(Offset(140f, 0f), delayMillis = 120L)
            up()
        }
        composeTestRule.waitForIdle()
        assertTrue("Expected cursor scrub steps > 0", cursorMoves > 0)
        assertEquals("Smooth cursor scrub must not flip language", 0, flickLangCount)

        // Toggle Clipboard Panel
        composeTestRule.onNodeWithTag("keyboard_clipboard_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("keyboard_clipboard_panel").assertIsDisplayed()
        composeTestRule.onNodeWithText("LAPlayer Track Note").assertIsDisplayed()

        // Toggle Precision Edit Pad
        composeTestRule.onNodeWithTag("keyboard_edit_pad_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("keyboard_edit_pad_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_pad_select_all").assertIsDisplayed()

        // Toggle Searchable Emoji Panel (balanced rows with no empty slots)
        composeTestRule.onNodeWithTag("keyboard_emoji_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("keyboard_emoji_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("keyboard_emoji_rows").assertIsDisplayed()
        composeTestRule.onNodeWithTag("keyboard_emoji_search_input").performTextInput("music")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("keyboard_emoji_item_🎧").assertIsDisplayed()
        composeTestRule.onNodeWithTag("keyboard_emoji_item_🎶").assertIsDisplayed()

        // Return to keys and enable One-Handed Mode rail
        composeTestRule.onNodeWithTag("keyboard_emoji_abc_btn").performClick()
        composeTestRule.onNodeWithTag("keyboard_one_handed_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("keyboard_one_handed_rail").assertIsDisplayed()
    }

    @Test
    fun matteGlassKeyboardConsole_hidesAdvancedPanelsWhenAdvancedModeDisabled() {
        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.WATER_ON_SAND) {
                MatteGlassKeyboardConsole(
                    layoutMode = KeyboardLayoutMode.EN,
                    isShiftOn = false,
                    isSymbolsMode = false,
                    actionLabel = "Done",
                    strings = strings,
                    voiceState = KeyboardVoiceState.Idle,
                    translatorState = KeyboardTranslatorUiState(),
                    showImeSwitchButton = false,
                    ergonomics = KeyboardErgonomicsConfig(
                        advancedModeEnabled = false,
                        numberRowEnabled = true
                    ),
                    onCharKey = {},
                    onSpace = {},
                    onBackspace = {},
                    onToggleShift = {},
                    onToggleSymbols = {},
                    onCycleLayout = {},
                    onSubmit = {},
                    onCollapse = {},
                    onSwitchSystemIme = {},
                    onMicClick = {},
                    onToggleTranslator = {},
                    onSelectSourceLanguage = {},
                    onSelectTargetLanguage = {},
                    onSwapTranslationLanguages = {},
                    onRunTranslate = {},
                    onInsertTranslation = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("keyboard_utility_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("keyboard_power_tools_bar").assertDoesNotExist()
        composeTestRule.onNodeWithTag("keyboard_predictions_bar").assertDoesNotExist()
    }

    @Test
    fun settingsSection_displaysWorldCatalogAndErgonomicsControls() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PlayerPreferences(context.applicationContext)
        prefs.updateImeAdvancedModeEnabled(false)
        prefs.updateImeAutocorrectEnabled(true)
        prefs.updateImeClipboardHistoryEnabled(true)

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OfflineSpeechAndKeyboardSettingsSection(
                        strings = strings,
                        whisperModelState = WhisperModelState.NotInstalled,
                        downloadedTranslationLanguages = emptySet(),
                        typewriterAnimationEnabled = true,
                        onDownloadWhisperModel = {},
                        onImportWhisperModel = {},
                        onDeleteWhisperModel = {},
                        onToggleTranslationPack = {},
                        onTypewriterAnimationChange = {}
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        // Advanced mode defaults OFF -> heavy language catalog & ergonomics cards are hidden
        composeTestRule.onNodeWithTag("settings_advanced_mode_toggle")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsOff()
        composeTestRule.onNodeWithTag("settings_languages_catalog_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_keyboard_ergonomics_card").assertDoesNotExist()

        // Enable Advanced Mode -> catalog, clipboard toggle, and ergonomics controls appear and toggle cleanly
        composeTestRule.onNodeWithTag("settings_advanced_mode_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_advanced_mode_toggle").assertIsOn()

        composeTestRule.onNodeWithTag("settings_languages_catalog_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_lang_pack_ar").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_lang_tab_world").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_lang_pack_sv").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_keyboard_ergonomics_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_kb_autocorrect_toggle").performScrollTo().assertIsDisplayed().assertIsOn()
        composeTestRule.onNodeWithTag("settings_kb_autocorrect_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_kb_autocorrect_toggle").assertIsOff()

        composeTestRule.onNodeWithTag("settings_kb_clipboard_toggle").performScrollTo().assertIsDisplayed().assertIsOn()
        composeTestRule.onNodeWithTag("settings_kb_clipboard_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_kb_clipboard_toggle").assertIsOff()

        composeTestRule.onNodeWithTag("settings_kb_swipe_toggle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_kb_petal_toggle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_kb_number_row_toggle").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_kb_height_slider").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun smartPunctuationAndTranslatorReplace_workCleanlyWithoutSpuriousSpaces() = runTest {
        // Smart punctuation unit checks: single trailing space before , . ! ? : ; is removed
        assertEquals(1 to ",", SmartTypingLogic.applySmartPunctuation("hello ", ","))
        assertEquals(1 to ".", SmartTypingLogic.applySmartPunctuation("hello ", "."))
        assertEquals(1 to "!", SmartTypingLogic.applySmartPunctuation("wow ", "!"))
        assertEquals(1 to "?", SmartTypingLogic.applySmartPunctuation("why ", "?"))
        assertEquals(1 to ":", SmartTypingLogic.applySmartPunctuation("note ", ":"))
        assertEquals(1 to ";", SmartTypingLogic.applySmartPunctuation("part ", ";"))
        // Ellipsis and decimals are untouched
        assertEquals(0 to ".", SmartTypingLogic.applySmartPunctuation("wait..", "."))
        assertEquals(0 to ".", SmartTypingLogic.applySmartPunctuation("3", "."))

        // End-to-end controller check + translator replacement
        val controller = HarmonyKeyboardController(KeyboardLayoutMode.EN)
        var fieldVal = "hello "
        controller.attachField(
            fieldKey = "punct",
            value = fieldVal,
            onValueChange = { fieldVal = it },
            actionLabel = "Done",
            numericOnly = false,
            onDone = null
        )
        controller.inputCharacter(",")
        assertEquals("hello,", fieldVal)

        controller.inputTextWithTypewriter(
            textToInsert = "Привет",
            replaceExisting = true,
            animateTypewriter = false
        )
        assertEquals("Привет", fieldVal)
    }

    @Test
    fun trigramLearningAndDynamicKeyCoords_respectPrivacyAndAdaptToErgonomics() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dictFile = File(context.filesDir, "ime_personal_dict.json")
        dictFile.delete()
        val dict = PersonalDictionaryStore(context)

        // Learn trigram ("listen", "to") -> "flac"
        dict.learnWord(
            word = "flac",
            previousWord = "to",
            isPrivateLearningDisabled = false,
            twoWordsBack = "listen"
        )
        assertEquals(listOf("flac"), dict.getTrigramNext("listen", "to"))

        // Privacy mode blocks trigram learning
        dict.learnWord(
            word = "secretcode",
            previousWord = "pin",
            isPrivateLearningDisabled = true,
            twoWordsBack = "my"
        )
        assertTrue(dict.getTrigramNext("my", "pin").isEmpty())

        // Trigram boosts next-word prediction when composing word is empty
        val nextPred = PredictiveAndSwipeEngine.predict(
            context = context,
            composingWord = "",
            previousWord = "to",
            twoWordsBack = "listen",
            primaryLanguageId = "en",
            activeLanguageIds = listOf("en", "pl", "ru"),
            personalDict = dict,
            autocorrectEnabled = true,
            isPrivateLearningDisabled = false
        )
        assertTrue(nextPred.slots.any { it.word == "flac" })

        // Dynamic key coordinates shift smoothly with heightScale and OneHandedSide
        val enSpec = WorldLanguageCatalog.get("en")
        val normalCoords = PredictiveAndSwipeEngine.normalizedKeyPositionsFor(enSpec, heightScale = 1.0f, oneHandedSide = OneHandedSide.OFF)
        val tallRightCoords = PredictiveAndSwipeEngine.normalizedKeyPositionsFor(enSpec, heightScale = 1.25f, oneHandedSide = OneHandedSide.RIGHT)
        assertTrue((tallRightCoords["a"]?.second ?: 0f) > (normalCoords["a"]?.second ?: 0f))
        assertTrue((tallRightCoords["q"]?.first ?: 0f) > (normalCoords["q"]?.first ?: 0f))
    }

    @Test
    fun bottomNavigation_showsOnlyAudioAndSettingsByDefaultAndUnlocksVideoRadioInAdvancedMode() {
        var advancedMode by mutableStateOf(false)

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                LiquidBottomNavigation(
                    currentDestination = AppDestination.LIBRARY,
                    onDestinationSelected = {},
                    strings = strings,
                    advancedModeEnabled = advancedMode
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_audio_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_settings_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_video_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("nav_radio_btn").assertDoesNotExist()

        advancedMode = true
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_audio_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_video_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_radio_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_settings_btn").assertIsDisplayed()
    }

    @Test
    fun equalizerScreen_keepsSettingsSimpleByDefaultAndRevealsAdvancedModulesWhenEnabled() {
        var uiState by mutableStateOf(PlayerUiState(advancedModeEnabled = false))

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                EqualizerScreen(
                    uiState = uiState,
                    presets = emptyList(),
                    strings = strings,
                    initialTab = EqSettingsSubTab.EQUALIZER,
                    onBack = {},
                    onSelectPreset = {},
                    onSaveCustomPreset = {},
                    onBandGainChange = { _, _ -> },
                    onPitchChange = {},
                    onSpeedChange = {},
                    onBassBoostChange = {},
                    onVirtualizerChange = {},
                    onReplayGainChange = {},
                    onCrossfadeChange = {},
                    onThemeChange = {},
                    onLanguageChange = {},
                    onVisualizerModeChange = {},
                    onScanMedia = {},
                    onAdvancedModeChange = { enabled ->
                        uiState = uiState.copy(advancedModeEnabled = enabled)
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        // Simplified mode forces Settings screen, hides Equalizer/Sound Effects sub-tabs & heavy cards
        composeTestRule.onNodeWithTag("settings_advanced_mode_toggle").assertIsDisplayed().assertIsOff()
        composeTestRule.onNodeWithTag("settings_basic_scan_media_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("active_theme_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_whisper_model_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_profile_backup_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("settings_security_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("eq_reset_flat_btn").assertDoesNotExist()

        // Toggle Advanced Mode ON -> advanced settings modules & compact Keyboard tab become accessible
        composeTestRule.onNodeWithTag("settings_advanced_mode_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_advanced_mode_toggle").assertIsOn()
        composeTestRule.onNodeWithTag("eq_subtab_keyboard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_open_batch_converter_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_profile_backup_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_security_card").performScrollTo().assertIsDisplayed()

        // Switch to compact Keyboard tab -> Whisper & Keyboard settings appear cleanly
        composeTestRule.onNodeWithTag("eq_subtab_keyboard").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_whisper_model_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun backspaceWordSwipe_computesWordDeleteLengthAndControllerDeletesWords() {
        assertEquals(6, SmartTypingLogic.computeWordDeleteLength("hello world ", 1))
        assertEquals(12, SmartTypingLogic.computeWordDeleteLength("hello world ", 2))
        assertEquals(1, SmartTypingLogic.computeWordDeleteLength("one, two!", 1))
        assertEquals(4, SmartTypingLogic.computeWordDeleteLength("one, two!", 2))
        assertEquals(0, SmartTypingLogic.computeWordDeleteLength("", 1))

        val controller = HarmonyKeyboardController(KeyboardLayoutMode.EN)
        var fieldText = "listen flac music "
        controller.attachField(
            fieldKey = "swipe_del",
            value = fieldText,
            onValueChange = { fieldText = it },
            actionLabel = "Done",
            numericOnly = false,
            onDone = null
        )

        controller.deleteWordsBeforeCursor(1)
        assertEquals("listen flac ", fieldText)

        controller.deleteWordsBeforeCursor(2)
        assertEquals("", fieldText)
    }

    @Test
    fun recentEmojis_persistOrderedUniqueCappedAndRenderInRecentCategoryTab() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = PlayerPreferences(context.applicationContext)

        repeat(26) { idx ->
            prefs.recordImeRecentEmoji("E$idx")
        }
        prefs.recordImeRecentEmoji("E2")
        val updated = prefs.settingsFlow.first().imeRecentEmojis
        assertEquals(24, updated.size)
        assertEquals("E2", updated.first())
        assertEquals(1, updated.count { item -> item == "E2" })

        var pickedEmoji = ""
        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                com.example.presentation.components.keyboard.KeyboardEmojiPanel(
                    strings = strings,
                    fnKeyBg = androidx.compose.ui.graphics.Color(0x22FFFFFF),
                    keyBg = androidx.compose.ui.graphics.Color(0x33FFFFFF),
                    borderColor = androidx.compose.ui.graphics.Color(0x33FFFFFF),
                    recentEmojis = listOf("🎧", "🔥"),
                    onSelectEmoji = { pickedEmoji = it },
                    onBackspace = {},
                    onClosePanel = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("keyboard_emoji_cat_RECENT").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("keyboard_emoji_item_🎧").performClick()
        assertEquals("🎧", pickedEmoji)
    }

    @Test
    fun equalizerScreen_preservesSelectedSubTabAcrossRecomposition() {
        var selectedSubTab by mutableStateOf(EqSettingsSubTab.KEYBOARD)
        var uiState by mutableStateOf(PlayerUiState(advancedModeEnabled = true))

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.DEEP_OCEAN) {
                EqualizerScreen(
                    uiState = uiState,
                    presets = emptyList(),
                    strings = strings,
                    selectedTab = selectedSubTab,
                    onSelectSubTab = { selectedSubTab = it },
                    onBack = {},
                    onSelectPreset = {},
                    onSaveCustomPreset = {},
                    onBandGainChange = { _, _ -> },
                    onPitchChange = {},
                    onSpeedChange = {},
                    onBassBoostChange = {},
                    onVirtualizerChange = {},
                    onReplayGainChange = {},
                    onCrossfadeChange = {},
                    onThemeChange = {},
                    onLanguageChange = {},
                    onVisualizerModeChange = {},
                    onScanMedia = {},
                    onAdvancedModeChange = { enabled ->
                        uiState = uiState.copy(advancedModeEnabled = enabled)
                    }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_whisper_model_card").performScrollTo().assertIsDisplayed()
        selectedSubTab = EqSettingsSubTab.EQUALIZER
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("eq_reset_flat_btn").assertIsDisplayed()
    }
}
