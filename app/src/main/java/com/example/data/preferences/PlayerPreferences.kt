package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppDestination
import com.example.domain.model.AppTheme
import com.example.domain.model.BiometricAuthMode
import com.example.domain.model.BubblePosition
import com.example.domain.model.BubbleSettings
import com.example.domain.model.BubbleShowOn
import com.example.domain.model.BubbleSize
import com.example.domain.model.BubbleStyle
import com.example.domain.model.CameraCutoutPosition
import com.example.domain.model.FingerprintSensorPlacement
import com.example.domain.model.RepeatMode
import com.example.domain.model.UserProfile
import com.example.domain.model.VisualizerMode
import com.example.domain.model.EqualizerPreset
import com.example.domain.audio.EqualizerSpec
import com.example.domain.performance.GraphicsPerformanceMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "liquid_player_prefs")

data class PlayerSettings(
    val lastTrackId: String = "",
    val lastPositionMs: Long = 0L,
    val volume: Float = 0.85f,
    val speed: Float = 1.0f,
    val pitch: Float = 0.0f, // in semitones (-12 to +12)
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val isShuffle: Boolean = false,
    val equalizerPreset: String = "Aurionyx Liquid Master",
    val equalizerGains: List<Float> = EqualizerSpec.flatGains(),
    val preampDb: Float = 0f,
    val bassBoost: Int = 25, // 0-100 (scaled to max 300 in audio engine to prevent clipping)
    val virtualizer: Int = 15, // 0-100 (scaled to max 300 in audio engine to prevent distortion)
    val replayGainEnabled: Boolean = true,
    val crossfadeSeconds: Int = 3,
    val clarityMode: Boolean = false, // Clean audiophile path bypassing heavy DSP and clipping
    val autoDownloadCovers: Boolean = true, // Automatic iTunes cover art search & cache
    val theme: AppTheme = AppTheme.DEEP_OCEAN,
    val language: AppLanguage = AppLanguage.RUSSIAN,
    val visualizerMode: VisualizerMode = VisualizerMode.LIQUID_WAVE,
    val isLiquidBackgroundEnabled: Boolean = true,
    val isAudioReactiveEnabled: Boolean = true,
    val userProfile: UserProfile = UserProfile(),
    val bubbleSettings: BubbleSettings = BubbleSettings(),
    val customMusicFolders: Set<String> = emptySet(),
    val uiStyle: com.example.domain.model.UiStyle = com.example.domain.model.UiStyle.LIQUID_GLASS,
    val limiterEnabled: Boolean = true,
    val exciterEnabled: Boolean = true,
    val stereoWidenerEnabled: Boolean = false,
    val noiseSuppressorEnabled: Boolean = false,
    val softwareNoiseReductionLevel: Float = 0.0f,
    val float32EngineEnabled: Boolean = true,
    val studioDrcEnabled: Boolean = true,
    val pinLockEnabled: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val biometricMode: BiometricAuthMode = BiometricAuthMode.AUTO,
    val sensorPlacement: FingerprintSensorPlacement = FingerprintSensorPlacement.UNDER_DISPLAY,
    val pinLockoutUntilMs: Long = 0L,
    val ambientMaskingEnabled: Boolean = false,
    val acousticCocoonEnabled: Boolean = false,
    val acousticCocoonVolume: Float = 0.28f,
    val suppressedSmartPlaylists: Set<String> = emptySet(),
    val lastQueueTrackIds: List<String> = emptyList(),
    val lastDestination: AppDestination = AppDestination.LIBRARY,
    val lastSelectedFolder: String? = null,
    val lastIsFolderViewMode: Boolean = false,
    val whisperModelPath: String = "",
    val imeTranslateSourceCode: String = "en",
    val imeTranslateTargetCode: String = "ru",
    val typewriterAnimationEnabled: Boolean = true,
    val imeActiveLanguageIds: List<String> = listOf("en", "pl", "ru"),
    val imeKeyboardHeightScale: Float = 1.0f,
    val imeOneHandedSide: com.example.ime.engine.OneHandedSide = com.example.ime.engine.OneHandedSide.OFF,
    val imeNumberRowEnabled: Boolean = false,
    val imeKeyPetalEnabled: Boolean = true,
    val imeHapticsEnabled: Boolean = true,
    val imeSoundClickEnabled: Boolean = false,
    val imeAutocorrectEnabled: Boolean = true,
    val imeSwipeTypingEnabled: Boolean = true,
    val imeAdvancedModeEnabled: Boolean = false,
    val imeClipboardHistoryEnabled: Boolean = true,
    val imeRecentEmojis: List<String> = emptyList(),
    val graphicsPerformanceMode: GraphicsPerformanceMode = GraphicsPerformanceMode.AUTO
)

class PlayerPreferences(private val context: Context) {

