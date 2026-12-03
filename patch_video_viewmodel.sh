sed -i 's/val selectedPlaylist: VideoPlaylist? = null/val selectedPlaylist: VideoPlaylist? = null,\n    val playbackSpeed: Float = 1.0f,\n    val videoOrientation: String = "Auto",\n    val videoQuality: String = "Auto"/g' app/src/main/java/com/example/presentation/viewmodel/VideoPlayerViewModel.kt

cat << 'INNER_EOF' >> app/src/main/java/com/example/presentation/viewmodel/VideoPlayerViewModel.kt

    fun setPlaybackSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun setVideoOrientation(orientation: String) {
        _uiState.update { it.copy(videoOrientation = orientation) }
    }

    fun setVideoQuality(quality: String) {
        _uiState.update { it.copy(videoQuality = quality) }
    }

    fun setSubtitleTrack(trackName: String?) {
        _uiState.update { it.copy(selectedSubtitleTrack = trackName) }
        // Actual exo-player track selection logic goes here if tracks were mapped
    }
INNER_EOF
