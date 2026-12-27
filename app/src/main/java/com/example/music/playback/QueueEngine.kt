package com.example.music.playback

import com.example.music.RepeatMode
import java.util.UUID
import kotlin.random.Random

data class QueueEntry(
    val entryId: String,
    val trackId: String,
)

data class QueueSnapshot(
    val entries: List<QueueEntry> = emptyList(),
    val originalIds: List<String> = emptyList(),
    val playIds: List<String> = emptyList(),
    val currentEntryId: String? = null,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.All,
    val version: Long = 0L,
) {
    val trackIds: List<String>
        get() = originalIds.mapNotNull { id -> entry(id)?.trackId }

    val index: Int
        get() {
            val at = playIds.indexOf(currentEntryId)
            return if (at < 0) 0 else at
        }

    val currentId: String?
        get() = currentEntryId?.let { entry(it)?.trackId }

    val shuffleOrder: List<Int>
        get() = if (!shuffleEnabled) {
            emptyList()
        } else {
            playIds.map { id -> originalIds.indexOf(id) }.filter { it >= 0 }
        }

    fun entry(entryId: String): QueueEntry? = entries.firstOrNull { it.entryId == entryId }

    fun playIndex(): Int = index

    fun visibleEntries(): List<QueueEntry> = playIds.mapNotNull(::entry)

    companion object {
        fun fromLegacy(
            trackIds: List<String>,
            startIndex: Int,
            mode: RepeatMode,
            shuffleOrder: List<Int> = emptyList(),
            entryIds: List<String> = emptyList(),
        ): QueueSnapshot = QueueEngine.replace(
            trackIds = trackIds,
            startIndex = startIndex,
            mode = mode,
            entryIds = entryIds,
            shuffleOrder = shuffleOrder,
        )
    }
}

object QueueEngine {
    fun newEntryId(): String = UUID.randomUUID().toString()

    fun replace(
        trackIds: List<String>,
        startIndex: Int,
        mode: RepeatMode,
        random: Random = Random.Default,
        entryIds: List<String> = emptyList(),
        shuffleOrder: List<Int> = emptyList(),
    ): QueueSnapshot {
        if (trackIds.isEmpty()) {
            return QueueSnapshot(repeatMode = normalizedRepeat(mode), shuffleEnabled = mode == RepeatMode.Shuffle)
        }
        val entries = trackIds.mapIndexed { index, trackId ->
            QueueEntry(entryIds.getOrNull(index) ?: newEntryId(), trackId)
        }
        val original = entries.map { it.entryId }
        val start = startIndex.coerceIn(entries.indices)
        val shuffle = mode == RepeatMode.Shuffle
        val play = when {
            shuffle && shuffleOrder.size == entries.size && shuffleOrder.toSet() == entries.indices.toSet() ->
                shuffleOrder.map { original[it] }
            shuffle -> shuffledIds(original, original[start], random)
            else -> original
        }
        val current = if (shuffle) play.first() else original[start]
        return QueueSnapshot(
            entries = entries,
            originalIds = original,
            playIds = play,
            currentEntryId = current,
            shuffleEnabled = shuffle,
            repeatMode = normalizedRepeat(mode),
            version = 1L,
        )
    }

    fun playNext(state: QueueSnapshot, trackId: String, entryId: String = newEntryId()): QueueSnapshot {
        if (state.entries.isEmpty()) {
            return replace(listOf(trackId), 0, displayMode(state), entryIds = listOf(entryId))
        }
        val entry = QueueEntry(entryId, trackId)
        val current = state.currentEntryId
        val playAt = state.playIds.indexOf(current).let { if (it < 0) 0 else it + 1 }
        val originalAt = state.originalIds.indexOf(current).let { if (it < 0) state.originalIds.size else it + 1 }
        return state.copy(
            entries = state.entries + entry,
            originalIds = state.originalIds.toMutableList().also { it.add(originalAt.coerceIn(0, it.size), entryId) },
            playIds = state.playIds.toMutableList().also { it.add(playAt.coerceIn(0, it.size), entryId) },
            version = state.version + 1,
        )
    }

    fun append(state: QueueSnapshot, trackId: String, entryId: String = newEntryId()): QueueSnapshot {
        val entry = QueueEntry(entryId, trackId)
        if (state.entries.isEmpty()) {
            return replace(listOf(trackId), 0, displayMode(state), entryIds = listOf(entryId))
        }
        return state.copy(
            entries = state.entries + entry,
            originalIds = state.originalIds + entryId,
            playIds = state.playIds + entryId,
            version = state.version + 1,
        )
    }

    fun appendAll(state: QueueSnapshot, trackIds: List<String>): QueueSnapshot =
        trackIds.fold(state) { acc, id -> append(acc, id) }

    fun insert(state: QueueSnapshot, trackId: String, at: Int, entryId: String = newEntryId()): QueueSnapshot {
        val entry = QueueEntry(entryId, trackId)
        val playAt = at.coerceIn(0, state.playIds.size)
        val originalAt = if (state.shuffleEnabled) state.originalIds.size else playAt
        return state.copy(
            entries = state.entries + entry,
            originalIds = state.originalIds.toMutableList().also { it.add(originalAt.coerceIn(0, it.size), entryId) },
            playIds = state.playIds.toMutableList().also { it.add(playAt, entryId) },
            currentEntryId = state.currentEntryId ?: entryId,
            version = state.version + 1,
        )
    }

    fun move(state: QueueSnapshot, from: Int, to: Int): QueueSnapshot {
        if (from !in state.playIds.indices) return state
        val play = state.playIds.toMutableList()
        val item = play.removeAt(from)
        val dest = to.coerceIn(0, play.size)
        play.add(dest, item)
        val original = if (state.shuffleEnabled) {
            state.originalIds
        } else {
            play
        }
        return state.copy(originalIds = original, playIds = play, version = state.version + 1)
    }

