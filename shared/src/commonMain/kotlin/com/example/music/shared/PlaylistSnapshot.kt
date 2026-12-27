package com.example.music.shared

data class SnapshotEntry(
    val title: String,
    val artist: String = "",
    val album: String = "",
    val durationSeconds: Int = 0,
    val location: String = "",
)

data class SnapshotMatch(
    val entry: SnapshotEntry,
    val localId: String?,
    val status: String,
    val score: Double,
)

object PlaylistSnapshotParser {
    fun parse(fileName: String, text: String): List<SnapshotEntry> {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".json") -> parseJson(text)
            lower.endsWith(".csv") -> parseCsv(text)
            else -> parseM3u(text)
        }
    }

    fun parseM3u(text: String): List<SnapshotEntry> {
        val entries = mutableListOf<SnapshotEntry>()
        var pendingTitle = ""
        var pendingDuration = 0
        LyricsParser.stripBom(text).lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#EXTM3U")) return@forEach
            if (line.startsWith("#EXTINF:")) {
                val payload = line.removePrefix("#EXTINF:")
                pendingDuration = payload.substringBefore(',').toIntOrNull() ?: 0
                pendingTitle = payload.substringAfter(',', "")
                return@forEach
            }
            if (line.startsWith("#")) return@forEach
            val title = pendingTitle.substringAfter(" - ", pendingTitle).ifBlank { line.substringAfterLast('/') }
            val artist = pendingTitle.substringBefore(" - ", "")
            entries += SnapshotEntry(title = title, artist = artist, durationSeconds = pendingDuration, location = line)
            pendingTitle = ""
            pendingDuration = 0
        }
        return entries
    }

    fun parseCsv(text: String): List<SnapshotEntry> {
        val lines = LyricsParser.stripBom(text).lineSequence().filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return emptyList()
        val header = splitCsv(lines.first()).map { it.lowercase() }
        val titleIdx = header.indexOfFirst { it.contains("title") || it.contains("歌") }.takeIf { it >= 0 } ?: 0
        val artistIdx = header.indexOfFirst { it.contains("artist") || it.contains("艺") || it.contains("藝") }
        val albumIdx = header.indexOfFirst { it.contains("album") || it.contains("专") || it.contains("專") }
        val durationIdx = header.indexOfFirst { it.contains("duration") || it.contains("时长") || it.contains("時長") }
        return lines.drop(1).map { line ->
            val cols = splitCsv(line)
            SnapshotEntry(
                title = cols.getOrElse(titleIdx) { "" },
                artist = artistIdx.takeIf { it >= 0 }?.let { cols.getOrElse(it) { "" } }.orEmpty(),
                album = albumIdx.takeIf { it >= 0 }?.let { cols.getOrElse(it) { "" } }.orEmpty(),
                durationSeconds = durationIdx.takeIf { it >= 0 }?.let { cols.getOrElse(it) { "0" }.toIntOrNull() } ?: 0,
            )
        }.filter { it.title.isNotBlank() }
    }

    fun parseJson(text: String): List<SnapshotEntry> {
        val body = LyricsParser.stripBom(text)
        val objects = Regex("""\{[^{}]+\}""").findAll(body)
        return objects.mapNotNull { match ->
            val obj = match.value
            val title = jsonString(obj, "title") ?: jsonString(obj, "name") ?: return@mapNotNull null
            SnapshotEntry(
                title = title,
                artist = jsonString(obj, "artist").orEmpty(),
                album = jsonString(obj, "album").orEmpty(),
                durationSeconds = jsonString(obj, "duration")?.toIntOrNull()
                    ?: jsonNumber(obj, "duration")
                    ?: 0,
                location = jsonString(obj, "location") ?: jsonString(obj, "path").orEmpty(),
            )
        }.toList()
    }

    fun pair(
        entries: List<SnapshotEntry>,
        library: List<MatchCandidate>,
    ): List<SnapshotMatch> = entries.map { entry ->
        val query = MatchQuery(entry.title, entry.artist, entry.album, entry.durationSeconds)
        val best = TrackMatch.best(query, library, minScore = 0.72)
        when {
            best == null -> SnapshotMatch(entry, null, "未配对", 0.0)
            best.score >= 0.9 -> SnapshotMatch(entry, best.candidate.id, "已配对", best.score)
            else -> SnapshotMatch(entry, best.candidate.id, "待确认", best.score)
        }
    }

    private fun splitCsv(line: String): List<String> {
        val out = mutableListOf<String>()
        val current = StringBuilder()
        var quoted = false
        line.forEach { ch ->
            when {
                ch == '"' -> quoted = !quoted
                ch == ',' && !quoted -> {
                    out += current.toString().trim()
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        out += current.toString().trim()
        return out
    }

    private fun jsonString(obj: String, key: String): String? {
        val token = "\"$key\""
        val start = obj.indexOf(token)
        if (start < 0) return null
        val colon = obj.indexOf(':', start + token.length)
        if (colon < 0) return null
        val rest = obj.substring(colon + 1).trim()
        if (!rest.startsWith("\"")) return null
        val end = rest.indexOf('"', 1)
        if (end < 0) return null
        return rest.substring(1, end)
    }

    private fun jsonNumber(obj: String, key: String): Int? {
        val token = "\"$key\""
        val start = obj.indexOf(token)
        if (start < 0) return null
        val colon = obj.indexOf(':', start + token.length)
        if (colon < 0) return null
        return obj.substring(colon + 1).takeWhile { it.isDigit() || it == ' ' }.trim().toIntOrNull()
    }
}
