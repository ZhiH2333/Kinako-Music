package com.example.music

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

data class RecEvent(
    val songId: String,
    val at: Long,
    val listenMs: Long,
    val completed: Boolean,
    val skipped: Boolean,
    val favorite: Boolean = false,
    val rating: Int = 0,
    val addedToPlaylist: Boolean = false,
)

data class RecItem(
    val song: Song,
    val score: Double,
    val reason: String,
)

data class RecEval(
    val recallAt10: Double,
    val artistCoverage: Double,
    val repeatRate: Double,
)

object RecommendEngine {
    const val HalfLifeDays = 14.0
    const val WindowDays = 30
    const val DedupMs = 6 * 60 * 60 * 1000L

    fun rank(
        songs: List<Song>,
        events: List<RecEvent>,
        now: Long,
        hiddenIds: Set<String> = emptySet(),
        rejectedIds: Set<String> = emptySet(),
        limit: Int = 12,
        seed: Long = now / (24 * 60 * 60 * 1000L),
    ): List<RecItem> {
        val visible = songs.filter { !it.missing && it.id !in hiddenIds && it.id !in rejectedIds }
        if (visible.isEmpty()) return emptyList()
        val recent = events.filter { now - it.at <= WindowDays * 24L * 60 * 60 * 1000L }
        val countedPlays = recent.count { it.listenMs >= ListenStats.ShortPlayMs && !it.skipped }
        if (countedPlays < 10) {
            return coldStart(visible, events, now, limit)
        }
        val byId = visible.associateBy { it.id }
        val artistPref = mutableMapOf<String, Double>()
        val albumPref = mutableMapOf<String, Double>()
        val genrePref = mutableMapOf<String, Double>()
        val skipRate = mutableMapOf<String, Double>()
        val lastPlayed = mutableMapOf<String, Long>()
        recent.forEach { event ->
            val song = byId[event.songId] ?: songs.firstOrNull { it.id == event.songId } ?: return@forEach
            val weight = decay(now - event.at)
            lastPlayed[song.id] = max(lastPlayed[song.id] ?: 0L, event.at)
            if (event.skipped) {
                skipRate[song.primaryArtist] = (skipRate[song.primaryArtist] ?: 0.0) + weight
            } else if (event.listenMs >= ListenStats.ShortPlayMs) {
                val bonus = weight * (1.0 + (if (event.completed) 0.4 else 0.0) +
                    (if (event.favorite || song.favorite) 0.3 else 0.0) +
                    (event.rating.coerceAtLeast(song.rating) / 10.0) +
                    (if (event.addedToPlaylist) 0.2 else 0.0))
                artistPref[song.primaryArtist] = (artistPref[song.primaryArtist] ?: 0.0) + bonus
                albumPref[albumKey(song)] = (albumPref[albumKey(song)] ?: 0.0) + bonus
                if (song.genre.isNotBlank()) genrePref[song.genre] = (genrePref[song.genre] ?: 0.0) + bonus
            }
        }
        val maxArtist = artistPref.values.maxOrNull()?.coerceAtLeast(1e-6) ?: 1.0
        val maxAlbum = albumPref.values.maxOrNull()?.coerceAtLeast(1e-6) ?: 1.0
        val maxGenre = genrePref.values.maxOrNull()?.coerceAtLeast(1e-6) ?: 1.0
        val maxSkip = skipRate.values.maxOrNull()?.coerceAtLeast(1e-6) ?: 1.0
        val scored = visible.map { song ->
            val artist = (artistPref[song.primaryArtist] ?: 0.0) / maxArtist
            val album = (albumPref[albumKey(song)] ?: 0.0) / maxAlbum
            val genre = if (song.genre.isBlank()) 0.0 else (genrePref[song.genre] ?: 0.0) / maxGenre
            val fav = when {
                song.favorite -> 1.0
                song.rating > 0 -> song.rating / 5.0
                else -> 0.0
            }
            val recency = lastPlayed[song.id]?.let { played ->
                ((now - played).toDouble() / (WindowDays * 24 * 60 * 60 * 1000.0)).coerceIn(0.0, 1.0)
            } ?: 1.0
            val explore = ((song.id.hashCode().toLong() xor seed) and 0xffff).toDouble() / 65535.0
            val skip = (skipRate[song.primaryArtist] ?: 0.0) / maxSkip
            val parts = mutableListOf(
                0.30 to artist,
                0.15 to fav,
                0.15 to album,
                0.10 to recency,
                0.10 to explore,
            )
            if (song.genre.isNotBlank()) parts.add(1, 0.20 to genre)
            val weightSum = parts.sumOf { it.first }
            val positive = parts.sumOf { it.first * it.second } / weightSum
            val score = positive - 0.35 * skip
            val reason = when {
                artist >= 0.6 -> "因为常听 ${song.primaryArtist}"
                song.favorite -> "因为你收藏过"
                recency > 0.8 -> "因为很久没听"
                else -> "探索曲库"
            }
            RecItem(song, score, reason)
        }.sortedByDescending { it.score }
        return diversify(scored, limit)
    }

