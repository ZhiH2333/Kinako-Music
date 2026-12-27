package com.example.music.lyrics

import com.example.music.LocalLibrary
import com.example.music.LyricsSource
import com.example.music.MetadataRepository
import com.example.music.Song
import com.example.music.shared.LyricsCacheCodec
import com.example.music.shared.LyricsDocument
import com.example.music.shared.LyricsFormat
import com.example.music.shared.LyricsParser
import com.example.music.shared.LyricsTimeline
import com.example.music.shared.TimePrecision
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class LyricsUiState(
    val songId: String,
    val document: LyricsDocument?,
    val source: LyricsSource,
    val generation: Long,
    val locked: Boolean = false,
    val error: String? = null,
    val searching: Boolean = false,
)

object LyricsStore {
    @Volatile
    var current: LyricsUiState? = null
        private set

    fun publish(state: LyricsUiState) {
        current = state
    }
}

class LyricsCoordinator(
    private val disk: LyricsDiskStore,
    private val scope: CoroutineScope,
) {
    private val mutex = Mutex()
    private val inflight = ConcurrentHashMap<String, Job>()
    @Volatile
    private var generation: Long = 0L
    private val lockedIds = ConcurrentHashMap.newKeySet<String>()
    private val memory = ConcurrentHashMap<String, LyricsDocument>()

    fun lock(songId: String) {
        lockedIds += songId
    }

    fun unlock(songId: String) {
        lockedIds -= songId
    }

    fun isLocked(songId: String): Boolean = songId in lockedIds

    suspend fun load(
        song: Song,
        allowOnline: Boolean,
        forceRefresh: Boolean = false,
        dataSaver: Boolean = false,
        nextSong: Song? = null,
    ): LyricsUiState {
        val gen = mutex.withLock {
            generation += 1
            generation
        }
        inflight[song.id]?.cancel()
        val local = withContext(Dispatchers.IO) { readLocal(song) }
        if (local != null && !forceRefresh) {
            val state = LyricsUiState(song.id, local, sourceOf(local), gen, locked = isLocked(song.id))
            publishIfCurrent(song.id, gen, state)
            memory[song.id] = local
            maybePrefetch(nextSong, allowOnline, dataSaver)
            return state
        }
        val cached = if (forceRefresh) null else withContext(Dispatchers.IO) { disk.read(song.id) }
        if (cached != null && !forceRefresh) {
            val state = LyricsUiState(song.id, cached, sourceOf(cached), gen, locked = isLocked(song.id), searching = allowOnline)
            publishIfCurrent(song.id, gen, state)
            memory[song.id] = cached
            if (allowOnline && !isLocked(song.id)) {
                inflight[song.id] = scope.launch { refreshOnline(song, gen, cached) }
            }
            maybePrefetch(nextSong, allowOnline, dataSaver)
            return state
        }
        if (!allowOnline) {
            val missing = LyricsUiState(song.id, local, if (local == null) LyricsSource.Missing else sourceOf(local), gen)
            publishIfCurrent(song.id, gen, missing)
            return missing
        }
        val searching = LyricsUiState(song.id, cached ?: local, LyricsSource.Searching, gen, searching = true)
        publishIfCurrent(song.id, gen, searching)
        return try {
            val online = MetadataRepository.fetchLyrics(song, forceRefresh = true, localLyrics = emptyList())
            if (online.first.isEmpty() || online.second == LyricsSource.Missing) {
                val miss = LyricsUiState(song.id, local, LyricsSource.Missing, gen, error = "未找到歌词")
                publishIfCurrent(song.id, gen, miss)
                miss
            } else {
                val document = documentFromLines(song, online.first, online.second)
                withContext(Dispatchers.IO) { disk.write(song.id, document) }
                memory[song.id] = document
                val ready = LyricsUiState(song.id, document, online.second, gen)
                publishIfCurrent(song.id, gen, ready)
                maybePrefetch(nextSong, allowOnline, dataSaver)
                ready
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            val failed = LyricsUiState(song.id, local ?: cached, LyricsSource.Missing, gen, error = error.message ?: "歌词搜索失败")
            publishIfCurrent(song.id, gen, failed)
            failed
        }
    }

    suspend fun applyManual(song: Song, document: LyricsDocument, source: LyricsSource): LyricsUiState {
        lock(song.id)
        withContext(Dispatchers.IO) { disk.write(song.id, document) }
        memory[song.id] = document
        val gen = mutex.withLock { generation += 1; generation }
        val state = LyricsUiState(song.id, document, source, gen, locked = true)
        LyricsStore.publish(state)
        return state
    }

    fun documentFor(songId: String): LyricsDocument? = memory[songId] ?: disk.read(songId)

    fun activeLine(song: Song, positionMs: Long, globalOffsetMs: Long): String {
        val document = documentFor(song.id) ?: return ""
        val index = LyricsTimeline.activeIndex(document.lines, positionMs, globalOffsetMs, song.lyricsOffsetMs)
        return document.lines.getOrNull(index)?.text.orEmpty()
    }

    private suspend fun refreshOnline(song: Song, gen: Long, cached: LyricsDocument) {
        if (isLocked(song.id)) return
        val online = MetadataRepository.fetchLyrics(song, forceRefresh = true, localLyrics = emptyList())
        if (online.first.isEmpty()) return
        val document = documentFromLines(song, online.first, online.second)
        if (document.fingerprint == cached.fingerprint) return
        withContext(Dispatchers.IO) { disk.write(song.id, document) }
        memory[song.id] = document
        publishIfCurrent(song.id, gen, LyricsUiState(song.id, document, online.second, gen))
    }

    private fun maybePrefetch(nextSong: Song?, allowOnline: Boolean, dataSaver: Boolean) {
        if (nextSong == null || !allowOnline || dataSaver) return
        scope.launch {
            runCatching { load(nextSong, allowOnline = true, forceRefresh = false, dataSaver = true, nextSong = null) }
        }
    }

    private fun publishIfCurrent(songId: String, gen: Long, state: LyricsUiState) {
        val current = LyricsStore.current
        if (current != null && current.generation > gen) return
        if (current != null && current.songId != songId && current.generation >= gen) return
        LyricsStore.publish(state)
    }

    private suspend fun readLocal(song: Song): LyricsDocument? {
        val path = song.filePath.ifBlank { song.path }
        val audio = path.takeIf { it.isNotBlank() }?.let { File(it) }
        if (audio != null) {
            val sibling = listOf(
                File(audio.parentFile, audio.nameWithoutExtension + ".lrc"),
                File(audio.parentFile, audio.nameWithoutExtension + ".LRC"),
            ).firstOrNull { it.isFile }
            if (sibling != null) {
                val raw = sibling.readText()
                val parsed = LyricsParser.parse(raw, song.durationSeconds)
                if (parsed.lines.isNotEmpty()) {
                    return parsed.copy(
                        source = "sidecar",
                        fingerprint = LyricsCacheCodec.fingerprint(raw, sibling.lastModified()),
                    )
                }
            }
        }
        val localLines = LocalLibrary.readLocalLyrics(song)
        if (localLines.isEmpty()) return null
        val raw = song.lyricsText.ifBlank { localLines.joinToString("\n") { it.text } }
        return LyricsDocument(
            rawText = raw,
            lines = localLines,
            format = if (localLines.any { it.words.isNotEmpty() }) LyricsFormat.EnhancedLrc else LyricsFormat.Lrc,
            precision = if (localLines.any { it.words.isNotEmpty() }) TimePrecision.Word else TimePrecision.Line,
            source = if (song.lyricsText.isNotBlank()) "embedded" else "local",
            fingerprint = LyricsCacheCodec.fingerprint(raw),
        )
    }

    private fun documentFromLines(song: Song, lines: List<com.example.music.LyricLine>, source: LyricsSource): LyricsDocument {
        val raw = lines.joinToString("\n") { line ->
            val total = line.timeMs
            val m = total / 60_000
            val s = (total % 60_000) / 1000
            val cs = (total % 1000) / 10
            "[%02d:%02d.%02d]%s".format(m, s, cs, line.text)
        }
        return LyricsDocument(
            rawText = raw,
            lines = lines,
            format = if (lines.any { it.words.isNotEmpty() }) LyricsFormat.EnhancedLrc else LyricsFormat.Lrc,
            precision = if (lines.any { it.words.isNotEmpty() }) TimePrecision.Word else TimePrecision.Line,
            source = source.name,
            fingerprint = LyricsCacheCodec.fingerprint(raw + song.id),
        )
    }

    private fun sourceOf(document: LyricsDocument): LyricsSource = when (document.source) {
        "sidecar" -> LyricsSource.Sidecar
        "embedded" -> LyricsSource.Embedded
        "local" -> LyricsSource.Local
        else -> LyricsSource.entries.firstOrNull { it.name == document.source } ?: LyricsSource.Local
    }
}
