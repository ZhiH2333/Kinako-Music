package com.example.music.library

import com.example.music.Song

data class PlaylistEntry(
    val location: String,
    val title: String = "",
    val durationSeconds: Int = -1,
)

object PlaylistIo {
    fun parseM3u(text: String): List<PlaylistEntry> {
        val entries = mutableListOf<PlaylistEntry>()
        var pendingTitle = ""
        var pendingDuration = -1
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#EXTM3U")) continue
            if (line.startsWith("#EXTINF:")) {
                val payload = line.removePrefix("#EXTINF:")
                pendingDuration = payload.substringBefore(',').toIntOrNull() ?: -1
                pendingTitle = payload.substringAfter(',', "")
                continue
            }
            if (line.startsWith("#")) continue
            entries += PlaylistEntry(line, pendingTitle, pendingDuration)
            pendingTitle = ""
            pendingDuration = -1
        }
        return entries
    }

    fun parsePls(text: String): List<PlaylistEntry> {
        val files = mutableMapOf<Int, String>()
        val titles = mutableMapOf<Int, String>()
        val lengths = mutableMapOf<Int, Int>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            val idxFile = Regex("""File(\d+)=(.+)""", RegexOption.IGNORE_CASE).matchEntire(line)
            val idxTitle = Regex("""Title(\d+)=(.+)""", RegexOption.IGNORE_CASE).matchEntire(line)
            val idxLen = Regex("""Length(\d+)=(.+)""", RegexOption.IGNORE_CASE).matchEntire(line)
            idxFile?.let { files[it.groupValues[1].toInt()] = it.groupValues[2] }
            idxTitle?.let { titles[it.groupValues[1].toInt()] = it.groupValues[2] }
            idxLen?.let { lengths[it.groupValues[1].toInt()] = it.groupValues[2].toIntOrNull() ?: -1 }
        }
        return files.keys.sorted().map { i ->
            PlaylistEntry(files.getValue(i), titles[i].orEmpty(), lengths[i] ?: -1)
        }
    }

    fun parseXspf(text: String): List<PlaylistEntry> {
        val tracks = Regex("""<track>(.*?)</track>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        return tracks.findAll(text).map { match ->
            val body = match.groupValues[1]
            val location = Regex("""<location>(.*?)</location>""", RegexOption.IGNORE_CASE)
                .find(body)?.groupValues?.get(1)?.trim().orEmpty()
            val title = Regex("""<title>(.*?)</title>""", RegexOption.IGNORE_CASE)
                .find(body)?.groupValues?.get(1)?.trim().orEmpty()
            PlaylistEntry(location, title)
        }.filter { it.location.isNotBlank() }.toList()
    }

    fun parseBytes(fileName: String, bytes: ByteArray): List<PlaylistEntry> =
        parse(fileName, TextEncoding.decode(bytes))

    fun parse(fileName: String, text: String): List<PlaylistEntry> = when {
        fileName.endsWith(".pls", true) -> parsePls(text)
        fileName.endsWith(".xspf", true) -> parseXspf(text)
        else -> parseM3u(text)
    }

    fun toM3u(songs: List<Song>): String = buildString {
        appendLine("#EXTM3U")
        songs.forEach { song ->
            appendLine("#EXTINF:${song.durationSeconds},${song.artist} - ${song.title}")
            appendLine(song.path.ifBlank { song.mediaUri })
        }
    }

    fun toPls(songs: List<Song>): String = buildString {
        appendLine("[playlist]")
        songs.forEachIndexed { index, song ->
            val n = index + 1
            appendLine("File$n=${song.path.ifBlank { song.mediaUri }}")
            appendLine("Title$n=${song.artist} - ${song.title}")
            appendLine("Length$n=${song.durationSeconds}")
        }
        appendLine("NumberOfEntries=${songs.size}")
        appendLine("Version=2")
    }

    fun toXspf(songs: List<Song>): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<playlist version="1" xmlns="http://xspf.org/ns/0/">""")
        appendLine("  <trackList>")
        songs.forEach { song ->
            appendLine("    <track>")
            appendLine("      <location>${escape(song.path.ifBlank { song.mediaUri })}</location>")
            appendLine("      <title>${escape(song.title)}</title>")
            appendLine("      <creator>${escape(song.artist)}</creator>")
            appendLine("      <album>${escape(song.album)}</album>")
            appendLine("    </track>")
        }
        appendLine("  </trackList>")
        appendLine("</playlist>")
    }

    private fun escape(value: String): String =
        value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
}
