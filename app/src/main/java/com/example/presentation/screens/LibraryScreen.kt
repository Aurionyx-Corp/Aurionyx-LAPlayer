package com.example.presentation.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Playlist
import com.example.domain.model.SortMode
import com.example.domain.model.Track
import com.example.presentation.components.CoverArtwork
import com.example.presentation.components.LiquidGlassCard
import com.example.presentation.components.UnifiedMediaTopBar
import com.example.presentation.components.harmonyElasticPress
import com.example.presentation.components.harmonyOverscrollStretch
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LocalCulturalStyle
import com.example.presentation.theme.LocalLiquidColors
import com.example.util.AudioShareUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

enum class MainAppTab {
    LIBRARY, PLAYLISTS, EQUALIZER_SETTINGS
}

private data class LibraryComputedState(
    val filteredTracks: List<Track> = emptyList(),
    val allTracksGroupedQueue: List<Track> = emptyList(),
    val folderGroups: Map<String, List<Track>> = emptyMap(),
    val tracksByFolder: Map<String, List<Track>> = emptyMap()
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    tracks: List<Track>,
    playlists: List<Playlist>,
    selectedPlaylist: Playlist?,
    playlistTracks: List<Track>,
    currentTrack: Track?,
    isPlaying: Boolean,
    strings: AppStrings,
    language: com.example.domain.model.AppLanguage = com.example.domain.model.AppLanguage.RUSSIAN,
    isScanning: Boolean,
    scanMessage: String?,
    searchQuery: String,
    sortMode: SortMode,
    isFolderViewMode: Boolean,
    selectedFolder: String?,
    onSearchQueryChange: (String) -> Unit,
    onSortModeChange: (SortMode) -> Unit,
    onToggleFolderViewMode: () -> Unit,
    onSelectFolder: (String?) -> Unit,
    onScanMedia: () -> Unit,
    onScanFolder: (Uri) -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onEditTags: (Track) -> Unit,
    onDeleteTrack: (Track) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onClosePlaylist: () -> Unit,
    onCreatePlaylist: () -> Unit,
    onCreateSmartPlaylist: () -> Unit = {},
    onRenamePlaylist: (Playlist) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onAddTrackToPlaylist: (Track) -> Unit,
    onBulkAddTracksToPlaylist: (playlistId: Long, trackIds: List<String>) -> Unit = { _, _ -> },
    onOpenAddTracksToPlaylistDialog: () -> Unit,
    onRemoveTrackFromPlaylist: (playlistId: Long, trackId: String) -> Unit,
    onOpenEqualizerTab: () -> Unit,
    userProfile: com.example.domain.model.UserProfile,
    onOpenProfile: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenLegal: (com.example.presentation.screens.LegalDialogType) -> Unit,
    onConvertToFlac: (Track) -> Unit = {},
    onOpenBatchConverter: (List<Track>) -> Unit = {},
    onGenerateWhisperSrt: (Track) -> Unit = {},
    initialTab: MainAppTab = MainAppTab.LIBRARY,
    advancedModeEnabled: Boolean = true,
    onOpenDrawer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalLiquidColors.current
    var selectedTab by remember { mutableStateOf(initialTab) }
    LaunchedEffect(initialTab) {
        selectedTab = initialTab
    }
    LaunchedEffect(advancedModeEnabled) {
        if (!advancedModeEnabled && selectedTab == MainAppTab.EQUALIZER_SETTINGS) {
            selectedTab = MainAppTab.LIBRARY
        }
    }
    var showSortMenu by remember { mutableStateOf(false) }

    // SAF folder picker launcher
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            onScanFolder(treeUri)
        }
    }

    var debouncedSearchQuery by remember { mutableStateOf(searchQuery) }
    LaunchedEffect(searchQuery) {
        if (searchQuery.isEmpty()) {
            debouncedSearchQuery = ""
        } else {
            delay(120L)
            debouncedSearchQuery = searchQuery
        }
    }

    // Offload filtering + sorting + grouping onto Dispatchers.Default (single pass, no duplicate sorts)
    val computedState by produceState(
        initialValue = LibraryComputedState(),
        key1 = tracks,
        key2 = debouncedSearchQuery,
        key3 = Pair(sortMode, selectedFolder)
    ) {
        value = withContext(Dispatchers.Default) {
            val query = debouncedSearchQuery.trim()
            val searchMatched = if (query.isBlank()) {
                tracks
            } else {
                tracks.filter {
                    it.title.contains(query, ignoreCase = true) ||
                        it.artist.contains(query, ignoreCase = true) ||
                        it.album.contains(query, ignoreCase = true) ||
                        it.genre.contains(query, ignoreCase = true) ||
                        it.folderName.contains(query, ignoreCase = true)
                }
            }

            val globalSorted = when (sortMode) {
                SortMode.TITLE_ASC -> searchMatched.sortedBy { it.title.lowercase(Locale.getDefault()) }
                SortMode.TITLE_DESC -> searchMatched.sortedByDescending { it.title.lowercase(Locale.getDefault()) }
                SortMode.ARTIST_ASC -> searchMatched.sortedBy { it.artist.lowercase(Locale.getDefault()) }
                SortMode.ALBUM_ASC -> searchMatched.sortedBy { it.album.lowercase(Locale.getDefault()) }
                SortMode.DURATION_DESC -> searchMatched.sortedByDescending { it.durationMs }
                SortMode.DATE_ADDED_DESC -> searchMatched.sortedByDescending { it.dateAdded }
                SortMode.PLAY_COUNT_DESC -> searchMatched.sortedByDescending { it.playCount }
            }

            val filtered = if (selectedFolder != null) {
                globalSorted.filter { it.folderName.equals(selectedFolder, ignoreCase = true) }
            } else {
                globalSorted
            }

            val byFolder = filtered.groupBy { it.folderName }
            val folderMap = globalSorted.groupBy { it.folderName }
            val groupedQueue = folderMap.values.flatten()

            LibraryComputedState(
                filteredTracks = filtered,
                allTracksGroupedQueue = groupedQueue,
                folderGroups = folderMap,
                tracksByFolder = byFolder
            )
        }
    }

    val filteredTracks = computedState.filteredTracks
    val allTracksGroupedQueue = computedState.allTracksGroupedQueue
    val folderGroups = computedState.folderGroups
    val tracksByFolder = computedState.tracksByFolder
    var collapsedFolders by remember { mutableStateOf(setOf<String>()) }

    // Multi-Selection state for Bulk "Add to Playlist"
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedTrackIds by remember { mutableStateOf(setOf<String>()) }
    var selectedFolderNames by remember { mutableStateOf(setOf<String>()) }
    var showBulkAddToPlaylistDialog by remember { mutableStateOf(false) }

    // Calculate total effective tracks selected (selected tracks + tracks within selected folders)
    val effectiveSelectedTrackIds = remember(selectedTrackIds, selectedFolderNames, folderGroups) {
        val result = selectedTrackIds.toMutableSet()
        selectedFolderNames.forEach { folderName ->
            folderGroups[folderName]?.forEach { track ->
                result.add(track.id)
            }
        }
        result
    }

    // System BackHandler to exit selection mode cleanly
    BackHandler(enabled = isSelectionMode) {
        isSelectionMode = false
        selectedTrackIds = emptySet()
        selectedFolderNames = emptySet()
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            ) {
                if (isSelectionMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        // Selection Action Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        isSelectionMode = false
                                        selectedTrackIds = emptySet()
                                        selectedFolderNames = emptySet()
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(colors.surfaceGlass)
                                        .border(colors.glassBorder, CircleShape)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Text(
                                    text = strings.bulkSelectedCount.format(effectiveSelectedTrackIds.size),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = colors.accentCyan,
                                        fontSize = 15.sp
                                    )
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Select / Deselect All Button
                                val allTrackIds = remember(filteredTracks) { filteredTracks.map { it.id }.toSet() }
                                val areAllSelected = allTrackIds.isNotEmpty() && effectiveSelectedTrackIds.containsAll(allTrackIds)

                                Button(
                                    onClick = {
                                        if (areAllSelected) {
                                            selectedTrackIds = emptySet()
                                            selectedFolderNames = emptySet()
                                        } else {
                                            selectedTrackIds = allTrackIds
                                            selectedFolderNames = tracksByFolder.keys.toSet()
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceGlass),
                                    border = colors.glassBorder,
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Text(
                                        text = if (areAllSelected) strings.deselectAll else strings.selectAll,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp
                                        )
                                    )
                                }

                                // "Add to playlist" bulk button
                                Button(
                                    onClick = {
                                        if (effectiveSelectedTrackIds.isNotEmpty()) {
                                            showBulkAddToPlaylistDialog = true
                                        }
                                    },
                                    enabled = effectiveSelectedTrackIds.isNotEmpty(),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.accentViolet,
                                        disabledContainerColor = colors.surfaceGlass.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(
                                        Icons.Default.PlaylistAdd,
                                        contentDescription = null,
                                        tint = if (effectiveSelectedTrackIds.isNotEmpty()) Color.White else colors.textTertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.bulkAddToPlaylist,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (effectiveSelectedTrackIds.isNotEmpty()) Color.White else colors.textTertiary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        )
                                    )
                                }

                                if (advancedModeEnabled && effectiveSelectedTrackIds.isNotEmpty()) {
                                    IconButton(
                                        onClick = {
                                            val selected = tracks.filter { effectiveSelectedTrackIds.contains(it.id) }
                                            onOpenBatchConverter(selected)
                                            isSelectionMode = false
                                            selectedTrackIds = emptySet()
                                            selectedFolderNames = emptySet()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("lib_selection_batch_convert_btn")
                                    ) {
                                        Icon(
                                            Icons.Default.Transform,
                                            contentDescription = strings.batchConverterTitle,
                                            tint = colors.accentCyan
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    UnifiedMediaTopBar(
                        strings = strings,
                        sectionLabel = strings.audioTab,
                        searchQuery = searchQuery,
                        onSearchQueryChange = onSearchQueryChange,
                        searchPlaceholder = strings.searchPlaceholder,
                        userProfile = userProfile,
                        onOpenDrawer = onOpenDrawer,
                        onOpenProfile = onOpenProfile,
                        onScanFolder = { folderPickerLauncher.launch(null) },
                        onScanMedia = onScanMedia,
                        isScanning = isScanning,
                        drawerTestTag = "nav_drawer_open_btn",
                        searchTestTag = "lib_search_input",
                        scanFolderTestTag = "lib_scan_folder_btn",
                        scanMediaTestTag = "lib_scan_media_btn"
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    // Single-Line Compact Marquee Motivational Quote Banner
                    val dailyWish = remember(language) { com.example.util.DailyQuotes.getDailyWish(language) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.primary.copy(alpha = 0.08f))
                            .border(1.dp, Color.White.copy(alpha = if (colors.isDark) 0.10f else 0.24f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = dailyWish,
                                modifier = Modifier.basicMarquee(),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary,
                                    fontSize = 11.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Core Tabs (hide Equalizer jump in Simplified Mode)
                    val visibleTabs = remember(advancedModeEnabled) {
                        if (advancedModeEnabled) MainAppTab.values().toList()
                        else listOf(MainAppTab.LIBRARY, MainAppTab.PLAYLISTS)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        visibleTabs.forEach { tab ->
                            val isSelected = selectedTab == tab
                            val tabTitle = when (tab) {
                                MainAppTab.LIBRARY -> strings.tracks
                                MainAppTab.PLAYLISTS -> strings.playlists
                                MainAppTab.EQUALIZER_SETTINGS -> strings.equalizer
                            }
                            val tabIcon = when (tab) {
                                MainAppTab.LIBRARY -> Icons.Default.LibraryMusic
                                MainAppTab.PLAYLISTS -> Icons.Default.QueueMusic
                                MainAppTab.EQUALIZER_SETTINGS -> Icons.Default.Tune
                            }

                            LiquidGlassCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(16.dp)),
                                shape = RoundedCornerShape(16.dp),
                                backgroundColor = if (isSelected) colors.primary.copy(alpha = 0.22f) else colors.surfaceGlass,
                                border = if (isSelected) colors.glowBorder else colors.glassBorder,
                                onClick = {
                                    if (tab == MainAppTab.EQUALIZER_SETTINGS) {
                                        onOpenEqualizerTab()
                                    } else {
                                        selectedTab = tab
                                    }
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = tabIcon,
                                        contentDescription = null,
                                        tint = if (isSelected) colors.primary else colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = tabTitle,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) colors.primary else colors.textPrimary,
                                            fontSize = 12.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
        ) {
            when (selectedTab) {
                MainAppTab.LIBRARY -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // View mode & Sort row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (selectedFolder != null) {
                                // Folder back breadcrumb
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectFolder(null) }
                                        .padding(vertical = 4.dp, horizontal = 4.dp)
                                ) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = strings.backLabel, tint = colors.accentCyan, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = selectedFolder,
                                        fontSize = 13.sp,
                                        color = colors.accentCyan,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            } else {
                                // Folder vs All Tracks toggle
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilterChip(
                                        selected = !isFolderViewMode,
                                        onClick = { if (isFolderViewMode) onToggleFolderViewMode() },
                                        label = { Text("${strings.allTracksCount} (${tracks.size})", fontSize = 11.sp) },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    FilterChip(
                                        selected = isFolderViewMode,
                                        onClick = { if (!isFolderViewMode) onToggleFolderViewMode() },
                                        label = { Text("${strings.foldersCount} (${folderGroups.size})", fontSize = 11.sp) },
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (advancedModeEnabled) {
                                    IconButton(
                                        onClick = { onOpenBatchConverter(filteredTracks.take(1)) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("lib_batch_converter_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Transform,
                                            contentDescription = strings.openBatchConverterLabel,
                                            tint = colors.accentCyan,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                // Sort selector
                                Box {
                                    TextButton(
                                        onClick = { showSortMenu = true },
                                        modifier = Modifier.testTag("lib_sort_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Sort,
                                            contentDescription = null,
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = when (sortMode) {
                                                SortMode.TITLE_ASC, SortMode.TITLE_DESC -> strings.sortTitle
                                                SortMode.ARTIST_ASC -> strings.sortArtist
                                                SortMode.ALBUM_ASC -> strings.sortAlbum
                                                SortMode.DURATION_DESC -> strings.sortDuration
                                                SortMode.DATE_ADDED_DESC -> strings.sortDateAdded
                                                SortMode.PLAY_COUNT_DESC -> strings.sortPlayCount
                                            },
                                            fontSize = 12.sp,
                                            color = colors.textSecondary
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = showSortMenu,
                                        onDismissRequest = { showSortMenu = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(strings.sortTitle) },
                                            onClick = { onSortModeChange(SortMode.TITLE_ASC); showSortMenu = false }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.sortArtist) },
                                            onClick = { onSortModeChange(SortMode.ARTIST_ASC); showSortMenu = false }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.sortAlbum) },
                                            onClick = { onSortModeChange(SortMode.ALBUM_ASC); showSortMenu = false }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.sortDuration) },
                                            onClick = { onSortModeChange(SortMode.DURATION_DESC); showSortMenu = false }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(strings.sortDateAdded) },
                                            onClick = { onSortModeChange(SortMode.DATE_ADDED_DESC); showSortMenu = false }
                                        )
                                    }
                                }
                            }
                        }

                        if (scanMessage != null) {
                            Text(
                                text = scanMessage,
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.accentCyan),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }

                        if (isFolderViewMode && selectedFolder == null) {
                            // Folders List View
                            if (folderGroups.isEmpty() && !isScanning) {
                                EmptyLibraryState(
                                    strings = strings,
                                    colors = colors,
                                    onScanMedia = onScanMedia,
                                    onPickFolder = { folderPickerLauncher.launch(null) }
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .harmonyOverscrollStretch(glowColor = colors.accentCyan),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 168.dp)
                                ) {
                                    items(folderGroups.keys.toList(), key = { it }) { folder ->
                                        val count = folderGroups[folder]?.size ?: 0
                                        val isFolderSelected = selectedFolderNames.contains(folder)
                                        LiquidGlassCard(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .harmonyElasticPress()
                                                .combinedClickable(
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            selectedFolderNames = if (isFolderSelected) {
                                                                selectedFolderNames - folder
                                                            } else {
                                                                selectedFolderNames + folder
                                                            }
                                                        } else {
                                                            onSelectFolder(folder)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        if (!isSelectionMode) {
                                                            isSelectionMode = true
                                                            selectedFolderNames = setOf(folder)
                                                        } else {
                                                            selectedFolderNames = if (isFolderSelected) {
                                                                selectedFolderNames - folder
                                                            } else {
                                                                selectedFolderNames + folder
                                                            }
                                                        }
                                                    }
                                                ),
                                            shape = RoundedCornerShape(18.dp),
                                            backgroundColor = if (isFolderSelected) colors.accentCyan.copy(alpha = 0.28f) else colors.surfaceGlass,
                                            border = if (isFolderSelected) colors.glowBorder else colors.glassBorder
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                if (isSelectionMode) {
                                                    Checkbox(
                                                        checked = isFolderSelected,
                                                        onCheckedChange = {
                                                            selectedFolderNames = if (isFolderSelected) {
                                                                selectedFolderNames - folder
                                                            } else {
                                                                selectedFolderNames + folder
                                                            }
                                                        },
                                                        colors = CheckboxDefaults.colors(
                                                            checkedColor = colors.primary,
                                                            uncheckedColor = colors.textSecondary,
                                                            checkmarkColor = Color.White
                                                        ),
                                                        modifier = Modifier.padding(end = 8.dp)
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(RoundedCornerShape(16.dp))
                                                        .background(colors.primary.copy(alpha = 0.16f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Default.Folder, contentDescription = null, tint = colors.primary)
                                                }
                                                Spacer(modifier = Modifier.width(16.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = folder,
                                                        style = MaterialTheme.typography.bodyLarge.copy(
                                                            fontWeight = FontWeight.Bold,
                                                            color = colors.textPrimary
                                                        ),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = strings.tracksCountFormat.format(count),
                                                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                                                    )
                                                }
                                                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.textTertiary)
                                            }
                                        }
                                    }
                                    item {
                                        com.example.presentation.components.FooterPanel(
                                            strings = strings,
                                            onSupportClick = onOpenSupport,
                                            onContactsClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.CONTACTS) },
                                            onPrivacyPolicyClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.PRIVACY_POLICY) },
                                            onOfferTermsClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.OFFER_TERMS) },
                                            onTermsOfUseClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.TERMS_OF_USE) }
                                        )
                                    }
                                }
                            }
                        } else {
                            // Folder-grouped Main Library Tracks View
                            if (filteredTracks.isEmpty() && !isScanning) {
                                EmptyLibraryState(
                                    strings = strings,
                                    colors = colors,
                                    onScanMedia = onScanMedia,
                                    onPickFolder = { folderPickerLauncher.launch(null) }
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .harmonyOverscrollStretch(glowColor = colors.accentCyan),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 168.dp)
                                ) {
                                    if (selectedFolder != null) {
                                        // Opened Folder View: Staggered Entry Cascade (Fade in + slide up with spring)
                                        itemsIndexed(filteredTracks, key = { _, t -> t.id }) { idx, track ->
                                            val isTrackSelected = selectedTrackIds.contains(track.id)
                                            StaggeredFolderTrackReveal(
                                                index = idx,
                                                triggerKey = selectedFolder
                                            ) {
                                                TrackListItem(
                                                    track = track,
                                                    isCurrent = track.id == currentTrack?.id,
                                                    isPlaying = isPlaying && track.id == currentTrack?.id,
                                                    strings = strings,
                                                    onClick = { onTrackClick(track, filteredTracks) },
                                                    onEditTags = { onEditTags(track) },
                                                    onDeleteTrack = { onDeleteTrack(track) },
                                                    onAddToPlaylist = { onAddTrackToPlaylist(track) },
                                                    onConvertToFlac = { onConvertToFlac(track) },
                                                    onGenerateWhisperSrt = { onGenerateWhisperSrt(track) },
                                                    showAdvancedTools = advancedModeEnabled,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = isTrackSelected,
                                                    onToggleSelect = {
                                                        selectedTrackIds = if (selectedTrackIds.contains(track.id)) {
                                                            selectedTrackIds - track.id
                                                        } else {
                                                            selectedTrackIds + track.id
                                                        }
                                                    },
                                                    onLongPressSelect = {
                                                        isSelectionMode = true
                                                        selectedTrackIds = setOf(track.id)
                                                    }
                                                )
                                            }
                                        }
                                    } else {
                                    tracksByFolder.forEach { (folderName, folderTrackList) ->
                                        val isCollapsed = collapsedFolders.contains(folderName)
                                        val isFolderSelected = selectedFolderNames.contains(folderName)

                                        // Liquid Glass Folder Section Header
                                        item(key = "folder_header_$folderName") {
                                            val arrowRotation by animateFloatAsState(
                                                targetValue = if (isCollapsed) 0f else 180f,
                                                animationSpec = spring(
                                                    dampingRatio = 0.8f,
                                                    stiffness = Spring.StiffnessMediumLow
                                                ),
                                                label = "folder_arrow_rot_$folderName"
                                            )
                                            LiquidGlassCard(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 4.dp, bottom = 2.dp)
                                                    .harmonyElasticPress()
                                                    .combinedClickable(
                                                        onClick = {
                                                            if (isSelectionMode) {
                                                                selectedFolderNames = if (isFolderSelected) {
                                                                    selectedFolderNames - folderName
                                                                } else {
                                                                    selectedFolderNames + folderName
                                                                }
                                                            } else {
                                                                collapsedFolders = if (isCollapsed) {
                                                                    collapsedFolders - folderName
                                                                } else {
                                                                    collapsedFolders + folderName
                                                                }
                                                            }
                                                        },
                                                        onLongClick = {
                                                            if (!isSelectionMode) {
                                                                isSelectionMode = true
                                                                selectedFolderNames = setOf(folderName)
                                                            } else {
                                                                selectedFolderNames = if (isFolderSelected) {
                                                                    selectedFolderNames - folderName
                                                                } else {
                                                                    selectedFolderNames + folderName
                                                                }
                                                            }
                                                        }
                                                    ),
                                                shape = RoundedCornerShape(16.dp),
                                                backgroundColor = if (isFolderSelected) colors.primary.copy(alpha = 0.22f)
                                                    else colors.surfaceGlass.copy(alpha = 0.85f),
                                                border = if (isFolderSelected) colors.glowBorder else colors.glassBorder
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        modifier = Modifier.weight(1f),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        if (isSelectionMode) {
                                                            Checkbox(
                                                                checked = isFolderSelected,
                                                                onCheckedChange = {
                                                                    selectedFolderNames = if (isFolderSelected) {
                                                                        selectedFolderNames - folderName
                                                                    } else {
                                                                        selectedFolderNames + folderName
                                                                    }
                                                                },
                                                                colors = CheckboxDefaults.colors(
                                                                    checkedColor = colors.accentCyan,
                                                                    uncheckedColor = colors.textSecondary,
                                                                    checkmarkColor = Color.Black
                                                                ),
                                                                modifier = Modifier.padding(end = 4.dp)
                                                            )
                                                        }

                                                        Box(
                                                            modifier = Modifier
                                                                .size(28.dp)
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .background(colors.accentCyan.copy(alpha = 0.2f)),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Folder,
                                                                contentDescription = null,
                                                                tint = colors.accentCyan,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.width(10.dp))
                                                        Text(
                                                            text = folderName,
                                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                color = colors.textPrimary,
                                                                fontSize = 13.5.sp
                                                            ),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Box(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(6.dp))
                                                                .background(colors.accentCyan.copy(alpha = 0.12f))
                                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                                        ) {
                                                            Text(
                                                                text = "${folderTrackList.size}",
                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    color = colors.accentCyan,
                                                                    fontSize = 10.sp
                                                                )
                                                            )
                                                        }
                                                    }

                                                    // Collapse / Expand Smoothly Rotating Chevron
                                                    IconButton(
                                                        onClick = {
                                                            collapsedFolders = if (isCollapsed) {
                                                                collapsedFolders - folderName
                                                            } else {
                                                                collapsedFolders + folderName
                                                            }
                                                        },
                                                        modifier = Modifier.size(48.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.KeyboardArrowDown,
                                                            contentDescription = if (isCollapsed) strings.expandLabel else strings.collapseLabel,
                                                            tint = colors.textSecondary,
                                                            modifier = Modifier
                                                                .size(20.dp)
                                                                .graphicsLayer { rotationZ = arrowRotation }
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // Folder Accordion Container: Smoothly pushes down items below via animateContentSize + AnimatedVisibility
                                        item(key = "folder_accordion_$folderName") {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .animateContentSize(
                                                        animationSpec = spring(
                                                            dampingRatio = 0.8f,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                            ) {
                                                AnimatedVisibility(
                                                    visible = !isCollapsed,
                                                    enter = expandVertically(
                                                        animationSpec = spring(
                                                            dampingRatio = 0.8f,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    ) + fadeIn(
                                                        animationSpec = spring(
                                                            dampingRatio = 0.8f,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    ),
                                                    exit = shrinkVertically(
                                                        animationSpec = spring(
                                                            dampingRatio = 0.8f,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    ) + fadeOut(
                                                        animationSpec = spring(
                                                            dampingRatio = 0.8f,
                                                            stiffness = Spring.StiffnessMediumLow
                                                        )
                                                    )
                                                ) {
                                                    Column(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        folderTrackList.forEachIndexed { idx, track ->
                                                            val isTrackSelected = selectedTrackIds.contains(track.id) || isFolderSelected
                                                            StaggeredFolderTrackReveal(
                                                                index = idx,
                                                                triggerKey = folderName to !isCollapsed
                                                            ) {
                                                                TrackListItem(
                                                                    track = track,
                                                                    isCurrent = track.id == currentTrack?.id,
                                                                    isPlaying = isPlaying && track.id == currentTrack?.id,
                                                                    strings = strings,
                                                                    onClick = { onTrackClick(track, allTracksGroupedQueue) },
                                                                    onEditTags = { onEditTags(track) },
                                                                    onDeleteTrack = { onDeleteTrack(track) },
                                                                    onAddToPlaylist = { onAddTrackToPlaylist(track) },
                                                                    onConvertToFlac = { onConvertToFlac(track) },
                                                                    onGenerateWhisperSrt = { onGenerateWhisperSrt(track) },
                                                                    showAdvancedTools = advancedModeEnabled,
                                                                    isSelectionMode = isSelectionMode,
                                                                    isSelected = isTrackSelected,
                                                                    onToggleSelect = {
                                                                        selectedTrackIds = if (selectedTrackIds.contains(track.id)) {
                                                                            selectedTrackIds - track.id
                                                                        } else {
                                                                            selectedTrackIds + track.id
                                                                        }
                                                                    },
                                                                    onLongPressSelect = {
                                                                        isSelectionMode = true
                                                                        selectedTrackIds = setOf(track.id)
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

                                    item(key = "library_footer_panel") {
                                        com.example.presentation.components.FooterPanel(
                                            strings = strings,
                                            onSupportClick = onOpenSupport,
                                            onContactsClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.CONTACTS) },
                                            onPrivacyPolicyClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.PRIVACY_POLICY) },
                                            onOfferTermsClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.OFFER_TERMS) },
                                            onTermsOfUseClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.TERMS_OF_USE) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                MainAppTab.PLAYLISTS -> {
                    if (selectedPlaylist != null) {
                        // Opened Playlist Detail Screen
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onClosePlaylist() }
                                        .padding(4.dp)
                                ) {
                                    Icon(Icons.Default.ArrowBack, contentDescription = strings.backLabel, tint = colors.accentCyan)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = selectedPlaylist.name,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.textPrimary
                                                )
                                            )
                                            if (selectedPlaylist.isSmart) {
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(colors.accentCyan.copy(alpha = 0.2f))
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Text(
                                                        text = strings.smartTagBadge,
                                                        fontSize = 9.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = colors.accentCyan
                                                    )
                                                }
                                            }
                                        }
                                        val subtitle = if (selectedPlaylist.isSmart) {
                                            val ruleStr = when (selectedPlaylist.smartType) {
                                                "genre" -> "${strings.smartByGenre}: ${selectedPlaylist.smartCriteria}"
                                                "play_count" -> "${strings.smartByPlayCount}: ≥ ${selectedPlaylist.smartCriteria}"
                                                "date_added" -> "${strings.smartByDateAdded}: ${selectedPlaylist.smartCriteria} ${strings.timeframeDays.lowercase()}"
                                                "favorites" -> strings.favorites
                                                else -> strings.smartPlaylists
                                            }
                                            "$ruleStr • ${strings.tracksCountFormat.format(playlistTracks.size)}"
                                        } else {
                                            strings.tracksCountFormat.format(playlistTracks.size)
                                        }
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary, fontSize = 11.sp)
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (selectedPlaylist.isSmart) {
                                        // Smart Playlist Badge
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(colors.accentCyan.copy(alpha = 0.15f))
                                                .border(1.dp, colors.accentCyan.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = colors.accentCyan, modifier = Modifier.size(13.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(strings.roomSmartBadge, color = colors.accentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    } else {
                                        // Add tracks button (regular playlists only)
                                        Button(
                                            onClick = onOpenAddTracksToPlaylistDialog,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentCyan),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.addTracks, color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    // Rename button
                                    IconButton(
                                        onClick = { onRenamePlaylist(selectedPlaylist) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = strings.renameLabel, tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                                    }

                                    // Delete playlist button
                                    IconButton(
                                        onClick = { onDeletePlaylist(selectedPlaylist.id) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = colors.accentPink, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            if (playlistTracks.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            if (selectedPlaylist.isSmart) Icons.Default.AutoAwesome else Icons.Default.QueueMusic,
                                            contentDescription = null,
                                            tint = if (selectedPlaylist.isSmart) colors.accentCyan else colors.textTertiary,
                                            modifier = Modifier.size(48.dp)
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(
                                            text = if (selectedPlaylist.isSmart) {
                                                strings.noTracksMatchingRule
                                            } else {
                                                strings.noTracksInPlaylist
                                            },
                                            color = colors.textSecondary,
                                            fontSize = 14.sp
                                        )
                                        if (!selectedPlaylist.isSmart) {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Button(
                                                onClick = onOpenAddTracksToPlaylistDialog,
                                                shape = RoundedCornerShape(12.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.accentCyan)
                                            ) {
                                                Text(strings.addTracks, color = Color.Black, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .harmonyOverscrollStretch(glowColor = colors.accentCyan),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 168.dp)
                                ) {
                                    items(playlistTracks, key = { it.id }) { track ->
                                        TrackListItem(
                                            track = track,
                                            isCurrent = track.id == currentTrack?.id,
                                            isPlaying = isPlaying && track.id == currentTrack?.id,
                                            strings = strings,
                                            onClick = { onTrackClick(track, playlistTracks) },
                                            onEditTags = { onEditTags(track) },
                                            onDeleteTrack = { onRemoveTrackFromPlaylist(selectedPlaylist.id, track.id) },
                                            onAddToPlaylist = { onAddTrackToPlaylist(track) },
                                            onConvertToFlac = { onConvertToFlac(track) },
                                            onGenerateWhisperSrt = { onGenerateWhisperSrt(track) },
                                            showAdvancedTools = advancedModeEnabled,
                                            deleteLabel = strings.removeFromPlaylist
                                        )
                                    }
                                    item {
                                        com.example.presentation.components.FooterPanel(
                                            strings = strings,
                                            onSupportClick = onOpenSupport,
                                            onContactsClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.CONTACTS) },
                                            onPrivacyPolicyClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.PRIVACY_POLICY) },
                                            onOfferTermsClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.OFFER_TERMS) },
                                            onTermsOfUseClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.TERMS_OF_USE) }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Playlists List
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.playlists,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = colors.textPrimary
                                    )
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = onCreateSmartPlaylist,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, colors.accentCyan),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = colors.accentCyan, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.smartPlaylists, color = colors.accentCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }

                                    Button(
                                        onClick = onCreatePlaylist,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = colors.accentCyan),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(strings.createPlaylist, color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            if (playlists.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Default.QueueMusic, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(48.dp))
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Text(strings.noPlaylistsCreated, color = colors.textSecondary, fontSize = 14.sp)
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Button(
                                            onClick = onCreatePlaylist,
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = colors.accentCyan)
                                        ) {
                                            Text(strings.createPlaylist, color = Color.Black, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .harmonyOverscrollStretch(glowColor = colors.accentCyan),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(bottom = 168.dp)
                                ) {
                                    items(playlists, key = { it.id }) { pl ->
                                        LiquidGlassCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(28.dp),
                                            border = if (pl.isSmart) BorderStroke(1.dp, colors.accentCyan.copy(alpha = 0.5f)) else colors.glowBorder,
                                            backgroundColor = colors.surfaceGlass,
                                            onClick = { onOpenPlaylist(pl) }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(46.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(
                                                            if (pl.isSmart) colors.accentCyan.copy(alpha = 0.2f)
                                                            else colors.accentViolet.copy(alpha = 0.2f)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        if (pl.isSmart) Icons.Default.AutoAwesome else Icons.Default.QueueMusic,
                                                        contentDescription = null,
                                                        tint = if (pl.isSmart) colors.accentCyan else colors.accentViolet
                                                    )
                                                }

                                                Spacer(modifier = Modifier.width(12.dp))

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = pl.name,
                                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                color = colors.textPrimary
                                                            ),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (pl.isSmart) {
                                                            Spacer(modifier = Modifier.width(6.dp))
                                                            Box(
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(6.dp))
                                                                    .background(colors.accentCyan.copy(alpha = 0.2f))
                                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                            ) {
                                                                Text(
                                                                    text = strings.smartTagBadge,
                                                                    fontSize = 8.sp,
                                                                    fontWeight = FontWeight.Black,
                                                                    color = colors.accentCyan
                                                                )
                                                            }
                                                        }
                                                    }
                                                    val subtitle = if (pl.isSmart) {
                                                        val ruleStr = when (pl.smartType) {
                                                            "genre" -> "${strings.smartByGenre}: ${pl.smartCriteria}"
                                                            "play_count" -> "${strings.smartByPlayCount}: ≥ ${pl.smartCriteria}"
                                                            "date_added" -> "${strings.smartByDateAdded}: ${pl.smartCriteria} ${strings.timeframeDays.lowercase()}"
                                                            "favorites" -> strings.favorites
                                                            else -> strings.smartPlaylists
                                                        }
                                                        "$ruleStr • ${strings.tracksCountFormat.format(pl.trackCount)}"
                                                    } else {
                                                        strings.tracksCountFormat.format(pl.trackCount)
                                                    }
                                                    Text(
                                                        text = subtitle,
                                                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                                                    )
                                                }

                                                IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = colors.textTertiary)
                                                }
                                            }
                                        }
                                    }
                                    item {
                                        com.example.presentation.components.FooterPanel(
                                            strings = strings,
                                            onSupportClick = onOpenSupport,
                                            onContactsClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.CONTACTS) },
                                            onPrivacyPolicyClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.PRIVACY_POLICY) },
                                            onOfferTermsClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.OFFER_TERMS) },
                                            onTermsOfUseClick = { onOpenLegal(com.example.presentation.screens.LegalDialogType.TERMS_OF_USE) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                MainAppTab.EQUALIZER_SETTINGS -> {
                    // Handled via onOpenEqualizerTab callback
                }
            }
        }
    }

    if (showBulkAddToPlaylistDialog) {
        val context = LocalContext.current
        val trackIdsToAdd = effectiveSelectedTrackIds.toList()
        BulkAddToPlaylistDialog(
            playlists = playlists,
            totalTracksCount = trackIdsToAdd.size,
            strings = strings,
            onDismiss = { showBulkAddToPlaylistDialog = false },
            onAddToPlaylist = { playlistId ->
                onBulkAddTracksToPlaylist(playlistId, trackIdsToAdd)
                android.widget.Toast.makeText(
                    context,
                    strings.addedTracksToPlaylist.format(trackIdsToAdd.size),
                    android.widget.Toast.LENGTH_SHORT
                ).show()
                // Reset selection mode
                isSelectionMode = false
                selectedTrackIds = emptySet()
                selectedFolderNames = emptySet()
            },
            onCreateNewPlaylist = {
                onCreatePlaylist()
            }
        )
    }
}