    fun evaluate(recommended: List<Song>, futurePlayed: Set<String>): RecEval {
        val top = recommended.take(10)
        val hits = top.count { it.id in futurePlayed }
        val recall = if (futurePlayed.isEmpty()) 0.0 else hits.toDouble() / futurePlayed.size.coerceAtMost(10)
        val coverage = top.map { it.primaryArtist }.distinct().size.toDouble() / top.size.coerceAtLeast(1)
        val repeat = 1.0 - top.map { it.id }.distinct().size.toDouble() / top.size.coerceAtLeast(1)
        return RecEval(recall, coverage, repeat)
    }

    private fun coldStart(songs: List<Song>, events: List<RecEvent>, now: Long, limit: Int): List<RecItem> {
        val played = events.map { it.songId }.toSet()
        val recent = songs.sortedByDescending { it.dateAdded }
        val unplayed = songs.filter { it.playCount == 0 && it.id !in played }
        val mixed = (unplayed + recent).distinctBy { it.id }.take(limit)
        return mixed.map { RecItem(it, 0.0, if (it.playCount == 0) "尚未播放" else "最近加入") }
    }

    private fun diversify(items: List<RecItem>, limit: Int): List<RecItem> {
        val picked = mutableListOf<RecItem>()
        val artistCount = mutableMapOf<String, Int>()
        val albumCount = mutableMapOf<String, Int>()
        fun tryAdd(item: RecItem, artistCap: Int, albumCap: Int): Boolean {
            if (picked.size >= limit) return false
            if (picked.any { it.song.id == item.song.id }) return false
            if ((artistCount[item.song.primaryArtist] ?: 0) >= artistCap) return false
            if ((albumCount[albumKey(item.song)] ?: 0) >= albumCap) return false
            picked += item
            artistCount[item.song.primaryArtist] = (artistCount[item.song.primaryArtist] ?: 0) + 1
            albumCount[albumKey(item.song)] = (albumCount[albumKey(item.song)] ?: 0) + 1
            return true
        }
        items.forEach { tryAdd(it, 2, 1) }
        if (picked.size < limit) items.forEach { tryAdd(it, 4, 2) }
        if (picked.size < limit) items.forEach { item ->
            if (picked.size < limit && picked.none { it.song.id == item.song.id }) picked += item
        }
        val exploreSlots = items.filter { it.reason == "探索曲库" }.take(2)
        exploreSlots.forEach { extra ->
            if (picked.none { it.song.id == extra.song.id } && picked.size >= 2) {
                picked[picked.lastIndex] = extra
            }
        }
        return picked.take(limit)
    }

    private fun decay(ageMs: Long): Double {
        val days = ageMs / (24.0 * 60 * 60 * 1000.0)
        return exp(-ln(2.0) * days / HalfLifeDays)
    }

    fun albumKey(song: Song): String = "${song.displayAlbumArtist}\u0000${song.album}"
}
