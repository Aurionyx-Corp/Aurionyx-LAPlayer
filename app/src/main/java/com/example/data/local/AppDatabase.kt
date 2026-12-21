package com.example.data.local

import android.content.Context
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
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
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
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `user_profiles` ADD COLUMN `noiseSuppressorEnabled` INTEGER NOT NULL DEFAULT 0"
                )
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
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    // Never delete an existing user database as an automatic recovery strategy.
                    // A failed or unsupported migration must preserve the original database file.
                    buildDatabase(context.applicationContext).also { INSTANCE = it }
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
                .build()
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
