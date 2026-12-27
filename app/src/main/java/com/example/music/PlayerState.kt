package com.example.music

import java.io.Serializable
import ui.feice.mochi.theme.PaletteStyle

enum class RepeatMode(val label: String) {
    Sequential("顺序播放"),
    All("列表循环"),
    One("单曲循环"),
    Shuffle("随机播放"),
}

enum class PlayerVisualMode(val label: String) {
    Cover("封面"),
    Lyrics("歌词"),
    Spectrum("频谱"),
}

enum class PaletteChoice(val label: String, val style: PaletteStyle) {
    Expressive("灵动", PaletteStyle.Expressive),
    Vibrant("鲜明", PaletteStyle.Vibrant),
    Neutral("克制", PaletteStyle.Neutral),
}

enum class ThemeMode(val label: String) {
    Dark("深色"),
    Light("浅色"),
    System("跟随系统"),
}

enum class LibrarySort(val label: String) {
    Title("标题"),
    Artist("艺人"),
    Album("专辑"),
    DateAdded("添加时间"),
    Duration("时长"),
    PlayCount("播放次数"),
}

enum class EqPreset(val label: String, val bands: String) {
    Flat("平坦", "0,0,0,0,0"),
    Pop("流行", "2,4,1,-1,2"),
    Rock("摇滚", "5,3,-1,3,4"),
    Vocal("人声", "-2,1,4,3,0"),
    Bass("低音", "6,4,1,0,-1"),
    Custom("自定义", ""),
}

data class AppSettings(
    val dynamicAlbumColor: Boolean = true,
    val pureBlackDark: Boolean = false,
    val palette: PaletteChoice = PaletteChoice.Expressive,
    val autoFetchMetadata: Boolean = false,
    val autoFetchLyrics: Boolean = false,
    val defaultVisualMode: PlayerVisualMode = PlayerVisualMode.Cover,
    val glassMaterials: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.Dark,
    val gapless: Boolean = true,
    val crossfadeMs: Int = 0,
    val replayGain: Boolean = false,
    val equalizerEnabled: Boolean = false,
    val followSampleRate: Boolean = true,
    val exclusiveUsb: Boolean = false,
    val dsdDop: Boolean = false,
    val lyricsOffsetMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val playbackPitch: Float = 1f,
    val sleepTimerMinutes: Int = 0,
    val httpApiEnabled: Boolean = false,
    val httpApiLan: Boolean = false,
    val httpApiToken: String = "",
    val visualizer: Boolean = true,
    val floatingLyrics: Boolean = false,
    val musicBrainz: Boolean = false,
    val chromecast: Boolean = false,
    val pinEnabled: Boolean = false,
    val skipSilence: Boolean = false,
    val channelMode: String = "stereo",
    val eqBands: String = "0,0,0,0,0",
    val dspOrder: String = "replaygain,eq,channel,volume",
    val preferredDeviceId: Int = -1,
    val resumeOnStart: Boolean = true,
    val librarySort: LibrarySort = LibrarySort.Title,
    val scanMinDurationSec: Int = 1,
    val hiddenFolders: String = "",
    val lockScreenLyrics: Boolean = false,
    val eqPreset: EqPreset = EqPreset.Flat,
    val pauseAfterEachTrack: Boolean = false,
    val replayGainAlbumMode: Boolean = false,
    val replayGainPreampDb: Float = 0f,
    val peakProtect: Boolean = true,
    val parametricEq: Boolean = false,
    val sleepEndsAtMs: Long = 0L,
    val reduceMotion: Boolean = false,
    val pinRelockSeconds: Int = 0,
    val dlnaCast: Boolean = false,
    val dataSaver: Boolean = false,
    val uiLanguage: String = "system",
    val discoveryEnabled: Boolean = false,
) : Serializable

data class PlayerState(
    val index: Int = 0,
    val isPlaying: Boolean = false,
    val progress: Float = 0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val repeatMode: RepeatMode = RepeatMode.All,
    val favorites: Set<String> = emptySet(),
    val currentTrackId: String? = null,
    val speed: Float = 1f,
    val abStartMs: Long? = null,
    val abEndMs: Long? = null,
) : Serializable {
    fun currentSong(queue: List<Song>): Song =
        if (queue.isEmpty()) placeholderSong else queue[index.coerceIn(queue.indices)]

    fun select(newIndex: Int, queueSize: Int): PlayerState {
        if (queueSize <= 0) return this
        val clamped = newIndex.coerceIn(0, queueSize - 1)
        return if (clamped == index) this else copy(index = clamped, progress = 0f, positionMs = 0L)
    }

    fun previous(queueSize: Int): PlayerState =
        if (queueSize <= 0) this else select((index - 1).mod(queueSize), queueSize)

    fun next(queueSize: Int, randomIndex: ((Int) -> Int)? = null): PlayerState {
        if (queueSize <= 0) return this
        if (repeatMode == RepeatMode.Shuffle && queueSize > 1) {
            val candidate = randomIndex?.invoke(queueSize) ?: ((index + 1) % queueSize)
            val target = if (candidate == index) (index + 1) % queueSize else candidate.mod(queueSize)
            return select(target, queueSize)
        }
        if (repeatMode == RepeatMode.Sequential && index >= queueSize - 1) {
            return copy(isPlaying = false, progress = 1f)
        }
        return select((index + 1) % queueSize, queueSize)
    }

    fun advanceOnTrackEnd(queueSize: Int, randomIndex: ((Int) -> Int)? = null): PlayerState =
        if (queueSize <= 0) {
            copy(isPlaying = false, progress = 0f, positionMs = 0L)
        } else if (repeatMode == RepeatMode.One) {
            copy(progress = 0f, positionMs = 0L)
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
