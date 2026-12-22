@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.example.data.engine.LiquidAudioEngine
import com.example.data.preferences.PlayerPreferences
import com.example.domain.model.BubbleSettings
import com.example.domain.model.BubbleShowOn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

object FloatingBubbleManager {

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }
    }

    fun requestPermissionIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            Intent()
        }
    }

    @OptIn(androidx.media3.common.util.UnstableApi::class)
    fun sync(context: Context, bubbleSettings: BubbleSettings, isPlaying: Boolean) {
        if (!hasPermission(context)) {
            FloatingDropService.stop(context)
            FloatingBubbleService.stop(context)
            return
        }

        // Priority 1: Dynamic Drop Overlay Window
        if (bubbleSettings.isDynamicDropEnabled) {
            FloatingBubbleService.stop(context)
            if (bubbleSettings.showOn == BubbleShowOn.NEVER ||
                (bubbleSettings.showOn == BubbleShowOn.ONLY_PLAYING && !isPlaying)
            ) {
                FloatingDropService.stop(context)
            } else {
                FloatingDropService.start(context)
            }
            return
        }

        // Priority 2: Classic Floating Bubble
        FloatingDropService.stop(context)
        if (!bubbleSettings.isEnabled || bubbleSettings.showOn == BubbleShowOn.NEVER ||
            (bubbleSettings.showOn == BubbleShowOn.ONLY_PLAYING && !isPlaying)
        ) {
            FloatingBubbleService.stop(context)
        } else {
            FloatingBubbleService.start(context)
        }
    }

    fun onPlaybackStateChanged(context: Context, isPlaying: Boolean) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PlayerPreferences(context)
                val settings = prefs.settingsFlow.firstOrNull()?.bubbleSettings ?: return@launch
                sync(context, settings, isPlaying)
            } catch (_: Exception) {}
        }
    }
}
