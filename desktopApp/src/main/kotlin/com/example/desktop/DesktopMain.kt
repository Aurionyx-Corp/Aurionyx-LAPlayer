package com.example.desktop

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.example.domain.audio.EngineBackendType
import com.example.domain.performance.DevicePerformanceResolver
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.components.CulturalBackgroundWatermark
import com.example.presentation.components.HarmonyKeyboardController
import com.example.presentation.components.HarmonyKeyboardTextFieldScope
import com.example.presentation.components.LiquidShaderBackground
import com.example.presentation.components.LocalHarmonyKeyboardController
import com.example.presentation.components.LocalHarmonyKeyboardEnabled
import com.example.presentation.components.defaultKeyboardLayoutFor
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.screens.DesktopNativeSetupDialog
import com.example.presentation.theme.LiquidGlassTheme
import com.example.presentation.theme.LocalCulturalStyle
import com.example.presentation.theme.LocalLiquidColors
import com.example.shared.SharedBuildInfo

fun main() = application {
    val controller = remember { DesktopController() }
    DisposableEffect(Unit) {
        onDispose { controller.shutdown() }
    }

    val windowState = rememberWindowState(width = 1360.dp, height = 860.dp)
    Window(
        onCloseRequest = {
            controller.shutdown()
            exitApplication()
        },
        state = windowState,
        title = "${SharedBuildInfo.APP_NAME} ${SharedBuildInfo.VERSION_NAME}"
    ) {
        LAPlayerDesktopApp(controller = controller)
    }
}

