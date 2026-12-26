package com.example.music

import com.example.music.network.RemoteSources
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteSourcesTest {
    @Test
    fun radioTrackKeepsStreamUrl() {
        val track = RemoteSources.radioTrack("https://example.com/live", "夜航")
        assertEquals("https://example.com/live", track.uri)
        assertEquals("夜航", track.title)
        assertEquals("radio", track.libraryId)
    }
}
