package com.example.presentation.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.domain.audio.EqualizerSpec
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.domain.model.BubblePosition
import com.example.domain.model.BubbleSettings
import com.example.domain.model.BubbleShowOn
import com.example.domain.model.BubbleSize
import com.example.domain.model.BubbleStyle
import com.example.domain.model.CameraCutoutPosition
import com.example.domain.model.EqualizerPreset
import com.example.domain.model.UiStyle
import com.example.domain.model.VisualizerMode
import com.example.service.FloatingBubbleManager
import androidx.compose.ui.platform.LocalContext
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.components.LiquidSlider
import com.example.presentation.components.LiquidVisualizerView
import com.example.presentation.components.STUDIO_COVER_EDITION_LABEL
import com.example.presentation.components.harmonyElasticPress
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.theme.getThemeColors
import com.example.presentation.viewmodel.PlayerUiState
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.core.content.ContextCompat
import com.example.data.security.BiometricAuthHelper
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.performance.GraphicsPerformanceMode
import com.example.domain.model.BiometricAuthMode
import com.example.domain.model.FingerprintSensorPlacement
import com.example.domain.model.UserProfile
import com.example.util.DailyQuotes
import kotlinx.coroutines.flow.StateFlow

enum class EqSettingsSubTab {
    EQUALIZER, SOUND_EFFECTS, KEYBOARD, SETTINGS
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerScreen(
    uiState: PlayerUiState,
    presets: List<EqualizerPreset>,
    strings: AppStrings,
    initialTab: EqSettingsSubTab = EqSettingsSubTab.EQUALIZER,
    selectedTab: EqSettingsSubTab? = null,
    onSelectSubTab: ((EqSettingsSubTab) -> Unit)? = null,
    onBack: () -> Unit,
    onSelectPreset: (String) -> Unit,
    onSaveCustomPreset: (String) -> Unit,
    onBandGainChange: (Int, Float) -> Unit,
    onPreampChange: (Float) -> Unit = {},
    onPitchChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onReplayGainChange: (Boolean) -> Unit,
    onCrossfadeChange: (Int) -> Unit,
    onThemeChange: (AppTheme) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onVisualizerModeChange: (VisualizerMode) -> Unit,
    onScanMedia: () -> Unit,
    onToggleLiquidBackground: (Boolean) -> Unit = {},
    onToggleAudioReactiveBackground: (Boolean) -> Unit = {},
    onToggleClarityMode: (Boolean) -> Unit = {},
    onToggleAutoDownloadCovers: (Boolean) -> Unit = {},
    onUpdateBubbleEnabled: (Boolean) -> Unit = {},
    onUpdateBubblePosition: (BubblePosition) -> Unit = {},
    onUpdateBubbleSize: (BubbleSize) -> Unit = {},
    onUpdateBubbleTransparency: (Float) -> Unit = {},
    onUpdateBubbleStyle: (BubbleStyle) -> Unit = {},
    onUpdateBubbleShowOn: (BubbleShowOn) -> Unit = {},
    onUpdateCameraPosition: (CameraCutoutPosition) -> Unit = {},
    onToggleDynamicDrop: (Boolean) -> Unit = {},
    onUiStyleChange: (UiStyle) -> Unit = {},
    onLimiterChange: (Boolean) -> Unit = {},
    onExciterChange: (Boolean) -> Unit = {},
    onStereoWidenerChange: (Boolean) -> Unit = {},
    onNoiseSuppressorChange: (Boolean) -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    customMusicFolders: Set<String> = emptySet(),
    onAddMusicFolder: (Uri) -> Unit = {},
    onRemoveMusicFolder: (String) -> Unit = {},
    onRescanCustomFolders: () -> Unit = {},
    onCleanUpMissingFiles: () -> Unit = {},
    onExportProfile: () -> Unit = {},
    onImportProfile: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onSoftwareNoiseReductionChange: (Float) -> Unit = {},
    onAmbientMaskingChange: (Boolean) -> Unit = {},
    onAcousticCocoonChange: (Boolean) -> Unit = {},
    onAcousticCocoonVolumeChange: (Float) -> Unit = {},
    onSetPinLock: (String) -> Unit = {},
    onDisablePinLock: () -> Unit = {},
    onBiometricLockChange: (Boolean) -> Unit = {},
    onBiometricModeChange: (BiometricAuthMode) -> Unit = {},
    onSensorPlacementChange: (FingerprintSensorPlacement) -> Unit = {},
    onRestoreDefaultSmartPlaylists: () -> Unit = {},
    onFloat32EngineChange: (Boolean) -> Unit = {},
    onStudioDrcChange: (Boolean) -> Unit = {},
    onDownloadWhisperModel: () -> Unit = {},
    onImportWhisperModel: (Uri) -> Unit = {},
    onDeleteWhisperModel: () -> Unit = {},
    onToggleTranslationPack: (AppLanguage) -> Unit = {},
    onTypewriterAnimationChange: (Boolean) -> Unit = {},
    onAdvancedModeChange: (Boolean) -> Unit = {},
    onGraphicsPerformanceModeChange: (GraphicsPerformanceMode) -> Unit = {},
    onOpenBatchConverter: () -> Unit = {},
    spectrumAmplitudesFlow: StateFlow<List<Float>>? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val context = LocalContext.current
    var localSubTab by remember {
        mutableStateOf(if (uiState.advancedModeEnabled) (selectedTab ?: initialTab) else EqSettingsSubTab.SETTINGS)
    }
    LaunchedEffect(initialTab) {
        if (selectedTab == null) {
            localSubTab = if (uiState.advancedModeEnabled) initialTab else EqSettingsSubTab.SETTINGS
        }
    }
    LaunchedEffect(uiState.advancedModeEnabled) {
        if (!uiState.advancedModeEnabled) {
            localSubTab = EqSettingsSubTab.SETTINGS
        }
    }
    val subTab = if (!uiState.advancedModeEnabled) {
        EqSettingsSubTab.SETTINGS
    } else {
        selectedTab ?: localSubTab
    }
    val selectSubTab: (EqSettingsSubTab) -> Unit = { target ->
        if (onSelectSubTab != null) {
            onSelectSubTab(target)
        } else {
            localSubTab = target
        }
    }
    val eqScrollState = rememberScrollState()
    val fxScrollState = rememberScrollState()
    val kbScrollState = rememberScrollState()
    val settingsScrollState = rememberScrollState()
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showThemePickerDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }

