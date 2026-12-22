package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.PlayerPreferences
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppTheme
import com.example.domain.model.EqualizerPreset
import com.example.domain.model.UiStyle
import com.example.domain.model.VisualizerMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlayerPreferencesImportTest {

    @Test
    fun importedSettingsArePersistedAsOneValidatedSnapshot() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.filesDir.resolve("datastore/liquid_player_prefs.preferences_pb").delete()
        val preferences = PlayerPreferences(context)

        preferences.applyImportedSettings(
            theme = AppTheme.WATER_ON_SAND,
            uiStyle = UiStyle.LIQUID_GLASS,
            language = AppLanguage.RUSSIAN,
            clarityMode = true,
            autoDownloadCovers = false,
            visualizerMode = VisualizerMode.LIQUID_WAVE,
            liquidBackgroundEnabled = false,
            audioReactiveEnabled = true,
            volume = 1.5f,
            speed = 4f,
            pitch = -20f,
            equalizerPreset = "Import Test",
            equalizerGains = listOf(-3f, -2f, -1f, 0f, 1f, 2f, 3f, 4f, 5f, 6f),
            preampDb = 2f,
            bassBoost = 140,
            virtualizer = -10,
            replayGain = false,
            crossfadeSeconds = 45,
            noiseSuppressorEnabled = true,
            softwareNoiseReductionLevel = 1.5f,
            customMusicFolders = setOf("content://music/one", "content://music/two")
        )

        val saved = preferences.settingsFlow.first()
        assertEquals(AppTheme.WATER_ON_SAND, saved.theme)
        assertEquals(UiStyle.LIQUID_GLASS, saved.uiStyle)
        assertEquals(AppLanguage.RUSSIAN, saved.language)
        assertEquals(true, saved.clarityMode)
        assertEquals(false, saved.autoDownloadCovers)
        assertEquals(1f, saved.volume, 0.001f)
        assertEquals(3f, saved.speed, 0.001f)
        assertEquals(-12f, saved.pitch, 0.001f)
        assertEquals("Import Test", saved.equalizerPreset)
        assertEquals(2f, saved.preampDb, 0.001f)
        assertEquals(100, saved.bassBoost)
        assertEquals(0, saved.virtualizer)
        assertEquals(false, saved.replayGainEnabled)
        assertEquals(30, saved.crossfadeSeconds)
        assertEquals(true, saved.noiseSuppressorEnabled)
        assertEquals(1f, saved.softwareNoiseReductionLevel, 0.001f)
        assertEquals(setOf("content://music/one", "content://music/two"), saved.customMusicFolders)
    }
    @Test
    fun customEqualizerPresetsSurvivePreferencesRecreation() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.filesDir.resolve("datastore/liquid_player_prefs.preferences_pb").delete()
        val firstInstance = PlayerPreferences(context)
        val expected = listOf(
            EqualizerPreset("Ocean Detail", listOf(-12f, -8f, -4f, -2f, 0f, 2f, 4f, 6f, 8f, 12f)),
            EqualizerPreset("Warm Studio", listOf(2f, 2f, 1f, 0f, -1f, -1f, 0f, 1f, 2f, 2f))
        )

        firstInstance.updateCustomEqualizerPresets(expected)

        val recreatedInstance = PlayerPreferences(context)
        assertEquals(expected, recreatedInstance.customEqualizerPresetsFlow.first())
    }

 
    @Test
    fun freshPreferencesDoNotInventAProfileIdentity() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.filesDir.resolve("datastore/liquid_player_prefs.preferences_pb").delete()
        val saved = PlayerPreferences(context).settingsFlow.first()

        assertEquals("", saved.userProfile.email)
    }

}
