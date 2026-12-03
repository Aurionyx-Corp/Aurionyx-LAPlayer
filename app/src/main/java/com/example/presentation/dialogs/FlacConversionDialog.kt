package com.example.presentation.dialogs

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.AudioExportFormat
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.viewmodel.FlacConversionUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlacConversionDialog(
    state: FlacConversionUiState,
    strings: AppStrings,
    onStartConversion: (format: AudioExportFormat, bitrateKbps: Int, deleteOriginal: Boolean) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onAddFiles: (List<Uri>) -> Unit = {},
    onUnifiedFormatChange: (Boolean) -> Unit = {},
    onBatchItemFormatChange: (itemId: String, format: AudioExportFormat, bitrateKbps: Int?) -> Unit = { _, _, _ -> },
    onBatchItemDeleteToggle: (itemId: String) -> Unit = {},
    onRemoveBatchItem: (itemId: String) -> Unit = {}
) {
    val colors = LocalLiquidColors.current

    var selectedFormat by remember(state.track?.id, state.isBatchMode) { mutableStateOf(state.selectedFormat) }
    var selectedBitrate by remember(state.track?.id, state.isBatchMode) { mutableIntStateOf(state.selectedBitrateKbps) }
    var deleteOriginal by remember(state.track?.id, state.isBatchMode) { mutableStateOf(state.deleteOriginal) }

    val multiFilePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddFiles(uris)
        }
    }

    Dialog(
        onDismissRequest = {
            if (!state.isConverting) {
                onDismiss()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !state.isConverting,
            dismissOnClickOutside = !state.isConverting
        )
    ) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(24.dp))
                .testTag("flac_conversion_dialog"),
            shape = RoundedCornerShape(24.dp),
            backgroundColor = colors.surface.copy(alpha = 0.94f),
            border = colors.glassBorder
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when {
                    state.isConfiguring && (state.track != null || state.isBatchMode) -> {
                        val isBatchView = state.isBatchMode || state.batchItems.size > 1 || state.batchItems.any { it.isVideo }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Transform,
                                contentDescription = if (isBatchView) strings.batchConverterTitle else strings.audioConverterTitle,
                                tint = colors.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = if (isBatchView) strings.batchConverterTitle else strings.audioConverterTitle,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    fontSize = 18.sp
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (!isBatchView && state.track != null) {
                            val track = state.track
                            // Source track summary
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surfaceGlass.copy(alpha = 0.55f))
                                    .border(1.dp, Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.24f), RoundedCornerShape(16.dp))
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AudioFile,
                                    contentDescription = strings.sourceFormatLabel,
                                    tint = colors.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${strings.sourceFormatLabel}: ${track.format} • ${track.bitrate} kbps",
                                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        multiFilePickerLauncher.launch(arrayOf("audio/*", "video/*"))
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = colors.glassBorder,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_add_files_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.batchAddFilesBtn, color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            // Batch queue header + Add files button
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = String.format(strings.batchFilesCountFormat, state.batchItems.size),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = colors.accentCyan,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            multiFilePickerLauncher.launch(arrayOf("audio/*", "video/*"))
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    border = colors.glassBorder,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("batch_add_files_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.batchAddFilesBtn, color = colors.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // "Unified format for all" checkbox
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.surfaceGlass.copy(alpha = 0.50f))
                                    .border(1.dp, Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.22f), RoundedCornerShape(14.dp))
                                    .clickable { onUnifiedFormatChange(!state.unifiedFormatForAll) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("converter_unified_format_checkbox"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = state.unifiedFormatForAll,
                                    onCheckedChange = onUnifiedFormatChange,
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = colors.primary,
                                        uncheckedColor = colors.textSecondary
                                    )
                                )
                                Text(
                                    text = strings.unifiedFormatForAllLabel,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Batch queue items with per-file 3-dot override menu
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                state.batchItems.forEach { item ->
                                    val resolvedFormat = if (state.unifiedFormatForAll) {
                                        selectedFormat
                                    } else {
                                        item.customFormat ?: selectedFormat
                                    }
                                    val resolvedBitrate = item.customBitrateKbps ?: selectedBitrate
                                    var showItemMenu by remember(item.id) { mutableStateOf(false) }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.surfaceGlass.copy(alpha = 0.52f))
                                            .border(1.dp, Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.24f), RoundedCornerShape(14.dp))
                                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (item.isVideo) Icons.Default.Movie else Icons.Default.AudioFile,
                                            contentDescription = if (item.isVideo) strings.videoToAudioExtractLabel else strings.sourceFormatLabel,
                                            tint = if (item.isVideo) colors.accentCyan else colors.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    color = colors.textPrimary,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val sourceTag = if (item.isVideo) {
                                                "${strings.videoToAudioExtractLabel} • ${item.sourceFormat}"
                                            } else {
                                                item.sourceFormat
                                            }
                                            val targetTag = if (resolvedFormat.isLossless) {
                                                resolvedFormat.displayLabel
                                            } else {
                                                "${resolvedFormat.displayLabel} ${resolvedBitrate}k"
                                            }
                                            Text(
                                                text = "$sourceTag → $targetTag" + if (item.deleteOriginal) " • 🗑" else "",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = if (!state.unifiedFormatForAll && item.customFormat != null) colors.accentCyan else colors.textSecondary,
                                                    fontSize = 10.5.sp
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        Box {
                                            IconButton(
                                                onClick = { showItemMenu = true },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("batch_item_menu_btn_${item.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.MoreVert,
                                                    contentDescription = strings.batchFileFormatMenuLabel,
                                                    tint = colors.textSecondary
                                                )
                                            }

                                            DropdownMenu(
                                                expanded = showItemMenu,
                                                onDismissRequest = { showItemMenu = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = strings.batchFileFormatMenuLabel,
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.sp,
                                                            color = colors.primary
                                                        )
                                                    },
                                                    onClick = {},
                                                    enabled = false
                                                )
                                                AudioExportFormat.entries.forEach { fmt ->
                                                    val isFmtActive = (item.customFormat ?: selectedFormat) == fmt
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = fmt.displayLabel,
                                                                fontWeight = if (isFmtActive) FontWeight.Bold else FontWeight.Normal
                                                            )
                                                        },
                                                        leadingIcon = if (isFmtActive) {
                                                            { Icon(Icons.Default.Check, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp)) }
                                                        } else null,
                                                        onClick = {
                                                            onBatchItemFormatChange(item.id, fmt, resolvedBitrate)
                                                            showItemMenu = false
                                                        },
                                                        modifier = Modifier.testTag("batch_item_format_${item.id}_${fmt.name.lowercase()}")
                                                    )
                                                }
                                                if (!resolvedFormat.isLossless) {
                                                    HorizontalDivider()
                                                    listOf(128, 192, 256, 320).forEach { br ->
                                                        DropdownMenuItem(
                                                            text = { Text("${strings.bitrateLabel}: ${br} kbps") },
                                                            leadingIcon = if (resolvedBitrate == br) {
                                                                { Icon(Icons.Default.Check, contentDescription = null, tint = colors.secondary, modifier = Modifier.size(16.dp)) }
                                                            } else null,
                                                            onClick = {
                                                                onBatchItemFormatChange(item.id, resolvedFormat, br)
                                                                showItemMenu = false
                                                            }
                                                        )
                                                    }
                                                }
                                                HorizontalDivider()
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = if (item.deleteOriginal) "✓ ${strings.deleteOriginalAfterConvert}" else strings.deleteOriginalAfterConvert,
                                                            maxLines = 2
                                                        )
                                                    },
                                                    onClick = {
                                                        onBatchItemDeleteToggle(item.id)
                                                        showItemMenu = false
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(strings.batchRemoveFileLabel, color = colors.secondary) },
                                                    leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = colors.secondary) },
                                                    onClick = {
                                                        onRemoveBatchItem(item.id)
                                                        showItemMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Format selection chips
                        Text(
                            text = strings.targetFormatLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = colors.textSecondary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        com.example.presentation.components.HarmonyFlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalSpacing = 8.dp,
                            verticalSpacing = 8.dp
                        ) {
                            AudioExportFormat.entries.forEach { format ->
                                val isSelected = selectedFormat == format
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedFormat = format },
                                    label = {
                                        Text(
                                            text = format.displayLabel,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("converter_format_${format.id.lowercase()}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = colors.primary.copy(alpha = 0.24f),
                                        selectedLabelColor = colors.primary,
                                        containerColor = colors.surfaceGlass.copy(alpha = 0.45f),
                                        labelColor = colors.textPrimary
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Bitrate selector for lossy formats
                        if (!selectedFormat.isLossless) {
                            Text(
                                text = strings.bitrateLabel,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = colors.textSecondary,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(128, 192, 256, 320).forEach { br ->
                                    val isSelected = selectedBitrate == br
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { selectedBitrate = br },
                                        label = { Text("${br}k") },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("converter_bitrate_$br"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = colors.secondary.copy(alpha = 0.26f),
                                            selectedLabelColor = colors.textPrimary,
                                            containerColor = colors.surfaceGlass.copy(alpha = 0.45f),
                                            labelColor = colors.textSecondary
                                        )
                                    )
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.primary.copy(alpha = 0.12f))
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${strings.bitrateLabel}: ${strings.losslessLabel}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = colors.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Output folder info
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surfaceGlass.copy(alpha = 0.45f))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = strings.outputFolderLabel,
                                tint = colors.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.outputFolderLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary)
                                )
                                Text(
                                    text = strings.outputFolderPath,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Optional toggle to delete original file
                        val canDeleteOriginal = if (isBatchView) {
                            state.batchItems.any { it.track?.isCueVirtual != true && it.track?.isRadioStream != true }
                        } else {
                            val track = state.track
                            track != null && !track.isCueVirtual && !track.isRadioStream
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(enabled = canDeleteOriginal) {
                                    deleteOriginal = !deleteOriginal
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = strings.deleteOriginalAfterConvert,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = if (canDeleteOriginal) colors.textPrimary else colors.textSecondary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            )
                            Switch(
                                checked = deleteOriginal && canDeleteOriginal,
                                onCheckedChange = { if (canDeleteOriginal) deleteOriginal = it },
                                enabled = canDeleteOriginal,
                                modifier = Modifier.testTag("converter_delete_original_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.secondary,
                                    checkedTrackColor = colors.secondary.copy(alpha = 0.3f)
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        val canStart = if (isBatchView) state.batchItems.isNotEmpty() else state.track != null
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(16.dp),
                                border = colors.glassBorder,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("converter_cancel_config_btn")
                            ) {
                                Text(strings.cancel, color = colors.textPrimary)
                            }
                            Button(
                                onClick = {
                                    onStartConversion(selectedFormat, selectedBitrate, deleteOriginal)
                                },
                                enabled = canStart,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("converter_start_btn")
                            ) {
                                Text(strings.startConvertBtn, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    state.isConverting -> {
                        val headerText = if (state.isBatchMode && state.totalBatchCount > 1) {
                            String.format(
                                strings.batchProgressFileFormat,
                                state.currentBatchIndex.coerceAtLeast(1),
                                state.totalBatchCount,
                                state.progressPercent
                            )
                        } else {
                            String.format(
                                strings.convertingFormatProgress,
                                state.selectedFormat.id,
                                state.progressPercent
                            )
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                fontSize = 18.sp
                            ),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = state.trackTitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = colors.primary,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 2,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        LinearProgressIndicator(
                            progress = { state.progressPercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = colors.primary,
                            trackColor = colors.surfaceGlass
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (state.selectedFormat.isLossless) {
                                    "${state.selectedFormat.displayLabel} • ${strings.losslessLabel}"
                                } else {
                                    "${state.selectedFormat.displayLabel} • ${state.selectedBitrateKbps} kbps"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary)
                            )
                            Text(
                                text = "${state.progressPercent}%",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primary
                                )
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = onCancel,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.secondary.copy(alpha = 0.22f),
                                contentColor = colors.secondary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("cancel_flac_conversion_btn")
                        ) {
                            Text(strings.cancel, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    state.errorMessage != null -> {
                        val isStorage = state.isStorageWarning
                        val iconColor = if (isStorage) Color(0xFFC28E42) else colors.secondary

                        Icon(
                            imageVector = if (isStorage) Icons.Default.Warning else Icons.Default.ErrorOutline,
                            contentDescription = if (isStorage) strings.storageFullWarning else strings.conversionFailedTitle,
                            tint = iconColor,
                            modifier = Modifier.size(48.dp)
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = if (isStorage) strings.storageFullWarning else strings.conversionFailedTitle,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                fontSize = 18.sp
                            ),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = colors.textSecondary
                            ),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dismiss_flac_error_btn")
                        ) {
                            Text(strings.okLabel, fontWeight = FontWeight.Bold)
                        }
                    }

                    state.completedFileName != null -> {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = strings.conversionCompleteTitle,
                            tint = colors.primary,
                            modifier = Modifier.size(48.dp)
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = strings.conversionCompleteTitle,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                fontSize = 18.sp
                            ),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        if (state.isBatchMode && state.totalBatchCount > 1) {
                            Text(
                                text = String.format(
                                    strings.batchCompleteSummaryFormat,
                                    state.completedBatchCount,
                                    state.totalBatchCount
                                ),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = colors.accentCyan,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }

                        Text(
                            text = "${strings.conversionComplete}${state.completedFileName}",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = colors.textSecondary
                            ),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "${strings.outputFolderLabel}: ${strings.outputFolderPath}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.primary
                            ),
                            textAlign = TextAlign.Center
                        )

                        if (state.originalDeleted) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.originalFileDeletedNote,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.secondary
                                ),
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dismiss_flac_success_btn")
                        ) {
                            Text(strings.okLabel, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

