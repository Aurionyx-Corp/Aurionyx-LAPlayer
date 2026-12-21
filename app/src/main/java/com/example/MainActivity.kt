package com.example

import android.Manifest
import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.animation.*
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.model.Playlist
import com.example.domain.model.Track
import com.example.domain.model.UiStyle
import com.example.presentation.components.AudioReactiveBackground
import com.example.presentation.components.LiquidInteractiveGlassLayer
import com.example.presentation.components.LiquidMiniPlayer
import com.example.domain.model.AppDestination
import com.example.presentation.components.LiquidBottomNavigation
import com.example.presentation.components.LiquidDrawerContent
import com.example.presentation.components.LiquidShaderBackground
import com.example.domain.performance.DevicePerformanceResolver
import com.example.domain.performance.LocalPerformanceProfile
import com.example.domain.performance.resolve
import com.example.presentation.screens.*
import com.example.presentation.theme.LiquidGlassTheme
import com.example.presentation.theme.LocalLiquidColors
import com.example.presentation.viewmodel.PlayerViewModel
import com.example.presentation.viewmodel.VideoPlayerViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
class MainActivity : FragmentActivity() {

    private val viewModel: PlayerViewModel by viewModels()
    private val videoViewModel: VideoPlayerViewModel by viewModels()
    private var uncaughtExceptionState = mutableStateOf<String?>(null)
    private var mediaControllerFuture: ListenableFuture<MediaController>? = null

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val hasPerm = hasStoragePermission()
        viewModel.setPermissionGranted(hasPerm)
        if (hasPerm) {
            viewModel.scanLocalMedia()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Global Uncaught Exception Handler (always marshal Compose state writes to Main Looper)
        val mainHandler = Handler(Looper.getMainLooper())
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            Log.e("AurionyxLiquidPlayer", "Global Uncaught Exception in thread ${thread.name}", throwable)
            mainHandler.post {
                uncaughtExceptionState.value = throwable.localizedMessage ?: throwable.toString()
            }
        }

        // Handle incoming audio Intent (e.g., opened from File Explorer)
        handleIncomingIntent(intent)

        // If background playback is already active on re-entry, sync ViewModel state immediately without recreating ExoPlayer
        viewModel.reconnectToPlaybackSession()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val videoUiState by videoViewModel.uiState.collectAsStateWithLifecycle()
            val strings by viewModel.strings.collectAsStateWithLifecycle()
            val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
            val playlists by viewModel.playlists.collectAsStateWithLifecycle()
            val playlistTracks by viewModel.playlistTracks.collectAsStateWithLifecycle()
            val customPresets by viewModel.customPresets.collectAsStateWithLifecycle()
            val availableGenres by viewModel.availableGenres.collectAsStateWithLifecycle()
            val customFolders by viewModel.customMusicFolders.collectAsStateWithLifecycle()
            val radioStations by viewModel.radioStations.collectAsStateWithLifecycle()

            var isSplashFinished by remember { mutableStateOf(false) }
            var splashStepMessage by remember { mutableStateOf(strings.splashInitAudio) }
            var splashProgress by remember { mutableStateOf(0.15f) }
            var showAuthScreen by remember { mutableStateOf(false) }
            var authErrorMessage by remember { mutableStateOf<String?>(null) }
            var isAppUnlocked by remember { mutableStateOf(false) }
            var lockGateInitialized by remember { mutableStateOf(false) }
            var hasRestoredNavState by remember { mutableStateOf(false) }

            LaunchedEffect(uiState.isSecurityLoaded) {
                if (uiState.isSecurityLoaded && !lockGateInitialized) {
                    lockGateInitialized = true
                    if (!uiState.pinLockEnabled) {
                        isAppUnlocked = true
                    }
                }
            }

            // Mutual audio-video playback pause handling
            LaunchedEffect(videoUiState.isPlaying) {
                if (videoUiState.isPlaying && uiState.isPlaying) {
                    viewModel.pause()
                }
            }
            LaunchedEffect(uiState.isPlaying) {
                if (uiState.isPlaying && videoUiState.isPlaying) {
                    videoViewModel.pause()
                }
            }

            // Sequential Initialization Lifecycle (fast-passes when background playback session is already alive)
            LaunchedEffect(Unit) {
                try {
                    val hasRunningEngine = com.example.data.engine.LiquidAudioEngine.hasInstance() &&
                        viewModel.engine.currentPlayingTrack != null
                    val stepDelay = if (hasRunningEngine) 0L else 250L

                    splashStepMessage = strings.splashCheckPermissions
                    splashProgress = 0.30f
                    if (stepDelay > 0L) delay(stepDelay)
                    val hasPerm = hasStoragePermission()
                    viewModel.setPermissionGranted(hasPerm)

                    splashStepMessage = strings.splashInitDatabase
                    splashProgress = 0.60f
                    if (stepDelay > 0L) delay(stepDelay)

                    splashStepMessage = strings.splashStartEngine
                    splashProgress = 0.85f
                    if (stepDelay > 0L) delay(stepDelay)

                    if (hasPerm && !hasRunningEngine) {
                        viewModel.scanLocalMedia()
                    }

                    splashStepMessage = strings.splashCheckProfile
                    splashProgress = 0.95f
                    if (!hasRunningEngine) delay(150L)
                    val profile = viewModel.checkInitialProfile()
                    if (profile == null) {
                        showAuthScreen = true
                    } else {
                        viewModel.updateUserProfile(profile)
                    }

                    // Ensure security & lock settings finish loading before revealing UI (prevents lock screen flash)
                    var waitedMs = 0L
                    while (!viewModel.uiState.value.isSecurityLoaded && waitedMs < 1500L) {
                        delay(50L)
                        waitedMs += 50L
                    }

                    splashProgress = 1.0f
                    if (!hasRunningEngine) delay(150L)
                    isSplashFinished = true
                } catch (e: Exception) {
                    Log.e("AurionyxLiquidPlayer", "Error during splash init", e)
                    isSplashFinished = true
                }
            }

            var currentDestination by remember { mutableStateOf(AppDestination.LIBRARY) }

            LaunchedEffect(uiState.isSecurityLoaded, uiState.restoredDestination) {
                if (uiState.isSecurityLoaded && !hasRestoredNavState) {
                    hasRestoredNavState = true
                    val restored = uiState.restoredDestination
                    val allowedInSimplified = restored == AppDestination.LIBRARY || restored == AppDestination.SETTINGS
                    if (restored != AppDestination.PROFILE && (uiState.advancedModeEnabled || allowedInSimplified)) {
                        currentDestination = restored
                    }
                }
            }

