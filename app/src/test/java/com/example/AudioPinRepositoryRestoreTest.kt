package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.repository.AudioPinRepository
import com.example.domain.model.AudioPin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AudioPinRepositoryRestoreTest {

    @Test
    fun restorePinsSkipsDuplicatesWithinOneBackupAndAgainstExistingRows() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = AudioPinRepository(database.audioPinDao())
            val existing = pin(timestampMs = 10_000L)
            repository.insertPin(existing)

            val imported = listOf(
                pin(timestampMs = 10_500L), // Duplicate of the persisted row (< 1 second).
                pin(timestampMs = 20_000L),
                pin(timestampMs = 20_500L), // Duplicate of the preceding imported row.
                pin(timestampMs = 21_500L), // Exactly 1 second away: distinct by contract.
                pin(timestampMs = 30_000L, ldockDocUri = "content://docs/one"),
                pin(timestampMs = 30_500L, ldockDocUri = "content://docs/two")
            )

            assertEquals(4, repository.restorePins(imported))
            assertEquals(5, repository.getAllPinsDirect().size)
        } finally {
            database.close()
        }
    }

    @Test
    fun restorePinsDoesNotInsertAnythingWhenBackupContainsOnlyDuplicates() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = AudioPinRepository(database.audioPinDao())
            repository.insertPin(pin(timestampMs = 5_000L))

            assertEquals(
                0,
                repository.restorePins(
                    listOf(pin(timestampMs = 5_100L), pin(timestampMs = 5_200L))
                )
            )
            assertEquals(1, repository.getAllPinsDirect().size)
        } finally {
            database.close()
        }
    }

    private fun pin(
        timestampMs: Long,
        ldockDocUri: String? = null
    ) = AudioPin(
        trackId = "track-1",
        trackTitle = "Test Track",
        trackArtist = "Test Artist",
        trackUri = "content://music/track-1",
        timestampMs = timestampMs,
        ldockDocUri = ldockDocUri
    )
}
