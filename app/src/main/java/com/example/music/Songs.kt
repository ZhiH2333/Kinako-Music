package com.example.music

import com.example.music.shared.LyricsParser
import com.example.music.shared.LyricsTimeline
import java.io.Serializable

typealias LyricWord = com.example.music.shared.LyricWord
typealias LyricLine = com.example.music.shared.LyricLine

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSeconds: Int,
    val seedColorArgb: Long,
    val year: String = "",
    val genre: String = "",
    val artworkUrl: String? = null,
    val hasVocals: Boolean = true,
    val sourceTag: String = "本地文件",
    val mediaUri: String = "",
    val albumId: Long = 0L,
    val filePath: String = "",
    val albumArtist: String = "",
    val trackNumber: Int = 0,
    val discNumber: Int = 0,
    val composer: String = "",
    val folder: String = "",
    val path: String = filePath,
    val mimeType: String = "",
    val sampleRate: Int = 0,
    val bitDepth: Int = 0,
    val bitrate: Int = 0,
    val channels: Int = 0,
    val sizeBytes: Long = 0L,
    val dateAdded: Long = 0L,
    val rating: Int = 0,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val favorite: Boolean = false,
    val lyricsText: String = "",
    val replayGainTrack: Float? = null,
    val replayGainAlbum: Float? = null,
    val cueStartMs: Long = 0L,
    val cueEndMs: Long = 0L,
    val libraryId: String = "local",
    val missing: Boolean = false,
    val lossless: Boolean = false,
    val durationMs: Long = durationSeconds * 1000L,
    val lyricsOffsetMs: Long = 0L,
) : Serializable {
    val primaryArtist: String
        get() = artist
            .substringBefore(" feat.")
            .substringBefore(" &")
            .substringBefore(",")
            .substringBefore("(")
            .trim()

    val displayAlbumArtist: String
        get() = albumArtist.ifBlank { artist }

    val formatLabel: String
        get() = mimeType.substringAfterLast('/').ifBlank {
            path.ifBlank { filePath }.substringAfterLast('.', "").uppercase()
        }.ifBlank { "AUDIO" }.uppercase()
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

data class ArtistGroup(
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val seedColorArgb: Long,
)

data class FolderGroup(
    val path: String,
    val name: String,
    val trackCount: Int,
)

val placeholderSong = Song(
    id = "placeholder",
    title = "暂无本地音乐",
    artist = "把音频放到设备后再扫描",
    album = "本地曲库",
    durationSeconds = 1,
    seedColorArgb = 0xFF4A7D6B,
    hasVocals = false,
    sourceTag = "本地文件",
)

fun parseLrc(raw: String, offsetMs: Long = 0L): List<LyricLine> = LyricsParser.parseLrc(raw, offsetMs)

fun parsePlainLyrics(raw: String, durationSeconds: Int): List<LyricLine> =
    LyricsParser.parsePlain(raw, durationSeconds)

fun activeLyricIndex(lines: List<LyricLine>, currentMs: Long): Int =
    LyricsTimeline.activeLyricIndex(lines, currentMs)

fun lyricFillEndMs(line: LyricLine, nextLineTimeMs: Long): Long {
    if (line.words.isNotEmpty()) return nextLineTimeMs.coerceAtLeast(line.timeMs + 1L)
    val estimate = line.timeMs + (line.text.length.coerceAtLeast(1) * 220L).coerceIn(1_200L, 8_000L)
    return minOf(nextLineTimeMs, estimate).coerceAtLeast(line.timeMs + 400L)
}

fun karaokeFill(line: LyricLine, nextLineTimeMs: Long, currentMs: Long): Float {
    val startMs = line.timeMs
    if (currentMs <= startMs) return 0f
    if (nextLineTimeMs <= startMs || currentMs >= nextLineTimeMs) return 1f

    val words = line.words.filter { it.text.isNotEmpty() }
    if (words.isEmpty()) {
        return ((currentMs - startMs).toFloat() / (nextLineTimeMs - startMs).toFloat()).coerceIn(0f, 1f)
    }

    val totalChars = words.sumOf { it.text.length }.coerceAtLeast(1)
    var filledChars = 0f
    for (index in words.indices) {
        val word = words[index]
        val wordStart = word.timeMs
        val wordEnd = words.getOrNull(index + 1)?.timeMs ?: nextLineTimeMs
        val length = word.text.length.toFloat()
        if (wordEnd <= wordStart) {
            if (currentMs >= wordStart) filledChars += length
            continue
        }
        when {
            currentMs >= wordEnd -> filledChars += length
            currentMs > wordStart -> {
                val progress = (currentMs - wordStart).toFloat() / (wordEnd - wordStart).toFloat()
                filledChars += length * progress.coerceIn(0f, 1f)
            }
        }
    }
    return (filledChars / totalChars.toFloat()).coerceIn(0f, 1f)
}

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
    tracks.groupBy { "${it.displayAlbumArtist}\u0000${it.album}" }.values.map { group ->
        val lead = group.minBy { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
        val ordered = group.sortedWith(
            compareBy<Song> { if (it.discNumber > 0) it.discNumber else 1 }
                .thenBy { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                .thenBy { it.title.lowercase() },
        )
        Album(
            id = "local-${lead.displayAlbumArtist}-${lead.album}",
            title = lead.album,
            artist = lead.displayAlbumArtist,
            year = lead.year,
            genre = lead.genre,
            artworkUrl = group.firstNotNullOfOrNull { it.artworkUrl },
            seedColorArgb = lead.seedColorArgb,
            tracks = ordered,
        )
    }

fun buildArtists(tracks: List<Song>): List<ArtistGroup> =
    tracks.groupBy { it.displayAlbumArtist.ifBlank { it.artist } }.map { (name, songs) ->
        ArtistGroup(
            name = name,
            trackCount = songs.size,
            albumCount = songs.map { it.album }.distinct().size,
            seedColorArgb = seedColorArgb(name),
        )
    }.sortedBy { it.name.lowercase() }

fun buildGenres(tracks: List<Song>): List<Pair<String, Int>> =
    tracks.groupBy { it.genre.ifBlank { "未知流派" } }
        .map { (name, songs) -> name to songs.size }
        .sortedBy { it.first.lowercase() }

fun buildYears(tracks: List<Song>): List<Pair<String, Int>> =
    tracks.groupBy { it.year.ifBlank { "未知年份" } }
        .map { (name, songs) -> name to songs.size }
        .sortedByDescending { it.first }

fun buildFolders(tracks: List<Song>): List<FolderGroup> =
    tracks.groupBy { it.folder.ifBlank { "未知文件夹" } }.map { (path, songs) ->
        FolderGroup(
            path = path,
            name = path.substringAfterLast('/').ifBlank { path },
            trackCount = songs.size,
        )
    }.sortedBy { it.path.lowercase() }

fun fallbackLyricsFor(song: Song): List<LyricLine> = listOf(
    LyricLine(0L, song.title, song.artist),
    LyricLine(8_000L, if (song.hasVocals) "暂未获取到歌词" else "纯音乐，暂无歌词"),
    LyricLine(20_000L, "可在歌曲信息中重新搜寻歌词，或放入同名 LRC 文件"),
)

fun seedColorArgb(seed: String): Long {
    val palette = longArrayOf(
        0xFFD06A38,
        0xFF3E68B8,
        0xFFC43B5A,
        0xFF6B4EA8,
        0xFF2B8C9E,
        0xFF9448A8,
        0xFF4B7F52,
        0xFFC85442,
    )
    val index = kotlin.math.abs(seed.hashCode()) % palette.size
    return palette[index]
}

fun formatTime(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "${safe / 60}:${(safe % 60).toString().padStart(2, '0')}"
}

fun formatTimeMs(ms: Long): String = formatTime((ms / 1000L).toInt())

fun looksLossless(mime: String, path: String): Boolean {
    val token = "${mime.lowercase()} ${path.lowercase()}"
    return listOf("flac", "alac", "wav", "aiff", "aif", "ape", "wavpack", "wv", "tak", "dsf", "dff", "audio/raw")
        .any { it in token }
}