            LaunchedEffect(uiState.advancedModeEnabled, currentDestination) {
                if (!uiState.advancedModeEnabled &&
                    currentDestination != AppDestination.LIBRARY &&
                    currentDestination != AppDestination.SETTINGS
                ) {
                    currentDestination = AppDestination.LIBRARY
                }
            }

            LaunchedEffect(
                uiState.isSecurityLoaded,
                currentDestination,
                uiState.selectedFolder,
                uiState.isFolderViewMode
            ) {
                if (uiState.isSecurityLoaded) {
                    viewModel.saveNavigationSnapshot(
                        destination = currentDestination,
                        selectedFolder = uiState.selectedFolder,
                        isFolderViewMode = uiState.isFolderViewMode
                    )
                }
            }
            var editingTrackForTags by remember { mutableStateOf<Track?>(null) }
            var trackToDeletePermanently by remember { mutableStateOf<Track?>(null) }
            var showSleepTimerDialog by remember { mutableStateOf(false) }
            var showCreatePlaylistDialog by remember { mutableStateOf(false) }
            var isCreatingSmartPlaylist by remember { mutableStateOf(false) }
            var playlistToRename by remember { mutableStateOf<Playlist?>(null) }
            var playlistIdToDelete by remember { mutableStateOf<Long?>(null) }
            var showSelectTracksForPlaylistDialog by remember { mutableStateOf(false) }
            var trackToAddToPlaylist by remember { mutableStateOf<Track?>(null) }
            
            var showUserProfileDialog by remember { mutableStateOf(false) }
            var showSupportDialog by remember { mutableStateOf(false) }
            var showAboutDialog by remember { mutableStateOf(false) }
            var showRadioStationsDialog by remember { mutableStateOf(false) }
            var openVinylModeOnPlayer by remember { mutableStateOf(false) }
            var libraryInitialTab by remember { mutableStateOf(com.example.presentation.screens.MainAppTab.LIBRARY) }
            val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
            val coroutineScope = rememberCoroutineScope()
            var legalDialogType by remember { mutableStateOf<com.example.presentation.screens.LegalDialogType?>(null) }

            val activityContext = androidx.compose.ui.platform.LocalContext.current
            var adaptiveColors by remember { mutableStateOf<com.example.presentation.theme.ThemeColors?>(null) }

