package com.example.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EnhancedLrcTest {
    @Test
    fun enhancedWordTagsAreParsedAndStrippedFromText() {
        val parsed = parseLrc("[00:01.00]<00:01.00>Hello <00:01.50>world")
        val line = parsed.single()
        assertEquals(1_000L, line.timeMs)
        assertEquals("Hello world", line.text)
        assertEquals(2, line.words.size)
        assertEquals(1_000L, line.words[0].timeMs)
        assertEquals("Hello ", line.words[0].text)
        assertEquals(1_500L, line.words[1].timeMs)
        assertEquals("world", line.words[1].text)
    }

    @Test
    fun prefixTextBeforeFirstWordTagUsesLineTimestamp() {
        val parsed = parseLrc("[00:02.00]Hello <00:02.40>world")
        val line = parsed.single()
        assertEquals("Hello world", line.text)
        assertEquals(2_000L, line.words[0].timeMs)
        assertEquals("Hello ", line.words[0].text)
        assertEquals(2_400L, line.words[1].timeMs)
        assertEquals("world", line.words[1].text)
    }

    @Test
    fun normalLrcStillParsesWithoutWordTimings() {
        val parsed = parseLrc("[00:12.50] I'm walking alone\n[00:18.0] The streets are empty")
        assertEquals(2, parsed.size)
        assertEquals(12_500L, parsed[0].timeMs)
        assertEquals("I'm walking alone", parsed[0].text)
        assertTrue(parsed[0].words.isEmpty())
        assertEquals(18_000L, parsed[1].timeMs)
        assertEquals("The streets are empty", parsed[1].text)
        assertTrue(parsed[1].words.isEmpty())
    }

    @Test
    fun offsetShiftsLineAndWordTimestamps() {
        val parsed = parseLrc("[00:01.00]<00:01.00>Hello <00:01.50>world", offsetMs = 500)
        val line = parsed.single()
        assertEquals(1_500L, line.timeMs)
        assertEquals(1_500L, line.words[0].timeMs)
        assertEquals(2_000L, line.words[1].timeMs)
    }

    @Test
    fun sameTimestampLinesStillBecomeTranslation() {
        val parsed = parseLrc("[00:01.00]<00:01.00>Hello <00:01.50>world\n[00:01.00]你好世界")
        assertEquals(1, parsed.size)
        assertEquals("Hello world", parsed.single().text)
        assertEquals("你好世界", parsed.single().translation)
        assertEquals(2, parsed.single().words.size)
    }

    @Test
    fun karaokeFillStaysWithinUnitBounds() {
        val line = LyricLine(1_000L, "Hello world")
        assertEquals(0f, karaokeFill(line, nextLineTimeMs = 3_000L, currentMs = 0L), 0.0001f)
        assertEquals(0f, karaokeFill(line, nextLineTimeMs = 3_000L, currentMs = 1_000L), 0.0001f)
        assertEquals(0.5f, karaokeFill(line, nextLineTimeMs = 3_000L, currentMs = 2_000L), 0.0001f)
        assertEquals(1f, karaokeFill(line, nextLineTimeMs = 3_000L, currentMs = 3_000L), 0.0001f)
        assertEquals(1f, karaokeFill(line, nextLineTimeMs = 3_000L, currentMs = 9_000L), 0.0001f)
        assertEquals(0f, karaokeFill(line, nextLineTimeMs = 1_000L, currentMs = 500L), 0.0001f)
        assertEquals(0f, karaokeFill(line, nextLineTimeMs = 1_000L, currentMs = 1_000L), 0.0001f)
        assertEquals(1f, karaokeFill(line, nextLineTimeMs = 1_000L, currentMs = 1_001L), 0.0001f)
    }

    @Test
    fun karaokeFillFollowsWordTimingsWhenPresent() {
        val line = parseLrc("[00:01.00]<00:01.00>aa<00:02.00>bb").single()
        assertEquals(0f, karaokeFill(line, nextLineTimeMs = 3_000L, currentMs = 1_000L), 0.0001f)
        assertEquals(0.25f, karaokeFill(line, nextLineTimeMs = 3_000L, currentMs = 1_500L), 0.0001f)
        assertEquals(0.5f, karaokeFill(line, nextLineTimeMs = 3_000L, currentMs = 2_000L), 0.0001f)
        assertEquals(0.75f, karaokeFill(line, nextLineTimeMs = 3_000L, currentMs = 2_500L), 0.0001f)
        assertEquals(1f, karaokeFill(line, nextLineTimeMs = 3_000L, currentMs = 3_000L), 0.0001f)
        val mid = karaokeFill(line, nextLineTimeMs = 3_000L, currentMs = 1_750L)
        assertTrue(mid in 0f..1f)
    }

    @Test
    fun plainLineFillEndsBeforeLongGap() {
        val line = LyricLine(1_000L, "短句")
        assertEquals(2_200L, lyricFillEndMs(line, nextLineTimeMs = 12_000L))
        assertEquals(1f, karaokeFill(line, lyricFillEndMs(line, 12_000L), 2_200L), 0.0001f)
    }

    @Test
    fun existingConstructorsStillCompileAndDefaultWordsEmpty() {
        val twoArg = LyricLine(0L, "hello")
        val threeArg = LyricLine(0L, "hello", "你好")
        assertTrue(twoArg.words.isEmpty())
        assertEquals("你好", threeArg.translation)
        assertTrue(threeArg.words.isEmpty())
    }
}
