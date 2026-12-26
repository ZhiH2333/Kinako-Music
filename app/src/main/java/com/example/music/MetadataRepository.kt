package com.example.music

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class LyricsSource(val label: String) {
    None("未加载"),
    Searching("搜寻中"),
    OnlineSynced("LRCLIB 同步歌词"),
    OnlinePlain("LRCLIB 文本歌词"),
    OfflineFallback("离线预览"),
}

data class SongEnrichment(
    val album: String? = null,
    val year: String? = null,
    val genre: String? = null,
    val artworkUrl: String? = null,
    val lyrics: List<LyricLine> = emptyList(),
    val lyricsSource: LyricsSource = LyricsSource.None,
    val metadataFetched: Boolean = false,
)

object MetadataRepository {
    private val bitmapCache = LruCache<String, Bitmap>(32)

    suspend fun fetchLyrics(song: Song): Pair<List<LyricLine>, LyricsSource> = withContext(Dispatchers.IO) {
        val track = encode(song.title)
        val artist = encode(song.primaryArtist)
        val direct = queryLrcLib("https://lrclib.net/api/search?track_name=$track&artist_name=$artist", song.durationSeconds)
        if (direct != null) return@withContext direct

        val broad = queryLrcLib("https://lrclib.net/api/search?q=${encode("${song.title} ${song.primaryArtist}")}", song.durationSeconds)
        if (broad != null) return@withContext broad

        fallbackLyricsFor(song) to LyricsSource.OfflineFallback
    }

