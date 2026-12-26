package com.example.music.lyrics

import com.example.music.LyricLine
import com.example.music.LyricsSource

data class LyricCandidate(
    val id: String,
    val title: String,
    val artist: String,
    val source: LyricsSource,
    val synced: Boolean,
    val payload: String,
    val lines: List<LyricLine> = emptyList(),
)
