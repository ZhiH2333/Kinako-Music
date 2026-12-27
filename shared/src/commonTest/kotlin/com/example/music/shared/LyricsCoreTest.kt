package com.example.music.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.time.TimeSource

class LyricsCoreTest {
    @Test
    fun offset15PositiveMeansDelay() {
        val raw = "[00:01.00]A\n[00:05.00]B"
        assertEquals(4500L, LyricsTimeline.firstSwitchMs(raw, -500L, fromMs = 4000L, toMs = 6000L))
        assertEquals(5000L, LyricsTimeline.firstSwitchMs(raw, 0L, fromMs = 4000L, toMs = 6000L))
        assertEquals(5500L, LyricsTimeline.firstSwitchMs(raw, 500L, fromMs = 4000L, toMs = 6000L))
    }

    @Test
    fun firstLineStaysInactiveBeforeItsTimestamp() {
        val lines = LyricsParser.parseLrc("[00:01.00]A\n[00:05.00]B")
        assertEquals(-1, LyricsTimeline.activeIndex(lines, 500L, 0L, 0L))
        assertEquals(0, LyricsTimeline.activeIndex(lines, 1000L, 0L, 0L))
    }

    @Test
    fun parserHandlesBomDisorderDuplicateAndEmpty() {
        assertTrue(LyricsParser.parseLrc("").isEmpty())
        val bom = LyricsParser.parseLrc("\uFEFF[00:02.00]后\n[00:01.00]先")
        assertEquals(listOf("先", "后"), bom.map { it.text })
        val dup = LyricsParser.parseLrc("[00:01.00]A\n[00:01.00]A")
        assertEquals(2, dup.size)
        val translated = LyricsParser.parseLrc("[00:01.00]Hello\n[00:01.00]你好")
        assertEquals("你好", translated.single().translation)
        val zero = LyricsParser.parseLrc("[00:00.00]start\n[00:00.00]start")
        assertEquals(0L, zero.first().timeMs)
    }

    @Test
    fun cacheRoundTripKeepsWordsAndDoesNotInventThem() {
        val enhanced = LyricsParser.parse("[00:01.00]<00:01.00>Hello <00:01.50>world")
        val encoded = LyricsCacheCodec.encode(enhanced)
        val decoded = LyricsCacheCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(2, decoded.lines.single().words.size)
        val legacy = """{"source":"OnlineSynced","lines":[{"t":1000,"x":"Hello"}]}"""
        val old = LyricsCacheCodec.decode(legacy)
        assertNotNull(old)
        assertTrue(old.lines.single().words.isEmpty())
        assertEquals(TimePrecision.Line, old.precision)
    }

    @Test
    fun ttmlImportKeepsWordTimes() {
        val ttml = """
            <tt><body><div>
            <p begin="00:00:01.000" end="00:00:03.000"><span begin="00:00:01.000">Hello </span><span begin="00:00:02.000">world</span></p>
            </div></body></tt>
        """.trimIndent()
        val doc = LyricsParser.parse(ttml)
        assertEquals(LyricsFormat.Ttml, doc.format)
        assertEquals(2, doc.lines.single().words.size)
    }

    @Test
    fun raceReturnsFastTrustedHitWithoutWaitingForSlowSource() = runBlocking {
        val started = TimeSource.Monotonic.markNow()
        val hit = LyricsRace.firstTrusted(
            jobs = listOf(
                LyricSourceJob("fast", 1_000) {
                    delay(150)
                    LyricLookupHit("fast", LyricsParser.parseLrc("[00:01.00]A\n[00:02.00]B"), "raw", true, true)
                },
                LyricSourceJob("slow", 5_000) {
                    delay(4_000)
                    LyricLookupHit("slow", LyricsParser.parseLrc("[00:01.00]C\n[00:02.00]D"), "raw", true, true)
                },
                LyricSourceJob("fail", 1_000) {
                    delay(80)
                    error("boom")
                },
            ),
            overallTimeoutMs = 2_000,
        )
        val elapsed = started.elapsedNow().inWholeMilliseconds
        assertNotNull(hit)
        assertEquals("fast", hit.source)
        assertTrue(elapsed < 250L || elapsed < 800L, "elapsed=$elapsed")
        assertTrue(elapsed < 1_500L, "must not wait for the 4s source, elapsed=$elapsed")
    }

    @Test
    fun liveAndRemixAreNotSilentMatches() {
        val query = MatchQuery("夜行", "Ada", "Dawn", 180)
        val live = TrackMatch.score(query, MatchCandidate("1", "夜行 (Live)", "Ada", "Dawn", 180))
        assertTrue(live.blocked)
        val same = TrackMatch.best(query, listOf(MatchCandidate("2", "夜行", "Ada", "Dawn", 181)))
        assertNotNull(same)
        assertFalse(same.blocked)
    }

    @Test
    fun snapshotKeepsDuplicatesAndOrder() {
        val entries = PlaylistSnapshotParser.parse(
            "list.m3u",
            "#EXTM3U\n#EXTINF:180,Ada - 夜行\n/a.flac\n#EXTINF:180,Ada - 夜行\n/a.flac\n",
        )
        assertEquals(2, entries.size)
        val paired = PlaylistSnapshotParser.pair(
            entries,
            listOf(MatchCandidate("local-1", "夜行", "Ada", "Dawn", 180)),
        )
        assertEquals(2, paired.size)
        assertEquals("已配对", paired[0].status)
    }

    @Test
    fun curationHidesEmptyShelvesAndHonorsRejects() {
        val songs = listOf(
            CurationSong("a", "A", "Ada", "Dawn", favorite = true, playCount = 2, lastPlayedAt = 1L, dateAdded = 1L),
            CurationSong("b", "B", "Ada", "Dawn", favorite = false, playCount = 0, lastPlayedAt = 0L, dateAdded = 9L),
        )
        val shelves = LocalCuration.shelves(songs, now = 40L * 24 * 60 * 60 * 1000, rejectedIds = setOf("b"))
        assertTrue(shelves["最近加入未听"].isNullOrEmpty())
        assertTrue(shelves.values.flatten().none { it.song.id == "b" })
    }
}
