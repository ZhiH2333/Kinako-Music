package com.example.music.lyrics

import com.example.music.shared.LyricsCacheCodec
import com.example.music.shared.LyricsDocument
import java.io.File

class LyricsDiskStore(private val root: File) {
    fun read(songId: String): LyricsDocument? {
        val file = fileFor(songId)
        if (!file.exists()) return null
        return LyricsCacheCodec.decode(file.readText(Charsets.UTF_8))
    }

    fun write(songId: String, document: LyricsDocument) {
        val file = fileFor(songId)
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(LyricsCacheCodec.encode(document), Charsets.UTF_8)
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText(Charsets.UTF_8), Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun fingerprint(songId: String): String? = read(songId)?.fingerprint

    private fun fileFor(songId: String): File {
        val safe = songId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(File(root, "lyrics"), "$safe.json")
    }
}
