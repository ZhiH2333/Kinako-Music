package com.example.music

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.max
import kotlin.math.min

data class GlyphClipRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/**
 * Builds per-visual-line clip rectangles from a real [TextLayoutResult].
 * Wrapping, mixed scripts, emoji and RTL stay on their own line; a fill never
 * sweeps the next line just because the whole block width grew.
 */
object LyricGlyphClip {
    fun clips(layout: TextLayoutResult, filledChars: Float): List<GlyphClipRect> {
        val textLength = layout.layoutInput.text.length
        if (textLength == 0 || filledChars <= 0f) return emptyList()
        val target = filledChars.coerceIn(0f, textLength.toFloat())
        val full = target.toInt().coerceIn(0, textLength)
        val partial = (target - full).coerceIn(0f, 1f)
        val rtl = layout.layoutInput.layoutDirection == LayoutDirection.Rtl
        val clips = ArrayList<GlyphClipRect>(layout.lineCount)
        for (line in 0 until layout.lineCount) {
            val start = layout.getLineStart(line)
            val end = layout.getLineEnd(line, visibleEnd = true)
            if (full <= start && !(partial > 0f && full in start until end)) continue
            val lineLeft = layout.getLineLeft(line)
            val lineRight = layout.getLineRight(line)
            val top = layout.getLineTop(line)
            val bottom = layout.getLineBottom(line)
            val fillEndOffset = when {
                full >= end -> end
                full <= start -> start
                else -> full
            }
            var edge = horizontal(layout, fillEndOffset, end)
            if (partial > 0f && full in start until end && full < textLength) {
                val next = (full + 1).coerceAtMost(end)
                val nextEdge = horizontal(layout, next, end)
                edge += (nextEdge - edge) * partial
            }
            val rect = if (rtl) {
                GlyphClipRect(
                    left = min(edge, lineRight),
                    top = top,
                    right = lineRight,
                    bottom = bottom,
                )
            } else {
                GlyphClipRect(
                    left = lineLeft,
                    top = top,
                    right = max(edge, lineLeft),
                    bottom = bottom,
                )
            }
            if (rect.right > rect.left && rect.bottom > rect.top) clips += rect
            if (full < end) break
        }
        return clips
    }

    fun asComposeRects(layout: TextLayoutResult, filledChars: Float): List<Rect> =
        clips(layout, filledChars).map { Rect(it.left, it.top, it.right, it.bottom) }

    private fun horizontal(layout: TextLayoutResult, offset: Int, lineEnd: Int): Float {
        val safe = offset.coerceIn(0, layout.layoutInput.text.length)
        return if (safe >= lineEnd && lineEnd > 0) {
            layout.getHorizontalPosition(lineEnd, usePrimaryDirection = true)
        } else {
            layout.getHorizontalPosition(safe, usePrimaryDirection = true)
        }
    }
}
