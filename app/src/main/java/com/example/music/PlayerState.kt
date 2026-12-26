package com.example.music

import java.io.Serializable

data class PlayerState(
    val index: Int = 0,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
) : Serializable {
    val song: Song get() = songs[index]

    fun select(newIndex: Int) =
        if (newIndex == index) this else copy(index = newIndex, progress = 0f)

    fun previous() = select((index - 1).mod(songs.size))
    fun next() = select((index + 1) % songs.size)
    fun togglePlayback() = copy(isPlaying = !isPlaying)
    fun seek(value: Float) = copy(progress = value.coerceIn(0f, 1f))
}