@Composable
fun LAPlayerDesktopApp(controller: DesktopController) {
    val settings = controller.settings
    val strings = remember(settings.language) { LocalizedStrings.get(settings.language) }
    val perfProfile = remember { DevicePerformanceResolver.resolveDesktop() }
    val keyboardController = remember { HarmonyKeyboardController(defaultKeyboardLayoutFor(settings.language)) }

    LiquidGlassTheme(
        appTheme = settings.theme,
        language = settings.language
    ) {
        val colors = LocalLiquidColors.current
        val culturalStyle = LocalCulturalStyle.current
        val engineState by controller.audioEngine.state.collectAsState()
        val runtimeStatus by controller.runtimeStatus.collectAsState()

        CompositionLocalProvider(
            LocalPerformanceProfile provides perfProfile,
            LocalHarmonyKeyboardController provides keyboardController,
            LocalHarmonyKeyboardEnabled provides settings.showInAppKeyboard
        ) {
            HarmonyKeyboardTextFieldScope {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.background)
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown && !keyboardController.isVisible) {
                                when (keyEvent.key) {
                                    Key.Spacebar -> {
                                        controller.togglePlayPause()
                                        true
                                    }
                                    Key.DirectionRight -> {
                                        controller.seekTo(engineState.positionMs + 5000L)
                                        true
                                    }
                                    Key.DirectionLeft -> {
                                        controller.seekTo((engineState.positionMs - 5000L).coerceAtLeast(0L))
                                        true
                                    }
                                    else -> false
                                }
                            } else {
                                false
                            }
                        }
                ) {
                    LiquidShaderBackground(
                        theme = settings.theme,
                        isPlaying = engineState.isPlaying,
                        modifier = Modifier.fillMaxSize()
                    )
                    CulturalBackgroundWatermark(
                        style = culturalStyle,
                        isDark = colors.isDark,
                        modifier = Modifier.fillMaxSize()
                    )

                    Row(modifier = Modifier.fillMaxSize()) {
                        NavigationRail(
                            containerColor = colors.bottomBarGlass.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxHeight().width(88.dp)
                        ) {
                            Spacer(Modifier.height(18.dp))
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 18.dp)
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.primaryGradient),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("LA", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
                            }
                            NavigationRailItem(
                                selected = controller.activeTab == DesktopTab.LIBRARY,
                                onClick = { controller.activeTab = DesktopTab.LIBRARY },
                                icon = { Icon(Icons.Default.LibraryMusic, contentDescription = strings.audioTab) },
                                label = { Text(strings.audioTab, fontSize = 11.sp) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colors.primary,
                                    selectedTextColor = colors.primary,
                                    unselectedIconColor = colors.textSecondary,
                                    unselectedTextColor = colors.textSecondary
                                )
                            )
                            NavigationRailItem(
                                selected = controller.activeTab == DesktopTab.EQUALIZER,
                                onClick = { controller.activeTab = DesktopTab.EQUALIZER },
                                icon = { Icon(Icons.Default.Equalizer, contentDescription = strings.equalizer) },
                                label = { Text(strings.equalizer, fontSize = 11.sp) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colors.primary,
                                    selectedTextColor = colors.primary,
                                    unselectedIconColor = colors.textSecondary,
                                    unselectedTextColor = colors.textSecondary
                                )
                            )
                            NavigationRailItem(
                                selected = controller.activeTab == DesktopTab.CONVERTER,
                                onClick = { controller.activeTab = DesktopTab.CONVERTER },
                                icon = { Icon(Icons.Default.Transform, contentDescription = strings.convertAudio) },
                                label = { Text(strings.convertAudio, fontSize = 11.sp) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colors.primary,
                                    selectedTextColor = colors.primary,
                                    unselectedIconColor = colors.textSecondary,
                                    unselectedTextColor = colors.textSecondary
                                )
                            )
                            NavigationRailItem(
                                selected = controller.activeTab == DesktopTab.SETTINGS,
                                onClick = { controller.activeTab = DesktopTab.SETTINGS },
                                icon = { Icon(Icons.Default.Settings, contentDescription = strings.settings) },
                                label = { Text(strings.settings, fontSize = 11.sp) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = colors.primary,
                                    selectedTextColor = colors.primary,
                                    unselectedIconColor = colors.textSecondary,
                                    unselectedTextColor = colors.textSecondary
                                )
                            )
                            Spacer(Modifier.weight(1f))
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Top Status Bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "AURIONYX  /  LIQUID HARMONY  /  ${SharedBuildInfo.VERSION_NAME}",
                                        color = colors.accentCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        letterSpacing = 1.5.sp
                                    )
                                    Text(
                                        text = "${strings.appTitle} Studio",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val isStudioVlc = runtimeStatus.activeBackend == EngineBackendType.DESKTOP_VLC_WASAPI
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(
                                                if (isStudioVlc) colors.accentCyan.copy(alpha = 0.18f)
                                                else Color(0xFFFFB74D).copy(alpha = 0.22f)
                                            )
                                            .clickable { controller.showNativeSetupDialog = true }
                                            .padding(horizontal = 12.dp, vertical = 7.dp)
                                            .testTag("desktop_native_status_pill")
                                    ) {
                                        Text(
                                            text = if (isStudioVlc) {
                                                "${strings.nativeReadyLabel} (WASAPI)"
                                            } else {
                                                strings.nativeFallbackActiveBanner
                                            },
                                            color = if (isStudioVlc) colors.accentCyan else Color(0xFFFFD54F),
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            val next = !settings.showInAppKeyboard
                                            controller.setShowInAppKeyboard(next)
                                            if (next) {
                                                keyboardController.attachField(
                                                    fieldKey = "desktop_library_search",
                                                    value = controller.searchQuery,
                                                    onValueChange = { controller.searchQuery = it },
                                                    actionLabel = strings.imeActionSearch,
                                                    numericOnly = false,
                                                    onDone = null
                                                )
                                            } else {
                                                keyboardController.dismiss()
                                            }
                                        },
                                        modifier = Modifier.size(48.dp).testTag("desktop_toggle_keyboard_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Keyboard,
                                            contentDescription = strings.settingsTabKeyboard,
                                            tint = if (settings.showInAppKeyboard) colors.accentCyan else colors.textSecondary
                                        )
                                    }
                                }
                            }

                            AnimatedContent(
                                targetState = controller.activeTab,
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                transitionSpec = {
                                    (fadeIn(tween(300)) + slideInHorizontally(tween(300)) { it / 32 }) togetherWith
                                        (fadeOut(tween(220)) + slideOutHorizontally(tween(220)) { -it / 36 })
                                },
                                label = "desktop_tab_transition"
                            ) { activeTab ->
                                when (activeTab) {
                                    DesktopTab.LIBRARY -> DesktopLibraryPane(controller, strings)
                                    DesktopTab.EQUALIZER -> DesktopStudioEqPane(controller, strings)
                                    DesktopTab.CONVERTER -> DesktopConverterPane(controller, strings)
                                    DesktopTab.SETTINGS -> DesktopSettingsPane(controller, strings)
                                }
                            }

                            DesktopKeyboardDock(
                                controller = keyboardController,
                                appLanguage = settings.language,
                                strings = strings
                            )
                        }
                    }

                    if (controller.showNativeSetupDialog) {
                        DesktopNativeSetupDialog(
                            strings = strings,
                            vlcAvailable = runtimeStatus.vlcAvailable,
                            vlcPath = runtimeStatus.vlcDirectory,
                            ffmpegAvailable = runtimeStatus.ffmpegAvailable,
                            ffmpegPath = runtimeStatus.ffmpegExecutablePath,
                            showDownloadGuide = controller.showDownloadGuide,
                            onSelectVlcFolder = controller::pickAndConfigureVlcFolder,
                            onSelectFfmpegFolder = controller::pickAndConfigureFfmpegLocation,
                            onToggleDownloadGuide = { controller.showDownloadGuide = it },
                            onDismiss = { controller.showNativeSetupDialog = false }
                        )
                    }
                }
            }
        }
    }
}
