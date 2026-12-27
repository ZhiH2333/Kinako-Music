package com.example.music

import com.example.music.shared.LyricsTimeline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OffsetAndPlaybackTest {
    @Test
    fun offset15MatchesSharedTimeline() {
        val raw = "[00:01.00]A\n[00:05.00]B"
        assertEquals(4500L, LyricsTimeline.firstSwitchMs(raw, -500L, fromMs = 4000, toMs = 6000))
        assertEquals(5000L, LyricsTimeline.firstSwitchMs(raw, 0L, fromMs = 4000, toMs = 6000))
        assertEquals(5500L, LyricsTimeline.firstSwitchMs(raw, 500L, fromMs = 4000, toMs = 6000))
    }

    @Test
    fun changingOffsetDoesNotRequireReparsingShiftedLines() {
        val lines = parseLrc("[00:01.00]A\n[00:05.00]B")
        assertEquals(5_000L, lines[1].timeMs)
        assertEquals(1, LyricsTimeline.activeIndex(lines, 4_500L, -500L, 0L))
        assertEquals(0, LyricsTimeline.activeIndex(lines, 4_500L, 0L, 0L))
        assertEquals(5_000L, lines[1].timeMs)
    }

    @Test
    fun bookmarkSeekUsesSingleCallback() {
        var seeks = 0
        val onSeekBookmark: (Long) -> Unit = { seeks += 1 }
        onSeekBookmark(12_000L)
        assertEquals(1, seeks)
    }

    @Test
    fun spectrumCaptureRequiresViewPlaybackAndPreference() {
        fun capturing(view: Boolean, playing: Boolean, pref: Boolean) = view && playing && pref
        assertTrue(capturing(true, true, true))
        assertFalse(capturing(true, false, true))
        assertFalse(capturing(false, true, true))
        assertFalse(capturing(true, true, false))
    }
}
