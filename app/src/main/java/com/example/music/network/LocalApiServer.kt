package com.example.music.network

import android.content.Context
import com.example.music.MusicApplication
import fi.iki.elonen.NanoHTTPD
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

class LocalApiServer(
    private val context: Context,
    lan: Boolean,
    private val token: String,
) : NanoHTTPD(if (lan) "0.0.0.0" else "127.0.0.1", 17890) {
    override fun serve(session: IHTTPSession): Response {
        if (token.isBlank()) {
            return json(Response.Status.UNAUTHORIZED, JSONObject().put("error", "token required"))
        }
        val provided = session.headers["x-kinako-token"] ?: session.parameters["token"]?.firstOrNull()
        if (provided != token) {
            return json(Response.Status.UNAUTHORIZED, JSONObject().put("error", "unauthorized"))
        }
        val app = context.applicationContext as MusicApplication
        return when (session.uri) {
            "/status" -> json(
                Response.Status.OK,
                JSONObject().put("ok", true).put("tracks", runBlocking { app.repository.allSongs().size }),
            )
            "/library" -> {
                val songs = runBlocking { app.repository.allSongs() }
                val arr = JSONArray()
                songs.take(500).forEach { song ->
                    arr.put(
                        JSONObject()
                            .put("id", song.id)
                            .put("title", song.title)
                            .put("artist", song.artist)
                            .put("album", song.album),
                    )
                }
                json(Response.Status.OK, JSONObject().put("tracks", arr))
            }
            "/search" -> {
                val q = session.parameters["q"]?.firstOrNull().orEmpty()
                val songs = runBlocking { app.repository.search(q) }
                val arr = JSONArray()
                songs.take(200).forEach { song ->
                    arr.put(JSONObject().put("id", song.id).put("title", song.title).put("artist", song.artist))
                }
                json(Response.Status.OK, JSONObject().put("tracks", arr))
            }
            else -> json(Response.Status.NOT_FOUND, JSONObject().put("error", "not found"))
        }
    }

    private fun json(status: Response.Status, body: JSONObject): Response =
        newFixedLengthResponse(status, "application/json", body.toString())
}
