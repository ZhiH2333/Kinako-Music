package com.example.music.library

import com.example.music.LibrarySort
import com.example.music.Song

object LibrarySortLogic {
    fun sort(songs: List<Song>, sort: LibrarySort): List<Song> = when (sort) {
        LibrarySort.Title -> songs.sortedBy { it.title.lowercase() }
        LibrarySort.Artist -> songs.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
        LibrarySort.Album -> songs.sortedWith(compareBy({ it.album.lowercase() }, { it.trackNumber }, { it.title.lowercase() }))
        LibrarySort.DateAdded -> songs.sortedByDescending { it.dateAdded }
        LibrarySort.Duration -> songs.sortedByDescending { it.durationMs }
        LibrarySort.PlayCount -> songs.sortedByDescending { it.playCount }
    }
}
