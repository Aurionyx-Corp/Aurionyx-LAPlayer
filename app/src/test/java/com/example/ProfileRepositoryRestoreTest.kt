package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.repository.ProfileRepository
import com.example.domain.model.UserProfile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ProfileRepositoryRestoreTest {

    @Test
    fun saveProfileRejectsMissingLocalAccountWithoutCreatingOne() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repository = ProfileRepository(context, database.userProfileDao())
            val restored = UserProfile(
                email = "missing@example.test",
                displayName = "Restored profile"
            )

            try {
                repository.saveProfile(restored)
                fail("Expected missing local account to abort profile restore")
            } catch (expected: IllegalStateException) {
                assertEquals(
                    "Cannot restore profile because the active local profile no longer exists",
                    expected.message
                )
            }

            assertNull(database.userProfileDao().getUserProfile("missing@example.test"))
        } finally {
            database.close()
        }
    }
}
