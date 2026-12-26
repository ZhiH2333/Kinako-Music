package com.example.music

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

data class ListenRecord(
    val songId: String,
    val lastPlayedAt: Long = 0L,
    val listenMs: Long = 0L,
    val playCount: Int = 0,
    val furthestMs: Long = 0L,
    val durationMs: Long = 0L,
    val counted: Boolean = false,
) {
    val unfinished: Boolean
        get() = durationMs > 0L && furthestMs >= 10_000L && furthestMs < (durationMs * 0.9).toLong()
}

data class RecommendationShelf(
    val title: String,
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
)

object ListenStats {
    const val ShortPlayMs = 10_000L

    fun applyCheckpoint(
        previous: ListenRecord?,
        songId: String,
        furthestMs: Long,
        durationMs: Long,
        now: Long,
        sessionStarted: Boolean,
    ): ListenRecord {
        val base = previous ?: ListenRecord(songId = songId)
        val furthest = maxOf(base.furthestMs, furthestMs.coerceAtLeast(0L))
        val duration = maxOf(base.durationMs, durationMs.coerceAtLeast(0L))
        val crossed = furthest >= ShortPlayMs
        val added = when {
            !crossed -> 0L
            !base.counted -> furthest
            else -> (furthest - base.furthestMs).coerceAtLeast(0L)
        }
        val countPlay = sessionStarted && crossed && !base.counted
        return base.copy(
            lastPlayedAt = now,
            listenMs = base.listenMs + added,
            playCount = base.playCount + if (countPlay) 1 else 0,
            furthestMs = furthest,
            durationMs = duration,
            counted = base.counted || crossed,
        )
    }

    fun continueListening(records: Collection<ListenRecord>, songs: List<Song>): List<Song> {
        val latest = continueRecord(records) ?: return emptyList()
        return songs.filter { it.id == latest.songId }
    }

    fun continueRecord(records: Collection<ListenRecord>): ListenRecord? =
        records.filter { it.unfinished }.maxByOrNull { it.lastPlayedAt }

    fun recentlyAddedSongs(songs: List<Song>, limit: Int = 12): List<Song> =
        songs.sortedByDescending { it.dateAdded }.take(limit)

    fun recentlyAddedAlbums(songs: List<Song>, limit: Int = 8): List<Album> =
        buildLocalAlbums(songs)
            .sortedByDescending { album -> album.tracks.maxOfOrNull { it.dateAdded } ?: 0L }
            .take(limit)

    fun favoriteSongs(songs: List<Song>, limit: Int = 12): List<Song> =
        songs.filter { it.favorite }.take(limit)

    fun shuffledLibrary(songs: List<Song>): List<Song> = songs.shuffled()

    fun recentlyPlayed(records: Collection<ListenRecord>, songs: List<Song>, limit: Int = 12): List<Song> {
        val byId = songs.associateBy { it.id }
        return records.sortedByDescending { it.lastPlayedAt }.mapNotNull { byId[it.songId] }.take(limit)
    }

    fun mostPlayed(records: Collection<ListenRecord>, songs: List<Song>, limit: Int = 12): List<Song> {
        val byId = songs.associateBy { it.id }
        return records
            .filter { it.counted && it.listenMs > 0L }
            .sortedWith(compareByDescending<ListenRecord> { it.listenMs }.thenByDescending { it.playCount })
            .mapNotNull { byId[it.songId] }
            .take(limit)
    }

