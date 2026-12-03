package com.example.presentation.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.model.AppLanguage
import com.example.domain.model.Playlist
import com.example.domain.model.Track
import com.example.presentation.components.HarmonyInAppKeyboardOverlay
import com.example.presentation.components.HarmonyKeyboardController
import com.example.presentation.components.HarmonyKeyboardHost
import com.example.presentation.components.HarmonyKeyboardTextFieldScope
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.components.defaultKeyboardLayoutFor
import com.example.presentation.components.harmonyElasticPress
import com.example.presentation.components.harmonyKeyboardField
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalLiquidColors

@Composable
fun TagEditorDialog(
    track: Track,
    strings: AppStrings,
    appLanguage: AppLanguage = AppLanguage.ENGLISH,
    onDismiss: () -> Unit,
    onSave: (title: String, artist: String, album: String, genre: String, year: String, trackNo: Int) -> Unit,
    onSelectCustomArtwork: (Uri) -> Unit
) {
    val colors = LocalLiquidColors.current
    var title by remember { mutableStateOf(track.title) }
    var artist by remember { mutableStateOf(track.artist) }
    var album by remember { mutableStateOf(track.album) }
    var genre by remember { mutableStateOf(track.genre) }
    var year by remember { mutableStateOf(track.year) }
    var trackNoStr by remember { mutableStateOf(track.trackNumber.toString()) }
    var currentArtUri by remember { mutableStateOf(track.albumArtUri) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            currentArtUri = uri.toString()
            onSelectCustomArtwork(uri)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val keyboardController = remember {
            HarmonyKeyboardController(defaultKeyboardLayoutFor(appLanguage))
        }
        HarmonyKeyboardHost(
            appLanguage = appLanguage,
            controller = keyboardController
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f))
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = if (keyboardController.isVisible) Arrangement.Bottom else Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = keyboardController.isVisible)
                            .fillMaxWidth()
                            .padding(
                                horizontal = 16.dp,
                                vertical = if (keyboardController.isVisible) 0.dp else 16.dp
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 540.dp),
                            shape = RoundedCornerShape(28.dp),
                            border = colors.glassBorder,
                            backgroundColor = if (colors.isDark) Color(0xF20F172A) else Color(0xF8FFFFFF)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        horizontal = if (keyboardController.isVisible) 16.dp else 24.dp,
                                        vertical = if (keyboardController.isVisible) 8.dp else 24.dp
                                    )
                            ) {
                                if (!keyboardController.isVisible) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = strings.tagEditor,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = colors.textPrimary,
                                                fontSize = 18.sp
                                            )
                                        )
                                        IconButton(
                                            onClick = onDismiss,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .harmonyElasticPress(pressedScale = 0.95f)
                                        ) {
                                            Icon(
                                                Icons.Default.Close,
                                                contentDescription = strings.closeLabel,
                                                tint = colors.textSecondary
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))

                                    // Custom artwork preview & picker button
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(colors.surfaceGlass)
                                            .border(colors.glassBorder, RoundedCornerShape(16.dp))
                                            .harmonyElasticPress(pressedScale = 0.95f)
                                            .clickable { imagePickerLauncher.launch("image/*") }
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(colors.primary.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (!currentArtUri.isNullOrEmpty()) {
                                                AsyncImage(
                                                    model = currentArtUri,
                                                    contentDescription = strings.coverLabel,
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop
                                                )
                                            } else {
                                                Icon(Icons.Default.Image, contentDescription = null, tint = colors.primary)
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(16.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = strings.trackCover,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.textPrimary
                                                )
                                            )
                                            Text(
                                                text = strings.tapToPickFromGallery,
                                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary, fontSize = 12.sp)
                                            )
                                        }
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = strings.pickImageLabel, tint = colors.primary)
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))
                                }

                                HarmonyKeyboardTextFieldScope {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = title,
                                            onValueChange = { title = it },
                                            label = { Text(strings.title) },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .harmonyKeyboardField("tag_title", title, { title = it }, strings.save)
                                                .testTag("tag_title_input"),
                                            shape = RoundedCornerShape(16.dp)
                                        )

                                        OutlinedTextField(
                                            value = artist,
                                            onValueChange = { artist = it },
                                            label = { Text(strings.artist) },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .harmonyKeyboardField("tag_artist", artist, { artist = it }, strings.save)
                                                .testTag("tag_artist_input"),
                                            shape = RoundedCornerShape(16.dp)
                                        )

                                        OutlinedTextField(
                                            value = album,
                                            onValueChange = { album = it },
                                            label = { Text(strings.album) },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .harmonyKeyboardField("tag_album", album, { album = it }, strings.save)
                                                .testTag("tag_album_input"),
                                            shape = RoundedCornerShape(16.dp)
                                        )

                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = genre,
                                                onValueChange = { genre = it },
                                                label = { Text(strings.genre) },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .harmonyKeyboardField("tag_genre", genre, { genre = it }, strings.save)
                                                    .testTag("tag_genre_input"),
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            OutlinedTextField(
                                                value = year,
                                                onValueChange = { year = it },
                                                label = { Text(strings.year) },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(0.7f)
                                                    .harmonyKeyboardField("tag_year", year, { year = it }, strings.save, numericOnly = true)
                                                    .testTag("tag_year_input"),
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            OutlinedTextField(
                                                value = trackNoStr,
                                                onValueChange = { trackNoStr = it },
                                                label = { Text(strings.trackNo) },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(0.6f)
                                                    .harmonyKeyboardField("tag_track_no", trackNoStr, { trackNoStr = it }, strings.save, numericOnly = true)
                                                    .testTag("tag_number_input"),
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .harmonyElasticPress(pressedScale = 0.95f)
                                    ) {
                                        Text(strings.cancel, color = colors.textSecondary)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            val no = trackNoStr.toIntOrNull() ?: 1
                                            onSave(title, artist, album, genre, year, no)
                                            onDismiss()
                                        },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .harmonyElasticPress(pressedScale = 0.95f)
                                            .testTag("tag_save_btn"),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        )
                                    ) {
                                        Text(strings.save, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    HarmonyInAppKeyboardOverlay(
                        controller = keyboardController,
                        strings = strings
                    )
                }
            }
        }
    }
}

