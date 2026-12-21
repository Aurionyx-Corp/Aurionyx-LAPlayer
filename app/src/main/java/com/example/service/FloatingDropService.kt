@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.DisplayCutout
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.data.engine.LiquidAudioEngine
import com.example.data.preferences.PlayerPreferences
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.domain.model.BubbleSettings
import com.example.domain.model.BubbleShowOn
import com.example.domain.model.CameraCutoutPosition
import com.example.domain.model.Track
import com.example.presentation.components.DynamicDropOverlay
import com.example.presentation.localization.LocalizedStrings
import com.example.presentation.theme.AdaptiveColorExtractor
import com.example.presentation.theme.LiquidGlassTheme
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

private const val TAG = "FloatingDropService"
private const val NOTIFICATION_ID = 2005
private const val CHANNEL_ID = "dynamic_drop_overlay_channel"

private class ServiceLifecycleOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    init {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun destroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}

@androidx.media3.common.util.UnstableApi
class FloatingDropService : Service() {

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, FloatingDropService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start FloatingDropService: ${e.message}")
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingDropService::class.java)
            try {
                context.stopService(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to stop FloatingDropService: ${e.message}")
            }
        }
    }

    private var windowManager: WindowManager? = null
    private var composeView: ComposeView? = null
    private var lifecycleOwner: ServiceLifecycleOwner? = null
    private lateinit var windowLayoutParams: WindowManager.LayoutParams

    private lateinit var engine: LiquidAudioEngine
    private lateinit var preferences: PlayerPreferences
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var currentSettings by mutableStateOf(BubbleSettings())
    private var currentTrackState by mutableStateOf<Track?>(null)
    private var isPlayingState by mutableStateOf(false)
    private var currentTheme by mutableStateOf(AppTheme.WATER_ON_SAND)
    private var currentLanguage by mutableStateOf(AppLanguage.RUSSIAN)
    private var adaptiveColorState by mutableStateOf<Color?>(null)
    private var isOverlayAttached = false
    private var isExpandedState by mutableStateOf(false)
    private var cameraCutoutRect: Rect? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()

        // 1. Safe overlay permission check - DO NOT CRASH if denied
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Log.w(TAG, "Overlay permission not granted. Stopping FloatingDropService.")
            stopSelf()
            return
        }

        // 2. Shared singleton ExoPlayer engine & preferences
        engine = LiquidAudioEngine.getInstance(this)
        preferences = PlayerPreferences(this)
        currentLanguage = AppLanguage.fromCode(java.util.Locale.getDefault().language)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        // 3. Start foreground notification for Android background execution
        startForegroundNotification()

        // 4. Create and attach overlay ComposeView
        initOverlayView()

        // 5. Observe playback & preferences
        observeData()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundNotification()
        return START_STICKY
    }

    private fun startForegroundNotification() {
        val strings = LocalizedStrings.get(currentLanguage)
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                strings.dynamicDropChannelName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = strings.dynamicDropChannelDesc
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(strings.dynamicDropTitle)
            .setContentText(strings.dynamicDropOverlaySubtitle)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateCameraCutout(cutout: DisplayCutout?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || cutout == null) return
        val screenHeight = resources.displayMetrics.heightPixels
        val topCutout = cutout.boundingRects.filter { rect ->
            rect.top <= dpToPx(24) || rect.centerY() < screenHeight / 4
        }.minByOrNull { it.top } ?: cutout.boundingRects.firstOrNull()

        if (topCutout != null && topCutout != cameraCutoutRect) {
            cameraCutoutRect = topCutout
            if (!isExpandedState && isOverlayAttached) {
                applyWindowPosition(isExpanded = false)
            }
        }
    }

    private fun getAnchorX(
        position: CameraCutoutPosition,
        viewWidth: Int,
        screenWidth: Int
    ): Int {
        val cutout = cameraCutoutRect
        val minX = dpToPx(8)
        val maxX = (screenWidth - viewWidth - dpToPx(8)).coerceAtLeast(minX)

        return when (position) {
            CameraCutoutPosition.CENTER -> {
                if (cutout != null) {
                    // Exact camera cutout centering: align drop's center with the physical camera hole center
                    val cameraCenterX = cutout.centerX()
                    (cameraCenterX - (viewWidth / 2)).coerceIn(minX, maxX)
                } else {
                    (screenWidth - viewWidth) / 2
                }
            }
            CameraCutoutPosition.LEFT -> {
                // If the camera is physically on the left (e.g. Galaxy S10e punch-hole)
                if (cutout != null && cutout.centerX() < screenWidth * 0.35f) {
                    (cutout.centerX() - (viewWidth / 2)).coerceIn(minX, maxX)
                } else {
                    // Dock to the left while avoiding the system clock (status bar clock occupies 0..68dp)
                    dpToPx(76).coerceIn(minX, maxX)
                }
            }
            CameraCutoutPosition.RIGHT -> {
                // If the camera is physically on the right (e.g. Galaxy S10+ punch-hole)
                if (cutout != null && cutout.centerX() > screenWidth * 0.65f) {
                    (cutout.centerX() - (viewWidth / 2)).coerceIn(minX, maxX)
                } else {
                    (screenWidth - viewWidth - dpToPx(16)).coerceIn(minX, maxX)
                }
            }
        }
    }

    private fun applyWindowPosition(isExpanded: Boolean) {
        val wm = windowManager ?: return
        val view = composeView ?: return
        if (!isOverlayAttached) return

        val screenWidth = resources.displayMetrics.widthPixels
        val targetWidth = if (isExpanded) {
            dpToPx(350).coerceAtMost(screenWidth - dpToPx(16))
        } else {
            dpToPx(72)
        }
        val targetHeight = if (isExpanded) dpToPx(80) else dpToPx(96)
        val targetX = 0
        val targetY = 0

        val hasChanged = windowLayoutParams.width != targetWidth ||
            windowLayoutParams.height != targetHeight ||
            windowLayoutParams.x != targetX ||
            windowLayoutParams.y != targetY ||
            windowLayoutParams.gravity != (Gravity.TOP or Gravity.CENTER_HORIZONTAL)

        if (hasChanged) {
            windowLayoutParams.width = targetWidth
            windowLayoutParams.height = targetHeight
            windowLayoutParams.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            windowLayoutParams.x = targetX
            windowLayoutParams.y = targetY

            try {
                wm.updateViewLayout(view, windowLayoutParams)
            } catch (_: Exception) {}
        }
    }

    private fun initOverlayView() {
        val wm = windowManager ?: return
        if (composeView != null) return

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val collapsedW = dpToPx(72)
        val collapsedH = dpToPx(96)

        windowLayoutParams = WindowManager.LayoutParams(
            collapsedW,
            collapsedH,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val owner = ServiceLifecycleOwner()
        lifecycleOwner = owner

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                setOnApplyWindowInsetsListener { _, insets ->
                    val cutout = insets.displayCutout
                    if (cutout != null) {
                        updateCameraCutout(cutout)
                    }
                    insets
                }

                addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                    override fun onViewAttachedToWindow(v: View) {
                        val cutout = v.rootWindowInsets?.displayCutout
                        if (cutout != null) {
                            updateCameraCutout(cutout)
                        }
                    }
                    override fun onViewDetachedFromWindow(v: View) {}
                })
            }

            setContent {
                LiquidGlassTheme(appTheme = currentTheme, language = currentLanguage) {
                    val track = currentTrackState
                    val strings = LocalizedStrings.get(currentLanguage)
                    if (track != null) {
                        DynamicDropOverlay(
                            currentTrack = track,
                            isPlaying = isPlayingState,
                            cameraPosition = currentSettings.cameraPosition,
                            adaptiveColor = adaptiveColorState,
                            onTogglePlayPause = { engine.togglePlayPause() },
                            onPlayNext = { engine.playerWrapper.seekToNext() },
                            onPlayPrevious = { engine.playerWrapper.seekToPrevious() },
                            strings = strings,
                            onOpenFullPlayer = {
                                val intent = Intent(this@FloatingDropService, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                                }
                                startActivity(intent)
                            },
                            onExpandedChanged = { expanded ->
                                isExpandedState = expanded
                                applyWindowPosition(expanded)
                            },
                            onDragDelta = { delta ->
                                val currentWm = windowManager ?: return@DynamicDropOverlay
                                val v = composeView ?: return@DynamicDropOverlay
                                if (!isExpandedState) {
                                    val currentScreenWidth = resources.displayMetrics.widthPixels
                                    val currentW = windowLayoutParams.width
                                    val minX = dpToPx(8)
                                    val maxX = currentScreenWidth - currentW - dpToPx(8)
                                    windowLayoutParams.x = (windowLayoutParams.x + delta.toInt()).coerceIn(minX, maxX)
                                    try {
                                        currentWm.updateViewLayout(v, windowLayoutParams)
                                    } catch (_: Exception) {}
                                }
                            },
                            onDragRelease = {
                                val currentWm = windowManager ?: return@DynamicDropOverlay
                                val v = composeView ?: return@DynamicDropOverlay
                                if (!isExpandedState) {
                                    val currentScreenWidth = resources.displayMetrics.widthPixels
                                    val currentW = windowLayoutParams.width
                                    val centerX = getAnchorX(CameraCutoutPosition.CENTER, currentW, currentScreenWidth)
                                    val currentX = windowLayoutParams.x

                                    serviceScope.launch {
                                        val animX = Animatable(currentX.toFloat())
                                        animX.animateTo(
                                            targetValue = centerX.toFloat(),
                                            animationSpec = spring(
                                                dampingRatio = 0.65f,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) {
                                            windowLayoutParams.x = value.toInt()
                                            try {
                                                currentWm.updateViewLayout(v, windowLayoutParams)
                                            } catch (_: Exception) {}
                                        }
                                        preferences.updateCameraCutoutPosition(CameraCutoutPosition.CENTER)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        composeView = view

        try {
            wm.addView(view, windowLayoutParams)
            isOverlayAttached = true
        } catch (e: Exception) {
            Log.e(TAG, "Error adding overlay view to WindowManager: ${e.message}", e)
        }
    }

    private fun updateWindowSize(expanded: Boolean) {
        applyWindowPosition(expanded)
    }

    private fun observeData() {
        serviceScope.launch {
            preferences.settingsFlow.collectLatest { settings ->
                currentSettings = settings.bubbleSettings
                currentTheme = settings.theme
                currentLanguage = settings.language
                checkVisibilityAndPosition()
            }
        }

        serviceScope.launch {
            engine.isPlaying.collectLatest { playing ->
                isPlayingState = playing
                checkVisibilityAndPosition()
            }
        }

        serviceScope.launch {
            engine.currentTrackFlow.collectLatest { track ->
                currentTrackState = track
                if (track != null) {
                    val colors = AdaptiveColorExtractor.extractFromUri(this@FloatingDropService, track.albumArtUri)
                    adaptiveColorState = colors?.primary ?: colors?.accent
                } else {
                    adaptiveColorState = null
                }
                checkVisibilityAndPosition()
            }
        }
    }

    private fun checkVisibilityAndPosition() {
        val shouldShow = currentSettings.isDynamicDropEnabled &&
            (currentSettings.showOn == BubbleShowOn.ALWAYS || (currentSettings.showOn == BubbleShowOn.ONLY_PLAYING && isPlayingState)) &&
            currentTrackState != null

        val wm = windowManager ?: return
        val view = composeView ?: return

        if (shouldShow && !isOverlayAttached) {
            try {
                val screenWidth = resources.displayMetrics.widthPixels
                val targetWidth = if (isExpandedState) {
                    dpToPx(350).coerceAtMost(screenWidth - dpToPx(16))
                } else {
                    dpToPx(72)
                }
                val targetHeight = if (isExpandedState) dpToPx(80) else dpToPx(96)
                windowLayoutParams.width = targetWidth
                windowLayoutParams.height = targetHeight
                windowLayoutParams.gravity = Gravity.TOP or Gravity.START
                windowLayoutParams.y = 0
                windowLayoutParams.x = if (isExpandedState) {
                    (screenWidth - targetWidth) / 2
                } else {
                    getAnchorX(currentSettings.cameraPosition, targetWidth, screenWidth)
                }
                wm.addView(view, windowLayoutParams)
                isOverlayAttached = true
            } catch (_: Exception) {}
        } else if (!shouldShow && isOverlayAttached) {
            try {
                wm.removeView(view)
                isOverlayAttached = false
            } catch (_: Exception) {}
        } else if (shouldShow && isOverlayAttached) {
            applyWindowPosition(isExpandedState)
        }
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        val wm = windowManager
        val view = composeView
        if (wm != null && view != null && isOverlayAttached) {
            try {
                wm.removeView(view)
            } catch (e: Exception) {
                Log.w(TAG, "Error removing overlay view in onDestroy: ${e.message}")
            }
        }
        lifecycleOwner?.destroy()
        lifecycleOwner = null
        composeView = null
        isOverlayAttached = false
        super.onDestroy()
    }
}
