package com.example.presentation.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.stt.WhisperModelState
import com.example.domain.model.AppLanguage
import com.example.ime.ImeStatusHelper
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Shared HarmonyOS 7 frosted-glass Settings cards for LAPlayer 5 NEXT:
 * 1) System IME Setup Wizard
 * 2) Offline Whisper .tflite Model Download / Local Import
 * 3) ML Kit Offline Translation Packs + 24ms Typewriter Toggle
 */
@Composable
fun OfflineSpeechAndKeyboardSettingsSection(
    strings: AppStrings,
    whisperModelState: WhisperModelState,
    downloadedTranslationLanguages: Set<AppLanguage>,
    typewriterAnimationEnabled: Boolean,
    onDownloadWhisperModel: () -> Unit,
    onImportWhisperModel: (Uri) -> Unit,
    onDeleteWhisperModel: () -> Unit,
    onToggleTranslationPack: (AppLanguage) -> Unit,
    onTypewriterAnimationChange: (Boolean) -> Unit,
    showAdvancedModeToggle: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalLiquidColors.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val preferences = remember(context) { com.example.data.preferences.PlayerPreferences(context.applicationContext) }
    val settings by preferences.settingsFlow.collectAsStateWithLifecycle(
        initialValue = com.example.data.preferences.PlayerSettings()
    )
    val cardBorder = BorderStroke(1.dp, Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.28f))

    val (advancedModeEnabled, setAdvancedModeEnabled) = rememberOptimisticBool(
        persisted = settings.imeAdvancedModeEnabled,
        scope = scope,
        onSave = { preferences.updateImeAdvancedModeEnabled(it) }
    )

    var isImeEnabled by remember { mutableStateOf(ImeStatusHelper.isImeEnabled(context)) }
    var isImeDefault by remember { mutableStateOf(ImeStatusHelper.isImeDefault(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isImeEnabled = ImeStatusHelper.isImeEnabled(context)
                isImeDefault = ImeStatusHelper.isImeDefault(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportWhisperModel(uri)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = strings.speechAndKeyboardSectionTitle.uppercase(),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = colors.textSecondary
                )
            )
            Text(
                text = strings.speechAndKeyboardSectionDesc,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = colors.textTertiary,
                    fontSize = 11.sp
                )
            )
        }

        // 1. System Keyboard (IME) Setup Wizard Card
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_ime_wizard_card"),
            shape = RoundedCornerShape(24.dp),
            backgroundColor = colors.surfaceGlass,
            border = cardBorder
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Keyboard,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = strings.imeWizardTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                fontSize = 15.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val statusLabel = when {
                    isImeDefault -> strings.imeStatusDefaultActive
                    isImeEnabled -> strings.imeStatusEnabled
                    else -> strings.imeStatusNotEnabled
                }
                val statusColor = when {
                    isImeDefault -> colors.accentCyan
                    isImeEnabled -> colors.primary
                    else -> colors.textSecondary
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(statusColor.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { ImeStatusHelper.openSystemInputMethodSettings(context) },
                        shape = RoundedCornerShape(16.dp),
                        border = cardBorder,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .harmonyElasticPress(pressedScale = 0.95f)
                            .testTag("settings_ime_enable_btn")
                    ) {
                        Text(
                            text = strings.imeWizardEnableBtn,
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            ImeStatusHelper.showInputMethodPicker(context)
                            isImeEnabled = ImeStatusHelper.isImeEnabled(context)
                            isImeDefault = ImeStatusHelper.isImeDefault(context)
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .harmonyElasticPress(pressedScale = 0.95f)
                            .testTag("settings_ime_select_btn")
                    ) {
                        Text(
                            text = strings.imeWizardSwitchBtn,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. Offline Whisper Speech Model Card
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_whisper_model_card"),
            shape = RoundedCornerShape(24.dp),
            backgroundColor = colors.surfaceGlass,
            border = cardBorder
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = null,
                            tint = colors.accentCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = strings.whisperModelCardTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    fontSize = 15.sp
                                )
                            )
                            val subtitle = when (whisperModelState) {
                                is WhisperModelState.Ready -> {
                                    val mb = String.format(Locale.US, "%.1f MB", whisperModelState.sizeBytes / (1024f * 1024f))
                                    "${strings.whisperModelReadyLabel} • ${whisperModelState.modelName} ($mb)"
                                }
                                is WhisperModelState.Downloading ->
                                    String.format(strings.whisperModelDownloadingFormat, whisperModelState.progressPercent)
                                is WhisperModelState.Importing -> strings.transcribingWhisperStage
                                is WhisperModelState.Error -> if (whisperModelState.message.startsWith("Mirrors unavailable")) {
                                    val detail = whisperModelState.message
                                        .substringAfter("(", "")
                                        .substringBefore(")", "")
                                        .trim()
                                    if (detail.isNotEmpty()) {
                                        String.format(strings.whisperAllMirrorsFailedDetailFormat, detail)
                                    } else {
                                        strings.whisperAllMirrorsFailedNotice
                                    }
                                } else {
                                    whisperModelState.message
                                }
                                WhisperModelState.NotInstalled -> strings.whisperModelNotInstalledLabel
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (whisperModelState is WhisperModelState.Ready) colors.accentCyan else colors.textSecondary,
                                    fontSize = 11.sp
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (whisperModelState is WhisperModelState.Ready) {
                        IconButton(
                            onClick = onDeleteWhisperModel,
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(pressedScale = 0.95f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = strings.delete,
                                tint = colors.accentPink
                            )
                        }
                    }
                }

                if (whisperModelState is WhisperModelState.Downloading) {
                    LinearProgressIndicator(
                        progress = { (whisperModelState.progressPercent / 100f).coerceIn(0f, 1f) },
                        color = colors.accentCyan,
                        trackColor = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                } else if (whisperModelState is WhisperModelState.Importing) {
                    LinearProgressIndicator(
                        color = colors.accentCyan,
                        trackColor = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDownloadWhisperModel,
                        enabled = whisperModelState !is WhisperModelState.Downloading &&
                            whisperModelState !is WhisperModelState.Importing,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .harmonyElasticPress(pressedScale = 0.95f)
                            .testTag("settings_whisper_download_btn")
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.whisperDownloadBtn,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching { modelPickerLauncher.launch(arrayOf("*/*")) }
                        },
                        enabled = whisperModelState !is WhisperModelState.Downloading &&
                            whisperModelState !is WhisperModelState.Importing,
                        shape = RoundedCornerShape(16.dp),
                        border = cardBorder,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .harmonyElasticPress(pressedScale = 0.95f)
                            .testTag("settings_whisper_import_btn")
                    ) {
                        Icon(Icons.Default.FileOpen, contentDescription = null, tint = colors.accentCyan, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.whisperImportBtn,
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3. Offline ML Kit Translation Packs & Fast Typewriter Switch Card
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_translation_packs_card"),
            shape = RoundedCornerShape(24.dp),
            backgroundColor = colors.surfaceGlass,
            border = cardBorder
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.translationPackTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            fontSize = 15.sp
                        )
                    )
                }

                HarmonyFlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalSpacing = 8.dp,
                    verticalSpacing = 8.dp
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val isKazakh = lang == AppLanguage.KAZAKH
                        val isDownloaded = downloadedTranslationLanguages.contains(lang)
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .harmonyElasticPress(pressedScale = 0.95f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    when {
                                        isKazakh -> Color.White.copy(alpha = 0.04f)
                                        isDownloaded -> colors.primary.copy(alpha = 0.22f)
                                        else -> Color.White.copy(alpha = 0.08f)
                                    }
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                                .clickable(enabled = !isKazakh) { onToggleTranslationPack(lang) }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("settings_translate_pack_${lang.code}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (isDownloaded) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = "${lang.code.uppercase()} • ${lang.nativeName}",
                                    color = if (isKazakh) colors.textTertiary else colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (isDownloaded) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Text(
                    text = strings.translationKazakhOfflineNote,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textTertiary,
                        fontSize = 11.sp
                    )
                )

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { onTypewriterAnimationChange(!typewriterAnimationEnabled) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                        Text(
                            text = strings.typewriterRevealTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                        )
                        Text(
                            text = strings.typewriterRevealDesc,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.textSecondary,
                                fontSize = 11.sp
                            )
                        )
                    }
                    Switch(
                        checked = typewriterAnimationEnabled,
                        onCheckedChange = onTypewriterAnimationChange,
                        modifier = Modifier.testTag("settings_typewriter_toggle"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.accentCyan,
                            checkedTrackColor = colors.accentCyan.copy(alpha = 0.35f),
                            uncheckedThumbColor = colors.textSecondary,
                            uncheckedTrackColor = colors.surfaceGlass
                        )
                    )
                }
            }
        }

        // 4. Advanced Mode Toggle (OFF by default — keeps LAPlayer fast & lightweight)
        if (showAdvancedModeToggle) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_advanced_mode_card"),
                shape = RoundedCornerShape(24.dp),
                backgroundColor = colors.surfaceGlass,
                border = cardBorder
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { setAdvancedModeEnabled(!advancedModeEnabled) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = if (advancedModeEnabled) colors.accentCyan else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = strings.keyboardAdvancedModeTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    fontSize = 15.sp
                                )
                            )
                            Text(
                                text = strings.keyboardAdvancedModeDesc,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = colors.textSecondary,
                                    fontSize = 11.sp
                                )
                            )
                        }
                    }
                    Switch(
                        checked = advancedModeEnabled,
                        onCheckedChange = setAdvancedModeEnabled,
                        modifier = Modifier.testTag("settings_advanced_mode_toggle"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.accentCyan,
                            checkedTrackColor = colors.accentCyan.copy(alpha = 0.35f),
                            uncheckedThumbColor = colors.textSecondary,
                            uncheckedTrackColor = colors.surfaceGlass
                        )
                    )
                }
            }
        }

        // 5. Dynamic World Languages & Ergonomics (Visible & active only when Advanced Mode is ON)
        val effectiveAdvanced = if (showAdvancedModeToggle) advancedModeEnabled else true
        AnimatedVisibility(
            visible = effectiveAdvanced,
            enter = expandVertically(spring(0.8f, Spring.StiffnessMediumLow)) + fadeIn(spring(0.8f, Spring.StiffnessMediumLow)),
            exit = shrinkVertically(spring(0.8f, Spring.StiffnessMediumLow)) + fadeOut(spring(0.8f, Spring.StiffnessMediumLow))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                WorldLanguagesAndErgonomicsCards(
                    strings = strings,
                    cardBorder = cardBorder,
                    preferences = preferences,
                    settings = settings
                )
            }
        }
    }
}

