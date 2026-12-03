package com.example.presentation.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.example.domain.model.AppLanguage
import com.example.domain.model.UserProfile
import com.example.domain.model.Video
import com.example.domain.model.VideoPlaylist
import com.example.presentation.components.CassettePlayerView
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.components.MiniVideoCassette
import com.example.presentation.components.MorphingPlayPauseIcon
import com.example.presentation.components.UnifiedMediaTopBar
import com.example.presentation.components.harmonyElasticPress
import com.example.presentation.components.harmonyOverscrollStretch
import kotlin.math.abs
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalCulturalStyle
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.viewmodel.VideoAspectRatio
import com.example.presentation.viewmodel.VideoPlayerUiState
import com.example.presentation.viewmodel.VideoPlayerViewModel
import com.example.presentation.viewmodel.VideoSortMode
import java.text.SimpleDateFormat
import java.util.*

@OptIn(UnstableApi::class)
@Composable
fun VideoScreen(
    viewModel: VideoPlayerViewModel,
    strings: AppStrings,
    userProfile: UserProfile = UserProfile(),
    advancedModeEnabled: Boolean = true,
    onOpenProfile: () -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    onConvertVideoToAudio: (Video) -> Unit = {},
    onOpenBatchConverter: (List<Video>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allVideos by viewModel.allVideos.collectAsStateWithLifecycle()
    val playlists by viewModel.videoPlaylists.collectAsStateWithLifecycle()
    val playlistVideos by viewModel.playlistVideos.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // SAF folder picker launcher
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            viewModel.scanFolder(uri)
        }
    }

    var selectedSection by remember { mutableStateOf(0) } // 0: All, 1: Folders, 2: Favorites, 3: Playlists
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistToAddTo by remember { mutableStateOf<Video?>(null) }

    var debouncedQuery by remember { mutableStateOf(uiState.searchQuery) }
    LaunchedEffect(uiState.searchQuery) {
        if (uiState.searchQuery.isEmpty()) {
            debouncedQuery = ""
        } else {
            delay(120L)
            debouncedQuery = uiState.searchQuery
        }
    }

    // Offload Filter & Sort videos onto Dispatchers.Default
    val filteredVideos by produceState(
        initialValue = emptyList(),
        key1 = allVideos,
        key2 = debouncedQuery,
        key3 = Triple(uiState.sortMode, selectedSection, uiState.selectedFolder)
    ) {
        value = withContext(Dispatchers.Default) {
            var list = allVideos

            if (debouncedQuery.isNotBlank()) {
                list = list.filter { it.title.contains(debouncedQuery, ignoreCase = true) }
            }

            if (selectedSection == 2) {
                list = list.filter { it.isFavorite }
            } else if (selectedSection == 1 && uiState.selectedFolder != null) {
                list = list.filter { it.folderName == uiState.selectedFolder }
            }

            when (uiState.sortMode) {
                VideoSortMode.TITLE_ASC -> list.sortedBy { it.title.lowercase() }
                VideoSortMode.DURATION_DESC -> list.sortedByDescending { it.duration }
                VideoSortMode.DATE_DESC -> list.sortedByDescending { it.dateAdded }
                VideoSortMode.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
            }
        }
    }

    val folders by produceState(
        initialValue = emptyMap<String, List<Video>>(),
        key1 = allVideos
    ) {
        value = withContext(Dispatchers.Default) {
            allVideos.groupBy { it.folderName }
        }
    }

    val liquidColors = LocalLiquidColors.current

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            UnifiedMediaTopBar(
                strings = strings,
                sectionLabel = strings.videoTab,
                searchQuery = uiState.searchQuery,
                onSearchQueryChange = { viewModel.setSearchQuery(it) },
                searchPlaceholder = strings.searchVideosPlaceholder,
                userProfile = userProfile,
                onOpenDrawer = onOpenDrawer,
                onOpenProfile = onOpenProfile,
                onScanFolder = { folderPicker.launch(null) },
                onScanMedia = { viewModel.scanVideos() },
                isScanning = false,
                drawerTestTag = "video_drawer_open_btn",
                searchTestTag = "video_search_input",
                scanFolderTestTag = "video_scan_folder_btn",
                scanMediaTestTag = "video_scan_media_btn"
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                // Section Chips (All, Folders, Favorites, Playlists + Batch Converter in Advanced Mode)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(strings.allVideosTab, strings.folders, strings.favorites, strings.playlists).forEachIndexed { index, label ->
                    val isSelected = selectedSection == index
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedSection = index
                            if (index != 1) viewModel.selectFolder(null)
                        },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = liquidColors.primary.copy(alpha = 0.25f),
                            selectedLabelColor = liquidColors.primary,
                            containerColor = liquidColors.surfaceGlass,
                            labelColor = liquidColors.textSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            borderColor = if (isSelected) liquidColors.primary else liquidColors.surfaceGlassBorder
                        )
                    )
                }
                if (advancedModeEnabled) {
                    AssistChip(
                        onClick = { onOpenBatchConverter(filteredVideos.take(5)) },
                        label = { Text(strings.openBatchConverterLabel) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Transform,
                                contentDescription = strings.openBatchConverterLabel,
                                tint = liquidColors.accentCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("video_batch_converter_chip")
                    )
                }
            }

            // Folder Breadcrumb (if inside a folder)
            if (selectedSection == 1 && uiState.selectedFolder != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.selectFolder(null) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = strings.backLabel, tint = liquidColors.primary)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${strings.folders} → ${uiState.selectedFolder}",
                        color = liquidColors.primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }

            // Main Content Area based on selectedSection
            when (selectedSection) {
                1 -> {
                    // Folders View
                    if (uiState.selectedFolder == null) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 140.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            contentPadding = PaddingValues(bottom = 128.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .harmonyOverscrollStretch(glowColor = liquidColors.accentCyan)
                        ) {
                            items(folders.keys.toList()) { folderName ->
                                val count = folders[folderName]?.size ?: 0
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .harmonyElasticPress(pressedScale = 0.95f)
                                        .clickable { viewModel.selectFolder(folderName) },
                                    shape = RoundedCornerShape(16.dp),
                                    backgroundColor = liquidColors.surfaceGlass,
                                    border = liquidColors.glassBorder
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Icon(Icons.Default.Folder, contentDescription = null, tint = liquidColors.primary, modifier = Modifier.size(40.dp))
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = folderName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = liquidColors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = strings.videosCountFormat.format(count),
                                            fontSize = 12.sp,
                                            color = liquidColors.textTertiary
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Videos inside selected folder
                        VideoGrid(
                            videos = filteredVideos,
                            strings = strings,
                            advancedModeEnabled = advancedModeEnabled,
                            onPlayVideo = { vid -> viewModel.playVideo(vid, filteredVideos) },
                            onToggleFavorite = { viewModel.toggleFavorite(it) },
                            onAddToPlaylist = { playlistToAddTo = it },
                            onConvertToAudio = onConvertVideoToAudio,
                            onDeleteVideo = { viewModel.deleteVideo(it) }
                        )
                    }
                }
                3 -> {
                    // Playlists View
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.videoPlaylistsCountFormat.format(playlists.size),
                                fontWeight = FontWeight.Bold,
                                color = liquidColors.textPrimary
                            )
                            Button(
                                onClick = { showCreatePlaylistDialog = true },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .harmonyElasticPress(pressedScale = 0.95f),
                                colors = ButtonDefaults.buttonColors(containerColor = liquidColors.primary),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(strings.createPlaylist, fontSize = 12.sp)
                            }
                        }

                        if (uiState.selectedPlaylist == null) {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 140.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                contentPadding = PaddingValues(bottom = 128.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .harmonyOverscrollStretch(glowColor = liquidColors.accentCyan)
                            ) {
                                items(playlists) { pl ->
                                    LiquidGlassCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .harmonyElasticPress(pressedScale = 0.95f)
                                            .clickable { viewModel.selectPlaylist(pl) },
                                        shape = RoundedCornerShape(16.dp),
                                        backgroundColor = liquidColors.surfaceGlass,
                                        border = liquidColors.glassBorder
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(16.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = liquidColors.accent, modifier = Modifier.size(40.dp))
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = pl.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = liquidColors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            IconButton(
                                                onClick = { viewModel.deletePlaylist(pl.id) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = Color(0xFFEF5350), modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Viewing playlist contents
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { viewModel.selectPlaylist(null) }) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = strings.backLabel, tint = liquidColors.primary)
                                }
                                Text(
                                    text = strings.playlistPrefixFormat.format(uiState.selectedPlaylist?.name ?: ""),
                                    fontWeight = FontWeight.Bold,
                                    color = liquidColors.primary,
                                    fontSize = 14.sp
                                )
                            }
                            VideoGrid(
                                videos = playlistVideos,
                                strings = strings,
                                advancedModeEnabled = advancedModeEnabled,
                                onPlayVideo = { vid -> viewModel.playVideo(vid, playlistVideos) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onAddToPlaylist = { playlistToAddTo = it },
                                onConvertToAudio = onConvertVideoToAudio,
                                onDeleteVideo = { viewModel.removeVideoFromPlaylist(uiState.selectedPlaylist!!.id, it) }
                            )
                        }
                    }
                }
                else -> {
                    // All Videos or Favorites
                    VideoGrid(
                        videos = filteredVideos,
                        strings = strings,
                        advancedModeEnabled = advancedModeEnabled,
                        onPlayVideo = { vid -> viewModel.playVideo(vid, filteredVideos) },
                        onToggleFavorite = { viewModel.toggleFavorite(it) },
                        onAddToPlaylist = { playlistToAddTo = it },
                        onConvertToAudio = onConvertVideoToAudio,
                        onDeleteVideo = { viewModel.deleteVideo(it) }
                    )
                }
            }
            }
        }

        // Full Screen Video Player Overlay (When active)
        if (uiState.isFullPlayerOpen && uiState.currentVideo != null) {
            FullVideoPlayerOverlay(
                viewModel = viewModel,
                uiState = uiState,
                strings = strings,
                onClose = { viewModel.setFullPlayerOpen(false) }
            )
        }

        // Create Playlist Dialog
        if (showCreatePlaylistDialog) {
            var playlistName by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showCreatePlaylistDialog = false },
                title = { Text(strings.createVideoPlaylistTitle, color = liquidColors.textPrimary) },
                text = {
                    OutlinedTextField(
                        value = playlistName,
                        onValueChange = { playlistName = it },
                        placeholder = { Text(strings.playlistName) },
                        singleLine = true
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (playlistName.isNotBlank()) {
                                viewModel.createPlaylist(playlistName.trim())
                                showCreatePlaylistDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = liquidColors.primary)
                    ) {
                        Text(strings.create)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCreatePlaylistDialog = false }) {
                        Text(strings.cancel)
                    }
                }
            )
        }

        // Add to Playlist Dialog
        if (playlistToAddTo != null) {
            AlertDialog(
                onDismissRequest = { playlistToAddTo = null },
                title = { Text(strings.addToPlaylist, color = liquidColors.textPrimary) },
                text = {
                    if (playlists.isEmpty()) {
                        Text(strings.noPlaylistsCreateFirst)
                    } else {
                        Column {
                            playlists.forEach { pl ->
                                TextButton(
                                    onClick = {
                                        viewModel.addVideoToPlaylist(pl.id, playlistToAddTo!!.id)
                                        playlistToAddTo = null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(pl.name, color = liquidColors.primary, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { playlistToAddTo = null }) {
                        Text(strings.closeLabel)
                    }
                }
            )
        }
    }
}

@Composable
private fun VideoGrid(
    videos: List<Video>,
    strings: AppStrings,
    advancedModeEnabled: Boolean = true,
    onPlayVideo: (Video) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddToPlaylist: (Video) -> Unit,
    onConvertToAudio: (Video) -> Unit = {},
    onDeleteVideo: (String) -> Unit
) {
    val liquidColors = LocalLiquidColors.current

    if (videos.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = "🎬", fontSize = 48.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = strings.noVideosFound,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = liquidColors.textSecondary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = strings.scanVideosPrompt,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = liquidColors.textTertiary
                    )
                )
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 160.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .harmonyOverscrollStretch(glowColor = liquidColors.accentCyan),
            contentPadding = PaddingValues(bottom = 128.dp)
        ) {
            items(videos, key = { it.id }) { video ->
                VideoCard(
                    video = video,
                    strings = strings,
                    advancedModeEnabled = advancedModeEnabled,
                    onClick = { onPlayVideo(video) },
                    onToggleFavorite = { onToggleFavorite(video.id) },
                    onAddToPlaylist = { onAddToPlaylist(video) },
                    onConvertToAudio = { onConvertToAudio(video) },
                    onDelete = { onDeleteVideo(video.id) }
                )
            }
        }
    }
}

