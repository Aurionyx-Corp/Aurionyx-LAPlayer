package com.example.presentation.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.RepeatMode
import com.example.domain.model.Track
import com.example.domain.model.UiStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.performance.LocalPerformanceProfile
import com.example.presentation.components.MorphingPlayPauseIcon
import com.example.presentation.components.harmonyElasticPress
import com.example.presentation.localization.AppStrings
import com.example.presentation.viewmodel.PlayerUiState
import com.example.presentation.viewmodel.PlayerViewModel
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.roundToInt

// Huawei Music / HarmonyOS 7 Spatial Charcoal & Frosted Glass Palette (zero neon)
private val SpatialCharcoalBg = Color(0xFF0A0B0E)
private val SpatialSurfaceGlass = Color(0x94161922)
private val SpatialSurfaceGlassSoft = Color(0x6E1A1E28)
private val SpatialSurfaceInner = Color(0xFF1F232E)
private val SpatialFrostedBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
private val SpatialPearlWhite = Color(0xFFF4F6FA)
private val SpatialSilverMuted = Color(0xFFA7B0BE)
private val SpatialSilverDim = Color(0xFF727B89)
private val SpatialSlateAccent = Color(0xFF8FAEC8)
private val SpatialSandAccent = Color(0xFFD6C29F)

private enum class SpatialTab {
    LIBRARY,
    PLAYER,
    QUEUE,
    EQUALIZER,
    SETTINGS
}

private enum class SpatialLibraryFilter {
    TRACKS,
    ALBUMS,
    ARTISTS,
    FOLDERS
}

/**
 * HarmonyOS 7 "Spatial" Audio Mode (Huawei Music aesthetic) for LAPlayer 3.0.
 *
 * Replaces the legacy AIMP mode while keeping seamless UiStyle compatibility:
 * - Deep charcoal/black atmospheric canvas with softly blurred album art glow
 * - Translucent, rounded (28dp) spatial glass cards with hairline borders (no harsh neon)
 * - Top navigation: Library, Player, Queue, Equalizer, Settings (+ Liquid Glass toggle)
 * - Center Player: Large rounded album art with multi-layer drop shadow
 * - Bottom Deck: Sleek minimal progress bar + large pill-shaped Play/Pause button
 * - Dedicated Queue tab & smooth curved 10-band Equalizer graph
 */
