package com.example.music.shared

data class CurationSong(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val favorite: Boolean,
    val playCount: Int,
    val lastPlayedAt: Long,
    val dateAdded: Long,
    val missing: Boolean = false,
)

data class CurationItem(
    val song: CurationSong,
    val reason: String,
    val shelf: String,
)

object LocalCuration {
    fun shelves(
        songs: List<CurationSong>,
        now: Long,
        rejectedIds: Set<String> = emptySet(),
        staleFavoriteMs: Long = 30L * 24 * 60 * 60 * 1000,
    ): Map<String, List<CurationItem>> {
        val visible = songs.filter { !it.missing && it.id !in rejectedIds }
        val staleFavorites = visible.filter {
            it.favorite && (it.lastPlayedAt == 0L || now - it.lastPlayedAt >= staleFavoriteMs)
        }.sortedBy { it.lastPlayedAt }.take(12).map {
            CurationItem(it, "收藏后很久没听", "久未播放的收藏")
        }
        val recentUnplayed = visible.filter { it.playCount == 0 }
            .sortedByDescending { it.dateAdded }
            .take(12)
            .map { CurationItem(it, "最近加入还没听", "最近加入未听") }
        val artistCounts = visible.filter { it.playCount > 0 }.groupingBy { it.artist }.eachCount()
        val topArtists = artistCounts.entries.sortedByDescending { it.value }.take(3).map { it.key }.toSet()
        val similar = visible.filter { it.artist in topArtists && it.playCount == 0 }
            .take(12)
            .map { CurationItem(it, "相近艺人 ${it.artist}", "相近艺人") }
        val albums = visible.groupBy { it.artist + "\u0000" + it.album }
            .filter { (_, tracks) -> tracks.any { it.playCount > 0 } && tracks.any { it.playCount == 0 } }
            .values
            .flatten()
            .filter { it.playCount == 0 }
            .take(12)
            .map { CurationItem(it, "这张专辑还有没听的歌", "重温专辑") }
        return linkedMapOf(
            "久未播放的收藏" to staleFavorites,
            "最近加入未听" to recentUnplayed,
            "相近艺人" to similar,
            "重温专辑" to albums,
        ).filterValues { it.isNotEmpty() }
    }
}
