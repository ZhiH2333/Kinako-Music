package com.example.music

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.music.data.MusicDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LibraryMigrationInstrumentedTest {
    @Test
    fun openDatabaseKeepsSchemaVersion() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = MusicDatabase.get(context)
        assertEquals(4, db.openHelper.readableDatabase.version)
    }

    @Test
    fun migrate3To4KeepsTrackAndCreatesQueueMeta() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "kinako-migrate-3-4.db"
        context.deleteDatabase(name)
        context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { sqlite ->
            sqlite.execSQL(
                """
                CREATE TABLE tracks (
                    id TEXT NOT NULL PRIMARY KEY,
                    mediaStoreId INTEGER NOT NULL,
                    uri TEXT NOT NULL,
                    path TEXT NOT NULL,
                    folder TEXT NOT NULL,
                    title TEXT NOT NULL,
                    artist TEXT NOT NULL,
                    album TEXT NOT NULL,
                    albumArtist TEXT NOT NULL,
                    trackNumber INTEGER NOT NULL,
                    discNumber INTEGER NOT NULL,
                    year INTEGER NOT NULL,
                    genre TEXT NOT NULL,
                    composer TEXT NOT NULL,
                    durationMs INTEGER NOT NULL,
                    mimeType TEXT NOT NULL,
                    sampleRate INTEGER NOT NULL,
                    bitDepth INTEGER NOT NULL,
                    bitrate INTEGER NOT NULL,
                    channels INTEGER NOT NULL,
                    sizeBytes INTEGER NOT NULL,
                    dateAdded INTEGER NOT NULL,
                    dateModified INTEGER NOT NULL,
                    rating INTEGER NOT NULL,
                    playCount INTEGER NOT NULL,
                    lastPlayedAt INTEGER NOT NULL,
                    favorite INTEGER NOT NULL,
                    lyrics TEXT NOT NULL,
                    replayGainTrack REAL,
                    replayGainAlbum REAL,
                    cuePath TEXT,
                    cueStartMs INTEGER NOT NULL,
                    cueEndMs INTEGER NOT NULL,
                    libraryId TEXT NOT NULL,
                    missing INTEGER NOT NULL,
                    lossless INTEGER NOT NULL,
                    artworkUri TEXT,
                    lyricsOffsetMs INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            sqlite.execSQL(
                """
                INSERT INTO tracks VALUES (
                    'keep-1', 1, 'file://keep', '/keep.wav', '/music', '保留曲', '艺人', '专辑', '艺人',
                    1, 1, 2024, 'Pop', '', 12000, 'audio/wav', 22050, 16, 128000, 1, 100, 1, 1,
                    0, 3, 0, 1, '歌词', NULL, NULL, NULL, 0, 0, 'local', 0, 0, NULL, 0
                )
                """.trimIndent(),
            )
            sqlite.execSQL(
                """
                CREATE TABLE queue_items (
                    position INTEGER NOT NULL PRIMARY KEY,
                    trackId TEXT NOT NULL
                )
                """.trimIndent(),
            )
            sqlite.execSQL("INSERT INTO queue_items VALUES (0, 'keep-1')")
            sqlite.version = 3
        }
        val migrated = Room.databaseBuilder(context, MusicDatabase::class.java, name)
            .addMigrations(MusicDatabase.MIGRATION_1_2, MusicDatabase.MIGRATION_2_3, MusicDatabase.MIGRATION_3_4)
            .build()
        migrated.openHelper.readableDatabase.query("SELECT title, playCount FROM tracks WHERE id = 'keep-1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("保留曲", cursor.getString(0))
            assertEquals(3, cursor.getInt(1))
        }
        migrated.openHelper.readableDatabase.query("SELECT entryId FROM queue_items WHERE position = 0").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertTrue(cursor.getString(0).isNotBlank())
        }
        migrated.openHelper.readableDatabase.query("SELECT playOrder FROM queue_meta WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertTrue(cursor.getString(0).contains("legacy-0-keep-1"))
        }
        migrated.close()
        context.deleteDatabase(name)
    }
}
