package com.example.data.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaNotificationManager(private val context: Context) {

    private val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    companion object {
        const val CHANNEL_ID = "aurionyx_media_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_PLAY_PAUSE = "com.example.ACTION_PLAY_PAUSE"
        const val ACTION_PREVIOUS = "com.example.ACTION_PREVIOUS"
        const val ACTION_NEXT = "com.example.ACTION_NEXT"
    }

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Aurionyx Media Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows currently playing music controls"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    suspend fun updateNotification(track: Track?, isPlaying: Boolean) {
        if (track == null) {
            notificationManager.cancel(NOTIFICATION_ID)
            return
        }

        val artworkBitmap = withContext(Dispatchers.IO) {
            loadArtworkBitmap(track.albumArtUri)?.let { roundCorners(it, 26f) }
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = PendingIntent.getBroadcast(
            context,
            1,
            Intent(ACTION_PREVIOUS).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val playPauseIntent = PendingIntent.getBroadcast(
            context,
            2,
            Intent(ACTION_PLAY_PAUSE).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextIntent = PendingIntent.getBroadcast(
            context,
            3,
            Intent(ACTION_NEXT).setPackage(context.packageName),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subtitleLine = "${track.artist} • ${track.album}"
        val playPauseIcon = if (isPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_aurionyx)
            .setContentTitle(track.title)
            .setContentText(subtitleLine)
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setColor(0xFF0E121B.toInt())
            .setColorized(true)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)

        val notification = try {
            val compactView = RemoteViews(context.packageName, R.layout.notification_liquid_glass_compact).apply {
                setTextViewText(R.id.notif_title, track.title)
                setTextViewText(R.id.notif_subtitle, subtitleLine)
                setImageViewResource(R.id.notif_btn_play_pause, playPauseIcon)
                if (artworkBitmap != null) {
                    setImageViewBitmap(R.id.notif_artwork, artworkBitmap)
                } else {
                    setImageViewResource(R.id.notif_artwork, R.drawable.ic_liquid_audio_logo)
                }
                setOnClickPendingIntent(R.id.notif_btn_prev, prevIntent)
                setOnClickPendingIntent(R.id.notif_btn_play_pause, playPauseIntent)
                setOnClickPendingIntent(R.id.notif_btn_next, nextIntent)
            }

            builder
                .setCustomContentView(compactView)
                .setStyle(androidx.media.app.NotificationCompat.DecoratedMediaCustomViewStyle())
                .apply { if (artworkBitmap != null) setLargeIcon(artworkBitmap) }
                .build()
        } catch (_: Throwable) {
            builder
                .addAction(R.drawable.ic_notif_prev, "Previous", prevIntent)
                .addAction(playPauseIcon, if (isPlaying) "Pause" else "Play", playPauseIntent)
                .addAction(R.drawable.ic_notif_next, "Next", nextIntent)
                .setStyle(
                    androidx.media.app.NotificationCompat.MediaStyle()
                        .setShowActionsInCompactView(0, 1, 2)
                )
                .apply { if (artworkBitmap != null) setLargeIcon(artworkBitmap) }
                .build()
        }

        try {
            notificationManager.notify(NOTIFICATION_ID, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun hideNotification() {
        notificationManager.cancel(NOTIFICATION_ID)
    }

    private fun loadArtworkBitmap(artUriString: String?): Bitmap? {
        if (artUriString.isNullOrBlank()) return null
        return try {
            if (artUriString.startsWith("file://")) {
                val file = File(Uri.parse(artUriString).path ?: "")
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
            } else if (artUriString.startsWith("content://")) {
                context.contentResolver.openInputStream(Uri.parse(artUriString))?.use {
                    BitmapFactory.decodeStream(it)
                }
            } else {
                BitmapFactory.decodeFile(artUriString)
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun roundCorners(source: Bitmap, cornerRadiusPx: Float): Bitmap {
        val targetSize = 192
        val scaled = Bitmap.createScaledBitmap(source, targetSize, targetSize, true)
        val output = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(
            RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat()),
            cornerRadiusPx,
            cornerRadiusPx,
            paint
        )
        return output
    }
}
