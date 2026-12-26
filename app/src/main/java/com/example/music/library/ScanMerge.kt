package com.example.music.library

import com.example.music.data.TrackEntity

object ScanMerge {
    fun merge(existing: TrackEntity?, scanned: TrackEntity): TrackEntity {
        if (existing == null) return scanned.copy(missing = false)
        return scanned.copy(
            favorite = existing.favorite,
            rating = existing.rating,
            playCount = existing.playCount,
            lastPlayedAt = existing.lastPlayedAt,
            lyrics = scanned.lyrics.ifBlank { existing.lyrics },
            replayGainTrack = scanned.replayGainTrack ?: existing.replayGainTrack,
            replayGainAlbum = scanned.replayGainAlbum ?: existing.replayGainAlbum,
            artworkUri = existing.artworkUri ?: scanned.artworkUri,
            lyricsOffsetMs = existing.lyricsOffsetMs,
            missing = false,
        )
    }
}

object MediaPath {
    fun resolve(
        data: String?,
        relativePath: String?,
        displayName: String?,
        storageRoot: String,
    ): String {
        if (!data.isNullOrBlank()) return data
        val name = displayName?.trim().orEmpty()
        if (name.isBlank()) return ""
        val relative = relativePath.orEmpty().trim().trim('/')
        val root = storageRoot.trimEnd('/')
        return if (relative.isBlank()) "$root/$name" else "$root/$relative/$name"
    }

    fun folderOf(path: String, relativePath: String?): String {
        if (path.isNotBlank()) {
            val slash = path.lastIndexOf('/')
            if (slash > 0) return path.substring(0, slash)
        }
        return relativePath.orEmpty().trim().trimEnd('/')
    }
}

object PlayCountGate {
    fun shouldCount(alreadyCountedId: String?, trackId: String, positionMs: Long, ended: Boolean): Boolean {
        if (alreadyCountedId == trackId) return false
        return ended || positionMs > 15_000L
    }
}
