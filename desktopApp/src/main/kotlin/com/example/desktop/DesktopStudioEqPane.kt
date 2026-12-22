package com.example.desktop

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.audio.BuiltInEqualizerPresets
import com.example.domain.audio.EngineBackendType
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.components.LiquidSlider
import com.example.presentation.localization.AppStrings
import com.example.presentation.screens.StudioPresetSelectorRow
import com.example.presentation.screens.StudioTenBandMixerCard
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.theme.LocalLiquidMonoFontFamily

@Composable
fun DesktopStudioEqPane(
    controller: DesktopController,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val runtimeStatus by controller.runtimeStatus.collectAsState()
    val settings = controller.settings

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = colors.glassBorder
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AURIONYX  /  SOUND STUDIO",
                        color = colors.accentCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = strings.equalizer,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = when (runtimeStatus.activeBackend) {
                            EngineBackendType.DESKTOP_VLC_WASAPI -> "libvlc WASAPI Native 10-Band EQ + Preamp"
                            EngineBackendType.DESKTOP_JAVASOUND_FALLBACK -> "JVM Biquad 10-Band EQ + Preamp (Safe Fallback)"
                            EngineBackendType.ANDROID_MEDIA3 -> "Android AudioFX"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = LocalLiquidMonoFontFamily.current,
                        color = colors.accentCyan
                    )
                }
                OutlinedButton(
                    onClick = { controller.showNativeSetupDialog = true },
                    modifier = Modifier.testTag("desktop_eq_runtime_btn")
                ) {
                    Text(if (runtimeStatus.vlcAvailable) strings.nativeReadyLabel else strings.nativeSelectFolderBtn)
                }
            }
        }

        StudioPresetSelectorRow(
            presets = BuiltInEqualizerPresets.all,
            selectedPresetName = settings.equalizerPresetName,
            onSelectPreset = controller::applyPreset
        )

        StudioTenBandMixerCard(
            strings = strings,
            currentPresetName = settings.equalizerPresetName,
            preampDb = settings.preampDb,
            gains10 = settings.equalizerGains10,
            onPreampChange = controller::setPreampDb,
            onBandGainChange = controller::setBandGain
        )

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
                    Text(strings.bassBoost, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${settings.bassBoostPercent}%",
                        fontFamily = LocalLiquidMonoFontFamily.current,
                        color = colors.accentCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
                LiquidSlider(
                    value = settings.bassBoostPercent.toFloat(),
                    onValueChange = { controller.setBassBoost(it.toInt()) },
                    valueRange = 0f..100f,
                    activeBrush = Brush.horizontalGradient(listOf(colors.accentPink, colors.primary)),
                    modifier = Modifier.fillMaxWidth().testTag("desktop_bass_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.clarityMode, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                        Text(strings.clarityModeDesc, color = colors.textTertiary, fontSize = 12.sp)
                    }
                    Switch(
                        checked = settings.clarityMode,
                        onCheckedChange = controller::setClarityMode
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gapless Playback", color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                        Text("Persistent WASAPI audio sink with zero click or pause between tracks", color = colors.textTertiary, fontSize = 12.sp)
                    }
                    Switch(
                        checked = settings.gaplessEnabled,
                        onCheckedChange = controller::setGaplessEnabled
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
