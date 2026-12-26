package com.example.music.lyrics

import com.example.music.LocalLibrary
import com.example.music.LyricLine
import com.example.music.LyricsSource
import com.example.music.MetadataRepository
import com.example.music.Song
import com.example.music.fallbackLyricsFor
import com.example.music.library.LibraryRepository
import com.example.music.parseLrc
import com.example.music.parsePlainLyrics

data class ResolvedLyrics(
    val lines: List<LyricLine>,
    val source: LyricsSource,
)

object LyricsResolver {
    suspend fun resolve(
        song: Song,
        repository: LibraryRepository,
        allowOnline: Boolean,
        offsetMs: Long,
        forceRefresh: Boolean = false,
    ): ResolvedLyrics {
        val local = LocalLibrary.readLocalLyrics(song).map { line ->
            line.copy(timeMs = (line.timeMs + offsetMs).coerceAtLeast(0L))
        }
        if (local.isNotEmpty()) {
            repository.setLyrics(song.id, local.joinToString("\n") { it.text })
            return ResolvedLyrics(local, LyricsSource.Local)
        }
        if (song.lyricsText.isNotBlank()) {
            val parsed = parseMaybeLrc(song.lyricsText, song.durationSeconds, offsetMs)
            if (parsed.isNotEmpty()) return ResolvedLyrics(parsed, LyricsSource.Embedded)
        }
        repository.findSidecarLyrics(song)?.let { raw ->
            val parsed = parseMaybeLrc(raw, song.durationSeconds, offsetMs)
            if (parsed.isNotEmpty()) {
                repository.setLyrics(song.id, raw)
                return ResolvedLyrics(parsed, LyricsSource.Sidecar)
            }
        }
        if (allowOnline) {
            val (lines, source) = MetadataRepository.fetchLyrics(
                song,
                forceRefresh = forceRefresh,
                localLyrics = emptyList(),
            )
            if (lines.isNotEmpty() && source != LyricsSource.Missing && source != LyricsSource.OfflineFallback) {
                return ResolvedLyrics(
                    lines.map { it.copy(timeMs = (it.timeMs + offsetMs).coerceAtLeast(0L)) },
                    source,
                )
            }
        }
        return ResolvedLyrics(fallbackLyricsFor(song), LyricsSource.Missing)
    }

    private fun parseMaybeLrc(raw: String, durationSeconds: Int, offsetMs: Long): List<LyricLine> {
        val lrc = parseLrc(raw, offsetMs)
        if (lrc.size >= 2) return lrc
        return parsePlainLyrics(raw, durationSeconds)
    }
}
