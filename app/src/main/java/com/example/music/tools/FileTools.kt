package com.example.music.tools

import com.example.music.Song
import com.example.music.library.AudioTags
import com.example.music.library.TagReader
import java.io.File

data class FileOpItem(
    val songId: String,
    val source: String,
    val dest: String,
    val conflict: String? = null,
)

data class FileOpPlan(
    val items: List<FileOpItem>,
    val conflicts: List<FileOpItem>,
)

data class FileOpResult(
    val succeeded: List<FileOpItem>,
    val skipped: List<FileOpItem>,
    val failed: List<Pair<FileOpItem, String>>,
    val cancelled: Boolean,
)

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

    fun planOrganize(root: File, songs: List<Song>): FileOpPlan = planMoves(
        previewOrganize(root, songs).map { (song, dest) ->
            FileOpItem(song.id, song.path, dest.absolutePath)
        },
    )

    fun planRename(songs: List<Song>, template: String): FileOpPlan = planMoves(
        songs.mapNotNull { song ->
            if (song.path.isBlank()) return@mapNotNull null
            val source = File(song.path)
            val name = template
                .replace("{artist}", sanitize(song.artist))
                .replace("{album}", sanitize(song.album))
                .replace("{title}", sanitize(song.title))
                .replace("{track}", song.trackNumber.toString().padStart(2, '0'))
            FileOpItem(song.id, song.path, File(source.parentFile, "$name.${source.extension}").absolutePath)
        },
    )

    fun planMoves(items: List<FileOpItem>): FileOpPlan {
        val seenDest = mutableSetOf<String>()
        val ready = mutableListOf<FileOpItem>()
        val conflicts = mutableListOf<FileOpItem>()
        items.forEach { item ->
            val dest = File(item.dest)
            val source = File(item.source)
            val conflict = when {
                item.source.isBlank() || !source.exists() -> "源文件不可读"
                item.source == item.dest -> "源与目标相同"
                dest.exists() -> "目标已存在"
                !seenDest.add(item.dest) -> "计划内目标重复"
                sidecarConflict(source, dest) -> "同名歌词或封面会冲突"
                else -> null
            }
            if (conflict == null) ready += item else conflicts += item.copy(conflict = conflict)
        }
        return FileOpPlan(ready, conflicts)
    }

    fun executePlan(
        plan: FileOpPlan,
        cancelled: () -> Boolean = { false },
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): FileOpResult {
        val succeeded = mutableListOf<FileOpItem>()
        val skipped = mutableListOf<FileOpItem>()
        val failed = mutableListOf<Pair<FileOpItem, String>>()
        plan.items.forEachIndexed { index, item ->
            if (cancelled()) {
                return FileOpResult(succeeded, skipped + plan.items.drop(index), failed, cancelled = true)
            }
            onProgress(index + 1, plan.items.size)
            val source = File(item.source)
            val dest = File(item.dest)
            dest.parentFile?.mkdirs()
            if (dest.exists()) {
                skipped += item.copy(conflict = "目标已存在")
            } else if (source.renameTo(dest)) {
                moveSidecars(source, dest)
                succeeded += item
            } else {
                failed += item to "移动失败"
            }
        }
        return FileOpResult(succeeded, skipped, failed, cancelled = false)
    }

    fun rollback(result: FileOpResult): FileOpResult {
        val restored = mutableListOf<FileOpItem>()
        val failed = mutableListOf<Pair<FileOpItem, String>>()
        result.succeeded.asReversed().forEach { item ->
            val current = File(item.dest)
            val original = File(item.source)
            if (current.renameTo(original)) restored += item else failed += item to "回滚失败"
        }
        return FileOpResult(restored, emptyList(), failed, cancelled = false)
    }

    fun organize(root: File, songs: List<Song>): Int =
        executePlan(planOrganize(root, songs)).succeeded.size

    fun batchRename(songs: List<Song>, template: String): Int =
        executePlan(planRename(songs, template)).succeeded.size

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

    fun hideOnly(songs: List<Song>): List<String> = songs.map { it.id }

    @Deprecated("Direct delete is disabled. Use hide or system trash after content verification.")
    fun deleteFiles(songs: List<Song>): Int = 0

    private fun sidecarConflict(source: File, dest: File): Boolean {
        val srcBase = source.absolutePath.substringBeforeLast('.')
        val dstBase = dest.absolutePath.substringBeforeLast('.')
        return listOf(".lrc", ".LRC").any { ext ->
            File(srcBase + ext).exists() && File(dstBase + ext).exists()
        }
    }

    private fun moveSidecars(source: File, dest: File) {
        val srcBase = source.absolutePath.substringBeforeLast('.')
        val dstBase = dest.absolutePath.substringBeforeLast('.')
        listOf(".lrc", ".LRC").forEach { ext ->
            val side = File(srcBase + ext)
            if (side.exists()) side.renameTo(File(dstBase + ext))
        }
    }
}
