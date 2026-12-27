package com.example.music.network

import com.example.music.Song
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONObject

data class MusicBrainzCandidate(
    val title: String,
    val artist: String,
    val album: String,
    val year: String,
)

object MusicBrainzClient {
    fun lookup(song: Song): Song {
        val first = candidates(song).firstOrNull() ?: return song
        return song.copy(
            title = first.title.ifBlank { song.title },
            artist = first.artist.ifBlank { song.artist },
            album = first.album.ifBlank { song.album },
            year = first.year.ifBlank { song.year },
        )
    }

    fun candidates(song: Song): List<MusicBrainzCandidate> {
        val query = URLEncoder.encode("recording:\"${song.title}\" AND artist:\"${song.primaryArtist}\"", "UTF-8")
        val body = httpGet("https://musicbrainz.org/ws/2/recording/?query=$query&fmt=json&limit=5") ?: return emptyList()
        return runCatching {
            val array = JSONObject(body).optJSONArray("recordings") ?: return emptyList()
            buildList {
                for (i in 0 until array.length()) {
                    val rec = array.optJSONObject(i) ?: continue
                    val title = rec.optString("title")
                    val artist = rec.optJSONArray("artist-credit")?.optJSONObject(0)?.optJSONObject("artist")?.optString("name").orEmpty()
                    val release = rec.optJSONArray("releases")?.optJSONObject(0)
                    add(
                        MusicBrainzCandidate(
                            title = title,
                            artist = artist,
                            album = release?.optString("title").orEmpty(),
                            year = release?.optString("date")?.take(4).orEmpty(),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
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