            var exportResult by remember { mutableStateOf<com.example.util.ExportResult?>(null) }
            var pendingImportPassword by remember { mutableStateOf<String?>(null) }
            val profileImportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                contract = object : ActivityResultContracts.OpenDocument() {
                    override fun createIntent(context: android.content.Context, input: Array<String>): Intent {
                        return super.createIntent(context, input).apply {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                val downloadsUri = Uri.parse("content://com.android.providers.downloads.documents/document/downloads")
                                putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI, downloadsUri)
                            }
                        }
                    }
                }
            ) { uri ->
                if (uri != null) {
                    val importPassword = pendingImportPassword.orEmpty()
                    pendingImportPassword = null
                    viewModel.importProfile(
                        fileUri = uri,
                        passphrase = importPassword,
                        onSuccess = { summary ->
                            android.widget.Toast.makeText(activityContext, summary, android.widget.Toast.LENGTH_LONG).show()
                        },
                        onError = { err ->
                            android.widget.Toast.makeText(activityContext, "${strings.importFailedPrefix}$err", android.widget.Toast.LENGTH_LONG).show()
                        }
                    )
                } else {
                    pendingImportPassword = null
                }
            }
            val onExportProfileClicked: (String) -> Unit = { password ->
                viewModel.exportProfile(
                    passphrase = password,
                    onSuccess = { result ->
                        exportResult = result
                    },
                    onError = { err ->
                        android.widget.Toast.makeText(activityContext, "${strings.exportFailedPrefix}$err", android.widget.Toast.LENGTH_LONG).show()
                    }
                )
            }
            val onImportProfileClicked: (String) -> Unit = { password ->
                try {
                    pendingImportPassword = password
                    profileImportLauncher.launch(arrayOf("*/*"))
                } catch (_: Exception) {
                    pendingImportPassword = null
                    android.widget.Toast.makeText(activityContext, strings.failedOpenFilePicker, android.widget.Toast.LENGTH_SHORT).show()
                }
            }

            LaunchedEffect(uiState.currentTrack?.albumArtUri, uiState.theme) {
                if (uiState.theme == com.example.domain.model.AppTheme.ADAPTIVE) {
                    val colors = com.example.presentation.theme.AdaptiveColorExtractor.extractFromUri(
                        activityContext,
                        uiState.currentTrack?.albumArtUri
                    )
                    adaptiveColors = colors
                }
            }

            val configuration = androidx.compose.ui.platform.LocalConfiguration.current
            val performanceProfile = remember(uiState.graphicsPerformanceMode, configuration) {
                DevicePerformanceResolver.resolve(activityContext, uiState.graphicsPerformanceMode)
            }

            CompositionLocalProvider(LocalPerformanceProfile provides performanceProfile) {
            LiquidGlassTheme(
                appTheme = uiState.theme,
                language = uiState.language,
                adaptiveColors = adaptiveColors
            ) {
                val colors = LocalLiquidColors.current

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = colors.background
                ) {
                    // Global Exception Recovery Screen
                    if (uncaughtExceptionState.value != null) {
                        ErrorScreen(
                            errorMessage = uncaughtExceptionState.value ?: strings.errorUnknown,
                            strings = strings,
                            onRestart = {
                                uncaughtExceptionState.value = null
                                com.example.data.local.AppDatabase.resetDatabase(this@MainActivity)
                                recreate()
                            }
                        )
                    } else if (!isSplashFinished || !uiState.isSecurityLoaded) {
                        SplashScreen(
                            strings = strings,
                            initStepMessage = splashStepMessage,
                            progress = splashProgress,
                            onContinue = { isSplashFinished = true }
                        )
                    } else {
                        val isAppLocked = uiState.pinLockEnabled && !isAppUnlocked
                        AnimatedContent(
                            targetState = isAppLocked,
                            transitionSpec = {
                                if (!targetState) {
                                    // Unlocking: lock screen slides up & fades out while main app fades in & scales 0.95f -> 1.0f
                                    val unlockFloatSpring = spring<Float>(
                                        dampingRatio = 0.92f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                    val unlockOffsetSpring = spring<IntOffset>(
                                        dampingRatio = 0.92f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                    (fadeIn(unlockFloatSpring) + scaleIn(
                                        initialScale = 0.985f,
                                        animationSpec = unlockFloatSpring
                                    )) togetherWith (slideOutVertically(
                                        targetOffsetY = { fullHeight -> -fullHeight / 18 },
                                        animationSpec = unlockOffsetSpring
                                    ) + fadeOut(unlockFloatSpring))
                                } else {
                                    val lockSpec = spring<Float>(
                                        dampingRatio = 0.92f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                    (fadeIn(lockSpec) + scaleIn(
                                        initialScale = 0.985f,
                                        animationSpec = lockSpec
                                    )) togetherWith (fadeOut(lockSpec) + scaleOut(
                                        targetScale = 1.015f,
                                        animationSpec = lockSpec
                                    ))
                                }
                            },
                            label = "app_lock_transition"
                        ) { locked ->
                            if (locked) {
                                PinLockScreen(
                                    uiState = uiState,
                                    strings = strings,
                                    onVerifyPin = { pin, onResult -> viewModel.verifyPin(pin, onResult) },
                                    onPinLockoutUntil = { untilMs -> viewModel.setPinLockoutUntil(untilMs) },
                                    onTogglePlayPause = { viewModel.togglePlayPause() },
                                    onNextTrack = { viewModel.playNext() },
                                    onUnlocked = { isAppUnlocked = true },
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else if (showAuthScreen) {
                                AuthScreen(
                                    strings = strings,
                                    errorMessage = authErrorMessage,
                                    onClearError = { authErrorMessage = null },
                                    onLogin = { profileName, pass ->
                                        viewModel.login(
                                            profileName = profileName,
                                            passwordRaw = pass,
                                            onSuccess = {
                                                authErrorMessage = null
                                                showAuthScreen = false
                                            },
                                            onError = { err ->
                                                authErrorMessage = err
                                            }
                                        )
                                    },
                                    onRegister = { profileName, pass, name ->
                                        viewModel.register(
                                            profileName = profileName,
                                            passwordRaw = pass,
                                            displayName = name,
                                            onSuccess = {
                                                authErrorMessage = null
                                                showAuthScreen = false
                                            },
                                            onError = { err ->
                                                authErrorMessage = err
                                            }
                                        )
                                    },
                                    onGuestLogin = {
                                        viewModel.loginAsGuest(
                                            onSuccess = {
                                                authErrorMessage = null
                                                showAuthScreen = false
                                            },
                                            onError = { err ->
                                                authErrorMessage = err
                                            }
                                        )
                                    }
                                )
                            } else if (uiState.advancedModeEnabled && uiState.uiStyle == com.example.domain.model.UiStyle.AIMP_CLASSIC) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    com.example.presentation.screens.AimpClassicScreen(
                                        viewModel = viewModel,
                                        strings = strings,
                                        onOpenEqualizer = {
                                            currentDestination = AppDestination.EQUALIZER
                                            viewModel.setUiStyle(com.example.domain.model.UiStyle.LIQUID_GLASS)
                                        }
                                    )
                                }
                            } else {
                                val harmonyKeyboardController = remember {
                                    com.example.presentation.components.HarmonyKeyboardController(
                                        com.example.presentation.components.defaultKeyboardLayoutFor(uiState.language)
                                    )
                                }
                                LaunchedEffect(currentDestination, uiState.isFullPlayerOpen, videoUiState.isFullPlayerOpen) {
                                    if (harmonyKeyboardController.isVisible) {
                                        harmonyKeyboardController.dismiss()
                                    }
                                }
                                com.example.presentation.components.HarmonyKeyboardHost(
                                    appLanguage = uiState.language,
                                    controller = harmonyKeyboardController,
                                    enabled = uiState.advancedModeEnabled
                                ) {
                                LiquidInteractiveGlassLayer(
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    ModalNavigationDrawer(
                                        drawerState = drawerState,
                                        gesturesEnabled = !uiState.isFullPlayerOpen && !videoUiState.isFullPlayerOpen,
                                        drawerContent = {
                                            LiquidDrawerContent(
                                                currentDestination = currentDestination,
                                                userProfile = uiState.userProfile,
                                                strings = strings,
                                                advancedModeEnabled = uiState.advancedModeEnabled,
                                                onNavigateToDestination = { dest ->
                                                    currentDestination = dest
                                                },
                                                onOpenPlaylists = {
                                                    currentDestination = AppDestination.LIBRARY
                                                    libraryInitialTab = com.example.presentation.screens.MainAppTab.PLAYLISTS
                                                },
                                                onOpenRadio = {
                                                    currentDestination = AppDestination.RADIO
                                                },
                                        onOpenVinylMode = {
                                            openVinylModeOnPlayer = true
                                            viewModel.setFullPlayerOpen(true)
                                        },
                                        onOpenProfile = {
                                            showUserProfileDialog = true
                                        },
                                        onOpenAbout = {
                                            showAboutDialog = true
                                        },
                                        onCloseDrawer = {
                                            coroutineScope.launch { drawerState.close() }
                                        }
                                    )
                                }
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                // Dynamic Liquid Shader Background Layer
                                if (uiState.isLiquidBackgroundEnabled) {
                                    LiquidShaderBackground(
                                        theme = uiState.theme,
                                        isPlaying = uiState.isPlaying,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                // Audio-Reactive Background Layer (Pulse, glow, and wave animations in sync with music beat)
                                if (uiState.isAudioReactiveEnabled) {
                                    AudioReactiveBackground(
                                        visualizerStateFlow = viewModel.visualizerState,
                                        isPlaying = uiState.isPlaying,
                                        theme = uiState.theme,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                // Cultural Background Watermark (Gzhel, Rushnyk, Petrykivka, Koshkar-muiz, Xiangyun, etc.)
                                com.example.presentation.components.CulturalBackgroundWatermark(
                                    style = com.example.presentation.theme.LocalCulturalStyle.current,
                                    isDark = colors.isDark,
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Foreground Root Content with System Bar + Cutout Safe Insets (keeps shaders/motifs full-bleed)
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                                ) {
                                // Permission Request Screen if permission is not granted and no tracks loaded
                                if (!uiState.isPermissionGranted && allTracks.isEmpty()) {
                                    PermissionScreen(
                                        strings = strings,
                                        onRequestPermission = { checkAndRequestPermissions() },
                                        onSelectFolder = { folderUri ->
                                            viewModel.scanFolder(folderUri)
                                            viewModel.setPermissionGranted(true)
                                        },
                                        onRetry = {
                                            checkAndRequestPermissions()
                                            viewModel.scanLocalMedia()
                                        }
                                    )
                                } else {
                                    // Main Navigation Flow — HarmonyOS 7 directional slide + fade with 0.8f spring
                                    AnimatedContent(
                                        targetState = currentDestination,
                                        transitionSpec = {
                                            fun tabOrder(dest: AppDestination): Int = when (dest) {
                                                AppDestination.LIBRARY -> 0
                                                AppDestination.VIDEO -> 1
                                                AppDestination.RADIO -> 2
                                                AppDestination.EQUALIZER -> 3
                                                AppDestination.SETTINGS -> 4
                                                AppDestination.PROFILE -> 5
                                            }
                                            val forward = tabOrder(targetState) >= tabOrder(initialState)
                                            val slideSpec = spring<IntOffset>(
                                                dampingRatio = 0.92f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                            val fadeSpec = spring<Float>(
                                                dampingRatio = 0.92f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                            (slideInHorizontally(
                                                initialOffsetX = { fullWidth ->
                                                    if (forward) fullWidth / 12 else -fullWidth / 12
                                                },
                                                animationSpec = slideSpec
                                            ) + fadeIn(animationSpec = fadeSpec)) togetherWith (slideOutHorizontally(
                                                targetOffsetX = { fullWidth ->
                                                    if (forward) -fullWidth / 16 else fullWidth / 16
                                                },
                                                animationSpec = slideSpec
                                            ) + fadeOut(animationSpec = fadeSpec))
                                        },
                                        label = "nav_transition"
                                    ) { destination ->
                                        when (destination) {
                                            AppDestination.LIBRARY -> {
                                                LibraryScreen(
                                                    tracks = allTracks,
                                                    playlists = playlists,
                                                    selectedPlaylist = uiState.selectedPlaylist,
                                                    playlistTracks = playlistTracks,
                                                    currentTrack = uiState.currentTrack,
                                                    isPlaying = uiState.isPlaying,
                                                    strings = strings,
                                                    language = uiState.language,
                                                    isScanning = uiState.isScanning,
                                                    scanMessage = uiState.scanMessage,
                                                    searchQuery = uiState.searchQuery,
                                                    sortMode = uiState.sortMode,
                                                    isFolderViewMode = uiState.isFolderViewMode,
                                                    selectedFolder = uiState.selectedFolder,
                                                    onSearchQueryChange = { viewModel.setSearchQuery(it) },
                                                    onSortModeChange = { viewModel.setSortMode(it) },
                                                    onToggleFolderViewMode = { viewModel.toggleFolderViewMode() },
                                                    onSelectFolder = { viewModel.selectFolder(it) },
                                                    onScanMedia = {
                                                        checkAndRequestPermissions()
                                                        viewModel.scanLocalMedia()
                                                    },
                                                    onScanFolder = { folderUri ->
                                                        viewModel.scanFolder(folderUri)
                                                    },
                                                    onTrackClick = { track, queue ->
                                                        viewModel.playTrack(track, queue)
                                                    },
                                                    onEditTags = { editingTrackForTags = it },
                                                    onDeleteTrack = { trackToDeletePermanently = it },
                                                    onOpenPlaylist = { playlist ->
                                                        viewModel.openPlaylist(playlist)
                                                    },
                                                    onClosePlaylist = {
                                                        viewModel.closePlaylist()
                                                    },
                                                    onCreatePlaylist = {
                                                        isCreatingSmartPlaylist = false
                                                        showCreatePlaylistDialog = true
                                                    },
                                                    onCreateSmartPlaylist = {
                                                        isCreatingSmartPlaylist = true
                                                        showCreatePlaylistDialog = true
                                                    },
                                                    onRenamePlaylist = { playlist ->
                                                        playlistToRename = playlist
                                                    },
                                                    onDeletePlaylist = { id ->
                                                        playlistIdToDelete = id
                                                    },
                                                    onAddTrackToPlaylist = { trackToAddToPlaylist = it },
                                                    onBulkAddTracksToPlaylist = { plId, trkIds ->
                                                        viewModel.addTracksToPlaylist(plId, trkIds)
                                                    },
                                                    onOpenAddTracksToPlaylistDialog = {
                                                        showSelectTracksForPlaylistDialog = true
                                                    },
                                                    onRemoveTrackFromPlaylist = { plId, trkId ->
                                                        viewModel.removeTrackFromPlaylist(plId, trkId)
                                                    },
                                                    onOpenEqualizerTab = {
                                                        viewModel.setEqSettingsSubTab(com.example.presentation.screens.EqSettingsSubTab.EQUALIZER)
                                                        currentDestination = AppDestination.EQUALIZER
                                                    },
                                                    userProfile = uiState.userProfile,
                                                    onOpenProfile = { showUserProfileDialog = true },
                                                    onOpenSupport = { showSupportDialog = true },
                                                    onOpenLegal = { type -> legalDialogType = type },
                                                    onConvertToFlac = { track -> viewModel.convertTrackToFlac(track) },
                                                    onOpenBatchConverter = { selectedTracks ->
                                                        viewModel.openBatchConverter(initialTracks = selectedTracks)
                                                    },
                                                    onGenerateWhisperSrt = { track -> viewModel.generateWhisperSrtForTrack(track) },
                                                    initialTab = libraryInitialTab,
                                                    advancedModeEnabled = uiState.advancedModeEnabled,
                                                    onOpenDrawer = { coroutineScope.launch { drawerState.open() } }
                                                )
                                            }

                                            AppDestination.PROFILE -> {
                                                showUserProfileDialog = true
                                                currentDestination = AppDestination.LIBRARY
                                            }
                                            AppDestination.VIDEO -> {
                                                VideoScreen(
                                                    viewModel = videoViewModel,
                                                    strings = strings,
                                                    userProfile = uiState.userProfile,
                                                    advancedModeEnabled = uiState.advancedModeEnabled,
                                                    onOpenProfile = { showUserProfileDialog = true },
                                                    onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                                    onConvertVideoToAudio = { video ->
                                                        viewModel.openBatchConverterForVideo(video)
                                                    },
                                                    onOpenBatchConverter = { videos ->
                                                        viewModel.openBatchConverter(initialVideos = videos)
                                                    },
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }

                                            AppDestination.RADIO -> {
                                                RadioScreen(
                                                    stations = radioStations,
                                                    currentTrack = uiState.currentTrack,
                                                    isPlaying = uiState.isPlaying,
                                                    isBuffering = uiState.isBuffering,
                                                    errorMessage = uiState.scanMessage,
                                                    strings = strings,
                                                    userProfile = uiState.userProfile,
                                                    onPlayStation = { viewModel.playRadioStation(it) },
                                                    onAddAndPlayStation = { name, url ->
                                                        viewModel.addAndPlayRadioStation(name, url)
                                                    },
                                                    onToggleFavorite = { viewModel.toggleRadioStationFavorite(it) },
                                                    onDeleteStation = { viewModel.deleteRadioStation(it) },
                                                    onTogglePlayPause = { viewModel.togglePlayPause() },
                                                    onOpenFullPlayer = { viewModel.setFullPlayerOpen(true) },
                                                    onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                                    onOpenProfile = { showUserProfileDialog = true },
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            }

                                            AppDestination.EQUALIZER, AppDestination.SETTINGS -> {
                                                val combinedPresets = remember(viewModel.builtInEqualizerPresets, customPresets) {
                                                    viewModel.builtInEqualizerPresets + customPresets
                                                }
                                                EqualizerScreen(
                                                    uiState = uiState,
                                                    presets = combinedPresets,
                                                    strings = strings,
                                                    selectedTab = uiState.activeEqSettingsSubTab,
                                                    onSelectSubTab = { viewModel.setEqSettingsSubTab(it) },
                                                    onBack = { currentDestination = AppDestination.LIBRARY },
                                                    onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                                                    onSelectPreset = { viewModel.setEqualizerPreset(it) },
                                                    onSaveCustomPreset = { name ->
                                                        viewModel.saveCustomPreset(name, uiState.equalizerGains)
                                                    },
                                                    onBandGainChange = { band, gain -> viewModel.setEqualizerBandGain(band, gain) },
                                                    onPreampChange = { viewModel.setPreampDb(it) },
                                                    onPitchChange = { viewModel.setPitch(it) },
                                                    onSpeedChange = { viewModel.setSpeed(it) },
                                                    onBassBoostChange = { viewModel.setBassBoost(it) },
                                                    onVirtualizerChange = { viewModel.setVirtualizer(it) },
                                                    onReplayGainChange = { viewModel.setReplayGain(it) },
                                                    onCrossfadeChange = { viewModel.setCrossfadeSeconds(it) },
                                                    onThemeChange = { viewModel.setTheme(it) },
                                                    onLanguageChange = { lang ->
                                                        viewModel.setLanguage(lang)
                                                        if (lang == com.example.domain.model.AppLanguage.CHINESE) {
                                                            android.widget.Toast.makeText(
                                                                this@MainActivity,
                                                                "恭喜你发现了这个彩蛋！(提示：这里没有宫保鸡丁，只有好音乐！)",
                                                                android.widget.Toast.LENGTH_LONG
                                                            ).show()
                                                        }
                                                    },
                                                    onVisualizerModeChange = { viewModel.setVisualizerMode(it) },
                                                    onScanMedia = {
                                                        checkAndRequestPermissions()
                                                        viewModel.scanLocalMedia()
                                                    },
                                                    onToggleLiquidBackground = { viewModel.toggleLiquidBackground(it) },
                                                    onToggleAudioReactiveBackground = { viewModel.toggleAudioReactiveBackground(it) },
                                                    onToggleClarityMode = { viewModel.toggleClarityMode(it) },
                                                    onToggleAutoDownloadCovers = { viewModel.toggleAutoDownloadCovers(it) },
                                                    onUpdateBubbleEnabled = { viewModel.updateBubbleEnabled(it) },
                                                    onUpdateBubblePosition = { viewModel.updateBubblePosition(it) },
                                                    onUpdateBubbleSize = { viewModel.updateBubbleSize(it) },
                                                    onUpdateBubbleTransparency = { viewModel.updateBubbleTransparency(it) },
                                                    onUpdateBubbleStyle = { viewModel.updateBubbleStyle(it) },
                                                    onUpdateBubbleShowOn = { viewModel.updateBubbleShowOn(it) },
                                                    onUpdateCameraPosition = { viewModel.updateCameraCutoutPosition(it) },
                                                    onToggleDynamicDrop = { viewModel.updateDynamicDropEnabled(it) },
                                                    onUiStyleChange = { viewModel.setUiStyle(it) },
                                                    onLimiterChange = { viewModel.setLimiterEnabled(it) },
                                                    onExciterChange = { viewModel.setHarmonicExciterEnabled(it) },
                                                    onStereoWidenerChange = { viewModel.setStereoWidenerEnabled(it) },
                                                    onNoiseSuppressorChange = { viewModel.setNoiseSuppressorEnabled(it) },
                                                    customMusicFolders = customFolders,
                                                    onAddMusicFolder = { viewModel.addCustomMusicFolder(it) },
                                                    onRemoveMusicFolder = { viewModel.removeCustomMusicFolder(it) },
                                                    onRescanCustomFolders = {
                                                        viewModel.rescanCustomFolders { count ->
                                                            android.widget.Toast.makeText(
                                                                activityContext,
                                                                if (count > 0) strings.scanFoundTracksFormat.format(count) else strings.scanNoNewTracks,
                                                                android.widget.Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    },
                                                    onCleanUpMissingFiles = {
                                                        viewModel.cleanUpMissingFiles(userInitiated = true) { count ->
                                                            android.widget.Toast.makeText(
                                                                activityContext,
                                                                if (count > 0) "${strings.cleanedUpTracks}$count" else strings.noMissingTracksFound,
                                                                android.widget.Toast.LENGTH_SHORT
                                                            ).show()
                                                        }
                                                    },
                                                    onExportProfile = { showUserProfileDialog = true },
                                                    onImportProfile = { showUserProfileDialog = true },
                                                    onOpenProfile = { showUserProfileDialog = true },
                                                    onSoftwareNoiseReductionChange = { viewModel.setSoftwareNoiseReductionLevel(it) },
                                                    onAmbientMaskingChange = { viewModel.setAmbientMaskingEnabled(it) },
                                                    onAcousticCocoonChange = { viewModel.setAcousticCocoonEnabled(it) },
                                                    onAcousticCocoonVolumeChange = { viewModel.setAcousticCocoonVolume(it) },
                                                    onSetPinLock = { pin -> viewModel.setPinLockCode(pin) },
                                                    onDisablePinLock = { viewModel.disablePinLock() },
                                                    onBiometricLockChange = { viewModel.setBiometricLockEnabled(it) },
                                                    onBiometricModeChange = { viewModel.setBiometricMode(it) },
                                                    onSensorPlacementChange = { viewModel.setSensorPlacement(it) },
                                                    onRestoreDefaultSmartPlaylists = { viewModel.restoreDefaultSmartPlaylists() },
                                                    onFloat32EngineChange = { viewModel.setFloat32EngineEnabled(it) },
                                                    onStudioDrcChange = { viewModel.setStudioDrcEnabled(it) },
                                                    onDownloadWhisperModel = { viewModel.downloadWhisperModel() },
                                                    onImportWhisperModel = { viewModel.importWhisperModel(it) },
                                                    onDeleteWhisperModel = { viewModel.deleteWhisperModel() },
                                                    onToggleTranslationPack = { viewModel.toggleTranslationLanguagePack(it) },
                                                    onTypewriterAnimationChange = { viewModel.setTypewriterAnimationEnabled(it) },
                                                    onAdvancedModeChange = { viewModel.setAdvancedModeEnabled(it) },
                                                    onGraphicsPerformanceModeChange = { viewModel.setGraphicsPerformanceMode(it) },
                                                    onOpenBatchConverter = {
                                                        viewModel.openBatchConverter(initialTracks = emptyList())
                                                    },
                                                    spectrumAmplitudesFlow = viewModel.spectrumAmplitudesFlow
                                                )
                                            }
                                        }
                                    }
                                }

                                // Bottom Navigation & Floating MiniPlayer
                                Column(
                                    modifier = Modifier
                                        .widthIn(max = 680.dp)
                                        .fillMaxWidth()
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                ) {
                                    val showMiniPlayer = !harmonyKeyboardController.isVisible && (
                                        currentDestination == AppDestination.LIBRARY ||
                                            (currentDestination == AppDestination.RADIO && uiState.currentTrack?.isRadioStream != true)
                                        ) && uiState.currentTrack != null && !uiState.isFullPlayerOpen
                                    AnimatedVisibility(
                                        visible = showMiniPlayer,
                                        enter = slideInVertically(
                                            initialOffsetY = { it / 7 },
                                            animationSpec = spring(
                                                dampingRatio = 0.92f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) + fadeIn(
                                            animationSpec = spring(
                                                dampingRatio = 0.92f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ),
                                        exit = slideOutVertically(
                                            targetOffsetY = { it / 10 },
                                            animationSpec = spring(
                                                dampingRatio = 0.92f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) + fadeOut(
                                            animationSpec = spring(
                                                dampingRatio = 0.92f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    ) {
                                        val miniProgressMs by viewModel.playbackPositionMsFlow.collectAsStateWithLifecycle()
                                        LiquidMiniPlayer(
                                            currentTrack = uiState.currentTrack,
                                            isPlaying = uiState.isPlaying,
                                            progressMs = miniProgressMs,
                                            durationMs = uiState.durationMs,
                                            onPlayPause = { viewModel.togglePlayPause() },
                                            onNext = { viewModel.playNext() },
                                            onPrevious = { viewModel.playPrevious() },
                                            onClick = { viewModel.setFullPlayerOpen(true) },
                                            strings = strings,
                                            modifier = Modifier
                                        )
                                    }

                                    if (!uiState.isFullPlayerOpen && !videoUiState.isFullPlayerOpen && !harmonyKeyboardController.isVisible) {
                                        LiquidBottomNavigation(
                                            currentDestination = currentDestination,
                                            onDestinationSelected = {
                                                if (it == AppDestination.PROFILE) {
                                                    showUserProfileDialog = true
                                                } else {
                                                    currentDestination = it
                                                }
                                            },
                                            strings = strings,
                                            advancedModeEnabled = uiState.advancedModeEnabled
                                        )
                                    }
                                }
                                }

                                if (uiState.advancedModeEnabled) {
                                    com.example.presentation.components.HarmonyInAppKeyboardOverlay(
                                        controller = harmonyKeyboardController,
                                        strings = strings,
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }

                                // Full Screen Liquid Glass Player Overlay
                                AnimatedVisibility(
                                    visible = uiState.isFullPlayerOpen,
                                    enter = slideInVertically(
                                        initialOffsetY = { it },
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
                                    exit = slideOutVertically(
                                        targetOffsetY = { it },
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
                                    MainPlayerScreen(
                                        uiState = uiState,
                                        strings = strings,
                                        initialVinylMode = openVinylModeOnPlayer,
                                        showEqualizerAction = uiState.advancedModeEnabled,
                                        onCollapse = {
                                            viewModel.setFullPlayerOpen(false)
                                            openVinylModeOnPlayer = false
                                        },
                                        onPlayPause = { viewModel.togglePlayPause() },
                                        onNext = { viewModel.playNext() },
                                        onPrevious = { viewModel.playPrevious() },
                                        onSeek = { viewModel.seekTo(it) },
                                        onVolumeChange = { viewModel.setVolume(it) },
                                        onSpeedChange = { viewModel.setSpeed(it) },
                                        onPitchChange = { viewModel.setPitch(it) },
                                        onToggleRepeat = { viewModel.toggleRepeat() },
                                        onToggleShuffle = { viewModel.toggleShuffle() },
                                        onToggleFavorite = { /* Not used */ },
                                        onOpenEqualizer = {
                                            viewModel.setFullPlayerOpen(false)
                                            currentDestination = AppDestination.EQUALIZER
                                        },
                                        onOpenTagEditor = {
                                            editingTrackForTags = uiState.currentTrack
                                        },
                                        onOpenSleepTimer = {
                                            showSleepTimerDialog = true
                                        },
                                        onSelectVisualizerMode = {
                                            viewModel.setVisualizerMode(it)
                                        },
                                        visualizerStateFlow = viewModel.visualizerState,
                                        playbackPositionMsFlow = viewModel.playbackPositionMsFlow,
                                        spectrumAmplitudesFlow = viewModel.spectrumAmplitudesFlow
                                    )
                                }

                                // Dialogs
                                if (showUserProfileDialog) {
                                    com.example.presentation.screens.UserProfileDialog(
                                        userProfile = uiState.userProfile,
                                        strings = strings,
                                        onSaveProfile = { profile ->
                                            viewModel.updateUserProfile(profile)
                                            if (!profile.isLoggedIn) {
                                                showUserProfileDialog = false
                                                showAuthScreen = true
                                            }
                                        },
                                        onExportProfile = onExportProfileClicked,
                                        onImportProfile = onImportProfileClicked,
                                        onDismiss = { showUserProfileDialog = false }
                                    )
                                }

                                exportResult?.let { result ->
                                    com.example.presentation.screens.ProfileExportDialog(
                                        exportResult = result,
                                        strings = strings,
                                        onDismiss = { exportResult = null }
                                    )
                                }
                                
                                if (showSupportDialog) {
                                    com.example.presentation.screens.SupportScreenDialog(
                                        strings = strings,
                                        onDismiss = { showSupportDialog = false }
                                    )
                                }
                                
                                legalDialogType?.let { type ->
                                    com.example.presentation.screens.LegalInfoDialog(
                                        type = type,
                                        strings = strings,
                                        onDismiss = { legalDialogType = null },
                                        onOpenSupport = { 
                                            legalDialogType = null
                                            showSupportDialog = true 
                                        }
                                    )
                                }

                                if (editingTrackForTags != null) {
                                    TagEditorDialog(
                                        track = editingTrackForTags!!,
                                        strings = strings,
                                        appLanguage = uiState.language,
                                        onDismiss = { editingTrackForTags = null },
                                        onSave = { title, artist, album, genre, year, trackNo ->
                                            viewModel.updateTrackTags(
                                                editingTrackForTags!!.id,
                                                title,
                                                artist,
                                                album,
                                                genre,
                                                year,
                                                trackNo
                                            )
                                        },
                                        onSelectCustomArtwork = { uri ->
                                            viewModel.setCustomArtwork(editingTrackForTags!!.id, uri)
                                        }
                                    )
                                }

                                if (trackToDeletePermanently != null) {
                                    DeleteTrackConfirmDialog(
                                        track = trackToDeletePermanently!!,
                                        strings = strings,
                                        onDismiss = { trackToDeletePermanently = null },
                                        onConfirmDelete = {
                                            viewModel.deleteTrackPermanently(trackToDeletePermanently!!)
                                        }
                                    )
                                }

                                if (trackToAddToPlaylist != null) {
                                    AddToPlaylistDialog(
                                        track = trackToAddToPlaylist!!,
                                        playlists = playlists,
                                        strings = strings,
                                        onDismiss = { trackToAddToPlaylist = null },
                                        onAddToPlaylist = { playlistId ->
                                            viewModel.addTrackToPlaylist(playlistId, trackToAddToPlaylist!!.id)
                                        },
                                        onCreateNewPlaylist = {
                                            showCreatePlaylistDialog = true
                                        }
                                    )
                                }

                                if (showSelectTracksForPlaylistDialog && uiState.selectedPlaylist != null) {
                                    val currentPlaylistTrackIds = remember(playlistTracks) {
                                        playlistTracks.map { it.id }.toSet()
                                    }
                                    SelectTracksForPlaylistDialog(
                                        allTracks = allTracks,
                                        existingTrackIds = currentPlaylistTrackIds,
                                        strings = strings,
                                        onDismiss = { showSelectTracksForPlaylistDialog = false },
                                        onConfirmAddTracks = { selectedTrackIds ->
                                            viewModel.addTracksToPlaylist(uiState.selectedPlaylist!!.id, selectedTrackIds)
                                        }
                                    )
                                }

                                if (playlistToRename != null) {
                                    RenamePlaylistDialog(
                                        currentName = playlistToRename!!.name,
                                        strings = strings,
                                        onDismiss = { playlistToRename = null },
                                        onRename = { newName ->
                                            viewModel.renamePlaylist(playlistToRename!!.id, newName)
                                        }
                                    )
                                }

                                if (playlistIdToDelete != null) {
                                    val plName = playlists.find { it.id == playlistIdToDelete }?.name ?: strings.defaultPlaylistFallback
                                    DeletePlaylistConfirmDialog(
                                        playlistName = plName,
                                        strings = strings,
                                        onDismiss = { playlistIdToDelete = null },
                                        onConfirmDelete = {
                                            viewModel.deletePlaylist(playlistIdToDelete!!)
                                            playlistIdToDelete = null
                                        }
                                    )
                                }

                                if (showSleepTimerDialog) {
                                    SleepTimerDialog(
                                        currentMinutesLeft = uiState.sleepTimerSecondsLeft,
                                        strings = strings,
                                        onDismiss = { showSleepTimerDialog = false },
                                        onStartTimer = { min, fade, stopAfter ->
                                            viewModel.startSleepTimer(min, fade, stopAfter)
                                        },
                                        onCancelTimer = {
                                            viewModel.cancelSleepTimer()
                                        }
                                    )
                                }

                                if (showCreatePlaylistDialog) {
                                    CreatePlaylistDialog(
                                        strings = strings,
                                        availableGenres = availableGenres,
                                        initialIsSmart = isCreatingSmartPlaylist,
                                        onDismiss = { showCreatePlaylistDialog = false },
                                        onCreate = { name, desc ->
                                            viewModel.createPlaylist(name, desc)
                                        },
                                        onCreateSmart = { name, desc, smartType, criteria, limit ->
                                            viewModel.createSmartPlaylist(name, desc, smartType, criteria, limit)
                                        }
                                    )
                                }

                                val flacStateSnapshot = uiState.flacConversionState
                                LaunchedEffect(flacStateSnapshot?.errorMessage, flacStateSnapshot?.isStorageWarning) {
                                    val errMsg = flacStateSnapshot?.errorMessage
                                    if (!errMsg.isNullOrBlank() && flacStateSnapshot.isStorageWarning) {
                                        android.widget.Toast.makeText(
                                            activityContext,
                                            errMsg,
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }

                                uiState.flacConversionState?.let { flacState ->
                                    com.example.presentation.dialogs.FlacConversionDialog(
                                        state = flacState,
                                        strings = strings,
                                        onStartConversion = { format, bitrateKbps, deleteOriginal ->
                                            viewModel.startAudioConversion(format, bitrateKbps, deleteOriginal)
                                        },
                                        onCancel = { viewModel.cancelFlacConversion() },
                                        onDismiss = { viewModel.dismissFlacConversionDialog() },
                                        onAddFiles = { uris -> viewModel.addBatchUris(uris) },
                                        onUnifiedFormatChange = { unified -> viewModel.setUnifiedBatchFormat(unified) },
                                        onBatchItemFormatChange = { itemId, fmt, br ->
                                            viewModel.setBatchItemFormat(itemId, fmt, br)
                                        },
                                        onBatchItemDeleteToggle = { itemId ->
                                            viewModel.toggleBatchItemDeleteOriginal(itemId)
                                        },
                                        onRemoveBatchItem = { itemId ->
                                            viewModel.removeBatchItem(itemId)
                                        }
                                    )
                                }

                                uiState.whisperSrtUiState?.let { srtState ->
                                    TrackWhisperSrtDialog(
                                        state = srtState,
                                        strings = strings,
                                        typewriterEnabled = uiState.typewriterAnimationEnabled,
                                        onDismiss = { viewModel.dismissWhisperSrtDialog() }
                                    )
                                }

                                if (showRadioStationsDialog) {
                                    RadioStationsDialog(
                                        strings = strings,
                                        currentTrack = uiState.currentTrack,
                                        isPlaying = uiState.isPlaying,
                                        onSelectStation = { radioTrack ->
                                            viewModel.playTrack(radioTrack)
                                        },
                                        onDismiss = { showRadioStationsDialog = false }
                                    )
                                }

                                if (showAboutDialog) {
                                    AboutDialog(
                                        strings = strings,
                                        language = uiState.language,
                                        onDismiss = { showAboutDialog = false }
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
            }
        }
    }
    }

    override fun onStart() {
        super.onStart()
        viewModel.reconnectToPlaybackSession()
        try {
            if (mediaControllerFuture == null) {
                val sessionToken = SessionToken(
                    this,
                    ComponentName(this, com.example.service.PlaybackService::class.java)
                )
                val future = MediaController.Builder(this, sessionToken).buildAsync()
                mediaControllerFuture = future
                future.addListener({
                    try {
                        future.get()
                        viewModel.reconnectToPlaybackSession()
                    } catch (t: Throwable) {
                        Log.w("MainActivity", "MediaController async connect skipped safely: ${t.message}")
                    }
                }, ContextCompat.getMainExecutor(this))
            }
        } catch (t: Throwable) {
            Log.w("MainActivity", "MediaController bind skipped safely: ${t.message}")
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val vState = videoViewModel.uiState.value
            if (vState.isFullPlayerOpen && vState.isPlaying) {
                runCatching {
                    val params = PictureInPictureParams.Builder()
                        .setAspectRatio(Rational(16, 9))
                        .build()
                    enterPictureInPictureMode(params)
                    videoViewModel.setPipActive(true)
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        videoViewModel.setPipActive(isInPictureInPictureMode)
    }

    override fun onStop() {
        super.onStop()
        viewModel.savePlaybackStateNow()
        val isPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) isInPictureInPictureMode else false
        val vState = videoViewModel.uiState.value
        if (!isPip && !vState.isBackgroundAudio && vState.isPlaying) {
            videoViewModel.pause()
        }
        mediaControllerFuture?.let { future ->
            runCatching { MediaController.releaseFuture(future) }
            mediaControllerFuture = null
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        val action = intent.action
        val data: Uri? = intent.data

        if (action == "com.aurionyx.laplayer.ACTION_PLAY_AT") {
            val incomingUri = intent.getStringExtra("extra_track_uri")
                ?.takeIf { it.isNotBlank() }
                ?.let { runCatching { Uri.parse(it) }.getOrNull() }
                ?: data

            // Cross-app playback accepts content URIs only. The sender must grant read access.
            if (incomingUri?.scheme != "content") {
                Log.w("MainActivity", "Rejected ecosystem handoff without a content URI")
                return
            }

            val canReadUri = runCatching {
                contentResolver.openAssetFileDescriptor(incomingUri, "r")?.use { true } ?: false
            }.getOrDefault(false)
            if (!canReadUri) {
                Log.w("MainActivity", "Rejected ecosystem handoff: URI is not readable")
                return
            }

            val title = intent.getStringExtra("extra_track_title")
                ?.takeIf { it.isNotBlank() }
                ?: incomingUri.lastPathSegment
                ?: "Shared audio"
            val duration = intent.getLongExtra("extra_duration_ms", 0L).coerceAtLeast(0L)
            val position = intent.getLongExtra("extra_position_ms", 0L).coerceAtLeast(0L)
            val track = Track(
                id = "aurionyx_handoff_${System.currentTimeMillis()}",
                title = title,
                artist = intent.getStringExtra("extra_artist")?.takeIf { it.isNotBlank() } ?: "LDock",
                album = "AURIONYX",
                durationMs = duration,
                uri = incomingUri.toString()
            )
            viewModel.playTrack(track, listOf(track))
            viewModel.setFullPlayerOpen(true)
            if (position > 0L) {
                Handler(Looper.getMainLooper()).postDelayed(
                    { viewModel.seekTo(position) },
                    700L
                )
            }
            return
        }

        if (Intent.ACTION_SEND_MULTIPLE == action) {
            val sharedUris = runCatching {
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
            }.getOrNull().orEmpty()
                .filter { it.scheme == "content" }
                .distinct()

            val sharedTracks = sharedUris.mapNotNull { uri ->
                val readable = runCatching {
                    contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                }.getOrDefault(false)
                val mime = runCatching { contentResolver.getType(uri) }.getOrNull().orEmpty()
                if (!readable || !mime.startsWith("audio/")) return@mapNotNull null
                Track(
                    id = "external_shared_${uri.hashCode()}_${System.currentTimeMillis()}",
                    title = uri.lastPathSegment ?: viewModel.strings.value.externalAudioFallback,
                    artist = viewModel.strings.value.localFileLabel,
                    album = viewModel.strings.value.importedAlbumLabel,
                    durationMs = 0L,
                    uri = uri.toString()
                )
            }
            if (sharedTracks.isNotEmpty()) {
                viewModel.playTrack(sharedTracks.first(), sharedTracks)
                viewModel.setFullPlayerOpen(true)
            } else {
                Log.w("MainActivity", "No readable audio items in shared collection")
            }
            return
        }

        val sharedStreamUri = if (Intent.ACTION_SEND == action) {
            runCatching { intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) }.getOrNull() ?: data
        } else {
            data
        }

        if ((Intent.ACTION_VIEW == action || Intent.ACTION_SEND == action) && sharedStreamUri != null) {
            // ACTION_SEND grants temporary access; persistable access is only attempted for VIEW.
            if (Intent.ACTION_VIEW == action) {
                try {
                    if (sharedStreamUri.scheme == "content") {
                        contentResolver.takePersistableUriPermission(
                            sharedStreamUri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                } catch (_: Exception) {}
            }

            try {
                val mime = intent.type ?: contentResolver.getType(sharedStreamUri) ?: ""
                val pathLower = (sharedStreamUri.lastPathSegment ?: "").lowercase()
                val isVideo = mime.startsWith("video/") ||
                        pathLower.endsWith(".mp4") || pathLower.endsWith(".mkv") ||
                        pathLower.endsWith(".webm") || pathLower.endsWith(".avi") ||
                        pathLower.endsWith(".mov") || pathLower.endsWith(".3gp")

                val localized = viewModel.strings.value
                if (isVideo) {
                    val video = com.example.domain.model.Video(
                        id = "external_video_${System.currentTimeMillis()}",
                        title = sharedStreamUri.lastPathSegment ?: localized.externalVideoFallback,
                        filePath = sharedStreamUri.toString(),
                        duration = 0L,
                        folderName = localized.externalVideoFallback
                    )
                    videoViewModel.playVideo(video)
                } else {
                    val track = Track(
                        id = "external_${System.currentTimeMillis()}",
                        title = sharedStreamUri.lastPathSegment ?: localized.externalAudioFallback,
                        artist = localized.localFileLabel,
                        album = localized.importedAlbumLabel,
                        durationMs = 0L,
                        uri = sharedStreamUri.toString()
                    )
                    viewModel.playTrack(track, listOf(track))
                    viewModel.setFullPlayerOpen(true)
                }
            } catch (t: Throwable) {
                Log.e("MainActivity", "Failed handling incoming media intent", t)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        return when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_HEADSETHOOK -> {
                viewModel.togglePlayPause()
                true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY -> {
                if (!viewModel.uiState.value.isPlaying) viewModel.togglePlayPause()
                true
            }
            KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                if (viewModel.uiState.value.isPlaying) viewModel.togglePlayPause()
                true
            }
            KeyEvent.KEYCODE_MEDIA_NEXT -> {
                viewModel.playNext()
                true
            }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                viewModel.playPrevious()
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    private fun hasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun checkAndRequestPermissions() {
        val permissions = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.READ_MEDIA_AUDIO)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.READ_MEDIA_VIDEO)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                permissions.add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }

        if (permissions.isNotEmpty()) {
            requestPermissionLauncher.launch(permissions.toTypedArray())
        }
    }
}