@Composable
fun EmptyLibraryState(
    strings: AppStrings,
    colors: com.example.presentation.theme.LiquidColors,
    onScanMedia: () -> Unit,
    onPickFolder: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.MusicOff,
                contentDescription = null,
                tint = colors.textTertiary,
                modifier = Modifier.size(54.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.noTracksFound,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = strings.scanStoragePrompt,
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                modifier = Modifier.padding(horizontal = 24.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onScanMedia,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accentCyan)
                ) {
                    Text(strings.scanMedia, color = Color.Black, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onPickFolder,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(strings.scanFolder, color = colors.accentCyan)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackListItem(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    strings: AppStrings,
    onClick: () -> Unit,
    onEditTags: () -> Unit,
    onDeleteTrack: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onConvertToFlac: () -> Unit = {},
    onGenerateWhisperSrt: () -> Unit = {},
    showAdvancedTools: Boolean = true,
    deleteLabel: String = strings.deleteTrackPermanent,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onLongPressSelect: () -> Unit = {}
) {
    val context = LocalContext.current
    val colors = LocalLiquidColors.current
    val culturalStyle = LocalCulturalStyle.current
    var showMenu by remember { mutableStateOf(false) }

    val rushnykActive = isCurrent && !isSelected && culturalStyle.currentTrackBorder != null
    val cardBorder = when {
        isSelected -> colors.glowBorder
        rushnykActive -> culturalStyle.currentTrackBorder!!
        isCurrent -> colors.glowBorder
        else -> colors.glassBorder
    }
    val cardBackground = when {
        isSelected -> colors.primary.copy(alpha = 0.22f)
        rushnykActive -> culturalStyle.primaryAccent.copy(alpha = 0.14f)
        isCurrent -> colors.primary.copy(alpha = 0.14f)
        else -> colors.surfaceGlass
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .harmonyElasticPress()
            .testTag("track_item_${track.id}")
            .combinedClickable(
                onClick = {
                    if (isSelectionMode) {
                        onToggleSelect()
                    } else {
                        onClick()
                    }
                },
                onLongClick = {
                    if (isSelectionMode) {
                        onToggleSelect()
                    } else {
                        onLongPressSelect()
                    }
                }
            ),
        shape = RoundedCornerShape(24.dp),
        elevation = 0.dp,
        backgroundColor = cardBackground,
        border = cardBorder
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = colors.primary,
                        uncheckedColor = colors.textSecondary,
                        checkmarkColor = Color.White
                    ),
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            // Artwork Thumbnail
            CoverArtwork(
                track = track,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp)),
                shape = RoundedCornerShape(16.dp),
                elevation = 0.dp,
                isPlaying = false
            )

            Spacer(modifier = Modifier.width(16.dp))

            // Title, Artist, and Folder Tag
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (isCurrent) colors.primary else colors.textPrimary,
                            fontSize = 15.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (track.format == "FLAC" || track.format == "WAV" || track.format == "CUE") {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.secondary.copy(alpha = 0.24f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(track.format, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = colors.secondary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${track.artist} • ${track.album}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontSize = 12.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (track.folderName.isNotBlank() && track.folderName != "Music") {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "[${track.folderName}]",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.textTertiary,
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            // Options menu button (strict 48dp accessible target)
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = strings.moreOptionsLabel,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(strings.addToPlaylist) },
                        leadingIcon = { Icon(Icons.Default.PlaylistAdd, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onAddToPlaylist()
                        }
                    )
                    if (showAdvancedTools) {
                        DropdownMenuItem(
                            text = { Text(strings.convertAudio) },
                            leadingIcon = { Icon(Icons.Default.AudioFile, contentDescription = null, tint = colors.accentCyan) },
                            onClick = {
                                showMenu = false
                                onConvertToFlac()
                            }
                        )
                        if (!track.isRadioStream) {
                            DropdownMenuItem(
                                text = { Text(strings.generateWhisperSrtTitle) },
                                leadingIcon = { Icon(Icons.Default.Subtitles, contentDescription = null, tint = colors.primary) },
                                onClick = {
                                    showMenu = false
                                    onGenerateWhisperSrt()
                                }
                            )
                        }
                    }
                    DropdownMenuItem(
                        text = { Text(strings.share) },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            AudioShareUtils.shareTrack(context, track, strings.shareAudio, strings)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(strings.tagEditor) },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                        onClick = {
                            showMenu = false
                            onEditTags()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(deleteLabel, color = colors.accentPink) },
                        leadingIcon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = colors.accentPink) },
                        onClick = {
                            showMenu = false
                            onDeleteTrack()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StaggeredFolderTrackReveal(
    index: Int,
    triggerKey: Any?,
    content: @Composable () -> Unit
) {
    if (index > 8) {
        content()
        return
    }
    val alphaAnim = remember(triggerKey) { Animatable(0f) }
    val offsetAnim = remember(triggerKey) { Animatable(28f) }

    LaunchedEffect(triggerKey) {
        delay(index * 28L)
        launch {
            alphaAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.8f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        offsetAnim.animateTo(
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = 0.8f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    Box(
        modifier = Modifier.graphicsLayer {
            alpha = alphaAnim.value
            translationY = offsetAnim.value
        }
    ) {
        content()
    }
}
