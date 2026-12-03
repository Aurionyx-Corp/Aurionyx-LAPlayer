package com.example.presentation.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.StateFlow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.performance.LocalPerformanceProfile
import com.example.data.engine.VisualizerState
import com.example.domain.model.AppLanguage
import com.example.domain.model.RepeatMode
import com.example.domain.model.VisualizerMode
import com.example.presentation.components.*
import com.example.presentation.localization.AppStrings
import com.example.presentation.theme.LiquidSprings
import com.example.presentation.theme.LocalCulturalStyle
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.viewmodel.PlayerUiState
import com.example.util.AudioShareUtils
import java.util.Locale

@Composable
fun MainPlayerScreen(
    uiState: PlayerUiState,
    strings: AppStrings,
    onCollapse: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenTagEditor: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onSelectVisualizerMode: (VisualizerMode) -> Unit,
    visualizerStateFlow: StateFlow<VisualizerState>? = null,
    playbackPositionMsFlow: StateFlow<Long>? = null,
    spectrumAmplitudesFlow: StateFlow<List<Float>>? = null,
    visualizerState: VisualizerState = VisualizerState(),
    initialVinylMode: Boolean = false,
    showEqualizerAction: Boolean = true,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalLiquidColors.current
    val culturalStyle = LocalCulturalStyle.current
    val perfProfile = LocalPerformanceProfile.current
    val track = uiState.currentTrack

    var showLyricsSheet by remember { mutableStateOf(false) }
    var showPitchSpeedPanel by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var isVinylMode by remember { mutableStateOf(initialVinylMode) }

    LaunchedEffect(initialVinylMode) {
        if (initialVinylMode) {
            isVinylMode = true
        }
    }

    val playScale by animateFloatAsState(
        targetValue = if (uiState.isPlaying) 1.05f else 0.98f,
        animationSpec = LiquidSprings.bouncy(),
        label = "play_scale_anim"
    )

    // Contrast-aware icon tint on culturally styled Play/Pause button
    val playIconTint = when (culturalStyle.language) {
        AppLanguage.ENGLISH, AppLanguage.POLISH, AppLanguage.UKRAINIAN -> Color(0xFF101318)
        else -> Color.White
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // 1. Dynamic Blurred Album Background & Ambient Tone Overlay
        if (track != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .blur(radius = perfProfile.backdropBlurDp)
            ) {
                CoverArtwork(
                    track = track,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(0.dp),
                    elevation = 0.dp,
                    showGlassGloss = false,
                    isRotatingVinyl = false,
                    isPlaying = false,
                    decodeSizePx = 256
                )
            }
        }

        // Dynamic Liquid Shader Background Layer
        if (uiState.isLiquidBackgroundEnabled) {
            LiquidShaderBackground(
                theme = uiState.theme,
                isPlaying = uiState.isPlaying,
                intensityMultiplier = 0.70f,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Audio-Reactive Background Layer (Liquid wave, beat pulse, and spectrum)
        if (uiState.isAudioReactiveEnabled) {
            if (visualizerStateFlow != null) {
                AudioReactiveBackground(
                    visualizerStateFlow = visualizerStateFlow,
                    isPlaying = uiState.isPlaying,
                    theme = uiState.theme,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AudioReactiveBackground(
                    visualizerState = visualizerState,
                    isPlaying = uiState.isPlaying,
                    theme = uiState.theme,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Color wash tint overlay with subtle cultural glass tint
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (colors.isDark) {
                        Brush.verticalGradient(
                            listOf(
                                colors.background.copy(alpha = 0.62f),
                                colors.background.copy(alpha = 0.84f),
                                colors.background
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                colors.background.copy(alpha = 0.72f),
                                colors.background.copy(alpha = 0.88f),
                                colors.background
                            )
                        )
                    }
                )
        )

        // Cultural Background Watermark (Gzhel, Rushnyk, Petrykivka, Koshkar-muiz, Xiangyun, etc.)
        CulturalBackgroundWatermark(
            style = culturalStyle,
            isDark = colors.isDark,
            modifier = Modifier.fillMaxSize()
        )

        // Traditional Chinese Red Seal (Chop) Watermark in the corner of the player
        if (culturalStyle.language == AppLanguage.CHINESE) {
            ChineseSealWatermark(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = 78.dp)
            )
        }

        // 2. Main Player Content Column with Safe Drawing System Insets Padding
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val collapseInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onCollapse,
                    interactionSource = collapseInteraction,
                    modifier = Modifier
                        .size(48.dp)
                        .harmonyElasticPress(interactionSource = collapseInteraction, pressedScale = 0.95f)
                        .testTag("player_collapse_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = strings.collapseLabel,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = strings.brandName.uppercase(Locale.getDefault()),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.5.sp,
                            color = colors.accentCyan
                        )
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = track?.format ?: "MP3",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = colors.textPrimary.copy(alpha = 0.85f)
                            )
                        )
                        if (track != null && track.bitrate > 0) {
                            Text(
                                text = " • ${track.bitrate} kbps",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textSecondary
                                )
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    val shareInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = {
                            AudioShareUtils.shareTrack(context, track, strings.shareAudio, strings)
                        },
                        interactionSource = shareInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .harmonyElasticPress(interactionSource = shareInteraction, pressedScale = 0.95f)
                            .testTag("share_track_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = strings.share,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    val vinylToggleInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = { isVinylMode = !isVinylMode },
                        interactionSource = vinylToggleInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .harmonyElasticPress(interactionSource = vinylToggleInteraction, pressedScale = 0.95f)
                            .testTag("player_vinyl_mode_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Album,
                            contentDescription = strings.vinylTurntable,
                            tint = if (isVinylMode) colors.primary else colors.textSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    val tagInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onOpenTagEditor,
                        interactionSource = tagInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .harmonyElasticPress(interactionSource = tagInteraction, pressedScale = 0.95f)
                            .testTag("player_tag_editor_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = strings.tagEditor,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Constrained Responsive Player Body
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Stage: Cover Artwork / Floating Vinyl Turntable (NO white box in Vinyl Mode!)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val stageSize = minOf(maxWidth * 0.90f, maxHeight * 0.94f, 340.dp)
                        .coerceAtLeast(minOf(96.dp, maxHeight))

                    Box(
                        modifier = Modifier
                            .size(stageSize)
                            .pointerInput(playbackPositionMsFlow, uiState.durationMs) {
                                detectTapGestures(
                                    onDoubleTap = { offset ->
                                        val latestPos = playbackPositionMsFlow?.value ?: uiState.currentPositionMs
                                        if (offset.x < size.width / 2) {
                                            onSeek((latestPos - 10000L).coerceAtLeast(0L))
                                        } else {
                                            onSeek((latestPos + 10000L).coerceAtMost(uiState.durationMs))
                                        }
                                    },
                                    onTap = {
                                        isVinylMode = !isVinylMode
                                    }
                                )
                            }
                            .pointerInput(isVinylMode) {
                                if (!isVinylMode) {
                                    detectHorizontalDragGestures { _, dragAmount ->
                                        if (dragAmount > 60) onPrevious()
                                        else if (dragAmount < -60) onNext()
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        VinylPlayerView(
                            track = track,
                            isPlaying = uiState.isPlaying,
                            isVinylMode = isVinylMode,
                            onToggleVinylMode = { isVinylMode = !isVinylMode },
                            currentPositionMs = uiState.currentPositionMs,
                            positionMsProvider = if (playbackPositionMsFlow != null) {
                                { playbackPositionMsFlow.value }
                            } else null,
                            durationMs = uiState.durationMs,
                            onSeek = onSeek,
                            strings = strings,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Floating Visualizer strip sits cleanly at the bottom of the album art in Cover Mode
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !isVinylMode,
                            enter = fadeIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
                            exit = fadeOut(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            val liveAmplitudes = if (spectrumAmplitudesFlow != null) {
                                spectrumAmplitudesFlow.collectAsStateWithLifecycle().value
                            } else {
                                uiState.spectrumAmplitudes
                            }
                            LiquidVisualizerView(
                                amplitudes = liveAmplitudes,
                                isPlaying = uiState.isPlaying,
                                mode = uiState.visualizerMode,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        if (uiState.isCoverDownloading) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(if (isVinylMode) CircleShape else RoundedCornerShape(28.dp))
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = colors.accentCyan,
                                        modifier = Modifier.size(34.dp),
                                        strokeWidth = 3.dp
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = strings.autoDownloadCovers,
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Track Title, Artist, and Favorite Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track?.title ?: strings.noTracksFound,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = colors.textPrimary,
                                fontSize = 21.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = track?.artist ?: "—",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = colors.accentCyan,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.5.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (track != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        val favInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = { onToggleFavorite(track.id) },
                            interactionSource = favInteraction,
                            modifier = Modifier
                                .size(48.dp)
                                .harmonyElasticPress(interactionSource = favInteraction, pressedScale = 0.95f)
                                .clip(CircleShape)
                                .background(colors.surfaceGlass)
                                .border(colors.glassBorder, CircleShape)
                                .testTag("player_favorite_btn")
                        ) {
                            Icon(
                                imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = strings.favoriteLabel,
                                tint = if (track.isFavorite) colors.accentPink else colors.textSecondary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                // 4. Progress Scrub Bar & Timestamp Labels (scoped to flow collector)
                PlayerProgressSection(
                    isLiveStream = track?.isRadioStream == true,
                    isBuffering = uiState.isBuffering,
                    durationMs = uiState.durationMs,
                    fallbackPositionMs = uiState.currentPositionMs,
                    playbackPositionMsFlow = playbackPositionMsFlow,
                    strings = strings,
                    onSeek = onSeek
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 5. Main Playback Controls (HarmonyOS 7 0.95f Elastic Compression)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val shuffleInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onToggleShuffle,
                        interactionSource = shuffleInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .harmonyElasticPress(interactionSource = shuffleInteraction, pressedScale = 0.95f)
                            .testTag("player_shuffle_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = strings.shuffleLabel,
                            tint = if (uiState.isShuffle) colors.accentCyan else colors.textSecondary.copy(alpha = 0.65f),
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    val prevInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onPrevious,
                        interactionSource = prevInteraction,
                        modifier = Modifier
                            .size(54.dp)
                            .harmonyElasticPress(interactionSource = prevInteraction, pressedScale = 0.95f)
                            .shadow(10.dp, CircleShape, ambientColor = culturalStyle.glowColor.copy(alpha = 0.18f))
                            .clip(CircleShape)
                            .background(colors.surfaceGlass)
                            .border(colors.glassBorder, CircleShape)
                            .testTag("player_prev_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipPrevious,
                            contentDescription = strings.previousLabel,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    // Main Culturally Styled Play/Pause Spatial Capsule
                    val playInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .scale(playScale)
                            .harmonyElasticPress(interactionSource = playInteraction, pressedScale = 0.95f)
                            .shadow(
                                elevation = 16.dp,
                                shape = CircleShape,
                                ambientColor = culturalStyle.glowColor.copy(alpha = 0.28f),
                                spotColor = culturalStyle.glowColor.copy(alpha = 0.22f)
                            )
                            .clip(CircleShape)
                            .background(culturalStyle.playButtonBrush)
                            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            .clickable(
                                interactionSource = playInteraction,
                                indication = null
                            ) { onPlayPause() }
                            .testTag("player_main_play_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        MorphingPlayPauseIcon(
                            isPlaying = uiState.isPlaying,
                            tint = playIconTint,
                            contentDescription = if (uiState.isPlaying) strings.pauseLabel else strings.playLabel,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    val nextInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onNext,
                        interactionSource = nextInteraction,
                        modifier = Modifier
                            .size(54.dp)
                            .harmonyElasticPress(interactionSource = nextInteraction, pressedScale = 0.95f)
                            .shadow(10.dp, CircleShape, ambientColor = culturalStyle.glowColor.copy(alpha = 0.18f))
                            .clip(CircleShape)
                            .background(colors.surfaceGlass)
                            .border(colors.glassBorder, CircleShape)
                            .testTag("player_next_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SkipNext,
                            contentDescription = strings.nextLabel,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    val repeatInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onToggleRepeat,
                        interactionSource = repeatInteraction,
                        modifier = Modifier
                            .size(48.dp)
                            .harmonyElasticPress(interactionSource = repeatInteraction, pressedScale = 0.95f)
                            .testTag("player_repeat_btn")
                    ) {
                        Icon(
                            imageVector = when (uiState.repeatMode) {
                                RepeatMode.OFF -> Icons.Default.Repeat
                                RepeatMode.ALL -> Icons.Default.Repeat
                                RepeatMode.ONE -> Icons.Default.RepeatOne
                            },
                            contentDescription = strings.repeatLabel,
                            tint = if (uiState.repeatMode != RepeatMode.OFF) colors.accentCyan else colors.textSecondary.copy(alpha = 0.65f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 6. Tempo & Pitch Liquid Quick Capsules
                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(16.dp),
                        backgroundColor = colors.surfaceGlass,
                        onClick = { showPitchSpeedPanel = !showPitchSpeedPanel }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Speed, contentDescription = null, tint = colors.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${String.format(Locale.US, "%.2f", uiState.speed)}x",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                            )
                        }
                    }

                    LiquidGlassCard(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = RoundedCornerShape(16.dp),
                        backgroundColor = colors.surfaceGlass,
                        onClick = { showPitchSpeedPanel = !showPitchSpeedPanel }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = colors.accentViolet, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            val pitchText = if (uiState.pitchSemitones > 0) "+${uiState.pitchSemitones.toInt()}" else "${uiState.pitchSemitones.toInt()}"
                            Text(
                                text = "$pitchText ${strings.semitones}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary,
                                    fontSize = 12.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Speed & Pitch Drawer Slider (Expandable)
                AnimatedVisibility(
                    visible = showPitchSpeedPanel,
                    enter = expandVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(spring(0.8f, Spring.StiffnessMediumLow)),
                    exit = shrinkVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) + fadeOut(spring(0.8f, Spring.StiffnessMediumLow))
                ) {
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        shape = RoundedCornerShape(24.dp),
                        border = colors.glassBorder
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            val safeSpeed = uiState.speed.coerceIn(0.25f, 3.0f)
                            val safePitch = uiState.pitchSemitones.coerceIn(-12.0f, 12.0f)
                            val pitchFactor = Math.pow(2.0, (safePitch / 12.0f).toDouble()).toFloat().coerceIn(0.5f, 2.0f)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${strings.speed}: ${String.format(Locale.US, "%.2f", safeSpeed)}x",
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(onClick = { onSpeedChange(1.0f) }) {
                                    Text(strings.reset, color = colors.accentCyan, fontSize = 12.sp)
                                }
                            }
                            LiquidSlider(
                                value = safeSpeed,
                                onValueChange = { onSpeedChange(it.coerceIn(0.25f, 3.0f)) },
                                valueRange = 0.25f..3.0f,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${strings.pitch}: ${safePitch.toInt()} ${strings.semitones} (${String.format(Locale.US, "%.2fx", pitchFactor)})",
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(onClick = { onPitchChange(0f) }) {
                                    Text(strings.reset, color = colors.accentViolet, fontSize = 12.sp)
                                }
                            }
                            LiquidSlider(
                                value = safePitch,
                                onValueChange = { onPitchChange(it.coerceIn(-12.0f, 12.0f)) },
                                valueRange = -12.0f..12.0f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            // 7. Bottom Action Bar (Eq, Spectrum, Text/Lyrics, Timer, Queue) — Pinned cleanly above navigation bars
            Row(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showEqualizerAction) {
                    PlayerBottomActionItem(
                        icon = Icons.Default.Tune,
                        label = strings.equalizer,
                        tint = colors.accentCyan,
                        labelColor = colors.textSecondary,
                        onClick = onOpenEqualizer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("player_eq_action_btn")
                    )
                }

                PlayerBottomActionItem(
                    icon = Icons.Default.Waves,
                    label = strings.visualizerShort,
                    tint = colors.accentViolet,
                    labelColor = colors.textSecondary,
                    onClick = {
                        val nextMode = when (uiState.visualizerMode) {
                            VisualizerMode.LIQUID_WAVE -> VisualizerMode.NEON_BARS
                            VisualizerMode.NEON_BARS -> VisualizerMode.RADIAL_AURA
                            VisualizerMode.RADIAL_AURA -> VisualizerMode.LIQUID_WAVE
                        }
                        onSelectVisualizerMode(nextMode)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_spectrum_btn")
                )

                PlayerBottomActionItem(
                    icon = Icons.Default.Lyrics,
                    label = strings.lyrics,
                    tint = if (showLyricsSheet) colors.accentPink else colors.textSecondary,
                    labelColor = if (showLyricsSheet) colors.accentPink else colors.textSecondary,
                    onClick = {
                        showQueueSheet = false
                        showLyricsSheet = !showLyricsSheet
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_lyrics_btn")
                )

                PlayerBottomActionItem(
                    icon = Icons.Default.Bedtime,
                    label = strings.sleepTimer,
                    tint = if (uiState.sleepTimerSecondsLeft != null) colors.accentCyan else colors.textSecondary,
                    labelColor = if (uiState.sleepTimerSecondsLeft != null) colors.accentCyan else colors.textSecondary,
                    onClick = onOpenSleepTimer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_sleep_timer_btn")
                )

                PlayerBottomActionItem(
                    icon = Icons.Default.QueueMusic,
                    label = strings.queue,
                    tint = if (showQueueSheet) colors.accentCyan else colors.textSecondary,
                    labelColor = if (showQueueSheet) colors.accentCyan else colors.textSecondary,
                    onClick = {
                        showLyricsSheet = false
                        showQueueSheet = !showQueueSheet
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("player_queue_btn")
                )
            }
        }

        // Lyrics Floating Sheet
        AnimatedVisibility(
            visible = showLyricsSheet,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeOut(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(0.65f)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                shape = RoundedCornerShape(32.dp),
                border = colors.glassBorder,
                backgroundColor = if (colors.isDark) Color(0xEC0A0F1D) else Color(0xF5FFFFFF)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.lyrics,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        )
                        IconButton(
                            onClick = { showLyricsSheet = false },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val lyricsContent = track?.lyrics ?: strings.noLyricsAvailable
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(lyricsContent.lines()) { line ->
                            Text(
                                text = line.trim(),
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (line.contains("[")) FontWeight.Normal else FontWeight.Medium,
                                    color = if (line.contains("[")) colors.accentCyan else colors.textPrimary,
                                    fontSize = 16.sp
                                ),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        // Queue Sheet
        AnimatedVisibility(
            visible = showQueueSheet,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeOut(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(0.65f)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                shape = RoundedCornerShape(32.dp),
                border = colors.glassBorder,
                backgroundColor = if (colors.isDark) Color(0xEC0A0F1D) else Color(0xF5FFFFFF)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${strings.queue} (${uiState.queue.size})",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                color = colors.textPrimary
                            )
                        )
                        IconButton(
                            onClick = { showQueueSheet = false },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = strings.closeLabel, tint = colors.textSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.queue, key = { it.id }) { qTrack ->
                            val isCurrent = qTrack.id == uiState.currentTrack?.id
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                backgroundColor = if (isCurrent) colors.primary.copy(alpha = 0.16f) else colors.surfaceGlass,
                                border = if (isCurrent) colors.glowBorder else colors.glassBorder,
                                onClick = {
                                    // Queue item tapped
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = qTrack.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isCurrent) colors.accentCyan else colors.textPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = formatMs(qTrack.durationMs),
                                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textTertiary)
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

@Composable
private fun PlayerBottomActionItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    labelColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 52.dp)
            .harmonyElasticPress(interactionSource = interactionSource, pressedScale = 0.95f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            color = labelColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PlayerProgressSection(
    isLiveStream: Boolean,
    isBuffering: Boolean,
    durationMs: Long,
    fallbackPositionMs: Long,
    playbackPositionMsFlow: StateFlow<Long>?,
    strings: AppStrings,
    onSeek: (Long) -> Unit
) {
    val colors = LocalLiquidColors.current
    val livePositionMs = if (playbackPositionMsFlow != null) {
        playbackPositionMsFlow.collectAsStateWithLifecycle().value
    } else {
        fallbackPositionMs
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        LiquidSlider(
            value = if (isLiveStream) 1f else livePositionMs.toFloat(),
            onValueChange = { if (!isLiveStream) onSeek(it.toLong()) },
            valueRange = 0f..(if (isLiveStream) 1f else durationMs.coerceAtLeast(1L).toFloat()),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("player_seek_slider")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isLiveStream) strings.liveStreamSubtitle else formatMs(livePositionMs),
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (isLiveStream) colors.accentCyan else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            )
            Text(
                text = when {
                    isBuffering -> strings.bufferPlaying
                    isLiveStream -> "LIVE"
                    else -> formatMs(durationMs)
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (isBuffering || isLiveStream) colors.accentCyan else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (isLiveStream) FontWeight.Bold else FontWeight.Medium
                )
            )
        }
    }
}

private fun formatMs(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}