    suspend fun fetchTrackMetadata(song: Song): SongEnrichment = withContext(Dispatchers.IO) {
        val query = encode("${song.primaryArtist} ${song.title}")
        val body = httpGet("https://itunes.apple.com/search?term=$query&entity=song&limit=6")
            ?: return@withContext SongEnrichment(metadataFetched = true)

        runCatching {
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext SongEnrichment(metadataFetched = true)
            var best: JSONObject? = null
            var bestScore = Int.MIN_VALUE
            val targetTitle = song.title.lowercase()
            val targetArtist = song.primaryArtist.lowercase()

            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                val name = item.optString("trackName")
                val artist = item.optString("artistName")
                val album = item.optString("collectionName")
                var score = 0
                if (name.lowercase() == targetTitle) score += 10
                else if (name.lowercase().contains(targetTitle)) score += 5
                if (artist.lowercase().contains(targetArtist)) score += 6
                val lowerAlbum = album.lowercase()
                val lowerName = name.lowercase()
                if ("slowed" in lowerAlbum || "sped up" in lowerAlbum || "slowed" in lowerName || "sped up" in lowerName) {
                    score -= 4
                }
                if (item.optString("artworkUrl100").isNotBlank()) score += 2
                if (score > bestScore) {
                    bestScore = score
                    best = item
                }
            }

            if (best == null) return@withContext SongEnrichment(metadataFetched = true)
            val art = upgradeArtworkUrl(best.optString("artworkUrl100"))
            SongEnrichment(
                album = best.optString("collectionName").ifBlank { null },
                year = best.optString("releaseDate").take(4).ifBlank { null },
                genre = best.optString("primaryGenreName").ifBlank { null },
                artworkUrl = art,
                metadataFetched = true,
            )
        }.getOrDefault(SongEnrichment(metadataFetched = true))
    }

    suspend fun searchAlbums(query: String): List<Album> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val body = httpGet("https://itunes.apple.com/search?term=${encode(trimmed)}&entity=album&limit=12")
            ?: return@withContext emptyList()

        runCatching {
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val id = item.optLong("collectionId", 0L)
                    if (id == 0L) continue
                    val title = item.optString("collectionName").ifBlank { continue }
                    val artist = item.optString("artistName").ifBlank { "未知艺人" }
                    add(
                        Album(
                            id = id.toString(),
                            title = title,
                            artist = artist,
                            year = item.optString("releaseDate").take(4),
                            genre = item.optString("primaryGenreName").ifBlank { "专辑" },
                            artworkUrl = upgradeArtworkUrl(item.optString("artworkUrl100")),
                            seedColorArgb = fallbackColorArgb(title + artist),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchAlbumTracks(album: Album): List<Song> = withContext(Dispatchers.IO) {
        if (album.tracks.isNotEmpty()) return@withContext album.tracks
        val body = httpGet("https://itunes.apple.com/lookup?id=${encode(album.id)}&entity=song&limit=30")
            ?: return@withContext emptyList()

        runCatching {
            val results = JSONObject(body).optJSONArray("results") ?: return@withContext emptyList()
            buildList {
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    if (item.optString("wrapperType") != "track") continue
                    val trackId = item.optLong("trackId", i.toLong())
                    val title = item.optString("trackName").ifBlank { continue }
                    val artist = item.optString("artistName").ifBlank { album.artist }
                    val durationSec = (item.optLong("trackTimeMillis", 180_000L) / 1000L)
                        .toInt()
                        .coerceIn(30, 1800)
                    val art = upgradeArtworkUrl(item.optString("artworkUrl100")) ?: album.artworkUrl
                    add(
                        Song(
                            id = "itunes-$trackId",
                            title = title,
                            artist = artist,
                            album = album.title,
                            durationSeconds = durationSec,
                            seedColorArgb = album.seedColorArgb,
                            year = album.year,
                            genre = item.optString("primaryGenreName").ifBlank { album.genre },
                            artworkUrl = art,
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun loadBitmap(url: String): Bitmap? {
        bitmapCache.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6_000
                    readTimeout = 8_000
                    setRequestProperty("User-Agent", "MusicPrototype/0.2")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val bytes = conn.inputStream.use { it.readBytes() }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
                        bitmapCache.put(url, bmp)
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
    }

    fun extractDominantColor(bitmap: Bitmap, fallback: Color): Color {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return fallback

        val stepX = (w / 24).coerceAtLeast(1)
        val stepY = (h / 24).coerceAtLeast(1)
        val hsv = FloatArray(3)
        // Group vibrant pixels into 12 hue buckets so contrasting covers stay vivid instead of averaging to gray.
        val bucketWeight = FloatArray(12)
        val bucketR = FloatArray(12)
        val bucketG = FloatArray(12)
        val bucketB = FloatArray(12)

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = bitmap.getPixel(x, y)
                val a = (px ushr 24) and 0xFF
                if (a >= 200) {
                    val r = (px ushr 16) and 0xFF
                    val g = (px ushr 8) and 0xFF
                    val b = px and 0xFF
                    android.graphics.Color.RGBToHSV(r, g, b, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    if (sat >= 0.18f && value in 0.16f..0.94f) {
                        val weight = (sat * sat) * (1f - abs(value - 0.56f)).coerceAtLeast(0.25f)
                        val bucket = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
                        bucketWeight[bucket] += weight
                        bucketR[bucket] += r * weight
                        bucketG[bucket] += g * weight
                        bucketB[bucket] += b * weight
                    }
                }
                x += stepX
            }
            y += stepY
        }

        var bestBucket = -1
        var maxWeight = 0f
        for (i in bucketWeight.indices) {
            if (bucketWeight[i] > maxWeight) {
                maxWeight = bucketWeight[i]
                bestBucket = i
            }
        }
        if (bestBucket < 0 || maxWeight <= 0f) return fallback

        val r = (bucketR[bestBucket] / maxWeight / 255f).coerceIn(0f, 1f)
        val g = (bucketG[bestBucket] / maxWeight / 255f).coerceIn(0f, 1f)
        val b = (bucketB[bestBucket] / maxWeight / 255f).coerceIn(0f, 1f)
        return Color(r, g, b, 1f)
    }

    private fun queryLrcLib(url: String, durationSeconds: Int): Pair<List<LyricLine>, LyricsSource>? {
        val body = httpGet(url) ?: return null
        return runCatching {
            val array = JSONArray(body)
            var plainCandidate: List<LyricLine>? = null
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val synced = item.optString("syncedLyrics")
                if (synced.isNotBlank() && synced != "null") {
                    val lines = parseLrc(synced)
                    if (lines.isNotEmpty()) {
                        return@runCatching lines to LyricsSource.OnlineSynced
                    }
                }
                if (plainCandidate == null) {
                    val plain = item.optString("plainLyrics")
                    if (plain.isNotBlank() && plain != "null") {
                        val lines = parsePlainLyrics(plain, durationSeconds)
                        if (lines.isNotEmpty()) plainCandidate = lines
                    }
                }
            }
            plainCandidate?.let { it to LyricsSource.OnlinePlain }
        }.getOrNull()
    }

    private fun httpGet(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "MusicPrototype/0.2 (Android)")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun upgradeArtworkUrl(raw: String): String? =
        raw.takeIf { it.isNotBlank() }?.replace("100x100bb", "600x600bb")

    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")

    private fun fallbackColorArgb(seed: String): Long {
        val palette = longArrayOf(
            0xFF3A7BD5,
            0xFFB85D43,
            0xFF28968C,
            0xFF6A4FB3,
            0xFFC24A6A,
            0xFFD08338,
            0xFF2D6FA8,
            0xFF4B7F52,
        )
        return palette[abs(seed.hashCode()) % palette.size]
    }
}
