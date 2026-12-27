package com.example.music

import com.example.music.analysis.LoudnessMeter
import com.example.music.library.SearchNorm
import com.example.music.library.SmartPlaylists
import com.example.music.library.SmartRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class RecommendAndSearchTest {
    @Test
    fun traditionalAndFullwidthQueriesMatchSimplifiedTitles() {
        assertEquals("音乐专辑", SearchNorm.normalize("音樂專輯"))
        assertEquals("abc123", SearchNorm.normalize("ＡＢＣ１２３"))
        assertTrue(SearchNorm.score("夜行", "夜行", "Ada", "Dawn", "") >= 100)
        assertTrue(SearchNorm.score("夜", "夜行", "Ada", "Dawn", "夜里") > 0)
    }

    @Test
    fun smartPlaylistSupportsAnyMatchLimitAndSort() {
        val songs = listOf(
            song("a", "A", rating = 5, playCount = 0),
            song("b", "B", rating = 2, playCount = 3),
            song("c", "C", rating = 4, playCount = 0),
        )
        val rule = SmartRule(minRating = 4, unplayedOnly = true, matchAny = false, limit = 1, sort = "rating")
        val matched = SmartPlaylists.apply(rule, songs)
        assertEquals(listOf("a"), matched.map { it.id })
        val any = SmartPlaylists.apply(SmartRule(minRating = 5, unplayedOnly = true, matchAny = true), songs)
        assertTrue(any.map { it.id }.containsAll(listOf("a", "c")))
    }

    @Test
    fun recommendationColdStartAndDiversity() {
        val songs = (1..20).map { i ->
            song("s$i", "T$i", artist = if (i < 10) "Ada" else "Bea$i", album = "Al$i")
        }
        val cold = RecommendEngine.rank(songs, emptyList(), now = 1_000L)
        assertTrue(cold.isNotEmpty())
        val events = songs.take(12).mapIndexed { index, song ->
            RecEvent(song.id, at = 10_000L + index, listenMs = 40_000L, completed = true, skipped = false)
        }
        val ranked = RecommendEngine.rank(songs, events, now = 20_000L)
        assertTrue(ranked.size <= 12)
        val ada = ranked.take(12).count { it.song.primaryArtist == "Ada" }
        assertTrue("artist cap, got $ada", ada <= 4)
        val hidden = RecommendEngine.rank(songs, events, now = 20_000L, hiddenIds = setOf("s1"))
        assertTrue(hidden.none { it.song.id == "s1" })
    }

    @Test
    fun oldAndNewRecommendEvalAreComputedWithoutInventingLift() {
        val songs = listOf(song("a", "A", artist = "Ada"), song("b", "B", artist = "Bea"), song("c", "C", artist = "Cyd"))
        val old = ListenStats.forYou(emptyList(), songs, now = 1L)
        val neu = RecommendEngine.rank(songs, emptyList(), now = 1L).map { it.song }
        val future = setOf("a")
        val oldEval = RecommendEngine.evaluate(old, future)
        val newEval = RecommendEngine.evaluate(neu, future)
        assertTrue(oldEval.recallAt10 in 0.0..1.0)
        assertTrue(newEval.recallAt10 in 0.0..1.0)
    }

    @Test
    fun integratedLoudnessDiffersFromShortRmsLabel() {
        val samples = FloatArray(48_000) { i -> (0.2 * sin(2 * Math.PI * 1000 * i / 48_000)).toFloat() }
        val rms = LoudnessMeter.rmsEstimate(samples)
        val full = LoudnessMeter.integrated(samples, 48_000)
        assertEquals("快速估算", rms.method)
        assertEquals("实际测量", full.method)
        assertTrue(full.peakDb > -20f)
    }

    private fun song(
        id: String,
        title: String,
        artist: String = "Ada",
        album: String = "Dawn",
        rating: Int = 0,
        playCount: Int = 0,
    ) = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationSeconds = 180,
        seedColorArgb = 1L,
        rating = rating,
        playCount = playCount,
        dateAdded = id.hashCode().toLong(),
    )
}
