package com.example.music

import java.io.Serializable
import ui.feice.mochi.theme.PaletteStyle

enum class RepeatMode(val label: String) {
    All("列表循环"),
    One("单曲循环"),
    Shuffle("随机播放"),
}

enum class PlayerVisualMode(val label: String) {
    Cover("封面"),
    Lyrics("歌词"),
}

enum class PaletteChoice(val label: String, val style: PaletteStyle) {
    Expressive("灵动", PaletteStyle.Expressive),
    Vibrant("鲜明", PaletteStyle.Vibrant),
    Neutral("克制", PaletteStyle.Neutral),
}

data class AppSettings(
    val dynamicAlbumColor: Boolean = true,
    val pureBlackDark: Boolean = false,
    val palette: PaletteChoice = PaletteChoice.Expressive,
    val autoFetchMetadata: Boolean = true,
    val autoFetchLyrics: Boolean = true,
    val defaultVisualMode: PlayerVisualMode = PlayerVisualMode.Cover,
    val glassMaterials: Boolean = true,
) : Serializable

data class PlayerState(
    val index: Int = 0,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val repeatMode: RepeatMode = RepeatMode.All,
    val favorites: Set<String> = emptySet(),
) : Serializable {
    fun currentSong(queue: List<Song>): Song =
        if (queue.isEmpty()) placeholderSong else queue[index.coerceIn(queue.indices)]

    fun select(newIndex: Int, queueSize: Int): PlayerState {
        if (queueSize <= 0) return this
        val clamped = newIndex.coerceIn(0, queueSize - 1)
        return if (clamped == index) this else copy(index = clamped, progress = 0f)
    }

    fun previous(queueSize: Int): PlayerState =
        if (queueSize <= 0) this else select((index - 1).mod(queueSize), queueSize)

    fun next(queueSize: Int, randomIndex: ((Int) -> Int)? = null): PlayerState {
        if (queueSize <= 0) return this
        if (repeatMode == RepeatMode.Shuffle && queueSize > 1) {
            val candidate = randomIndex?.invoke(queueSize)
                ?: ((index + 2) % queueSize)
            val target = if (candidate == index) (index + 1) % queueSize else candidate.mod(queueSize)
            return select(target, queueSize)
        }
        return select((index + 1) % queueSize, queueSize)
    }

    fun advanceOnTrackEnd(queueSize: Int, randomIndex: ((Int) -> Int)? = null): PlayerState =
        if (queueSize <= 0) {
            copy(isPlaying = false, progress = 0f)
        } else if (repeatMode == RepeatMode.One) {
            copy(progress = 0f)
        } else {
            next(queueSize, randomIndex)
        }

    fun togglePlayback(): PlayerState = copy(isPlaying = !isPlaying)

    fun seek(value: Float): PlayerState = copy(progress = value.coerceIn(0f, 1f))

    fun cycleRepeatMode(): PlayerState {
        val modes = RepeatMode.entries
        return copy(repeatMode = modes[(repeatMode.ordinal + 1) % modes.size])
    }

    fun toggleFavorite(songId: String): PlayerState = copy(
        favorites = if (songId in favorites) favorites - songId else favorites + songId,
    )

    fun isFavorite(songId: String): Boolean = songId in favorites
}
