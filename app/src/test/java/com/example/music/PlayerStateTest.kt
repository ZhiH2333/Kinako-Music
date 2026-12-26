package com.example.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerStateTest {
    @Test
    fun selectingAnotherSongResetsOnlyProgress() {
        val playing = PlayerState().togglePlayback().seek(0.4f)
        assertEquals(playing, playing.select(0))
        val selected = playing.select(2)
        assertEquals(songs[2], selected.song)
        assertEquals(0f, selected.progress)
        assertTrue(selected.isPlaying)
    }

    @Test
    fun skippingWrapsAtBothEnds() {
        val initial = PlayerState()
        assertEquals(songs.first(), initial.song)
        assertEquals(songs.last(), initial.previous().song)
        assertEquals(initial, initial.previous().next())
        assertEquals(initial, initial.next().previous())
    }

    @Test
    fun pausingPreservesTheTrackAndPosition() {
        val paused = PlayerState().next().seek(0.5f)
        assertEquals(paused, paused.togglePlayback().togglePlayback())
    }

    @Test
    fun progressStaysWithinTheTrack() {
        assertEquals(0f, PlayerState().seek(-1f).progress)
        assertEquals(1f, PlayerState().seek(1.1f).progress)
        assertEquals("3:02", formatTime(182))
    }
}
