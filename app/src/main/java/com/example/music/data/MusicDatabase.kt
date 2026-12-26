package com.example.music.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackEntity::class,
        TrackFts::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        QueueItemEntity::class,
        BookmarkEntity::class,
        PlayHistoryEntity::class,
        LibraryEntity::class,
        ScanStateEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun dao(): MusicDao

    companion object {
        const val NAME = "kinako-library.db"

        @Volatile
        private var instance: MusicDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_albumArtist ON tracks(albumArtist)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_tracks_rating ON tracks(rating)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN lyricsOffsetMs INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun get(context: Context): MusicDatabase =
            instance ?: synchronized(this) {
                instance ?: open(context.applicationContext).also { instance = it }
            }

        fun checkpoint(context: Context) {
            get(context).openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
        }

        fun closeAndReset() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }

        private fun open(context: Context): MusicDatabase =
            Room.databaseBuilder(context, MusicDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
