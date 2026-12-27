package com.example.music.shared

/**
 * Shared lyric clock. Positive offset delays display.
 * Query uses original timestamps: positionMs - globalOffset - trackOffset.
 * File offset is applied once at parse time and is not stored in line times twice.
 */
object LyricsTimeline {
    fun effectivePositionMs(
        positionMs: Long,
        globalOffsetMs: Long,
        trackOffsetMs: Long,
    ): Long = positionMs - globalOffsetMs - trackOffsetMs

    fun activeIndex(
        lines: List<LyricLine>,
        positionMs: Long,
        globalOffsetMs: Long = 0L,
        trackOffsetMs: Long = 0L,
    ): Int = activeLyricIndex(lines, effectivePositionMs(positionMs, globalOffsetMs, trackOffsetMs))

    fun activeLyricIndex(lines: List<LyricLine>, currentMs: Long): Int {
        if (lines.isEmpty()) return -1
        if (currentMs < lines.first().timeMs) return -1
        var active = 0
        for (i in lines.indices) {
            if (lines[i].timeMs <= currentMs) {
                active = i
            } else {
                break
            }
        }
        return active
    }

    fun nextSwitchMediaTimeMs(
        lines: List<LyricLine>,
        positionMs: Long,
        globalOffsetMs: Long,
        trackOffsetMs: Long,
    ): Long? {
        val effective = effectivePositionMs(positionMs, globalOffsetMs, trackOffsetMs)
        val next = lines.firstOrNull { it.timeMs > effective } ?: return null
        return next.timeMs + globalOffsetMs + trackOffsetMs
    }

    fun delayUntilNextSwitchMs(
        lines: List<LyricLine>,
        positionMs: Long,
        globalOffsetMs: Long,
        trackOffsetMs: Long,
        speed: Float = 1f,
    ): Long? {
        val nextMedia = nextSwitchMediaTimeMs(lines, positionMs, globalOffsetMs, trackOffsetMs) ?: return null
        val remain = (nextMedia - positionMs).coerceAtLeast(0L)
        val safeSpeed = speed.coerceAtLeast(0.25f)
        return (remain / safeSpeed).toLong().coerceAtLeast(1L)
    }

    fun firstSwitchMs(
        raw: String,
        offsetMs: Long,
        targetIndex: Int = 1,
        fromMs: Long = 0L,
        toMs: Long = 10_000L,
    ): Long {
        val lines = LyricsParser.parseLrc(raw, 0L)
        for (t in fromMs..toMs) {
            if (activeIndex(lines, t, offsetMs, 0L) == targetIndex) return t
        }
        return -1L
    }
}
