package com.example.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsLookupTest {
    private val local = listOf(LyricLine(0L, "本地第一句"), LyricLine(1_000L, "本地第二句"))
    private val cached = listOf(LyricLine(0L, "缓存第一句"), LyricLine(1_000L, "缓存第二句"))

    @Test
    fun menuShowsProviderOrMissingLabel() {
        assertEquals("歌词来源：网易云", lyricsSourceMenuLabel(LyricsSource.Netease))
        assertEquals("歌词来源：QQ 音乐", lyricsSourceMenuLabel(LyricsSource.QqMusic))
        assertEquals("歌词来源：本地歌词", lyricsSourceMenuLabel(LyricsSource.Local))
        assertEquals("未找到歌词", lyricsSourceMenuLabel(LyricsSource.Missing))
        assertEquals("歌词来源：搜寻中", lyricsSourceMenuLabel(LyricsSource.Searching))
    }

    @Test
    fun localLyricsWinOverCachedOnlineLyrics() {
        val chosen = preferLocalLyrics(local, cached to LyricsSource.Netease)
        assertEquals(local, chosen?.first)
        assertEquals(LyricsSource.Local, chosen?.second)
    }

    @Test
    fun cachedLyricsAreUsedWhenLocalFileIsMissing() {
        val chosen = preferLocalLyrics(emptyList(), cached to LyricsSource.QqMusic)
        assertEquals(cached, chosen?.first)
        assertEquals(LyricsSource.QqMusic, chosen?.second)
    }

    @Test
    fun missingCacheDoesNotBlockOnlineLookup() {
        assertNull(preferLocalLyrics(emptyList(), emptyList<LyricLine>() to LyricsSource.Missing))
        assertNull(preferLocalLyrics(emptyList(), cached to LyricsSource.Searching))
        assertNull(preferLocalLyrics(emptyList(), null))
    }
}