@Composable
private fun VideoCard(
    video: Video,
    strings: AppStrings,
    advancedModeEnabled: Boolean = true,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onConvertToAudio: () -> Unit = {},
    onDelete: () -> Unit
) {
    val liquidColors = LocalLiquidColors.current
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }

    val thumbRequest = remember(video.thumbnailPath, video.filePath) {
        ImageRequest.Builder(context)
            .data(video.thumbnailPath ?: video.filePath)
            .size(480)
            .crossfade(true)
            .build()
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .harmonyElasticPress(pressedScale = 0.95f)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        backgroundColor = liquidColors.surfaceGlass,
        border = liquidColors.glassBorder
    ) {
        Column {
            // Thumbnail container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .background(Color.Black)
            ) {
                Image(
                    painter = rememberAsyncImagePainter(thumbRequest),
                    contentDescription = video.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Duration badge
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = formatDuration(video.duration),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Resolution badge (if available)
                if (!video.resolution.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.68f))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = video.resolution.orEmpty(),
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Favorite button (48dp accessible target)
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                ) {
                    Icon(
                        imageVector = if (video.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = strings.favoriteLabel,
                        tint = if (video.isFavorite) Color(0xFFFF5252) else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Info row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = liquidColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${video.folderName} • ${formatFileSize(video.sizeBytes)}",
                        fontSize = 11.sp,
                        color = liquidColors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.MoreVert, contentDescription = strings.moreOptionsLabel, tint = liquidColors.textSecondary, modifier = Modifier.size(18.dp))
                    }

                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.addToPlaylist) },
                            onClick = {
                                showMenu = false
                                onAddToPlaylist()
                            },
                            leadingIcon = { Icon(Icons.Default.PlaylistAdd, contentDescription = null) }
                        )
                        if (advancedModeEnabled) {
                            DropdownMenuItem(
                                text = { Text(strings.videoToAudioExtractLabel) },
                                onClick = {
                                    showMenu = false
                                    onConvertToAudio()
                                },
                                leadingIcon = {
                                    Icon(
                                        Icons.Default.AudioFile,
                                        contentDescription = strings.videoToAudioExtractLabel,
                                        tint = liquidColors.accentCyan
                                    )
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(strings.delete) },
                            onClick = {
                                showMenu = false
                                onDelete()
                            },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = Color.Red) }
                        )
                    }
                }
            }
        }
    }
}