    private object PreferencesKeys {
        val LAST_TRACK_ID = stringPreferencesKey("last_track_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val VOLUME = floatPreferencesKey("volume")
        val SPEED = floatPreferencesKey("speed")
        val PITCH = floatPreferencesKey("pitch")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val IS_SHUFFLE = booleanPreferencesKey("is_shuffle")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_GAINS = stringPreferencesKey("eq_gains") // comma separated
        val CUSTOM_EQ_PRESETS = stringPreferencesKey("custom_eq_presets_json")
        val PREAMP_DB = floatPreferencesKey("preamp_db")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val VIRTUALIZER = intPreferencesKey("virtualizer")
        val REPLAY_GAIN = booleanPreferencesKey("replay_gain")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val CLARITY_MODE = booleanPreferencesKey("clarity_mode")
        val AUTO_DOWNLOAD_COVERS = booleanPreferencesKey("auto_download_covers")
        val THEME = stringPreferencesKey("theme")
        val LANGUAGE = stringPreferencesKey("language")
        val VISUALIZER_MODE = stringPreferencesKey("visualizer_mode")
        val LIQUID_BG_ENABLED = booleanPreferencesKey("liquid_bg_enabled")
        val AUDIO_REACTIVE_ENABLED = booleanPreferencesKey("audio_reactive_enabled")
        val USER_DISPLAY_NAME = stringPreferencesKey("user_display_name")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val USER_AVATAR_PRESET = stringPreferencesKey("user_avatar_preset")
        val USER_AVATAR_URI = stringPreferencesKey("user_avatar_uri")
        val USER_IS_LOGGED_IN = booleanPreferencesKey("user_is_logged_in")
        val BUBBLE_ENABLED = booleanPreferencesKey("bubble_enabled")
        val BUBBLE_POSITION = stringPreferencesKey("bubble_position")
        val BUBBLE_SIZE = intPreferencesKey("bubble_size")
        val BUBBLE_TRANSPARENCY = floatPreferencesKey("bubble_transparency")
        val BUBBLE_STYLE = stringPreferencesKey("bubble_style")
        val BUBBLE_SHOW_ON = stringPreferencesKey("bubble_show_on")
        val BUBBLE_CAMERA_POSITION = stringPreferencesKey("bubble_camera_position")
        val DYNAMIC_DROP_ENABLED = booleanPreferencesKey("dynamic_drop_enabled")
        val CUSTOM_MUSIC_FOLDERS = stringSetPreferencesKey("custom_music_folders")
        val UI_STYLE = stringPreferencesKey("ui_style")
        val LIMITER_ENABLED = booleanPreferencesKey("limiter_enabled")
        val EXCITER_ENABLED = booleanPreferencesKey("exciter_enabled")
        val STEREO_WIDENER_ENABLED = booleanPreferencesKey("stereo_widener_enabled")
        val NOISE_SUPPRESSOR_ENABLED = booleanPreferencesKey("noise_suppressor_enabled")
        val SOFTWARE_NOISE_REDUCTION_LEVEL = floatPreferencesKey("software_noise_reduction_level")
        val FLOAT32_ENGINE_ENABLED = booleanPreferencesKey("float32_engine_enabled")
        val STUDIO_DRC_ENABLED = booleanPreferencesKey("studio_drc_enabled")
        val PIN_LOCK_ENABLED = booleanPreferencesKey("pin_lock_enabled")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val BIOMETRIC_MODE = stringPreferencesKey("biometric_mode")
        val SENSOR_PLACEMENT = stringPreferencesKey("sensor_placement")
        val PIN_LOCKOUT_UNTIL_MS = longPreferencesKey("pin_lockout_until_ms")
        val AMBIENT_MASKING_ENABLED = booleanPreferencesKey("ambient_masking_enabled")
        val ACOUSTIC_COCOON_ENABLED = booleanPreferencesKey("acoustic_cocoon_enabled")
        val ACOUSTIC_COCOON_VOLUME = floatPreferencesKey("acoustic_cocoon_volume")
        val SUPPRESSED_SMART_PLAYLISTS = stringSetPreferencesKey("suppressed_smart_playlists")
        val LAST_QUEUE_TRACK_IDS = stringPreferencesKey("last_queue_track_ids")
        val LAST_DESTINATION = stringPreferencesKey("last_destination")
        val LAST_SELECTED_FOLDER = stringPreferencesKey("last_selected_folder")
        val LAST_IS_FOLDER_VIEW_MODE = booleanPreferencesKey("last_is_folder_view_mode")
        val WHISPER_MODEL_PATH = stringPreferencesKey("whisper_model_path")
        val IME_TRANSLATE_SOURCE_CODE = stringPreferencesKey("ime_translate_source_code")
        val IME_TRANSLATE_TARGET_CODE = stringPreferencesKey("ime_translate_target_code")
        val TYPEWRITER_ANIMATION_ENABLED = booleanPreferencesKey("typewriter_animation_enabled")
        val IME_ACTIVE_LANGUAGE_IDS = stringPreferencesKey("ime_active_language_ids")
        val IME_KEYBOARD_HEIGHT_SCALE = floatPreferencesKey("ime_keyboard_height_scale")
        val IME_ONE_HANDED_SIDE = stringPreferencesKey("ime_one_handed_side")
        val IME_NUMBER_ROW_ENABLED = booleanPreferencesKey("ime_number_row_enabled")
        val IME_KEY_PETAL_ENABLED = booleanPreferencesKey("ime_key_petal_enabled")
        val IME_HAPTICS_ENABLED = booleanPreferencesKey("ime_haptics_enabled")
        val IME_SOUND_CLICK_ENABLED = booleanPreferencesKey("ime_sound_click_enabled")
        val IME_AUTOCORRECT_ENABLED = booleanPreferencesKey("ime_autocorrect_enabled")
        val IME_SWIPE_TYPING_ENABLED = booleanPreferencesKey("ime_swipe_typing_enabled")
        val IME_ADVANCED_MODE_ENABLED = booleanPreferencesKey("ime_advanced_mode_enabled")
        val IME_CLIPBOARD_HISTORY_ENABLED = booleanPreferencesKey("ime_clipboard_history_enabled")
        val IME_RECENT_EMOJIS = stringPreferencesKey("ime_recent_emojis")
        val GRAPHICS_PERFORMANCE_MODE = stringPreferencesKey("graphics_performance_mode")
    }

