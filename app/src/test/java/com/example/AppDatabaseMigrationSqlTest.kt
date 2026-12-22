package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppDatabaseMigrationSqlTest {

    @Test
    fun migration4To5CreatesExpectedProfileColumns() {
        val helper = createDatabase(version = 4) { }
        try {
            val db = helper.writableDatabase
            AppDatabase.MIGRATION_4_5.migrate(db)

            val columns = tableColumns(db, "user_profiles")
            assertEquals(
                setOf(
                    "email", "passwordHash", "displayName", "avatarPreset", "avatarUri",
                    "theme", "language", "equalizerPresetsJson", "playlistsJson",
                    "favoritesJson", "createdAt"
                ),
                columns
            )
            assertFalse("noiseSuppressorEnabled" in columns)
        } finally {
            helper.close()
        }
    }

    @Test
    fun migration5To6PreservesProfileAndCreatesAudioPins() {
        val helper = createDatabase(version = 5) { db ->
            db.execSQL(
                """
                CREATE TABLE user_profiles (
                    email TEXT NOT NULL,
                    passwordHash TEXT NOT NULL,
                    displayName TEXT NOT NULL,
                    avatarPreset TEXT NOT NULL,
                    avatarUri TEXT,
                    theme TEXT NOT NULL,
                    language TEXT NOT NULL,
                    equalizerPresetsJson TEXT NOT NULL,
                    playlistsJson TEXT NOT NULL,
                    favoritesJson TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    PRIMARY KEY(email)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO user_profiles (
                    email, passwordHash, displayName, avatarPreset, avatarUri,
                    theme, language, equalizerPresetsJson, playlistsJson,
                    favoritesJson, createdAt
                ) VALUES (
                    'local-test', 'hash', 'Test User', 'lotus', NULL,
                    'aqua_glass', 'en', '{}', '[]', '[]', 12345
                )
                """.trimIndent()
            )
        }

        try {
            val db = helper.writableDatabase
            AppDatabase.MIGRATION_5_6.migrate(db)

            db.query(
                "SELECT email, displayName, noiseSuppressorEnabled, createdAt FROM user_profiles"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("local-test", cursor.getString(0))
                assertEquals("Test User", cursor.getString(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals(12345L, cursor.getLong(3))
                assertFalse(cursor.moveToNext())
            }

            assertEquals(
                setOf(
                    "email", "passwordHash", "displayName", "avatarPreset", "avatarUri",
                    "theme", "language", "equalizerPresetsJson", "playlistsJson",
                    "favoritesJson", "noiseSuppressorEnabled", "createdAt"
                ),
                tableColumns(db, "user_profiles")
            )
            assertEquals(
                setOf(
                    "id", "trackId", "trackTitle", "trackArtist", "trackUri",
                    "timestampMs", "label", "note", "ldockDocUri", "ldockDocTitle",
                    "ldockPage", "createdAt"
                ),
                tableColumns(db, "audio_pins")
            )
        } finally {
            helper.close()
        }
    }

    private fun createDatabase(
        version: Int,
        createSchema: (SupportSQLiteDatabase) -> Unit
    ): SupportSQLiteOpenHelper {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(null)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    createSchema(db)
                }

                override fun onUpgrade(
                    db: SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int
                ) = Unit
            })
            .build()
        return FrameworkSQLiteOpenHelperFactory().create(configuration)
    }

    private fun tableColumns(db: SupportSQLiteDatabase, table: String): Set<String> {
        val columns = mutableSetOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIndex = cursor.getColumnIndexOrThrow("name")
            while (cursor.moveToNext()) columns += cursor.getString(nameIndex)
        }
        return columns
    }
}
