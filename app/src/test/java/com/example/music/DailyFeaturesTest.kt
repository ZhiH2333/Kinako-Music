package com.example.music

import com.example.music.analysis.LoudnessScanner
import com.example.music.data.TrackEntity
import com.example.music.library.LibrarySortLogic
import com.example.music.library.PlaylistEntry
import com.example.music.library.PlaylistMatcher
import com.example.music.library.ScanMerge
import com.example.music.library.ScanOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyFeaturesTest {
    @Test
    fun librarySortOrdersByPlayCount() {
        val songs = listOf(
            song("a", playCount = 1),
            song("b", playCount = 9),
            song("c", playCount = 3),
        )
        assertEquals(listOf("b", "c", "a"), LibrarySortLogic.sort(songs, LibrarySort.PlayCount).map { it.id })
    }

    @Test
    fun playlistMatcherUsesPathThenFileNameThenTitle() {
        val library = listOf(
            song("1", path = "/music/a/one.flac", title = "One"),
            song("2", path = "/music/b/two.mp3", title = "Two"),
        )
        val matched = PlaylistMatcher.match(
            listOf(
                PlaylistEntry("/music/a/one.flac"),
                PlaylistEntry("two.mp3"),
                PlaylistEntry("missing.wav", title = "Artist - Two"),
            ),
            library,
        )
        assertEquals(listOf("1", "2"), matched.map { it.id })
    }

    @Test
    fun scanOptionsHideFoldersAndRespectMinDuration() {
        val options = ScanOptions.from(30, "Ringtones\nPodcasts")
        assertEquals(30_000L, options.minDurationMs)
        assertTrue(options.hides("/storage/Ringtones", "/storage/Ringtones/a.mp3"))
        assertFalse(options.hides("/storage/Music", "/storage/Music/a.mp3"))
    }

    @Test
    fun loudnessGainMovesQuietTracksTowardTarget() {
        val quiet = LoudnessScanner.gainDbFromRms(0.05)
        val loud = LoudnessScanner.gainDbFromRms(0.4)
        assertTrue(quiet > loud)
        assertTrue(quiet in -12f..12f)
    }

    @Test
    fun scanMergeKeepsPerTrackLyricOffsetAndCustomCover() {
        val existing = TrackEntity(
            id = "local-1",
            uri = "content://1",
            title = "A",
            artist = "B",
            album = "C",
            lyricsOffsetMs = 400L,
            artworkUri = "/covers/local-1.jpg",
        )
        val scanned = existing.copy(title = "New", lyricsOffsetMs = 0L, artworkUri = null)
        val merged = ScanMerge.merge(existing, scanned)
        assertEquals(400L, merged.lyricsOffsetMs)
        assertEquals("/covers/local-1.jpg", merged.artworkUri)
        assertEquals("New", merged.title)
    }

    private fun song(
        id: String,
        path: String = "/music/$id.mp3",
        title: String = id,
        playCount: Int = 0,
    ) = Song(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        durationSeconds = 120,
        seedColorArgb = 0xFF000000,
        path = path,
        filePath = path,
        playCount = playCount,
    )
}
