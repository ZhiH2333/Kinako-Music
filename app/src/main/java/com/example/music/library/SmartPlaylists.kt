package com.example.music.library

import com.example.music.Song

enum class SmartPlaylistKind(val id: String, val title: String) {
    RecentlyAdded("smart-recent", "最近添加"),
    Lossless("smart-lossless", "无损"),
    Unplayed("smart-unplayed", "未播放"),
    RecentlyPlayed("smart-played", "最近播放"),
    Favorites("smart-favorites", "收藏"),
    TopRated("smart-rated", "高分"),
    NinetiesRock("smart-90s-rock", "90 年代摇滚"),
}

data class SmartRule(
    val losslessOnly: Boolean = false,
    val unplayedOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
    val minRating: Int = 0,
    val genreContains: String = "",
    val yearFrom: Int = 0,
    val yearTo: Int = 0,
    val addedWithinDays: Int = 0,
    val playedOnly: Boolean = false,
)

object SmartPlaylists {
    fun builtin(kind: SmartPlaylistKind, songs: List<Song>, now: Long = System.currentTimeMillis()): List<Song> =
        when (kind) {
            SmartPlaylistKind.RecentlyAdded -> songs.sortedByDescending { it.dateAdded }.take(100)
            SmartPlaylistKind.Lossless -> songs.filter { it.lossless }
            SmartPlaylistKind.Unplayed -> songs.filter { it.playCount == 0 }
            SmartPlaylistKind.RecentlyPlayed -> songs.filter { it.lastPlayedAt > 0 }.sortedByDescending { it.lastPlayedAt }
            SmartPlaylistKind.Favorites -> songs.filter { it.favorite }
            SmartPlaylistKind.TopRated -> songs.filter { it.rating >= 4 }.sortedByDescending { it.rating }
            SmartPlaylistKind.NinetiesRock -> songs.filter {
                val year = it.year.toIntOrNull() ?: 0
                year in 1990..1999 && it.genre.contains("rock", ignoreCase = true)
            }
        }

    fun apply(rule: SmartRule, songs: List<Song>, now: Long = System.currentTimeMillis()): List<Song> {
        val addedAfter = if (rule.addedWithinDays > 0) now - rule.addedWithinDays * 24L * 60L * 60L * 1000L else 0L
        return songs.filter { song ->
            (!rule.losslessOnly || song.lossless) &&
                (!rule.unplayedOnly || song.playCount == 0) &&
                (!rule.favoritesOnly || song.favorite) &&
                (song.rating >= rule.minRating) &&
                (rule.genreContains.isBlank() || song.genre.contains(rule.genreContains, ignoreCase = true)) &&
                (rule.yearFrom == 0 || (song.year.toIntOrNull() ?: 0) >= rule.yearFrom) &&
                (rule.yearTo == 0 || (song.year.toIntOrNull() ?: 0) <= rule.yearTo) &&
                (addedAfter == 0L || song.dateAdded >= addedAfter) &&
                (!rule.playedOnly || song.playCount > 0)
        }
    }

    fun encode(rule: SmartRule): String = listOf(
        rule.losslessOnly,
        rule.unplayedOnly,
        rule.favoritesOnly,
        rule.minRating,
        rule.genreContains,
        rule.yearFrom,
        rule.yearTo,
        rule.addedWithinDays,
        rule.playedOnly,
    ).joinToString("|")

    fun decode(raw: String?): SmartRule? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split("|")
        if (parts.size < 9) return null
        return SmartRule(
            losslessOnly = parts[0].toBoolean(),
            unplayedOnly = parts[1].toBoolean(),
            favoritesOnly = parts[2].toBoolean(),
            minRating = parts[3].toIntOrNull() ?: 0,
            genreContains = parts[4],
            yearFrom = parts[5].toIntOrNull() ?: 0,
            yearTo = parts[6].toIntOrNull() ?: 0,
            addedWithinDays = parts[7].toIntOrNull() ?: 0,
            playedOnly = parts[8].toBoolean(),
        )
    }
}

object DuplicateDetector {
    fun groups(songs: List<Song>): List<List<Song>> =
        songs.groupBy { key(it) }.values.filter { it.size > 1 }

    fun key(song: Song): String =
        "${song.title.trim().lowercase()}|${song.artist.trim().lowercase()}|${song.durationSeconds}|${song.sizeBytes}"
}
