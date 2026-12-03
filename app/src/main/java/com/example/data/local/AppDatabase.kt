package com.example.data.local

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AudioPinDao
import com.example.data.local.dao.PlaylistDao
import com.example.data.local.dao.RadioStationDao
import com.example.data.local.dao.TrackDao
import com.example.data.local.dao.UserProfileDao
import com.example.data.local.dao.VideoDao
import com.example.data.local.entity.*

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        RadioStationEntity::class,
        PlayHistoryEntity::class,
        VideoEntity::class,
        VideoPlaylistEntity::class,
        VideoPlaylistItemEntity::class,
        UserProfileEntity::class,
        AudioPinEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun radioStationDao(): RadioStationDao
    abstract fun videoDao(): VideoDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun audioPinDao(): AudioPinDao

    companion object {
        const val DB_NAME = "liquid_audio_player.db"
        private const val PREFS_NAME = "laplayer_db_meta"
        private const val KEY_DB_V5_CLEARED = "db_v5_cleared_done"

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `user_profiles` (
                            `email` TEXT NOT NULL,
                            `passwordHash` TEXT NOT NULL,
                            `displayName` TEXT NOT NULL DEFAULT 'Aurionyx User',
                            `avatarPreset` TEXT NOT NULL DEFAULT 'neon_aurora',
                            `avatarUri` TEXT,
                            `theme` TEXT NOT NULL DEFAULT 'aqua_glass',
                            `language` TEXT NOT NULL DEFAULT 'en',
                            `equalizerPresetsJson` TEXT NOT NULL DEFAULT '{}',
                            `playlistsJson` TEXT NOT NULL DEFAULT '[]',
                            `favoritesJson` TEXT NOT NULL DEFAULT '[]',
                            `noiseSuppressorEnabled` INTEGER NOT NULL DEFAULT 0,
                            `createdAt` INTEGER NOT NULL DEFAULT 0,
                            PRIMARY KEY(`email`)
                        )
                        """.trimIndent()
                    )
                } catch (e: Exception) {
                    Log.w("AppDatabase", "Migration 4->5 table creation caught exception", e)
                }
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                try {
                    db.execSQL(
                        "ALTER TABLE `user_profiles` ADD COLUMN `noiseSuppressorEnabled` INTEGER NOT NULL DEFAULT 0"
                    )
                } catch (e: Exception) {
                    Log.w("AppDatabase", "Migration 5->6 user_profiles column check: ${e.message}")
                }
                try {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `audio_pins` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `trackId` TEXT NOT NULL,
                            `trackTitle` TEXT NOT NULL,
                            `trackArtist` TEXT NOT NULL DEFAULT '',
                            `trackUri` TEXT NOT NULL DEFAULT '',
                            `timestampMs` INTEGER NOT NULL,
                            `label` TEXT NOT NULL DEFAULT '',
                            `note` TEXT NOT NULL DEFAULT '',
                            `ldockDocUri` TEXT,
                            `ldockDocTitle` TEXT,
                            `ldockPage` INTEGER NOT NULL DEFAULT 1,
                            `createdAt` INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                } catch (e: Exception) {
                    Log.w("AppDatabase", "Migration 5->6 audio_pins creation caught exception", e)
                }
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    ensureCleanV5Database(context.applicationContext)
                    try {
                        buildDatabase(context.applicationContext).also { INSTANCE = it }
                    } catch (e: Exception) {
                        Log.e("AppDatabase", "Error initializing AppDatabase, resetting and retrying", e)
                        try {
                            context.applicationContext.deleteDatabase(DB_NAME)
                        } catch (_: Exception) {}
                        buildDatabase(context.applicationContext).also { INSTANCE = it }
                    }
                }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                DB_NAME
            )
                .addMigrations(MIGRATION_4_5, MIGRATION_5_6)
                .fallbackToDestructiveMigration(true)
                .fallbackToDestructiveMigrationOnDowngrade(true)
                .build()
        }

        private fun ensureCleanV5Database(context: Context) {
            try {
                val sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val alreadyCleared = sp.getBoolean(KEY_DB_V5_CLEARED, false)
                if (!alreadyCleared) {
                    context.deleteDatabase(DB_NAME)
                    sp.edit().putBoolean(KEY_DB_V5_CLEARED, true).apply()
                    Log.i("AppDatabase", "Performed one-time clean initialization for database v5")
                }
            } catch (e: Exception) {
                Log.w("AppDatabase", "Could not check or clear v5 db", e)
            }
        }

        fun resetDatabase(context: Context) {
            synchronized(this) {
                try {
                    INSTANCE?.close()
                } catch (_: Exception) {}
                INSTANCE = null
                try {
                    context.applicationContext.deleteDatabase(DB_NAME)
                } catch (_: Exception) {}
            }
        }
    }
}
