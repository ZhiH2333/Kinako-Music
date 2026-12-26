package com.example.music.playback

import com.example.music.RepeatMode
import kotlin.random.Random

data class QueueSnapshot(
    val trackIds: List<String> = emptyList(),
    val index: Int = 0,
    val repeatMode: RepeatMode = RepeatMode.All,
    val shuffleOrder: List<Int> = emptyList(),
) {
    val currentId: String?
        get() = trackIds.getOrNull(playIndex())

    fun playIndex(): Int {
        if (trackIds.isEmpty()) return 0
        return if (repeatMode == RepeatMode.Shuffle && shuffleOrder.size == trackIds.size) {
            shuffleOrder.getOrElse(index) { 0 }.coerceIn(trackIds.indices)
        } else {
            index.coerceIn(trackIds.indices)
        }
    }
}

object QueueEngine {
    fun replace(trackIds: List<String>, startIndex: Int, mode: RepeatMode, random: Random = Random.Default): QueueSnapshot {
        val ids = trackIds.distinctPreservingOrder()
        val safeStart = if (ids.isEmpty()) 0 else startIndex.coerceIn(ids.indices)
        val shuffle = if (mode == RepeatMode.Shuffle) shuffledOrder(ids.size, safeStart, random) else emptyList()
        val logicalIndex = if (mode == RepeatMode.Shuffle) 0 else safeStart
        return QueueSnapshot(ids, logicalIndex, mode, shuffle)
    }

    fun playNext(state: QueueSnapshot, trackId: String): QueueSnapshot {
        if (state.trackIds.isEmpty()) return replace(listOf(trackId), 0, state.repeatMode)
        val previousOrder = orderedIds(state)
        val ids = state.trackIds.toMutableList()
        val insertAt = (state.playIndex() + 1).coerceAtMost(ids.size)
        ids.add(insertAt, trackId)
        return reindex(state.copy(trackIds = ids), keepCurrentId = state.currentId, previousOrder = previousOrder)
    }

    fun append(state: QueueSnapshot, trackId: String): QueueSnapshot {
        if (trackId in state.trackIds) return state
        return reindex(
            state.copy(trackIds = state.trackIds + trackId),
            keepCurrentId = state.currentId,
            previousOrder = orderedIds(state),
        )
    }

    fun insert(state: QueueSnapshot, trackId: String, at: Int): QueueSnapshot {
        val ids = state.trackIds.toMutableList()
        ids.add(at.coerceIn(0, ids.size), trackId)
        return reindex(state.copy(trackIds = ids), keepCurrentId = state.currentId, previousOrder = orderedIds(state))
    }

    fun move(state: QueueSnapshot, from: Int, to: Int): QueueSnapshot {
        if (from !in state.trackIds.indices) return state
        val ids = state.trackIds.toMutableList()
        val item = ids.removeAt(from)
        ids.add(to.coerceIn(0, ids.size), item)
        return reindex(state.copy(trackIds = ids), keepCurrentId = state.currentId, previousOrder = orderedIds(state))
    }

    fun removeAt(state: QueueSnapshot, at: Int): QueueSnapshot {
        if (at !in state.trackIds.indices) return state
        val current = state.currentId
        val previousOrder = orderedIds(state)
        val ids = state.trackIds.toMutableList().also { it.removeAt(at) }
        return reindex(state.copy(trackIds = ids), keepCurrentId = current, previousOrder = previousOrder)
    }

    fun select(state: QueueSnapshot, trackId: String): QueueSnapshot {
        val playIndex = state.trackIds.indexOf(trackId)
        if (playIndex < 0) return state
        val logical = if (state.repeatMode == RepeatMode.Shuffle && state.shuffleOrder.isNotEmpty()) {
            state.shuffleOrder.indexOf(playIndex).takeIf { it >= 0 } ?: 0
        } else {
            playIndex
        }
        return state.copy(index = logical)
    }

    fun setMode(state: QueueSnapshot, mode: RepeatMode, random: Random = Random.Default): QueueSnapshot {
        if (mode == state.repeatMode) return state
        val currentPlay = state.playIndex()
        val shuffle = if (mode == RepeatMode.Shuffle) shuffledOrder(state.trackIds.size, currentPlay, random) else emptyList()
        val logical = if (mode == RepeatMode.Shuffle) 0 else currentPlay
        return state.copy(repeatMode = mode, shuffleOrder = shuffle, index = logical)
    }

    fun next(state: QueueSnapshot, ended: Boolean = false): QueueSnapshot {
        if (state.trackIds.isEmpty()) return state
        if (ended && state.repeatMode == RepeatMode.One) return state
        val last = state.trackIds.lastIndex
        val nextLogical = state.index + 1
        return when (state.repeatMode) {
            RepeatMode.Sequential -> if (state.index >= last) state else state.copy(index = nextLogical)
            RepeatMode.One, RepeatMode.All, RepeatMode.Shuffle -> state.copy(index = nextLogical.mod(state.trackIds.size))
        }
    }

    fun previous(state: QueueSnapshot): QueueSnapshot {
        if (state.trackIds.isEmpty()) return state
        return state.copy(index = (state.index - 1).mod(state.trackIds.size))
    }

    fun orderedIds(state: QueueSnapshot): List<String> {
        if (state.repeatMode == RepeatMode.Shuffle && state.shuffleOrder.size == state.trackIds.size) {
            return state.shuffleOrder.map { state.trackIds[it] }
        }
        return state.trackIds
    }

    private fun reindex(
        state: QueueSnapshot,
        keepCurrentId: String?,
        previousOrder: List<String>,
    ): QueueSnapshot {
        val current = keepCurrentId?.let { id -> state.trackIds.indexOf(id) }?.takeIf { it >= 0 } ?: 0
        if (state.repeatMode != RepeatMode.Shuffle) {
            return state.copy(index = current.coerceAtLeast(0), shuffleOrder = emptyList())
        }
        val remaining = state.trackIds.filter { it != keepCurrentId }
        val preserved = previousOrder.filter { it in remaining }.distinct()
        val appended = remaining.filter { it !in preserved }
        val ordered = listOfNotNull(keepCurrentId?.takeIf { it in state.trackIds }) + preserved + appended
        val shuffle = ordered.map { state.trackIds.indexOf(it) }
        return state.copy(index = 0, shuffleOrder = shuffle)
    }

    private fun shuffledOrder(size: Int, currentPlayIndex: Int, random: Random): List<Int> {
        if (size <= 0) return emptyList()
        val rest = (0 until size).filter { it != currentPlayIndex }.shuffled(random)
        return listOf(currentPlayIndex.coerceIn(0, size - 1)) + rest
    }

    private fun List<String>.distinctPreservingOrder(): List<String> {
        val seen = LinkedHashSet<String>()
        forEach { seen += it }
        return seen.toList()
    }
}
