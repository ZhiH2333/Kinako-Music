package com.example.music.library

import com.example.music.Song
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

data class DuplicateCandidate(
    val song: Song,
    val contentHash: String?,
    val readable: Boolean,
    val cueShared: Boolean,
    val keep: Boolean,
)

data class DuplicateGroupPlan(
    val key: String,
    val keep: DuplicateCandidate,
    val extras: List<DuplicateCandidate>,
)

object DuplicateGuard {
    fun candidateGroups(songs: List<Song>): List<List<Song>> =
        songs.filter { !it.missing }
            .groupBy { DuplicateDetector.key(it) }
            .values
            .filter { group -> group.map { pathKey(it) }.distinct().size > 1 }

    fun plan(
        songs: List<Song>,
        hashOf: (Song) -> String? = { contentHash(it) },
    ): List<DuplicateGroupPlan> = candidateGroups(songs).mapNotNull { group ->
        val inspected = group.map { song ->
            val hash = hashOf(song)
            DuplicateCandidate(
                song = song,
                contentHash = hash,
                readable = hash != null,
                cueShared = song.cueStartMs > 0L || song.cueEndMs > 0L,
                keep = false,
            )
        }
        val verified = inspected.filter { it.readable && !it.cueShared }
            .groupBy { it.contentHash }
            .values
            .filter { it.size > 1 }
        verified.firstOrNull()?.let { same ->
            val keepSong = same.first()
            DuplicateGroupPlan(
                key = DuplicateDetector.key(keepSong.song),
                keep = keepSong.copy(keep = true),
                extras = same.drop(1),
            )
        }
    }

    fun contentHash(song: Song): String? {
        val path = song.path.ifBlank { song.filePath }
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.isFile || !file.canRead()) return null
        return runCatching { file.inputStream().use(::sha256) }.getOrNull()
    }

    fun sha256(stream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun pathKey(song: Song): String =
        song.path.ifBlank { song.filePath }.ifBlank { song.mediaUri }.ifBlank { song.id }
}
