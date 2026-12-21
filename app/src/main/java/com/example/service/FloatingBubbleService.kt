package com.example.service

import android.animation.ValueAnimator
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.DisplayMetrics
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.MainActivity
import com.example.data.engine.LiquidAudioEngine
import com.example.data.preferences.PlayerPreferences
import com.example.domain.model.BubblePosition
import com.example.domain.model.BubbleSettings
import com.example.domain.model.BubbleShowOn
import com.example.domain.model.BubbleSize
import com.example.domain.model.BubbleStyle
import com.example.domain.model.Track
import com.example.util.EmbeddedArtworkHelper
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val TAG = "FloatingBubbleService"

class FloatingBubbleService : Service() {

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, FloatingBubbleService::class.java)
            try {
                context.startService(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start FloatingBubbleService: ${e.message}", e)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingBubbleService::class.java)
            try {
                context.stopService(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to stop FloatingBubbleService: ${e.message}", e)
            }
        }
    }

    private var windowManager: WindowManager? = null
    private var rootView: FrameLayout? = null
    private var bubbleContainer: FrameLayout? = null
    private var miniPlayerContainer: LinearLayout? = null

    private var bubbleIcon: ImageView? = null
    private var miniCover: ImageView? = null
    private var miniTitle: TextView? = null
    private var miniArtist: TextView? = null
    private var miniPlayPause: ImageView? = null

    private lateinit var layoutParams: WindowManager.LayoutParams
    private lateinit var engine: LiquidAudioEngine
    private lateinit var preferences: PlayerPreferences

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val handler = Handler(Looper.getMainLooper())

    private var currentSettings = BubbleSettings()
    private var isExpanded = false
    private var isDragging = false
    private var pulseAnimator: ValueAnimator? = null

    private val autoCollapseRunnable = Runnable {
        if (isExpanded) {
            collapseToBubble()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            Log.w(TAG, "Overlay permission not granted. Stopping FloatingBubbleService.")
            stopSelf()
            return
        }

        engine = LiquidAudioEngine.getInstance(this)
        preferences = PlayerPreferences(this)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        initViews()
        observeData()
    }

    private fun initViews() {
        val wm = windowManager ?: return

        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels

        val initialX = if (currentSettings.position == BubblePosition.LEFT) 20 else screenWidth - dpToPx(76)
        val initialY = screenHeight / 3

        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initialX
            y = initialY
        }

        val root = FrameLayout(this)
        rootView = root

        createBubbleView(root)
        createMiniPlayerView(root)

        // Set initial visibility: bubble visible, mini player collapsed
        bubbleContainer?.visibility = View.VISIBLE
        miniPlayerContainer?.visibility = View.GONE

        try {
            wm.addView(root, layoutParams)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to add overlay view to WindowManager: ${e.message}", e)
            stopSelf()
        }
    }

    private fun createBubbleView(parent: FrameLayout) {
        val bubble = FrameLayout(this)
        bubbleContainer = bubble

        val sizePx = dpToPx(currentSettings.size.dp)
        val lp = FrameLayout.LayoutParams(sizePx, sizePx)
        bubble.layoutParams = lp

        applyBubbleStyle(bubble)

        // Vector 24dp music note icon centered, pure white with soft glow
        val iconSizePx = dpToPx(24)
        val iconLp = FrameLayout.LayoutParams(iconSizePx, iconSizePx, Gravity.CENTER)
        val icon = ImageView(this).apply {
            setImageResource(com.example.R.drawable.ic_bubble_music_note)
            setColorFilter(Color.WHITE)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        bubbleIcon = icon
        bubble.addView(icon, iconLp)

        setupBubbleTouchListener(bubble)
        parent.addView(bubble)
    }

    private fun applyBubbleStyle(bubble: FrameLayout) {
        val shape = GradientDrawable()
        shape.shape = GradientDrawable.OVAL

        val alphaInt = (currentSettings.transparency.coerceIn(0.3f, 0.95f) * 255).toInt()

        when (currentSettings.style) {
            BubbleStyle.GLASS -> {
                // Liquid Glass: rgba(255,255,255,0.10) with emerald green glow and 1dp border rgba(255,255,255,0.15)
                shape.setColor(Color.argb((alphaInt * 0.38f).toInt().coerceIn(25, 95), 255, 255, 255))
                shape.setStroke(dpToPx(1f), Color.argb(130, 16, 185, 129)) // Theme green accent
            }
            BubbleStyle.SOLID -> {
                // Solid: Opaque dark slate with green accent border
                shape.setColor(Color.rgb(15, 23, 42))
                shape.setStroke(dpToPx(1.5f), Color.parseColor("#10B981"))
            }
            BubbleStyle.MINIMAL -> {
                // Minimal: Light translucent icon disc
                val minAlpha = (alphaInt * 0.25f).toInt().coerceIn(15, 60)
                shape.setColor(Color.argb(minAlpha, 255, 255, 255))
                shape.setStroke(dpToPx(1f), Color.argb(40, 255, 255, 255))
            }
        }
        bubble.background = shape
        bubble.elevation = dpToPx(8).toFloat()
    }

    private fun createMiniPlayerView(parent: FrameLayout) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dpToPx(12)
            setPadding(pad, pad, pad, pad)
            layoutParams = FrameLayout.LayoutParams(dpToPx(280), FrameLayout.LayoutParams.WRAP_CONTENT)
        }
        miniPlayerContainer = panel

        // Glassmorphic panel background
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(20).toFloat()
            val alphaInt = (currentSettings.transparency.coerceIn(0.4f, 0.95f) * 255).toInt()
            setColor(Color.argb(alphaInt, 15, 23, 42))
            setStroke(dpToPx(1.5f), Color.argb(180, 0, 229, 255))
        }
        panel.background = bg
        panel.elevation = dpToPx(12).toFloat()

        // Row 1: Artwork + Title/Artist + Close Button
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        // Cover artwork
        val cover = ImageView(this).apply {
            val s = dpToPx(44)
            layoutParams = LinearLayout.LayoutParams(s, s)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(android.R.drawable.ic_media_play)
            setColorFilter(Color.parseColor("#00E5FF"))
            val cbg = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(10).toFloat()
                setColor(Color.argb(100, 30, 41, 59))
            }
            background = cbg
            clipToOutline = true
        }
        miniCover = cover
        topRow.addView(cover)

        // Text container
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dpToPx(10)
                marginEnd = dpToPx(8)
            }
        }

        val title = TextView(this).apply {
            text = "LAPlayer"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
            isSelected = true
        }
        miniTitle = title
        textCol.addView(title)

        val artist = TextView(this).apply {
            text = "Aurionyx"
            setTextColor(Color.parseColor("#00E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        miniArtist = artist
        textCol.addView(artist)

        topRow.addView(textCol)

        // Collapse / Close button
        val closeBtn = ImageView(this).apply {
            val s = dpToPx(28)
            layoutParams = LinearLayout.LayoutParams(s, s)
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setColorFilter(Color.parseColor("#94A3B8"))
            setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4))
            setOnClickListener {
                collapseToBubble()
            }
        }
        topRow.addView(closeBtn)

        panel.addView(topRow)

        // Row 2: Controls (Previous, Play/Pause, Next)
        val controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dpToPx(10)
            }
        }

        // Prev Button
        val prevBtn = ImageView(this).apply {
            val s = dpToPx(36)
            layoutParams = LinearLayout.LayoutParams(s, s)
            setImageResource(android.R.drawable.ic_media_previous)
            setColorFilter(Color.WHITE)
            setPadding(dpToPx(6), dpToPx(6), dpToPx(6), dpToPx(6))
            setOnClickListener {
                resetAutoCollapseTimer()
                engine.onPlayPrevious?.invoke()
            }
        }
        controlsRow.addView(prevBtn)

        // Play/Pause Button
        val playBtn = ImageView(this).apply {
            val s = dpToPx(42)
            layoutParams = LinearLayout.LayoutParams(s, s).apply {
                marginStart = dpToPx(20)
                marginEnd = dpToPx(20)
            }
            setImageResource(android.R.drawable.ic_media_play)
            setColorFilter(Color.parseColor("#10B981"))
            val pbg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(80, 16, 185, 129))
                setStroke(dpToPx(1f), Color.parseColor("#10B981"))
            }
            background = pbg
            setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8))
            setOnClickListener {
                resetAutoCollapseTimer()
                engine.togglePlayPause()
            }
        }
        miniPlayPause = playBtn
        controlsRow.addView(playBtn)

        // Next Button
        val nextBtn = ImageView(this).apply {
            val s = dpToPx(36)
            layoutParams = LinearLayout.LayoutParams(s, s)
            setImageResource(android.R.drawable.ic_media_next)
            setColorFilter(Color.WHITE)
            setPadding(dpToPx(6), dpToPx(6), dpToPx(6), dpToPx(6))
            setOnClickListener {
                resetAutoCollapseTimer()
                engine.onPlayNext?.invoke()
            }
        }
        controlsRow.addView(nextBtn)

        panel.addView(controlsRow)

        // Clicking on title or artwork launches main player
        topRow.setOnClickListener {
            openMainActivity()
        }

        parent.addView(panel)
    }

    private fun setupBubbleTouchListener(bubble: FrameLayout) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var touchStartTime = 0L

        bubble.setOnTouchListener { _, event ->
            val wm = windowManager ?: return@setOnTouchListener false

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x
                    initialY = layoutParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    touchStartTime = System.currentTimeMillis()
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()

                    if (abs(dx) > dpToPx(6) || abs(dy) > dpToPx(6)) {
                        isDragging = true
                    }

                    if (isDragging) {
                        layoutParams.x = initialX + dx
                        layoutParams.y = initialY + dy
                        try {
                            wm.updateViewLayout(rootView, layoutParams)
                        } catch (_: Exception) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val duration = System.currentTimeMillis() - touchStartTime
                    if (!isDragging && duration < 300) {
                        // Single Tap: expand to mini player
                        expandToMiniPlayer()
                    } else if (isDragging) {
                        snapToEdge()
                    }
                    isDragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun expandToMiniPlayer() {
        isExpanded = true
        bubbleContainer?.visibility = View.GONE
        miniPlayerContainer?.visibility = View.VISIBLE

        // Reposition if offscreen
        val wm = windowManager ?: return
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val panelWidth = dpToPx(280)

        if (layoutParams.x + panelWidth > screenWidth) {
            layoutParams.x = screenWidth - panelWidth - dpToPx(16)
        }
        if (layoutParams.x < dpToPx(16)) {
            layoutParams.x = dpToPx(16)
        }

        try {
            wm.updateViewLayout(rootView, layoutParams)
        } catch (_: Exception) {}

        resetAutoCollapseTimer()
    }

    private fun collapseToBubble() {
        isExpanded = false
        handler.removeCallbacks(autoCollapseRunnable)
        miniPlayerContainer?.visibility = View.GONE
        bubbleContainer?.visibility = View.VISIBLE
        snapToEdge()
    }

    private fun resetAutoCollapseTimer() {
        handler.removeCallbacks(autoCollapseRunnable)
        handler.postDelayed(autoCollapseRunnable, 5000)
    }

    private fun snapToEdge() {
        val wm = windowManager ?: return
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val bubbleWidth = if (isExpanded) dpToPx(280) else dpToPx(currentSettings.size.dp)

        val currentX = layoutParams.x
        val targetX = if (currentX + bubbleWidth / 2 < screenWidth / 2) {
            dpToPx(12)
        } else {
            screenWidth - bubbleWidth - dpToPx(12)
        }

        val animator = ValueAnimator.ofInt(currentX, targetX).apply {
            duration = 280
            interpolator = OvershootInterpolator(0.9f)
            addUpdateListener { va ->
                layoutParams.x = va.animatedValue as Int
                try {
                    wm.updateViewLayout(rootView, layoutParams)
                } catch (_: Exception) {}
            }
        }
        animator.start()
    }

    private fun observeData() {
        // Observe Bubble Settings
        serviceScope.launch {
            preferences.settingsFlow.collectLatest { settings ->
                currentSettings = settings.bubbleSettings
                updateSettingsInViews()
            }
        }

        // Observe Playback State
        serviceScope.launch {
            engine.isPlaying.collectLatest { isPlaying ->
                updatePlaybackState(isPlaying)
            }
        }

        // Observe Track Info
        serviceScope.launch {
            engine.currentTrackFlow.collectLatest { track ->
                updateTrackInfo(track)
            }
        }

        // Observe Spectrum for Audio-Reactive Pulse
        serviceScope.launch {
            engine.spectrumAmplitudes.collectLatest { amps ->
                if (engine.isPlaying.value && !isExpanded) {
                    val bassEnergy = amps.take(4).average().toFloat().coerceIn(0.1f, 1.0f)
                    applyAudioReactivePulse(bassEnergy)
                }
            }
        }
    }

    private fun updateSettingsInViews() {
        if (!currentSettings.isEnabled || currentSettings.showOn == BubbleShowOn.NEVER) {
            stopSelf()
            return
        }

        if (currentSettings.showOn == BubbleShowOn.ONLY_PLAYING && !engine.isPlaying.value) {
            rootView?.visibility = View.GONE
        } else {
            rootView?.visibility = View.VISIBLE
        }

        val bubble = bubbleContainer ?: return
        val sizePx = dpToPx(currentSettings.size.dp)
        bubble.layoutParams = FrameLayout.LayoutParams(sizePx, sizePx)
        applyBubbleStyle(bubble)

        val wm = windowManager ?: return
        try {
            wm.updateViewLayout(rootView, layoutParams)
        } catch (_: Exception) {}
    }

    private fun updatePlaybackState(isPlaying: Boolean) {
        if (currentSettings.showOn == BubbleShowOn.ONLY_PLAYING) {
            rootView?.visibility = if (isPlaying) View.VISIBLE else View.GONE
        }

        miniPlayPause?.setImageResource(
            if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        )

        if (isPlaying) {
            startPulseAnimation()
        } else {
            stopPulseAnimation()
        }
    }

    private fun updateTrackInfo(track: Track?) {
        val titleText = track?.title ?: "LAPlayer"
        val artistText = track?.artist ?: "Aurionyx High-Fidelity"

        miniTitle?.text = titleText
        miniArtist?.text = artistText

        // Load album artwork for mini player in background
        serviceScope.launch(Dispatchers.IO) {
            val bitmap = resolveArtworkBitmap(track)
            withContext(Dispatchers.Main) {
                // Keep the bubble icon as the clean vector music note in white
                bubbleIcon?.setImageResource(com.example.R.drawable.ic_bubble_music_note)
                bubbleIcon?.setColorFilter(Color.WHITE)

                if (bitmap != null) {
                    miniCover?.setImageBitmap(bitmap)
                    miniCover?.clearColorFilter()
                } else {
                    miniCover?.setImageResource(com.example.R.drawable.ic_bubble_music_note)
                    miniCover?.setColorFilter(Color.WHITE)
                }
            }
        }
    }

    private fun startPulseAnimation() {
        if (pulseAnimator != null) return
        pulseAnimator = ValueAnimator.ofFloat(1.0f, 1.10f).apply {
            duration = 850
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { va ->
                val scale = va.animatedValue as Float
                if (!isExpanded) {
                    bubbleIcon?.scaleX = scale
                    bubbleIcon?.scaleY = scale
                    bubbleContainer?.scaleX = 1.0f + (scale - 1.0f) * 0.45f
                    bubbleContainer?.scaleY = 1.0f + (scale - 1.0f) * 0.45f
                }
            }
        }
        pulseAnimator?.start()
    }

    private fun stopPulseAnimation() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        bubbleIcon?.scaleX = 1.0f
        bubbleIcon?.scaleY = 1.0f
        bubbleContainer?.scaleX = 1.0f
        bubbleContainer?.scaleY = 1.0f
    }

    private fun applyAudioReactivePulse(energy: Float) {
        val targetScale = 1.0f + (energy * 0.16f).coerceIn(0f, 0.18f)
        bubbleIcon?.scaleX = targetScale
        bubbleIcon?.scaleY = targetScale
        bubbleContainer?.scaleX = 1.0f + (energy * 0.08f).coerceIn(0f, 0.10f)
        bubbleContainer?.scaleY = 1.0f + (energy * 0.08f).coerceIn(0f, 0.10f)
    }

    private fun resolveArtworkBitmap(track: Track?): Bitmap? {
        if (track == null) return null
        val artUri = track.albumArtUri
        if (!artUri.isNullOrBlank()) {
            try {
                if (artUri.startsWith("content://")) {
                    contentResolver.openInputStream(Uri.parse(artUri))?.use {
                        return BitmapFactory.decodeStream(it)
                    }
                } else if (artUri.startsWith("file://")) {
                    val file = File(Uri.parse(artUri).path ?: "")
                    if (file.exists()) return BitmapFactory.decodeFile(file.absolutePath)
                } else {
                    val f = File(artUri)
                    if (f.exists()) return BitmapFactory.decodeFile(f.absolutePath)
                }
            } catch (_: Exception) {}
        }

        // Try embedded ID3 only if audio file actually has embedded artwork tags
        if (EmbeddedArtworkHelper.hasEmbeddedArtwork(this, track.uri)) {
            val mmr = MediaMetadataRetriever()
            try {
                if (track.uri.startsWith("content://")) {
                    mmr.setDataSource(this, Uri.parse(track.uri))
                } else {
                    mmr.setDataSource(track.uri)
                }
                val picBytes = mmr.embeddedPicture
                if (picBytes != null) {
                    return BitmapFactory.decodeByteArray(picBytes, 0, picBytes.size)
                }
            } catch (_: Exception) {
                // Embedded artwork is optional; the caller will use the default artwork.
            } finally {
                runCatching { mmr.release() }
            }
        }

        return null
    }

    private fun openMainActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        startActivity(intent)
        collapseToBubble()
    }

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics
        ).toInt()
    }

    private fun dpToPx(dp: Int): Int = dpToPx(dp.toFloat())

    override fun onDestroy() {
        handler.removeCallbacks(autoCollapseRunnable)
        serviceScope.cancel()
        stopPulseAnimation()

        val wm = windowManager
        val root = rootView
        if (wm != null && root != null) {
            try {
                wm.removeView(root)
            } catch (e: Exception) {
                Log.w(TAG, "Error removing overlay view: ${e.message}")
            }
        }
        rootView = null
        bubbleContainer = null
        miniPlayerContainer = null
        super.onDestroy()
    }
}
