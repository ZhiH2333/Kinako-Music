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
        val pauseAfterEachTrack = booleanPreferencesKey("pauseAfterEachTrack")
        val replayGainAlbumMode = booleanPreferencesKey("replayGainAlbumMode")
        val replayGainPreampDb = floatPreferencesKey("replayGainPreampDb")
        val peakProtect = booleanPreferencesKey("peakProtect")
        val parametricEq = booleanPreferencesKey("parametricEq")
        val sleepEndsAtMs = longPreferencesKey("sleepEndsAtMs")
        val reduceMotion = booleanPreferencesKey("reduceMotion")
        val pinRelockSeconds = intPreferencesKey("pinRelockSeconds")
        val dlnaCast = booleanPreferencesKey("dlnaCast")
        val dataSaver = booleanPreferencesKey("dataSaver")
        val uiLanguage = stringPreferencesKey("uiLanguage")
        val discoveryEnabled = booleanPreferencesKey("discoveryEnabled")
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
            visualizer = prefs[Keys.visualizer] ?: true,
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
            pauseAfterEachTrack = prefs[Keys.pauseAfterEachTrack] ?: false,
            replayGainAlbumMode = prefs[Keys.replayGainAlbumMode] ?: false,
            replayGainPreampDb = prefs[Keys.replayGainPreampDb] ?: 0f,
            peakProtect = prefs[Keys.peakProtect] ?: true,
            parametricEq = prefs[Keys.parametricEq] ?: false,
            sleepEndsAtMs = prefs[Keys.sleepEndsAtMs] ?: 0L,
            reduceMotion = prefs[Keys.reduceMotion] ?: false,
            pinRelockSeconds = prefs[Keys.pinRelockSeconds] ?: 0,
            dlnaCast = prefs[Keys.dlnaCast] ?: false,
            dataSaver = prefs[Keys.dataSaver] ?: false,
            uiLanguage = prefs[Keys.uiLanguage] ?: "system",
            discoveryEnabled = prefs[Keys.discoveryEnabled] ?: false,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = settingsFrom(prefs)
            val next = transform(current)
            if (next.dynamicAlbumColor != current.dynamicAlbumColor) prefs[Keys.dynamicAlbumColor] = next.dynamicAlbumColor
            if (next.pureBlackDark != current.pureBlackDark) prefs[Keys.pureBlackDark] = next.pureBlackDark
            if (next.palette != current.palette) prefs[Keys.palette] = next.palette.name
            if (next.autoFetchMetadata != current.autoFetchMetadata) prefs[Keys.autoFetchMetadata] = next.autoFetchMetadata
            if (next.autoFetchLyrics != current.autoFetchLyrics) prefs[Keys.autoFetchLyrics] = next.autoFetchLyrics
            if (next.defaultVisualMode != current.defaultVisualMode) prefs[Keys.defaultVisualMode] = next.defaultVisualMode.name
            if (next.themeMode != current.themeMode) prefs[Keys.themeMode] = next.themeMode.name
            if (next.glassMaterials != current.glassMaterials) prefs[Keys.glassMaterials] = next.glassMaterials
            if (next.gapless != current.gapless) prefs[Keys.gapless] = next.gapless
            if (next.crossfadeMs != current.crossfadeMs) prefs[Keys.crossfadeMs] = next.crossfadeMs
            if (next.replayGain != current.replayGain) prefs[Keys.replayGain] = next.replayGain
            if (next.equalizerEnabled != current.equalizerEnabled) prefs[Keys.equalizer] = next.equalizerEnabled
            if (next.followSampleRate != current.followSampleRate) prefs[Keys.followSampleRate] = next.followSampleRate
            if (next.exclusiveUsb != current.exclusiveUsb) prefs[Keys.exclusiveUsb] = next.exclusiveUsb
            if (next.dsdDop != current.dsdDop) prefs[Keys.dsdDop] = next.dsdDop
            if (next.lyricsOffsetMs != current.lyricsOffsetMs) prefs[Keys.lyricsOffsetMs] = next.lyricsOffsetMs
            if (next.playbackSpeed != current.playbackSpeed) prefs[Keys.playbackSpeed] = next.playbackSpeed
            if (next.playbackPitch != current.playbackPitch) prefs[Keys.playbackPitch] = next.playbackPitch
            if (next.sleepTimerMinutes != current.sleepTimerMinutes) prefs[Keys.sleepTimerMinutes] = next.sleepTimerMinutes
            if (next.httpApiEnabled != current.httpApiEnabled) prefs[Keys.httpApiEnabled] = next.httpApiEnabled
            if (next.httpApiLan != current.httpApiLan) prefs[Keys.httpApiLan] = next.httpApiLan
            if (next.httpApiToken != current.httpApiToken) prefs[Keys.httpApiToken] = next.httpApiToken
            if (next.visualizer != current.visualizer) prefs[Keys.visualizer] = next.visualizer
            if (next.floatingLyrics != current.floatingLyrics) prefs[Keys.floatingLyrics] = next.floatingLyrics
            if (next.musicBrainz != current.musicBrainz) prefs[Keys.musicBrainz] = next.musicBrainz
            if (next.chromecast != current.chromecast) prefs[Keys.chromecast] = next.chromecast
            if (next.skipSilence != current.skipSilence) prefs[Keys.skipSilence] = next.skipSilence
            if (next.channelMode != current.channelMode) prefs[Keys.channelMode] = next.channelMode
            if (next.eqBands != current.eqBands) prefs[Keys.eqBands] = next.eqBands
            if (next.dspOrder != current.dspOrder) prefs[Keys.dspOrder] = next.dspOrder
            if (next.preferredDeviceId != current.preferredDeviceId) prefs[Keys.preferredDeviceId] = next.preferredDeviceId
            if (next.resumeOnStart != current.resumeOnStart) prefs[Keys.resumeOnStart] = next.resumeOnStart
            if (next.librarySort != current.librarySort) prefs[Keys.librarySort] = next.librarySort.name
            if (next.scanMinDurationSec != current.scanMinDurationSec) prefs[Keys.scanMinDurationSec] = next.scanMinDurationSec
            if (next.hiddenFolders != current.hiddenFolders) prefs[Keys.hiddenFolders] = next.hiddenFolders
            if (next.lockScreenLyrics != current.lockScreenLyrics) prefs[Keys.lockScreenLyrics] = next.lockScreenLyrics
            if (next.eqPreset != current.eqPreset) prefs[Keys.eqPreset] = next.eqPreset.name
            if (next.pauseAfterEachTrack != current.pauseAfterEachTrack) prefs[Keys.pauseAfterEachTrack] = next.pauseAfterEachTrack
            if (next.replayGainAlbumMode != current.replayGainAlbumMode) prefs[Keys.replayGainAlbumMode] = next.replayGainAlbumMode
            if (next.replayGainPreampDb != current.replayGainPreampDb) prefs[Keys.replayGainPreampDb] = next.replayGainPreampDb
            if (next.peakProtect != current.peakProtect) prefs[Keys.peakProtect] = next.peakProtect
            if (next.parametricEq != current.parametricEq) prefs[Keys.parametricEq] = next.parametricEq
            if (next.sleepEndsAtMs != current.sleepEndsAtMs) prefs[Keys.sleepEndsAtMs] = next.sleepEndsAtMs
            if (next.reduceMotion != current.reduceMotion) prefs[Keys.reduceMotion] = next.reduceMotion
            if (next.pinRelockSeconds != current.pinRelockSeconds) prefs[Keys.pinRelockSeconds] = next.pinRelockSeconds
            if (next.dlnaCast != current.dlnaCast) prefs[Keys.dlnaCast] = next.dlnaCast
            if (next.dataSaver != current.dataSaver) prefs[Keys.dataSaver] = next.dataSaver
            if (next.uiLanguage != current.uiLanguage) prefs[Keys.uiLanguage] = next.uiLanguage
            if (next.discoveryEnabled != current.discoveryEnabled) prefs[Keys.discoveryEnabled] = next.discoveryEnabled
        }
    }

    private fun settingsFrom(prefs: androidx.datastore.preferences.core.Preferences): AppSettings =
        AppSettings(
            dynamicAlbumColor = prefs[Keys.dynamicAlbumColor] ?: true,
            pureBlackDark = prefs[Keys.pureBlackDark] ?: false,
            palette = prefs[Keys.palette]?.let { runCatching { PaletteChoice.valueOf(it) }.getOrNull() } ?: PaletteChoice.Expressive,
            autoFetchMetadata = prefs[Keys.autoFetchMetadata] ?: false,
            autoFetchLyrics = prefs[Keys.autoFetchLyrics] ?: false,
            defaultVisualMode = prefs[Keys.defaultVisualMode]?.let { runCatching { PlayerVisualMode.valueOf(it) }.getOrNull() } ?: PlayerVisualMode.Cover,
            themeMode = prefs[Keys.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.Dark,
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
            visualizer = prefs[Keys.visualizer] ?: true,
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
            librarySort = prefs[Keys.librarySort]?.let { runCatching { LibrarySort.valueOf(it) }.getOrNull() } ?: LibrarySort.Title,
            scanMinDurationSec = prefs[Keys.scanMinDurationSec] ?: 1,
            hiddenFolders = prefs[Keys.hiddenFolders].orEmpty(),
            lockScreenLyrics = prefs[Keys.lockScreenLyrics] ?: false,
            eqPreset = prefs[Keys.eqPreset]?.let { runCatching { EqPreset.valueOf(it) }.getOrNull() } ?: EqPreset.Flat,
            pauseAfterEachTrack = prefs[Keys.pauseAfterEachTrack] ?: false,
            replayGainAlbumMode = prefs[Keys.replayGainAlbumMode] ?: false,
            replayGainPreampDb = prefs[Keys.replayGainPreampDb] ?: 0f,
            peakProtect = prefs[Keys.peakProtect] ?: true,
            parametricEq = prefs[Keys.parametricEq] ?: false,
            sleepEndsAtMs = prefs[Keys.sleepEndsAtMs] ?: 0L,
            reduceMotion = prefs[Keys.reduceMotion] ?: false,
            pinRelockSeconds = prefs[Keys.pinRelockSeconds] ?: 0,
            dlnaCast = prefs[Keys.dlnaCast] ?: false,
            dataSaver = prefs[Keys.dataSaver] ?: false,
            uiLanguage = prefs[Keys.uiLanguage] ?: "system",
            discoveryEnabled = prefs[Keys.discoveryEnabled] ?: false,
        )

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
