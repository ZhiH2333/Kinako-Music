package com.example.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStateTest {
    private val queue = listOf(
        testSong("a", "Morning Line"),
        testSong("b", "Night Drive"),
        testSong("c", "Glass Harbor"),
        testSong("d", "Paper Lantern"),
        testSong("e", "Quiet Station"),
    )

    @Test
    fun emptyQueueUsesPlaceholderAndIgnoresSkip() {
        val empty = emptyList<Song>()
        val state = PlayerState(isPlaying = true, progress = 0.4f)
        assertEquals(placeholderSong, state.currentSong(empty))
        assertEquals(state, state.next(0))
        assertEquals(state, state.previous(0))
        val ended = state.advanceOnTrackEnd(0)
        assertFalse(ended.isPlaying)
        assertEquals(0f, ended.progress)
    }

    @Test
    fun selectingAnotherSongResetsOnlyProgress() {
        val playing = PlayerState().togglePlayback().seek(0.4f)
        assertEquals(playing, playing.select(0, queue.size))
        val selected = playing.select(2, queue.size)
        assertEquals(queue[2], selected.currentSong(queue))
        assertEquals(0f, selected.progress)
        assertTrue(selected.isPlaying)
    }

    @Test
    fun skippingWrapsAtBothEnds() {
        val initial = PlayerState()
        assertEquals(queue.first(), initial.currentSong(queue))
        assertEquals(queue.last(), initial.previous(queue.size).currentSong(queue))
        assertEquals(initial, initial.previous(queue.size).next(queue.size))
        assertEquals(initial, initial.next(queue.size).previous(queue.size))
    }

    @Test
    fun pausingPreservesTheTrackAndPosition() {
        val paused = PlayerState().next(queue.size).seek(0.5f)
        assertEquals(paused, paused.togglePlayback().togglePlayback())
    }

    @Test
    fun progressStaysWithinTheTrack() {
        assertEquals(0f, PlayerState().seek(-1f).progress)
        assertEquals(1f, PlayerState().seek(1.1f).progress)
        assertEquals("3:02", formatTime(182))
    }

    @Test
    fun repeatModesAndFavoritesUpdatePredictably() {
        val sequential = PlayerState(index = 1, isPlaying = true, progress = 0.9f).cycleRepeatMode()
        assertEquals(RepeatMode.One, sequential.repeatMode)
        val one = sequential
        val looped = one.advanceOnTrackEnd(queue.size)
        assertEquals(1, looped.index)
        assertEquals(0f, looped.progress)

        val shuffled = one.cycleRepeatMode()
        assertEquals(RepeatMode.Shuffle, shuffled.repeatMode)
        assertEquals(4, shuffled.next(queue.size, randomIndex = { 4 }).index)

        val favored = shuffled.toggleFavorite(queue[1].id)
        assertTrue(favored.isFavorite(queue[1].id))
        assertFalse(favored.toggleFavorite(queue[1].id).isFavorite(queue[1].id))
    }

    @Test
    fun lrcParserHandlesTimestampsSweepAndInterludes() {
        val sample = """
            [ar:Local]
            [00:12.50] I'm walking alone
            [00:18.0] The streets are empty
            [00:32.00][01:05.125] We are the heroes tonight
        """.trimIndent()

        val parsed = parseLrc(sample)
        assertEquals(4, parsed.size)
        assertEquals(12_500L, parsed[0].timeMs)
        assertEquals("I'm walking alone", parsed[0].text)
        assertEquals(18_000L, parsed[1].timeMs)
        assertEquals(32_000L, parsed[2].timeMs)
        assertEquals(65_125L, parsed[3].timeMs)

        assertEquals(-1, activeLyricIndex(parsed, 5_000L))
        assertEquals(1, activeLyricIndex(parsed, 20_000L))
        assertEquals(3, activeLyricIndex(parsed, 70_000L))
        assertEquals(-1, activeLyricIndex(emptyList(), 0L))

        val sweep = lyricLineProgress(parsed, activeIndex = 0, currentMs = 15_250L, durationMs = 200_000L)
        assertEquals(0.5f, sweep, 0.01f)

        val introDots = interludeProgress(parsed, activeIndex = -1, currentMs = 6_250L)
        assertNotNull(introDots)
        assertEquals(0.5f, introDots!!, 0.01f)

        val bridgeDots = interludeProgress(parsed, activeIndex = 1, currentMs = 26_000L)
        assertNotNull(bridgeDots)
        assertNull(interludeProgress(parsed, activeIndex = 0, currentMs = 14_000L))
    }

    private fun testSong(id: String, title: String) = Song(
        id = id,
        title = title,
        artist = "Local Artist",
        album = "Local Album",
        durationSeconds = 180,
        seedColorArgb = 0xFF3E68B8,
        mediaUri = "content://media/external/audio/media/$id",
    )
}
