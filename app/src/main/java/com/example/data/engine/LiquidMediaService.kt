package com.example.data.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.util.Log
import android.widget.RemoteViews
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.Track
import com.example.presentation.localization.AppStrings
import com.example.presentation.localization.LocalizedStrings
import com.example.util.EmbeddedArtworkHelper
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine
import java.io.File
import java.util.Locale

private const val TAG = "LiquidMediaService"

/**
 * Persistent Foreground Service owning the playback lifecycle of LiquidAudioEngine.
 * Features:
 * - MediaSessionCompat + PlaybackStateCompat + MediaMetadataCompat for lock screen, BT, headset & Android Quick Controls.
 * - Sticky persistent NotificationCompat.MediaStyle with Previous, Play/Pause, Next and Stop actions.
 * - PARTIAL_WAKE_LOCK during active playback so screen-off or app minimization never halts audio.
 * - LocalBinder so PlayerViewModel / UI binds safely without releasing audio when Activity closes.
 */
@OptIn(UnstableApi::class)
open class LiquidMediaService : MediaSessionService() {

    companion object {
        const val CHANNEL_ID = "aurionyx_liquid_media_playback"
        const val NOTIFICATION_ID = 1001

        const val ACTION_PLAY_PAUSE = "com.example.ACTION_PLAY_PAUSE"
        const val ACTION_PLAY = "com.example.ACTION_PLAY"
        const val ACTION_PAUSE = "com.example.ACTION_PAUSE"
        const val ACTION_PREVIOUS = "com.example.ACTION_PREVIOUS"
        const val ACTION_NEXT = "com.example.ACTION_NEXT"
        const val ACTION_SEEK = "com.example.ACTION_SEEK"
        const val ACTION_STOP = "com.example.ACTION_STOP"
        const val EXTRA_POSITION_MS = "com.aurionyx.laplayer.extra.POSITION_MS"

        fun start(context: Context) {
            val intent = Intent(context, com.example.service.PlaybackService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Safe foreground service start fallback: ${t.message}")
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, com.example.service.PlaybackService::class.java)
                context.stopService(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to stop PlaybackService: ${e.message}", e)
            }
        }
    }

    inner class LocalBinder : Binder() {
        fun getService(): LiquidMediaService = this@LiquidMediaService
        fun getAudioEngine(): LiquidAudioEngine = engine
    }

    private val localBinder = LocalBinder()
    protected lateinit var engine: LiquidAudioEngine
        private set
    private lateinit var mediaSessionCompat: MediaSessionCompat
    private var wakeLock: PowerManager.WakeLock? = null
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var notificationJob: Job? = null
    @Volatile
    private var isStopping = false
    private var isForegroundActive = false
    private var lastLoadedArtUri: String? = null
    private var cachedArtwork: Bitmap? = null

    override fun onCreate() {
        super.onCreate()
        try {
            engine = LiquidAudioEngine.getInstance(applicationContext)
            runCatching { addSession(engine.mediaSession) }
            createNotificationChannel()
            initWakeLock()
            initMediaSessionCompat()

            // Start in foreground immediately so startForegroundService() contract never times out
            val initialNotification = buildPersistentNotification(
                track = engine.currentPlayingTrack,
                isPlaying = engine.isPlaying.value,
                artwork = cachedArtwork
            )
            startServiceInForeground(initialNotification)

            observeEngineState()
        } catch (t: Throwable) {
            Log.e(TAG, "Non-fatal error during LiquidMediaService.onCreate: ${t.message}", t)
        }
    }

    override fun onBind(intent: Intent?): IBinder? {
        val action = intent?.action
        if (action == SERVICE_INTERFACE || action == "android.media.browse.MediaBrowserService") {
            return super.onBind(intent)
        }
        return localBinder
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        if (!::engine.isInitialized) {
            engine = LiquidAudioEngine.getInstance(applicationContext)
        }
        return engine.mediaSession
    }

