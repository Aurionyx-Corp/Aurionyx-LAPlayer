package com.example.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.presentation.components.LaPlayerCoverShowcase
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.theme.LocalLiquidMonoFontFamily
import com.example.shared.SharedBuildInfo

@Composable
fun DesktopSettingsPane(
    controller: DesktopController,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val settings = controller.settings
    val runtimeStatus by controller.runtimeStatus.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        controller.settingsError?.let { error ->
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp
                )
                if (controller.settingsRecoveryRequired) {
                    OutlinedButton(onClick = controller::recoverSettings) {
                        Text("Restore default settings (keep a backup)")
                    }
                }
            }
        }

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            border = colors.glowBorder
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LaPlayerCoverShowcase(
                    strings = strings,
                    versionName = SharedBuildInfo.VERSION_NAME,
                    artworkSize = 156.dp,
                    showInteractiveHint = false
                )
                Text(
                    text = "Aurionyx Corporation  •  Ocean Glass",
                    color = colors.accentCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )
                Text(
                    text = "LAPlayer ${SharedBuildInfo.VERSION_NAME}  /  DESKTOP EDITION",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontFamily = LocalLiquidMonoFontFamily.current
                )
            }
        }

        // Theme selector
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = colors.glassBorder
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.theme, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppTheme.entries.filter { it != AppTheme.ADAPTIVE }.forEach { theme ->
                        val selected = settings.theme == theme
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) colors.primary.copy(alpha = 0.24f) else colors.surfaceGlass)
                                .clickable { controller.setTheme(theme) }
                                .padding(horizontal = 12.dp)
                                .testTag("desktop_theme_${theme.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = theme.displayName,
                                color = if (selected) colors.primary else colors.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Language selector
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = colors.glassBorder
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.language, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = settings.language == lang
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) colors.accentCyan.copy(alpha = 0.22f) else colors.surfaceGlass)
                                .clickable { controller.setLanguage(lang) }
                                .padding(horizontal = 12.dp)
                                .testTag("desktop_lang_${lang.code}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = lang.nativeName,
                                color = if (selected) colors.accentCyan else colors.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // ALKeyboard + Native Runtime Status
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = colors.glassBorder
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.imeWizardTitle, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                        Text(strings.speechAndKeyboardSectionDesc, color = colors.textTertiary, fontSize = 12.sp)
                    }
                    Switch(
                        checked = settings.showInAppKeyboard,
                        onCheckedChange = controller::setShowInAppKeyboard
                    )
                }

                Text(
                    text = "VLC: ${runtimeStatus.vlcDirectory ?: strings.nativeVlcMissingBody}",
                    fontFamily = LocalLiquidMonoFontFamily.current,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
                Text(
                    text = "FFmpeg: ${runtimeStatus.ffmpegExecutablePath ?: strings.nativeFfmpegMissingBody}",
                    fontFamily = LocalLiquidMonoFontFamily.current,
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { controller.showNativeSetupDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                    ) {
                        Text(strings.nativeSelectFolderBtn, color = Color.White)
                    }
                    OutlinedButton(onClick = controller::pickAndAddMusicFolder) {
                        Text(strings.addMusicFolder)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
