package com.example.presentation.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.model.Track
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors

data class RadioPreset(
    val id: String,
    val name: String,
    val genre: String,
    val streamUrl: String,
    val bitrate: String = "192 kbps"
)

@Composable
@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
fun RadioStationsDialog(
    strings: AppStrings,
    currentTrack: Track?,
    isPlaying: Boolean,
    onSelectStation: (Track) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalLiquidColors.current
    var showCustomDialog by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customUrl by remember { mutableStateOf("") }

    val builtInStations = remember(strings) {
        com.example.util.RadioStreamMediaHelper.buildDefaultStations(strings).map { st ->
            RadioPreset(
                id = "radio_${st.id}",
                name = st.name,
                genre = st.genre,
                streamUrl = st.streamUrl,
                bitrate = st.bitrate
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.78f)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.surface.copy(alpha = 0.94f))
                .border(colors.glassBorder, RoundedCornerShape(24.dp))
                .shadow(24.dp, RoundedCornerShape(24.dp))
                .padding(24.dp)
                .testTag("radio_stations_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(colors.primary.copy(alpha = 0.16f))
                                .border(colors.glassBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Radio,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(
                                text = strings.radio,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    fontSize = 18.sp
                                )
                            )
                            Text(
                                text = strings.liveRadio,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                )
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(
                            onClick = { showCustomDialog = true },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceGlass)
                                .border(colors.glassBorder, CircleShape)
                                .testTag("radio_add_custom_btn")
                        ) {
                            Icon(
                                Icons.Default.Add,
                                contentDescription = strings.addCustomRadio,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceGlass)
                                .border(colors.glassBorder, CircleShape)
                                .testTag("radio_close_btn")
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = strings.closeLabel,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Custom Radio Input Sheet
                AnimatedVisibility(visible = showCustomDialog) {
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        shape = RoundedCornerShape(24.dp),
                        backgroundColor = colors.surfaceGlass.copy(alpha = 0.55f),
                        border = colors.glassBorder
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = strings.addCustomRadio,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = customName,
                                onValueChange = { customName = it },
                                placeholder = { Text(strings.customStationPlaceholder, color = colors.textSecondary) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = customUrl,
                                onValueChange = { customUrl = it },
                                placeholder = { Text(strings.customStreamUrlPlaceholder, color = colors.textSecondary) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { showCustomDialog = false },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(strings.cancel, color = colors.textSecondary)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = {
                                        if (customUrl.isNotBlank()) {
                                            val name = customName.ifBlank { strings.customRadioDefaultName }
                                            val radioTrack = Track(
                                                id = "custom_radio_${System.currentTimeMillis()}",
                                                title = name,
                                                artist = strings.liveStreamSubtitle,
                                                album = strings.onlineRadioAlbum,
                                                durationMs = 0L,
                                                uri = customUrl.trim(),
                                                isRadioStream = true
                                            )
                                            onSelectStation(radioTrack)
                                            showCustomDialog = false
                                            onDismiss()
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                ) {
                                    Text(strings.playStreamBtn)
                                }
                            }
                        }
                    }
                }

                // Station List
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(builtInStations, key = { it.id }) { station ->
                        val isCurrentStream = currentTrack?.isRadioStream == true &&
                                (currentTrack.id == station.id || currentTrack.title == station.name)

                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    val radioTrack = Track(
                                        id = station.id,
                                        title = station.name,
                                        artist = station.genre,
                                        album = strings.onlineRadioAlbum,
                                        durationMs = 0L,
                                        uri = station.streamUrl,
                                        isRadioStream = true
                                    )
                                    onSelectStation(radioTrack)
                                    onDismiss()
                                }
                                .testTag("radio_station_${station.id}"),
                            shape = RoundedCornerShape(16.dp),
                            backgroundColor = if (isCurrentStream) colors.primary.copy(alpha = 0.18f) else colors.surfaceGlass,
                            border = if (isCurrentStream) colors.glowBorder else colors.glassBorder
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 64.dp)
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isCurrentStream) colors.primary else colors.surfaceGlass
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isCurrentStream && isPlaying) Icons.Default.GraphicEq else Icons.Default.Radio,
                                            contentDescription = null,
                                            tint = if (isCurrentStream) MaterialTheme.colorScheme.onPrimary else colors.primary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column {
                                        Text(
                                            text = station.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = if (isCurrentStream) colors.primary else colors.textPrimary,
                                                fontSize = 14.5.sp
                                            ),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = station.genre,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = colors.textSecondary,
                                                fontSize = 12.sp
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.surface.copy(alpha = 0.5f))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = station.bitrate,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colors.primary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 10.sp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
