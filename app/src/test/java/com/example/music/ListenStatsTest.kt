package com.example.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenStatsTest {
    private val songs = listOf(
        song("a", "Morning", "Ada", "Dawn"),
        song("b", "Night", "Bea", "Dusk"),
        song("c", "Harbor", "Ada", "Dawn"),
        song("d", "Lantern", "Cyd", "Glow"),
    )

    @Test
    fun shortSkipDoesNotCountTowardMostPlayed() {
        val short = ListenStats.applyCheckpoint(
            previous = null,
            songId = "a",
            furthestMs = 4_000L,
            durationMs = 180_000L,
            now = 1_000L,
            sessionStarted = true,
        )
        assertFalse(short.counted)
        assertEquals(0, short.playCount)
        assertEquals(0L, short.listenMs)

        val counted = ListenStats.applyCheckpoint(
            previous = short,
            songId = "a",
            furthestMs = 12_000L,
            durationMs = 180_000L,
            now = 2_000L,
            sessionStarted = true,
        )
        assertTrue(counted.counted)
        assertEquals(1, counted.playCount)
        assertEquals(12_000L, counted.listenMs)
    }

    @Test
    fun mostPlayedSortsByListenTimeThenPlayCount() {
        val records = listOf(
            ListenRecord("a", listenMs = 40_000L, playCount = 1, counted = true, lastPlayedAt = 3),
            ListenRecord("b", listenMs = 90_000L, playCount = 1, counted = true, lastPlayedAt = 2),
            ListenRecord("c", listenMs = 90_000L, playCount = 4, counted = true, lastPlayedAt = 1),
            ListenRecord("d", listenMs = 0L, playCount = 0, counted = false, lastPlayedAt = 9),
        )
        assertEquals(listOf("c", "b", "a"), ListenStats.mostPlayed(records, songs).map { it.id })
    }

    @Test
    fun shelvesHideEmptySectionsAndKeepContinueFirst() {
        val records = listOf(
            ListenRecord(
                songId = "b",
                lastPlayedAt = 50,
                listenMs = 30_000L,
                playCount = 1,
                furthestMs = 30_000L,
                durationMs = 180_000L,
                counted = true,
            ),
        )
        val shelves = ListenStats.shelves(records, songs, now = 60)
        assertEquals("继续聆听", shelves.first().title)
        assertEquals(listOf("b"), shelves.first().songs.map { it.id })
        assertTrue(shelves.none { it.songs.isEmpty() && it.albums.isEmpty() })
    }

    @Test
    fun weakArtistMatchIsRejected() {
        val candidates = listOf(
            MetingCandidate("晴天 (原唱 周杰伦)", "RyaVocal", "https://example.test/bad"),
            MetingCandidate("晴天", "周杰伦", "https://example.test/good"),
        )
        val best = bestMetingCandidate(candidates, "晴天", "周杰伦")
        assertEquals("https://example.test/good", best?.lrcUrl)
        assertEquals(null, bestMetingCandidate(candidates.take(1), "晴天", "周杰伦"))
    }

    private fun song(id: String, title: String, artist: String, album: String) = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationSeconds = 180,
        seedColorArgb = 0xFF3E68B8,
    )
}