    val biometricAvailable = remember(context) { BiometricAuthHelper.isBiometricAvailable(context) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onAmbientMaskingChange(true)
        } else {
            onAmbientMaskingChange(false)
            Toast.makeText(context, strings.ambientMaskingPermissionDenied, Toast.LENGTH_LONG).show()
        }
    }

    if (showSetPinDialog) {
        SetupPinLockDialog(
            strings = strings,
            onDismiss = { showSetPinDialog = false },
            onSavePin = { pin ->
                onSetPinLock(pin)
                showSetPinDialog = false
                Toast.makeText(context, strings.appLockPinSavedToast, Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showThemePickerDialog) {
        ThemePickerDialog(
            currentTheme = uiState.theme,
            strings = strings,
            onThemeSelected = { newTheme ->
                onThemeChange(newTheme)
                showThemePickerDialog = false
            },
            onDismiss = { showThemePickerDialog = false }
        )
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            onAddMusicFolder(uri)
        }
    }

    val frequencies = EqualizerSpec.BAND_LABELS

    if (showAboutDialog) {
        AboutDialog(
            strings = strings,
            language = uiState.language,
            onDismiss = { showAboutDialog = false }
        )
    }

    if (showSavePresetDialog) {
        SavePresetDialog(
            currentGains = uiState.equalizerGains,
            strings = strings,
            onDismiss = { showSavePresetDialog = false },
            onSavePreset = { name ->
                onSaveCustomPreset(name)
                showSavePresetDialog = false
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onOpenDrawer, modifier = Modifier.testTag("eq_drawer_btn")) {
                            Icon(Icons.Default.Menu, contentDescription = strings.navigationDrawer, tint = colors.textPrimary)
                        }
                        IconButton(onClick = onBack, modifier = Modifier.testTag("eq_back_btn")) {
                            Icon(Icons.Default.ArrowBack, contentDescription = strings.backLabel, tint = colors.textPrimary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (subTab) {
                                EqSettingsSubTab.EQUALIZER -> strings.equalizer
                                EqSettingsSubTab.SOUND_EFFECTS -> strings.soundEffects
                                EqSettingsSubTab.KEYBOARD -> strings.settingsTabKeyboard
                                EqSettingsSubTab.SETTINGS -> strings.settings
                            },
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            fontSize = 20.sp
                        )
                    }

                    if (uiState.advancedModeEnabled && subTab == EqSettingsSubTab.EQUALIZER) {
                        IconButton(
                            onClick = { onSelectPreset("Flat") },
                            modifier = Modifier.testTag("eq_reset_flat_btn")
                        ) {
                            Icon(Icons.Default.RestartAlt, contentDescription = strings.reset, tint = colors.primary)
                        }
                    }
                }

                if (uiState.advancedModeEnabled) {
                    Spacer(modifier = Modifier.height(8.dp))

                    // Sub-tab switcher (4 compact tabs in Advanced Mode)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EqSettingsSubTab.values().forEach { tab ->
                            val isSelected = subTab == tab
                            val title = when (tab) {
                                EqSettingsSubTab.EQUALIZER -> strings.equalizer
                                EqSettingsSubTab.SOUND_EFFECTS -> strings.soundEffects
                                EqSettingsSubTab.KEYBOARD -> strings.settingsTabKeyboard
                                EqSettingsSubTab.SETTINGS -> strings.settings
                            }
                            val icon = when (tab) {
                                EqSettingsSubTab.EQUALIZER -> Icons.Default.GraphicEq
                                EqSettingsSubTab.SOUND_EFFECTS -> Icons.Default.Tune
                                EqSettingsSubTab.KEYBOARD -> Icons.Default.Keyboard
                                EqSettingsSubTab.SETTINGS -> Icons.Default.Settings
                            }

                            LiquidGlassCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .testTag("eq_subtab_${tab.name.lowercase()}"),
                                shape = RoundedCornerShape(14.dp),
                                backgroundColor = if (isSelected) colors.primary.copy(alpha = 0.20f) else colors.surfaceGlass,
                                border = if (isSelected) colors.glowBorder else colors.glassBorder,
                                onClick = { selectSubTab(tab) }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 52.dp)
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = null,
                                        tint = if (isSelected) colors.accentCyan else colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = title,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) colors.accentCyan else colors.textPrimary,
                                        fontSize = 10.sp,
                                        lineHeight = 11.sp,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        AnimatedContent(
            targetState = subTab,
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                val slideSpec = spring<IntOffset>(
                    dampingRatio = 0.8f,
                    stiffness = Spring.StiffnessMediumLow
                )
                val fadeSpec = spring<Float>(
                    dampingRatio = 0.8f,
                    stiffness = Spring.StiffnessMediumLow
                )
                (slideInHorizontally(
                    initialOffsetX = { if (forward) it / 3 else -it / 3 },
                    animationSpec = slideSpec
                ) + fadeIn(fadeSpec)) togetherWith (slideOutHorizontally(
                    targetOffsetX = { if (forward) -it / 4 else it / 4 },
                    animationSpec = slideSpec
                ) + fadeOut(fadeSpec))
            },
            label = "subtab_switch"
        ) { currentSubTab ->
            when (currentSubTab) {
                EqSettingsSubTab.EQUALIZER -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(eqScrollState)
                            .navigationBarsPadding()
                    ) {
                        // Real-time Visualizer Spectrum View
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(95.dp),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = colors.surfaceGlass
                        ) {
                            val liveAmps = if (spectrumAmplitudesFlow != null) {
                                spectrumAmplitudesFlow.collectAsStateWithLifecycle().value
                            } else {
                                uiState.spectrumAmplitudes
                            }
                            LiquidVisualizerView(
                                amplitudes = liveAmps,
                                isPlaying = uiState.isPlaying,
                                mode = uiState.visualizerMode,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Presets Carousel
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.presets,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textSecondary
                                )
                            )
                            TextButton(onClick = { showSavePresetDialog = true }) {
                                Icon(Icons.Default.Save, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(strings.saveCustomPreset, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(presets) { preset ->
                                val isSelected = uiState.equalizerPreset.equals(preset.name, ignoreCase = true) ||
                                        ((preset.name == "Volume Bass" || preset.name == "Объёмный бас") &&
                                         (uiState.equalizerPreset.equals("Volume Bass", ignoreCase = true) || uiState.equalizerPreset == "Объёмный бас" || uiState.equalizerPreset == strings.volumeBass))
                                val isVolumeBass = preset.name.equals("Volume Bass", ignoreCase = true) || preset.name == "Объёмный бас"
                                val displayName = when {
                                    isVolumeBass -> strings.volumeBass
                                    preset.name.equals("Flat", ignoreCase = true) -> strings.flat
                                    preset.name.equals("Rock", ignoreCase = true) -> strings.rock
                                    preset.name.equals("Pop", ignoreCase = true) -> strings.pop
                                    preset.name.equals("Electro", ignoreCase = true) -> strings.electro
                                    preset.name.equals("Jazz", ignoreCase = true) -> strings.jazz
                                    preset.name.equals("Classical", ignoreCase = true) -> strings.classical
                                    preset.name.equals("Heavy Bass", ignoreCase = true) -> strings.heavyBass
                                    preset.name.equals("Acoustic", ignoreCase = true) -> strings.acoustic
                                    preset.name.equals("Vocal Boost", ignoreCase = true) -> strings.vocalBoost
                                    else -> preset.name
                                }
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .testTag("preset_${preset.name}"),
                                    shape = RoundedCornerShape(16.dp),
                                    backgroundColor = if (isSelected) colors.primary.copy(alpha = 0.20f) else colors.surfaceGlass,
                                    border = if (isSelected) colors.glowBorder else colors.glassBorder,
                                    onClick = { onSelectPreset(preset.name) }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    ) {
                                        if (isVolumeBass) {
                                            Icon(
                                                imageVector = Icons.Default.Headphones,
                                                contentDescription = null,
                                                tint = if (isSelected) colors.primary else colors.textSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) colors.primary else colors.textPrimary
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // Beta tester recommendation & Headphone hint
                        val isVolumeBassActive = uiState.equalizerPreset.equals("Volume Bass", ignoreCase = true) ||
                                uiState.equalizerPreset == "Объёмный бас" ||
                                uiState.equalizerPreset == strings.volumeBass

                        Spacer(modifier = Modifier.height(8.dp))
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp)),
                            shape = RoundedCornerShape(16.dp),
                            backgroundColor = if (isVolumeBassActive) colors.primary.copy(alpha = 0.14f) else colors.surfaceGlass,
                            border = if (isVolumeBassActive) colors.glowBorder else colors.glassBorder
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Headphones,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    if (isVolumeBassActive) {
                                        Text(
                                            text = strings.volumeBass,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accentCyan
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = strings.volumeBassDesc,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.sp,
                                                color = colors.textPrimary,
                                                lineHeight = 16.sp
                                            )
                                        )
                                    } else {
                                        Text(
                                            text = strings.headphoneHint,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontSize = 12.sp,
                                                color = colors.textSecondary
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // 10-Band ISO Studio Hardware EQ Mixer + Preamp (-15 dB to +15 dB)
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            border = colors.glassBorder
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.eqBandsSubtitle,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                            fontSize = 15.sp
                                        )
                                    )
                                    val currentPresetDisplayName = when {
                                        uiState.equalizerPreset.equals("Volume Bass", ignoreCase = true) || uiState.equalizerPreset == "Объёмный бас" -> strings.volumeBass
                                        uiState.equalizerPreset.equals("Flat", ignoreCase = true) -> strings.flat
                                        uiState.equalizerPreset.equals("Rock", ignoreCase = true) -> strings.rock
                                        uiState.equalizerPreset.equals("Pop", ignoreCase = true) -> strings.pop
                                        uiState.equalizerPreset.equals("Electro", ignoreCase = true) -> strings.electro
                                        uiState.equalizerPreset.equals("Jazz", ignoreCase = true) -> strings.jazz
                                        uiState.equalizerPreset.equals("Classical", ignoreCase = true) -> strings.classical
                                        uiState.equalizerPreset.equals("Heavy Bass", ignoreCase = true) -> strings.heavyBass
                                        uiState.equalizerPreset.equals("Acoustic", ignoreCase = true) -> strings.acoustic
                                        uiState.equalizerPreset.equals("Vocal Boost", ignoreCase = true) -> strings.vocalBoost
                                        else -> uiState.equalizerPreset
                                    }
                                    Text(
                                        text = currentPresetDisplayName,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = colors.accentCyan,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Preamp Control (-15 dB to +15 dB)
                                val safePreamp = EqualizerSpec.clampPreamp(uiState.preampDb)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.preampTitle,
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = strings.preampDesc,
                                            color = colors.textTertiary,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Text(
                                        text = String.format(
                                            java.util.Locale.US,
                                            if (safePreamp > 0f) "+%.1f dB" else "%.1f dB",
                                            safePreamp
                                        ),
                                        color = colors.accentCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                                LiquidSlider(
                                    value = safePreamp,
                                    onValueChange = { onPreampChange(EqualizerSpec.clampPreamp(it)) },
                                    valueRange = EqualizerSpec.MIN_PREAMP_DB..EqualizerSpec.MAX_PREAMP_DB,
                                    steps = 29,
                                    activeBrush = Brush.horizontalGradient(listOf(colors.accentCyan, colors.primary)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("eq_preamp_slider")
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                // 10 Vertical ISO Studio Faders
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    frequencies.forEachIndexed { index, freq ->
                                        val gain = uiState.equalizerGains.getOrElse(index) { 0f }
                                        VerticalStudioFader(
                                            gainDb = gain,
                                            frequencyLabel = freq,
                                            onGainChange = { newGain -> onBandGainChange(index, newGain) },
                                            modifier = Modifier.testTag("eq_band_$index")
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(115.dp))
                    }
                }

                EqSettingsSubTab.SOUND_EFFECTS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(fxScrollState)
                            .navigationBarsPadding()
                    ) {
                        // Clarity Mode Master Toggle
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp)),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = if (uiState.clarityMode) colors.accentCyan.copy(alpha = 0.18f) else colors.surfaceGlass,
                            border = if (uiState.clarityMode) colors.glowBorder else colors.glassBorder
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.HighQuality,
                                            contentDescription = null,
                                            tint = if (uiState.clarityMode) colors.accentCyan else colors.textSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = strings.clarityMode,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = if (uiState.clarityMode) colors.accentCyan else colors.textPrimary
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = strings.clarityModeDesc,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = colors.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Switch(
                                    checked = uiState.clarityMode,
                                    onCheckedChange = onToggleClarityMode,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.accentCyan,
                                        checkedTrackColor = colors.accentCyan.copy(alpha = 0.35f),
                                        uncheckedThumbColor = colors.textSecondary,
                                        uncheckedTrackColor = colors.surfaceGlass
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Float32AndDrcToggleCards(
                            float32Enabled = uiState.float32EngineEnabled,
                            studioDrcEnabled = uiState.studioDrcEnabled,
                            strings = strings,
                            testTagPrefix = "eq",
                            onFloat32Change = onFloat32EngineChange,
                            onStudioDrcChange = onStudioDrcChange
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            border = colors.glassBorder
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                                // Pitch Control (Tonalitet) (-12 to +12 semitones -> 0.50x to 2.00x DSP multiplier)
                                val safePitch = uiState.pitchSemitones.coerceIn(-12f, 12f)
                                val pitchFactor = Math.pow(2.0, (safePitch / 12f).toDouble()).toFloat().coerceIn(0.5f, 2.0f)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(strings.pitch, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(
                                        text = (if (safePitch > 0) "+${safePitch.toInt()} st" else "${safePitch.toInt()} st") +
                                            String.format(java.util.Locale.US, " (%.2fx)", pitchFactor),
                                        color = colors.accentCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                                LiquidSlider(
                                    value = safePitch,
                                    onValueChange = { onPitchChange(it.coerceIn(-12f, 12f)) },
                                    valueRange = -12f..12f,
                                    steps = 23,
                                    activeBrush = Brush.horizontalGradient(listOf(colors.accentCyan, colors.accentPink)),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // Tempo / Speed (0.25x to 3.00x)
                                val safeSpeed = uiState.speed.coerceIn(0.25f, 3.0f)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(strings.speed, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(
                                        text = String.format(java.util.Locale.US, "%.2fx", safeSpeed),
                                        color = colors.accentViolet,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                                LiquidSlider(
                                    value = safeSpeed,
                                    onValueChange = { onSpeedChange(it.coerceIn(0.25f, 3.0f)) },
                                    valueRange = 0.25f..3.0f,
                                    activeBrush = Brush.horizontalGradient(listOf(colors.accentViolet, colors.accentCyan)),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // Bass Boost (0% to 100%)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(strings.bassBoost, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text("${uiState.bassBoost}%", color = colors.accentCyan, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                LiquidSlider(
                                    value = uiState.bassBoost.toFloat(),
                                    onValueChange = { onBassBoostChange(it.toInt()) },
                                    valueRange = 0f..100f,
                                    activeBrush = Brush.horizontalGradient(listOf(colors.accentCyan, colors.accentPink)),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // 3D Virtualizer (0% to 100%)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(strings.virtualizer, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text("${uiState.virtualizer}%", color = colors.accentViolet, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                LiquidSlider(
                                    value = uiState.virtualizer.toFloat(),
                                    onValueChange = { onVirtualizerChange(it.toInt()) },
                                    valueRange = 0f..100f,
                                    activeBrush = Brush.horizontalGradient(listOf(colors.accentViolet, colors.accentPink)),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // Crossfade Duration
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(strings.crossfade, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text("${uiState.crossfadeSeconds}${strings.secondsShort}", color = colors.accentPink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                LiquidSlider(
                                    value = uiState.crossfadeSeconds.toFloat(),
                                    onValueChange = { onCrossfadeChange(it.toInt()) },
                                    valueRange = 0f..12f,
                                    steps = 11,
                                    activeBrush = Brush.horizontalGradient(listOf(colors.accentPink, colors.accentCyan)),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // ReplayGain
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(strings.replayGain, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text(strings.replayGainDesc, color = colors.textTertiary, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = uiState.replayGain,
                                        onCheckedChange = onReplayGainChange,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.accentCyan,
                                            checkedTrackColor = colors.accentCyan.copy(alpha = 0.5f)
                                        )
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // Master Limiter (32-bit float anti-clipping)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(strings.masterLimiter, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text(strings.masterLimiterDesc, color = colors.textTertiary, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = uiState.limiterEnabled,
                                        onCheckedChange = onLimiterChange,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.accentCyan,
                                            checkedTrackColor = colors.accentCyan.copy(alpha = 0.5f)
                                        )
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // Harmonic Exciter
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(strings.harmonicExciter, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text(strings.harmonicExciterDesc, color = colors.textTertiary, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = uiState.exciterEnabled,
                                        onCheckedChange = onExciterChange,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.accentViolet,
                                            checkedTrackColor = colors.accentViolet.copy(alpha = 0.5f)
                                        )
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // Stereo Widener
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(strings.stereoWidener, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        Text(strings.stereoWidenerDesc, color = colors.textTertiary, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = uiState.stereoWidenerEnabled,
                                        onCheckedChange = onStereoWidenerChange,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.accentPink,
                                            checkedTrackColor = colors.accentPink.copy(alpha = 0.5f)
                                        )
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // System Hardware Noise Suppressor (Android AudioEffect API)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.NoiseAware,
                                                contentDescription = null,
                                                tint = if (uiState.noiseSuppressorEnabled) colors.accentCyan else colors.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = strings.noiseSuppressor,
                                                color = if (uiState.noiseSuppressorEnabled) colors.accentCyan else colors.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(strings.noiseSuppressorDesc, color = colors.textTertiary, fontSize = 11.sp)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val hwStatus = if (uiState.isNoiseSuppressorAvailable) {
                                            strings.noiseSuppressorAvailable
                                        } else {
                                            strings.noiseSuppressorUnavailable
                                        }
                                        Text(
                                            text = strings.noiseSuppressorStatusFormat.format(hwStatus),
                                            color = if (uiState.isNoiseSuppressorAvailable) colors.accentCyan else colors.textSecondary,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Switch(
                                        checked = uiState.noiseSuppressorEnabled,
                                        onCheckedChange = onNoiseSuppressorChange,
                                        modifier = Modifier.testTag("eq_noise_suppressor_switch"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.accentCyan,
                                            checkedTrackColor = colors.accentCyan.copy(alpha = 0.45f)
                                        )
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // Software Spectral Wiener FFT Noise Reduction Slider
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.softwareNrTitle,
                                        color = if (uiState.softwareNoiseReductionLevel > 0.02f) colors.accentCyan else colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${(uiState.softwareNoiseReductionLevel * 100f).toInt()}%",
                                        color = colors.accentCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                                Text(strings.softwareNrDesc, color = colors.textTertiary, fontSize = 11.sp)
                                Spacer(modifier = Modifier.height(6.dp))
                                LiquidSlider(
                                    value = uiState.softwareNoiseReductionLevel,
                                    onValueChange = onSoftwareNoiseReductionChange,
                                    valueRange = 0f..1f,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("eq_software_nr_slider")
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                // Smart Ambient Masking (requests RECORD_AUDIO strictly when toggled ON)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Hearing,
                                                contentDescription = null,
                                                tint = if (uiState.ambientMaskingEnabled) colors.accentCyan else colors.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = strings.ambientMaskingTitle,
                                                color = if (uiState.ambientMaskingEnabled) colors.accentCyan else colors.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(strings.ambientMaskingDesc, color = colors.textTertiary, fontSize = 11.sp)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = if (uiState.ambientMaskingEnabled) {
                                                strings.ambientMaskingDbFormat.format(uiState.ambientDbLevel)
                                            } else {
                                                strings.ambientMaskingMicHint
                                            },
                                            color = if (uiState.ambientMaskingEnabled) colors.accentCyan else colors.textSecondary,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Switch(
                                        checked = uiState.ambientMaskingEnabled,
                                        onCheckedChange = { enable ->
                                            if (enable) {
                                                val granted = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (granted) {
                                                    onAmbientMaskingChange(true)
                                                } else {
                                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                }
                                            } else {
                                                onAmbientMaskingChange(false)
                                            }
                                        },
                                        modifier = Modifier.testTag("eq_ambient_masking_switch"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.accentCyan,
                                            checkedTrackColor = colors.accentCyan.copy(alpha = 0.45f)
                                        )
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // Offline Acoustic Cocoon (Brown/Pink Procedural Shield — Zero Mic Permissions)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Spa,
                                                contentDescription = null,
                                                tint = if (uiState.acousticCocoonEnabled) colors.primary else colors.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = strings.acousticCocoonTitle,
                                                color = if (uiState.acousticCocoonEnabled) colors.primary else colors.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 14.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(strings.acousticCocoonDesc, color = colors.textTertiary, fontSize = 11.sp)
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Switch(
                                        checked = uiState.acousticCocoonEnabled,
                                        onCheckedChange = onAcousticCocoonChange,
                                        modifier = Modifier.testTag("eq_acoustic_cocoon_switch"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.primary,
                                            checkedTrackColor = colors.primary.copy(alpha = 0.45f)
                                        )
                                    )
                                }

                                AnimatedVisibility(visible = uiState.acousticCocoonEnabled) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(strings.acousticCocoonVolumeLabel, color = colors.textSecondary, fontSize = 12.sp)
                                            Text("${(uiState.acousticCocoonVolume * 100f).toInt()}%", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                        LiquidSlider(
                                            value = uiState.acousticCocoonVolume,
                                            onValueChange = onAcousticCocoonVolumeChange,
                                            valueRange = 0.05f..0.85f,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("eq_acoustic_cocoon_slider")
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(115.dp))
                    }
                }

                EqSettingsSubTab.KEYBOARD -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(kbScrollState)
                            .navigationBarsPadding()
                    ) {
                        com.example.presentation.components.OfflineSpeechAndKeyboardSettingsSection(
                            strings = strings,
                            whisperModelState = uiState.whisperModelState,
                            downloadedTranslationLanguages = uiState.downloadedTranslationLanguages,
                            typewriterAnimationEnabled = uiState.typewriterAnimationEnabled,
                            onDownloadWhisperModel = onDownloadWhisperModel,
                            onImportWhisperModel = onImportWhisperModel,
                            onDeleteWhisperModel = onDeleteWhisperModel,
                            onToggleTranslationPack = onToggleTranslationPack,
                            onTypewriterAnimationChange = onTypewriterAnimationChange,
                            showAdvancedModeToggle = false
                        )

                        Spacer(modifier = Modifier.height(115.dp))
                    }
                }

                EqSettingsSubTab.SETTINGS -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(settingsScrollState)
                            .navigationBarsPadding()
                    ) {
                        // Top-Level Advanced Mode Switch (OFF by default -> clean Audio + Settings experience)
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_advanced_mode_card"),
                            shape = RoundedCornerShape(24.dp),
                            backgroundColor = if (uiState.advancedModeEnabled) colors.accentCyan.copy(alpha = 0.14f) else colors.surfaceGlass,
                            border = if (uiState.advancedModeEnabled) colors.glowBorder else colors.glassBorder,
                            onClick = { onAdvancedModeChange(!uiState.advancedModeEnabled) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (uiState.advancedModeEnabled) colors.accentCyan else colors.textSecondary,
                                        modifier = Modifier.size(22.dp)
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
                                                fontSize = 11.5.sp
                                            )
                                        )
                                    }
                                }
                                Switch(
                                    checked = uiState.advancedModeEnabled,
                                    onCheckedChange = onAdvancedModeChange,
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

                        Spacer(modifier = Modifier.height(16.dp))

                        // Basic Scan Media button (always available for fast library refresh)
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .testTag("settings_basic_scan_media_card"),
                            shape = RoundedCornerShape(16.dp),
                            backgroundColor = colors.surfaceGlass,
                            border = colors.glassBorder,
                            onClick = onScanMedia
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = strings.scanMedia,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.textPrimary
                                            )
                                        )
                                        Text(
                                            text = strings.scanMediaSub,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = colors.textSecondary,
                                                fontSize = 11.sp
                                            )
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = strings.scanMedia,
                                    tint = colors.textSecondary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Adaptive Performance / Graphics Smoothness Mode (available in BOTH Simplified & Advanced Mode)
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_performance_mode_card"),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = colors.surfaceGlass,
                            border = colors.glassBorder
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = strings.performanceModeTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.performanceModeDesc,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = colors.textSecondary,
                                        fontSize = 11.sp
                                    )
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    GraphicsPerformanceMode.entries.forEach { perfMode ->
                                        val isSelected = uiState.graphicsPerformanceMode == perfMode
                                        val label = when (perfMode) {
                                            GraphicsPerformanceMode.AUTO -> strings.performanceModeAuto
                                            GraphicsPerformanceMode.FULL -> strings.performanceModeFull
                                            GraphicsPerformanceMode.LITE -> strings.performanceModeLite
                                        }
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { onGraphicsPerformanceModeChange(perfMode) },
                                            label = {
                                                Text(
                                                    text = label,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("perf_mode_${perfMode.id}"),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = colors.accentCyan.copy(alpha = 0.22f),
                                                selectedLabelColor = colors.accentCyan,
                                                containerColor = colors.surfaceGlass.copy(alpha = 0.45f),
                                                labelColor = colors.textPrimary
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (uiState.advancedModeEnabled) {
                        // UI Style Switcher (Liquid Glass vs AIMP Classic)
                        Text(
                            text = strings.uiStyleTitle,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary
                            )
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.uiStyleDesc,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.textTertiary,
                                fontSize = 11.sp
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (style in listOf(UiStyle.LIQUID_GLASS, UiStyle.AIMP_CLASSIC)) {
                                val isSelected = uiState.uiStyle == style
                                val label = when (style) {
                                    UiStyle.LIQUID_GLASS -> strings.uiStyleLiquidGlass
                                    UiStyle.AIMP_CLASSIC -> strings.uiStyleAimpClassic
                                }
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp)),
                                    shape = RoundedCornerShape(16.dp),
                                    backgroundColor = if (isSelected) colors.accentCyan.copy(alpha = 0.25f) else colors.surfaceGlass,
                                    border = if (isSelected) colors.glowBorder else colors.glassBorder,
                                    onClick = { onUiStyleChange(style) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) colors.accentCyan else colors.textPrimary,
                                                fontSize = 13.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Visualizer Mode Selection
                        Text(
                            text = strings.visualizerMode,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VisualizerMode.values().forEach { mode ->
                                val isSelected = uiState.visualizerMode == mode
                                val label = when (mode) {
                                    VisualizerMode.LIQUID_WAVE -> strings.visLiquidWave
                                    VisualizerMode.NEON_BARS -> strings.visNeonBars
                                    VisualizerMode.RADIAL_AURA -> strings.visRadialAura
                                }
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp)),
                                    shape = RoundedCornerShape(16.dp),
                                    backgroundColor = if (isSelected) colors.primary.copy(alpha = 0.20f) else colors.surfaceGlass,
                                    border = if (isSelected) colors.glowBorder else colors.glassBorder,
                                    onClick = { onVisualizerModeChange(mode) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) colors.primary else colors.textPrimary,
                                                fontSize = 12.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Liquid Shader Background Setting
                        Text(
                            text = strings.liquidShaderBackground,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp)),
                            shape = RoundedCornerShape(16.dp),
                            backgroundColor = colors.surfaceGlass,
                            border = colors.glassBorder
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.liquidShaderBackground,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                    )
                                    Text(
                                        text = strings.liquidShaderBackgroundDesc,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = colors.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Switch(
                                    checked = uiState.isLiquidBackgroundEnabled,
                                    onCheckedChange = onToggleLiquidBackground,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.accentCyan,
                                        checkedTrackColor = colors.accentCyan.copy(alpha = 0.35f),
                                        uncheckedThumbColor = colors.textSecondary,
                                        uncheckedTrackColor = colors.surfaceGlass
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Audio-Reactive Background Setting
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp)),
                            shape = RoundedCornerShape(16.dp),
                            backgroundColor = colors.surfaceGlass,
                            border = colors.glassBorder
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.audioReactiveBackground,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                    )
                                    Text(
                                        text = strings.audioReactiveBackgroundDesc,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = colors.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Switch(
                                    checked = uiState.isAudioReactiveEnabled,
                                    onCheckedChange = onToggleAudioReactiveBackground,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.accentPink,
                                        checkedTrackColor = colors.accentPink.copy(alpha = 0.35f),
                                        uncheckedThumbColor = colors.textSecondary,
                                        uncheckedTrackColor = colors.surfaceGlass
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        } // End basic-excluded visual/shader toggles

                        // Auto-download covers Setting (available in Simplified & Advanced Mode)
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp)),
                            shape = RoundedCornerShape(16.dp),
                            backgroundColor = colors.surfaceGlass,
                            border = colors.glassBorder
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.CloudDownload,
                                            contentDescription = null,
                                            tint = colors.accentCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = strings.autoDownloadCovers,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.textPrimary
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = strings.autoDownloadCoversDesc,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = colors.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Switch(
                                    checked = uiState.autoDownloadCovers,
                                    onCheckedChange = onToggleAutoDownloadCovers,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.accentCyan,
                                        checkedTrackColor = colors.accentCyan.copy(alpha = 0.35f),
                                        uncheckedThumbColor = colors.textSecondary,
                                        uncheckedTrackColor = colors.surfaceGlass
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (uiState.advancedModeEnabled) {
                        // Clarity Mode Setting
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp)),
                            shape = RoundedCornerShape(16.dp),
                            backgroundColor = if (uiState.clarityMode) colors.accentCyan.copy(alpha = 0.15f) else colors.surfaceGlass,
                            border = if (uiState.clarityMode) colors.glowBorder else colors.glassBorder
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.HighQuality,
                                            contentDescription = null,
                                            tint = if (uiState.clarityMode) colors.accentCyan else colors.textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = strings.clarityMode,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (uiState.clarityMode) colors.accentCyan else colors.textPrimary
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = strings.clarityModeDesc,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = colors.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Switch(
                                    checked = uiState.clarityMode,
                                    onCheckedChange = onToggleClarityMode,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = colors.accentCyan,
                                        checkedTrackColor = colors.accentCyan.copy(alpha = 0.35f),
                                        uncheckedThumbColor = colors.textSecondary,
                                        uncheckedTrackColor = colors.surfaceGlass
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Float32AndDrcToggleCards(
                            float32Enabled = uiState.float32EngineEnabled,
                            studioDrcEnabled = uiState.studioDrcEnabled,
                            strings = strings,
                            testTagPrefix = "settings",
                            onFloat32Change = onFloat32EngineChange,
                            onStudioDrcChange = onStudioDrcChange
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Batch Converter (Video -> Audio & Multi-Format Export)
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .testTag("settings_open_batch_converter_card"),
                            shape = RoundedCornerShape(18.dp),
                            backgroundColor = colors.surfaceGlass,
                            border = colors.glowBorder,
                            onClick = onOpenBatchConverter
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Transform,
                                        contentDescription = strings.openBatchConverterLabel,
                                        tint = colors.accentCyan,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = strings.batchConverterTitle,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary
                                            )
                                        )
                                        Text(
                                            text = "${strings.videoToAudioExtractLabel} • FLAC / MP3 / WAV / M4A / OGG",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = colors.textSecondary,
                                                fontSize = 11.sp
                                            )
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = strings.openBatchConverterLabel,
                                    tint = colors.accentCyan
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        // Floating Widget Section ("Плавающий виджет")
                        val bubbleSettings = uiState.bubbleSettings
                        Text(
                            text = strings.floatingWidget.uppercase(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp)),
                            shape = RoundedCornerShape(20.dp),
                            backgroundColor = if (bubbleSettings.isEnabled) colors.surfaceGlass else colors.surfaceGlass.copy(alpha = 0.6f),
                            border = if (bubbleSettings.isEnabled) colors.glowBorder else colors.glassBorder
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            ) {
                                // Toggle Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.PictureInPicture,
                                                contentDescription = null,
                                                tint = if (bubbleSettings.isEnabled) colors.accentCyan else colors.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = strings.enableFloatingWidget,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (bubbleSettings.isEnabled) colors.accentCyan else colors.textPrimary
                                                )
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = strings.floatingWidgetDesc,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = colors.textSecondary,
                                                fontSize = 11.sp
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Switch(
                                        checked = bubbleSettings.isEnabled,
                                        onCheckedChange = { enabled ->
                                            if (enabled && !FloatingBubbleManager.hasPermission(context)) {
                                                try {
                                                    context.startActivity(FloatingBubbleManager.requestPermissionIntent(context))
                                                } catch (_: Exception) {}
                                            }
                                            onUpdateBubbleEnabled(enabled)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.accentCyan,
                                            checkedTrackColor = colors.accentCyan.copy(alpha = 0.35f),
                                            uncheckedThumbColor = colors.textSecondary,
                                            uncheckedTrackColor = colors.surfaceGlass
                                        )
                                    )
                                }

                                // Permission prompt if enabled but overlay permission missing
                                if (bubbleSettings.isEnabled && !FloatingBubbleManager.hasPermission(context)) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color(0xFFE11D48).copy(alpha = 0.15f))
                                            .border(1.dp, Color(0xFFE11D48).copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                            .padding(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    Icons.Default.Warning,
                                                    contentDescription = null,
                                                    tint = Color(0xFFFB7185),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = strings.overlayPermissionRequired,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        color = Color(0xFFFDA4AF),
                                                        fontSize = 11.sp
                                                    )
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Button(
                                                onClick = {
                                                    try {
                                                        context.startActivity(FloatingBubbleManager.requestPermissionIntent(context))
                                                    } catch (_: Exception) {}
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Text(strings.grantPermission, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }

                                if (bubbleSettings.isEnabled) {
                                    Spacer(modifier = Modifier.height(16.dp))

                                    // 1. Position: Left / Right
                                    Text(
                                        text = strings.floatingWidgetPosition,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textSecondary
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val positions = listOf(
                                            BubblePosition.LEFT to strings.positionLeft,
                                            BubblePosition.RIGHT to strings.positionRight
                                        )
                                        positions.forEach { (pos, label) ->
                                            val isSelected = bubbleSettings.position == pos
                                            LiquidGlassCard(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp)),
                                                shape = RoundedCornerShape(12.dp),
                                                backgroundColor = if (isSelected) colors.accentCyan.copy(alpha = 0.22f) else colors.surfaceGlass,
                                                border = if (isSelected) colors.glowBorder else colors.glassBorder,
                                                onClick = { onUpdateBubblePosition(pos) }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 10.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isSelected) colors.accentCyan else colors.textPrimary,
                                                            fontSize = 12.sp
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // 2. Size: Small / Medium / Large (40 / 56 / 72 dp)
                                    Text(
                                        text = strings.floatingWidgetSize,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textSecondary
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val sizes = listOf(
                                            BubbleSize.SMALL to strings.sizeSmall,
                                            BubbleSize.MEDIUM to strings.sizeMedium,
                                            BubbleSize.LARGE to strings.sizeLarge
                                        )
                                        sizes.forEach { (sz, label) ->
                                            val isSelected = bubbleSettings.size == sz
                                            LiquidGlassCard(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp)),
                                                shape = RoundedCornerShape(12.dp),
                                                backgroundColor = if (isSelected) colors.accentCyan.copy(alpha = 0.22f) else colors.surfaceGlass,
                                                border = if (isSelected) colors.glowBorder else colors.glassBorder,
                                                onClick = { onUpdateBubbleSize(sz) }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 10.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isSelected) colors.accentCyan else colors.textPrimary,
                                                            fontSize = 11.sp
                                                        ),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // 3. Transparency: Slider 30% - 90%
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = strings.floatingWidgetTransparency,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                color = colors.textSecondary
                                            )
                                        )
                                        Text(
                                            text = "${(bubbleSettings.transparency * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = colors.accentCyan
                                            )
                                        )
                                    }
                                    Slider(
                                        value = bubbleSettings.transparency,
                                        onValueChange = { onUpdateBubbleTransparency(it) },
                                        valueRange = 0.30f..0.90f,
                                        colors = SliderDefaults.colors(
                                            thumbColor = colors.accentCyan,
                                            activeTrackColor = colors.accentCyan,
                                            inactiveTrackColor = colors.surfaceGlass
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // 4. Style: Glass / Solid / Minimal
                                    Text(
                                        text = strings.floatingWidgetStyle,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textSecondary
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val styles = listOf(
                                            BubbleStyle.GLASS to strings.styleGlass,
                                            BubbleStyle.SOLID to strings.styleSolid,
                                            BubbleStyle.MINIMAL to strings.styleMinimal
                                        )
                                        styles.forEach { (st, label) ->
                                            val isSelected = bubbleSettings.style == st
                                            LiquidGlassCard(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp)),
                                                shape = RoundedCornerShape(12.dp),
                                                backgroundColor = if (isSelected) colors.accentCyan.copy(alpha = 0.22f) else colors.surfaceGlass,
                                                border = if (isSelected) colors.glowBorder else colors.glassBorder,
                                                onClick = { onUpdateBubbleStyle(st) }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 10.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isSelected) colors.accentCyan else colors.textPrimary,
                                                            fontSize = 11.sp
                                                        ),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    // 5. Show On: Always / Only when playing / Never
                                    Text(
                                        text = strings.floatingWidgetShowOn,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textSecondary
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val showOptions = listOf(
                                            BubbleShowOn.ALWAYS to strings.showAlways,
                                            BubbleShowOn.ONLY_PLAYING to strings.showOnlyPlaying,
                                            BubbleShowOn.NEVER to strings.showNever
                                        )
                                        showOptions.forEach { (opt, label) ->
                                            val isSelected = bubbleSettings.showOn == opt
                                            LiquidGlassCard(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(12.dp)),
                                                shape = RoundedCornerShape(12.dp),
                                                backgroundColor = if (isSelected) colors.accentCyan.copy(alpha = 0.22f) else colors.surfaceGlass,
                                                border = if (isSelected) colors.glowBorder else colors.glassBorder,
                                                onClick = { onUpdateBubbleShowOn(opt) }
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 10.dp, horizontal = 4.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isSelected) colors.accentCyan else colors.textPrimary,
                                                            fontSize = 10.sp
                                                        ),
                                                        maxLines = 2,
                                                        lineHeight = 12.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))

                                    // 6. Dynamic Drop Toggle
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = strings.dynamicDropWidget,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (bubbleSettings.isDynamicDropEnabled) colors.accentCyan else colors.textPrimary
                                                )
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = strings.dynamicDropWidgetDesc,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = colors.textSecondary,
                                                    fontSize = 11.sp
                                                )
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Switch(
                                            checked = bubbleSettings.isDynamicDropEnabled,
                                            onCheckedChange = { enabled ->
                                                if (enabled && !FloatingBubbleManager.hasPermission(context)) {
                                                    try {
                                                        context.startActivity(FloatingBubbleManager.requestPermissionIntent(context))
                                                    } catch (_: Exception) {}
                                                }
                                                onToggleDynamicDrop(enabled)
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = colors.accentCyan,
                                                checkedTrackColor = colors.accentCyan.copy(alpha = 0.35f),
                                                uncheckedThumbColor = colors.textSecondary,
                                                uncheckedTrackColor = colors.surfaceGlass
                                            )
                                        )
                                    }

                                    // Overlay permission prompt for Dynamic Drop if missing
                                    if (bubbleSettings.isDynamicDropEnabled && !FloatingBubbleManager.hasPermission(context)) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color(0xFFE11D48).copy(alpha = 0.15f))
                                                .border(1.dp, Color(0xFFE11D48).copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                                .padding(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        Icons.Default.Warning,
                                                        contentDescription = null,
                                                        tint = Color(0xFFFB7185),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = strings.overlayPermissionRequired,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            color = Color(0xFFFDA4AF),
                                                            fontSize = 11.sp
                                                        )
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Button(
                                                    onClick = {
                                                        try {
                                                            context.startActivity(FloatingBubbleManager.requestPermissionIntent(context))
                                                        } catch (_: Exception) {}
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text(strings.grantPermission, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))
                        } // End Advanced DSP / Keyboard / Floating Widget block

                        // Theme Selection (5 Visual Themes)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.theme,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textSecondary
                                )
                            )
                            TextButton(
                                onClick = { showThemePickerDialog = true },
                                modifier = Modifier.testTag("open_theme_dialog_btn")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Palette,
                                        contentDescription = null,
                                        tint = colors.accentCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.chooseTheme,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = colors.accentCyan,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        // Active Theme Banner Card (Tappable, opens theme picker)
                        val activePalette = getThemeColors(uiState.theme)
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("active_theme_card"),
                            shape = RoundedCornerShape(28.dp),
                            backgroundColor = colors.surfaceGlass,
                            border = colors.glowBorder,
                            onClick = { showThemePickerDialog = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(activePalette.primary, activePalette.accent)
                                                )
                                            )
                                            .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Palette,
                                            contentDescription = null,
                                            tint = activePalette.onPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = uiState.theme.getLocalizedName(strings),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary,
                                                fontSize = 15.sp
                                            )
                                        )
                                        Text(
                                            text = uiState.theme.getLocalizedDesc(strings),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = colors.textSecondary,
                                                fontSize = 11.sp
                                            )
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(activePalette.primary)
                                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(activePalette.accent)
                                            .border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        Icons.Default.ArrowDropDown,
                                        contentDescription = strings.selectThemeDesc,
                                        tint = colors.accentCyan,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 5 Quick-Select Theme Chips Row
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(AppTheme.entries) { th ->
                                val isSelected = th == uiState.theme
                                val p = getThemeColors(th)
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .testTag("quick_theme_${th.id}"),
                                    shape = RoundedCornerShape(24.dp),
                                    backgroundColor = if (isSelected) p.primary.copy(alpha = 0.22f) else colors.surfaceGlass,
                                    border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, p.primary) else colors.glassBorder,
                                    onClick = { onThemeChange(th) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(p.primary)
                                        )
                                        Text(
                                            text = th.getLocalizedName(strings),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isSelected) p.primary else colors.textPrimary,
                                                fontSize = 12.sp
                                            )
                                        )
                                        if (isSelected) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = p.primary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Language Selection (6 Languages)
                        Text(
                            text = strings.language,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val languageList = listOf(
                            listOf(AppLanguage.RUSSIAN, AppLanguage.ENGLISH),
                            listOf(AppLanguage.BELARUSIAN, AppLanguage.UKRAINIAN),
                            listOf(AppLanguage.POLISH, AppLanguage.KAZAKH),
                            listOf(AppLanguage.BULGARIAN, AppLanguage.CHINESE)
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            languageList.forEach { rowLangs ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowLangs.forEach { lang ->
                                        val isSelected = uiState.language == lang
                                        LiquidGlassCard(
                                            modifier = Modifier
                                                .weight(1f),
                                            shape = RoundedCornerShape(22.dp),
                                            backgroundColor = if (isSelected) colors.accentCyan.copy(alpha = 0.25f) else colors.surfaceGlass,
                                            border = if (isSelected) colors.glowBorder else colors.glassBorder,
                                            onClick = { onLanguageChange(lang) }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text(
                                                        text = lang.nativeName,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isSelected) colors.accentCyan else colors.textPrimary,
                                                            fontSize = 13.sp
                                                        )
                                                    )
                                                    Text(
                                                        text = lang.displayName,
                                                        style = MaterialTheme.typography.bodySmall.copy(
                                                            color = colors.textTertiary,
                                                            fontSize = 11.sp
                                                        )
                                                    )
                                                }
                                                if (isSelected) {
                                                    Icon(Icons.Default.Check, contentDescription = null, tint = colors.accentCyan, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // About Player ("О плеере"): subtle footer in Simplified Mode, full showcase card in Advanced Mode
                        if (uiState.advancedModeEnabled) {
                            Text(
                                text = strings.aboutPlayerTitle.uppercase(),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textSecondary
                                )
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            val dailyWishText = remember(uiState.language) {
                                DailyQuotes.getDailyWish(uiState.language)
                            }

                            LiquidGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_about_player_card"),
                                shape = RoundedCornerShape(28.dp),
                                backgroundColor = colors.surfaceGlass,
                                border = colors.glowBorder,
                                onClick = { showAboutDialog = true }
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(18.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Image(
                                                painter = painterResource(id = R.drawable.cover_laplayer_sister),
                                                contentDescription = strings.aboutPlayerTitle,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(54.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .border(colors.glassBorder, RoundedCornerShape(14.dp))
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column {
                                                Text(
                                                    text = "${strings.aboutPlayerTitle} • v${BuildConfig.VERSION_NAME}",
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.Bold,
                                                        color = colors.textPrimary
                                                    )
                                                )
                                                Text(
                                                    text = strings.coverArtistSisterCredit,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        color = colors.accentCyan,
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 11.5.sp
                                                    ),
                                                    maxLines = 2
                                                )
                                            }
                                        }
                                        Icon(
                                            Icons.Default.ChevronRight,
                                            contentDescription = strings.detailsLabel,
                                            tint = colors.textSecondary
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Text(
                                        text = strings.aboutPlayerSummaryShort,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = colors.textSecondary,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp
                                        ),
                                        maxLines = 3
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Daily Motivational Quote banner inside Advanced settings card
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.accentCyan.copy(alpha = 0.12f))
                                            .padding(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = colors.accentCyan,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = dailyWishText,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = colors.textPrimary,
                                                    fontWeight = FontWeight.Medium,
                                                    fontSize = 12.sp
                                                ),
                                                maxLines = 2
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Subtle, single-row About Player footer in Simplified Mode
                            LiquidGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .testTag("settings_simplified_about_footer"),
                                shape = RoundedCornerShape(16.dp),
                                backgroundColor = colors.surfaceGlass.copy(alpha = 0.72f),
                                border = colors.glassBorder,
                                onClick = { showAboutDialog = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_liquid_audio_logo),
                                            contentDescription = strings.aboutPlayerTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .border(colors.glassBorder, CircleShape)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = String.format(
                                                strings.aboutPlayerFooterFormat,
                                                BuildConfig.VERSION_NAME,
                                                STUDIO_COVER_EDITION_LABEL
                                            ),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = colors.textSecondary,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 12.sp
                                            ),
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        Icons.Default.ChevronRight,
                                        contentDescription = strings.aboutPlayerTitle,
                                        tint = colors.textTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        if (uiState.advancedModeEnabled) {
                        // ==========================================
                        // 1. PROFILE & REAL LOCAL BACKUP (.lapprofile)
                        // ==========================================
                        Text(
                            text = strings.profileBackup.uppercase(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_profile_backup_card"),
                            shape = RoundedCornerShape(28.dp),
                            backgroundColor = colors.surfaceGlass,
                            border = colors.glowBorder
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(colors.primary.copy(alpha = 0.22f))
                                                .border(1.2.dp, colors.primary.copy(alpha = 0.5f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                Icons.Default.Person,
                                                contentDescription = null,
                                                tint = colors.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = uiState.userProfile.displayName.ifBlank { strings.defaultUserName },
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.textPrimary,
                                                    fontSize = 15.sp
                                                )
                                            )
                                            Text(
                                                text = uiState.userProfile.email.ifBlank { "cooolget06@gmail.com" },
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = colors.textSecondary,
                                                    fontSize = 12.sp
                                                )
                                            )
                                        }
                                    }

                                    OutlinedButton(
                                        onClick = onOpenProfile,
                                        shape = RoundedCornerShape(16.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.primary.copy(alpha = 0.6f)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .harmonyElasticPress()
                                            .testTag("settings_edit_profile_btn")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, tint = colors.primary, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.profileLabel, color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = strings.profileBackupDesc,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = colors.textSecondary,
                                        fontSize = 11.5.sp
                                    )
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = onExportProfile,
                                        shape = RoundedCornerShape(18.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.primary,
                                            contentColor = if (colors.isDark) Color.Black else Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .harmonyElasticPress()
                                            .testTag("settings_export_profile_btn")
                                    ) {
                                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.exportShortBtn, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                    }

                                    OutlinedButton(
                                        onClick = onImportProfile,
                                        shape = RoundedCornerShape(18.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.2.dp, colors.primary),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = colors.primary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .harmonyElasticPress()
                                            .testTag("settings_import_profile_btn")
                                    ) {
                                        Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.importShortBtn, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // ==========================================
                        // 2. CUSTOM MUSIC FOLDERS (SAF)
                        // ==========================================
                        Text(
                            text = strings.musicFolders.uppercase(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_music_folders_card"),
                            shape = RoundedCornerShape(28.dp),
                            backgroundColor = colors.surfaceGlass,
                            border = colors.glassBorder
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.FolderSpecial,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = strings.selectMusicFolder,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary,
                                                fontSize = 14.sp
                                            )
                                        )
                                        Text(
                                            text = strings.musicFoldersDesc,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = colors.textSecondary,
                                                fontSize = 11.sp
                                            )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // List of selected custom folders
                                if (customMusicFolders.isNotEmpty()) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        customMusicFolders.forEach { folderUriStr ->
                                            val folderName = try {
                                                val uri = Uri.parse(folderUriStr)
                                                val docId = android.provider.DocumentsContract.getTreeDocumentId(uri)
                                                val clean = if (docId.contains(":")) docId.substringAfter(":") else docId
                                                clean.trimEnd('/').substringAfterLast('/').ifEmpty { strings.musicFolderDefaultName }
                                            } catch (_: Exception) {
                                                strings.musicFolderDefaultName
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(colors.surfaceGlass.copy(alpha = 0.7f))
                                                    .border(colors.glassBorder, RoundedCornerShape(12.dp))
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Folder,
                                                        contentDescription = null,
                                                        tint = colors.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(10.dp))
                                                    Column {
                                                        Text(
                                                            text = folderName,
                                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = colors.textPrimary,
                                                                fontSize = 13.sp
                                                            )
                                                        )
                                                        Text(
                                                            text = folderUriStr,
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                color = colors.textTertiary,
                                                                fontSize = 9.5.sp
                                                            ),
                                                            maxLines = 1,
                                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }

                                                IconButton(
                                                    onClick = { onRemoveMusicFolder(folderUriStr) },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        Icons.Default.Close,
                                                        contentDescription = strings.removeFolderLabel,
                                                        tint = colors.accentPink,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.surfaceGlass.copy(alpha = 0.5f))
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            text = strings.noFoldersSelected,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = colors.textTertiary,
                                                fontSize = 11.5.sp
                                            )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // Action Buttons (Add Folder / Rescan)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { folderPickerLauncher.launch(null) },
                                        shape = RoundedCornerShape(18.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.primary,
                                            contentColor = if (colors.isDark) Color.Black else Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .harmonyElasticPress()
                                            .testTag("settings_select_music_folders_btn")
                                    ) {
                                        Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.addMusicFolder, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }

                                    OutlinedButton(
                                        onClick = onRescanCustomFolders,
                                        shape = RoundedCornerShape(18.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.2.dp, colors.primary),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = colors.primary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .harmonyElasticPress()
                                            .testTag("settings_rescan_folders_btn")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.rescanFolders, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // ==========================================
                        // 3. GHOST TRACKS CLEANUP
                        // ==========================================
                        Text(
                            text = strings.cleanUpMissingFiles.uppercase(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_clean_ghost_tracks_card"),
                            shape = RoundedCornerShape(28.dp),
                            backgroundColor = colors.surfaceGlass,
                            border = colors.glassBorder
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.cleanUpMissingFiles,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = colors.textPrimary,
                                            fontSize = 14.sp
                                        )
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = strings.cleanUpMissingFilesDesc,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = colors.textSecondary,
                                            fontSize = 11.5.sp
                                        )
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Button(
                                    onClick = onCleanUpMissingFiles,
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accentPink.copy(alpha = 0.85f),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .height(42.dp)
                                        .harmonyElasticPress()
                                        .testTag("settings_cleanup_missing_btn")
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.cleanUpBtn, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Restore Default Smart Playlists Button
                        OutlinedButton(
                            onClick = {
                                onRestoreDefaultSmartPlaylists()
                                Toast.makeText(context, strings.restoreSmartPlaylistsToast, Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(22.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, colors.accentCyan.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .harmonyElasticPress()
                                .testTag("settings_restore_smart_playlists_btn")
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = colors.accentCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.restoreSmartPlaylistsBtn, color = colors.accentCyan, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // ==========================================
                        // 4. SECURITY & APP LOCK (AURIONYX)
                        // ==========================================
                        Text(
                            text = strings.securitySectionTitle.uppercase(),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textSecondary
                            )
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_security_card"),
                            shape = RoundedCornerShape(28.dp),
                            backgroundColor = colors.surfaceGlass,
                            border = colors.glowBorder
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp)
                            ) {
                                Text(
                                    text = strings.securitySectionDesc,
                                    color = colors.textSecondary,
                                    fontSize = 11.5.sp
                                )

                                Spacer(modifier = Modifier.height(14.dp))

                                // App Lock (4-Digit PIN) Toggle
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(strings.appLockPinToggle, color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text(strings.appLockPinDesc, color = colors.textTertiary, fontSize = 11.sp)
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Switch(
                                        checked = uiState.pinLockEnabled,
                                        onCheckedChange = { enable ->
                                            if (enable) {
                                                showSetPinDialog = true
                                            } else {
                                                onDisablePinLock()
                                                Toast.makeText(context, strings.pinDisabledToast, Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.testTag("settings_app_lock_switch"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.primary,
                                            checkedTrackColor = colors.primary.copy(alpha = 0.45f)
                                        )
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { showSetPinDialog = true },
                                        shape = RoundedCornerShape(18.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.primary,
                                            contentColor = if (colors.isDark) Color.Black else Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .harmonyElasticPress()
                                            .testTag("settings_set_pin_btn")
                                    ) {
                                        Icon(Icons.Default.Pin, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (uiState.hasPinConfigured) strings.changePinBtn else strings.setPinBtn,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    if (uiState.pinLockEnabled) {
                                        OutlinedButton(
                                            onClick = {
                                                onDisablePinLock()
                                                Toast.makeText(context, strings.pinDisabledToast, Toast.LENGTH_SHORT).show()
                                            },
                                            shape = RoundedCornerShape(18.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, colors.accentPink.copy(alpha = 0.7f)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .harmonyElasticPress()
                                                .testTag("settings_disable_pin_btn")
                                        ) {
                                            Text(strings.disablePinBtn, color = colors.accentPink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                // Biometric Toggle
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(strings.biometricUnlockToggle, color = colors.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        Text(
                                            text = if (biometricAvailable) strings.biometricUnlockDesc else strings.biometricUnavailableNote,
                                            color = if (biometricAvailable) colors.textTertiary else colors.accentPink,
                                            fontSize = 11.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Switch(
                                        checked = uiState.biometricLockEnabled && uiState.pinLockEnabled,
                                        enabled = uiState.pinLockEnabled && biometricAvailable,
                                        onCheckedChange = onBiometricLockChange,
                                        modifier = Modifier.testTag("settings_biometric_switch"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = colors.accentCyan,
                                            checkedTrackColor = colors.accentCyan.copy(alpha = 0.45f)
                                        )
                                    )
                                }

                                if (uiState.pinLockEnabled) {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(strings.biometricModeLabel, color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        BiometricAuthMode.entries.forEach { mode ->
                                            val selected = uiState.biometricMode == mode
                                            val label = when (mode) {
                                                BiometricAuthMode.AUTO -> strings.biometricModeAuto
                                                BiometricAuthMode.FINGERPRINT -> strings.biometricModeFingerprint
                                                BiometricAuthMode.FACE -> strings.biometricModeFace
                                            }
                                            FilterChip(
                                                selected = selected,
                                                onClick = { onBiometricModeChange(mode) },
                                                label = { Text(label, fontSize = 12.sp) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("settings_bio_mode_${mode.id}")
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(strings.sensorPlacementLabel, color = colors.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FingerprintSensorPlacement.entries.forEach { placement ->
                                            val selected = uiState.sensorPlacement == placement
                                            val label = when (placement) {
                                                FingerprintSensorPlacement.UNDER_DISPLAY -> strings.sensorPlacementUnderDisplay
                                                FingerprintSensorPlacement.SIDE -> strings.sensorPlacementSide
                                                FingerprintSensorPlacement.REAR -> strings.sensorPlacementRear
                                                FingerprintSensorPlacement.FACE -> strings.sensorPlacementFace
                                            }
                                            FilterChip(
                                                selected = selected,
                                                onClick = { onSensorPlacementChange(placement) },
                                                label = { Text(label, fontSize = 12.sp) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("settings_sensor_${placement.id}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        } // End Advanced Profile / SAF Folders / Ghost Cleanup / Security block

                        Spacer(modifier = Modifier.height(115.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupPinLockDialog(
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSavePin: (String) -> Unit
) {
    val colors = LocalLiquidColors.current
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val canSubmit = pin.length == 4 && confirmPin.length == 4

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("pin_setup_dialog"),
        containerColor = if (colors.isDark) Color(0xFF151924) else Color(0xFFF6F9FC),
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        icon = {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = colors.accentCyan
            )
        },
        title = {
            Text(
                text = strings.enterNewPinTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = strings.appLockPinDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )

                OutlinedTextField(
                    value = pin,
                    onValueChange = { input ->
                        val digitsOnly = input.filter { it.isDigit() }.take(4)
                        pin = digitsOnly
                        errorMessage = null
                    },
                    label = { Text(strings.enterNewPinTitle) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_input_field"),
                    shape = RoundedCornerShape(14.dp)
                )

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { input ->
                        val digitsOnly = input.filter { it.isDigit() }.take(4)
                        confirmPin = digitsOnly
                        errorMessage = if (digitsOnly.length == 4 && digitsOnly != pin) {
                            strings.pinMismatchError
                        } else {
                            null
                        }
                    },
                    label = { Text(strings.confirmPinPrompt) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    isError = errorMessage != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_confirm_field"),
                    shape = RoundedCornerShape(14.dp)
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = colors.accentPink,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pin.length == 4 && pin == confirmPin) {
                        onSavePin(pin)
                    } else {
                        errorMessage = strings.pinMismatchError
                    }
                },
                enabled = canSubmit,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pin_save_confirm_btn"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = if (colors.isDark) Color.Black else Color.White
                )
            ) {
                Text(strings.save, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("pin_setup_cancel_btn")
            ) {
                Text(strings.cancel, color = colors.textSecondary)
            }
        }
    )
}

@Composable
private fun Float32AndDrcToggleCards(
    float32Enabled: Boolean,
    studioDrcEnabled: Boolean,
    strings: AppStrings,
    testTagPrefix: String,
    onFloat32Change: (Boolean) -> Unit,
    onStudioDrcChange: (Boolean) -> Unit
) {
    val colors = LocalLiquidColors.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 32-bit Float Hi-Res Engine Card
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            backgroundColor = if (float32Enabled) colors.primary.copy(alpha = 0.12f) else colors.surfaceGlass,
            border = if (float32Enabled) colors.glowBorder else colors.glassBorder
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = if (float32Enabled) colors.primary else colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.float32EngineTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = if (float32Enabled) colors.primary else colors.textPrimary
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.float32EngineDesc,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Switch(
                    checked = float32Enabled,
                    onCheckedChange = onFloat32Change,
                    modifier = Modifier.testTag("${testTagPrefix}_float32_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.primary,
                        checkedTrackColor = colors.primary.copy(alpha = 0.35f),
                        uncheckedThumbColor = colors.textSecondary,
                        uncheckedTrackColor = colors.surfaceGlass
                    )
                )
            }
        }

        // Studio Dynamic Range Compression (DRC) Card
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)),
            shape = RoundedCornerShape(16.dp),
            backgroundColor = if (studioDrcEnabled) colors.secondary.copy(alpha = 0.14f) else colors.surfaceGlass,
            border = if (studioDrcEnabled) colors.glowBorder else colors.glassBorder
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = null,
                            tint = if (studioDrcEnabled) colors.secondary else colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.studioDrcTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = if (studioDrcEnabled) colors.secondary else colors.textPrimary
                            )
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.studioDrcDesc,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Switch(
                    checked = studioDrcEnabled,
                    onCheckedChange = onStudioDrcChange,
                    modifier = Modifier.testTag("${testTagPrefix}_studio_drc_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.accentViolet,
                        checkedTrackColor = colors.accentViolet.copy(alpha = 0.35f),
                        uncheckedThumbColor = colors.textSecondary,
                        uncheckedTrackColor = colors.surfaceGlass
                    )
                )
            }
        }
    }
}