@Composable
fun DeleteTrackConfirmDialog(
    track: Track,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val colors = LocalLiquidColors.current

    Dialog(onDismissRequest = onDismiss) {
        val dangerColor = MaterialTheme.colorScheme.error
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, dangerColor.copy(alpha = 0.45f)),
            backgroundColor = if (colors.isDark) Color(0xF01C1418) else Color(0xFFFFF5F5)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DeleteForever,
                        contentDescription = null,
                        tint = dangerColor,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = strings.deleteTrackConfirm,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            fontSize = 18.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "«${track.title}» (${track.artist})\n${strings.deleteTrackPermanent}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.textSecondary,
                        lineHeight = 20.sp
                    )
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.cancel, color = colors.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirmDelete()
                            onDismiss()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("confirm_delete_btn"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = dangerColor,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text(strings.delete, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun AddToPlaylistDialog(
    track: Track,
    playlists: List<Playlist>,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onAddToPlaylist: (playlistId: Long) -> Unit,
    onCreateNewPlaylist: () -> Unit
) {
    val colors = LocalLiquidColors.current

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            border = colors.glassBorder,
            backgroundColor = if (colors.isDark) Color(0xF00F172A) else Color(0xF8FFFFFF)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.addToPlaylist,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            fontSize = 18.sp
                        )
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "${strings.selectPlaylistFor} «${track.title}»:",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                )

                Spacer(modifier = Modifier.height(16.dp))

                val regularPlaylists = remember(playlists) { playlists.filter { !it.isSmart } }
                if (regularPlaylists.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.noStandardPlaylists,
                            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                    ) {
                        items(regularPlaylists, key = { it.id }) { playlist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        onAddToPlaylist(playlist.id)
                                        onDismiss()
                                    }
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.QueueMusic, contentDescription = null, tint = colors.primary)
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    Text(
                                        text = "${playlist.trackCount} ${strings.tracks.lowercase()}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = colors.textSecondary,
                                            fontSize = 12.sp
                                        )
                                    )
                                }
                                Icon(Icons.Default.Add, contentDescription = null, tint = colors.textSecondary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        onDismiss()
                        onCreateNewPlaylist()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.createPlaylist, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun BulkAddToPlaylistDialog(
    playlists: List<Playlist>,
    totalTracksCount: Int,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onAddToPlaylist: (playlistId: Long) -> Unit,
    onCreateNewPlaylist: () -> Unit
) {
    val colors = LocalLiquidColors.current

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            border = colors.glassBorder,
            backgroundColor = if (colors.isDark) Color(0xF00F172A) else Color(0xF8FFFFFF)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.bulkAddToPlaylist,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            fontSize = 18.sp
                        )
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "${strings.selectionMode}: ${strings.bulkSelectedCount.format(totalTracksCount)}",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.primary, fontWeight = FontWeight.SemiBold)
                )

                Spacer(modifier = Modifier.height(16.dp))

                val regularPlaylists = remember(playlists) { playlists.filter { !it.isSmart } }
                if (regularPlaylists.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.noStandardPlaylists,
                            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                    ) {
                        items(regularPlaylists, key = { it.id }) { playlist ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        onAddToPlaylist(playlist.id)
                                        onDismiss()
                                    }
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.QueueMusic, contentDescription = null, tint = colors.primary)
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    Text(
                                        text = "${playlist.trackCount} ${strings.tracks.lowercase()}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = colors.textSecondary,
                                            fontSize = 12.sp
                                        )
                                    )
                                }
                                Icon(Icons.Default.Add, contentDescription = null, tint = colors.textSecondary)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        onDismiss()
                        onCreateNewPlaylist()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.createPlaylist, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun SelectTracksForPlaylistDialog(
    allTracks: List<Track>,
    existingTrackIds: Set<String>,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirmAddTracks: (List<String>) -> Unit
) {
    val colors = LocalLiquidColors.current
    var searchQuery by remember { mutableStateOf("") }
    val selectedIds = remember { mutableStateMapOf<String, Boolean>() }

    val availableTracks = remember(allTracks, existingTrackIds, searchQuery) {
        val base = allTracks.filter { it.id !in existingTrackIds }
        if (searchQuery.isBlank()) base else {
            base.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true) ||
                it.album.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            border = colors.glassBorder,
            backgroundColor = if (colors.isDark) Color(0xF00F172A) else Color(0xF8FFFFFF)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = strings.addTracksToPlaylist,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            fontSize = 17.sp
                        )
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(strings.searchTracksPlaceholder, fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = colors.textSecondary) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (availableTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(184.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (allTracks.isEmpty()) strings.libraryEmpty else strings.allTracksAlreadyInPlaylist,
                            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(availableTracks, key = { it.id }) { track ->
                            val isChecked = selectedIds[track.id] == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isChecked) colors.primary.copy(alpha = 0.14f) else Color.Transparent)
                                    .clickable {
                                        selectedIds[track.id] = !isChecked
                                    }
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { selectedIds[track.id] = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = colors.primary,
                                        checkmarkColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        ),
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${track.artist} • ${track.folderName}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = colors.textSecondary,
                                            fontSize = 11.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                val selectedCount = selectedIds.count { it.value }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.selectedCount} $selectedCount",
                        fontSize = 13.sp,
                        color = colors.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Row {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.cancel, color = colors.textSecondary)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                val toAdd = selectedIds.filter { it.value }.keys.toList()
                                onConfirmAddTracks(toAdd)
                                onDismiss()
                            },
                            enabled = selectedCount > 0,
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(strings.addTracks, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RenamePlaylistDialog(
    currentName: String,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    val colors = LocalLiquidColors.current
    var name by remember { mutableStateOf(currentName) }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            border = colors.glassBorder,
            backgroundColor = if (colors.isDark) Color(0xF00F172A) else Color(0xF8FFFFFF)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = strings.renamePlaylist,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        fontSize = 18.sp
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.playlistName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.cancel, color = colors.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                onRename(name.trim())
                                onDismiss()
                            }
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(strings.save, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DeletePlaylistConfirmDialog(
    playlistName: String,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val colors = LocalLiquidColors.current

    Dialog(onDismissRequest = onDismiss) {
        val dangerColor = MaterialTheme.colorScheme.error
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, dangerColor.copy(alpha = 0.45f)),
            backgroundColor = if (colors.isDark) Color(0xF01C1418) else Color(0xFFFFF5F5)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = null,
                        tint = dangerColor,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = strings.deletePlaylistConfirm,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            fontSize = 18.sp
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "«$playlistName»\n${strings.delete}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.textSecondary
                    )
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.cancel, color = colors.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onConfirmDelete()
                            onDismiss()
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = dangerColor,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text(strings.delete, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun SavePresetDialog(
    currentGains: List<Float>,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSavePreset: (String) -> Unit
) {
    val colors = LocalLiquidColors.current
    var presetName by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            border = colors.glassBorder,
            backgroundColor = if (colors.isDark) Color(0xF00F172A) else Color(0xF8FFFFFF)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = strings.savePresetTitle,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        fontSize = 18.sp
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text(strings.presetNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.cancel, color = colors.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (presetName.isNotBlank()) {
                                onSavePreset(presetName.trim())
                                onDismiss()
                            }
                        },
                        enabled = presetName.isNotBlank(),
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(strings.save, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun SleepTimerDialog(
    currentMinutesLeft: Int?,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onStartTimer: (minutes: Int, fadeOut: Boolean, stopAfterTrack: Boolean) -> Unit,
    onCancelTimer: () -> Unit
) {
    val colors = LocalLiquidColors.current
    var selectedMinutes by remember { mutableStateOf(30) }
    var fadeOut by remember { mutableStateOf(true) }
    var stopAfterTrack by remember { mutableStateOf(false) }

    val presetTimes = listOf(5, 15, 30, 45, 60, 90)

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            border = colors.glassBorder,
            backgroundColor = if (colors.isDark) Color(0xF00F172A) else Color(0xF8FFFFFF)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Bedtime, contentDescription = null, tint = colors.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.sleepTimer,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                fontSize = 18.sp
                            )
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary)
                    }
                }

                if (currentMinutesLeft != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.primary.copy(alpha = 0.14f))
                            .padding(16.dp)
                    ) {
                        Text(
                            text = if (currentMinutesLeft == -1) strings.stopAfterTrack else "${strings.timerRunning} ${currentMinutesLeft / 60}${strings.minutesShort} ${currentMinutesLeft % 60}${strings.secondsShort}",
                            color = colors.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = strings.selectDuration,
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                )
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presetTimes.take(3).forEach { min ->
                        FilterChip(
                            selected = selectedMinutes == min && !stopAfterTrack,
                            onClick = {
                                selectedMinutes = min
                                stopAfterTrack = false
                            },
                            label = { Text("${min}${strings.minutesShort}") },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presetTimes.drop(3).forEach { min ->
                        FilterChip(
                            selected = selectedMinutes == min && !stopAfterTrack,
                            onClick = {
                                selectedMinutes = min
                                stopAfterTrack = false
                            },
                            label = { Text("${min}${strings.minutesShort}") },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { fadeOut = !fadeOut }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.fadeOutSound, color = colors.textPrimary, fontSize = 14.sp)
                    Switch(checked = fadeOut, onCheckedChange = { fadeOut = it })
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { stopAfterTrack = !stopAfterTrack }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(strings.stopAfterTrack, color = colors.textPrimary, fontSize = 14.sp)
                    Switch(checked = stopAfterTrack, onCheckedChange = { stopAfterTrack = it })
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (currentMinutesLeft != null) {
                        OutlinedButton(
                            onClick = {
                                onCancelTimer()
                                onDismiss()
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(strings.cancel, color = MaterialTheme.colorScheme.error)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Button(
                        onClick = {
                            onStartTimer(selectedMinutes, fadeOut, stopAfterTrack)
                            onDismiss()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sleep_timer_start_btn"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(strings.create, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    strings: AppStrings,
    availableGenres: List<String> = emptyList(),
    initialIsSmart: Boolean = false,
    onDismiss: () -> Unit,
    onCreate: (name: String, desc: String) -> Unit,
    onCreateSmart: (name: String, desc: String, smartType: String, criteria: String?, limit: Int) -> Unit = { _, _, _, _, _ -> }
) {
    val colors = LocalLiquidColors.current
    var isSmart by remember { mutableStateOf(initialIsSmart) }
    var smartType by remember { mutableStateOf("genre") } // "genre", "play_count", "date_added"
    var selectedGenre by remember { mutableStateOf(availableGenres.firstOrNull() ?: "Rock") }
    var minPlayCount by remember { mutableStateOf(5) }
    var timeframeDays by remember { mutableStateOf(30) }
    var trackLimit by remember { mutableStateOf(50) }
    var name by remember { mutableStateOf(if (initialIsSmart) strings.smartDefaultPrefix.format(selectedGenre) else "") }
    var desc by remember { mutableStateOf("") }
    var userModifiedName by remember { mutableStateOf(false) }

    fun updateSuggestedName(type: String, genreVal: String, playsVal: Int, daysVal: Int) {
        if (!userModifiedName) {
            name = when (type) {
                "genre" -> strings.smartHitsSuffix.format(genreVal)
                "play_count" -> strings.smartTopPlayedFormat.format(playsVal)
                "date_added" -> strings.smartRecentDaysFormat.format(daysVal)
                else -> strings.smartPlaylists
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(28.dp),
            border = if (isSmart) BorderStroke(1.dp, colors.primary.copy(alpha = 0.5f)) else colors.glassBorder,
            backgroundColor = if (colors.isDark) Color(0xF00F172A) else Color(0xF8FFFFFF)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isSmart) strings.createSmartPlaylist else strings.createPlaylist,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary,
                            fontSize = 18.sp
                        )
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Playlist mode selector (Standard vs Smart)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceGlass)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (!isSmart) colors.primary else Color.Transparent)
                            .clickable {
                                isSmart = false
                                if (!userModifiedName) name = ""
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.playlists,
                            color = if (!isSmart) MaterialTheme.colorScheme.onPrimary else colors.textSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSmart) colors.primary else Color.Transparent)
                            .clickable {
                                isSmart = true
                                updateSuggestedName(smartType, selectedGenre, minPlayCount, timeframeDays)
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = if (isSmart) MaterialTheme.colorScheme.onPrimary else colors.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.roomSmartBadge,
                                color = if (isSmart) MaterialTheme.colorScheme.onPrimary else colors.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                if (isSmart) {
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = strings.smartRule,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Smart rule tabs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            Triple("genre", strings.smartByGenre, Icons.Default.MusicNote),
                            Triple("play_count", strings.smartByPlayCount, Icons.Default.TrendingUp),
                            Triple("date_added", strings.smartByDateAdded, Icons.Default.Schedule)
                        ).forEach { (typeKey, typeLabel, icon) ->
                            val isSelected = smartType == typeKey
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) colors.secondary.copy(alpha = 0.24f) else colors.surfaceGlass)
                                    .border(
                                        1.dp,
                                        if (isSelected) colors.secondary else Color.Transparent,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .clickable {
                                        smartType = typeKey
                                        updateSuggestedName(typeKey, selectedGenre, minPlayCount, timeframeDays)
                                    }
                                    .padding(vertical = 8.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        icon,
                                        contentDescription = null,
                                        tint = if (isSelected) colors.secondary else colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = typeLabel,
                                        color = if (isSelected) colors.textPrimary else colors.textSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    when (smartType) {
                        "genre" -> {
                            Text(
                                text = strings.selectGenre,
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary, fontSize = 11.sp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            val genresToShow = remember(availableGenres) {
                                (availableGenres + listOf("Rock", "Pop", "Electronic", "Classical", "Jazz", "Hip-Hop", "Metal")).distinct()
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(genresToShow) { genre ->
                                    val isSelected = selectedGenre.equals(genre, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isSelected) colors.primary else colors.surfaceGlass)
                                            .clickable {
                                                selectedGenre = genre
                                                updateSuggestedName("genre", genre, minPlayCount, timeframeDays)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = genre,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = selectedGenre,
                                onValueChange = {
                                    selectedGenre = it
                                    updateSuggestedName("genre", it, minPlayCount, timeframeDays)
                                },
                                label = { Text(strings.customGenrePrompt) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp)
                            )
                        }

                        "play_count" -> {
                            Text(
                                text = strings.minPlays,
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary, fontSize = 11.sp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf(1, 3, 5, 10, 25).forEach { count ->
                                    val isSelected = minPlayCount == count
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isSelected) colors.primary else colors.surfaceGlass)
                                            .clickable {
                                                minPlayCount = count
                                                updateSuggestedName("play_count", selectedGenre, count, timeframeDays)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$count+",
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }

                        "date_added" -> {
                            Text(
                                text = strings.timeframeDays,
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary, fontSize = 11.sp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                listOf(7, 14, 30, 90, 180).forEach { days ->
                                    val isSelected = timeframeDays == days
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isSelected) colors.primary else colors.surfaceGlass)
                                            .clickable {
                                                timeframeDays = days
                                                updateSuggestedName("date_added", selectedGenre, minPlayCount, days)
                                            }
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${days}${strings.daysShort}",
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else colors.textPrimary,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = strings.maxTracksLimit,
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary, fontSize = 11.sp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(25, 50, 100, 200).forEach { limit ->
                            val isSelected = trackLimit == limit
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) colors.secondary.copy(alpha = 0.36f) else colors.surfaceGlass)
                                    .clickable { trackLimit = limit }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$limit",
                                    color = if (isSelected) colors.textPrimary else colors.textSecondary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        userModifiedName = true
                    },
                    label = { Text(strings.playlistName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text(strings.playlistDesc) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.cancel, color = colors.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (name.isNotBlank()) {
                                if (isSmart) {
                                    val criteriaVal = when (smartType) {
                                        "genre" -> selectedGenre.trim()
                                        "play_count" -> minPlayCount.toString()
                                        "date_added" -> timeframeDays.toString()
                                        else -> null
                                    }
                                    onCreateSmart(
                                        name.trim(),
                                        desc.trim().ifBlank {
                                            when (smartType) {
                                                "genre" -> strings.autoGenreFormat.format(selectedGenre)
                                                "play_count" -> strings.autoPlayCountFormat.format(minPlayCount)
                                                "date_added" -> strings.autoAddedDaysFormat.format(timeframeDays)
                                                else -> strings.smartPlaylists
                                            }
                                        },
                                        smartType,
                                        criteriaVal,
                                        trackLimit
                                    )
                                } else {
                                    onCreate(name.trim(), desc.trim())
                                }
                                onDismiss()
                            }
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSmart) colors.secondary else colors.primary,
                            contentColor = if (isSmart) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        if (isSmart) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(strings.create, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun TrackWhisperSrtDialog(
    state: com.example.presentation.viewmodel.TrackWhisperSrtUiState,
    strings: AppStrings,
    typewriterEnabled: Boolean = true,
    onDismiss: () -> Unit
) {
    val colors = LocalLiquidColors.current
    Dialog(onDismissRequest = { if (!state.isGenerating) onDismiss() }) {
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .testTag("track_whisper_srt_dialog"),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.28f)),
            backgroundColor = if (colors.isDark) Color(0xF20F172A) else Color(0xF8FFFFFF)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.generateWhisperSrtTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary,
                                fontSize = 16.sp
                            )
                        )
                        if (state.trackTitle.isNotBlank()) {
                            Text(
                                text = state.trackTitle,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = colors.textSecondary,
                                    fontSize = 12.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (!state.isGenerating) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(pressedScale = 0.95f)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary)
                        }
                    }
                }

                when {
                    state.isGenerating -> {
                        LinearProgressIndicator(
                            progress = { state.progress.coerceIn(0f, 1f) },
                            color = colors.accentCyan,
                            trackColor = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Text(
                            text = "${state.stageMessage.ifBlank { strings.transcribingWhisperStage }} ${(state.progress * 100).toInt()}%",
                            color = colors.accentCyan,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    !state.errorMessage.isNullOrBlank() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.accentPink.copy(alpha = 0.14f))
                                .border(1.dp, colors.accentPink.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                .padding(16.dp)
                        ) {
                            Text(
                                text = state.errorMessage,
                                color = colors.textPrimary,
                                fontSize = 13.sp
                            )
                        }
                    }
                    else -> {
                        if (!state.savedFileName.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.primary.copy(alpha = 0.14f))
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                                    .padding(16.dp)
                            ) {
                                Text(
                                    text = String.format(strings.whisperSrtSavedToastFormat, state.savedFileName),
                                    color = colors.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        if (state.cues.isNotEmpty()) {
                            val previewJoined = state.cues.take(8).joinToString(" ") { it.originalText }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 180.dp)
                                    .verticalScroll(rememberScrollState())
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.surfaceGlass)
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(16.dp))
                                    .padding(16.dp)
                            ) {
                                com.example.presentation.components.HarmonyTypewriterText(
                                    text = previewJoined,
                                    enabled = typewriterEnabled,
                                    color = colors.textPrimary,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp)
                                )
                            }
                        }
                    }
                }

                if (!state.isGenerating) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .harmonyElasticPress(pressedScale = 0.95f)
                        ) {
                            Text(strings.okLabel, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

