package com.example.music

import com.example.music.data.TrackEntity
import com.example.music.library.MediaPath
import com.example.music.library.PlayCountGate
import com.example.music.library.ScanMerge
import com.example.music.library.TextEncoding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanMergeTest {
    @Test
    fun mergeKeepsFavoriteRatingAndPlayCount() {
        val existing = track("local-1").copy(favorite = true, rating = 5, playCount = 9, lastPlayedAt = 42L, lyrics = "old")
        val scanned = track("local-1").copy(title = "New Title", favorite = false, rating = 0, playCount = 0, lyrics = "")
        val merged = ScanMerge.merge(existing, scanned)
        assertEquals("New Title", merged.title)
        assertTrue(merged.favorite)
        assertEquals(5, merged.rating)
        assertEquals(9, merged.playCount)
        assertEquals(42L, merged.lastPlayedAt)
        assertEquals("old", merged.lyrics)
        assertFalse(merged.missing)
    }

    @Test
    fun mediaPathFallsBackToRelativePathAndDisplayName() {
        val path = MediaPath.resolve(
            data = "",
            relativePath = "Music/Album/",
            displayName = "song.flac",
            storageRoot = "/storage/emulated/0",
        )
        assertEquals("/storage/emulated/0/Music/Album/song.flac", path)
        assertEquals("/storage/emulated/0/Music/Album", MediaPath.folderOf(path, "Music/Album/"))
    }

    @Test
    fun playCountGateCountsOnce() {
        assertFalse(PlayCountGate.shouldCount(null, "a", 1_000L, ended = false))
        assertTrue(PlayCountGate.shouldCount(null, "a", 16_000L, ended = false))
        assertTrue(PlayCountGate.shouldCount(null, "a", 2_000L, ended = true))
        assertFalse(PlayCountGate.shouldCount("a", "a", 20_000L, ended = true))
    }

    @Test
    fun gbkPlaylistBytesDecodeToChinese() {
        val text = "#EXTM3U\n/音乐/夜曲.flac\n"
        val bytes = text.toByteArray(charset("GBK"))
        val decoded = TextEncoding.decode(bytes)
        assertEquals(text, decoded)
        val parsed = com.example.music.library.PlaylistIo.parseBytes("list.m3u", bytes)
        assertEquals("/音乐/夜曲.flac", parsed.single().location)
    }

    private fun track(id: String) = TrackEntity(
        id = id,
        uri = "content://media/$id",
        title = "Title",
        artist = "Artist",
        album = "Album",
    )
}
