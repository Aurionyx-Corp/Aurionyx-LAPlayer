package com.example.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.audio.EngineBackendType
import com.example.domain.model.Track
import com.example.domain.model.VisualizerMode
import com.example.presentation.components.CoverArtwork
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.components.LiquidSlider
import com.example.presentation.components.LiquidVisualizerView
import com.example.presentation.components.harmonyKeyboardField
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.theme.LocalLiquidMonoFontFamily

@Composable
fun DesktopLibraryPane(
    controller: DesktopController,
    strings: AppStrings,
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    val engineState by controller.audioEngine.state.collectAsState()
    val spectrum by controller.audioEngine.amplitudeSpectrum.collectAsState()
    val tracks = controller.filteredTracks()

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left List Pane
        LiquidGlassCard(
            modifier = Modifier
                .weight(1.25f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(24.dp),
            border = colors.glassBorder
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = controller.searchQuery,
                        onValueChange = { controller.searchQuery = it },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        placeholder = { Text(strings.searchPlaceholder) },
                        modifier = Modifier
                            .weight(1f)
                            .harmonyKeyboardField(
                                fieldKey = "desktop_library_search",
                                value = controller.searchQuery,
                                onValueChange = { controller.searchQuery = it },
                                actionLabel = strings.imeActionSearch
                            )
                            .testTag("desktop_search_input")
                    )

                    OutlinedButton(
                        onClick = controller::pickAndAddMusicFolder,
                        modifier = Modifier.height(52.dp).testTag("desktop_add_folder_btn")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.addMusicFolder)
                    }

                    IconButton(
                        onClick = controller::scanLibrary,
                        modifier = Modifier.size(48.dp).testTag("desktop_rescan_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = strings.rescanFolders, tint = colors.accentCyan)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${tracks.size} ${strings.tracks}",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary
                    )
                    if (controller.isScanning) {
                        Text(
                            text = strings.scanning,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentCyan
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                if (tracks.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Audiotrack,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(42.dp)
                            )
                            Text(
                                text = strings.noTracksFound,
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Button(
                                onClick = controller::pickAndAddMusicFolder,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.addMusicFolder, color = Color.White)
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(tracks, key = { it.id }) { track ->
                            val isActive = engineState.currentTrack?.id == track.id
                            DesktopTrackRow(
                                track = track,
                                isActive = isActive,
                                isPlaying = isActive && engineState.isPlaying,
                                onClick = { controller.playFromLibrary(track) }
                            )
                        }
                    }
                }
            }
        }

        // Right Detail / Now Playing Pane
        LiquidGlassCard(
            modifier = Modifier
                .weight(0.95f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(24.dp),
            border = colors.glowBorder
        ) {
            val activeTrack = engineState.currentTrack
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CoverArtwork(
                        track = activeTrack,
                        modifier = Modifier.size(210.dp),
                        shape = RoundedCornerShape(28.dp),
                        isPlaying = engineState.isPlaying
                    )
                    Text(
                        text = activeTrack?.title ?: strings.nowPlaying,
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeTrack?.artist ?: "LAPlayer Studio",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    val backendTag = when (engineState.backendType) {
                        EngineBackendType.DESKTOP_VLC_WASAPI -> "VLC + WASAPI • ${activeTrack?.format ?: "STUDIO"}"
                        EngineBackendType.DESKTOP_JAVASOUND_FALLBACK -> "Java Sound Safe Fallback • ${activeTrack?.format ?: "PCM"}"
                        EngineBackendType.ANDROID_MEDIA3 -> "Media3"
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primary.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = backendTag,
                            fontSize = 11.sp,
                            fontFamily = LocalLiquidMonoFontFamily.current,
                            color = colors.accentCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                LiquidVisualizerView(
                    amplitudes = spectrum,
                    isPlaying = engineState.isPlaying,
                    mode = VisualizerMode.LIQUID_WAVE,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val durationMs = engineState.durationMs.coerceAtLeast(1L)
                    val posMs = engineState.positionMs.coerceIn(0L, durationMs)
                    LiquidSlider(
                        value = posMs.toFloat(),
                        onValueChange = { controller.seekTo(it.toLong()) },
                        valueRange = 0f..durationMs.toFloat(),
                        activeBrush = Brush.horizontalGradient(listOf(colors.accentCyan, colors.primary)),
                        modifier = Modifier.fillMaxWidth().testTag("desktop_seek_slider")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDesktopDuration(posMs),
                            fontFamily = LocalLiquidMonoFontFamily.current,
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                        Text(
                            text = formatDesktopDuration(engineState.durationMs),
                            fontFamily = LocalLiquidMonoFontFamily.current,
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = controller::skipPrevious,
                            modifier = Modifier.size(48.dp).testTag("desktop_prev_btn")
                        ) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = strings.previousLabel, tint = colors.textPrimary)
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(colors.primaryGradient)
                                .clickable { controller.togglePlayPause() }
                                .testTag("desktop_play_pause_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (engineState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (engineState.isPlaying) strings.pauseLabel else strings.playLabel,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        IconButton(
                            onClick = controller::skipNext,
                            modifier = Modifier.size(48.dp).testTag("desktop_next_btn")
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = strings.nextLabel, tint = colors.textPrimary)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Gapless",
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                        Switch(
                            checked = controller.settings.gaplessEnabled,
                            onCheckedChange = controller::setGaplessEnabled
                        )
                        Spacer(Modifier.width(12.dp))
                        LiquidSlider(
                            value = controller.settings.volume,
                            onValueChange = controller::setVolume,
                            valueRange = 0f..1f,
                            activeBrush = Brush.horizontalGradient(listOf(colors.primary, colors.accentCyan)),
                            modifier = Modifier.weight(1f).testTag("desktop_volume_slider")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(strings.speed, color = colors.textPrimary, fontSize = 12.sp)
                                Text(
                                    text = "${"%.2f".format(java.util.Locale.US, controller.settings.speed)}x",
                                    color = colors.accentCyan,
                                    fontSize = 12.sp
                                )
                            }
                            LiquidSlider(
                                value = controller.settings.speed,
                                onValueChange = controller::setSpeed,
                                valueRange = 0.25f..3.0f,
                                activeBrush = Brush.horizontalGradient(listOf(colors.primary, colors.accentCyan)),
                                modifier = Modifier.fillMaxWidth().testTag("desktop_speed_slider")
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(strings.pitch, color = colors.textPrimary, fontSize = 12.sp)
                                Text(
                                    text = "${controller.settings.pitchSemitones.toInt()} ${strings.semitones}",
                                    color = colors.accentCyan,
                                    fontSize = 12.sp
                                )
                            }
                            LiquidSlider(
                                value = controller.settings.pitchSemitones,
                                onValueChange = controller::setPitch,
                                valueRange = -12f..12f,
                                activeBrush = Brush.horizontalGradient(listOf(colors.primary, colors.accentCyan)),
                                modifier = Modifier.fillMaxWidth().testTag("desktop_pitch_slider")
                            )
                        }
                    }

                    engineState.errorMessage?.takeIf { it.isNotBlank() }?.let { err ->
                        Text(
                            text = err,
                            color = colors.accentPink,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopTrackRow(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalLiquidColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (isActive) colors.primary.copy(alpha = 0.16f) else colors.surfaceCard)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("desktop_track_${track.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CoverArtwork(
            track = track,
            modifier = Modifier.size(44.dp),
            shape = RoundedCornerShape(10.dp),
            elevation = 0.dp,
            showGlassGloss = false,
            isPlaying = isPlaying
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isActive) colors.accentCyan else colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${track.artist} • ${track.album}",
                color = colors.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = track.format,
            fontFamily = LocalLiquidMonoFontFamily.current,
            fontSize = 11.sp,
            color = colors.primary,
            fontWeight = FontWeight.Bold
        )
    }
}

private fun formatDesktopDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
