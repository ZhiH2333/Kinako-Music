package com.example.music.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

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
    version = 1,
    exportSchema = false,
)
abstract class MusicDatabase : RoomDatabase() {
    abstract fun dao(): MusicDao

    companion object {
        @Volatile
        private var instance: MusicDatabase? = null

        fun get(context: Context): MusicDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MusicDatabase::class.java,
                    "kinako-library.db",
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