    fun forYou(
        records: Collection<ListenRecord>,
        songs: List<Song>,
        now: Long,
        limit: Int = 12,
    ): List<Song> {
        val counted = records.filter { it.counted }
        if (counted.isEmpty()) return emptyList()
        val byId = songs.associateBy { it.id }
        val artistScore = mutableMapOf<String, Long>()
        val albumScore = mutableMapOf<String, Long>()
        counted.forEach { record ->
            val song = byId[record.songId] ?: return@forEach
            artistScore[song.primaryArtist] = (artistScore[song.primaryArtist] ?: 0L) + record.listenMs
            albumScore[song.album] = (albumScore[song.album] ?: 0L) + record.listenMs
        }
        val topArtists = artistScore.entries.sortedByDescending { it.value }.take(4).map { it.key }.toSet()
        val topAlbums = albumScore.entries.sortedByDescending { it.value }.take(4).map { it.key }.toSet()
        val recentIds = records
            .filter { now - it.lastPlayedAt < 6 * 60 * 60 * 1000L }
            .map { it.songId }
            .toSet()
        val listened = records.associateBy { it.songId }
        return songs.filter { song ->
            song.id !in recentIds &&
                (song.primaryArtist in topArtists || song.album in topAlbums) &&
                (listened[song.id]?.furthestMs ?: 0L) < ((song.durationSeconds * 1000L) * 0.6).toLong()
        }.sortedByDescending { song ->
            (artistScore[song.primaryArtist] ?: 0L) + (albumScore[song.album] ?: 0L)
        }.take(limit)
    }

    fun featuredAlbums(records: Collection<ListenRecord>, songs: List<Song>, limit: Int = 8): List<Album> {
        if (records.none { it.counted }) return emptyList()
        val listenBySong = records.associate { it.songId to it.listenMs }
        return buildLocalAlbums(songs)
            .map { album -> album to album.tracks.sumOf { listenBySong[it.id] ?: 0L } }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(limit)
    }

    fun shelves(records: Collection<ListenRecord>, songs: List<Song>, now: Long): List<RecommendationShelf> {
        val built = listOf(
            RecommendationShelf("继续聆听", songs = continueListening(records, songs)),
            RecommendationShelf("最近添加", albums = recentlyAddedAlbums(songs), songs = recentlyAddedSongs(songs)),
            RecommendationShelf("我喜欢", songs = favoriteSongs(songs)),
            RecommendationShelf("最近播放", songs = recentlyPlayed(records, songs)),
            RecommendationShelf("常听", songs = mostPlayed(records, songs)),
            RecommendationShelf("为你推荐", songs = forYou(records, songs, now)),
            RecommendationShelf("精选专辑", albums = featuredAlbums(records, songs)),
        )
        return built.filter { it.songs.isNotEmpty() || it.albums.isNotEmpty() }
    }
}

class ListenStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "listen_stats.json")
    private val favoritesFile = File(context.applicationContext.filesDir, "favorites.json")

    fun loadRecords(): Map<String, ListenRecord> {
        if (!file.exists()) return emptyMap()
        return runCatching {
            val array = JSONArray(file.readText(Charsets.UTF_8))
            buildMap {
                for (i in 0 until array.length()) {
                    val row = array.optJSONObject(i) ?: continue
                    val id = row.optString("id")
                    if (id.isBlank()) continue
                    put(
                        id,
                        ListenRecord(
                            songId = id,
                            lastPlayedAt = row.optLong("at"),
                            listenMs = row.optLong("listen"),
                            playCount = row.optInt("plays"),
                            furthestMs = row.optLong("furthest"),
                            durationMs = row.optLong("duration"),
                            counted = row.optBoolean("counted"),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveRecords(records: Map<String, ListenRecord>) {
        runCatching {
            val array = JSONArray()
            records.values.forEach { record ->
                array.put(
                    JSONObject().apply {
                        put("id", record.songId)
                        put("at", record.lastPlayedAt)
                        put("listen", record.listenMs)
                        put("plays", record.playCount)
                        put("furthest", record.furthestMs)
                        put("duration", record.durationMs)
                        put("counted", record.counted)
                    },
                )
            }
            file.writeText(array.toString(), Charsets.UTF_8)
        }
    }

    fun loadFavorites(): Set<String> {
        if (!favoritesFile.exists()) return emptySet()
        return runCatching {
            val array = JSONArray(favoritesFile.readText(Charsets.UTF_8))
            buildSet {
                for (i in 0 until array.length()) {
                    val id = array.optString(i)
                    if (id.isNotBlank()) add(id)
                }
            }
        }.getOrDefault(emptySet())
    }

    fun saveFavorites(favorites: Set<String>) {
        runCatching {
            val array = JSONArray()
            favorites.forEach { array.put(it) }
            favoritesFile.writeText(array.toString(), Charsets.UTF_8)
        }
    }
}