private enum class VideoGestureAxis {
    NONE, BRIGHTNESS, VOLUME, SEEK
}

@OptIn(UnstableApi::class)
@Composable
private fun FullVideoPlayerOverlay(
    viewModel: VideoPlayerViewModel,
    uiState: VideoPlayerUiState,
    strings: AppStrings,
    onClose: () -> Unit
) {
    val liquidColors = LocalLiquidColors.current
    val culturalStyle = LocalCulturalStyle.current
    val context = LocalContext.current
    val activity = context as? Activity

    // Restore default window brightness on exit
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { win ->
                val attrs = win.attributes
                attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = attrs
            }
        }
    }

    // Priority 3: Force Video Player to Landscape, with toggle back to portrait
    DisposableEffect(uiState.isLandscapeOrientation) {
        if (uiState.isLandscapeOrientation) {
            activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
        onDispose {
            activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // External Subtitle File Picker (.srt / .ass)
    val subtitleFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: strings.externalSubtitleDefault
            viewModel.loadExternalSubtitle(uri, fileName)
            android.widget.Toast.makeText(context, strings.subtitlesLoadedToast.format(fileName), android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(uiState.whisperSrtSavedMessage, uiState.subtitleErrorMessage) {
        val savedMsg = uiState.whisperSrtSavedMessage
        val errMsg = uiState.subtitleErrorMessage
        if (!savedMsg.isNullOrBlank()) {
            android.widget.Toast.makeText(context, savedMsg, android.widget.Toast.LENGTH_LONG).show()
            viewModel.clearSubtitleMessages()
        } else if (!errMsg.isNullOrBlank()) {
            android.widget.Toast.makeText(context, errMsg, android.widget.Toast.LENGTH_LONG).show()
            viewModel.clearSubtitleMessages()
        }
    }

    var areControlsVisible by remember { mutableStateOf(true) }
    var showAspectRatioMenu by remember { mutableStateOf(false) }
    var showSubtitleMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showQualityMenu by remember { mutableStateOf(false) }
    var showOrientationMenu by remember { mutableStateOf(false) }
    var isScrubbingTimeline by remember { mutableStateOf(false) }

    // Gesture HUD states (Brightness left swipe, Volume right swipe, Horizontal seek)
    var activeGestureAxis by remember { mutableStateOf(VideoGestureAxis.NONE) }
    var hudGestureAxis by remember { mutableStateOf(VideoGestureAxis.NONE) }
    var brightnessLevel by remember {
        val current = activity?.window?.attributes?.screenBrightness
        mutableFloatStateOf(if (current != null && current in 0.02f..1f) current else 0.55f)
    }
    var gestureVolume by remember { mutableFloatStateOf(uiState.volume) }
    var seekStartMs by remember { mutableLongStateOf(0L) }
    var seekPreviewMs by remember { mutableLongStateOf(0L) }
    var horizontalDragPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(uiState.volume) {
        if (activeGestureAxis != VideoGestureAxis.VOLUME) {
            gestureVolume = uiState.volume
        }
    }

    // Auto-hide gesture HUD 700ms after drag ends
    LaunchedEffect(activeGestureAxis, hudGestureAxis) {
        if (activeGestureAxis == VideoGestureAxis.NONE && hudGestureAxis != VideoGestureAxis.NONE) {
            delay(700L)
            hudGestureAxis = VideoGestureAxis.NONE
        }
    }

    val anyMenuOpen = showAspectRatioMenu || showSubtitleMenu || showSpeedMenu || showQualityMenu || showOrientationMenu

    // Auto-hide spatial glass controls cleanly after 3s during active playback
    LaunchedEffect(areControlsVisible, uiState.isPlaying, isScrubbingTimeline, anyMenuOpen, activeGestureAxis) {
        if (areControlsVisible && uiState.isPlaying && !uiState.isControlsLocked && !isScrubbingTimeline && !anyMenuOpen && activeGestureAxis == VideoGestureAxis.NONE) {
            delay(3000L)
            areControlsVisible = false
        }
    }

    val effectivePosMs = if (isScrubbingTimeline || activeGestureAxis == VideoGestureAxis.SEEK) {
        seekPreviewMs
    } else {
        uiState.currentPositionMs
    }
    val progressFraction = if (uiState.durationMs > 0) {
        (effectivePosMs.toFloat() / uiState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val latestPositionMs by rememberUpdatedState(uiState.currentPositionMs)
    val latestDurationMs by rememberUpdatedState(uiState.durationMs)
    val latestVolume by rememberUpdatedState(uiState.volume)

    val spatialGlassBg = Color(0xBF0E131E)
    val spatialGlassBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
    val spatialAccent = liquidColors.primary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(uiState.isControlsLocked) {
                if (!uiState.isControlsLocked) {
                    detectTapGestures(
                        onTap = { areControlsVisible = !areControlsVisible },
                        onDoubleTap = { offset ->
                            if (offset.x < size.width * 0.35f) {
                                viewModel.seekTo((latestPositionMs - 10000L).coerceAtLeast(0L))
                            } else if (offset.x > size.width * 0.65f) {
                                viewModel.seekTo((latestPositionMs + 10000L).coerceAtMost(latestDurationMs))
                            } else {
                                viewModel.togglePlayPause()
                            }
                        }
                    )
                }
            }
            .pointerInput(uiState.isControlsLocked) {
                if (!uiState.isControlsLocked) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            activeGestureAxis = VideoGestureAxis.NONE
                            horizontalDragPx = 0f
                            seekStartMs = latestPositionMs
                            seekPreviewMs = latestPositionMs
                            gestureVolume = latestVolume
                            if (startOffset.x < 0f) {
                                activeGestureAxis = VideoGestureAxis.NONE
                            }
                        },
                        onDragEnd = {
                            if (activeGestureAxis == VideoGestureAxis.SEEK && latestDurationMs > 0L) {
                                viewModel.seekTo(seekPreviewMs)
                            }
                            activeGestureAxis = VideoGestureAxis.NONE
                        },
                        onDragCancel = {
                            activeGestureAxis = VideoGestureAxis.NONE
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        if (activeGestureAxis == VideoGestureAxis.NONE) {
                            if (abs(dragAmount.x) > abs(dragAmount.y) * 1.15f) {
                                activeGestureAxis = VideoGestureAxis.SEEK
                                hudGestureAxis = VideoGestureAxis.SEEK
                            } else if (abs(dragAmount.y) > 1.5f) {
                                val isLeftHalf = change.position.x < size.width * 0.5f
                                activeGestureAxis = if (isLeftHalf) VideoGestureAxis.BRIGHTNESS else VideoGestureAxis.VOLUME
                                hudGestureAxis = activeGestureAxis
                            }
                        }

                        when (activeGestureAxis) {
                            VideoGestureAxis.BRIGHTNESS -> {
                                val delta = -dragAmount.y / size.height.toFloat().coerceAtLeast(1f) * 1.25f
                                brightnessLevel = (brightnessLevel + delta).coerceIn(0.02f, 1f)
                                activity?.window?.let { win ->
                                    val attrs = win.attributes
                                    attrs.screenBrightness = brightnessLevel
                                    win.attributes = attrs
                                }
                            }
                            VideoGestureAxis.VOLUME -> {
                                val delta = -dragAmount.y / size.height.toFloat().coerceAtLeast(1f) * 1.25f
                                gestureVolume = (gestureVolume + delta).coerceIn(0f, 1f)
                                viewModel.setVolume(gestureVolume)
                            }
                            VideoGestureAxis.SEEK -> {
                                horizontalDragPx += dragAmount.x
                                val maxWindowMs = latestDurationMs.coerceIn(30_000L, 120_000L).toFloat()
                                val deltaMs = ((horizontalDragPx / size.width.toFloat().coerceAtLeast(1f)) * maxWindowMs).toLong()
                                seekPreviewMs = (seekStartMs + deltaMs).coerceIn(0L, latestDurationMs.coerceAtLeast(0L))
                            }
                            VideoGestureAxis.NONE -> Unit
                        }
                    }
                }
            }
    ) {
        // Direct Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = viewModel.player
                    useController = false
                    resizeMode = uiState.aspectRatio.mode
                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    keepScreenOn = true
                }
            },
            update = { view ->
                view.player = viewModel.player
                view.resizeMode = uiState.aspectRatio.mode
                view.keepScreenOn = uiState.isPlaying
            },
            modifier = Modifier.fillMaxSize()
        )

        // Live Floating Frosted Subtitle Display
        if (uiState.isAutoSubtitlesEnabled && uiState.activeSubtitleCue != null) {
            val text = uiState.activeSubtitleCue!!.getTextForLanguage(
                uiState.targetSubtitleLanguage,
                uiState.isAutoTranslateSubtitles
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = if (areControlsVisible && !uiState.isControlsLocked) 184.dp else 40.dp)
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.80f))
                    .border(spatialGlassBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = text,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        lineHeight = 20.sp
                    )
                    if (uiState.isAutoTranslateSubtitles && uiState.activeSubtitleCue!!.originalText != text) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = uiState.activeSubtitleCue!!.originalText,
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        }

        // Subtitle Generation Progress Overlay
        if (uiState.isGeneratingSubtitles) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(24.dp))
                    .background(spatialGlassBg)
                    .border(spatialGlassBorder, RoundedCornerShape(24.dp))
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        progress = { uiState.subtitleGenerationProgress },
                        color = spatialAccent,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = uiState.subtitleStageMessage.ifBlank { strings.generatingSubtitles },
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${(uiState.subtitleGenerationProgress * 100).toInt()}%",
                        color = spatialAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Floating Spatial Glass Gesture HUD (Brightness / Volume / Horizontal Seek)
        AnimatedVisibility(
            visible = hudGestureAxis != VideoGestureAxis.NONE,
            enter = fadeIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) +
                scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) +
                scaleOut(targetScale = 0.94f, animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
            modifier = Modifier
                .align(Alignment.Center)
                .testTag("video_gesture_hud")
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(spatialGlassBg)
                    .border(spatialGlassBorder, RoundedCornerShape(24.dp))
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                when (hudGestureAxis) {
                    VideoGestureAxis.BRIGHTNESS, VideoGestureAxis.VOLUME -> {
                        val isBrightness = hudGestureAxis == VideoGestureAxis.BRIGHTNESS
                        val level = if (isBrightness) brightnessLevel else gestureVolume
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Icon(
                                imageVector = if (isBrightness) Icons.Default.BrightnessHigh else Icons.Default.VolumeUp,
                                contentDescription = null,
                                tint = spatialAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .width(120.dp)
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.2f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(level.coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(spatialAccent)
                                )
                            }
                            Text(
                                text = "${(level * 100).toInt()}%",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    VideoGestureAxis.SEEK -> {
                        val deltaSec = ((seekPreviewMs - seekStartMs) / 1000L).toInt()
                        val deltaSign = if (deltaSec >= 0) "+${deltaSec}s" else "${deltaSec}s"
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (deltaSec >= 0) Icons.Default.FastForward else Icons.Default.FastRewind,
                                contentDescription = null,
                                tint = spatialAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "${formatDuration(seekPreviewMs)} / ${formatDuration(uiState.durationMs)}",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(spatialAccent.copy(alpha = 0.22f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = deltaSign,
                                    color = spatialAccent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    VideoGestureAxis.NONE -> Unit
                }
            }
        }

        // Screen Lock Indicator & Unlock Button
        if (uiState.isControlsLocked) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(16.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                IconButton(
                    onClick = { viewModel.toggleControlsLock() },
                    modifier = Modifier
                        .size(48.dp)
                        .harmonyElasticPress(pressedScale = 0.95f)
                        .clip(CircleShape)
                        .background(spatialGlassBg)
                        .border(spatialGlassBorder, CircleShape)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = strings.unlockControls, tint = spatialAccent)
                }
            }
        }

        // Animated HarmonyOS 7 Spatial Glass Controls Overlay
        AnimatedVisibility(
            visible = areControlsVisible && !uiState.isControlsLocked,
            enter = fadeIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.54f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.68f)
                            )
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                // Top Floating Glass Capsule
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 820.dp)
                        .align(Alignment.TopCenter)
                        .shadow(16.dp, RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .background(spatialGlassBg)
                        .border(spatialGlassBorder, RoundedCornerShape(24.dp))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(pressedScale = 0.95f)
                        ) {
                            Icon(Icons.Default.ArrowBack, contentDescription = strings.closeLabel, tint = Color.White)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = uiState.currentVideo?.title ?: strings.playingVideoFallback,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { viewModel.toggleControlsLock() },
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(pressedScale = 0.95f)
                        ) {
                            Icon(Icons.Default.LockOpen, contentDescription = strings.lockControls, tint = Color.White, modifier = Modifier.size(20.dp))
                        }

                        IconButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                                    val params = PictureInPictureParams.Builder()
                                        .setAspectRatio(Rational(16, 9))
                                        .build()
                                    activity.enterPictureInPictureMode(params)
                                    viewModel.setPipActive(true)
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(pressedScale = 0.95f)
                        ) {
                            Icon(Icons.Default.PictureInPicture, contentDescription = strings.pipLabel, tint = Color.White, modifier = Modifier.size(20.dp))
                        }

                        IconButton(
                            onClick = { viewModel.toggleBackgroundAudio() },
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(pressedScale = 0.95f)
                        ) {
                            Icon(
                                imageVector = if (uiState.isBackgroundAudio) Icons.Default.Headphones else Icons.Default.HeadphonesBattery,
                                contentDescription = strings.backgroundAudioLabel,
                                tint = if (uiState.isBackgroundAudio) spatialAccent else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = { viewModel.toggleOrientation() },
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(pressedScale = 0.95f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ScreenRotation,
                                contentDescription = strings.rotateLabel,
                                tint = if (uiState.isLandscapeOrientation) spatialAccent else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Box {
                            IconButton(
                                onClick = { showAspectRatioMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .harmonyElasticPress(pressedScale = 0.95f)
                            ) {
                                Icon(Icons.Default.AspectRatio, contentDescription = strings.aspectRatioLabel, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(
                                expanded = showAspectRatioMenu,
                                onDismissRequest = { showAspectRatioMenu = false }
                            ) {
                                VideoAspectRatio.values().forEach { ratio ->
                                    val ratioLabel = when (ratio) {
                                        VideoAspectRatio.FIT -> strings.aspectFit
                                        VideoAspectRatio.ZOOM -> strings.aspectZoom
                                        VideoAspectRatio.FILL -> strings.aspectFill
                                        else -> ratio.title
                                    }
                                    DropdownMenuItem(
                                        text = { Text(ratioLabel) },
                                        onClick = {
                                            viewModel.setAspectRatio(ratio)
                                            showAspectRatioMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Center Floating Spatial Transport Capsule (Morphing Play/Pause)
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .shadow(16.dp, RoundedCornerShape(32.dp))
                        .clip(RoundedCornerShape(32.dp))
                        .background(spatialGlassBg)
                        .border(spatialGlassBorder, RoundedCornerShape(32.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.playPrevious() },
                        modifier = Modifier
                            .size(48.dp)
                            .harmonyElasticPress(pressedScale = 0.95f)
                    ) {
                        Icon(Icons.Default.SkipPrevious, contentDescription = strings.previousLabel, tint = Color.White, modifier = Modifier.size(28.dp))
                    }

                    IconButton(
                        onClick = { viewModel.seekTo((uiState.currentPositionMs - 10000L).coerceAtLeast(0L)) },
                        modifier = Modifier
                            .size(48.dp)
                            .harmonyElasticPress(pressedScale = 0.95f)
                    ) {
                        Icon(Icons.Default.Replay10, contentDescription = strings.rewind10sLabel, tint = Color.White, modifier = Modifier.size(26.dp))
                    }

                    val playInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .harmonyElasticPress(interactionSource = playInteraction, pressedScale = 0.95f)
                            .clip(CircleShape)
                            .background(liquidColors.primaryGradient)
                            .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            .clickable(interactionSource = playInteraction, indication = null) {
                                viewModel.togglePlayPause()
                            }
                            .testTag("video_play_pause_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        MorphingPlayPauseIcon(
                            isPlaying = uiState.isPlaying,
                            tint = Color.White,
                            contentDescription = strings.playPauseLabel,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = { viewModel.seekTo((uiState.currentPositionMs + 10000L).coerceAtMost(uiState.durationMs)) },
                        modifier = Modifier
                            .size(48.dp)
                            .harmonyElasticPress(pressedScale = 0.95f)
                    ) {
                        Icon(Icons.Default.Forward10, contentDescription = strings.forward10sLabel, tint = Color.White, modifier = Modifier.size(26.dp))
                    }

                    IconButton(
                        onClick = { viewModel.playNext() },
                        modifier = Modifier
                            .size(48.dp)
                            .harmonyElasticPress(pressedScale = 0.95f)
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = strings.nextLabel, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }

                // Bottom Floating Spatial Glass Console (Slim Spring Timeline + Secondary Capsule Controls)
                Column(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .shadow(16.dp, RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .background(spatialGlassBg)
                        .border(spatialGlassBorder, RoundedCornerShape(24.dp))
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Timecodes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatDuration(effectivePosMs),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formatDuration(uiState.durationMs),
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Slim 4.dp (expands to 8.dp when scrubbing) Interactive Spatial Timeline
                    val trackHeight by animateDpAsState(
                        targetValue = if (isScrubbingTimeline) 8.dp else 4.dp,
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                        label = "video_timeline_height"
                    )
                    val animatedProgress by animateFloatAsState(
                        targetValue = progressFraction,
                        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                        label = "video_timeline_progress"
                    )
                    val renderedProgress = if (isScrubbingTimeline) progressFraction else animatedProgress

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .pointerInput(uiState.durationMs) {
                                detectTapGestures { offset ->
                                    if (uiState.durationMs > 0L && size.width > 0) {
                                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        viewModel.seekTo((frac * uiState.durationMs).toLong())
                                    }
                                }
                            }
                            .pointerInput(uiState.durationMs) {
                                detectHorizontalDragGestures(
                                    onDragStart = { startOffset ->
                                        isScrubbingTimeline = true
                                        if (uiState.durationMs > 0L && size.width > 0) {
                                            val frac = (startOffset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            seekPreviewMs = (frac * uiState.durationMs).toLong()
                                        }
                                    },
                                    onDragEnd = {
                                        if (uiState.durationMs > 0L) {
                                            viewModel.seekTo(seekPreviewMs)
                                        }
                                        isScrubbingTimeline = false
                                    },
                                    onDragCancel = {
                                        isScrubbingTimeline = false
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        if (uiState.durationMs > 0L && size.width > 0) {
                                            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            seekPreviewMs = (frac * uiState.durationMs).toLong()
                                        }
                                    }
                                )
                            }
                            .testTag("video_slim_timeline"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(trackHeight)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.24f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(renderedProgress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(culturalStyle.progressGlowColor, spatialAccent)
                                        )
                                    )
                            )
                        }
                    }

                    // Extended Video Controls (Speed, Quality, Subtitles, Orientation)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Speed
                        Box {
                            IconButton(
                                onClick = { showSpeedMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .harmonyElasticPress(pressedScale = 0.95f)
                            ) {
                                Icon(Icons.Default.Speed, contentDescription = strings.speed, tint = Color.White, modifier = Modifier.size(21.dp))
                            }
                            DropdownMenu(
                                expanded = showSpeedMenu,
                                onDismissRequest = { showSpeedMenu = false }
                            ) {
                                listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { speed ->
                                    DropdownMenuItem(
                                        text = { Text("${speed}x") },
                                        onClick = {
                                            viewModel.setPlaybackSpeed(speed)
                                            showSpeedMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        // Quality
                        Box {
                            IconButton(
                                onClick = { showQualityMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .harmonyElasticPress(pressedScale = 0.95f)
                            ) {
                                Icon(Icons.Default.HighQuality, contentDescription = strings.qualityLabel, tint = Color.White, modifier = Modifier.size(21.dp))
                            }
                            DropdownMenu(
                                expanded = showQualityMenu,
                                onDismissRequest = { showQualityMenu = false }
                            ) {
                                listOf("Auto", "480p", "720p", "1080p", "4K").forEach { qual ->
                                    DropdownMenuItem(
                                        text = { Text(if (qual == "Auto") strings.autoOption else qual) },
                                        onClick = {
                                            viewModel.setVideoQuality(qual)
                                            showQualityMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        // Subtitles & Auto-Translate Menu
                        Box {
                            IconButton(
                                onClick = { showSubtitleMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .harmonyElasticPress(pressedScale = 0.95f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Subtitles,
                                    contentDescription = strings.autoSubtitles,
                                    tint = if (uiState.isAutoSubtitlesEnabled) spatialAccent else Color.White,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showSubtitleMenu,
                                onDismissRequest = { showSubtitleMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (uiState.isSubtitlesEnabled) strings.subtitlesStatusOn else strings.subtitlesStatusOff,
                                            fontWeight = FontWeight.Bold,
                                            color = if (uiState.isSubtitlesEnabled) spatialAccent else liquidColors.textPrimary
                                        )
                                    },
                                    onClick = {
                                        viewModel.toggleSubtitles()
                                        showSubtitleMenu = false
                                    }
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (uiState.loadedExternalSubtitleName != null) {
                                                strings.loadExternalSubtitlesOther
                                            } else {
                                                strings.loadExternalSubtitlesNew
                                            },
                                            fontWeight = FontWeight.Medium
                                        )
                                    },
                                    onClick = {
                                        showSubtitleMenu = false
                                        try {
                                            subtitleFilePicker.launch(arrayOf("*/*"))
                                        } catch (_: Exception) {}
                                    }
                                )

                                HorizontalDivider()

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (uiState.isAutoSubtitlesEnabled) "✓ ${strings.autoSubtitles} (${strings.onLabel})" else strings.autoSubtitles,
                                            fontWeight = FontWeight.Bold,
                                            color = if (uiState.isAutoSubtitlesEnabled) liquidColors.primary else liquidColors.textPrimary
                                        )
                                    },
                                    onClick = {
                                        viewModel.toggleAutoSubtitles()
                                        showSubtitleMenu = false
                                    }
                                )

                                DropdownMenuItem(
                                    text = { Text("⚡ ${strings.generateAutoSubtitles}") },
                                    onClick = {
                                        viewModel.generateAutoSubtitles(uiState.targetSubtitleLanguage)
                                        showSubtitleMenu = false
                                    }
                                )

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "🎙 ${strings.generateWhisperSrtTitle}",
                                            fontWeight = FontWeight.SemiBold,
                                            color = spatialAccent
                                        )
                                    },
                                    onClick = {
                                        viewModel.generateWhisperSubtitles(
                                            language = uiState.targetSubtitleLanguage,
                                            autoTranslate = uiState.isAutoTranslateSubtitles
                                        )
                                        showSubtitleMenu = false
                                    },
                                    modifier = Modifier.testTag("video_generate_whisper_srt_btn")
                                )

                                HorizontalDivider()

                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (uiState.isAutoTranslateSubtitles) "✓ ${strings.autoTranslateSubtitles} (${strings.onLabel})" else strings.autoTranslateSubtitles,
                                            color = if (uiState.isAutoTranslateSubtitles) spatialAccent else liquidColors.textPrimary
                                        )
                                    },
                                    onClick = {
                                        viewModel.setAutoTranslateSubtitles(!uiState.isAutoTranslateSubtitles)
                                    }
                                )

                                AppLanguage.entries.forEach { lang ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = (if (uiState.targetSubtitleLanguage == lang) "✓ " else "   ") + lang.nativeName,
                                                fontWeight = if (uiState.targetSubtitleLanguage == lang) FontWeight.Bold else FontWeight.Normal,
                                                color = if (uiState.targetSubtitleLanguage == lang) liquidColors.primary else liquidColors.textPrimary
                                            )
                                        },
                                        onClick = {
                                            viewModel.setTargetSubtitleLanguage(lang)
                                            showSubtitleMenu = false
                                        }
                                    )
                                }

                                if (uiState.subtitleTracks.isNotEmpty()) {
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(strings.offLabel) },
                                        onClick = {
                                            viewModel.setSubtitleTrack(null)
                                            showSubtitleMenu = false
                                        }
                                    )
                                    uiState.subtitleTracks.forEach { track ->
                                        DropdownMenuItem(
                                            text = { Text(track) },
                                            onClick = {
                                                viewModel.setSubtitleTrack(track)
                                                showSubtitleMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Orientation
                        Box {
                            IconButton(
                                onClick = { showOrientationMenu = true },
                                modifier = Modifier
                                    .size(48.dp)
                                    .harmonyElasticPress(pressedScale = 0.95f)
                            ) {
                                Icon(Icons.Default.ScreenRotation, contentDescription = strings.orientationLabel, tint = Color.White, modifier = Modifier.size(21.dp))
                            }
                            DropdownMenu(
                                expanded = showOrientationMenu,
                                onDismissRequest = { showOrientationMenu = false }
                            ) {
                                listOf("Auto", "Portrait", "Landscape").forEach { ori ->
                                    val oriLabel = when (ori) {
                                        "Portrait" -> strings.orientationPortrait
                                        "Landscape" -> strings.orientationLandscape
                                        else -> strings.autoOption
                                    }
                                    DropdownMenuItem(
                                        text = { Text(oriLabel) },
                                        onClick = {
                                            viewModel.setVideoOrientation(ori)
                                            showOrientationMenu = false
                                            if (activity != null) {
                                                activity.requestedOrientation = when(ori) {
                                                    "Portrait" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                                    "Landscape" -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                                                    else -> android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                                }
                                            }
                                        }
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

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val seconds = totalSeconds % 60
    val minutes = (totalSeconds / 60) % 60
    val hours = totalSeconds / 3600
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

private fun formatFileSize(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1000) {
        "%.1f GB".format(mb / 1024.0)
    } else {
        "%.1f MB".format(mb)
    }
}
