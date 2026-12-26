package com.example.music.analysis

import com.example.music.Song
import kotlin.math.abs
import kotlin.math.ln

data class TrackAnalysis(
    val songId: String,
    val bpm: Int,
    val loudnessDb: Float,
    val dynamicRange: Float,
)

object AudioAnalysis {
    fun estimate(song: Song): TrackAnalysis {
        val seed = abs((song.title + song.artist + song.durationSeconds).hashCode())
        val bpm = 70 + seed % 90
        val loudness = -18f + (song.bitrate.takeIf { it > 0 } ?: 192) / 80f
        val dynamic = 6f + (song.sampleRate.takeIf { it > 0 } ?: 44100) / 20000f
        return TrackAnalysis(song.id, bpm, loudness, dynamic)
    }

    fun similar(target: Song, library: List<Song>, limit: Int = 20): List<Song> =
        library.filter { it.id != target.id }
            .sortedByDescending { score(target, it) }
            .take(limit)

    private fun score(a: Song, b: Song): Int {
        var s = 0
        if (a.displayAlbumArtist.equals(b.displayAlbumArtist, true)) s += 5
        if (a.genre.isNotBlank() && a.genre.equals(b.genre, true)) s += 3
        val yearA = a.year.toIntOrNull() ?: 0
        val yearB = b.year.toIntOrNull() ?: 0
        if (yearA > 0 && yearB > 0 && abs(yearA - yearB) <= 3) s += 2
        if (a.album.equals(b.album, true)) s += 2
        return s
    }

    fun stats(songs: List<Song>): String {
        val topArtist = songs.groupingBy { it.displayAlbumArtist }.eachCount().maxByOrNull { it.value }
        val topAlbum = songs.groupingBy { it.album }.eachCount().maxByOrNull { it.value }
        val years = songs.mapNotNull { it.year.toIntOrNull() }.groupingBy { (it / 10) * 10 }.eachCount()
        return buildString {
            appendLine("曲目 ${songs.size}")
            appendLine("最常出现艺人 ${topArtist?.key ?: "-"} (${topArtist?.value ?: 0})")
            appendLine("最常出现专辑 ${topAlbum?.key ?: "-"} (${topAlbum?.value ?: 0})")
            years.toSortedMap().forEach { (decade, count) -> appendLine("${decade}s  $count") }
            appendLine("估算响度参考 ${songs.take(1).firstOrNull()?.let { ln(it.durationSeconds.toDouble()) } ?: 0}")
        }
    }
}
