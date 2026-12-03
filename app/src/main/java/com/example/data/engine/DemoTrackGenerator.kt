package com.example.data.engine

import android.content.Context
import android.util.Log
import com.example.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates rich, high-fidelity demo audio tracks (16-bit 44.1kHz Stereo PCM WAV)
 * with deep dynamic sub-bass (40-60Hz), punchy kicks, and analog synth pads.
 * This guarantees that the player can immediately play audio with rich, dynamic bass
 * even on fresh installations or devices/emulators with an empty MediaStore.
 */
object DemoTrackGenerator {

    private const val TAG = "DemoTrackGenerator"
    private const val SAMPLE_RATE = 44100
    private const val CHANNELS = 2

    suspend fun ensureDemoTracks(context: Context): List<Track> = withContext(Dispatchers.IO) {
        val demoDir = File(context.filesDir, "demo_audio")
        if (!demoDir.exists()) {
            demoDir.mkdirs()
        }

        val track1File = File(demoDir, "liquid_bass_experience.wav")
        val track2File = File(demoDir, "deep_neon_groove.wav")

        if (!track1File.exists() || track1File.length() < 1000) {
            try {
                generateBassExperienceWav(track1File, durationSec = 14)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate demo track 1", e)
            }
        }

        if (!track2File.exists() || track2File.length() < 1000) {
            try {
                generateNeonGrooveWav(track2File, durationSec = 14)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate demo track 2", e)
            }
        }

        val result = mutableListOf<Track>()
        if (track1File.exists() && track1File.length() > 1000) {
            result.add(
                Track(
                    id = "demo_liquid_bass",
                    title = "Liquid Bass Experience",
                    artist = "Aurionyx Sound Studio",
                    album = "Sub-Bass & Dynamics",
                    durationMs = 14000L,
                    uri = track1File.absolutePath,
                    folderName = "Demo Tracks",
                    albumArtUri = null,
                    genre = "Electronic / Bass",
                    year = "2026",
                    trackNumber = 1,
                    format = "WAV",
                    fileSize = track1File.length(),
                    dateAdded = System.currentTimeMillis(),
                    isFavorite = true
                )
            )
        }

        if (track2File.exists() && track2File.length() > 1000) {
            result.add(
                Track(
                    id = "demo_neon_groove",
                    title = "Deep Neon Groove",
                    artist = "Aurionyx Sound Studio",
                    album = "Dynamic Analog Waves",
                    durationMs = 14000L,
                    uri = track2File.absolutePath,
                    folderName = "Demo Tracks",
                    albumArtUri = null,
                    genre = "Synthwave / Bass",
                    year = "2026",
                    trackNumber = 2,
                    format = "WAV",
                    fileSize = track2File.length(),
                    dateAdded = System.currentTimeMillis() + 1000L,
                    isFavorite = false
                )
            )
        }

        result
    }

