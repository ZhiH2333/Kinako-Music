package com.example.music.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KaraokeFillTest {
    @Test
    fun mixedLineUsesWordTimesNotWholeBlockPercent() {
        val line = LyricLine(
            timeMs = 0L,
            text = "沿着街道 slowly 走",
            words = listOf(
                LyricWord(0L, "沿着街道", 1_000L),
                LyricWord(1_000L, " slowly ", 2_000L),
                LyricWord(2_000L, "走", 3_000L),
            ),
        )
        assertEquals(0f, KaraokeFill.filledChars(line, 3_000L, 0L), 0.01f)
        val midFirst = KaraokeFill.filledChars(line, 3_000L, 500L)
        assertTrue(midFirst > 0f && midFirst < 4f)
        val afterFirst = KaraokeFill.filledChars(line, 3_000L, 1_000L)
        assertEquals(4f, afterFirst, 0.01f)
        val end = KaraokeFill.filledChars(line, 3_000L, 3_000L)
        assertEquals(line.text.length.toFloat(), end, 0.01f)
    }

    @Test
    fun seekAndSpeedIndependentCursorUsesMediaTime() {
        val line = LyricsParser.parseLrc("[00:01.00]<00:01.00>你<00:01.40>好<00:01.80>世界").single()
        val before = KaraokeFill.filledChars(line, 3_000L, 900L)
        val afterSeek = KaraokeFill.filledChars(line, 3_000L, 1_500L)
        assertEquals(0f, before, 0.01f)
        assertTrue(afterSeek > 1f)
    }

    @Test
    fun plainLineFallsBackToTimedSweepWithoutInventingWords() {
        val line = LyricLine(1_000L, "纯文字歌词")
        assertEquals(0f, KaraokeFill.filledChars(line, 3_000L, 1_000L), 0.01f)
        val mid = KaraokeFill.fillFraction(line, 3_000L, 2_000L)
        assertTrue(mid in 0.4f..0.6f)
    }

    @Test
    fun untimedPlainDocumentHasNoWordCursorJump() {
        val document = LyricsParser.parse("第一行\n第二行", durationSeconds = 30)
        assertTrue(document.lines.all { it.words.isEmpty() })
        assertEquals(TimePrecision.Untimed, document.precision)
    }

    @Test
    fun cacheRoundTripKeepsWordCursor() {
        val original = LyricsDocument(
            rawText = "[00:01.00]<00:01.00>A<00:01.50>B",
            lines = LyricsParser.parseLrc("[00:01.00]<00:01.00>A<00:01.50>B"),
            format = LyricsFormat.EnhancedLrc,
            precision = TimePrecision.Word,
            source = "test",
        )
        val restored = LyricsCacheCodec.decode(LyricsCacheCodec.encode(original))!!
        val line = restored.lines.single()
        assertEquals(
            KaraokeFill.filledChars(original.lines.single(), 2_000L, 1_200L),
            KaraokeFill.filledChars(line, 2_000L, 1_200L),
            0.01f,
        )
    }
}
