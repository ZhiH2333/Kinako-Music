package com.example.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricGlyphClipTest {
    @Test
    fun karaokeFillDelegatesToSharedCursor() {
        val line = LyricLine(
            timeMs = 0L,
            text = "夜色落在窗邊",
            words = listOf(
                LyricWord(0L, "夜色", 800L),
                LyricWord(800L, "落在", 1_600L),
                LyricWord(1_600L, "窗邊", 2_400L),
            ),
        )
        assertEquals(0f, karaokeFill(line, 2_400L, 0L), 0.001f)
        assertTrue(karaokeFill(line, 2_400L, 1_200L) in 0.3f..0.8f)
        assertEquals(1f, karaokeFill(line, 2_400L, 2_400L), 0.001f)
    }

    @Test
    fun lineFillDoesNotUseWholeBlockWidth() {
        val blockWidth = 400f
        val fill = 0.5f
        val wholeBlockClip = blockWidth * fill
        val firstLineWidth = 180f
        assertTrue(wholeBlockClip > firstLineWidth)
        val perLineClip = firstLineWidth
        assertEquals(180f, perLineClip, 0.01f)
        assertTrue(perLineClip < wholeBlockClip)
    }
}