    /**
     * Synthesizes an 808-style deep sub-bass drop with punchy kicks and lush stereo chords.
     */
    private fun generateBassExperienceWav(file: File, durationSec: Int) {
        val totalSamples = durationSec * SAMPLE_RATE
        val bpm = 120.0
        val beatLengthSec = 60.0 / bpm // 0.5s per beat

        FileOutputStream(file).use { fos ->
            writeWavHeader(fos, totalSamples, SAMPLE_RATE, CHANNELS)

            val buffer = ByteBuffer.allocate(4096 * 4).order(ByteOrder.LITTLE_ENDIAN)
            val twoPi = 2.0 * PI

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / SAMPLE_RATE
                val beatTime = t % beatLengthSec
                val beatIndex = (t / beatLengthSec).toInt()

                // 1. Kick & Sub-Bass (Drops from 140 Hz down to 48 Hz with warm saturation)
                val kickDecay = exp(-beatTime * 8.0)
                val kickFreq = 48.0 + 92.0 * exp(-beatTime * 25.0)
                val kickSine = sin(twoPi * kickFreq * beatTime)
                // Soft overdrive saturation for analog warmth
                val kickSignal = Math.tanh(kickSine * 1.8) * kickDecay * 0.65

                // 2. Rolling Deep Sub-Bass Drone (44 Hz and 55 Hz with slow modulation)
                val subFreq = if ((beatIndex % 8) < 4) 48.0 else 58.0
                val subOsc = sin(twoPi * subFreq * t) + 0.35 * sin(twoPi * (subFreq * 2.0) * t)
                val subSignal = Math.tanh(subOsc * 1.4) * 0.40

                // 3. Stereo Synth Pad chords (Warm stereo wash)
                val chordFreq1 = if ((beatIndex % 8) < 4) 220.0 else 246.94 // A3 / B3
                val chordFreq2 = if ((beatIndex % 8) < 4) 261.63 else 293.66 // C4 / D4
                val chordFreq3 = if ((beatIndex % 8) < 4) 329.63 else 369.99 // E4 / F#4

                val padL = 0.12 * (sin(twoPi * chordFreq1 * t) + sin(twoPi * chordFreq3 * t * 1.002))
                val padR = 0.12 * (sin(twoPi * chordFreq2 * t) + sin(twoPi * chordFreq3 * t * 0.998))

                // Combine and apply master envelope
                val masterEnv = if (t < 0.2) t / 0.2 else if (t > durationSec - 0.5) (durationSec - t) / 0.5 else 1.0

                val leftSample = ((kickSignal + subSignal + padL) * masterEnv).coerceIn(-0.95, 0.95)
                val rightSample = ((kickSignal + subSignal + padR) * masterEnv).coerceIn(-0.95, 0.95)

                val leftShort = (leftSample * 32767.0).toInt().toShort()
                val rightShort = (rightSample * 32767.0).toInt().toShort()

                buffer.putShort(leftShort)
                buffer.putShort(rightShort)

                if (!buffer.hasRemaining()) {
                    fos.write(buffer.array())
                    buffer.clear()
                }
            }

            if (buffer.position() > 0) {
                fos.write(buffer.array(), 0, buffer.position())
            }
        }
    }

    /**
     * Synthesizes a dynamic cyber synthwave track with punchy bass arpeggios.
     */
    private fun generateNeonGrooveWav(file: File, durationSec: Int) {
        val totalSamples = durationSec * SAMPLE_RATE
        val bpm = 125.0
        val sixteenthSec = 60.0 / (bpm * 4.0)

        FileOutputStream(file).use { fos ->
            writeWavHeader(fos, totalSamples, SAMPLE_RATE, CHANNELS)

            val buffer = ByteBuffer.allocate(4096 * 4).order(ByteOrder.LITTLE_ENDIAN)
            val twoPi = 2.0 * PI

            val bassNotes = doubleArrayOf(55.0, 55.0, 110.0, 73.4, 55.0, 82.4, 110.0, 65.4)

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / SAMPLE_RATE
                val step = (t / sixteenthSec).toInt()
                val stepTime = t % sixteenthSec

                val noteFreq = bassNotes[step % bassNotes.size]
                val noteEnv = exp(-stepTime * 12.0)
                val bassWave = sin(twoPi * noteFreq * stepTime) + 0.4 * sin(twoPi * (noteFreq * 2) * stepTime)
                val punchyBass = Math.tanh(bassWave * 1.6) * noteEnv * 0.55

                // Deep 45Hz sub layer
                val subBass = sin(twoPi * 45.0 * t) * 0.35

                // Hi-hat pulse on off-beats
                val hatDecay = exp(-stepTime * 45.0)
                val noise = ((i % 71).toDouble() / 71.0 - 0.5) * 2.0
                val hat = if (step % 2 == 1) noise * hatDecay * 0.15 else 0.0

                val masterEnv = if (t < 0.2) t / 0.2 else if (t > durationSec - 0.5) (durationSec - t) / 0.5 else 1.0

                val leftSample = ((punchyBass + subBass + hat * 0.7) * masterEnv).coerceIn(-0.95, 0.95)
                val rightSample = ((punchyBass + subBass + hat * 1.3) * masterEnv).coerceIn(-0.95, 0.95)

                buffer.putShort((leftSample * 32767.0).toInt().toShort())
                buffer.putShort((rightSample * 32767.0).toInt().toShort())

                if (!buffer.hasRemaining()) {
                    fos.write(buffer.array())
                    buffer.clear()
                }
            }

            if (buffer.position() > 0) {
                fos.write(buffer.array(), 0, buffer.position())
            }
        }
    }

    private fun writeWavHeader(
        out: FileOutputStream,
        totalAudioSamples: Int,
        sampleRate: Int,
        channels: Int
    ) {
        val byteRate = sampleRate * channels * 2
        val dataSize = totalAudioSamples * channels * 2
        val chunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put('R'.code.toByte()).put('I'.code.toByte()).put('F'.code.toByte()).put('F'.code.toByte())
        header.putInt(chunkSize)
        header.put('W'.code.toByte()).put('A'.code.toByte()).put('V'.code.toByte()).put('E'.code.toByte())
        header.put('f'.code.toByte()).put('m'.code.toByte()).put('t'.code.toByte()).put(' '.code.toByte())
        header.putInt(16) // Subchunk1Size
        header.putShort(1) // AudioFormat (PCM)
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort((channels * 2).toShort()) // BlockAlign
        header.putShort(16) // BitsPerSample
        header.put('d'.code.toByte()).put('a'.code.toByte()).put('t'.code.toByte()).put('a'.code.toByte())
        header.putInt(dataSize)

        out.write(header.array())
    }
}
