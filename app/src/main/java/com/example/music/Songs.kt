package com.example.music

import java.io.Serializable

data class LyricLine(
    val timeMs: Long,
    val text: String,
) : Serializable

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Int,
    val seedColorArgb: Long,
    val year: String = "",
    val genre: String = "NCS",
    val artworkUrl: String? = null,
) : Serializable {
    val primaryArtist: String
        get() = artist
            .substringBefore(" feat.")
            .substringBefore(" &")
            .substringBefore(",")
            .trim()
}

data class Album(
    val id: String,
    val title: String,
    val artist: String,
    val year: String,
    val genre: String,
    val artworkUrl: String?,
    val seedColorArgb: Long,
    val tracks: List<Song> = emptyList(),
)

val songs = listOf(
    Song(
        id = "ncs-on-and-on",
        title = "On & On",
        artist = "Cartoon, Jéja feat. Daniel Levi",
        album = "On & On - Single",
        durationSeconds = 207,
        seedColorArgb = 0xFF3A7BD5,
        year = "2015",
        genre = "Dance-Pop",
    ),
    Song(
        id = "ncs-heroes-tonight",
        title = "Heroes Tonight",
        artist = "Janji feat. Johnning",
        album = "Heroes Tonight - Single",
        durationSeconds = 208,
        seedColorArgb = 0xFFB85D43,
        year = "2015",
        genre = "Melodic House",
    ),
    Song(
        id = "ncs-sky-high",
        title = "Sky High",
        artist = "Elektronomia",
        album = "Sky High - Single",
        durationSeconds = 236,
        seedColorArgb = 0xFF28968C,
        year = "2016",
        genre = "Melodic House",
    ),
    Song(
        id = "ncs-invincible",
        title = "Invincible",
        artist = "DEAF KEV",
        album = "Invincible - Single",
        durationSeconds = 280,
        seedColorArgb = 0xFF6A4FB3,
        year = "2015",
        genre = "Melodic Dubstep",
    ),
    Song(
        id = "ncs-my-heart",
        title = "My Heart",
        artist = "Different Heaven & EH!DE",
        album = "My Heart - Single",
        durationSeconds = 267,
        seedColorArgb = 0xFFC24A6A,
        year = "2013",
        genre = "Drumstep",
    ),
    Song(
        id = "ncs-feel-good",
        title = "Feel Good",
        artist = "Syn Cole",
        album = "Feel Good - Single",
        durationSeconds = 182,
        seedColorArgb = 0xFFD08338,
        year = "2016",
        genre = "Future House",
    ),
    Song(
        id = "ncs-symbolism",
        title = "Symbolism",
        artist = "Electro-Light",
        album = "Symbolism - Single",
        durationSeconds = 293,
        seedColorArgb = 0xFF2D6FA8,
        year = "2014",
        genre = "Trap",
    ),
    Song(
        id = "ncs-why-we-lose",
        title = "Why We Lose",
        artist = "Cartoon, Jéja feat. Coleman Trapp",
        album = "Why We Lose - Single",
        durationSeconds = 198,
        seedColorArgb = 0xFF4B7F52,
        year = "2015",
        genre = "Drum & Bass",
    ),
)

private val LrcTagRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")

fun parseLrc(raw: String): List<LyricLine> {
    if (raw.isBlank()) return emptyList()
    val result = mutableListOf<LyricLine>()
    for (line in raw.lineSequence()) {
        val matches = LrcTagRegex.findAll(line).toList()
        if (matches.isEmpty()) continue
        val text = line.replace(LrcTagRegex, "").trim()
        if (text.isEmpty()) continue
        for (match in matches) {
            val min = match.groupValues[1].toLongOrNull() ?: continue
            val sec = match.groupValues[2].toLongOrNull() ?: continue
            val fracStr = match.groupValues[3]
            val millis = when (fracStr.length) {
                0 -> 0L
                1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                else -> fracStr.take(3).toLongOrNull() ?: 0L
            }
            result += LyricLine((min * 60L + sec) * 1000L + millis, text)
        }
    }
    return result.sortedBy { it.timeMs }
}

fun parsePlainLyrics(raw: String, durationSeconds: Int): List<LyricLine> {
    val lines = raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    if (lines.isEmpty()) return emptyList()
    val stepMs = ((durationSeconds.coerceAtLeast(30) * 1000L) / lines.size).coerceAtLeast(1500L)
    return lines.mapIndexed { idx, text -> LyricLine(idx * stepMs, text) }
}

fun activeLyricIndex(lines: List<LyricLine>, currentMs: Long): Int {
    if (lines.isEmpty()) return -1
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

fun buildLocalAlbums(tracks: List<Song>): List<Album> =
    tracks.groupBy { it.album }.values.map { group ->
        val lead = group.first()
        Album(
            id = "local-${lead.album}",
            title = lead.album,
            artist = lead.artist,
            year = lead.year,
            genre = lead.genre,
            artworkUrl = group.firstNotNullOfOrNull { it.artworkUrl },
            seedColorArgb = lead.seedColorArgb,
            tracks = group,
        )
    }

fun fallbackLyricsFor(song: Song): List<LyricLine> = listOf(
    LyricLine(0L, song.title),
    LyricLine(4_000L, song.artist),
    LyricLine(12_000L, "纯音乐或暂未获取到在线同步歌词"),
    LyricLine(24_000L, "可点击更多按钮重新通过 LRCLIB 搜寻歌词"),
)

fun formatTime(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "${safe / 60}:${(safe % 60).toString().padStart(2, '0')}"
}