@Composable
fun AimpClassicScreen(
    viewModel: PlayerViewModel,
    strings: AppStrings,
    onOpenEqualizer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val perfProfile = LocalPerformanceProfile.current
    val currentTrack = uiState.currentTrack

    var currentTab by remember { mutableStateOf(SpatialTab.PLAYER) }
    var libraryFilter by remember { mutableStateOf(SpatialLibraryFilter.TRACKS) }

    BackHandler(enabled = currentTab != SpatialTab.PLAYER) {
        currentTab = SpatialTab.PLAYER
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SpatialCharcoalBg)
    ) {
        // Subtle Ambient Album Art Aura behind charcoal glass
        val auraArtRes = currentTrack?.albumArtRes
        if (auraArtRes != null) {
            Image(
                painter = painterResource(id = auraArtRes),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(perfProfile.backdropBlurDp)
                    .alpha(0.24f)
            )
        } else if (!currentTrack?.albumArtUri.isNullOrBlank()) {
            AsyncImage(
                model = currentTrack?.albumArtUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(perfProfile.backdropBlurDp)
                    .alpha(0.24f)
            )
        }

        // Deep Charcoal Atmospheric Scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xC80A0B0E),
                            Color(0xD80B0D12),
                            Color(0xF208090C)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Elegant Navigation (Library, Player, Queue, Equalizer, Settings + Mode Switch)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(SpatialSurfaceGlassSoft)
                        .border(SpatialFrostedBorder, RoundedCornerShape(24.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val navItems = listOf(
                        SpatialTab.LIBRARY to strings.aimpMyMusic,
                        SpatialTab.PLAYER to strings.aimpMainScreen,
                        SpatialTab.QUEUE to strings.queue,
                        SpatialTab.EQUALIZER to strings.equalizer,
                        SpatialTab.SETTINGS to strings.settings
                    )
                    navItems.forEach { (tab, label) ->
                        val isSelected = currentTab == tab
                        val interaction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .harmonyElasticPress(interactionSource = interaction, pressedScale = 0.95f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(
                                    if (isSelected) Color.White.copy(alpha = 0.14f) else Color.Transparent
                                )
                                .border(
                                    width = if (isSelected) 1.dp else 0.dp,
                                    color = if (isSelected) Color.White.copy(alpha = 0.22f) else Color.Transparent,
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null
                                ) { currentTab = tab }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                                .testTag("spatial_nav_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) SpatialPearlWhite else SpatialSilverMuted,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Mode Switch back to Liquid Glass
                val switchInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = { viewModel.setUiStyle(UiStyle.LIQUID_GLASS) },
                    interactionSource = switchInteraction,
                    modifier = Modifier
                        .size(48.dp)
                        .harmonyElasticPress(interactionSource = switchInteraction, pressedScale = 0.95f)
                        .clip(CircleShape)
                        .background(SpatialSurfaceGlass)
                        .border(SpatialFrostedBorder, CircleShape)
                        .testTag("switch_to_liquid_glass_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = strings.aimpLiquidGlassMode,
                        tint = SpatialPearlWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Tab Content with HarmonyOS 7 Spring Slide + Fade Transition
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    val forward = targetState.ordinal >= initialState.ordinal
                    val slideSpec = spring<IntOffset>(
                        dampingRatio = 0.8f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                    val fadeSpec = spring<Float>(
                        dampingRatio = 0.8f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                    (slideInHorizontally(
                        initialOffsetX = { if (forward) it / 3 else -it / 3 },
                        animationSpec = slideSpec
                    ) + fadeIn(fadeSpec)) togetherWith (slideOutHorizontally(
                        targetOffsetX = { if (forward) -it / 4 else it / 4 },
                        animationSpec = slideSpec
                    ) + fadeOut(fadeSpec))
                },
                label = "spatial_tab_transition",
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { tab ->
                when (tab) {
                    SpatialTab.PLAYER -> {
                        SpatialPlayerView(
                            uiState = uiState,
                            playbackPositionMsFlow = viewModel.playbackPositionMsFlow,
                            strings = strings,
                            onPlayPause = { viewModel.togglePlayPause() },
                            onNext = { viewModel.playNext() },
                            onPrevious = { viewModel.playPrevious() },
                            onSeek = { viewModel.seekTo(it) },
                            onToggleShuffle = { viewModel.toggleShuffle() },
                            onToggleRepeat = { viewModel.toggleRepeat() },
                            onOpenQueue = { currentTab = SpatialTab.QUEUE },
                            onOpenEqualizer = { currentTab = SpatialTab.EQUALIZER }
                        )
                    }

                    SpatialTab.LIBRARY -> {
                        SpatialLibraryView(
                            tracks = allTracks,
                            currentTrack = currentTrack,
                            filter = libraryFilter,
                            onFilterChange = { libraryFilter = it },
                            onTrackClick = { track, queue ->
                                viewModel.playTrack(track, queue)
                                currentTab = SpatialTab.PLAYER
                            },
                            onScan = { viewModel.scanLocalMedia() },
                            strings = strings
                        )
                    }

                    SpatialTab.QUEUE -> {
                        SpatialQueueView(
                            uiState = uiState,
                            strings = strings,
                            onSelectTrack = { track ->
                                val q = uiState.queue.ifEmpty { allTracks }
                                viewModel.playTrack(track, q)
                            },
                            onToggleShuffle = { viewModel.toggleShuffle() },
                            onToggleRepeat = { viewModel.toggleRepeat() }
                        )
                    }

                    SpatialTab.EQUALIZER -> {
                        SpatialEqualizerView(
                            uiState = uiState,
                            strings = strings,
                            onSelectPreset = { viewModel.setEqualizerPreset(it) },
                            onBandPairGainChange = { bandIdx, gainDb ->
                                viewModel.setEqualizerBandGain(bandIdx, gainDb)
                            },
                            onToggleLimiter = { viewModel.setLimiterEnabled(it) },
                            onToggleExciter = { viewModel.setHarmonicExciterEnabled(it) },
                            onToggleWidener = { viewModel.setStereoWidenerEnabled(it) },
                            onOpenFullEqualizer = onOpenEqualizer
                        )
                    }

                    SpatialTab.SETTINGS -> {
                        SpatialSettingsView(
                            uiState = uiState,
                            strings = strings,
                            onSwitchToLiquidGlass = { viewModel.setUiStyle(UiStyle.LIQUID_GLASS) },
                            onToggleLimiter = { viewModel.setLimiterEnabled(it) },
                            onToggleExciter = { viewModel.setHarmonicExciterEnabled(it) },
                            onToggleWidener = { viewModel.setStereoWidenerEnabled(it) },
                            onToggleReplayGain = { viewModel.setReplayGain(it) },
                            onToggleClarity = { viewModel.toggleClarityMode(it) },
                            onToggleAutoCovers = { viewModel.toggleAutoDownloadCovers(it) },
                            onScanMedia = { viewModel.scanLocalMedia() },
                            onDownloadWhisperModel = { viewModel.downloadWhisperModel() },
                            onImportWhisperModel = { viewModel.importWhisperModel(it) },
                            onDeleteWhisperModel = { viewModel.deleteWhisperModel() },
                            onToggleTranslationPack = { viewModel.toggleTranslationLanguagePack(it) },
                            onTypewriterAnimationChange = { viewModel.setTypewriterAnimationEnabled(it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SpatialGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    containerColor: Color = SpatialSurfaceGlass,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.35f),
                spotColor = Color.Black.copy(alpha = 0.55f)
            )
            .clip(shape)
            .background(containerColor)
            .border(
                border = SpatialFrostedBorder,
                shape = shape
            ),
        content = content
    )
}

@Composable
private fun SpatialPlayerView(
    uiState: PlayerUiState,
    playbackPositionMsFlow: StateFlow<Long>? = null,
    strings: AppStrings,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenEqualizer: () -> Unit
) {
    val currentTrack = uiState.currentTrack
    val isPlaying = uiState.isPlaying

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 580.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.weight(0.25f))

        // Center: Large Rounded Album Art with Soft Spatial Drop Shadow
        Box(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .widthIn(max = 340.dp)
                .aspectRatio(1f)
                .shadow(
                    elevation = 28.dp,
                    shape = RoundedCornerShape(30.dp),
                    ambientColor = Color.Black.copy(alpha = 0.55f),
                    spotColor = Color.Black.copy(alpha = 0.78f)
                )
                .clip(RoundedCornerShape(32.dp))
                .background(SpatialSurfaceInner)
                .border(
                    BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    RoundedCornerShape(32.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            val mainArtRes = currentTrack?.albumArtRes
            when {
                mainArtRes != null -> {
                    Image(
                        painter = painterResource(id = mainArtRes),
                        contentDescription = strings.albumArtLabel,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                !currentTrack?.albumArtUri.isNullOrBlank() -> {
                    AsyncImage(
                        model = currentTrack?.albumArtUri,
                        contentDescription = strings.albumArtLabel,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Image(
                        painter = painterResource(id = com.example.R.drawable.ic_liquid_audio_logo),
                        contentDescription = strings.albumArtLabel,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.25f))

        // Track Title, Artist & Subtle Audio Badge
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = currentTrack?.title ?: strings.nowPlaying,
                color = SpatialPearlWhite,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = currentTrack?.artist ?: "LAPlayer",
                color = SpatialSilverMuted,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            val format = currentTrack?.format?.uppercase(Locale.US) ?: "AUDIO"
            val sampleRateKhz = (currentTrack?.sampleRate ?: 44100) / 1000f
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(SpatialFrostedBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$format • ${String.format(Locale.US, "%.1f", sampleRateKhz)} kHz",
                        color = SpatialSilverMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                // Quick Equalizer & Queue chips
                val eqInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .harmonyElasticPress(interactionSource = eqInteraction, pressedScale = 0.95f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(SpatialFrostedBorder, RoundedCornerShape(16.dp))
                        .clickable(interactionSource = eqInteraction, indication = null, onClick = onOpenEqualizer)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.GraphicEq, contentDescription = strings.equalizer, tint = SpatialSlateAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.equalizer, color = SpatialSilverMuted, fontSize = 12.sp)
                    }
                }

                val qInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .harmonyElasticPress(interactionSource = qInteraction, pressedScale = 0.95f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.07f))
                        .border(SpatialFrostedBorder, RoundedCornerShape(16.dp))
                        .clickable(interactionSource = qInteraction, indication = null, onClick = onOpenQueue)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.QueueMusic, contentDescription = strings.queue, tint = SpatialSlateAccent, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("${uiState.queue.size}", color = SpatialSilverMuted, fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Bottom: Sleek Minimal Progress Bar & Large Pill-Shaped Play/Pause Deck
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            SpatialPlayerProgressBar(
                durationMs = uiState.durationMs,
                fallbackPositionMs = uiState.currentPositionMs,
                playbackPositionMsFlow = playbackPositionMsFlow,
                onSeek = onSeek
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val shuffleInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onToggleShuffle,
                    interactionSource = shuffleInteraction,
                    modifier = Modifier
                        .size(48.dp)
                        .harmonyElasticPress(interactionSource = shuffleInteraction, pressedScale = 0.95f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Shuffle,
                        contentDescription = strings.shuffleLabel,
                        tint = if (uiState.isShuffle) SpatialPearlWhite else SpatialSilverDim,
                        modifier = Modifier.size(21.dp)
                    )
                }

                val prevInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onPrevious,
                    interactionSource = prevInteraction,
                    modifier = Modifier
                        .size(56.dp)
                        .harmonyElasticPress(interactionSource = prevInteraction, pressedScale = 0.95f)
                        .clip(CircleShape)
                        .background(SpatialSurfaceGlass)
                        .border(SpatialFrostedBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = strings.previousLabel,
                        tint = SpatialPearlWhite,
                        modifier = Modifier.size(26.dp)
                    )
                }

                // Large Pill-Shaped Play/Pause Button (Huawei Music / HarmonyOS 7)
                val playInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .width(128.dp)
                        .height(56.dp)
                        .harmonyElasticPress(interactionSource = playInteraction, pressedScale = 0.95f)
                        .shadow(
                            elevation = 16.dp,
                            shape = RoundedCornerShape(28.dp),
                            ambientColor = Color.White.copy(alpha = 0.12f),
                            spotColor = Color.Black.copy(alpha = 0.55f)
                        )
                        .clip(RoundedCornerShape(28.dp))
                        .background(SpatialPearlWhite)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = null,
                            onClick = onPlayPause
                        )
                        .testTag("aimp_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    MorphingPlayPauseIcon(
                        isPlaying = isPlaying,
                        tint = SpatialCharcoalBg,
                        contentDescription = if (isPlaying) strings.pauseLabel else strings.playLabel,
                        modifier = Modifier.size(30.dp)
                    )
                }

                val nextInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onNext,
                    interactionSource = nextInteraction,
                    modifier = Modifier
                        .size(56.dp)
                        .harmonyElasticPress(interactionSource = nextInteraction, pressedScale = 0.95f)
                        .clip(CircleShape)
                        .background(SpatialSurfaceGlass)
                        .border(SpatialFrostedBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = strings.nextLabel,
                        tint = SpatialPearlWhite,
                        modifier = Modifier.size(26.dp)
                    )
                }

                val repeatInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onToggleRepeat,
                    interactionSource = repeatInteraction,
                    modifier = Modifier
                        .size(48.dp)
                        .harmonyElasticPress(interactionSource = repeatInteraction, pressedScale = 0.95f)
                ) {
                    val tint = if (uiState.repeatMode != RepeatMode.OFF) SpatialPearlWhite else SpatialSilverDim
                    val icon = if (uiState.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat
                    Icon(
                        imageVector = icon,
                        contentDescription = strings.repeatLabel,
                        tint = tint,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpatialLibraryView(
    tracks: List<Track>,
    currentTrack: Track?,
    filter: SpatialLibraryFilter,
    onFilterChange: (SpatialLibraryFilter) -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onScan: () -> Unit,
    strings: AppStrings
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredTracks = remember(tracks, searchQuery) {
        if (searchQuery.isBlank()) tracks
        else tracks.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true) ||
                it.album.contains(searchQuery, ignoreCase = true) ||
                it.folderName.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        // Spatial Search Bar + Scan Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchPlaceholder, color = SpatialSilverDim, fontSize = 13.5.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SpatialSilverMuted, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SpatialSurfaceGlass,
                    unfocusedContainerColor = SpatialSurfaceGlassSoft,
                    focusedTextColor = SpatialPearlWhite,
                    unfocusedTextColor = SpatialPearlWhite,
                    focusedBorderColor = Color.White.copy(alpha = 0.24f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.10f)
                ),
                modifier = Modifier.weight(1f)
            )

            val scanInteraction = remember { MutableInteractionSource() }
            IconButton(
                onClick = onScan,
                interactionSource = scanInteraction,
                modifier = Modifier
                    .size(48.dp)
                    .harmonyElasticPress(interactionSource = scanInteraction, pressedScale = 0.95f)
                    .clip(CircleShape)
                    .background(SpatialSurfaceGlass)
                    .border(SpatialFrostedBorder, CircleShape)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = strings.scanMedia, tint = SpatialPearlWhite, modifier = Modifier.size(21.dp))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Filter Pills
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val filters = listOf(
                SpatialLibraryFilter.TRACKS to strings.tracks,
                SpatialLibraryFilter.ALBUMS to strings.albums,
                SpatialLibraryFilter.ARTISTS to strings.artists,
                SpatialLibraryFilter.FOLDERS to strings.folders
            )
            items(filters) { (f, title) ->
                val selected = filter == f
                FilterChip(
                    selected = selected,
                    onClick = { onFilterChange(f) },
                    label = {
                        Text(
                            text = title,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SpatialPearlWhite,
                        selectedLabelColor = SpatialCharcoalBg,
                        containerColor = SpatialSurfaceGlassSoft,
                        labelColor = SpatialSilverMuted
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = Color.White.copy(alpha = 0.10f),
                        selectedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredTracks.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                SpatialGlassCard(modifier = Modifier.padding(24.dp)) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = SpatialSilverMuted, modifier = Modifier.size(44.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(strings.noTracksFound, color = SpatialPearlWhite, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onScan,
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SpatialPearlWhite, contentColor = SpatialCharcoalBg),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.scanMedia, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            when (filter) {
                SpatialLibraryFilter.TRACKS -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(filteredTracks, key = { _, t -> t.id }) { _, track ->
                            val isActive = track.id == currentTrack?.id
                            SpatialTrackRow(
                                track = track,
                                isActive = isActive,
                                onClick = { onTrackClick(track, filteredTracks) }
                            )
                        }
                    }
                }

                SpatialLibraryFilter.ALBUMS -> {
                    val albums = remember(filteredTracks) { filteredTracks.groupBy { it.album }.toList() }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(albums) { (albumName, albumTracks) ->
                            val first = albumTracks.firstOrNull()
                            val interaction = remember { MutableInteractionSource() }
                            SpatialGlassCard(
                                cornerRadius = 24.dp,
                                modifier = Modifier
                                    .harmonyElasticPress(interactionSource = interaction, pressedScale = 0.95f)
                                    .clickable(interactionSource = interaction, indication = null) {
                                        first?.let { onTrackClick(it, albumTracks) }
                                    }
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(SpatialSurfaceInner),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!first?.albumArtUri.isNullOrBlank()) {
                                            AsyncImage(
                                                model = first?.albumArtUri,
                                                contentDescription = albumName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Icon(Icons.Default.Album, contentDescription = null, tint = SpatialSlateAccent, modifier = Modifier.size(38.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(albumName, color = SpatialPearlWhite, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(strings.tracksCountFormat.format(albumTracks.size), color = SpatialSilverMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                SpatialLibraryFilter.ARTISTS -> {
                    val artists = remember(filteredTracks) { filteredTracks.groupBy { it.artist }.toList() }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(artists) { (artistName, artistTracks) ->
                            SpatialGroupRow(
                                icon = Icons.Default.Person,
                                title = artistName,
                                subtitle = strings.tracksCountFormat.format(artistTracks.size),
                                onClick = { artistTracks.firstOrNull()?.let { onTrackClick(it, artistTracks) } }
                            )
                        }
                    }
                }

                SpatialLibraryFilter.FOLDERS -> {
                    val folders = remember(filteredTracks) { filteredTracks.groupBy { it.folderName }.toList() }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(folders) { (folderName, folderTracks) ->
                            SpatialGroupRow(
                                icon = Icons.Default.Folder,
                                title = folderName,
                                subtitle = strings.tracksCountFormat.format(folderTracks.size),
                                onClick = { folderTracks.firstOrNull()?.let { onTrackClick(it, folderTracks) } }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpatialTrackRow(
    track: Track,
    isActive: Boolean,
    trailingBadge: String? = null,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    SpatialGlassCard(
        cornerRadius = 24.dp,
        containerColor = if (isActive) Color(0xB8232836) else SpatialSurfaceGlassSoft,
        modifier = Modifier
            .fillMaxWidth()
            .harmonyElasticPress(interactionSource = interaction, pressedScale = 0.95f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SpatialSurfaceInner),
                contentAlignment = Alignment.Center
            ) {
                if (!track.albumArtUri.isNullOrBlank()) {
                    AsyncImage(
                        model = track.albumArtUri,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = com.example.R.drawable.ic_liquid_audio_logo),
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = SpatialPearlWhite,
                    fontSize = 14.5.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${track.artist} • ${track.format.uppercase(Locale.US)}",
                    color = SpatialSilverMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = trailingBadge ?: formatTime(track.durationMs),
                color = if (isActive) SpatialSlateAccent else SpatialSilverDim,
                fontSize = 12.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun SpatialGroupRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    SpatialGlassCard(
        cornerRadius = 24.dp,
        containerColor = SpatialSurfaceGlassSoft,
        modifier = Modifier
            .fillMaxWidth()
            .harmonyElasticPress(interactionSource = interaction, pressedScale = 0.95f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SpatialSurfaceInner),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = SpatialSlateAccent, modifier = Modifier.size(24.dp))
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = SpatialPearlWhite, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = SpatialSilverMuted, fontSize = 12.sp)
            }
        }
    }
}

/**
 * Clean Queue Tab (HarmonyOS 7 Spatial Style):
 * Shows highlighted current track, Shuffle/Repeat pills, and interactive track queue.
 */
@Composable
private fun SpatialQueueView(
    uiState: PlayerUiState,
    strings: AppStrings,
    onSelectTrack: (Track) -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit
) {
    val queue = uiState.queue
    val currentId = uiState.currentTrack?.id

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("spatial_queue_view")
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        SpatialGlassCard(
            cornerRadius = 24.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = strings.queue,
                        color = SpatialPearlWhite,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.tracksCountFormat.format(queue.size),
                        color = SpatialSilverMuted,
                        fontSize = 12.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = onToggleShuffle,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (uiState.isShuffle) SpatialPearlWhite else Color.White.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            Icons.Default.Shuffle,
                            contentDescription = strings.shuffleLabel,
                            tint = if (uiState.isShuffle) SpatialCharcoalBg else SpatialSilverMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleRepeat,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (uiState.repeatMode != RepeatMode.OFF) SpatialPearlWhite else Color.White.copy(alpha = 0.08f))
                    ) {
                        Icon(
                            imageVector = if (uiState.repeatMode == RepeatMode.ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                            contentDescription = strings.repeatLabel,
                            tint = if (uiState.repeatMode != RepeatMode.OFF) SpatialCharcoalBg else SpatialSilverMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (queue.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(strings.noTracksFound, color = SpatialSilverMuted, fontSize = 14.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(queue, key = { idx, t -> "${t.id}_$idx" }) { idx, track ->
                    val isCurrent = idx == uiState.queueIndex || track.id == currentId
                    SpatialTrackRow(
                        track = track,
                        isActive = isCurrent,
                        trailingBadge = if (isCurrent) strings.nowPlaying else "${idx + 1}",
                        onClick = { onSelectTrack(track) }
                    )
                }
            }
        }
    }
}

/**
 * Curved 10-Band Equalizer Tab (Huawei Music / HarmonyOS 7 Spatial Style):
 * Smooth interactive cubic Bézier curve across 10 bands mapped onto the 20-band engine gains.
 */
@Composable
private fun SpatialEqualizerView(
    uiState: PlayerUiState,
    strings: AppStrings,
    onSelectPreset: (String) -> Unit,
    onBandPairGainChange: (Int, Float) -> Unit,
    onToggleLimiter: (Boolean) -> Unit,
    onToggleExciter: (Boolean) -> Unit,
    onToggleWidener: (Boolean) -> Unit,
    onOpenFullEqualizer: () -> Unit
) {
    val freqLabels10 = com.example.domain.audio.EqualizerSpec.BAND_SHORT_LABELS
    var activeBandIndex by remember { mutableIntStateOf(-1) }

    val gains10 = remember(uiState.equalizerGains) {
        com.example.domain.audio.EqualizerSpec.resampleTo10Bands(uiState.equalizerGains)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("spatial_equalizer_view")
    ) {
        // Header + Preset title + Reset pill
        SpatialGlassCard(
            cornerRadius = 28.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.equalizer,
                            color = SpatialPearlWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = uiState.equalizerPreset,
                            color = SpatialSlateAccent,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    OutlinedButton(
                        onClick = { onSelectPreset("Flat") },
                        shape = RoundedCornerShape(20.dp),
                        border = SpatialFrostedBorder,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(strings.reset, color = SpatialPearlWhite, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Curved 10-Band Equalizer Graph
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(216.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF0E1016))
                        .border(SpatialFrostedBorder, RoundedCornerShape(24.dp))
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val bandWidth = size.width / 9f
                                    val bandIdx = (offset.x / bandWidth).roundToInt().coerceIn(0, 9)
                                    val db = ((1f - (offset.y / size.height)) * 30f - 15f).coerceIn(-15f, 15f)
                                    activeBandIndex = bandIdx
                                    onBandPairGainChange(bandIdx, db)
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragEnd = { activeBandIndex = -1 },
                                    onDragCancel = { activeBandIndex = -1 }
                                ) { change, _ ->
                                    change.consume()
                                    val bandWidth = size.width / 9f
                                    val bandIdx = (change.position.x / bandWidth).roundToInt().coerceIn(0, 9)
                                    val db = ((1f - (change.position.y / size.height)) * 30f - 15f).coerceIn(-15f, 15f)
                                    activeBandIndex = bandIdx
                                    onBandPairGainChange(bandIdx, db)
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        val midY = h / 2f

                        // Subtle dB reference hairlines (+15 / 0 / -15 dB)
                        drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, h * 0.25f), Offset(w, h * 0.25f), strokeWidth = 1f)
                        drawLine(Color.White.copy(alpha = 0.16f), Offset(0f, midY), Offset(w, midY), strokeWidth = 1.2f)
                        drawLine(Color.White.copy(alpha = 0.06f), Offset(0f, h * 0.75f), Offset(w, h * 0.75f), strokeWidth = 1f)

                        val points = gains10.mapIndexed { idx, gain ->
                            val x = (idx.toFloat() / 9f) * w
                            val norm = (gain + 15f) / 30f
                            val y = h - (norm * h)
                            Offset(x, y)
                        }

                        // Subtle vertical band markers
                        points.forEach { pt ->
                            drawLine(
                                color = Color.White.copy(alpha = 0.04f),
                                start = Offset(pt.x, 0f),
                                end = Offset(pt.x, h),
                                strokeWidth = 1f
                            )
                        }

                        val curvePath = Path().apply {
                            moveTo(points[0].x, points[0].y)
                            for (i in 1 until points.size) {
                                val prev = points[i - 1]
                                val curr = points[i]
                                val cx = (prev.x + curr.x) * 0.5f
                                cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(curvePath)
                            lineTo(w, h)
                            lineTo(0f, h)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                listOf(
                                    SpatialSlateAccent.copy(alpha = 0.26f),
                                    Color.Transparent
                                )
                            )
                        )

                        drawPath(
                            path = curvePath,
                            color = SpatialPearlWhite,
                            style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                        )

                        points.forEachIndexed { idx, pt ->
                            val isSelected = idx == activeBandIndex
                            if (isSelected) {
                                drawCircle(
                                    color = SpatialSlateAccent.copy(alpha = 0.28f),
                                    radius = 12.dp.toPx(),
                                    center = pt
                                )
                            }
                            drawCircle(
                                color = SpatialSlateAccent,
                                radius = if (isSelected) 6.dp.toPx() else 4.2.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = SpatialPearlWhite,
                                radius = if (isSelected) 3.2.dp.toPx() else 2.2.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 10-Band Frequency Labels
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    freqLabels10.forEachIndexed { idx, freq ->
                        Text(
                            text = freq,
                            color = if (idx == activeBandIndex) SpatialPearlWhite else SpatialSilverDim,
                            fontSize = 10.sp,
                            fontWeight = if (idx == activeBandIndex) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Presets Row
        val quickPresets = listOf("Aurionyx Liquid Master", "Volume Bass", "Flat", "Rock", "Jazz", "Vocal Boost")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(quickPresets) { preset ->
                val selected = uiState.equalizerPreset.equals(preset, ignoreCase = true)
                val label = when (preset) {
                    "Volume Bass" -> strings.volumeBass
                    "Flat" -> strings.flat
                    "Rock" -> strings.rock
                    else -> preset
                }
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(label, fontSize = 12.sp) },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SpatialPearlWhite,
                        selectedLabelColor = SpatialCharcoalBg,
                        containerColor = SpatialSurfaceGlassSoft,
                        labelColor = SpatialSilverMuted
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = Color.White.copy(alpha = 0.10f),
                        selectedBorderColor = Color.Transparent
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Sound Effects Toggles
        SpatialGlassCard(
            cornerRadius = 28.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                SpatialToggleRow(
                    title = strings.masterLimiter,
                    subtitle = strings.masterLimiterDesc,
                    checked = uiState.limiterEnabled,
                    onCheckedChange = onToggleLimiter
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 8.dp))
                SpatialToggleRow(
                    title = strings.harmonicExciter,
                    subtitle = strings.harmonicExciterDesc,
                    checked = uiState.exciterEnabled,
                    onCheckedChange = onToggleExciter
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 8.dp))
                SpatialToggleRow(
                    title = strings.stereoWidener,
                    subtitle = strings.stereoWidenerDesc,
                    checked = uiState.stereoWidenerEnabled,
                    onCheckedChange = onToggleWidener
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedButton(
            onClick = onOpenFullEqualizer,
            shape = RoundedCornerShape(24.dp),
            border = SpatialFrostedBorder,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = SpatialSlateAccent, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.aimpLiquidGlassMode, color = SpatialPearlWhite, fontWeight = FontWeight.Medium)
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SpatialSettingsView(
    uiState: PlayerUiState,
    strings: AppStrings,
    onSwitchToLiquidGlass: () -> Unit,
    onToggleLimiter: (Boolean) -> Unit,
    onToggleExciter: (Boolean) -> Unit,
    onToggleWidener: (Boolean) -> Unit,
    onToggleReplayGain: (Boolean) -> Unit,
    onToggleClarity: (Boolean) -> Unit,
    onToggleAutoCovers: (Boolean) -> Unit,
    onScanMedia: () -> Unit,
    onDownloadWhisperModel: () -> Unit = {},
    onImportWhisperModel: (android.net.Uri) -> Unit = {},
    onDeleteWhisperModel: () -> Unit = {},
    onToggleTranslationPack: (com.example.domain.model.AppLanguage) -> Unit = {},
    onTypewriterAnimationChange: (Boolean) -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("spatial_settings_view"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Appearance Mode Card
        SpatialGlassCard(cornerRadius = 28.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Settings, contentDescription = null, tint = SpatialSlateAccent, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.uiStyleTitle, color = SpatialPearlWhite, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onSwitchToLiquidGlass,
                        shape = RoundedCornerShape(24.dp),
                        border = SpatialFrostedBorder,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(strings.uiStyleLiquidGlass, color = SpatialPearlWhite, fontWeight = FontWeight.Medium)
                    }
                    Button(
                        onClick = {},
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SpatialPearlWhite, contentColor = SpatialCharcoalBg),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text(strings.uiStyleSpatial, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Audio Engine Preferences Card
        SpatialGlassCard(cornerRadius = 28.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                SpatialToggleRow(
                    title = strings.clarityMode,
                    subtitle = strings.clarityModeDesc,
                    checked = uiState.clarityMode,
                    onCheckedChange = onToggleClarity
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 8.dp))
                SpatialToggleRow(
                    title = strings.replayGain,
                    subtitle = strings.replayGainDesc,
                    checked = uiState.replayGain,
                    onCheckedChange = onToggleReplayGain
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 8.dp))
                SpatialToggleRow(
                    title = strings.masterLimiter,
                    subtitle = strings.masterLimiterDesc,
                    checked = uiState.limiterEnabled,
                    onCheckedChange = onToggleLimiter
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 8.dp))
                SpatialToggleRow(
                    title = strings.harmonicExciter,
                    subtitle = strings.harmonicExciterDesc,
                    checked = uiState.exciterEnabled,
                    onCheckedChange = onToggleExciter
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(vertical = 8.dp))
                SpatialToggleRow(
                    title = strings.stereoWidener,
                    subtitle = strings.stereoWidenerDesc,
                    checked = uiState.stereoWidenerEnabled,
                    onCheckedChange = onToggleWidener
                )
            }
        }

        // Library & Covers Card
        SpatialGlassCard(cornerRadius = 28.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                SpatialToggleRow(
                    title = strings.autoDownloadCovers,
                    subtitle = strings.autoDownloadCoversDesc,
                    checked = uiState.autoDownloadCovers,
                    onCheckedChange = onToggleAutoCovers
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onScanMedia,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f), contentColor = SpatialPearlWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.scanMedia, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        com.example.presentation.components.OfflineSpeechAndKeyboardSettingsSection(
            strings = strings,
            whisperModelState = uiState.whisperModelState,
            downloadedTranslationLanguages = uiState.downloadedTranslationLanguages,
            typewriterAnimationEnabled = uiState.typewriterAnimationEnabled,
            onDownloadWhisperModel = onDownloadWhisperModel,
            onImportWhisperModel = onImportWhisperModel,
            onDeleteWhisperModel = onDeleteWhisperModel,
            onToggleTranslationPack = onToggleTranslationPack,
            onTypewriterAnimationChange = onTypewriterAnimationChange,
            showAdvancedModeToggle = false
        )

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SpatialToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = SpatialPearlWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = SpatialSilverDim, fontSize = 11.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = SpatialCharcoalBg,
                checkedTrackColor = SpatialPearlWhite,
                uncheckedThumbColor = SpatialSilverMuted,
                uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
            )
        )
    }
}

@Composable
private fun SpatialPlayerProgressBar(
    durationMs: Long,
    fallbackPositionMs: Long,
    playbackPositionMsFlow: StateFlow<Long>?,
    onSeek: (Long) -> Unit
) {
    val livePosMs = if (playbackPositionMsFlow != null) {
        playbackPositionMsFlow.collectAsStateWithLifecycle().value
    } else {
        fallbackPositionMs
    }
    val durMs = durationMs.coerceAtLeast(1L)
    val progressVal = (livePosMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)

    Slider(
        value = progressVal,
        onValueChange = { frac ->
            onSeek((frac * durMs).toLong())
        },
        colors = SliderDefaults.colors(
            thumbColor = SpatialPearlWhite,
            activeTrackColor = SpatialPearlWhite,
            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
        ),
        modifier = Modifier.fillMaxWidth()
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = formatTime(livePosMs),
            color = SpatialSilverMuted,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.SansSerif
        )
        Text(
            text = formatTime(durationMs),
            color = SpatialSilverDim,
            fontSize = 11.5.sp,
            fontFamily = FontFamily.SansSerif
        )
    }
}

private fun formatTime(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
