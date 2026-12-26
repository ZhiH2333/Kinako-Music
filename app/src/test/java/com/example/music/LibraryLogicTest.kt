package com.example.music

import com.example.music.library.CueParser
import com.example.music.library.DuplicateDetector
import com.example.music.library.PlaylistIo
import com.example.music.library.SmartPlaylistKind
import com.example.music.library.SmartPlaylists
import com.example.music.library.SmartRule
import com.example.music.playback.QueueEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryLogicTest {
    @Test
    fun cueParserSplitsTracksByIndex() {
        val cue = """
            FILE "album.flac" WAVE
            TITLE "Demo"
            PERFORMER "Artist"
              TRACK 01 AUDIO
                TITLE "One"
                INDEX 01 00:00:00
              TRACK 02 AUDIO
                TITLE "Two"
                INDEX 01 03:00:00
        """.trimIndent()
        val sheet = CueParser.parse(cue, audioDurationMs = 300_000L)!!
        assertEquals("album.flac", sheet.fileName)
        assertEquals(2, sheet.tracks.size)
        assertEquals(0L, sheet.tracks[0].startMs)
        assertEquals(180_000L, sheet.tracks[1].startMs)
        assertEquals(180_000L, sheet.tracks[0].endMs)
    }

    @Test
    fun playlistRoundTripKeepsLocations() {
        val songs = listOf(
            song("a", "Morning").copy(path = "/music/a.flac", durationSeconds = 12),
            song("b", "Night").copy(path = "/music/b.mp3", durationSeconds = 34),
        )
        val parsed = PlaylistIo.parseM3u(PlaylistIo.toM3u(songs))
        assertEquals(listOf("/music/a.flac", "/music/b.mp3"), parsed.map { it.location })
        val pls = PlaylistIo.parsePls(PlaylistIo.toPls(songs))
        assertEquals(2, pls.size)
        val xspf = PlaylistIo.parseXspf(PlaylistIo.toXspf(songs))
        assertEquals("Morning", xspf.first().title)
    }

    @Test
    fun smartPlaylistsAndDuplicatesMatchRules() {
        val songs = listOf(
            song("1", "A").copy(lossless = true, playCount = 0, favorite = true, year = "1994", genre = "Rock", dateAdded = 10),
            song("2", "B").copy(lossless = false, playCount = 3, year = "2001", genre = "Pop"),
            song("1b", "A").copy(artist = "Artist", durationSeconds = 180, sizeBytes = 10),
        )
        assertEquals(1, SmartPlaylists.builtin(SmartPlaylistKind.Lossless, songs).size)
        assertEquals(2, SmartPlaylists.builtin(SmartPlaylistKind.Unplayed, songs).size)
        val filtered = SmartPlaylists.apply(SmartRule(genreContains = "rock", yearFrom = 1990, yearTo = 1999), songs)
        assertEquals(1, filtered.size)
        val dupSongs = listOf(
            song("x", "Same").copy(sizeBytes = 99),
            song("y", "Same").copy(sizeBytes = 99),
        )
        assertEquals(1, DuplicateDetector.groups(dupSongs).size)
    }

    @Test
    fun queueEngineSupportsInsertShuffleAndSequentialEnd() {
        var queue = QueueEngine.replace(listOf("a", "b", "c"), 0, RepeatMode.All)
        queue = QueueEngine.playNext(queue, "z")
        assertEquals(listOf("a", "z", "b", "c"), queue.trackIds)
        queue = QueueEngine.move(queue, 1, 3)
        assertEquals("z", queue.trackIds.last())
        queue = QueueEngine.setMode(queue, RepeatMode.Shuffle)
        assertEquals("a", queue.currentId)
        assertEquals(4, queue.shuffleOrder.size)
        queue = QueueEngine.replace(listOf("a", "b"), 1, RepeatMode.Sequential)
        queue = QueueEngine.next(queue, ended = true)
        assertEquals(1, queue.index)
        val restored = SmartPlaylists.decode(SmartPlaylists.encode(SmartRule(losslessOnly = true)))
        assertTrue(restored!!.losslessOnly)
    }

    @Test
    fun lrcOffsetShiftsTimestamps() {
        val parsed = parseLrc("[00:01.00] Hello", offsetMs = 500)
        assertEquals(1500L, parsed.single().timeMs)
    }

    @Test
    fun sameTimestampLinesBecomeTranslation() {
        val parsed = parseLrc("[00:01.00] Hello\n[00:01.00] 你好")
        assertEquals(1, parsed.size)
        assertEquals("Hello", parsed.single().text)
        assertEquals("你好", parsed.single().translation)
    }

    @Test
    fun sequentialRepeatStopsAtQueueEnd() {
        val ended = PlayerState(index = 1, isPlaying = true, repeatMode = RepeatMode.Sequential)
            .advanceOnTrackEnd(2)
        assertEquals(1, ended.index)
        assertEquals(false, ended.isPlaying)
    }

    private fun song(id: String, title: String) = Song(
        id = id,
        title = title,
        artist = "Artist",
        album = "Album",
        durationSeconds = 180,
        seedColorArgb = 0xFF3E68B8,
    )
}
