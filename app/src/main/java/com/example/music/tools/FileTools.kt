package com.example.music.tools

import com.example.music.Song
import com.example.music.library.TagReader
import com.example.music.library.AudioTags
import java.io.File

object FileTools {
    fun sanitize(name: String): String =
        name.replace(Regex("""[\\/:*?"<>|]"""), "_").trim().ifBlank { "Unknown" }

    fun organizedPath(root: File, song: Song): File {
        val artist = sanitize(song.displayAlbumArtist)
        val album = sanitize(song.album)
        val track = song.trackNumber.takeIf { it > 0 }?.toString()?.padStart(2, '0') ?: "00"
        val title = sanitize(song.title)
        val ext = song.path.substringAfterLast('.', "mp3")
        return File(File(File(root, artist), album), "$track - $title.$ext")
    }

    fun previewOrganize(root: File, songs: List<Song>): List<Pair<Song, File>> =
        songs.filter { it.path.isNotBlank() }.map { it to organizedPath(root, it) }

    fun organize(root: File, songs: List<Song>): Int {
        var moved = 0
        previewOrganize(root, songs).forEach { (song, dest) ->
            val source = File(song.path)
            if (!source.exists()) return@forEach
            dest.parentFile?.mkdirs()
            if (source.absolutePath != dest.absolutePath && source.renameTo(dest)) moved += 1
        }
        return moved
    }

    fun batchRename(songs: List<Song>, template: String): Int {
        var renamed = 0
        songs.forEach { song ->
            if (song.path.isBlank()) return@forEach
            val source = File(song.path)
            val ext = source.extension
            val name = template
                .replace("{artist}", sanitize(song.artist))
                .replace("{album}", sanitize(song.album))
                .replace("{title}", sanitize(song.title))
                .replace("{track}", song.trackNumber.toString().padStart(2, '0'))
            val dest = File(source.parentFile, "$name.$ext")
            if (source.exists() && source.renameTo(dest)) renamed += 1
        }
        return renamed
    }

    fun writeTags(song: Song): Boolean = TagReader.write(
        song.path,
        AudioTags(
            title = song.title,
            artist = song.artist,
            album = song.album,
            albumArtist = song.albumArtist,
            trackNumber = song.trackNumber,
            discNumber = song.discNumber,
            year = song.year.toIntOrNull() ?: 0,
            genre = song.genre,
            composer = song.composer,
            lyrics = song.lyricsText,
        ),
    )

    fun exportFileList(songs: List<Song>): String =
        songs.joinToString("\n") { "${it.artist} - ${it.title} | ${it.path.ifBlank { it.mediaUri }}" }

    fun exportStats(songs: List<Song>): String {
        val plays = songs.sumOf { it.playCount }
        val lossless = songs.count { it.lossless }
        return "tracks=${songs.size}\nplays=$plays\nlossless=$lossless\n"
    }

    fun deleteFiles(songs: List<Song>): Int {
        var deleted = 0
        songs.forEach { song ->
            if (song.path.isNotBlank() && File(song.path).delete()) deleted += 1
        }
        return deleted
    }
}
