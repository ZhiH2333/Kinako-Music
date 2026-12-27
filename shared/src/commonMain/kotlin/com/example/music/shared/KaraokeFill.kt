package com.example.music.shared

/**
 * Maps lyric time to a character cursor on the original line text.
 * Glyph clipping uses this cursor with the laid-out line ranges; it is not a
 * whole-block width percentage.
 */
object KaraokeFill {
    fun lyricFillEndMs(line: LyricLine, nextLineTimeMs: Long): Long {
        if (line.words.isNotEmpty()) return nextLineTimeMs.coerceAtLeast(line.timeMs + 1L)
        val estimate = line.timeMs + (line.text.length.coerceAtLeast(1) * 220L).coerceIn(1_200L, 8_000L)
        return minOf(nextLineTimeMs, estimate).coerceAtLeast(line.timeMs + 400L)
    }

    fun filledChars(line: LyricLine, nextLineTimeMs: Long, currentMs: Long): Float {
        val startMs = line.timeMs
        val textLength = line.text.length.toFloat()
        if (textLength <= 0f) return 0f
        if (currentMs <= startMs) return 0f
        if (nextLineTimeMs <= startMs || currentMs >= nextLineTimeMs) return textLength

        val words = line.words.filter { it.text.isNotEmpty() }
        if (words.isEmpty()) {
            val progress = (currentMs - startMs).toFloat() / (nextLineTimeMs - startMs).toFloat()
            return (textLength * progress.coerceIn(0f, 1f))
        }

        var cursor = 0f
        var searchFrom = 0
        for (index in words.indices) {
            val word = words[index]
            val found = line.text.indexOf(word.text, searchFrom).takeIf { it >= 0 } ?: searchFrom
            val wordStartChars = found.toFloat()
            val wordEndChars = (found + word.text.length).toFloat().coerceAtMost(textLength)
            val wordStart = word.timeMs
            val wordEnd = word.endMs.takeIf { it > wordStart }
                ?: words.getOrNull(index + 1)?.timeMs
                ?: nextLineTimeMs
            searchFrom = wordEndChars.toInt()
            when {
                currentMs >= wordEnd -> cursor = wordEndChars
                currentMs > wordStart -> {
                    val span = (wordEnd - wordStart).coerceAtLeast(1L)
                    val progress = ((currentMs - wordStart).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                    cursor = wordStartChars + (wordEndChars - wordStartChars) * progress
                    return cursor.coerceIn(0f, textLength)
                }
                else -> return cursor.coerceIn(0f, textLength)
            }
        }
        return cursor.coerceIn(0f, textLength)
    }

    fun fillFraction(line: LyricLine, nextLineTimeMs: Long, currentMs: Long): Float {
        val length = line.text.length.coerceAtLeast(1).toFloat()
        return (filledChars(line, nextLineTimeMs, currentMs) / length).coerceIn(0f, 1f)
    }
}