    val customEqualizerPresetsFlow: Flow<List<EqualizerPreset>> = context.dataStore.data
        .map { prefs -> decodeCustomPresets(prefs[PreferencesKeys.CUSTOM_EQ_PRESETS].orEmpty()) }
        .catch { emit(emptyList()) }
        .flowOn(Dispatchers.IO)

    suspend fun updateCustomEqualizerPresets(presets: List<EqualizerPreset>): List<EqualizerPreset> {
        val incoming = normalizeCustomPresets(presets)
        var persisted: List<EqualizerPreset> = emptyList()
        context.dataStore.edit { prefs ->
            // Merge against the value read inside the DataStore transaction so concurrent
            // saves/imports cannot overwrite presets written by another coroutine.
            val existing = decodeCustomPresets(prefs[PreferencesKeys.CUSTOM_EQ_PRESETS].orEmpty())
            persisted = normalizeCustomPresets(existing + incoming)
            prefs[PreferencesKeys.CUSTOM_EQ_PRESETS] = encodeCustomPresets(persisted)
        }
        return persisted
    }

    private fun normalizeCustomPresets(presets: List<EqualizerPreset>): List<EqualizerPreset> =
        presets.mapNotNull { preset ->
            val name = preset.name.trim().take(48)
            if (name.isBlank()) null else EqualizerPreset(
                name = name,
                gains = EqualizerSpec.resampleTo10Bands(preset.gains.map {
                    if (it.isFinite()) EqualizerSpec.clampGain(it) else 0f
                })
            )
        }.associateBy { it.name.lowercase() }.values.toList().let { normalized ->
            normalized.drop((normalized.size - 100).coerceAtLeast(0))
        }

    private fun encodeCustomPresets(presets: List<EqualizerPreset>): String =
        JSONArray().apply {
            presets.forEach { preset ->
                put(JSONObject().apply {
                    put("name", preset.name)
                    put("gains", JSONArray(preset.gains))
                })
            }
        }.toString()

