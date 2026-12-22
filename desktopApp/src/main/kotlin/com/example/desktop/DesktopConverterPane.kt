package com.example.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.AudioExportFormat
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.theme.LocalLiquidMonoFontFamily

@Composable
fun DesktopConverterPane(
    controller: DesktopController,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val runtimeStatus by controller.runtimeStatus.collectAsState()
    val progress = controller.conversionProgress
    val tracks = controller.filteredTracks()

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "AURIONYX  /  MEDIA WORKSHOP",
                color = colors.accentCyan,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
            Text(
                text = strings.convertAudio,
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Batch conversion  •  Precision formats  •  Local processing",
                color = colors.textSecondary,
                fontSize = 12.sp
            )
        }

        if (!runtimeStatus.ffmpegAvailable) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                backgroundColor = colors.accentPink.copy(alpha = 0.14f),
                border = colors.glowBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.nativeEngineMissingTitle, color = colors.textPrimary, fontWeight = FontWeight.Bold)
                        Text(strings.nativeFfmpegMissingBody, color = colors.textSecondary, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Button(
                        onClick = { controller.showNativeSetupDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                    ) {
                        Text(strings.nativeSelectFolderBtn, color = Color.White)
                    }
                }
            }
        }

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            border = colors.glassBorder
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = strings.targetFormatLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioExportFormat.entries.forEach { format ->
                        val selected = controller.converterFormat == format
                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) colors.primary.copy(alpha = 0.24f) else colors.surfaceGlass)
                                .clickable { controller.converterFormat = format }
                                .padding(horizontal = 14.dp)
                                .testTag("converter_format_${format.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = format.displayLabel,
                                color = if (selected) colors.primary else colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (!controller.converterFormat.isLossless) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(128, 192, 256, 320).forEach { kbps ->
                            val selected = controller.converterBitrateKbps == kbps
                            Box(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) colors.accentCyan.copy(alpha = 0.22f) else colors.surfaceGlass)
                                    .clickable { controller.converterBitrateKbps = kbps }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$kbps kbps",
                                    fontFamily = LocalLiquidMonoFontFamily.current,
                                    fontSize = 11.sp,
                                    color = if (selected) colors.accentCyan else colors.textSecondary
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${controller.selectedConverterTrackIds.size} selected",
                        color = colors.textSecondary,
                        fontSize = 13.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (progress.isRunning) {
                            OutlinedButton(onClick = controller::cancelBatchConversion) {
                                Text(strings.cancel)
                            }
                        }
                        Button(
                            onClick = controller::startBatchConversion,
                            enabled = !progress.isRunning && controller.selectedConverterTrackIds.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                            modifier = Modifier.testTag("desktop_start_convert_btn")
                        ) {
                            Text(strings.startConvertBtn, color = Color.White)
                        }
                    }
                }

                if (progress.isRunning) {
                    Text(
                        text = "${progress.activeTrackTitle} (${progress.completedCount}/${progress.totalCount}) — ${progress.currentPercent}%",
                        color = colors.accentCyan,
                        fontSize = 12.sp
                    )
                    LinearProgressIndicator(
                        progress = { (progress.currentPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                }

                progress.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                    Text(err, color = colors.accentPink, fontSize = 12.sp)
                }
            }
        }

        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth().weight(1f),
            shape = RoundedCornerShape(22.dp),
            border = colors.glassBorder
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(tracks, key = { it.id }) { track ->
                    val checked = track.id in controller.selectedConverterTrackIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (checked) colors.primary.copy(alpha = 0.14f) else colors.surfaceCard)
                            .clickable { controller.toggleConverterSelection(track.id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { controller.toggleConverterSelection(track.id) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${track.artist} • ${track.format}", color = colors.textSecondary, fontSize = 12.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
