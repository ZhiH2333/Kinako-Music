package com.example.music

import com.example.music.library.BackupIntegrity
import com.example.music.library.DuplicateGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DuplicateAndBackupTest {
    @Test
    fun sameSizeDifferentContentIsNotTreatedAsDuplicate() {
        val a = song("a", "Same").copy(sizeBytes = 99, path = "/tmp/a.wav", durationSeconds = 10)
        val b = song("b", "Same").copy(sizeBytes = 99, path = "/tmp/b.wav", durationSeconds = 10)
        val hashes = mapOf(a.id to "aaa", b.id to "bbb")
        val plans = DuplicateGuard.plan(listOf(a, b)) { hashes[it.id] }
        assertTrue(plans.isEmpty())
    }

    @Test
    fun identicalContentIsGroupedAndCueSharedFilesAreExcluded() {
        val a = song("a", "Same").copy(sizeBytes = 99, path = "/music/a.flac", durationSeconds = 10)
        val b = song("b", "Same").copy(sizeBytes = 99, path = "/music/b.flac", durationSeconds = 10)
        val cue = song("c", "Same").copy(sizeBytes = 99, path = "/music/a.flac", durationSeconds = 10, cueStartMs = 1000)
        val hashes = mapOf(a.id to "same", b.id to "same", cue.id to "same")
        val plans = DuplicateGuard.plan(listOf(a, b, cue)) { hashes[it.id] }
        assertEquals(1, plans.size)
        assertEquals("a", plans.single().keep.song.id)
        assertEquals(listOf("b"), plans.single().extras.map { it.song.id })
    }

    @Test
    fun truncatedAndWrongVersionBackupsAreRejected() {
        assertFalse(BackupIntegrity.inspect(ByteArray(20)).ok)
        val header = sqliteHeader(version = 3, pageSize = 4096, pages = 1)
        assertTrue(BackupIntegrity.inspect(header, maxVersion = 4).ok)
        val truncated = header.copyOf(header.size - 10)
        assertFalse(BackupIntegrity.inspect(truncated).ok)
        val future = sqliteHeader(version = 99, pageSize = 4096, pages = 1)
        assertFalse(BackupIntegrity.inspect(future, maxVersion = 4).ok)
        assertTrue(BackupIntegrity.checkpointOk(busy = 0, logPages = 2, checkpointed = 2))
        assertFalse(BackupIntegrity.checkpointOk(busy = 1, logPages = 2, checkpointed = 0))
    }

    @Test
    fun fileHashChangesWhenBytesChange() {
        val dir = kotlin.io.path.createTempDirectory("kinako-dup").toFile()
        val file = File(dir, "tone.bin")
        file.writeBytes(byteArrayOf(1, 2, 3, 4))
        val first = DuplicateGuard.contentHash(song("x", "x").copy(path = file.absolutePath))
        file.writeBytes(byteArrayOf(1, 2, 3, 5))
        val second = DuplicateGuard.contentHash(song("x", "x").copy(path = file.absolutePath))
        assertTrue(first != null && second != null && first != second)
        dir.deleteRecursively()
    }

    private fun song(id: String, title: String) = Song(
        id = id,
        title = title,
        artist = "Local Artist",
        album = "Local Album",
        durationSeconds = 180,
        seedColorArgb = 0xFF3E68B8,
        mediaUri = "content://media/external/audio/media/$id",
    )

    private fun sqliteHeader(version: Int, pageSize: Int, pages: Int): ByteArray {
        val bytes = ByteArray(pageSize * pages)
        "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII).copyInto(bytes)
        bytes[16] = ((pageSize shr 8) and 0xff).toByte()
        bytes[17] = (pageSize and 0xff).toByte()
        bytes[60] = ((version shr 24) and 0xff).toByte()
        bytes[61] = ((version shr 16) and 0xff).toByte()
        bytes[62] = ((version shr 8) and 0xff).toByte()
        bytes[63] = (version and 0xff).toByte()
        return bytes
    }
}
