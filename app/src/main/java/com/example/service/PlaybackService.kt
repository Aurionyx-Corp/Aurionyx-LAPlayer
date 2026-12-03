package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.engine.LiquidMediaService

private const val TAG = "PlaybackService"

/**
 * Media3 MediaSessionService implementation for background playback.
 * Extends LiquidMediaService with persistent foreground notification,
 * MediaSession lock screen/headset controls, and survival across app task removals.
 */
open class PlaybackService : LiquidMediaService() {

    companion object {
        fun start(context: Context) {
            val intent = Intent(context, PlaybackService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "PlaybackService start skipped safely: ${t.message}", t)
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, PlaybackService::class.java)
                context.stopService(intent)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to stop PlaybackService: ${e.message}", e)
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Do NOT stop playback here
        // Keep service running when user swipes app away
        Log.d(TAG, "PlaybackService onTaskRemoved: keeping foreground playback alive")
    }
}
