package com.example.music

import com.example.music.playback.QueueCommandMap
import com.example.music.playback.QueueEngine
import com.example.music.playback.QueueSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueMatrixTest {
    @Test
    fun visibleShuffleMatrixMatchesAttachmentCounts() {
        val ids = listOf("A", "B", "C", "D")
        var removeFail = 0
        var moveFail = 0
        var playNextFail = 0
        var appendFail = 0
        var removeTotal = 0
        var moveTotal = 0
        var playNextTotal = 0
        var appendTotal = 0
        for (order in permutations(ids)) {
            val queue = shuffledVisible(order)
            for (i in 1..3) {
                removeTotal += 1
                if (QueueEngine.orderedIds(QueueCommandMap.removeVisible(queue, i)) != order - order[i]) {
                    removeFail += 1
                }
                for (j in 1..3) if (i != j) {
                    moveTotal += 1
                    val expected = order.toMutableList()
                    expected.add(j, expected.removeAt(i))
                    if (QueueEngine.orderedIds(QueueCommandMap.moveVisible(queue, i, j)) != expected) {
                        moveFail += 1
                    }
                }
            }
            playNextTotal += 1
            if (QueueEngine.orderedIds(QueueCommandMap.playNextTrack(queue, "E")) != order.toMutableList().apply { add(1, "E") }) {
                playNextFail += 1
            }
            appendTotal += 1
            if (QueueEngine.orderedIds(QueueCommandMap.appendTrack(queue, "E")) != order + "E") {
                appendFail += 1
            }
        }
        assertEquals(72, removeTotal)
        assertEquals(144, moveTotal)
        assertEquals(24, playNextTotal)
        assertEquals(24, appendTotal)
        assertEquals("remove failures", 0, removeFail)
        assertEquals("move failures", 0, moveFail)
        assertEquals("playNext failures", 0, playNextFail)
        assertEquals("append failures", 0, appendFail)
    }

    @Test
    fun currentInMiddleRemoveAndMoveStayOnVisibleIdentity() {
        val queue = QueueEngine.replace(listOf("A", "B", "C", "D"), 2, RepeatMode.All)
        assertEquals("C", queue.currentId)
        val removed = QueueEngine.removeAt(queue, 0)
        assertEquals(listOf("B", "C", "D"), QueueEngine.orderedIds(removed))
        assertEquals("C", removed.currentId)
        val moved = QueueEngine.move(queue, 3, 0)
        assertEquals(listOf("D", "A", "B", "C"), QueueEngine.orderedIds(moved))
        assertEquals("C", moved.currentId)
    }

    @Test
    fun duplicateTracksKeepIndependentEntryIds() {
        val queue = QueueEngine.replace(listOf("A", "A", "B"), 0, RepeatMode.All)
        val ids = QueueEngine.orderedEntryIds(queue)
        assertEquals(3, ids.toSet().size)
        val next = QueueEngine.playNext(queue, "A")
        assertEquals(listOf("A", "A", "A", "B"), QueueEngine.orderedIds(next))
        assertEquals(4, QueueEngine.orderedEntryIds(next).toSet().size)
        val removedSecond = QueueEngine.removeAt(next, 1)
        assertEquals(listOf("A", "A", "B"), QueueEngine.orderedIds(removedSecond))
        assertEquals(next.currentEntryId, removedSecond.currentEntryId)
    }

    @Test
    fun emptyQueueStaysEmptyAfterClearAndRejectsStaleMove() {
        val empty = QueueSnapshot()
        assertTrue(QueueEngine.orderedIds(empty).isEmpty())
        assertNull(empty.currentId)
        val filled = QueueEngine.replace(listOf("A", "B"), 0, RepeatMode.Sequential)
        val cleared = QueueEngine.removeAt(QueueEngine.removeAt(filled, 0), 0)
        assertTrue(cleared.entries.isEmpty())
        assertTrue(QueueCommandMap.stale(filled, filled.version + 1))
        assertFalse(QueueCommandMap.stale(filled, filled.version))
        assertEquals(filled, QueueEngine.move(filled, 9, 0))
    }

    @Test
    fun sequentialLastTrackStopsAndListRepeatWraps() {
        var sequential = QueueEngine.replace(listOf("A", "B"), 1, RepeatMode.Sequential)
        sequential = QueueEngine.next(sequential, ended = true)
        assertEquals("B", sequential.currentId)
        var loop = QueueEngine.replace(listOf("A", "B"), 1, RepeatMode.All)
        loop = QueueEngine.next(loop, ended = true)
        assertEquals("A", loop.currentId)
    }

    @Test
    fun removingCurrentAdvancesToVisibleNextIncludingLast() {
        val queue = QueueEngine.replace(listOf("A", "B", "C"), 1, RepeatMode.Sequential)
        val after = QueueEngine.removeAt(queue, 1)
        assertEquals(listOf("A", "C"), QueueEngine.orderedIds(after))
        assertEquals("C", after.currentId)
        val last = QueueEngine.removeAt(after, 1)
        assertEquals(listOf("A"), QueueEngine.orderedIds(last))
        assertEquals("A", last.currentId)
    }

    @Test
    fun leavingShuffleRestoresOriginalOrderWithoutLosingCurrent() {
        var queue = shuffledVisible(listOf("A", "C", "B", "D"))
        queue = QueueEngine.setMode(queue, RepeatMode.All)
        assertEquals(listOf("A", "B", "C", "D"), QueueEngine.orderedIds(queue))
        assertEquals("A", queue.currentId)
        assertTrue(queue.shuffleOrder.isEmpty())
    }

    @Test
    fun restoreKeepsPlayOrderAndCurrentEntryAcrossRestart() {
        val original = shuffledVisible(listOf("B", "D", "A", "C"))
        val restored = QueueEngine.restore(
            entries = original.entries,
            originalIds = original.originalIds,
            playIds = original.playIds,
            currentEntryId = original.currentEntryId,
            shuffleEnabled = true,
            repeatMode = RepeatMode.All,
            version = original.version,
        )
        assertEquals(QueueEngine.orderedIds(original), QueueEngine.orderedIds(restored))
        assertEquals(original.currentEntryId, restored.currentEntryId)
        assertEquals(original.playIds, restored.playIds)
    }

    @Test
    fun missingTrackIdsRemainAddressableByEntryId() {
        val queue = QueueEngine.replace(listOf("A", "missing", "C"), 1, RepeatMode.All)
        assertEquals("missing", queue.currentId)
        val after = QueueEngine.removeAt(queue, 1)
        assertEquals("C", after.currentId)
        assertNotEquals(queue.currentEntryId, after.currentEntryId)
    }

    private fun shuffledVisible(order: List<String>): QueueSnapshot {
        val ids = listOf("A", "B", "C", "D")
        return QueueEngine.replace(
            trackIds = ids,
            startIndex = 0,
            mode = RepeatMode.Shuffle,
            shuffleOrder = order.map(ids::indexOf),
        ).let { snapshot ->
            snapshot.copy(currentEntryId = snapshot.playIds.first())
        }
    }

    private fun permutations(ids: List<String>): List<List<String>> =
        if (ids.isEmpty()) listOf(emptyList()) else ids.flatMap { x -> permutations(ids - x).map { listOf(x) + it } }
}
