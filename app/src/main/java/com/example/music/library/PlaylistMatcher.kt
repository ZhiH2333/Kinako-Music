package com.example.music.library

import com.example.music.Song
import java.io.File

object PlaylistMatcher {
    fun match(entries: List<PlaylistEntry>, library: List<Song>): List<Song> {
        val byPath = library.associateBy { normalize(it.path.ifBlank { it.filePath }) }
        val byName = library.groupBy { File(it.path.ifBlank { it.filePath }.ifBlank { it.title }).name.lowercase() }
        val byTitle = library.groupBy { it.title.lowercase() }
        return entries.mapNotNull { entry ->
            val location = normalize(entry.location)
            byPath[location]
                ?: byName[File(entry.location).name.lowercase()]?.firstOrNull()
                ?: entry.title.substringAfter(" - ", entry.title).takeIf { it.isNotBlank() }
                    ?.let { byTitle[it.lowercase()]?.firstOrNull() }
        }.distinctBy { it.id }
    }

    private fun normalize(path: String): String =
        path.replace('\\', '/').substringAfter("file://").trim().lowercase()
}
