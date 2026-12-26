package com.example.music.analysis

import com.example.music.ListenRecord
import com.example.music.Song
import java.util.Calendar
import java.util.TimeZone

data class NamedCount(
    val name: String,
    val listenMs: Long,
    val plays: Int,
)

data class DayListen(
    val day: String,
    val listenMs: Long,
)

data class ListenReport(
    val totalListenMs: Long,
    val totalPlays: Int,
    val uniqueSongs: Int,
    val topSongs: List<NamedCount>,
    val topArtists: List<NamedCount>,
    val topAlbums: List<NamedCount>,
    val lastSevenDays: List<DayListen>,
) {
    fun toCsv(): String = buildString {
        appendLine("kind,name,listenMs,plays")
        topSongs.forEach { appendLine("song,${csv(it.name)},${it.listenMs},${it.plays}") }
        topArtists.forEach { appendLine("artist,${csv(it.name)},${it.listenMs},${it.plays}") }
        topAlbums.forEach { appendLine("album,${csv(it.name)},${it.listenMs},${it.plays}") }
        lastSevenDays.forEach { appendLine("day,${it.day},${it.listenMs},0") }
    }

    fun toAnnualText(year: Int): String = buildString {
        appendLine("Kinako $year")
        appendLine("listenMs=$totalListenMs")
        appendLine("plays=$totalPlays")
        appendLine("songs=$uniqueSongs")
        topArtists.take(5).forEach { appendLine("${it.name} ${it.listenMs}") }
    }

    private fun csv(value: String): String = "\"${value.replace("\"", "\"\"")}\""
}

object ListenReports {
    fun build(
        songs: List<Song>,
        records: Collection<ListenRecord>,
        timeZone: TimeZone,
        now: Long,
    ): ListenReport {
        val byId = songs.associateBy { it.id }
        val counted = records.filter { it.counted && it.listenMs > 0L }
        val songCounts = counted.mapNotNull { record ->
            val song = byId[record.songId] ?: return@mapNotNull null
            NamedCount(song.title, record.listenMs, record.playCount)
        }.sortedByDescending { it.listenMs }
        val artistCounts = counted.groupBy { byId[it.songId]?.primaryArtist ?: "未知艺人" }
            .map { (name, rows) -> NamedCount(name, rows.sumOf { it.listenMs }, rows.sumOf { it.playCount }) }
            .sortedByDescending { it.listenMs }
        val albumCounts = counted.groupBy { byId[it.songId]?.album ?: "未知专辑" }
            .map { (name, rows) -> NamedCount(name, rows.sumOf { it.listenMs }, rows.sumOf { it.playCount }) }
            .sortedByDescending { it.listenMs }
        val days = (6 downTo 0).map { offset ->
            val dayStart = startOfDay(now, timeZone) - offset * 24L * 60L * 60L * 1000L
            val key = dayKey(dayStart, timeZone)
            val listen = counted.filter { record -> dayKey(record.lastPlayedAt, timeZone) == key }.sumOf { it.listenMs }
            DayListen(key, listen)
        }
        return ListenReport(
            totalListenMs = counted.sumOf { it.listenMs },
            totalPlays = counted.sumOf { it.playCount },
            uniqueSongs = counted.map { it.songId }.distinct().size,
            topSongs = songCounts.take(10),
            topArtists = artistCounts.take(10),
            topAlbums = albumCounts.take(10),
            lastSevenDays = days,
        )
    }

    private fun startOfDay(timeMs: Long, timeZone: TimeZone): Long {
        val calendar = Calendar.getInstance(timeZone)
        calendar.timeInMillis = timeMs
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }

    private fun dayKey(timeMs: Long, timeZone: TimeZone): String {
        val calendar = Calendar.getInstance(timeZone)
        calendar.timeInMillis = timeMs
        val month = (calendar.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
        val day = calendar.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
        return "${calendar.get(Calendar.YEAR)}-$month-$day"
    }
}
