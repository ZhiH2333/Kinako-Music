package com.example.music

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import com.example.music.shared.LyricLookupHit
import com.example.music.shared.LyricSourceJob
import com.example.music.shared.LyricsCacheCodec
import com.example.music.shared.LyricsDocument
import com.example.music.shared.LyricsFormat
import com.example.music.shared.LyricsParser
import com.example.music.shared.LyricsRace
import com.example.music.shared.TimePrecision
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class LyricsSource(val label: String) {
    None("未加载"),
    Searching("搜寻中"),
    Local("本地歌词"),
    Embedded("内嵌歌词"),
    Sidecar("外挂 LRC"),
    OnlineSynced("LRCLIB 同步歌词"),
    OnlinePlain("LRCLIB 文本歌词"),
    QqMusic("QQ 音乐"),
    Netease("网易云"),
    Missing("未找到歌词"),
    OfflineFallback("纯音乐 / 离线"),
}

fun lyricsSourceMenuLabel(source: LyricsSource): String = when (source) {
    LyricsSource.None -> "歌词来源：未加载"
    LyricsSource.Searching -> "歌词来源：搜寻中"
    LyricsSource.Missing, LyricsSource.OfflineFallback -> "未找到歌词"
    LyricsSource.Local, LyricsSource.Embedded, LyricsSource.Sidecar -> "歌词来源：本地歌词"
    else -> "歌词来源：${source.label}"
}

fun lyricsResolved(source: LyricsSource): Boolean =
    source != LyricsSource.None && source != LyricsSource.Searching

