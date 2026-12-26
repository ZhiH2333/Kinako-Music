package com.example.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsPresentationTest {
    @Test
    fun compactMetricsMatchAudunePhoneStage() {
        assertEquals(24f, LyricsPresentation.activeFontSize(320f), 0.01f)
        assertEquals(24.8f, LyricsPresentation.activeFontSize(400f), 0.01f)
        assertEquals(40f, LyricsPresentation.activeFontSize(800f), 0.01f)
        assertEquals(14f, LyricsPresentation.translationFontSize(24f), 0.01f)
        assertEquals(12f, LyricsPresentation.rowGap(24f), 0.01f)
        assertEquals(0.34f, LyricsPresentation.FocusFraction, 0.0001f)
    }

    @Test
    fun focusedLineIsBrightAndUpcomingLinesStayReadable() {
        assertEquals(1.0, LyricsPresentation.rowOpacity(0, hasActiveLine = true, isPast = false), 0.0001)
        assertEquals(0.82, LyricsPresentation.rowOpacity(0, hasActiveLine = true, isPast = false, isWaiting = true), 0.0001)
        assertEquals(0.0, LyricsPresentation.rowBlurRadius(0, hasActiveLine = true, isPast = false), 0.0001)

        val upcoming1 = LyricsPresentation.rowOpacity(1, hasActiveLine = true, isPast = false)
        val upcoming3 = LyricsPresentation.rowOpacity(3, hasActiveLine = true, isPast = false)
        assertTrue(upcoming1 > upcoming3)
        assertTrue(upcoming3 > 0.40)
        assertTrue(upcoming1 >= 0.60)
    }

    @Test
    fun pastLinesFadeAndBlurMoreThanUpcomingLines() {
        val past2 = LyricsPresentation.rowOpacity(2, hasActiveLine = true, isPast = true)
        val upcoming2 = LyricsPresentation.rowOpacity(2, hasActiveLine = true, isPast = false)
        assertTrue(past2 < upcoming2)
        assertTrue(
            LyricsPresentation.rowBlurRadius(2, hasActiveLine = true, isPast = true) >
                LyricsPresentation.rowBlurRadius(2, hasActiveLine = true, isPast = false),
        )
        assertEquals(0.0, LyricsPresentation.rowBlurRadius(5, hasActiveLine = true, isPast = true), 0.0001)
        assertEquals(0.0, LyricsPresentation.rowBlurRadius(2, hasActiveLine = true, isPast = false, manualMode = true), 0.0001)
        assertEquals(0.93, LyricsPresentation.rowBlurRadius(1, hasActiveLine = true, isPast = false), 0.0001)
    }

    @Test
    fun manualBrowsingKeepsCurrentLineBrightAndOthersHalfVisible() {
        assertEquals(1.0, LyricsPresentation.rowOpacity(0, true, false, manualMode = true), 0.0001)
        assertEquals(0.52, LyricsPresentation.rowOpacity(2, true, false, manualMode = true), 0.0001)
        assertEquals(1.05, LyricsPresentation.rowScale(isFocused = true), 0.0001)
        assertEquals(0.955, LyricsPresentation.rowScale(isFocused = false), 0.0001)
        assertEquals(1.0, LyricsPresentation.rowScale(isFocused = true, manualMode = true), 0.0001)
        assertEquals(0.72, LyricsPresentation.translationOpacity(1.0, isFocused = true, isWaiting = false, manualMode = false), 0.0001)
        assertEquals(0.4592, LyricsPresentation.translationOpacity(0.82, isFocused = true, isWaiting = true, manualMode = false), 0.0001)
    }

    @Test
    fun introWaitUsesAuduneThreeSecondLead() {
        val lines = listOf(
            LyricLine(4_000L, "first"),
            LyricLine(8_000L, "second"),
        )
        assertTrue(LyricsPresentation.isIntroWait(lines, 1_000L))
        assertFalse(LyricsPresentation.isIntroWait(lines, 100L))
        assertFalse(LyricsPresentation.isIntroWait(lines, 3_800L))
        assertEquals(0.0f, LyricsPresentation.introProgress(lines, 250L)!!, 0.01f)
        assertNull(LyricsPresentation.interludeProgress(lines, activeIndex = 0, positionMs = 5_000L))
        assertEquals(8_000L, LyricsPresentation.lineEndMs(lines, 0))
    }
}
