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
        QueueMetaEntity::class,
        BookmarkEntity::class,
        PlayHistoryEntity::class,
        LibraryEntity::class,
        ScanStateEntity::class,
    ],
    version = 4,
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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE queue_items ADD COLUMN entryId TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS queue_meta (
                        id INTEGER NOT NULL PRIMARY KEY,
                        playOrder TEXT NOT NULL,
                        currentEntryId TEXT,
                        shuffleEnabled INTEGER NOT NULL,
                        repeatMode TEXT NOT NULL,
                        version INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.query("SELECT position, trackId FROM queue_items ORDER BY position ASC").use { cursor ->
                    val play = mutableListOf<String>()
                    while (cursor.moveToNext()) {
                        val position = cursor.getInt(0)
                        val trackId = cursor.getString(1)
                        val entryId = "legacy-$position-$trackId"
                        db.execSQL(
                            "UPDATE queue_items SET entryId = ? WHERE position = ?",
                            arrayOf<Any>(entryId, position),
                        )
                        play += entryId
                    }
                    db.execSQL(
                        "INSERT OR REPLACE INTO queue_meta (id, playOrder, currentEntryId, shuffleEnabled, repeatMode, version) VALUES (1, ?, ?, 0, 'All', 1)",
                        arrayOf(play.joinToString(","), play.firstOrNull()),
                    )
                }
            }
        }

        fun get(context: Context): MusicDatabase =
            instance ?: synchronized(this) {
                instance ?: open(context.applicationContext).also { instance = it }
            }

        fun checkpoint(context: Context): Triple<Int, Int, Int> {
            get(context).openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { cursor ->
                if (!cursor.moveToFirst()) return Triple(1, -1, -1)
                return Triple(cursor.getInt(0), cursor.getInt(1), cursor.getInt(2))
            }
        }

        fun closeAndReset() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }

        private fun open(context: Context): MusicDatabase =
            Room.databaseBuilder(context, MusicDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()
    }
}
