package com.example.music

import android.content.Context
import com.example.music.providers.NcsBookmark
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object NcsBookmarkStore {
    fun load(context: Context): List<NcsBookmark> {
        val file = File(context.filesDir, "ncs-bookmarks.json")
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText())
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        NcsBookmark(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            url = obj.optString("url"),
                            localTrackId = obj.optString("localTrackId").ifBlank { null },
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, bookmarks: List<NcsBookmark>) {
        val array = JSONArray()
        bookmarks.forEach { bookmark ->
            array.put(
                JSONObject()
                    .put("id", bookmark.id)
                    .put("title", bookmark.title)
                    .put("url", bookmark.url)
                    .put("localTrackId", bookmark.localTrackId ?: ""),
            )
        }
        File(context.filesDir, "ncs-bookmarks.json").writeText(array.toString())
    }
}

object RecommendRejectStore {
    fun load(context: Context): Set<String> {
        val file = File(context.filesDir, "recommend-rejected.txt")
        if (!file.exists()) return emptySet()
        return file.readLines().filter { it.isNotBlank() }.toSet()
    }

    fun save(context: Context, ids: Set<String>) {
        File(context.filesDir, "recommend-rejected.txt").writeText(ids.joinToString("\n"))
    }
}
