package com.example.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.audio.EqualizerSpec
import com.example.domain.model.EqualizerPreset
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.components.LiquidSlider
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.theme.LocalLiquidMonoFontFamily
import kotlin.math.roundToInt

fun formatSignedDb(db: Float): String {
    val tenths = (db * 10f).roundToInt()
    val absTenths = kotlin.math.abs(tenths)
    val whole = absTenths / 10
    val frac = absTenths % 10
    val prefix = when {
        tenths > 0 -> "+"
        tenths < 0 -> "-"
        else -> ""
    }
    return "$prefix$whole.$frac dB"
}

@Composable
fun VerticalStudioFader(
    gainDb: Float,
    frequencyLabel: String,
    onGainChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val faderHeight = 170.dp
    val faderWidth = 44.dp

    val normalized = remember(gainDb) {
        ((gainDb + EqualizerSpec.MAX_GAIN_DB) / (EqualizerSpec.MAX_GAIN_DB - EqualizerSpec.MIN_GAIN_DB)).coerceIn(0f, 1f)
    }

    Column(
        modifier = modifier
            .width(faderWidth)
            .height(240.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (gainDb > 0) "+${gainDb.toInt()} dB" else "${gainDb.toInt()} dB",
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = LocalLiquidMonoFontFamily.current,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    gainDb > 0 -> colors.accentCyan
                    gainDb < 0 -> colors.accentPink
                    else -> colors.textTertiary
                }
            )
        )

        Box(
            modifier = Modifier
                .width(faderWidth)
                .height(faderHeight)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val ratio = 1f - (offset.y / size.height)
                        val span = EqualizerSpec.MAX_GAIN_DB - EqualizerSpec.MIN_GAIN_DB
                        val newGain = (ratio * span + EqualizerSpec.MIN_GAIN_DB).coerceIn(EqualizerSpec.MIN_GAIN_DB, EqualizerSpec.MAX_GAIN_DB)
                        onGainChange(newGain)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val ratio = 1f - (change.position.y / size.height)
                        val span = EqualizerSpec.MAX_GAIN_DB - EqualizerSpec.MIN_GAIN_DB
                        val newGain = (ratio * span + EqualizerSpec.MIN_GAIN_DB).coerceIn(EqualizerSpec.MIN_GAIN_DB, EqualizerSpec.MAX_GAIN_DB)
                        onGainChange(newGain)
                    }
                },
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (colors.isDark) Color(0x33FFFFFF) else Color(0x22000000))
            )

            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(2.dp)
                    .align(Alignment.Center)
                    .background(colors.textTertiary.copy(alpha = 0.5f))
            )

            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight(fraction = normalized)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.accentPink,
                                colors.accentCyan
                            )
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .align(Alignment.BottomCenter)
            ) {
                Box(
                    modifier = Modifier
                        .offset(y = (-((normalized * 150.dp.value)).dp))
                        .align(Alignment.BottomCenter)
                        .size(width = 38.dp, height = 22.dp)
                        .shadow(4.dp, RoundedCornerShape(6.dp))
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    colors.surfaceGlass,
                                    colors.accentCyan.copy(alpha = 0.35f)
                                )
                            )
                        )
                        .background(colors.surfaceGlass)
                ) {
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(2.5.dp)
                            .align(Alignment.Center)
                            .background(colors.accentCyan)
                    )
                }
            }
        }

        Text(
            text = frequencyLabel,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = LocalLiquidMonoFontFamily.current,
                fontSize = 9.sp,
                color = colors.textSecondary,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

@Composable
fun StudioTenBandMixerCard(
    strings: AppStrings,
    currentPresetName: String,
    preampDb: Float,
    gains10: List<Float>,
    onPreampChange: (Float) -> Unit,
    onBandGainChange: (Int, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val safePreamp = EqualizerSpec.clampPreamp(preampDb)

    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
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
                Text(
                    text = currentPresetName,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.accentCyan,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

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
                    text = formatSignedDb(safePreamp),
                    color = colors.accentCyan,
                    fontFamily = LocalLiquidMonoFontFamily.current,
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

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EqualizerSpec.BAND_LABELS.forEachIndexed { index, freq ->
                    val gain = gains10.getOrElse(index) { 0f }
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
}

@Composable
fun StudioPresetSelectorRow(
    presets: List<EqualizerPreset>,
    selectedPresetName: String,
    onSelectPreset: (EqualizerPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        presets.forEach { preset ->
            val selected = preset.name.equals(selectedPresetName, ignoreCase = true)
            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) colors.primary.copy(alpha = 0.24f) else colors.surfaceGlass)
                    .clickable { onSelectPreset(preset) }
                    .padding(horizontal = 14.dp)
                    .testTag("eq_preset_${preset.name}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = preset.name,
                    color = if (selected) colors.primary else colors.textPrimary,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun DesktopNativeSetupDialog(
    strings: AppStrings,
    vlcAvailable: Boolean,
    vlcPath: String?,
    ffmpegAvailable: Boolean,
    ffmpegPath: String?,
    showDownloadGuide: Boolean,
    onSelectVlcFolder: () -> Unit,
    onSelectFfmpegFolder: () -> Unit,
    onToggleDownloadGuide: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalLiquidColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Text(
                text = strings.nativeEngineMissingTitle,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (vlcAvailable) {
                        "${strings.nativeReadyLabel}: ${vlcPath.orEmpty()}"
                    } else {
                        strings.nativeVlcMissingBody
                    },
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
                OutlinedButton(
                    onClick = onSelectVlcFolder,
                    modifier = Modifier.fillMaxWidth().testTag("native_select_vlc_btn")
                ) {
                    Text("${strings.nativeSelectFolderBtn} (libvlc)")
                }

                Text(
                    text = if (ffmpegAvailable) {
                        "FFmpeg: ${ffmpegPath.orEmpty()}"
                    } else {
                        strings.nativeFfmpegMissingBody
                    },
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
                OutlinedButton(
                    onClick = onSelectFfmpegFolder,
                    modifier = Modifier.fillMaxWidth().testTag("native_select_ffmpeg_btn")
                ) {
                    Text("${strings.nativeSelectFolderBtn} (ffmpeg)")
                }

                if (showDownloadGuide) {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        backgroundColor = colors.surfaceGlass
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "1. Install VLC Media Player 64-bit (videolan.org) or copy libvlc.dll + libvlccore.dll + plugins/ into resources/windows/vlc/.",
                                color = colors.textPrimary,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "2. Copy ffmpeg.exe into resources/windows/ffmpeg/ or select its folder above for instant lossless batch conversion.",
                                color = colors.textPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onToggleDownloadGuide(!showDownloadGuide) },
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
            ) {
                Text(strings.nativeDownloadGuideBtn, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.closeLabel, color = colors.textSecondary)
            }
        }
    )
}