@Composable
private fun rememberOptimisticBool(
    persisted: Boolean,
    scope: kotlinx.coroutines.CoroutineScope,
    onSave: suspend (Boolean) -> Unit
): Pair<Boolean, (Boolean) -> Unit> {
    var local by remember { mutableStateOf(persisted) }
    var pendingTarget by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(persisted) {
        val pending = pendingTarget
        if (pending == null || pending == persisted) {
            local = persisted
            pendingTarget = null
        }
    }
    val setter: (Boolean) -> Unit = { next ->
        local = next
        pendingTarget = next
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            onSave(next)
        }
    }
    return local to setter
}

@Composable
private fun WorldLanguagesAndErgonomicsCards(
    strings: AppStrings,
    cardBorder: BorderStroke,
    preferences: com.example.data.preferences.PlayerPreferences,
    settings: com.example.data.preferences.PlayerSettings
) {
    val context = LocalContext.current
    val colors = LocalLiquidColors.current
    val scope = rememberCoroutineScope()
    val packStatuses by com.example.ime.lang.WorldLanguagePackManager.packStatuses.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        com.example.ime.lang.WorldLanguagePackManager.refreshCachedPackStates(context.applicationContext)
    }

    var catalogTabBundled by remember { mutableStateOf(true) }

    var activeIds by remember { mutableStateOf(settings.imeActiveLanguageIds) }
    var pendingIds by remember { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(settings.imeActiveLanguageIds) {
        val pending = pendingIds
        if (pending == null || pending == settings.imeActiveLanguageIds) {
            activeIds = settings.imeActiveLanguageIds
            pendingIds = null
        }
    }

    val (autocorrectEnabled, setAutocorrectEnabled) = rememberOptimisticBool(
        persisted = settings.imeAutocorrectEnabled,
        scope = scope,
        onSave = { preferences.updateImeAutocorrectEnabled(it) }
    )
    val (swipeEnabled, setSwipeEnabled) = rememberOptimisticBool(
        persisted = settings.imeSwipeTypingEnabled,
        scope = scope,
        onSave = { preferences.updateImeSwipeTypingEnabled(it) }
    )
    val (petalEnabled, setPetalEnabled) = rememberOptimisticBool(
        persisted = settings.imeKeyPetalEnabled,
        scope = scope,
        onSave = { preferences.updateImeKeyPetalEnabled(it) }
    )
    val (hapticsEnabled, setHapticsEnabled) = rememberOptimisticBool(
        persisted = settings.imeHapticsEnabled,
        scope = scope,
        onSave = { preferences.updateImeHapticsEnabled(it) }
    )
    val (soundEnabled, setSoundEnabled) = rememberOptimisticBool(
        persisted = settings.imeSoundClickEnabled,
        scope = scope,
        onSave = { preferences.updateImeSoundClickEnabled(it) }
    )
    val (numberRowEnabled, setNumberRowEnabled) = rememberOptimisticBool(
        persisted = settings.imeNumberRowEnabled,
        scope = scope,
        onSave = { preferences.updateImeNumberRowEnabled(it) }
    )
    val (clipboardEnabled, setClipboardEnabled) = rememberOptimisticBool(
        persisted = settings.imeClipboardHistoryEnabled,
        scope = scope,
        onSave = { preferences.updateImeClipboardHistoryEnabled(it) }
    )

    var localOneHanded by remember { mutableStateOf(settings.imeOneHandedSide) }
    var pendingOneHanded by remember { mutableStateOf<com.example.ime.engine.OneHandedSide?>(null) }
    LaunchedEffect(settings.imeOneHandedSide) {
        val pending = pendingOneHanded
        if (pending == null || pending == settings.imeOneHandedSide) {
            localOneHanded = settings.imeOneHandedSide
            pendingOneHanded = null
        }
    }

    var localHeightScale by remember { mutableFloatStateOf(settings.imeKeyboardHeightScale) }
    var isDraggingHeight by remember { mutableStateOf(false) }
    LaunchedEffect(settings.imeKeyboardHeightScale) {
        if (!isDraggingHeight) {
            localHeightScale = settings.imeKeyboardHeightScale
        }
    }

    val filteredLanguages = remember(catalogTabBundled) {
        com.example.ime.lang.WorldLanguageCatalog.allLanguages.filter {
            it.isBundledTop25 == catalogTabBundled
        }
    }

    // Card 4: Languages & Layouts Dynamic Catalog
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_languages_catalog_card"),
        shape = RoundedCornerShape(24.dp),
        backgroundColor = colors.surfaceGlass,
        border = cardBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.keyboardLanguagesCatalogTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            fontSize = 15.sp
                        )
                    )
                    Text(
                        text = strings.keyboardLanguagesCatalogDesc,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    )
                }
            }

            // Tab switcher: Top 25 Bundled vs Downloadable World Packs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    true to strings.keyboardBundledTop25Badge,
                    false to strings.keyboardDownloadableBadge
                )
                tabs.forEach { (isBundled, label) ->
                    val selected = catalogTabBundled == isBundled
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .harmonyElasticPress(pressedScale = 0.95f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (selected) colors.primary.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                            .clickable { catalogTabBundled = isBundled }
                            .testTag(if (isBundled) "settings_lang_tab_bundled" else "settings_lang_tab_world"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) colors.primary else colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Text(
                text = "${strings.keyboardPackActiveMaxHint}: ${
                    activeIds.joinToString(" • ") {
                        com.example.ime.lang.WorldLanguageCatalog.get(it).shortCode
                    }
                }",
                color = colors.accentCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )

            HarmonyFlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalSpacing = 8.dp,
                verticalSpacing = 8.dp
            ) {
                filteredLanguages.forEach { spec ->
                    val status = packStatuses[spec.id] ?: if (spec.isBundledTop25) {
                        com.example.ime.lang.LanguagePackStatus.BundledReady
                    } else {
                        com.example.ime.lang.LanguagePackStatus.NotDownloaded
                    }
                    val isInstalled = status is com.example.ime.lang.LanguagePackStatus.BundledReady ||
                        status is com.example.ime.lang.LanguagePackStatus.Downloaded
                    val isDownloading = status is com.example.ime.lang.LanguagePackStatus.Downloading
                    val isActive = spec.id in activeIds

                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .harmonyElasticPress(pressedScale = 0.95f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                when {
                                    isActive -> colors.primary.copy(alpha = 0.26f)
                                    isInstalled -> Color.White.copy(alpha = 0.10f)
                                    else -> Color.White.copy(alpha = 0.05f)
                                }
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                            .clickable(enabled = !isDownloading) {
                                if (!isInstalled) {
                                    val nextIds = if (activeIds.size < 3) (activeIds + spec.id).distinct() else activeIds
                                    activeIds = nextIds
                                    pendingIds = nextIds
                                    scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                        com.example.ime.lang.WorldLanguagePackManager.downloadLanguagePack(
                                            context.applicationContext,
                                            spec.id
                                        )
                                        preferences.updateImeActiveLanguageIds(nextIds)
                                    }
                                } else {
                                    val updated = if (isActive) {
                                        if (activeIds.size > 1) activeIds - spec.id else activeIds
                                    } else {
                                        if (activeIds.size >= 3) activeIds.drop(1) + spec.id else activeIds + spec.id
                                    }
                                    activeIds = updated
                                    pendingIds = updated
                                    scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                        preferences.updateImeActiveLanguageIds(updated)
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("settings_lang_pack_${spec.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.accentCyan
                                )
                            } else if (isActive) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else if (!isInstalled) {
                                Icon(
                                    imageVector = Icons.Default.CloudDownload,
                                    contentDescription = null,
                                    tint = colors.accentCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = if (isInstalled) {
                                    "${spec.shortCode} • ${spec.nativeName}"
                                } else {
                                    "${spec.shortCode} • ${spec.nativeName} (${spec.packSizeKb} KB)"
                                },
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }

    // Card 5: Keyboard Tactility & Ergonomics
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_keyboard_ergonomics_card"),
        shape = RoundedCornerShape(24.dp),
        backgroundColor = colors.surfaceGlass,
        border = cardBorder
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.keyboardErgonomicsTitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary,
                    fontSize = 15.sp
                )
            )

            KeyboardToggleRow(
                label = strings.keyboardAutocorrectLabel,
                checked = autocorrectEnabled,
                testTag = "settings_kb_autocorrect_toggle",
                onCheckedChange = setAutocorrectEnabled
            )
            KeyboardToggleRow(
                label = strings.keyboardSwipeLabel,
                checked = swipeEnabled,
                testTag = "settings_kb_swipe_toggle",
                onCheckedChange = setSwipeEnabled
            )
            KeyboardToggleRow(
                label = strings.keyboardClipboardToggleLabel,
                checked = clipboardEnabled,
                testTag = "settings_kb_clipboard_toggle",
                onCheckedChange = setClipboardEnabled
            )
            KeyboardToggleRow(
                label = strings.keyboardPetalLabel,
                checked = petalEnabled,
                testTag = "settings_kb_petal_toggle",
                onCheckedChange = setPetalEnabled
            )
            KeyboardToggleRow(
                label = strings.keyboardHapticsLabel,
                checked = hapticsEnabled,
                testTag = "settings_kb_haptics_toggle",
                onCheckedChange = setHapticsEnabled
            )
            KeyboardToggleRow(
                label = strings.keyboardSoundLabel,
                checked = soundEnabled,
                testTag = "settings_kb_sound_toggle",
                onCheckedChange = setSoundEnabled
            )
            KeyboardToggleRow(
                label = strings.keyboardNumberRowLabel,
                checked = numberRowEnabled,
                testTag = "settings_kb_number_row_toggle",
                onCheckedChange = setNumberRowEnabled
            )

            // One-Handed Mode Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.keyboardOneHandedLabel,
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val modes = listOf(
                        com.example.ime.engine.OneHandedSide.OFF to strings.keyboardOneHandedOff,
                        com.example.ime.engine.OneHandedSide.LEFT to strings.keyboardOneHandedLeft,
                        com.example.ime.engine.OneHandedSide.RIGHT to strings.keyboardOneHandedRight
                    )
                    modes.forEach { (side, label) ->
                        val active = localOneHanded == side
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .harmonyElasticPress(pressedScale = 0.95f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) colors.primary.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                                .clickable {
                                    localOneHanded = side
                                    pendingOneHanded = side
                                    scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                        preferences.updateImeOneHandedSide(side)
                                    }
                                }
                                .testTag("settings_kb_one_handed_${side.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) colors.primary else colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Height Scale Slider
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.keyboardHeightLabel,
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${(localHeightScale * 100).toInt()}%",
                        color = colors.accentCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = localHeightScale,
                    onValueChange = { scale ->
                        isDraggingHeight = true
                        localHeightScale = scale
                    },
                    onValueChangeFinished = {
                        isDraggingHeight = false
                        val committed = localHeightScale
                        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            preferences.updateImeKeyboardHeightScale(committed)
                        }
                    },
                    valueRange = 0.85f..1.25f,
                    modifier = Modifier.testTag("settings_kb_height_slider")
                )
            }
        }
    }
}

@Composable
private fun KeyboardToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalLiquidColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.accentCyan,
                checkedTrackColor = colors.accentCyan.copy(alpha = 0.35f),
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surfaceGlass
            )
        )
    }
}
