package com.example.music.network

import com.example.music.data.TrackEntity
import com.example.music.library.LibraryScanner
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import org.json.JSONObject

object RemoteSources {
    fun scanFtp(root: String, user: String, password: String, libraryId: String): List<TrackEntity> {
        val url = URL(root)
        val conn = url.openConnection() as java.net.URLConnection
        if (user.isNotBlank()) {
            val token = android.util.Base64.encodeToString("$user:$password".toByteArray(), android.util.Base64.NO_WRAP)
            conn.setRequestProperty("Authorization", "Basic $token")
        }
        val listing = conn.getInputStream().bufferedReader().readLines()
        return listing.mapNotNull { line ->
            val name = line.trim().substringAfterLast(' ')
            if (!LibraryScanner.isAudioName(name)) return@mapNotNull null
            val href = root.trimEnd('/') + "/" + name
            TrackEntity(
                id = "$libraryId-$href",
                uri = href,
                path = href,
                title = name.substringBeforeLast('.'),
                artist = "FTP",
                album = "FTP",
                libraryId = libraryId,
                mimeType = "audio/*",
            )
        }
    }

    fun scanSubsonic(base: String, user: String, password: String, libraryId: String): List<TrackEntity> {
        if (user.isBlank() || password.isBlank()) return emptyList()
        val salt = "kinako"
        val token = md5(password + salt)
        val endpoint = base.trimEnd('/') +
            "/rest/getAlbumList2.view?u=${enc(user)}&t=$token&s=$salt&v=1.16.1&c=Kinako&f=json&type=newest&size=50"
        val body = httpGet(endpoint) ?: return emptyList()
        val albums = JSONObject(body).optJSONObject("subsonic-response")?.optJSONObject("albumList2")?.optJSONArray("album")
            ?: return emptyList()
        val tracks = mutableListOf<TrackEntity>()
        for (i in 0 until albums.length()) {
            val album = albums.optJSONObject(i) ?: continue
            val albumId = album.optString("id")
            val albumBody = httpGet(
                base.trimEnd('/') + "/rest/getAlbum.view?u=${enc(user)}&t=$token&s=$salt&v=1.16.1&c=Kinako&f=json&id=$albumId",
            ) ?: continue
            val songs = JSONObject(albumBody).optJSONObject("subsonic-response")?.optJSONObject("album")?.optJSONArray("song")
                ?: continue
            for (j in 0 until songs.length()) {
                val song = songs.optJSONObject(j) ?: continue
                val id = song.optString("id")
                val stream = base.trimEnd('/') +
                    "/rest/stream.view?u=${enc(user)}&t=$token&s=$salt&v=1.16.1&c=Kinako&id=$id"
                tracks += TrackEntity(
                    id = "$libraryId-$id",
                    uri = stream,
                    path = stream,
                    title = song.optString("title").ifBlank { id },
                    artist = song.optString("artist").ifBlank { "未知艺人" },
                    album = song.optString("album").ifBlank { "Subsonic" },
                    durationMs = song.optLong("duration") * 1000L,
                    libraryId = libraryId,
                    mimeType = song.optString("contentType").ifBlank { "audio/*" },
                )
            }
        }
        return tracks
    }

    fun radioTrack(url: String, title: String): TrackEntity = TrackEntity(
        id = "radio-$url",
        uri = url,
        path = url,
        title = title.ifBlank { url },
        artist = "网络电台",
        album = "电台",
        libraryId = "radio",
        mimeType = "audio/*",
        durationMs = 0L,
    )

    fun parsePodcast(feedUrl: String, libraryId: String = "podcast"): List<TrackEntity> {
        val body = httpGet(feedUrl) ?: return emptyList()
        return Regex("""<item>(.*?)</item>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .findAll(body)
            .mapNotNull { match ->
                val item = match.groupValues[1]
                val title = Regex("""<title>(.*?)</title>""", RegexOption.IGNORE_CASE).find(item)?.groupValues?.get(1)
                    ?.replace("<![CDATA[", "")?.replace("]]>", "").orEmpty()
                val enclosure = Regex("""<enclosure[^>]*url=["'](.*?)["']""", RegexOption.IGNORE_CASE)
                    .find(item)?.groupValues?.get(1).orEmpty()
                if (enclosure.isBlank()) return@mapNotNull null
                TrackEntity(
                    id = "$libraryId-$enclosure",
                    uri = enclosure,
                    path = enclosure,
                    title = title.ifBlank { enclosure.substringAfterLast('/') },
                    artist = "播客",
                    album = "播客",
                    libraryId = libraryId,
                    mimeType = "audio/*",
                )
            }.toList()
    }

    private fun httpGet(url: String): String? = runCatching {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 6_000
        conn.readTimeout = 8_000
        conn.inputStream.bufferedReader().use { it.readText() }
    }.getOrNull()

    private fun md5(value: String): String =
        MessageDigest.getInstance("MD5").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

    private fun enc(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")
}