fun preferLocalLyrics(
    local: List<LyricLine>,
    cached: Pair<List<LyricLine>, LyricsSource>?,
): Pair<List<LyricLine>, LyricsSource>? {
    if (local.isNotEmpty()) return local to LyricsSource.Local
    val usable = cached?.takeIf { (lines, source) ->
        lines.isNotEmpty() && lyricsResolved(source) &&
            source != LyricsSource.Missing &&
            source != LyricsSource.OfflineFallback
    }
    return usable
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
    private val bitmapCache = LruCache<String, Bitmap>(48)
    @Volatile
    private var storageRoot: File? = null

    fun initStorage(context: Context) {
        if (storageRoot == null) {
            storageRoot = File(context.applicationContext.filesDir, "music_cache").apply { mkdirs() }
        }
    }

    suspend fun fetchLyrics(
        song: Song,
        forceRefresh: Boolean = false,
        localLyrics: List<LyricLine> = emptyList(),
    ): Pair<List<LyricLine>, LyricsSource> =
        withContext(Dispatchers.IO) {
            val cached = if (forceRefresh) null else readCachedLyrics(song.id)
            preferLocalLyrics(localLyrics, cached)?.let { ready ->
                if (localLyrics.isNotEmpty()) {
                    writeCachedLyrics(song.id, localLyrics, LyricsSource.Local)
                }
                return@withContext ready
            }

            val track = encode(song.title)
            val artist = encode(song.primaryArtist)
            val raced = LyricsRace.firstTrusted(
                jobs = listOf(
                    LyricSourceJob("lrclib", 3_500) {
                        val hit = queryLrcLib(
                            "https://lrclib.net/api/search?track_name=$track&artist_name=$artist",
                            song,
                        ) ?: queryLrcLib(
                            "https://lrclib.net/api/search?q=${encode("${song.title} ${song.primaryArtist}")}",
                            song,
                        )
                        hit?.toLookup()
                    },
                    LyricSourceJob("qq", 3_500) {
                        (queryMeting(song, server = "tencent", source = LyricsSource.QqMusic) ?: queryQqFallback(song))?.toLookup()
                    },
                    LyricSourceJob("netease", 3_500) {
                        (queryMeting(song, server = "netease", source = LyricsSource.Netease) ?: queryNeteaseFallback(song))?.toLookup()
                    },
                ),
                overallTimeoutMs = 4_000,
            )
            val chosen = raced?.let { hit ->
                val source = LyricsSource.entries.firstOrNull { it.name == hit.source || it.label == hit.source }
                    ?: sourceFromRace(hit.source)
                hit.lines to source
            }
            if (chosen != null) {
                writeCachedLyrics(song.id, chosen.first, chosen.second)
                return@withContext chosen
            }

            emptyList<LyricLine>() to LyricsSource.Missing
        }

    private fun Pair<List<LyricLine>, LyricsSource>.toLookup(): LyricLookupHit {
        val synced = first.any { line -> line.timeMs > 0L || first.size >= 2 } &&
            second != LyricsSource.OnlinePlain
        return LyricLookupHit(
            source = second.name,
            lines = first,
            rawText = first.joinToString("\n") { it.text },
            synced = synced && first.size >= 2,
            trusted = first.size >= 2 && second != LyricsSource.OnlinePlain,
        )
    }

    private fun sourceFromRace(name: String): LyricsSource = when (name) {
        "lrclib", "OnlineSynced" -> LyricsSource.OnlineSynced
        "qq", "QqMusic" -> LyricsSource.QqMusic
        "netease", "Netease" -> LyricsSource.Netease
        else -> LyricsSource.OnlineSynced
    }

    suspend fun searchLyricCandidates(song: Song): List<com.example.music.lyrics.LyricCandidate> =
        withContext(Dispatchers.IO) {
            val found = java.util.Collections.synchronizedList(mutableListOf<com.example.music.lyrics.LyricCandidate>())
            val track = encode(song.title)
            val artist = encode(song.primaryArtist)
            val lrcBody = httpGet("https://lrclib.net/api/search?track_name=$track&artist_name=$artist")
                ?: httpGet("https://lrclib.net/api/search?q=${encode("${song.title} ${song.primaryArtist}")}")
            if (lrcBody != null) {
                runCatching {
                    val array = JSONArray(lrcBody)
                    for (i in 0 until array.length()) {
                        val item = array.optJSONObject(i) ?: continue
                        val title = item.optString("trackName")
                        val itemArtist = item.optString("artistName")
                        if (title.isNotBlank() && !titleMatches(song.title, title)) continue
                        if (itemArtist.isNotBlank() && !artistMatches(song.primaryArtist, itemArtist)) continue
                        val synced = item.optString("syncedLyrics")
                        val plain = item.optString("plainLyrics")
                        val raw = when {
                            synced.isNotBlank() && synced != "null" -> synced
                            plain.isNotBlank() && plain != "null" -> plain
                            else -> continue
                        }
                        val lines = parseLrc(raw).ifEmpty { parsePlainLyrics(raw, song.durationSeconds) }
                        if (lines.size < 2) continue
                        found += com.example.music.lyrics.LyricCandidate(
                            id = "lrclib-${item.optLong("id", i.toLong())}",
                            title = title.ifBlank { song.title },
                            artist = itemArtist.ifBlank { song.artist },
                            source = if (synced.isNotBlank() && synced != "null") LyricsSource.OnlineSynced else LyricsSource.OnlinePlain,
                            synced = synced.isNotBlank() && synced != "null",
                            payload = raw,
                            lines = lines,
                        )
                    }
                }
            }
            fun addMeting(server: String, source: LyricsSource) {
                val query = encode("${song.title} ${song.primaryArtist}")
                for (node in metingNodes) {
                    val body = httpGet("$node?server=$server&type=search&id=$query") ?: continue
                    val candidates = parseMetingSearch(body) ?: continue
                    candidates.filter { artistMatches(song.primaryArtist, it.artist) && titleMatches(song.title, it.title) }
                        .forEach { candidate ->
                            found += com.example.music.lyrics.LyricCandidate(
                                id = "$server-${candidate.lrcUrl}",
                                title = candidate.title,
                                artist = candidate.artist,
                                source = source,
                                synced = true,
                                payload = candidate.lrcUrl,
                            )
                        }
                    if (candidates.isNotEmpty()) break
                }
            }
            coroutineScope {
                listOf(
                    async { addMeting("tencent", LyricsSource.QqMusic) },
                    async { addMeting("netease", LyricsSource.Netease) },
                ).awaitAll()
            }
            found.distinctBy { it.id }.sortedWith(
                compareByDescending<com.example.music.lyrics.LyricCandidate> { it.synced }
                    .thenByDescending { titleMatches(song.title, it.title) && artistMatches(song.primaryArtist, it.artist) },
            )
        }

    suspend fun loadLyricCandidate(song: Song, candidate: com.example.music.lyrics.LyricCandidate): Pair<List<LyricLine>, LyricsSource>? =
        withContext(Dispatchers.IO) {
            val lines = candidate.lines.ifEmpty {
                downloadLyricText(candidate.payload).orEmpty()
            }
            if (lines.size < 2) return@withContext null
            writeCachedLyrics(song.id, lines, candidate.source)
            lines to candidate.source
        }

    fun applyLyrics(songId: String, lines: List<LyricLine>, source: LyricsSource) {
        writeCachedLyrics(songId, lines, source)
    }

    suspend fun fetchTrackMetadata(song: Song): SongEnrichment = withContext(Dispatchers.IO) {
        val query = encode("${song.primaryArtist} ${song.title}")
        val body = httpGet("https://itunes.apple.com/search?term=$query&entity=song&limit=6")
            ?: return@withContext SongEnrichment(metadataFetched = true)

        runCatching {
            val results = JSONObject(body).optJSONArray("results")
                ?: return@withContext SongEnrichment(metadataFetched = true)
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

            if (best == null || bestScore < 10) return@withContext SongEnrichment(metadataFetched = true)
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

    suspend fun loadBitmap(url: String): Bitmap? {
        bitmapCache.get(url)?.let { return it }
        return withContext(Dispatchers.IO) {
            val diskFile = coverCacheFile(url)
            if (diskFile != null && diskFile.exists()) {
                BitmapFactory.decodeFile(diskFile.absolutePath)?.also { bmp ->
                    bitmapCache.put(url, bmp)
                    return@withContext bmp
                }
            }
            runCatching {
                val safeUrl = url.replace("http://", "https://")
                val conn = (URL(safeUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6_000
                    readTimeout = 8_000
                    setRequestProperty("User-Agent", "LocalMusic/0.4 (Android)")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val bytes = conn.inputStream.use { it.readBytes() }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
                        bitmapCache.put(url, bmp)
                        if (diskFile != null) {
                            runCatching {
                                diskFile.parentFile?.mkdirs()
                                diskFile.writeBytes(bytes)
                            }
                        }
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

    private fun queryLrcLib(url: String, song: Song): Pair<List<LyricLine>, LyricsSource>? {
        val body = httpGet(url) ?: return null
        return runCatching {
            val array = JSONArray(body)
            var plainCandidate: List<LyricLine>? = null
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val title = item.optString("trackName")
                val artist = item.optString("artistName")
                if (title.isNotBlank() && !titleMatches(song.title, title)) continue
                if (artist.isNotBlank() && !artistMatches(song.primaryArtist, artist)) continue
                val duration = item.optDouble("duration", -1.0)
                if (duration > 0 && song.durationSeconds > 0 && kotlin.math.abs(duration - song.durationSeconds) > 8) continue
                val synced = item.optString("syncedLyrics")
                if (synced.isNotBlank() && synced != "null") {
                    val lines = parseLrc(synced)
                    if (lines.size >= 2) {
                        return@runCatching lines to LyricsSource.OnlineSynced
                    }
                }
                if (plainCandidate == null) {
                    val plain = item.optString("plainLyrics")
                    if (plain.isNotBlank() && plain != "null") {
                        val lines = parsePlainLyrics(plain, song.durationSeconds)
                        if (lines.size >= 2) plainCandidate = lines
                    }
                }
            }
            plainCandidate?.let { it to LyricsSource.OnlinePlain }
        }.getOrNull()
    }

    private val metingNodes = listOf(
        "https://api.i-meto.com/meting/api",
        "https://api.qijieya.cn/meting/",
    )

    private fun queryMeting(song: Song, server: String, source: LyricsSource): Pair<List<LyricLine>, LyricsSource>? {
        val query = encode("${song.title} ${song.primaryArtist}")
        for (node in metingNodes) {
            val body = httpGet("$node?server=$server&type=search&id=$query") ?: continue
            val candidates = parseMetingSearch(body) ?: continue
            val best = bestMetingCandidate(candidates, song.title, song.primaryArtist) ?: continue
            val lines = downloadLyricText(best.lrcUrl) ?: continue
            if (lines.size >= 2) return lines to source
        }
        return null
    }

    private fun queryQqFallback(song: Song): Pair<List<LyricLine>, LyricsSource>? {
        val body = httpGet(
            "https://c.y.qq.com/splcloud/fcgi-bin/smartbox_new.fcg?key=${encode("${song.title} ${song.primaryArtist}")}&format=json",
            referer = "https://y.qq.com",
        ) ?: return null
        val candidates = runCatching {
            val songs = JSONObject(body).optJSONObject("data")?.optJSONObject("song")?.optJSONArray("itemlist")
                ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until songs.length()) {
                    val item = songs.optJSONObject(i) ?: continue
                    val mid = item.optString("mid")
                    if (mid.isBlank()) continue
                    add(MetingCandidate(item.optString("name"), item.optString("singer"), mid))
                }
            }
        }.getOrDefault(emptyList())
        val best = bestMetingCandidate(candidates, song.title, song.primaryArtist) ?: return null
        for (node in metingNodes) {
            val lines = downloadLyricText("$node?server=tencent&type=lrc&id=${best.lrcUrl}") ?: continue
            if (lines.size >= 2) return lines to LyricsSource.QqMusic
        }
        return null
    }

    private fun queryNeteaseFallback(song: Song): Pair<List<LyricLine>, LyricsSource>? {
        val body = httpGet(
            "https://music.163.com/api/cloudsearch/pc?s=${encode("${song.title} ${song.primaryArtist}")}&type=1&limit=8",
            referer = "https://music.163.com",
        ) ?: return null
        val candidates = runCatching {
            val songs = JSONObject(body).optJSONObject("result")?.optJSONArray("songs") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until songs.length()) {
                    val item = songs.optJSONObject(i) ?: continue
                    val artists = item.optJSONArray("ar") ?: item.optJSONArray("artists")
                    val artist = buildString {
                        if (artists != null) {
                            for (j in 0 until artists.length()) {
                                if (j > 0) append(" ")
                                append(artists.optJSONObject(j)?.optString("name").orEmpty())
                            }
                        }
                    }
                    add(MetingCandidate(item.optString("name"), artist, item.optLong("id").toString()))
                }
            }
        }.getOrDefault(emptyList())
        val best = bestMetingCandidate(candidates, song.title, song.primaryArtist) ?: return null
        val lyricBody = httpGet(
            "https://music.163.com/api/song/lyric?id=${best.lrcUrl}&lv=1&kv=1&tv=-1",
            referer = "https://music.163.com",
        ) ?: return null
        return runCatching {
            val obj = JSONObject(lyricBody)
            val raw = obj.optJSONObject("lrc")?.optString("lyric").orEmpty()
            val translated = parseLrc(obj.optJSONObject("tlyric")?.optString("lyric").orEmpty())
                .associate { it.timeMs to it.text }
            val lines = parseLrc(raw).map { line ->
                line.copy(translation = line.translation ?: translated[line.timeMs])
            }
            if (lines.size >= 2) lines to LyricsSource.Netease else null
        }.getOrNull()
    }

    private fun parseMetingSearch(body: String): List<MetingCandidate>? {
        val trimmed = body.trim()
        if (!trimmed.startsWith("[")) return null
        return runCatching {
            val array = JSONArray(trimmed)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val title = item.optString("title").ifBlank { item.optString("name") }
                    val artist = item.optString("author").ifBlank { item.optString("artist") }
                    val lrc = item.optString("lrc")
                    if (title.isBlank() || lrc.isBlank()) continue
                    add(MetingCandidate(title, artist, lrc))
                }
            }
        }.getOrNull()
    }

    private fun downloadLyricText(url: String): List<LyricLine>? {
        val body = httpGet(url) ?: return null
        val text = body.trim()
        if (text.isEmpty() || text.startsWith("<") || text.startsWith("{")) return null
        val synced = parseLrc(text)
        if (synced.size >= 2) return synced
        val plain = parsePlainLyrics(text, 180)
        return plain.takeIf { it.size >= 2 }
    }

    private fun coverCacheFile(url: String): File? {
        val root = storageRoot ?: return null
        return File(File(root, "covers"), "${url.hashCode().toUInt()}.img")
    }

    private fun lyricsCacheFile(songId: String): File? {
        val root = storageRoot ?: return null
        val safe = songId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(File(root, "lyrics"), "$safe.json")
    }

    fun cachedLyrics(songId: String): Pair<List<LyricLine>, LyricsSource>? = readCachedLyrics(songId)

    private fun readCachedLyrics(songId: String): Pair<List<LyricLine>, LyricsSource>? {
        val file = lyricsCacheFile(songId) ?: return null
        if (!file.exists()) return null
        val raw = file.readText(Charsets.UTF_8)
        LyricsCacheCodec.decode(raw)?.let { document ->
            val source = LyricsSource.entries.firstOrNull { it.name == document.source } ?: LyricsSource.OnlineSynced
            return document.lines to source
        }
        return runCatching {
            val obj = JSONObject(raw)
            val source = LyricsSource.entries.firstOrNull { it.name == obj.optString("source") }
                ?: LyricsSource.OnlineSynced
            val arr = obj.optJSONArray("lines") ?: return@runCatching null
            val lines = buildList {
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    add(
                        LyricLine(
                            timeMs = row.optLong("t", 0L),
                            text = row.optString("x"),
                            translation = row.optString("tr").ifBlank { null },
                        ),
                    )
                }
            }
            if (lines.isEmpty()) null else lines to source
        }.getOrNull()
    }

    private fun writeCachedLyrics(songId: String, lines: List<LyricLine>, source: LyricsSource) {
        val file = lyricsCacheFile(songId) ?: return
        runCatching {
            file.parentFile?.mkdirs()
            val document = LyricsDocument(
                rawText = lines.joinToString("\n") { it.text },
                lines = lines,
                format = if (lines.any { it.words.isNotEmpty() }) LyricsFormat.EnhancedLrc else LyricsFormat.Lrc,
                precision = if (lines.any { it.words.isNotEmpty() }) TimePrecision.Word else TimePrecision.Line,
                source = source.name,
                fingerprint = LyricsCacheCodec.fingerprint(lines.joinToString { it.text }),
            )
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(LyricsCacheCodec.encode(document), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
                tmp.delete()
            }
        }
    }

    private fun httpGet(url: String, referer: String? = null): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 3_500
            readTimeout = 4_500
            setRequestProperty("User-Agent", "Kinako/0.2 (Android; local music player)")
            setRequestProperty("Accept", "*/*")
            if (referer != null) setRequestProperty("Referer", referer)
        }
        try {
            val code = conn.responseCode
            if (code == 429) {
                val retry = conn.getHeaderField("Retry-After")?.toLongOrNull()
                if (retry != null) Thread.sleep((retry * 1000L).coerceAtMost(2_000L))
                return@runCatching null
            }
            if (code !in 200..299) return@runCatching null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun upgradeArtworkUrl(raw: String): String? =
        raw.takeIf { it.isNotBlank() }?.replace("100x100bb", "600x600bb")

    private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8")

}
