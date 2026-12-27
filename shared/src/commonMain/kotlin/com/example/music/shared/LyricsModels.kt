package com.example.music.shared

data class LyricWord(
    val timeMs: Long,
    val text: String,
    val endMs: Long = 0L,
)

data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String? = null,
    val words: List<LyricWord> = emptyList(),
    val reading: String? = null,
) {
    fun shifted(offsetMs: Long): LyricLine {
        if (offsetMs == 0L) return this
        return copy(
            timeMs = (timeMs + offsetMs).coerceAtLeast(0L),
            words = words.map {
                it.copy(
                    timeMs = (it.timeMs + offsetMs).coerceAtLeast(0L),
                    endMs = if (it.endMs == 0L) 0L else (it.endMs + offsetMs).coerceAtLeast(0L),
                )
            },
        )
    }
}

enum class LyricsFormat {
    Lrc,
    EnhancedLrc,
    Plain,
    Ttml,
    Embedded,
}

enum class TimePrecision {
    Line,
    Word,
    Untimed,
}

data class LyricsDocument(
    val rawText: String,
    val lines: List<LyricLine>,
    val format: LyricsFormat,
    val precision: TimePrecision,
    val source: String,
    val fileOffsetMs: Long = 0L,
    val fingerprint: String = "",
    val formatVersion: Int = LyricsCacheCodec.FORMAT_VERSION,
    val language: String = "",
)
