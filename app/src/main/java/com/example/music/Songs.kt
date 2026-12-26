package com.example.music

import java.io.Serializable

data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String? = null,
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
    val hasVocals: Boolean = true,
    val sourceTag: String = "NCS",
) : Serializable {
    val primaryArtist: String
        get() = artist
            .substringBefore(" feat.")
            .substringBefore(" &")
            .substringBefore(",")
            .substringBefore("(")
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
        seedColorArgb = 0xFFD06A38,
        year = "2015",
        genre = "Dance-Pop",
    ),
    Song(
        id = "ncs-heroes-tonight",
        title = "Heroes Tonight",
        artist = "Janji feat. Johnning",
        album = "Heroes Tonight - Single",
        durationSeconds = 208,
        seedColorArgb = 0xFF3E68B8,
        year = "2015",
        genre = "Melodic House",
    ),
    Song(
        id = "ncs-royalty",
        title = "Royalty",
        artist = "Egzod, Maestro Chives, Neoni",
        album = "Royalty - Single",
        durationSeconds = 223,
        seedColorArgb = 0xFFC43B5A,
        year = "2021",
        genre = "Trap / Vocal",
    ),
    Song(
        id = "ncs-cradles",
        title = "Cradles",
        artist = "Sub Urban",
        album = "Cradles - Single",
        durationSeconds = 209,
        seedColorArgb = 0xFF6B4EA8,
        year = "2019",
        genre = "Alt-Pop",
    ),
    Song(
        id = "ncs-fearless-pt2",
        title = "Fearless Pt. II",
        artist = "Lost Sky feat. Chris Linton",
        album = "Fearless Pt. II - Single",
        durationSeconds = 194,
        seedColorArgb = 0xFF2B8C9E,
        year = "2017",
        genre = "Trap / Vocal",
    ),
    Song(
        id = "ncs-savannah",
        title = "Savannah",
        artist = "Diviners feat. Philly K",
        album = "Savannah - Single",
        durationSeconds = 205,
        seedColorArgb = 0xFFB87836,
        year = "2015",
        genre = "Tropical House",
    ),
    Song(
        id = "ncs-feel-good",
        title = "Feel Good",
        artist = "Syn Cole",
        album = "Feel Good - Single",
        durationSeconds = 182,
        seedColorArgb = 0xFF9448A8,
        year = "2016",
        genre = "Future House",
    ),
    Song(
        id = "ncs-make-me-move",
        title = "Make Me Move",
        artist = "Culture Code feat. Karra",
        album = "Make Me Move - Single",
        durationSeconds = 196,
        seedColorArgb = 0xFF3E7FB0,
        year = "2016",
        genre = "Future Bass",
    ),
    Song(
        id = "ncs-superhero",
        title = "Superhero",
        artist = "Unknown Brain feat. Chris Linton",
        album = "Superhero - Single",
        durationSeconds = 182,
        seedColorArgb = 0xFFB54A6A,
        year = "2016",
        genre = "Trap / Vocal",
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
    Song(
        id = "ncs-shine",
        title = "Shine",
        artist = "Spektrem",
        album = "Shine - Single",
        durationSeconds = 259,
        seedColorArgb = 0xFF2E8594,
        year = "2013",
        genre = "Progressive House",
    ),
    Song(
        id = "ncs-heart-afire",
        title = "Heart Afire",
        artist = "Defqwop feat. Strix",
        album = "Heart Afire - Single",
        durationSeconds = 239,
        seedColorArgb = 0xFFC85442,
        year = "2016",
        genre = "Melodic Dubstep",
    ),
    Song(
        id = "ncs-mortals",
        title = "Mortals",
        artist = "Warriyo feat. Laura Brehm",
        album = "Mortals - Single",
        durationSeconds = 229,
        seedColorArgb = 0xFF5A529E,
        year = "2016",
        genre = "Future Trap",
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
        id = "ncs-sky-high",
        title = "Sky High",
        artist = "Elektronomia",
        album = "Sky High - Single",
        durationSeconds = 236,
        seedColorArgb = 0xFF28968C,
        year = "2016",
        genre = "Melodic House",
        hasVocals = false,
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
        hasVocals = false,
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

/**
 * Smooth 0..1 fill progress across the currently active lyric line, driving the
 * Apple Music–style left-to-right luminous sweep.
 */
fun lyricLineProgress(
    lines: List<LyricLine>,
    activeIndex: Int,
    currentMs: Long,
    durationMs: Long,
): Float {
    if (activeIndex !in lines.indices) return 0f
    val startMs = lines[activeIndex].timeMs
    val endMs = if (activeIndex + 1 < lines.size) {
        lines[activeIndex + 1].timeMs
    } else {
        durationMs.coerceAtLeast(startMs + 4_000L)
    }
    val span = (endMs - startMs).coerceIn(1_200L, 10_000L)
    return ((currentMs - startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
}

/**
 * Detects an intro or instrumental gap (>= 4.5s) and returns 0..1 progress so the UI
 * can display Apple Music's breathing three-dot interlude indicator.
 */
fun interludeProgress(
    lines: List<LyricLine>,
    activeIndex: Int,
    currentMs: Long,
): Float? {
    if (lines.isEmpty()) return null
    if (activeIndex < 0) {
        val firstStart = lines.first().timeMs
        if (firstStart >= 4_500L && currentMs < firstStart) {
            return (currentMs.toFloat() / firstStart.toFloat()).coerceIn(0f, 1f)
        }
        return null
    }
    val currentLine = lines[activeIndex]
    val nextLine = lines.getOrNull(activeIndex + 1) ?: return null
    val gap = nextLine.timeMs - currentLine.timeMs
    val vocalWindow = 3_600L
    if (gap >= 8_500L && currentMs > currentLine.timeMs + vocalWindow) {
        val interludeStart = currentLine.timeMs + vocalWindow
        val interludeSpan = (nextLine.timeMs - interludeStart).coerceAtLeast(1_000L)
        return ((currentMs - interludeStart).toFloat() / interludeSpan.toFloat()).coerceIn(0f, 1f)
    }
    return null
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
    LyricLine(0L, song.title, song.artist),
    LyricLine(8_000L, if (song.hasVocals) "暂未获取到在线同步歌词" else "NCS 纯音乐器乐作品"),
    LyricLine(20_000L, "可点击右上角更多按钮重新通过 LRCLIB 搜寻歌词"),
)

fun formatTime(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "${safe / 60}:${(safe % 60).toString().padStart(2, '0')}"
}
