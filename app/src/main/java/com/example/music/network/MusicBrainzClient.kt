package com.example.music.network

import com.example.music.Song
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

object MusicBrainzClient {
    fun lookup(song: Song): Song {
        val query = URLEncoder.encode("recording:\"${song.title}\" AND artist:\"${song.primaryArtist}\"", "UTF-8")
        val body = httpGet("https://musicbrainz.org/ws/2/recording/?query=$query&fmt=json&limit=1") ?: return song
        return runCatching {
            val rec = JSONObject(body).optJSONArray("recordings")?.optJSONObject(0) ?: return song
            val title = rec.optString("title").ifBlank { song.title }
            val artist = rec.optJSONArray("artist-credit")?.optJSONObject(0)?.optJSONObject("artist")?.optString("name")
            song.copy(title = title, artist = artist?.ifBlank { song.artist } ?: song.artist)
        }.getOrDefault(song)
    }

    private fun httpGet(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 6_000
            readTimeout = 8_000
            setRequestProperty("User-Agent", "Kinako/0.2 (local music player)")
        }
        try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}
