package com.example.service

import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.example.R
import com.example.MainActivity
import com.example.data.engine.LiquidAudioEngine
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest

/**
 * Android Quick Settings Tile for LAPlayer.
 * Allows instant play/pause control and status reflection right from the notification shade / quick settings.
 */
@RequiresApi(Build.VERSION_CODES.N)
@androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])
class PlayerTileService : TileService() {

    private var serviceScope: CoroutineScope? = null
    private var engine: LiquidAudioEngine? = null

    override fun onStartListening() {
        super.onStartListening()
        serviceScope?.cancel()
        serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())

        val eng = LiquidAudioEngine.getInstance(applicationContext)
        engine = eng

        serviceScope?.launch {
            eng.isPlaying.collectLatest { isPlaying ->
                val track = eng.currentPlayingTrack
                updateTile(isPlaying, track?.title)
            }
        }
    }

    override fun onStopListening() {
        super.onStopListening()
        serviceScope?.cancel()
        serviceScope = null
    }

    override fun onClick() {
        super.onClick()
        val eng = engine ?: LiquidAudioEngine.getInstance(applicationContext)
        eng.togglePlayPause()
        val isNowPlaying = eng.isPlaying.value
        val track = eng.currentPlayingTrack
        updateTile(isNowPlaying, track?.title)
    }

    private fun updateTile(isPlaying: Boolean, trackTitle: String?) {
        val tile = qsTile ?: return
        tile.state = if (isPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "LAPlayer"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isPlaying) {
                trackTitle ?: "Playing"
            } else {
                "Paused"
            }
        }
        val iconRes = if (isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        tile.icon = Icon.createWithResource(this, iconRes)
        tile.updateTile()
    }
}
