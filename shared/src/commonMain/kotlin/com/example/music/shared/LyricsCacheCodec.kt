package com.example.music.shared

object LyricsCacheCodec {
    const val FORMAT_VERSION = 2

    fun encode(document: LyricsDocument): String = buildString {
        append('{')
        append("\"formatVersion\":").append(document.formatVersion)
        append(',')
        appendJson("source", document.source)
        append(',')
        appendJson("format", document.format.name)
        append(',')
        appendJson("precision", document.precision.name)
        append(',')
        appendJson("fingerprint", document.fingerprint)
        append(',')
        appendJson("language", document.language)
        append(',')
        append("\"fileOffsetMs\":").append(document.fileOffsetMs).append(',')
        appendJson("rawText", document.rawText)
        append(',')
        append("\"lines\":[")
        document.lines.forEachIndexed { index, line ->
            if (index > 0) append(',')
            append('{')
            append("\"t\":").append(line.timeMs).append(',')
            appendJson("x", line.text)
            if (!line.translation.isNullOrBlank()) {
                append(',')
                appendJson("tr", line.translation)
            }
            if (!line.reading.isNullOrBlank()) {
                append(',')
                appendJson("rd", line.reading)
            }
            if (line.words.isNotEmpty()) {
                append(',')
                append("\"w\":[")
                line.words.forEachIndexed { wordIndex, word ->
                    if (wordIndex > 0) append(',')
                    append('{')
                    append("\"t\":").append(word.timeMs).append(',')
                    appendJson("x", word.text)
                    if (word.endMs > 0L) {
                        append(',')
                        append("\"e\":").append(word.endMs)
                    }
                    append('}')
                }
                append(']')
            }
            append('}')
        }
        append("]}")
    }

    fun decode(raw: String): LyricsDocument? {
        val text = raw.trim()
        if (!text.startsWith("{")) return null
        return runCatching {
            val version = readInt(text, "formatVersion") ?: 1
            val source = readString(text, "source") ?: "cache"
            val format = readString(text, "format")?.let { runCatching { LyricsFormat.valueOf(it) }.getOrNull() }
                ?: LyricsFormat.Lrc
            val precision = readString(text, "precision")?.let { runCatching { TimePrecision.valueOf(it) }.getOrNull() }
                ?: TimePrecision.Line
            val fingerprint = readString(text, "fingerprint").orEmpty()
            val language = readString(text, "language").orEmpty()
            val fileOffset = readLong(text, "fileOffsetMs") ?: 0L
            val rawText = readString(text, "rawText").orEmpty()
            val lines = readLines(text)
            if (lines.isEmpty()) return@runCatching null
            val hasWords = lines.any { it.words.isNotEmpty() }
            LyricsDocument(
                rawText = rawText.ifBlank { lines.joinToString("\n") { it.text } },
                lines = lines,
                format = format,
                precision = if (version < 2 && !hasWords) TimePrecision.Line else if (hasWords) TimePrecision.Word else precision,
                source = source,
                fileOffsetMs = fileOffset,
                fingerprint = fingerprint,
                formatVersion = version,
                language = language,
            )
        }.getOrNull()
    }

    fun fingerprint(raw: String, modifiedMs: Long = 0L): String {
        var hash = 1125899906842597L
        raw.forEach { hash = hash * 31 + it.code }
        return hash.toString(16) + "-" + raw.length + "-" + modifiedMs
    }

    private fun StringBuilder.appendJson(key: String, value: String) {
        append('"').append(key).append("\":\"").append(escape(value)).append('"')
    }

    private fun escape(value: String): String = buildString(value.length) {
        value.forEach { ch ->
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    private fun unescape(value: String): String = buildString(value.length) {
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    'n' -> append('\n')
                    'r' -> append('\r')
                    't' -> append('\t')
                    else -> append(value[i + 1])
                }
                i += 2
            } else {
                append(ch)
                i += 1
            }
        }
    }

    private fun readString(json: String, key: String): String? {
        val token = "\"$key\":\""
        val start = json.indexOf(token)
        if (start < 0) return null
        val from = start + token.length
        val out = StringBuilder()
        var i = from
        while (i < json.length) {
            val ch = json[i]
            if (ch == '\\' && i + 1 < json.length) {
                out.append('\\').append(json[i + 1])
                i += 2
                continue
            }
            if (ch == '"') return unescape(out.toString())
            out.append(ch)
            i += 1
        }
        return null
    }

    private fun readInt(json: String, key: String): Int? = readLong(json, key)?.toInt()

    private fun readLong(json: String, key: String): Long? {
        val token = "\"$key\":"
        val start = json.indexOf(token)
        if (start < 0) return null
        val from = start + token.length
        val end = json.indexOfAny(charArrayOf(',', '}', ']'), from).let { if (it < 0) json.length else it }
        return json.substring(from, end).trim().toLongOrNull()
    }

    private fun readLines(json: String): List<LyricLine> {
        val marker = "\"lines\":["
        val start = json.indexOf(marker)
        if (start < 0) return emptyList()
        val bodyStart = start + marker.length
        val bodyEnd = json.lastIndexOf(']')
        if (bodyEnd <= bodyStart) return emptyList()
        val body = json.substring(bodyStart, bodyEnd)
        val objects = splitObjects(body)
        return objects.mapNotNull { obj ->
            val time = readLong(obj, "t") ?: return@mapNotNull null
            val text = readString(obj, "x") ?: return@mapNotNull null
            LyricLine(
                timeMs = time,
                text = text,
                translation = readString(obj, "tr"),
                reading = readString(obj, "rd"),
                words = readWords(obj),
            )
        }
    }

    private fun readWords(obj: String): List<LyricWord> {
        val marker = "\"w\":["
        val start = obj.indexOf(marker)
        if (start < 0) return emptyList()
        val from = start + marker.length
        val end = obj.indexOf(']', from)
        if (end < 0) return emptyList()
        return splitObjects(obj.substring(from, end)).mapNotNull { word ->
            val time = readLong(word, "t") ?: return@mapNotNull null
            val text = readString(word, "x") ?: return@mapNotNull null
            LyricWord(time, text, readLong(word, "e") ?: 0L)
        }
    }

    private fun splitObjects(body: String): List<String> {
        val out = mutableListOf<String>()
        var depth = 0
        var start = -1
        var inString = false
        var escape = false
        body.forEachIndexed { index, ch ->
            if (inString) {
                if (escape) {
                    escape = false
                } else if (ch == '\\') {
                    escape = true
                } else if (ch == '"') {
                    inString = false
                }
                return@forEachIndexed
            }
            when (ch) {
                '"' -> inString = true
                '{' -> {
                    if (depth == 0) start = index
                    depth += 1
                }
                '}' -> {
                    depth -= 1
                    if (depth == 0 && start >= 0) {
                        out += body.substring(start, index + 1)
                        start = -1
                    }
                }
            }
        }
        return out
    }
}
