package com.example.music.shared

private val LrcTagRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")
private val LrcWordTagRegex = Regex("""<(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?>""")
private val OffsetTagRegex = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)
private val TtmlPRegex = Regex(
    """<p\b([^>]*)>(.*?)</p>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val TtmlSpanRegex = Regex(
    """<span\b([^>]*)>(.*?)</span>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val AttrRegex = Regex("""(\w+)\s*=\s*["']([^"']+)["']""")

object LyricsParser {
    fun parse(raw: String, durationSeconds: Int = 180, offsetMs: Long = 0L): LyricsDocument {
        val text = stripBom(raw)
        if (text.isBlank()) {
            return LyricsDocument(text, emptyList(), LyricsFormat.Plain, TimePrecision.Untimed, "empty")
        }
        if (looksLikeTtml(text)) {
            val lines = parseTtml(text, offsetMs)
            return LyricsDocument(
                rawText = text,
                lines = lines,
                format = LyricsFormat.Ttml,
                precision = if (lines.any { it.words.isNotEmpty() }) TimePrecision.Word else TimePrecision.Line,
                source = "ttml",
            )
        }
        val fileOffset = readFileOffset(text)
        val lrc = parseLrc(text, offsetMs + fileOffset)
        if (lrc.isNotEmpty()) {
            val enhanced = lrc.any { it.words.isNotEmpty() }
            return LyricsDocument(
                rawText = text,
                lines = lrc,
                format = if (enhanced) LyricsFormat.EnhancedLrc else LyricsFormat.Lrc,
                precision = if (enhanced) TimePrecision.Word else TimePrecision.Line,
                source = "lrc",
                fileOffsetMs = fileOffset,
            )
        }
        val plain = parsePlain(text, durationSeconds)
        return LyricsDocument(text, plain, LyricsFormat.Plain, TimePrecision.Untimed, "plain")
    }

    fun parseLrc(raw: String, offsetMs: Long = 0L): List<LyricLine> {
        val text = stripBom(raw)
        if (text.isBlank()) return emptyList()
        val result = mutableListOf<LyricLine>()
        for (line in text.lineSequence()) {
            val matches = LrcTagRegex.findAll(line).toList()
            if (matches.isEmpty()) continue
            val content = line.replace(LrcTagRegex, "")
            if (content.isBlank()) continue
            for (match in matches) {
                val timeMs = lrcTimestampMs(match, offsetMs) ?: continue
                val (plain, words) = parseEnhancedLyricContent(content, timeMs, offsetMs)
                if (plain.isEmpty()) continue
                val previous = result.lastOrNull()
                if (previous != null && previous.timeMs == timeMs && previous.translation == null && previous.text != plain) {
                    result[result.lastIndex] = previous.copy(translation = plain)
                } else {
                    result += LyricLine(timeMs, plain, words = words)
                }
            }
        }
        return result.sortedBy { it.timeMs }
    }

    fun parsePlain(raw: String, durationSeconds: Int): List<LyricLine> {
        val lines = stripBom(raw).lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        if (lines.isEmpty()) return emptyList()
        val stepMs = ((durationSeconds.coerceAtLeast(30) * 1000L) / lines.size).coerceAtLeast(1500L)
        return lines.mapIndexed { idx, text -> LyricLine(idx * stepMs, text) }
    }

    fun parseTtml(raw: String, offsetMs: Long = 0L): List<LyricLine> {
        val text = stripBom(raw)
        return TtmlPRegex.findAll(text).mapNotNull { match ->
            val attrs = attributes(match.groupValues[1])
            val begin = parseClock(attrs["begin"] ?: attrs["beginTime"]) ?: return@mapNotNull null
            val body = match.groupValues[2]
            val words = TtmlSpanRegex.findAll(body).mapNotNull { span ->
                val spanAttrs = attributes(span.groupValues[1])
                val start = parseClock(spanAttrs["begin"]) ?: begin
                val end = parseClock(spanAttrs["end"]) ?: 0L
                val word = decodeXml(span.groupValues[2]).trim()
                if (word.isEmpty()) null else LyricWord(start + offsetMs, word, endMs = if (end == 0L) 0L else end + offsetMs)
            }.toList()
            val plain = decodeXml(body.replace(TtmlSpanRegex, "$2")).replace(Regex("<[^>]+>"), "").trim()
            if (plain.isEmpty()) null else LyricLine(begin + offsetMs, plain, words = words)
        }.sortedBy { it.timeMs }.toList()
    }

    fun readFileOffset(raw: String): Long =
        OffsetTagRegex.find(stripBom(raw))?.groupValues?.get(1)?.toLongOrNull() ?: 0L

    fun stripBom(raw: String): String = raw.removePrefix("\uFEFF")

    private fun looksLikeTtml(text: String): Boolean {
        val head = text.take(400).lowercase()
        return "<tt" in head || "<ttml" in head || ("<p " in head && "begin=" in head)
    }

    private fun parseEnhancedLyricContent(
        content: String,
        lineTimeMs: Long,
        offsetMs: Long,
    ): Pair<String, List<LyricWord>> {
        val matches = LrcWordTagRegex.findAll(content).toList()
        if (matches.isEmpty()) return content.trim() to emptyList()
        val words = mutableListOf<LyricWord>()
        val prefix = content.substring(0, matches.first().range.first)
        if (prefix.isNotBlank()) {
            words += LyricWord(lineTimeMs, prefix)
        }
        for (index in matches.indices) {
            val segmentStart = matches[index].range.last + 1
            val segmentEnd = matches.getOrNull(index + 1)?.range?.first ?: content.length
            val segment = content.substring(segmentStart, segmentEnd)
            if (segment.isEmpty()) continue
            val wordTimeMs = lrcTimestampMs(matches[index], offsetMs) ?: continue
            val wordEnd = matches.getOrNull(index + 1)?.let { lrcTimestampMs(it, offsetMs) } ?: 0L
            words += LyricWord(wordTimeMs, segment, endMs = wordEnd ?: 0L)
        }
        return content.replace(LrcWordTagRegex, "").trim() to words
    }

    private fun lrcTimestampMs(match: MatchResult, offsetMs: Long): Long? {
        val min = match.groupValues[1].toLongOrNull() ?: return null
        val sec = match.groupValues[2].toLongOrNull() ?: return null
        val fracStr = match.groupValues[3]
        val millis = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return ((min * 60L + sec) * 1000L + millis + offsetMs).coerceAtLeast(0L)
    }

    private fun attributes(raw: String): Map<String, String> =
        AttrRegex.findAll(raw).associate { it.groupValues[1].lowercase() to it.groupValues[2] }

    private fun parseClock(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val value = raw.trim()
        value.toLongOrNull()?.let { return it }
        val parts = value.split(':')
        return when (parts.size) {
            3 -> {
                val h = parts[0].toLongOrNull() ?: return null
                val m = parts[1].toLongOrNull() ?: return null
                val s = parts[2].toDoubleOrNull() ?: return null
                ((h * 3600 + m * 60) * 1000 + (s * 1000).toLong())
            }
            2 -> {
                val m = parts[0].toLongOrNull() ?: return null
                val s = parts[1].toDoubleOrNull() ?: return null
                (m * 60_000 + (s * 1000).toLong())
            }
            else -> {
                val seconds = value.removeSuffix("s").toDoubleOrNull() ?: return null
                (seconds * 1000).toLong()
            }
        }
    }

    private fun decodeXml(raw: String): String =
        raw.replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("<br/>", "\n")
            .replace("<br />", "\n")
}