    private fun decodeCustomPresets(json: String): List<EqualizerPreset> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val name = item.optString("name").trim().take(48)
                    if (name.isBlank()) continue
                    val gainsArray = item.optJSONArray("gains") ?: continue
                    val gains = buildList {
                        for (band in 0 until gainsArray.length()) {
                            val value = gainsArray.optDouble(band, 0.0).toFloat()
                            add(if (value.isFinite()) EqualizerSpec.clampGain(value) else 0f)
                        }
                    }
                    add(EqualizerPreset(name, EqualizerSpec.resampleTo10Bands(gains)))
                }
            }.distinctBy { it.name.lowercase() }.take(100)
        }.getOrElse { emptyList() }
    }

    val settingsFlow: Flow<PlayerSettings> = context.dataStore.data
        .catch { exception ->
            emit(emptyPreferences())
        }
        .map { prefs ->
            val eqGainsStr = prefs[PreferencesKeys.EQ_GAINS] ?: ""
            val gains = if (eqGainsStr.isNotEmpty()) {
                EqualizerSpec.resampleTo10Bands(eqGainsStr.split(",").mapNotNull { it.toFloatOrNull() })
            } else {
                EqualizerSpec.flatGains()
            }
            val preamp = EqualizerSpec.clampPreamp(prefs[PreferencesKeys.PREAMP_DB] ?: 0f)

            val themeStr = prefs[PreferencesKeys.THEME] ?: AppTheme.DEEP_OCEAN.id
            val theme = AppTheme.fromId(themeStr)

            val langCode = prefs[PreferencesKeys.LANGUAGE] ?: AppLanguage.RUSSIAN.code
            val lang = AppLanguage.fromCode(langCode)

            val repStr = prefs[PreferencesKeys.REPEAT_MODE] ?: RepeatMode.OFF.name
            val rep = try { RepeatMode.valueOf(repStr) } catch (e: Exception) { RepeatMode.OFF }

            val visStr = prefs[PreferencesKeys.VISUALIZER_MODE] ?: VisualizerMode.LIQUID_WAVE.name
            val vis = try { VisualizerMode.valueOf(visStr) } catch (e: Exception) { VisualizerMode.LIQUID_WAVE }

            val bubbleEnabled = prefs[PreferencesKeys.BUBBLE_ENABLED] ?: false
            val bubblePos = BubblePosition.fromId(prefs[PreferencesKeys.BUBBLE_POSITION] ?: BubblePosition.RIGHT.id)
            val bubbleSize = BubbleSize.fromDp(prefs[PreferencesKeys.BUBBLE_SIZE] ?: BubbleSize.MEDIUM.dp)
            val bubbleTrans = prefs[PreferencesKeys.BUBBLE_TRANSPARENCY] ?: 0.85f
            val bubbleStyle = BubbleStyle.fromId(prefs[PreferencesKeys.BUBBLE_STYLE] ?: BubbleStyle.GLASS.id)
            val bubbleShowOn = BubbleShowOn.fromId(prefs[PreferencesKeys.BUBBLE_SHOW_ON] ?: BubbleShowOn.ONLY_PLAYING.id)
            val camPos = com.example.domain.model.CameraCutoutPosition.fromId(prefs[PreferencesKeys.BUBBLE_CAMERA_POSITION] ?: com.example.domain.model.CameraCutoutPosition.CENTER.id)
            val dropEnabled = prefs[PreferencesKeys.DYNAMIC_DROP_ENABLED] ?: true

            val bubbleSettings = BubbleSettings(
                isEnabled = bubbleEnabled,
                position = bubblePos,
                size = bubbleSize,
                transparency = bubbleTrans,
                style = bubbleStyle,
                showOn = bubbleShowOn,
                cameraPosition = camPos,
                isDynamicDropEnabled = dropEnabled
            )

            PlayerSettings(
                lastTrackId = prefs[PreferencesKeys.LAST_TRACK_ID] ?: "",
                lastPositionMs = prefs[PreferencesKeys.LAST_POSITION_MS] ?: 0L,
                volume = (prefs[PreferencesKeys.VOLUME] ?: 0.85f).let { if (it.isFinite()) it else 0.85f }.coerceIn(0f, 1f),
                speed = (prefs[PreferencesKeys.SPEED] ?: 1.0f).let { if (it.isFinite()) it else 1.0f }.coerceIn(0.25f, 3.0f),
                pitch = (prefs[PreferencesKeys.PITCH] ?: 0.0f).let { if (it.isFinite()) it else 0.0f }.coerceIn(-12.0f, 12.0f),
                repeatMode = rep,
                isShuffle = prefs[PreferencesKeys.IS_SHUFFLE] ?: false,
                equalizerPreset = prefs[PreferencesKeys.EQ_PRESET] ?: "Aurionyx Liquid Master",
                equalizerGains = gains,
                preampDb = preamp,
                bassBoost = prefs[PreferencesKeys.BASS_BOOST] ?: 25,
                virtualizer = prefs[PreferencesKeys.VIRTUALIZER] ?: 15,
                replayGainEnabled = prefs[PreferencesKeys.REPLAY_GAIN] ?: true,
                crossfadeSeconds = prefs[PreferencesKeys.CROSSFADE_SECONDS] ?: 3,
                clarityMode = prefs[PreferencesKeys.CLARITY_MODE] ?: false,
                autoDownloadCovers = prefs[PreferencesKeys.AUTO_DOWNLOAD_COVERS] ?: true,
                theme = theme,
                language = lang,
                visualizerMode = vis,
                isLiquidBackgroundEnabled = prefs[PreferencesKeys.LIQUID_BG_ENABLED] ?: true,
                isAudioReactiveEnabled = prefs[PreferencesKeys.AUDIO_REACTIVE_ENABLED] ?: true,
                userProfile = UserProfile(
                    displayName = prefs[PreferencesKeys.USER_DISPLAY_NAME] ?: "Aurionyx User",
                    email = prefs[PreferencesKeys.USER_EMAIL] ?: "",
                    avatarPreset = prefs[PreferencesKeys.USER_AVATAR_PRESET] ?: "neon_aurora",
                    avatarUri = prefs[PreferencesKeys.USER_AVATAR_URI],
                    isLoggedIn = prefs[PreferencesKeys.USER_IS_LOGGED_IN] ?: false
                ),
                bubbleSettings = bubbleSettings,
                customMusicFolders = prefs[PreferencesKeys.CUSTOM_MUSIC_FOLDERS] ?: emptySet(),
                uiStyle = com.example.domain.model.UiStyle.fromId(prefs[PreferencesKeys.UI_STYLE] ?: com.example.domain.model.UiStyle.LIQUID_GLASS.id),
                limiterEnabled = prefs[PreferencesKeys.LIMITER_ENABLED] ?: true,
                exciterEnabled = prefs[PreferencesKeys.EXCITER_ENABLED] ?: true,
                stereoWidenerEnabled = prefs[PreferencesKeys.STEREO_WIDENER_ENABLED] ?: false,
                noiseSuppressorEnabled = prefs[PreferencesKeys.NOISE_SUPPRESSOR_ENABLED] ?: false,
                softwareNoiseReductionLevel = (prefs[PreferencesKeys.SOFTWARE_NOISE_REDUCTION_LEVEL] ?: 0.0f)
                    .let { if (it.isFinite()) it else 0.0f }
                    .coerceIn(0f, 1f),
                float32EngineEnabled = prefs[PreferencesKeys.FLOAT32_ENGINE_ENABLED] ?: true,
                studioDrcEnabled = prefs[PreferencesKeys.STUDIO_DRC_ENABLED] ?: true,
                pinLockEnabled = prefs[PreferencesKeys.PIN_LOCK_ENABLED] ?: false,
                biometricLockEnabled = prefs[PreferencesKeys.BIOMETRIC_LOCK_ENABLED] ?: false,
                pinHash = prefs[PreferencesKeys.PIN_HASH] ?: "",
                pinSalt = prefs[PreferencesKeys.PIN_SALT] ?: "",
                biometricMode = BiometricAuthMode.fromId(prefs[PreferencesKeys.BIOMETRIC_MODE] ?: BiometricAuthMode.AUTO.id),
                sensorPlacement = FingerprintSensorPlacement.fromId(prefs[PreferencesKeys.SENSOR_PLACEMENT] ?: FingerprintSensorPlacement.UNDER_DISPLAY.id),
                pinLockoutUntilMs = prefs[PreferencesKeys.PIN_LOCKOUT_UNTIL_MS] ?: 0L,
                ambientMaskingEnabled = prefs[PreferencesKeys.AMBIENT_MASKING_ENABLED] ?: false,
                acousticCocoonEnabled = prefs[PreferencesKeys.ACOUSTIC_COCOON_ENABLED] ?: false,
                acousticCocoonVolume = (prefs[PreferencesKeys.ACOUSTIC_COCOON_VOLUME] ?: 0.28f)
                    .let { if (it.isFinite()) it else 0.28f }
                    .coerceIn(0.05f, 0.85f),
                suppressedSmartPlaylists = prefs[PreferencesKeys.SUPPRESSED_SMART_PLAYLISTS] ?: emptySet(),
                lastQueueTrackIds = (prefs[PreferencesKeys.LAST_QUEUE_TRACK_IDS] ?: "")
                    .split("|")
                    .filter { it.isNotBlank() },
                lastDestination = try {
                    val destName = prefs[PreferencesKeys.LAST_DESTINATION] ?: AppDestination.LIBRARY.name
                    val parsed = AppDestination.valueOf(destName)
                    if (parsed == AppDestination.PROFILE) AppDestination.LIBRARY else parsed
                } catch (_: Exception) { AppDestination.LIBRARY },
                lastSelectedFolder = prefs[PreferencesKeys.LAST_SELECTED_FOLDER]?.takeIf { it.isNotBlank() },
                lastIsFolderViewMode = prefs[PreferencesKeys.LAST_IS_FOLDER_VIEW_MODE] ?: false,
                whisperModelPath = prefs[PreferencesKeys.WHISPER_MODEL_PATH] ?: "",
                imeTranslateSourceCode = prefs[PreferencesKeys.IME_TRANSLATE_SOURCE_CODE] ?: AppLanguage.ENGLISH.code,
                imeTranslateTargetCode = prefs[PreferencesKeys.IME_TRANSLATE_TARGET_CODE] ?: AppLanguage.RUSSIAN.code,
                typewriterAnimationEnabled = prefs[PreferencesKeys.TYPEWRITER_ANIMATION_ENABLED] ?: true,
                imeActiveLanguageIds = (prefs[PreferencesKeys.IME_ACTIVE_LANGUAGE_IDS] ?: "en,pl,ru")
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(3)
                    .ifEmpty { listOf("en", "pl", "ru") },
                imeKeyboardHeightScale = (prefs[PreferencesKeys.IME_KEYBOARD_HEIGHT_SCALE] ?: 1.0f)
                    .let { if (it.isFinite()) it else 1.0f }
                    .coerceIn(0.85f, 1.25f),
                imeOneHandedSide = com.example.ime.engine.OneHandedSide.fromId(
                    prefs[PreferencesKeys.IME_ONE_HANDED_SIDE] ?: com.example.ime.engine.OneHandedSide.OFF.id
                ),
                imeNumberRowEnabled = prefs[PreferencesKeys.IME_NUMBER_ROW_ENABLED] ?: false,
                imeKeyPetalEnabled = prefs[PreferencesKeys.IME_KEY_PETAL_ENABLED] ?: true,
                imeHapticsEnabled = prefs[PreferencesKeys.IME_HAPTICS_ENABLED] ?: true,
                imeSoundClickEnabled = prefs[PreferencesKeys.IME_SOUND_CLICK_ENABLED] ?: false,
                imeAutocorrectEnabled = prefs[PreferencesKeys.IME_AUTOCORRECT_ENABLED] ?: true,
                imeSwipeTypingEnabled = prefs[PreferencesKeys.IME_SWIPE_TYPING_ENABLED] ?: true,
                imeAdvancedModeEnabled = prefs[PreferencesKeys.IME_ADVANCED_MODE_ENABLED] ?: false,
                imeClipboardHistoryEnabled = prefs[PreferencesKeys.IME_CLIPBOARD_HISTORY_ENABLED] ?: true,
                imeRecentEmojis = (prefs[PreferencesKeys.IME_RECENT_EMOJIS] ?: "")
                    .split("\u001F")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(24),
                graphicsPerformanceMode = GraphicsPerformanceMode.fromId(
                    prefs[PreferencesKeys.GRAPHICS_PERFORMANCE_MODE] ?: GraphicsPerformanceMode.AUTO.id
                )
            )
        }
        .catch { emit(PlayerSettings()) }
        .flowOn(Dispatchers.IO)

    suspend fun updateLastPlayback(trackId: String, positionMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.LAST_TRACK_ID] = trackId
            prefs[PreferencesKeys.LAST_POSITION_MS] = positionMs
        }
    }

    suspend fun updateVolume(volume: Float) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.VOLUME] = volume
        }
    }

    suspend fun updateSpeedAndPitch(speed: Float, pitch: Float) {
        val safeSpeed = (if (speed.isFinite()) speed else 1.0f).coerceIn(0.25f, 3.0f)
        val safePitch = (if (pitch.isFinite()) pitch else 0.0f).coerceIn(-12.0f, 12.0f)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.SPEED] = safeSpeed
            prefs[PreferencesKeys.PITCH] = safePitch
        }
    }

    suspend fun updateRepeatShuffle(repeatMode: RepeatMode, isShuffle: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.REPEAT_MODE] = repeatMode.name
            prefs[PreferencesKeys.IS_SHUFFLE] = isShuffle
        }
    }

    suspend fun updateEqualizer(preset: String, gains: List<Float>) {
        val clean = EqualizerSpec.resampleTo10Bands(gains)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.EQ_PRESET] = preset
            prefs[PreferencesKeys.EQ_GAINS] = clean.joinToString(",")
        }
    }

    suspend fun updatePreampDb(preampDb: Float) {
        val safe = EqualizerSpec.clampPreamp(preampDb)
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PREAMP_DB] = safe
        }
    }

    suspend fun updateEffects(bassBoost: Int, virtualizer: Int, replayGain: Boolean, crossfade: Int) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.BASS_BOOST] = bassBoost
            prefs[PreferencesKeys.VIRTUALIZER] = virtualizer
            prefs[PreferencesKeys.REPLAY_GAIN] = replayGain
            prefs[PreferencesKeys.CROSSFADE_SECONDS] = crossfade
        }
    }

    suspend fun updateTheme(theme: AppTheme) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.THEME] = theme.id
        }
    }

    suspend fun updateLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.LANGUAGE] = language.code
        }
    }

    suspend fun updateVisualizerMode(mode: VisualizerMode) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.VISUALIZER_MODE] = mode.name
        }
    }

    suspend fun updateClarityMode(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.CLARITY_MODE] = enabled
        }
    }

    suspend fun updateAutoDownloadCovers(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.AUTO_DOWNLOAD_COVERS] = enabled
        }
    }

    suspend fun updateLiquidBackground(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.LIQUID_BG_ENABLED] = enabled
        }
    }

    suspend fun updateAudioReactiveBackground(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.AUDIO_REACTIVE_ENABLED] = enabled
        }
    }

    suspend fun updateUserProfile(profile: UserProfile) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.USER_DISPLAY_NAME] = profile.displayName
            prefs[PreferencesKeys.USER_EMAIL] = profile.email
            prefs[PreferencesKeys.USER_AVATAR_PRESET] = profile.avatarPreset
            val avatarUri = profile.avatarUri
            if (avatarUri != null) {
                prefs[PreferencesKeys.USER_AVATAR_URI] = avatarUri
            } else {
                prefs.remove(PreferencesKeys.USER_AVATAR_URI)
            }
            prefs[PreferencesKeys.USER_IS_LOGGED_IN] = profile.isLoggedIn
        }
    }

    suspend fun updateBubbleSettings(bubble: BubbleSettings) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.BUBBLE_ENABLED] = bubble.isEnabled
            prefs[PreferencesKeys.BUBBLE_POSITION] = bubble.position.id
            prefs[PreferencesKeys.BUBBLE_SIZE] = bubble.size.dp
            prefs[PreferencesKeys.BUBBLE_TRANSPARENCY] = bubble.transparency
            prefs[PreferencesKeys.BUBBLE_STYLE] = bubble.style.id
            prefs[PreferencesKeys.BUBBLE_SHOW_ON] = bubble.showOn.id
            prefs[PreferencesKeys.BUBBLE_CAMERA_POSITION] = bubble.cameraPosition.id
            prefs[PreferencesKeys.DYNAMIC_DROP_ENABLED] = bubble.isDynamicDropEnabled
        }
    }

    suspend fun updateBubbleEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.BUBBLE_ENABLED] = enabled
        }
    }

    suspend fun updateBubblePosition(pos: BubblePosition) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.BUBBLE_POSITION] = pos.id
        }
    }

    suspend fun updateBubbleSize(size: BubbleSize) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.BUBBLE_SIZE] = size.dp
        }
    }

    suspend fun updateBubbleTransparency(transparency: Float) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.BUBBLE_TRANSPARENCY] = transparency
        }
    }

    suspend fun updateBubbleStyle(style: BubbleStyle) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.BUBBLE_STYLE] = style.id
        }
    }

    suspend fun updateBubbleShowOn(showOn: BubbleShowOn) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.BUBBLE_SHOW_ON] = showOn.id
        }
    }

    suspend fun updateCameraCutoutPosition(position: CameraCutoutPosition) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.BUBBLE_CAMERA_POSITION] = position.id
        }
    }

    suspend fun updateDynamicDropEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.DYNAMIC_DROP_ENABLED] = enabled
        }
    }

    suspend fun addCustomMusicFolder(uriString: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[PreferencesKeys.CUSTOM_MUSIC_FOLDERS] ?: emptySet()
            prefs[PreferencesKeys.CUSTOM_MUSIC_FOLDERS] = current + uriString
        }
    }

    suspend fun removeCustomMusicFolder(uriString: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[PreferencesKeys.CUSTOM_MUSIC_FOLDERS] ?: emptySet()
            prefs[PreferencesKeys.CUSTOM_MUSIC_FOLDERS] = current - uriString
        }
    }

    suspend fun setCustomMusicFolders(folders: Set<String>) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.CUSTOM_MUSIC_FOLDERS] = folders
        }
    }

    /**
     * Apply all portable player settings in one DataStore transaction.
     * This keeps the settings portion of profile import internally consistent.
     */
    suspend fun applyImportedSettings(
        theme: AppTheme,
        uiStyle: com.example.domain.model.UiStyle,
        language: AppLanguage,
        clarityMode: Boolean,
        autoDownloadCovers: Boolean,
        visualizerMode: VisualizerMode,
        liquidBackgroundEnabled: Boolean,
        audioReactiveEnabled: Boolean,
        volume: Float,
        speed: Float,
        pitch: Float,
        equalizerPreset: String,
        equalizerGains: List<Float>,
        preampDb: Float,
        bassBoost: Int,
        virtualizer: Int,
        replayGain: Boolean,
        crossfadeSeconds: Int,
        noiseSuppressorEnabled: Boolean,
        softwareNoiseReductionLevel: Float,
        customMusicFolders: Set<String>
    ) {
        val safeVolume = (if (volume.isFinite()) volume else 0.85f).coerceIn(0f, 1f)
        val safeSpeed = (if (speed.isFinite()) speed else 1f).coerceIn(0.25f, 3f)
        val safePitch = (if (pitch.isFinite()) pitch else 0f).coerceIn(-12f, 12f)
        val safeGains = EqualizerSpec.resampleTo10Bands(equalizerGains)
        val safePreamp = EqualizerSpec.clampPreamp(preampDb)
        val safeNoiseReduction = (if (softwareNoiseReductionLevel.isFinite()) softwareNoiseReductionLevel else 0f).coerceIn(0f, 1f)

        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.THEME] = theme.id
            prefs[PreferencesKeys.UI_STYLE] = uiStyle.id
            prefs[PreferencesKeys.LANGUAGE] = language.code
            prefs[PreferencesKeys.CLARITY_MODE] = clarityMode
            prefs[PreferencesKeys.AUTO_DOWNLOAD_COVERS] = autoDownloadCovers
            prefs[PreferencesKeys.VISUALIZER_MODE] = visualizerMode.name
            prefs[PreferencesKeys.LIQUID_BG_ENABLED] = liquidBackgroundEnabled
            prefs[PreferencesKeys.AUDIO_REACTIVE_ENABLED] = audioReactiveEnabled
            prefs[PreferencesKeys.VOLUME] = safeVolume
            prefs[PreferencesKeys.SPEED] = safeSpeed
            prefs[PreferencesKeys.PITCH] = safePitch
            prefs[PreferencesKeys.EQ_PRESET] = equalizerPreset
            prefs[PreferencesKeys.EQ_GAINS] = safeGains.joinToString(",")
            prefs[PreferencesKeys.PREAMP_DB] = safePreamp
            prefs[PreferencesKeys.BASS_BOOST] = bassBoost.coerceIn(0, 100)
            prefs[PreferencesKeys.VIRTUALIZER] = virtualizer.coerceIn(0, 100)
            prefs[PreferencesKeys.REPLAY_GAIN] = replayGain
            prefs[PreferencesKeys.CROSSFADE_SECONDS] = crossfadeSeconds.coerceIn(0, 30)
            prefs[PreferencesKeys.NOISE_SUPPRESSOR_ENABLED] = noiseSuppressorEnabled
            prefs[PreferencesKeys.SOFTWARE_NOISE_REDUCTION_LEVEL] = safeNoiseReduction
            prefs[PreferencesKeys.CUSTOM_MUSIC_FOLDERS] = customMusicFolders
        }
    }

    suspend fun updateUiStyle(uiStyle: com.example.domain.model.UiStyle) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.UI_STYLE] = uiStyle.id
        }
    }

    suspend fun updateLimiterEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.LIMITER_ENABLED] = enabled
        }
    }

    suspend fun updateExciterEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.EXCITER_ENABLED] = enabled
        }
    }

    suspend fun updateStereoWidenerEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.STEREO_WIDENER_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateNoiseSuppressorEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.NOISE_SUPPRESSOR_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateSoftwareNoiseReductionLevel(level: Float) {
        val safe = (if (level.isFinite()) level else 0f).coerceIn(0f, 1f)
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.SOFTWARE_NOISE_REDUCTION_LEVEL] = safe
            }
        } catch (_: Exception) {}
    }

    suspend fun updateFloat32EngineEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.FLOAT32_ENGINE_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateStudioDrcEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.STUDIO_DRC_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updatePinCredentials(enabled: Boolean, hash: String, salt: String) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.PIN_LOCK_ENABLED] = enabled
                prefs[PreferencesKeys.PIN_HASH] = hash
                prefs[PreferencesKeys.PIN_SALT] = salt
                if (!enabled) {
                    prefs[PreferencesKeys.BIOMETRIC_LOCK_ENABLED] = false
                }
            }
        } catch (_: Exception) {}
    }

    suspend fun updateBiometricLockEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.BIOMETRIC_LOCK_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateBiometricMode(mode: BiometricAuthMode) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.BIOMETRIC_MODE] = mode.id
            }
        } catch (_: Exception) {}
    }

    suspend fun updateSensorPlacement(placement: FingerprintSensorPlacement) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.SENSOR_PLACEMENT] = placement.id
            }
        } catch (_: Exception) {}
    }

    suspend fun updatePinLockoutUntil(epochMs: Long) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.PIN_LOCKOUT_UNTIL_MS] = epochMs.coerceAtLeast(0L)
            }
        } catch (_: Exception) {}
    }

    suspend fun updateAmbientMaskingEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.AMBIENT_MASKING_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateAcousticCocoon(enabled: Boolean, volume: Float) {
        val safeVol = (if (volume.isFinite()) volume else 0.28f).coerceIn(0.05f, 0.85f)
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.ACOUSTIC_COCOON_ENABLED] = enabled
                prefs[PreferencesKeys.ACOUSTIC_COCOON_VOLUME] = safeVol
            }
        } catch (_: Exception) {}
    }

    suspend fun suppressSmartPlaylist(smartType: String) {
        if (smartType.isBlank()) return
        try {
            context.dataStore.edit { prefs ->
                val current = prefs[PreferencesKeys.SUPPRESSED_SMART_PLAYLISTS] ?: emptySet()
                prefs[PreferencesKeys.SUPPRESSED_SMART_PLAYLISTS] = current + smartType
            }
        } catch (_: Exception) {}
    }

    suspend fun clearSuppressedSmartPlaylists() {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.SUPPRESSED_SMART_PLAYLISTS] = emptySet()
            }
        } catch (_: Exception) {}
    }

    suspend fun updateLastQueue(trackIds: List<String>) {
        try {
            val encoded = trackIds.take(500).joinToString("|")
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.LAST_QUEUE_TRACK_IDS] = encoded
            }
        } catch (_: Exception) {}
    }

    suspend fun updateNavigationSnapshot(
        destination: AppDestination,
        selectedFolder: String?,
        isFolderViewMode: Boolean
    ) {
        try {
            val safeDest = if (destination == AppDestination.PROFILE) AppDestination.LIBRARY else destination
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.LAST_DESTINATION] = safeDest.name
                prefs[PreferencesKeys.LAST_SELECTED_FOLDER] = selectedFolder ?: ""
                prefs[PreferencesKeys.LAST_IS_FOLDER_VIEW_MODE] = isFolderViewMode
            }
        } catch (_: Exception) {}
    }

    suspend fun updateWhisperModelPath(path: String) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.WHISPER_MODEL_PATH] = path
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeTranslationPair(source: AppLanguage, target: AppLanguage) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_TRANSLATE_SOURCE_CODE] = source.code
                prefs[PreferencesKeys.IME_TRANSLATE_TARGET_CODE] = target.code
            }
        } catch (_: Exception) {}
    }

    suspend fun updateTypewriterAnimationEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.TYPEWRITER_ANIMATION_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeActiveLanguageIds(ids: List<String>) {
        val clean = ids.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(3)
            .ifEmpty { listOf("en") }
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_ACTIVE_LANGUAGE_IDS] = clean.joinToString(",")
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeKeyboardHeightScale(scale: Float) {
        val safe = (if (scale.isFinite()) scale else 1.0f).coerceIn(0.85f, 1.25f)
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_KEYBOARD_HEIGHT_SCALE] = safe
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeOneHandedSide(side: com.example.ime.engine.OneHandedSide) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_ONE_HANDED_SIDE] = side.id
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeNumberRowEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_NUMBER_ROW_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeKeyPetalEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_KEY_PETAL_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeHapticsEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_HAPTICS_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeSoundClickEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_SOUND_CLICK_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeAutocorrectEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_AUTOCORRECT_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeSwipeTypingEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_SWIPE_TYPING_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeAdvancedModeEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_ADVANCED_MODE_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun updateImeClipboardHistoryEnabled(enabled: Boolean) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.IME_CLIPBOARD_HISTORY_ENABLED] = enabled
            }
        } catch (_: Exception) {}
    }

    suspend fun recordImeRecentEmoji(glyph: String) {
        val clean = glyph.trim()
        if (clean.isBlank()) return
        try {
            context.dataStore.edit { prefs ->
                val current = (prefs[PreferencesKeys.IME_RECENT_EMOJIS] ?: "")
                    .split("\u001F")
                    .filter { it.isNotBlank() && it != clean }
                val updated = (listOf(clean) + current).take(24)
                prefs[PreferencesKeys.IME_RECENT_EMOJIS] = updated.joinToString("\u001F")
            }
        } catch (_: Exception) {}
    }

    suspend fun updateGraphicsPerformanceMode(mode: GraphicsPerformanceMode) {
        try {
            context.dataStore.edit { prefs ->
                prefs[PreferencesKeys.GRAPHICS_PERFORMANCE_MODE] = mode.id
            }
        } catch (_: Exception) {}
    }
}