    private fun initWakeLock() {
        try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LAPlayer::AudioWakeLock")?.apply {
                setReferenceCounted(false)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to initialize wake lock: ${t.message}")
        }
    }

    private fun updateWakeLock(isPlaying: Boolean) {
        try {
            val lock = wakeLock ?: return
            if (isPlaying) {
                if (!lock.isHeld) lock.acquire(4 * 60 * 60 * 1000L) // safety timeout 4h, renewed on track change
            } else {
                if (lock.isHeld) lock.release()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "WakeLock update error: ${t.message}")
        }
    }

    private fun initMediaSessionCompat() {
        val activityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSessionCompat = MediaSessionCompat(this, "LAPlayerMediaSessionCompat").apply {
            setSessionActivity(activityIntent)
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    engine.resume()
                }

                override fun onPause() {
                    engine.pause()
                }

                override fun onSkipToNext() {
                    engine.onPlayNext?.invoke()
                }

                override fun onSkipToPrevious() {
                    engine.onPlayPrevious?.invoke()
                }

                override fun onSeekTo(pos: Long) {
                    engine.seekTo(pos)
                }

                override fun onStop() {
                    isStopping = true
                    notificationJob?.cancel()
                    engine.pause()
                    updateWakeLock(false)
                    stopServiceForeground()
                    stopSelf()
                }
            })
            isActive = true
        }
    }

    private fun observeEngineState() {
        serviceScope.launch {
            combine(
                engine.currentTrackFlow,
                engine.isPlaying,
                engine.durationMs
            ) { track, playing, duration ->
                Triple(track, playing, duration)
            }.collect { (track, playing, duration) ->
                updateWakeLock(playing)
                syncMediaSessionCompat(track, playing, engine.currentPositionMs.value, duration)
                updatePersistentNotification(track, playing)
                try {
                    com.example.service.FloatingBubbleManager.onPlaybackStateChanged(
                        this@LiquidMediaService,
                        playing
                    )
                } catch (_: Exception) {}
            }
        }

        serviceScope.launch {
            engine.currentPositionMs.collect { pos ->
                if (engine.isPlaying.value) {
                    syncPlaybackStateOnly(
                        isPlaying = true,
                        positionMs = pos
                    )
                }
            }
        }
    }

    private fun syncPlaybackStateOnly(isPlaying: Boolean, positionMs: Long) {
        if (!::mediaSessionCompat.isInitialized) return
        val stateCode = if (isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED
        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_STOP

        val playbackState = PlaybackStateCompat.Builder()
            .setActions(actions)
            .setState(stateCode, positionMs.coerceAtLeast(0L), if (isPlaying) engine.speed else 0f)
            .build()

        mediaSessionCompat.setPlaybackState(playbackState)
    }

    private fun syncMediaSessionCompat(
        track: Track?,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        artwork: Bitmap? = cachedArtwork
    ) {
        if (!::mediaSessionCompat.isInitialized) return
        syncPlaybackStateOnly(isPlaying, positionMs)

        val strings = resolveStrings()
        val metaBuilder = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, track?.title ?: "LAPlayer")
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, track?.artist ?: strings.hiResAudioEngineLabel)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, track?.album ?: "LAPlayer")
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs.coerceAtLeast(track?.durationMs ?: 0L))

        if (artwork != null) {
            metaBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, artwork)
            metaBuilder.putBitmap(MediaMetadataCompat.METADATA_KEY_DISPLAY_ICON, artwork)
        }
        mediaSessionCompat.setMetadata(metaBuilder.build())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        try {
            when (intent?.action) {
                ACTION_PLAY_PAUSE -> {
                    isStopping = false
                    engine.togglePlayPause()
                }
                ACTION_PLAY -> {
                    isStopping = false
                    engine.resume()
                }
                ACTION_PAUSE -> {
                    isStopping = false
                    engine.pause()
                }
                ACTION_SEEK -> {
                    isStopping = false
                    val target = (intent?.getLongExtra(EXTRA_POSITION_MS, 0L) ?: 0L).coerceAtLeast(0L)
                    engine.seekTo(target)
                }
                ACTION_PREVIOUS -> {
                    isStopping = false
                    engine.onPlayPrevious?.invoke()
                }
                ACTION_NEXT -> {
                    isStopping = false
                    engine.onPlayNext?.invoke()
                }
                ACTION_STOP -> {
                    isStopping = true
                    notificationJob?.cancel()
                    engine.pause()
                    updateWakeLock(false)
                    stopServiceForeground()
                    stopSelf()
                    return START_NOT_STICKY
                }
                else -> isStopping = false
            }
            if (!isForegroundActive) {
                val immediateNotification = buildPersistentNotification(
                    track = engine.currentPlayingTrack,
                    isPlaying = engine.isPlaying.value,
                    artwork = cachedArtwork
                )
                startServiceInForeground(immediateNotification)
            }
            updatePersistentNotification(engine.currentPlayingTrack, engine.isPlaying.value)
        } catch (t: Throwable) {
            Log.e(TAG, "Safe onStartCommand guard caught error: ${t.message}", t)
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep Foreground Service alive when the user minimizes or swipes the app away while playing/loaded
        if (engine.isPlaying.value || engine.currentPlayingTrack != null) {
            Log.d(TAG, "onTaskRemoved: preserving background playback and foreground notification")
            updatePersistentNotification(engine.currentPlayingTrack, engine.isPlaying.value)
        } else {
            updateWakeLock(false)
            stopServiceForeground()
            stopSelf()
        }
    }

    private fun resolveStrings(): AppStrings =
        LocalizedStrings.get(AppLanguage.fromCode(Locale.getDefault().language))

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val strings = resolveStrings()
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                strings.playbackChannelName,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = strings.playbackChannelDesc
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun updatePersistentNotification(track: Track?, isPlaying: Boolean) {
        if (isStopping) return
        notificationJob?.cancel()
        notificationJob = serviceScope.launch {
            val artwork = withContext(Dispatchers.IO) {
                resolveArtwork(track)
            }
            if (isStopping) return@launch
            syncMediaSessionCompat(track, isPlaying, engine.currentPositionMs.value, engine.durationMs.value, artwork)
            val notification = buildPersistentNotification(track, isPlaying, artwork)
            startServiceInForeground(notification)
        }
    }

    private fun startServiceInForeground(notification: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isForegroundActive = true
        } catch (t: Throwable) {
            Log.w(TAG, "Foreground promotion skipped safely: ${t.message}")
        }
    }

    private fun stopServiceForeground() {
        if (isForegroundActive) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(Service.STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            isForegroundActive = false
        }
    }

    private fun createRoundedArtworkBitmap(source: Bitmap, cornerRadiusPx: Float = 24f): Bitmap {
        return try {
            val size = minOf(source.width, source.height).coerceIn(64, 320)
            val scaled = Bitmap.createScaledBitmap(source, size, size, true)
            val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = Rect(0, 0, size, size)
            val rectF = RectF(rect)
            canvas.drawRoundRect(rectF, cornerRadiusPx, cornerRadiusPx, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(scaled, rect, rect, paint)
            if (scaled !== source && !scaled.isRecycled) {
                scaled.recycle()
            }
            output
        } catch (_: Throwable) {
            source
        }
    }

    private fun buildPersistentNotification(
        track: Track?,
        isPlaying: Boolean,
        artwork: Bitmap? = cachedArtwork
    ): Notification {
        val strings = resolveStrings()
        val title = track?.title ?: "LAPlayer"
        val artist = track?.artist ?: strings.hiResAudioEngineLabel
        val album = track?.album ?: "LAPlayer"
        val subtitleLine = if (track != null) "$artist • $album" else artist

        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, com.example.service.PlaybackService::class.java).apply { action = ACTION_PREVIOUS },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, com.example.service.PlaybackService::class.java).apply { action = ACTION_PLAY_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, com.example.service.PlaybackService::class.java).apply { action = ACTION_NEXT },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            4,
            Intent(this, com.example.service.PlaybackService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val roundedArtwork = artwork?.let { createRoundedArtworkBitmap(it, 26f) }

        val customBuilder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_aurionyx)
            .setContentTitle(title)
            .setContentText(subtitleLine)
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setColor(0xFF0E121B.toInt())
            .setColorized(true)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)

        return try {
            val compactView = RemoteViews(packageName, R.layout.notification_liquid_glass_compact).apply {
                setTextViewText(R.id.notif_title, title)
                setTextViewText(R.id.notif_subtitle, subtitleLine)
                setImageViewResource(
                    R.id.notif_btn_play_pause,
                    if (isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
                )
                if (roundedArtwork != null) {
                    setImageViewBitmap(R.id.notif_artwork, roundedArtwork)
                } else {
                    setImageViewResource(R.id.notif_artwork, R.drawable.ic_liquid_audio_logo)
                }
                setOnClickPendingIntent(R.id.notif_btn_prev, prevIntent)
                setOnClickPendingIntent(R.id.notif_btn_play_pause, playPauseIntent)
                setOnClickPendingIntent(R.id.notif_btn_next, nextIntent)
            }

            val expandedView = RemoteViews(packageName, R.layout.notification_liquid_glass_expanded).apply {
                setTextViewText(R.id.notif_title, title)
                setTextViewText(R.id.notif_subtitle, artist)
                setTextViewText(R.id.notif_album, album)
                setImageViewResource(
                    R.id.notif_btn_play_pause,
                    if (isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
                )
                if (roundedArtwork != null) {
                    setImageViewBitmap(R.id.notif_artwork, roundedArtwork)
                } else {
                    setImageViewResource(R.id.notif_artwork, R.drawable.ic_liquid_audio_logo)
                }
                setOnClickPendingIntent(R.id.notif_btn_prev, prevIntent)
                setOnClickPendingIntent(R.id.notif_btn_play_pause, playPauseIntent)
                setOnClickPendingIntent(R.id.notif_btn_next, nextIntent)
                setOnClickPendingIntent(R.id.notif_btn_stop, stopIntent)
            }

            customBuilder
                .setCustomContentView(compactView)
                .setCustomBigContentView(expandedView)
                .setStyle(
                    androidx.media.app.NotificationCompat.DecoratedMediaCustomViewStyle()
                        .setMediaSession(mediaSessionCompat.sessionToken)
                )
            if (roundedArtwork != null) {
                customBuilder.setLargeIcon(roundedArtwork)
            }
            customBuilder.build()
        } catch (t: Throwable) {
            Log.w(TAG, "Custom Liquid Glass notification fallback: ${t.message}")
            val playPauseIcon = if (isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
            val mediaStyle = androidx.media.app.NotificationCompat.MediaStyle()
                .setMediaSession(mediaSessionCompat.sessionToken)
                .setShowActionsInCompactView(0, 1, 2)

            customBuilder
                .addAction(R.drawable.ic_notif_prev, strings.previousLabel, prevIntent)
                .addAction(playPauseIcon, if (isPlaying) strings.pauseLabel else strings.playLabel, playPauseIntent)
                .addAction(R.drawable.ic_notif_next, strings.nextLabel, nextIntent)
                .addAction(R.drawable.ic_notif_stop, strings.closeLabel, stopIntent)
                .setStyle(mediaStyle)
                .apply {
                    if (roundedArtwork != null) setLargeIcon(roundedArtwork)
                }
                .build()
        }
    }

    private fun resolveArtwork(track: Track?): Bitmap? {
        if (track == null) return null
        if (track.albumArtUri == lastLoadedArtUri && cachedArtwork != null) {
            return cachedArtwork
        }

        var bitmap: Bitmap? = null

        val artUri = track.albumArtUri
        if (!artUri.isNullOrBlank()) {
            try {
                if (artUri.startsWith("content://")) {
                    contentResolver.openInputStream(Uri.parse(artUri))?.use {
                        bitmap = BitmapFactory.decodeStream(it)
                    }
                } else if (artUri.startsWith("file://")) {
                    val file = File(Uri.parse(artUri).path ?: "")
                    if (file.exists()) bitmap = BitmapFactory.decodeFile(file.absolutePath)
                } else {
                    bitmap = BitmapFactory.decodeFile(artUri)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error decoding artwork from albumArtUri: ${e.message}")
            }
        }

        if (bitmap == null && EmbeddedArtworkHelper.hasEmbeddedArtwork(this, track.uri)) {
            try {
                val mmr = MediaMetadataRetriever()
                if (track.uri.startsWith("content://")) {
                    mmr.setDataSource(this, Uri.parse(track.uri))
                } else {
                    mmr.setDataSource(track.uri)
                }
                val picBytes = mmr.embeddedPicture
                if (picBytes != null) {
                    bitmap = BitmapFactory.decodeByteArray(picBytes, 0, picBytes.size)
                }
                mmr.release()
            } catch (e: Exception) {
                Log.w(TAG, "Error extracting ID3 embedded artwork: ${e.message}")
            }
        }

        lastLoadedArtUri = track.albumArtUri
        cachedArtwork = bitmap
        return bitmap
    }

    override fun onDestroy() {
        isStopping = true
        notificationJob?.cancel()
        updateWakeLock(false)
        serviceScope.cancel()
        if (::mediaSessionCompat.isInitialized) {
            runCatching {
                mediaSessionCompat.isActive = false
                mediaSessionCompat.release()
            }
        }
        stopServiceForeground()
        super.onDestroy()
    }
}