    fun removeAt(state: QueueSnapshot, at: Int): QueueSnapshot {
        val entryId = state.playIds.getOrNull(at) ?: return state
        return removeEntry(state, entryId)
    }

    fun removeEntry(state: QueueSnapshot, entryId: String): QueueSnapshot {
        if (state.entry(entryId) == null) return state
        val playIndex = state.playIds.indexOf(entryId)
        val nextCurrent = when {
            state.currentEntryId != entryId -> state.currentEntryId
            else -> state.playIds.getOrNull(playIndex + 1) ?: state.playIds.getOrNull(playIndex - 1)
        }
        val entries = state.entries.filterNot { it.entryId == entryId }
        if (entries.isEmpty()) {
            return QueueSnapshot(
                shuffleEnabled = state.shuffleEnabled,
                repeatMode = state.repeatMode,
                version = state.version + 1,
            )
        }
        return state.copy(
            entries = entries,
            originalIds = state.originalIds.filterNot { it == entryId },
            playIds = state.playIds.filterNot { it == entryId },
            currentEntryId = nextCurrent?.takeIf { id -> entries.any { it.entryId == id } } ?: entries.first().entryId,
            version = state.version + 1,
        )
    }

    fun select(state: QueueSnapshot, trackId: String): QueueSnapshot {
        val entryId = state.playIds.firstOrNull { state.entry(it)?.trackId == trackId } ?: return state
        return selectEntry(state, entryId)
    }

    fun selectEntry(state: QueueSnapshot, entryId: String): QueueSnapshot {
        if (state.entry(entryId) == null) return state
        return state.copy(currentEntryId = entryId, version = state.version + 1)
    }

    fun setMode(state: QueueSnapshot, mode: RepeatMode, random: Random = Random.Default): QueueSnapshot {
        val shuffle = mode == RepeatMode.Shuffle
        if (shuffle == state.shuffleEnabled && normalizedRepeat(mode) == state.repeatMode && mode != RepeatMode.Shuffle) {
            return state
        }
        return setShuffle(state, shuffle, random).copy(repeatMode = normalizedRepeat(mode), version = state.version + 1)
    }

    fun setShuffle(state: QueueSnapshot, enabled: Boolean, random: Random = Random.Default): QueueSnapshot {
        if (enabled == state.shuffleEnabled) return state
        val current = state.currentEntryId
        val play = if (enabled) {
            shuffledIds(state.originalIds, current, random)
        } else {
            state.originalIds
        }
        return state.copy(
            playIds = play,
            shuffleEnabled = enabled,
            currentEntryId = current?.takeIf { it in play } ?: play.firstOrNull(),
            version = state.version + 1,
        )
    }

    fun setRepeat(state: QueueSnapshot, mode: RepeatMode): QueueSnapshot {
        val repeat = if (mode == RepeatMode.Shuffle) RepeatMode.All else mode
        if (repeat == state.repeatMode) return state
        return state.copy(repeatMode = repeat, version = state.version + 1)
    }

    fun next(state: QueueSnapshot, ended: Boolean = false): QueueSnapshot {
        if (state.playIds.isEmpty()) return state
        if (ended && state.repeatMode == RepeatMode.One) return state
        val at = state.index
        val last = state.playIds.lastIndex
        return when {
            state.repeatMode == RepeatMode.Sequential && at >= last -> state
            else -> {
                val nextId = state.playIds[(at + 1).mod(state.playIds.size)]
                state.copy(currentEntryId = nextId, version = state.version + 1)
            }
        }
    }

    fun previous(state: QueueSnapshot): QueueSnapshot {
        if (state.playIds.isEmpty()) return state
        val prevId = state.playIds[(state.index - 1).mod(state.playIds.size)]
        return state.copy(currentEntryId = prevId, version = state.version + 1)
    }

    fun orderedIds(state: QueueSnapshot): List<String> =
        state.playIds.mapNotNull { state.entry(it)?.trackId }

    fun orderedEntryIds(state: QueueSnapshot): List<String> = state.playIds

    fun displayMode(state: QueueSnapshot): RepeatMode =
        if (state.shuffleEnabled) RepeatMode.Shuffle else state.repeatMode

    fun restore(
        entries: List<QueueEntry>,
        originalIds: List<String>,
        playIds: List<String>,
        currentEntryId: String?,
        shuffleEnabled: Boolean,
        repeatMode: RepeatMode,
        version: Long = 1L,
    ): QueueSnapshot {
        val known = entries.map { it.entryId }.toSet()
        val original = originalIds.filter { it in known }.ifEmpty { entries.map { it.entryId } }
        val play = playIds.filter { it in known }.ifEmpty { original }
        val current = currentEntryId?.takeIf { it in play } ?: play.firstOrNull()
        return QueueSnapshot(
            entries = entries.filter { it.entryId in original.toSet() },
            originalIds = original,
            playIds = play,
            currentEntryId = current,
            shuffleEnabled = shuffleEnabled,
            repeatMode = if (repeatMode == RepeatMode.Shuffle) RepeatMode.All else repeatMode,
            version = version,
        )
    }

    private fun shuffledIds(ids: List<String>, current: String?, random: Random): List<String> {
        if (ids.isEmpty()) return emptyList()
        val head = current?.takeIf { it in ids } ?: ids.first()
        return listOf(head) + ids.filter { it != head }.shuffled(random)
    }

    private fun normalizedRepeat(mode: RepeatMode): RepeatMode =
        if (mode == RepeatMode.Shuffle) RepeatMode.All else mode
}
