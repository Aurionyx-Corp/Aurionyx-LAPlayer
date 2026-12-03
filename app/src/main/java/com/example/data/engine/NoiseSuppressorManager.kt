package com.example.data.engine

import android.media.audiofx.NoiseSuppressor
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "NoiseSuppressorManager"

/**
 * System Noise Suppressor manager powered by android.media.audiofx.NoiseSuppressor.
 * Checks NoiseSuppressor.isAvailable(), attaches safely to active audio sessions on
 * background threads, and shields against OEM/HyperOS IllegalStateException failures.
 */
class NoiseSuppressorManager {

    private val lock = Any()
    private var noiseSuppressor: NoiseSuppressor? = null
    private var activeSessionId: Int = 0
    private var desiredEnabled: Boolean = false

    private val _isAvailable = MutableStateFlow(checkDeviceAvailability())
    val isAvailable: StateFlow<Boolean> = _isAvailable.asStateFlow()

    private val _isAttached = MutableStateFlow(false)
    val isAttached: StateFlow<Boolean> = _isAttached.asStateFlow()

    private val _isEnabled = MutableStateFlow(false)
    val isEnabled: StateFlow<Boolean> = _isEnabled.asStateFlow()

    fun checkDeviceAvailability(): Boolean {
        return try {
            NoiseSuppressor.isAvailable()
        } catch (t: Throwable) {
            Log.w(TAG, "NoiseSuppressor.isAvailable() check failed: ${t.message}")
            false
        }
    }

    /**
     * Attaches NoiseSuppressor to the given ExoPlayer audioSessionId.
     * Should be called from Dispatchers.IO so audio effect creation never blocks the main thread.
     */
    fun attachToAudioSession(audioSessionId: Int, enableIfSupported: Boolean = desiredEnabled) {
        synchronized(lock) {
            desiredEnabled = enableIfSupported
            val available = checkDeviceAvailability()
            _isAvailable.value = available

            if (audioSessionId == 0) {
                return
            }

            if (activeSessionId == audioSessionId && noiseSuppressor != null) {
                applyEnabledInternal(enableIfSupported)
                return
            }

            releaseInternal()
            activeSessionId = audioSessionId

            if (!available) {
                _isAttached.value = false
                _isEnabled.value = enableIfSupported
                Log.d(TAG, "Hardware NoiseSuppressor not reported available on this device")
                return
            }

            try {
                val created = NoiseSuppressor.create(audioSessionId)
                if (created != null) {
                    noiseSuppressor = created
                    _isAttached.value = true
                    applyEnabledInternal(enableIfSupported)
                    Log.d(TAG, "NoiseSuppressor attached to session=$audioSessionId, enabled=${created.enabled}")
                } else {
                    _isAttached.value = false
                    _isEnabled.value = enableIfSupported
                    Log.w(TAG, "NoiseSuppressor.create($audioSessionId) returned null")
                }
            } catch (t: Throwable) {
                noiseSuppressor = null
                _isAttached.value = false
                _isEnabled.value = enableIfSupported
                Log.w(TAG, "Safe fallback: NoiseSuppressor unavailable for playback session $audioSessionId: ${t.message}")
            }
        }
    }

    /**
     * Toggles the system noise suppressor safely for the active audio session.
     */
    fun setEnabled(enabled: Boolean): Boolean {
        synchronized(lock) {
            desiredEnabled = enabled
            _isAvailable.value = checkDeviceAvailability()
            return applyEnabledInternal(enabled)
        }
    }

    private fun applyEnabledInternal(enabled: Boolean): Boolean {
        val effect = noiseSuppressor
        if (effect == null) {
            _isEnabled.value = enabled
            return enabled
        }
        return try {
            effect.enabled = enabled
            val actual = try {
                effect.enabled
            } catch (_: Throwable) {
                enabled
            }
            _isEnabled.value = actual
            actual
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to toggle NoiseSuppressor($enabled): ${t.message}")
            _isEnabled.value = enabled
            enabled
        }
    }

    fun release() {
        synchronized(lock) {
            releaseInternal()
        }
    }

    private fun releaseInternal() {
        try {
            noiseSuppressor?.apply {
                try {
                    enabled = false
                } catch (_: Throwable) {}
                release()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Error releasing NoiseSuppressor: ${t.message}")
        }
        noiseSuppressor = null
        activeSessionId = 0
        _isAttached.value = false
    }
}
