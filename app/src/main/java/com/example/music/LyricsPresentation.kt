package com.example.music

import kotlin.math.max
import kotlin.math.min

/**
 * Lyric stage presentation copied from Audune's fullscreen lyrics timing.
 * Compact phone metrics, opacity, blur, scale, and stagger stay identical to that stage.
 */
object LyricsPresentation {
    const val ManualBrowsingDim = 0.52
    const val FocusScale = 1.05
    const val RestScale = 0.955
    const val FocusFraction = 0.34f
    const val ManualResumeMs = 3_500L
    const val SeekResumeMs = 220L
    const val InterludeGapMs = 3_000L
    const val PillHorizontalInsetDp = 16f
    const val PillVerticalInsetDp = 10f

    fun activeFontSize(windowWidthDp: Float): Float =
        (windowWidthDp * 0.062f).coerceIn(24f, 40f)

    fun translationFontSize(activeFontSize: Float): Float =
        (activeFontSize * 0.46f).coerceIn(14f, 22f)

    fun rowGap(activeFontSize: Float): Float = max(12f, activeFontSize * 0.40f)

    fun effectiveRowGap(activeFontSize: Float): Float =
        max(8f, rowGap(activeFontSize) - PillVerticalInsetDp)

    fun contentWidth(stageWidthDp: Float): Float {
        val pillHInset = PillHorizontalInsetDp
        return min(max(180f, stageWidthDp * 0.88f - pillHInset), 720f)
    }

    fun manualBrowsingOpacity(isFocused: Boolean): Double = if (isFocused) 1.0 else ManualBrowsingDim

    fun translationOpacity(
        rowOpacity: Double,
        isFocused: Boolean,
        isWaiting: Boolean,
        manualMode: Boolean,
    ): Double {
        if (manualMode) return if (isFocused) 0.82 else ManualBrowsingDim
        return rowOpacity * if (isFocused) {
            if (isWaiting) 0.56 else 0.72
        } else {
            0.68
        }
    }

    fun staggeredRowDelayMs(distance: Int): Long {
        if (distance <= 0) return 0L
        return min(distance, 7) * 28L
    }

    fun rowOpacity(
        distance: Int,
        hasActiveLine: Boolean,
        isPast: Boolean,
        isWaiting: Boolean = false,
        manualMode: Boolean = false,
    ): Double {
        val safeDistance = max(0, distance)
        val isFocused = safeDistance == 0 && hasActiveLine
        if (manualMode) return manualBrowsingOpacity(isFocused)
        if (isFocused) return if (isWaiting) 0.82 else 1.0
        if (isPast) {
            return when (safeDistance) {
                1 -> 0.48
                2 -> 0.34
                3 -> 0.22
                4 -> 0.12
                else -> 0.0
            }
        }
        return when (safeDistance) {
            0 -> 0.72
            1 -> 0.64
            2 -> 0.54
            3 -> 0.44
            4 -> 0.34
            5 -> 0.26
            6 -> 0.18
            7 -> 0.12
            else -> 0.0
        }
    }

    fun rowBlurRadius(
        distance: Int,
        hasActiveLine: Boolean,
        isPast: Boolean,
        manualMode: Boolean = false,
        blurEnabled: Boolean = true,
    ): Double {
        if (manualMode || !blurEnabled) return 0.0
        val safeDistance = max(0, distance)
        if (hasActiveLine && safeDistance == 0) return 0.0
        if ((isPast && safeDistance >= 5) || (!isPast && safeDistance >= 8)) return 0.0
        val effectiveDistance = if (hasActiveLine) max(1, safeDistance) else min(6, safeDistance + 1)
        val radius = 0.45 + effectiveDistance * 0.48 + if (isPast) 0.25 else 0.0
        return min(radius, 3.2)
    }

    fun rowScale(isFocused: Boolean, manualMode: Boolean = false): Double {
        if (manualMode) return 1.0
        return if (isFocused) FocusScale else RestScale
    }

    /** Audune's LRC parser ends a line at the next line's start. */
    fun lineEndMs(lines: List<LyricLine>, index: Int): Long? {
        if (index !in lines.indices) return null
        return lines.getOrNull(index + 1)?.timeMs
    }

    fun isIntroWait(lines: List<LyricLine>, positionMs: Long): Boolean {
        val firstStart = lines.firstOrNull()?.timeMs ?: return false
        if (firstStart < InterludeGapMs) return false
        return positionMs >= 250L && positionMs <= firstStart - 350L
    }

    fun isInterlude(lines: List<LyricLine>, activeIndex: Int, positionMs: Long): Boolean {
        val end = lineEndMs(lines, activeIndex) ?: return false
        val nextStart = lines.getOrNull(activeIndex + 1)?.timeMs ?: return false
        val gap = nextStart - end
        if (gap < InterludeGapMs) return false
        return positionMs >= end + 800L && positionMs <= nextStart - 350L
    }

    fun introProgress(lines: List<LyricLine>, positionMs: Long): Float? {
        if (!isIntroWait(lines, positionMs)) return null
        val firstStart = lines.first().timeMs
        val windowStart = 250L
        val windowEnd = max(windowStart + 10L, firstStart - 350L)
        return ((positionMs - windowStart).toFloat() / (windowEnd - windowStart).toFloat()).coerceIn(0f, 1f)
    }

    fun interludeProgress(lines: List<LyricLine>, activeIndex: Int, positionMs: Long): Float? {
        if (activeIndex < 0) return introProgress(lines, positionMs)
        if (!isInterlude(lines, activeIndex, positionMs)) return null
        val end = lineEndMs(lines, activeIndex) ?: return null
        val nextStart = lines[activeIndex + 1].timeMs
        val windowStart = end + 800L
        val windowEnd = max(windowStart + 10L, nextStart - 350L)
        return ((positionMs - windowStart).toFloat() / (windowEnd - windowStart).toFloat()).coerceIn(0f, 1f)
    }
}
