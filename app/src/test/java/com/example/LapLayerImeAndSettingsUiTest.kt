package com.example

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.stt.WhisperModelState
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.ime.ALKeyboardService
import com.example.ime.ImeStatusHelper
import com.example.ime.engine.KeyboardNotice
import com.example.ime.engine.KeyboardNoticeAction
import com.example.presentation.components.KeyboardLayoutMode
import com.example.presentation.components.KeyboardTranslatorUiState
import com.example.presentation.components.KeyboardVoiceState
import com.example.presentation.components.MatteGlassKeyboardConsole
import com.example.presentation.components.OfflineSpeechAndKeyboardSettingsSection
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.theme.LiquidGlassTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LapLayerImeAndSettingsUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val strings = LocalizedStrings.get(AppLanguage.ENGLISH)

    @Test
    fun alKeyboardService_isRegisteredWithBindInputMethodPermission() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val component = ComponentName(context, ALKeyboardService::class.java)
        val serviceInfo = context.packageManager.getServiceInfo(component, PackageManager.GET_META_DATA)
        assertEquals("android.permission.BIND_INPUT_METHOD", serviceInfo.permission)

        val shortId = "${context.packageName}/${ALKeyboardService::class.java.name}"
        assertTrue(ImeStatusHelper.matchesImeId(shortId, context.packageName, ALKeyboardService::class.java.name))
        assertTrue(
            ImeStatusHelper.isImeIdInEnabledList(
                "com.other/.OtherIme:$shortId",
                context.packageName,
                ALKeyboardService::class.java.name
            )
        )
        assertFalse(
            ImeStatusHelper.isImeIdInEnabledList(
                "com.other/.OtherIme",
                context.packageName,
                ALKeyboardService::class.java.name
            )
        )
    }

    @Test
    fun matteGlassKeyboardConsole_showsMicButtonAndTogglesTranslatorBarWithNoticeAction() {
        var translatorState by mutableStateOf(
            KeyboardTranslatorUiState(
                isExpanded = false,
                sourceLanguage = AppLanguage.ENGLISH,
                targetLanguage = AppLanguage.RUSSIAN
            )
        )
        var micClicked = false
        var capturedAction: KeyboardNoticeAction? = null

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.WATER_ON_SAND) {
                MatteGlassKeyboardConsole(
                    layoutMode = KeyboardLayoutMode.EN,
                    isShiftOn = false,
                    isSymbolsMode = false,
                    actionLabel = "Done",
                    strings = strings,
                    voiceState = KeyboardVoiceState.Idle,
                    translatorState = translatorState,
                    showImeSwitchButton = true,
                    onCharKey = {},
                    onSpace = {},
                    onBackspace = {},
                    onToggleShift = {},
                    onToggleSymbols = {},
                    onCycleLayout = {},
                    onSubmit = {},
                    onCollapse = {},
                    onSwitchSystemIme = {},
                    onMicClick = { micClicked = true },
                    onToggleTranslator = {
                        translatorState = translatorState.copy(isExpanded = !translatorState.isExpanded)
                    },
                    onSelectSourceLanguage = {},
                    onSelectTargetLanguage = {},
                    onSwapTranslationLanguages = {},
                    onRunTranslate = {
                        translatorState = translatorState.copy(
                            noticeText = strings.translationKazakhOfflineNote,
                            notice = KeyboardNotice(
                                message = strings.translationKazakhOfflineNote,
                                action = KeyboardNoticeAction.USE_LOCAL_TRANSLATOR
                            )
                        )
                    },
                    onInsertTranslation = {},
                    onDismissNotice = { translatorState = translatorState.copy(noticeText = null, notice = null) },
                    onNoticeAction = { action -> capturedAction = action }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("keyboard_mic_btn").assertIsDisplayed().performClick()
        assertTrue(micClicked)

        composeTestRule.onNodeWithTag("keyboard_ime_switch_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("keyboard_translate_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("keyboard_translator_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("keyboard_run_translate_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("keyboard_notice_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("keyboard_notice_action_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertEquals(KeyboardNoticeAction.USE_LOCAL_TRANSLATOR, capturedAction)
    }

    @Test
    fun offlineSpeechAndKeyboardSettingsSection_rendersWizardWhisperModelPacksAndTypewriterSwitch() {
        var downloadClicked = false
        var toggledPack: AppLanguage? = null
        var typewriterEnabled by mutableStateOf(true)

        composeTestRule.setContent {
            LiquidGlassTheme(appTheme = AppTheme.WATER_ON_SAND) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    OfflineSpeechAndKeyboardSettingsSection(
                        strings = strings,
                        whisperModelState = WhisperModelState.Ready(
                            modelName = "whisper-tiny.tflite",
                            filePath = "/data/whisper-tiny.tflite",
                            sizeBytes = 40L * 1024L * 1024L,
                            sha256 = "abcdef1234567890"
                        ),
                        downloadedTranslationLanguages = setOf(AppLanguage.ENGLISH, AppLanguage.RUSSIAN),
                        typewriterAnimationEnabled = typewriterEnabled,
                        onDownloadWhisperModel = { downloadClicked = true },
                        onImportWhisperModel = {},
                        onDeleteWhisperModel = {},
                        onToggleTranslationPack = { toggledPack = it },
                        onTypewriterAnimationChange = { typewriterEnabled = it }
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_ime_wizard_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_whisper_model_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("${strings.whisperModelReadyLabel} • whisper-tiny.tflite (40.0 MB)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_translation_packs_card").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("settings_whisper_download_btn").performScrollTo().performClick()
        assertTrue(downloadClicked)

        composeTestRule.onNodeWithTag("settings_translate_pack_uk").performScrollTo().performClick()
        assertEquals(AppLanguage.UKRAINIAN, toggledPack)

        composeTestRule.onNodeWithTag("settings_typewriter_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertFalse(typewriterEnabled)
    }
}
