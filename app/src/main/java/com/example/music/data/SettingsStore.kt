package com.example.music.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.music.AppSettings
import com.example.music.EqPreset
import com.example.music.LibrarySort
import com.example.music.PaletteChoice
import com.example.music.PlayerVisualMode
import com.example.music.RepeatMode
import com.example.music.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore("kinako_settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val dynamicAlbumColor = booleanPreferencesKey("dynamicAlbumColor")
        val pureBlackDark = booleanPreferencesKey("pureBlackDark")
        val palette = stringPreferencesKey("palette")
        val autoFetchMetadata = booleanPreferencesKey("autoFetchMetadata")
        val autoFetchLyrics = booleanPreferencesKey("autoFetchLyrics")
        val defaultVisualMode = stringPreferencesKey("defaultVisualMode")
        val themeMode = stringPreferencesKey("themeMode")
        val glassMaterials = booleanPreferencesKey("glassMaterials")
        val gapless = booleanPreferencesKey("gapless")
        val crossfadeMs = intPreferencesKey("crossfadeMs")
        val replayGain = booleanPreferencesKey("replayGain")
        val equalizer = booleanPreferencesKey("equalizer")
        val followSampleRate = booleanPreferencesKey("followSampleRate")
        val exclusiveUsb = booleanPreferencesKey("exclusiveUsb")
        val dsdDop = booleanPreferencesKey("dsdDop")
        val lyricsOffsetMs = longPreferencesKey("lyricsOffsetMs")
        val playbackSpeed = floatPreferencesKey("playbackSpeed")
        val playbackPitch = floatPreferencesKey("playbackPitch")
        val sleepTimerMinutes = intPreferencesKey("sleepTimerMinutes")
        val lastTrackId = stringPreferencesKey("lastTrackId")
        val lastPositionMs = longPreferencesKey("lastPositionMs")
        val lastRepeatMode = stringPreferencesKey("lastRepeatMode")
        val lastWasPlaying = booleanPreferencesKey("lastWasPlaying")
        val httpApiEnabled = booleanPreferencesKey("httpApiEnabled")
        val httpApiLan = booleanPreferencesKey("httpApiLan")
        val httpApiToken = stringPreferencesKey("httpApiToken")
        val visualizer = booleanPreferencesKey("visualizer")
        val floatingLyrics = booleanPreferencesKey("floatingLyrics")
        val musicBrainz = booleanPreferencesKey("musicBrainz")
        val chromecast = booleanPreferencesKey("chromecast")
        val pinHash = stringPreferencesKey("pinHash")
        val skipSilence = booleanPreferencesKey("skipSilence")
        val channelMode = stringPreferencesKey("channelMode")
        val eqBands = stringPreferencesKey("eqBands")
        val dspOrder = stringPreferencesKey("dspOrder")
        val preferredDeviceId = intPreferencesKey("preferredDeviceId")
        val resumeOnStart = booleanPreferencesKey("resumeOnStart")
        val librarySort = stringPreferencesKey("librarySort")
        val scanMinDurationSec = intPreferencesKey("scanMinDurationSec")
        val hiddenFolders = stringPreferencesKey("hiddenFolders")
        val lockScreenLyrics = booleanPreferencesKey("lockScreenLyrics")
        val eqPreset = stringPreferencesKey("eqPreset")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            dynamicAlbumColor = prefs[Keys.dynamicAlbumColor] ?: true,
            pureBlackDark = prefs[Keys.pureBlackDark] ?: false,
            palette = prefs[Keys.palette]?.let { runCatching { PaletteChoice.valueOf(it) }.getOrNull() }
                ?: PaletteChoice.Expressive,
            autoFetchMetadata = prefs[Keys.autoFetchMetadata] ?: false,
            autoFetchLyrics = prefs[Keys.autoFetchLyrics] ?: false,
            defaultVisualMode = prefs[Keys.defaultVisualMode]?.let {
                runCatching { PlayerVisualMode.valueOf(it) }.getOrNull()
            } ?: PlayerVisualMode.Cover,
            themeMode = prefs[Keys.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.Dark,
            glassMaterials = prefs[Keys.glassMaterials] ?: true,
            gapless = prefs[Keys.gapless] ?: true,
            crossfadeMs = prefs[Keys.crossfadeMs] ?: 0,
            replayGain = prefs[Keys.replayGain] ?: false,
            equalizerEnabled = prefs[Keys.equalizer] ?: false,
            followSampleRate = prefs[Keys.followSampleRate] ?: true,
            exclusiveUsb = prefs[Keys.exclusiveUsb] ?: false,
            dsdDop = prefs[Keys.dsdDop] ?: false,
            lyricsOffsetMs = prefs[Keys.lyricsOffsetMs] ?: 0L,
            playbackSpeed = prefs[Keys.playbackSpeed] ?: 1f,
            playbackPitch = prefs[Keys.playbackPitch] ?: 1f,
            sleepTimerMinutes = prefs[Keys.sleepTimerMinutes] ?: 0,
            httpApiEnabled = prefs[Keys.httpApiEnabled] ?: false,
            httpApiLan = prefs[Keys.httpApiLan] ?: false,
            httpApiToken = prefs[Keys.httpApiToken] ?: "",
            visualizer = prefs[Keys.visualizer] ?: false,
            floatingLyrics = prefs[Keys.floatingLyrics] ?: false,
            musicBrainz = prefs[Keys.musicBrainz] ?: false,
            chromecast = prefs[Keys.chromecast] ?: false,
            pinEnabled = !prefs[Keys.pinHash].isNullOrBlank(),
            skipSilence = prefs[Keys.skipSilence] ?: false,
            channelMode = prefs[Keys.channelMode] ?: "stereo",
            eqBands = prefs[Keys.eqBands] ?: "0,0,0,0,0",
            dspOrder = prefs[Keys.dspOrder] ?: "replaygain,eq,channel,volume",
            preferredDeviceId = prefs[Keys.preferredDeviceId] ?: -1,
            resumeOnStart = prefs[Keys.resumeOnStart] ?: true,
            librarySort = prefs[Keys.librarySort]?.let { runCatching { LibrarySort.valueOf(it) }.getOrNull() }
                ?: LibrarySort.Title,
            scanMinDurationSec = prefs[Keys.scanMinDurationSec] ?: 1,
            hiddenFolders = prefs[Keys.hiddenFolders].orEmpty(),
            lockScreenLyrics = prefs[Keys.lockScreenLyrics] ?: false,
            eqPreset = prefs[Keys.eqPreset]?.let { runCatching { EqPreset.valueOf(it) }.getOrNull() }
                ?: EqPreset.Flat,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(current())
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.dynamicAlbumColor] = next.dynamicAlbumColor
            prefs[Keys.pureBlackDark] = next.pureBlackDark
            prefs[Keys.palette] = next.palette.name
            prefs[Keys.autoFetchMetadata] = next.autoFetchMetadata
            prefs[Keys.autoFetchLyrics] = next.autoFetchLyrics
            prefs[Keys.defaultVisualMode] = next.defaultVisualMode.name
            prefs[Keys.themeMode] = next.themeMode.name
            prefs[Keys.glassMaterials] = next.glassMaterials
            prefs[Keys.gapless] = next.gapless
            prefs[Keys.crossfadeMs] = next.crossfadeMs
            prefs[Keys.replayGain] = next.replayGain
            prefs[Keys.equalizer] = next.equalizerEnabled
            prefs[Keys.followSampleRate] = next.followSampleRate
            prefs[Keys.exclusiveUsb] = next.exclusiveUsb
            prefs[Keys.dsdDop] = next.dsdDop
            prefs[Keys.lyricsOffsetMs] = next.lyricsOffsetMs
            prefs[Keys.playbackSpeed] = next.playbackSpeed
            prefs[Keys.playbackPitch] = next.playbackPitch
            prefs[Keys.sleepTimerMinutes] = next.sleepTimerMinutes
            prefs[Keys.httpApiEnabled] = next.httpApiEnabled
            prefs[Keys.httpApiLan] = next.httpApiLan
            prefs[Keys.httpApiToken] = next.httpApiToken
            prefs[Keys.visualizer] = next.visualizer
            prefs[Keys.floatingLyrics] = next.floatingLyrics
            prefs[Keys.musicBrainz] = next.musicBrainz
            prefs[Keys.chromecast] = next.chromecast
            prefs[Keys.skipSilence] = next.skipSilence
            prefs[Keys.channelMode] = next.channelMode
            prefs[Keys.eqBands] = next.eqBands
            prefs[Keys.dspOrder] = next.dspOrder
            prefs[Keys.preferredDeviceId] = next.preferredDeviceId
            prefs[Keys.resumeOnStart] = next.resumeOnStart
            prefs[Keys.librarySort] = next.librarySort.name
            prefs[Keys.scanMinDurationSec] = next.scanMinDurationSec
            prefs[Keys.hiddenFolders] = next.hiddenFolders
            prefs[Keys.lockScreenLyrics] = next.lockScreenLyrics
            prefs[Keys.eqPreset] = next.eqPreset.name
        }
    }

    suspend fun savePlaybackSnapshot(
        trackId: String?,
        positionMs: Long,
        repeatMode: RepeatMode,
        playing: Boolean,
    ) {
        context.settingsDataStore.edit { prefs ->
            if (trackId != null) prefs[Keys.lastTrackId] = trackId else prefs.remove(Keys.lastTrackId)
            prefs[Keys.lastPositionMs] = positionMs
            prefs[Keys.lastRepeatMode] = repeatMode.name
            prefs[Keys.lastWasPlaying] = playing
        }
    }

    suspend fun playbackSnapshot(): PlaybackSnapshot {
        val prefs = context.settingsDataStore.data.first()
        return PlaybackSnapshot(
            trackId = prefs[Keys.lastTrackId],
            positionMs = prefs[Keys.lastPositionMs] ?: 0L,
            repeatMode = prefs[Keys.lastRepeatMode]?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() }
                ?: RepeatMode.All,
            wasPlaying = prefs[Keys.lastWasPlaying] ?: false,
        )
    }

    suspend fun setPinHash(hash: String?) {
        context.settingsDataStore.edit { prefs ->
            if (hash.isNullOrBlank()) prefs.remove(Keys.pinHash) else prefs[Keys.pinHash] = hash
        }
    }

    suspend fun pinHash(): String? = context.settingsDataStore.data.first()[Keys.pinHash]
}

data class PlaybackSnapshot(
    val trackId: String?,
    val positionMs: Long,
    val repeatMode: RepeatMode,
    val wasPlaying: Boolean,
)
