package com.example.music.playback

/**
 * Maps UI-visible queue commands onto engine operations.
 * Visible indices always refer to [QueueEngine.orderedEntryIds], never raw library order.
 */
object QueueCommandMap {
    fun removeVisible(state: QueueSnapshot, visibleIndex: Int): QueueSnapshot =
        QueueEngine.removeAt(state, visibleIndex)

    fun moveVisible(state: QueueSnapshot, from: Int, to: Int): QueueSnapshot =
        QueueEngine.move(state, from, to)

    fun playNextTrack(state: QueueSnapshot, trackId: String): QueueSnapshot =
        QueueEngine.playNext(state, trackId)

    fun appendTrack(state: QueueSnapshot, trackId: String): QueueSnapshot =
        QueueEngine.append(state, trackId)

    fun selectVisible(state: QueueSnapshot, visibleIndex: Int): QueueSnapshot {
        val entryId = QueueEngine.orderedEntryIds(state).getOrNull(visibleIndex) ?: return state
        return QueueEngine.selectEntry(state, entryId)
    }

    fun stale(state: QueueSnapshot, expectedVersion: Long): Boolean = state.version != expectedVersion
}
