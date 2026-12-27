package com.example.music.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.Equalizer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.music.MainActivity
import com.example.music.RepeatMode
import com.example.music.Song
import com.example.music.audio.AudioPipeline
import com.example.music.audio.DspSettings
import com.example.music.audio.PcmAudioEngine
import com.example.music.audio.SpectrumAnalyzer
import com.example.music.audio.applySpeedPitch
import com.example.music.data.SettingsStore
import com.example.music.library.LibraryRepository
import com.example.music.library.PlayCountGate
import com.example.music.lyrics.FloatingLyricsService
import com.example.music.parseLrc
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import io.github.anilbeesetti.nextlib.media3ext.ffdecoder.NextRenderersFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

@UnstableApi
class PlaybackService : MediaLibraryService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: ExoPlayer
    private var crossfadePlayer: ExoPlayer? = null
    private lateinit var repository: LibraryRepository
    private lateinit var settingsStore: SettingsStore
    private var session: MediaLibrarySession? = null
    private var queue = QueueSnapshot()
    private var songsById: Map<String, Song> = emptyMap()
    private var equalizer: Equalizer? = null
    private var sleepJob: Job? = null
    private var sleepEndsAtMs: Long = 0L
    private var sleepVolumeBefore: Float = 1f
    private var lyricLine: String = ""
    private var persistJob: Job? = null
    private var analysisJob: Job? = null
    private var abStartMs: Long? = null
    private var abEndMs: Long? = null
    private var abEntryId: String? = null
    private var countedEntryId: String? = null
    private var abJob: Job? = null
    private var sleepSongsLeft: Int = 0
    private var lastLyricPublished: String = ""
    private var floatingStarted = false
    private var decoderName: String = "未知"
    private var lastQueueVersionSaved: Long = -1L
    @Volatile private var spectrumWanted: Boolean = false
    @Volatile private var spectrumForeground: Boolean = true
    @Volatile private var visualizerPref: Boolean = true
    @Volatile private var cachedCrossfadeMs: Int = 0
    private var crossfadeJob: Job? = null
    private var lyricJob: Job? = null
    private var fadeDsp: com.example.music.audio.DspProcessor? = null
    private var fadeTap: com.example.music.audio.PcmTapProcessor? = null
    private val analyzer = SpectrumAnalyzer()
    private val audioManager by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }

    override fun onCreate() {
        super.onCreate()
        repository = LibraryRepository(this)
        settingsStore = SettingsStore(this)
        player = buildPlayer()
        player.addListener(playerListener)
        player.addAnalyticsListener(object : androidx.media3.exoplayer.analytics.AnalyticsListener {
            override fun onAudioDecoderInitialized(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long,
            ) {
                setDecoderName(decoderName)
            }
        })
        val activityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaLibrarySession.Builder(this, player, libraryCallback)
            .setSessionActivity(activityIntent)
            .build()
        audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        scope.launch { restoreState() }
        persistJob = scope.launch {
            while (isActive) {
                delay(10_000L)
                persistProgress()
            }
        }
        analysisJob = scope.launch(Dispatchers.Default) { analysisLoop() }
        crossfadeJob = scope.launch { crossfadeLoop() }
        lyricJob = scope.launch { lyricLoop() }
    }

    private fun setDecoderName(name: String) {
        decoderName = name
    }

    private fun buildPlayer(
        dsp: com.example.music.audio.DspProcessor = PcmAudioEngine.dsp,
        tap: com.example.music.audio.PcmTapProcessor = PcmAudioEngine.tap,
    ): ExoPlayer {
        val serviceContext = this
        val renderers = object : NextRenderersFactory(serviceContext) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(dsp, tap))
                    .build()
            }
        }.apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            setEnableDecoderFallback(true)
        }
        return ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.getBooleanExtra(AlarmReceiver.EXTRA_AUTOPLAY, false) == true && queue.entries.isNotEmpty()) {
            player.play()
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady) stopSelf()
    }

    override fun onDestroy() {
        persistJob?.cancel()
        analysisJob?.cancel()
        crossfadeJob?.cancel()
        lyricJob?.cancel()
        runBlocking {
            persistProgress()
            persistQueueIfNeeded(force = true)
        }
        equalizer?.release()
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
        session?.release()
        crossfadePlayer?.release()
        player.release()
        scope.cancel()
        super.onDestroy()
    }

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            scope.launch { applyLiveAudioSettings() }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            scope.launch { applyLiveAudioSettings() }
        }
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo) =
            sessionCallback.onConnect(session, controller)

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ) = sessionCallback.onCustomCommand(session, controller, customCommand, args)

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ) = Futures.immediateFuture(
            LibraryResult.ofItem(
                MediaItem.Builder().setMediaId("root").setMediaMetadata(
                    MediaMetadata.Builder().setTitle("Kinako").setIsBrowsable(true).setIsPlayable(false).build(),
                ).build(),
                params,
            ),
        )

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val songs = runBlocking { repository.allSongs() }
            val items = when (parentId) {
                "root" -> listOf(
                    browseFolder("recent", "最近播放"),
                    browseFolder("favorites", "收藏"),
                    browseFolder("albums", "专辑"),
                    browseFolder("artists", "艺人"),
                )
                "favorites" -> songs.filter { it.favorite }.map { it.toMediaItem(it.id) }
                "recent" -> songs.filter { it.lastPlayedAt > 0 }.sortedByDescending { it.lastPlayedAt }.map { it.toMediaItem(it.id) }
                "albums" -> songs.map { it.album }.distinct().map { browseFolder("album:$it", it) }
                "artists" -> songs.map { it.displayAlbumArtist }.distinct().map { browseFolder("artist:$it", it) }
                else -> when {
                    parentId.startsWith("album:") -> songs.filter { it.album == parentId.removePrefix("album:") }.map { it.toMediaItem(it.id) }
                    parentId.startsWith("artist:") -> songs.filter { it.displayAlbumArtist == parentId.removePrefix("artist:") }.map { it.toMediaItem(it.id) }
                    else -> emptyList()
                }
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
        }
    }

    private fun browseFolder(id: String, title: String): MediaItem =
        MediaItem.Builder().setMediaId(id).setMediaMetadata(
            MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false).build(),
        ).build()

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_SET_QUEUE, Bundle.EMPTY))
                .add(SessionCommand(CMD_PLAY_NEXT, Bundle.EMPTY))
                .add(SessionCommand(CMD_APPEND, Bundle.EMPTY))
                .add(SessionCommand(CMD_APPEND_MANY, Bundle.EMPTY))
                .add(SessionCommand(CMD_MOVE, Bundle.EMPTY))
                .add(SessionCommand(CMD_REMOVE, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_MODE, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_SHUFFLE, Bundle.EMPTY))
                .add(SessionCommand(CMD_SLEEP, Bundle.EMPTY))
                .add(SessionCommand(CMD_AB, Bundle.EMPTY))
                .add(SessionCommand(CMD_SPEED, Bundle.EMPTY))
                .add(SessionCommand(CMD_AUDIO, Bundle.EMPTY))
                .add(SessionCommand(CMD_CLEAR_QUEUE, Bundle.EMPTY))
                .add(SessionCommand(CMD_LYRIC_LINE, Bundle.EMPTY))
                .add(SessionCommand(CMD_SPECTRUM, Bundle.EMPTY))
                .add(SessionCommand(CMD_SELECT, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            val future = SettableFuture.create<SessionResult>()
            scope.launch {
                val result = runCatching { handleCommand(customCommand.customAction, args) }
                val extras = Bundle().apply {
                    putLong(EXTRA_VERSION, queue.version)
                    putString(EXTRA_ERROR, result.exceptionOrNull()?.message)
                    putStringArrayList(EXTRA_ENTRY_IDS, ArrayList(queue.playIds))
                    putString(EXTRA_CURRENT_ENTRY, queue.currentEntryId)
                    putBoolean(EXTRA_SHUFFLE, queue.shuffleEnabled)
                    putString(EXTRA_MODE, QueueEngine.displayMode(queue).name)
                    putLong(EXTRA_SLEEP_ENDS, sleepEndsAtMs)
                    putString(EXTRA_DECODER, decoderName)
                }
                future.set(
                    SessionResult(
                        if (result.isSuccess) SessionResult.RESULT_SUCCESS else androidx.media3.session.SessionError.ERROR_UNKNOWN,
                        extras,
                    ),
                )
            }
            return future
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val entryId = mediaItem?.mediaId ?: return
            if (queue.entry(entryId) != null) {
                queue = QueueEngine.selectEntry(queue, entryId)
            }
            if (abEntryId != null && abEntryId != entryId) clearAb()
            scope.launch { applyTrackGain(entryId) }
            countedEntryId = null
            maybeCountNaturalTransition(reason)
            publishLyrics(force = true)
            scope.launch { persistProgress(); persistQueueIfNeeded() }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                scope.launch { onTrackEnded() }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            scope.launch { persistProgress() }
            if (!isPlaying) {
                crossfadePlayer?.pause()
            } else if (crossfadePlayer != null && cachedCrossfadeMs > 0) {
                crossfadePlayer?.play()
            }
            refreshSpectrumCapture()
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            scope.launch { refreshEqualizer(audioSessionId) }
        }

        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            enforceAbLoop()
        }
    }

    private suspend fun handleCommand(action: String, args: Bundle) {
        when (action) {
            CMD_SET_QUEUE -> {
                val ids = args.getStringArrayList(EXTRA_IDS).orEmpty()
                val startId = args.getString(EXTRA_START_ID)
                val startIndex = startId?.let { ids.indexOf(it) }?.takeIf { it >= 0 } ?: 0
                val play = args.getBoolean(EXTRA_PLAY, true)
                songsById = repository.songsByIds(ids.distinct()).associateBy { it.id }
                queue = QueueEngine.replace(ids, startIndex, QueueEngine.displayMode(queue))
                applyQueueToPlayer(playWhenReady = play, seekMs = args.getLong(EXTRA_SEEK_MS, 0L), rebuild = true)
                persistQueueIfNeeded(force = true)
            }
            CMD_PLAY_NEXT -> args.getString(EXTRA_ID)?.let { id ->
                songsById = songsById + repository.songsByIds(listOf(id)).associateBy { it.id }
                val before = queue
                queue = QueueEngine.playNext(queue, id)
                insertNewEntries(before)
                persistQueueIfNeeded(force = true)
            }
            CMD_APPEND -> args.getString(EXTRA_ID)?.let { id ->
                songsById = songsById + repository.songsByIds(listOf(id)).associateBy { it.id }
                val before = queue
                queue = QueueEngine.append(queue, id)
                insertNewEntries(before)
                persistQueueIfNeeded(force = true)
            }
            CMD_APPEND_MANY -> {
                val ids = args.getStringArrayList(EXTRA_IDS).orEmpty()
                songsById = songsById + repository.songsByIds(ids).associateBy { it.id }
                val before = queue
                queue = QueueEngine.appendAll(queue, ids)
                insertNewEntries(before)
                persistQueueIfNeeded(force = true)
            }
            CMD_MOVE -> {
                val expected = args.getLong(EXTRA_VERSION, queue.version)
                if (expected != queue.version) error("队列已变化，请刷新后再移动")
                queue = QueueEngine.move(queue, args.getInt(EXTRA_FROM), args.getInt(EXTRA_TO))
                applyQueueToPlayer(playWhenReady = player.playWhenReady, seekMs = player.currentPosition, rebuild = true, keepPosition = true)
                persistQueueIfNeeded(force = true)
            }
            CMD_REMOVE -> {
                val expected = args.getLong(EXTRA_VERSION, queue.version)
                if (args.containsKey(EXTRA_VERSION) && expected != queue.version) error("队列已变化，请刷新后再删除")
                val removingCurrent = queue.playIds.getOrNull(args.getInt(EXTRA_FROM)) == queue.currentEntryId
                val keepPosition = player.currentPosition
                queue = QueueEngine.removeAt(queue, args.getInt(EXTRA_FROM))
                if (queue.entries.isEmpty()) {
                    applyQueueToPlayer(playWhenReady = false, seekMs = 0L, rebuild = true)
                } else if (removingCurrent) {
                    applyQueueToPlayer(playWhenReady = player.playWhenReady, seekMs = 0L, rebuild = true)
                } else {
                    applyQueueToPlayer(playWhenReady = player.playWhenReady, seekMs = keepPosition, rebuild = true, keepPosition = true)
                }
                persistQueueIfNeeded(force = true)
            }
            CMD_SELECT -> {
                val entryId = args.getString(EXTRA_ENTRY_ID) ?: return
                queue = QueueEngine.selectEntry(queue, entryId)
                val index = queue.playIds.indexOf(entryId)
                if (index >= 0) {
                    player.seekTo(index, 0L)
                    player.play()
                }
            }
            CMD_SET_MODE -> {
                val mode = args.getString(EXTRA_MODE)?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() } ?: RepeatMode.All
                queue = QueueEngine.setMode(queue, mode)
                applyRepeatToPlayer()
                applyQueueToPlayer(playWhenReady = player.playWhenReady, seekMs = player.currentPosition, rebuild = true, keepPosition = true)
                persistQueueIfNeeded(force = true)
            }
            CMD_SET_SHUFFLE -> {
                queue = QueueEngine.setShuffle(queue, args.getBoolean(EXTRA_SHUFFLE))
                applyQueueToPlayer(playWhenReady = player.playWhenReady, seekMs = player.currentPosition, rebuild = true, keepPosition = true)
                persistQueueIfNeeded(force = true)
            }
            CMD_SLEEP -> handleSleep(args)
            CMD_LYRIC_LINE -> {
                lyricLine = args.getString(EXTRA_LYRIC_LINE).orEmpty()
                applyLyricMetadata()
            }
            CMD_AB -> handleAb(args)
            CMD_SPEED -> player.applySpeedPitch(args.getFloat(EXTRA_SPEED, 1f), args.getFloat(EXTRA_PITCH, 1f))
            CMD_AUDIO -> applyLiveAudioSettings()
            CMD_CLEAR_QUEUE -> {
                queue = QueueSnapshot(repeatMode = queue.repeatMode, shuffleEnabled = queue.shuffleEnabled, version = queue.version + 1)
                applyQueueToPlayer(playWhenReady = false, seekMs = 0L, rebuild = true)
                persistQueueIfNeeded(force = true)
            }
            CMD_SPECTRUM -> {
                spectrumWanted = args.getBoolean(EXTRA_SPECTRUM_ON, false)
                if (args.containsKey(EXTRA_SPECTRUM_FOREGROUND)) {
                    spectrumForeground = args.getBoolean(EXTRA_SPECTRUM_FOREGROUND, true)
                }
                refreshSpectrumCapture()
            }
        }
        persistProgress()
        publishStateExtras()
    }

    private fun handleSleep(args: Bundle) {
        val minutes = args.getInt(EXTRA_MINUTES)
        val songs = args.getInt(EXTRA_SLEEP_SONGS)
        val cancel = args.getBoolean(EXTRA_SLEEP_CANCEL, false) || (minutes <= 0 && songs <= 0)
        sleepJob?.cancel()
        if (cancel) {
            sleepSongsLeft = 0
            sleepEndsAtMs = 0L
            player.volume = sleepVolumeBefore
            return
        }
        sleepSongsLeft = songs.coerceAtLeast(0)
        sleepVolumeBefore = player.volume.coerceAtLeast(0.2f)
        sleepEndsAtMs = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        if (minutes > 0) {
            sleepJob = scope.launch {
                val total = minutes * 60_000L
                val fade = 8_000L
                if (total > fade) delay(total - fade)
                val startVolume = player.volume
                val steps = 16
                val wait = (if (total > fade) fade else total) / steps
                repeat(steps) { step ->
                    delay(wait.coerceAtLeast(1L))
                    player.volume = (startVolume * (1f - (step + 1) / steps.toFloat())).coerceAtLeast(0.02f)
                }
                player.pause()
                player.volume = sleepVolumeBefore
                sleepEndsAtMs = 0L
            }
        }
    }

    private fun handleAb(args: Bundle) {
        if (args.getBoolean(EXTRA_AB_CLEAR)) {
            clearAb()
            return
        }
        val start = args.getLong(EXTRA_AB_START)
        val end = args.getLong(EXTRA_AB_END)
        if (end <= start) error("B 点必须晚于 A 点")
        abStartMs = start
        abEndMs = end
        abEntryId = queue.currentEntryId
        startAbWatcher()
    }

    private fun clearAb() {
        abStartMs = null
        abEndMs = null
        abEntryId = null
        abJob?.cancel()
    }

    private suspend fun restoreState() {
        val settings = settingsStore.current()
        val snapshot = settingsStore.playbackSnapshot()
        queue = repository.loadQueueSnapshot()
        if (queue.entries.isEmpty()) {
            val ids = repository.loadQueue()
            queue = QueueEngine.replace(ids, ids.indexOf(snapshot.trackId).coerceAtLeast(0), snapshot.repeatMode)
        }
        songsById = repository.songsByIds(queue.trackIds.distinct()).associateBy { it.id }
        player.applySpeedPitch(settings.playbackSpeed, settings.playbackPitch)
        player.skipSilenceEnabled = settings.skipSilence
        AudioPipeline.applyPreferredDevice(player, this, settings.preferredDeviceId)
        applyRepeatToPlayer()
        if (queue.entries.isNotEmpty() && settings.resumeOnStart) {
            applyQueueToPlayer(playWhenReady = snapshot.wasPlaying, seekMs = snapshot.positionMs, rebuild = true)
        }
        applyLiveAudioSettings()
        if (settings.sleepEndsAtMs > System.currentTimeMillis()) {
            val remainMin = ((settings.sleepEndsAtMs - System.currentTimeMillis()) / 60_000L).toInt().coerceAtLeast(1)
            handleSleep(Bundle().apply { putInt(EXTRA_MINUTES, remainMin) })
        }
        publishStateExtras()
    }

    private suspend fun applyLiveAudioSettings() {
        val settings = settingsStore.current()
        player.skipSilenceEnabled = settings.skipSilence
        player.setPauseAtEndOfMediaItems(settings.pauseAfterEachTrack)
        AudioPipeline.applyPreferredDevice(player, this, settings.preferredDeviceId)
        refreshEqualizer(player.audioSessionId)
        val song = queue.currentId?.let { songsById[it] }
        PcmAudioEngine.dsp.settings = DspSettings(
            replayGain = settings.replayGain,
            replayGainAlbumMode = settings.replayGainAlbumMode,
            replayGainTrackDb = song?.replayGainTrack,
            replayGainAlbumDb = song?.replayGainAlbum,
            preampDb = settings.replayGainPreampDb,
            peakProtect = settings.peakProtect,
            equalizerEnabled = settings.equalizerEnabled,
            eqBandsDb = settings.eqBands.split(',').map { it.trim().toFloatOrNull() ?: 0f }.toFloatArray(),
            parametric = settings.parametricEq,
            mono = settings.channelMode == "mono",
            dspOrder = settings.dspOrder,
            volume = 1f,
        )
        cachedCrossfadeMs = settings.crossfadeMs
        visualizerPref = settings.visualizer
        refreshSpectrumCapture()
        player.currentMediaItem?.mediaId?.let { applyTrackGain(it) }
    }

    private fun refreshSpectrumCapture() {
        val allow = SpectrumCapturePolicy.shouldCapture(
            spectrumWanted = spectrumWanted,
            visualizerPref = visualizerPref,
            playing = player.isPlaying,
            uiVisible = spectrumWanted,
            foreground = spectrumForeground,
            pcmObservable = true,
        )
        PcmAudioEngine.tap.capturing = allow
        if (!allow) {
            analyzer.reset()
            SpectrumStore.publish(null)
        }
    }

    private fun startAbWatcher() {
        abJob?.cancel()
        abJob = scope.launch {
            while (isActive && abStartMs != null && abEndMs != null && abEntryId == queue.currentEntryId) {
                enforceAbLoop()
                delay(200L)
            }
        }
    }

    private fun insertNewEntries(before: QueueSnapshot) {
        val added = queue.playIds.filter { it !in before.playIds }
        added.forEach { entryId ->
            val song = queue.entry(entryId)?.trackId?.let { songsById[it] } ?: return@forEach
            val index = queue.playIds.indexOf(entryId)
            player.addMediaItem(index, song.toMediaItem(entryId))
        }
        if (before.entries.isEmpty() && queue.entries.isNotEmpty()) {
            applyQueueToPlayer(playWhenReady = true, seekMs = 0L, rebuild = true)
        }
    }

    private fun applyQueueToPlayer(playWhenReady: Boolean, seekMs: Long, rebuild: Boolean, keepPosition: Boolean = false) {
        val ordered = queue.visibleEntries().mapNotNull { entry -> songsById[entry.trackId]?.toMediaItem(entry.entryId) }
        if (ordered.isEmpty()) {
            player.stop()
            player.clearMediaItems()
            return
        }
        val startIndex = queue.index.coerceIn(ordered.indices)
        val position = if (keepPosition) seekMs else seekMs
        if (rebuild) {
            player.setMediaItems(ordered, startIndex, position.coerceAtLeast(0L))
            player.prepare()
        }
        player.playWhenReady = playWhenReady
        applyRepeatToPlayer()
    }

    private fun applyRepeatToPlayer() {
        player.repeatMode = when (queue.repeatMode) {
            RepeatMode.One -> Player.REPEAT_MODE_ONE
            RepeatMode.All, RepeatMode.Shuffle -> Player.REPEAT_MODE_ALL
            RepeatMode.Sequential -> Player.REPEAT_MODE_OFF
        }
        player.shuffleModeEnabled = false
    }

    private fun maybeCountNaturalTransition(reason: Int) {
        if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && reason != Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) return
        if (sleepSongsLeft > 0) {
            sleepSongsLeft -= 1
            if (sleepSongsLeft == 0) player.pause()
        }
    }

    private suspend fun onTrackEnded() {
        val entryId = player.currentMediaItem?.mediaId
        val trackId = entryId?.let { queue.entry(it)?.trackId }
        if (trackId != null && PlayCountGate.shouldCount(countedEntryId, entryId, player.currentPosition, ended = true)) {
            countedEntryId = entryId
            repository.recordPlay(trackId, player.duration.coerceAtLeast(0L))
        }
        if (sleepSongsLeft > 0 && queue.repeatMode == RepeatMode.Sequential && queue.index >= queue.playIds.lastIndex) {
            sleepSongsLeft -= 1
            if (sleepSongsLeft == 0) player.pause()
        }
        if (queue.repeatMode == RepeatMode.Sequential && queue.index >= queue.playIds.lastIndex) {
            player.pause()
        }
    }

    private suspend fun applyTrackGain(entryId: String) {
        val settings = settingsStore.current()
        val song = queue.entry(entryId)?.trackId?.let { songsById[it] ?: repository.song(it) }
        maybeStartCrossfade(settings.crossfadeMs, song)
        val trackId = song?.id
        if (trackId != null && PlayCountGate.shouldCount(countedEntryId, entryId, player.currentPosition, ended = false)) {
            countedEntryId = entryId
            repository.recordPlay(trackId, player.duration.coerceAtLeast(0L))
        }
    }

    private fun maybeStartCrossfade(crossfadeMs: Int, song: Song?) {
        if (crossfadeMs <= 0 || song == null) {
            crossfadePlayer?.stop()
            return
        }
        // Dual-player overlap is started from the persist loop when remaining time is within the window.
    }

    private fun enforceAbLoop() {
        if (abEntryId != null && abEntryId != queue.currentEntryId) {
            clearAb()
            return
        }
        val start = abStartMs ?: return
        val end = abEndMs ?: return
        if (end <= start) return
        if (player.currentPosition >= end) player.seekTo(start)
    }

    private suspend fun refreshEqualizer(sessionId: Int) {
        equalizer?.release()
        val settings = settingsStore.current()
        val hardware = AudioPipeline.hardwareEqBands(sessionId)
        equalizer = AudioPipeline.applyEqualizer(sessionId, settings.equalizerEnabled && !settings.parametricEq, settings.eqBands)
        if (hardware.isNotEmpty()) {
            PcmAudioEngine.dsp.settings = PcmAudioEngine.dsp.settings.copy(eqCentersHz = hardware)
        }
    }

    private suspend fun persistProgress() {
        val id = queue.currentId
        settingsStore.savePlaybackSnapshot(
            trackId = id,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            repeatMode = QueueEngine.displayMode(queue),
            playing = player.isPlaying,
        )
        enforceAbLoop()
        KinakoWidget.refresh(this, songsById[id]?.title ?: "Kinako", songsById[id]?.artist ?: "打开播放器")
    }

    private suspend fun lyricLoop() {
        while (scope.isActive) {
            publishLyrics()
            val settings = settingsStore.current()
            val song = queue.currentId?.let { songsById[it] }
            val document = com.example.music.lyrics.LyricsStore.current?.takeIf { it.songId == song?.id }?.document
            val lines = document?.lines ?: song?.lyricsText?.let { parseLrc(it) }.orEmpty()
            val delayMs = if (song == null || lines.isEmpty() || !player.isPlaying) {
                400L
            } else {
                com.example.music.shared.LyricsTimeline.delayUntilNextSwitchMs(
                    lines,
                    player.currentPosition,
                    settings.lyricsOffsetMs,
                    song.lyricsOffsetMs,
                    player.playbackParameters.speed,
                ) ?: 400L
            }
            delay(delayMs.coerceIn(40L, 1_000L))
        }
    }

    private suspend fun crossfadeLoop() {
        while (scope.isActive) {
            applyCrossfadeTick()
            delay(50L)
        }
    }

    private suspend fun persistQueueIfNeeded(force: Boolean = false) {
        if (!force && queue.version == lastQueueVersionSaved) return
        repository.saveQueueSnapshot(queue)
        lastQueueVersionSaved = queue.version
    }

    private fun applyCrossfadeTick() {
        val fade = cachedCrossfadeMs
        val nextIndex = queue.index + 1
        val nextEntry = queue.playIds.getOrNull(nextIndex)
        val nextSong = nextEntry?.let { queue.entry(it)?.trackId }?.let { songsById[it] }
        val currentSong = queue.currentId?.let { songsById[it] }
        val sameAlbum = currentSong != null && nextSong != null &&
            CrossfadeEngine.sameAlbumSkip(
                currentSong.album,
                currentSong.displayAlbumArtist,
                nextSong.album,
                nextSong.displayAlbumArtist,
            )
        val incoming = crossfadePlayer
        val tick = CrossfadeEngine.tick(
            fadeMs = fade,
            durationMs = player.duration,
            positionMs = player.currentPosition,
            playing = player.isPlaying,
            paused = !player.isPlaying,
            sameAlbum = sameAlbum || nextSong == null,
            incomingPlaying = incoming?.isPlaying == true,
            incomingPositionMs = incoming?.currentPosition ?: 0L,
        )
        if (tick.stopIncoming && !tick.handover) {
            incoming?.stop()
            player.volume = 1f
            return
        }
        if (!tick.overlapping) {
            if (tick.stopIncoming) incoming?.pause()
            if (!player.isPlaying) incoming?.pause()
            return
        }
        val other = incoming ?: run {
            val dsp = com.example.music.audio.DspProcessor().also { fadeDsp = it }
            val tap = com.example.music.audio.PcmTapProcessor().also { fadeTap = it }
            dsp.settings = PcmAudioEngine.dsp.settings
            buildPlayer(dsp, tap).also { crossfadePlayer = it }
        }
        if (nextSong != null && nextEntry != null && (tick.startIncoming || other.currentMediaItem?.mediaId != nextEntry)) {
            other.setMediaItem(nextSong.toMediaItem(nextEntry))
            other.prepare()
            other.play()
        }
        player.volume = tick.outgoingVolume
        other.volume = tick.incomingVolume
        if (tick.handover && nextEntry != null) {
            val handoverAt = other.currentPosition.coerceAtLeast(0L)
            other.volume = 1f
            player.volume = 1f
            player.seekTo(nextIndex, handoverAt)
            other.stop()
        }
    }

    private suspend fun analysisLoop() {
        val analyzerLocal = analyzer
        val scratch = FloatArray(4096 * 2)
        while (scope.isActive) {
            if (!PcmAudioEngine.tap.capturing) {
                delay(120L)
                continue
            }
            val channels = PcmAudioEngine.tap.channelCount.coerceAtLeast(1)
            val needed = 4096 * channels
            val buf = if (scratch.size >= needed) scratch else FloatArray(needed)
            val got = PcmAudioEngine.tap.ring.snapshot(buf)
            if (got >= needed) {
                val frame = analyzerLocal.analyze(buf, 4096, channels, PcmAudioEngine.tap.sampleRate, "decoded-pcm")
                SpectrumStore.publish(frame)
            }
            delay(33L)
        }
    }

    private fun publishLyrics(force: Boolean = false) {
        scope.launch {
            val settings = settingsStore.current()
            val song = queue.currentId?.let { songsById[it] } ?: return@launch
            val document = com.example.music.lyrics.LyricsStore.current?.takeIf { it.songId == song.id }?.document
            val lines = document?.lines ?: parseLrc(song.lyricsText)
            val index = com.example.music.shared.LyricsTimeline.activeIndex(
                lines,
                player.currentPosition,
                settings.lyricsOffsetMs,
                song.lyricsOffsetMs,
            )
            val line = lines.getOrNull(index)?.text.orEmpty()
            if (!force && line == lastLyricPublished) return@launch
            lastLyricPublished = line
            if (settings.lockScreenLyrics) {
                lyricLine = line
                applyLyricMetadata()
            } else if (lyricLine.isNotEmpty()) {
                lyricLine = ""
                applyLyricMetadata()
            }
            if (settings.floatingLyrics) {
                startService(Intent(applicationContext, FloatingLyricsService::class.java).putExtra(FloatingLyricsService.EXTRA_TEXT, line))
                floatingStarted = true
            } else if (floatingStarted) {
                stopService(Intent(applicationContext, FloatingLyricsService::class.java))
                floatingStarted = false
            }
        }
    }

    private fun applyLyricMetadata() {
        val index = player.currentMediaItemIndex
        val item = player.currentMediaItem ?: return
        val song = queue.entry(item.mediaId)?.trackId?.let { songsById[it] } ?: return
        val metadata = item.mediaMetadata.buildUpon()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setSubtitle(lyricLine.ifBlank { song.artist })
            .setAlbumTitle(song.album)
            .setDisplayTitle(if (lyricLine.isBlank()) song.title else lyricLine)
            .build()
        player.replaceMediaItem(index, item.buildUpon().setMediaMetadata(metadata).build())
    }

    private fun publishStateExtras() {
        session?.setSessionExtras(
            Bundle().apply {
                putLong(EXTRA_VERSION, queue.version)
                putStringArrayList(EXTRA_ENTRY_IDS, ArrayList(queue.playIds))
                putStringArrayList(EXTRA_IDS, ArrayList(QueueEngine.orderedIds(queue)))
                putString(EXTRA_CURRENT_ENTRY, queue.currentEntryId)
                putBoolean(EXTRA_SHUFFLE, queue.shuffleEnabled)
                putString(EXTRA_MODE, QueueEngine.displayMode(queue).name)
                putLong(EXTRA_SLEEP_ENDS, sleepEndsAtMs)
                putString(EXTRA_DECODER, decoderName)
                putInt(EXTRA_SAMPLE_RATE, PcmAudioEngine.tap.sampleRate)
                putInt(EXTRA_CHANNELS, PcmAudioEngine.tap.channelCount)
            },
        )
    }

    companion object {
        const val CMD_SET_QUEUE = "kinako.set_queue"
        const val CMD_PLAY_NEXT = "kinako.play_next"
        const val CMD_APPEND = "kinako.append"
        const val CMD_APPEND_MANY = "kinako.append_many"
        const val CMD_MOVE = "kinako.move"
        const val CMD_REMOVE = "kinako.remove"
        const val CMD_SET_MODE = "kinako.set_mode"
        const val CMD_SET_SHUFFLE = "kinako.set_shuffle"
        const val CMD_SLEEP = "kinako.sleep"
        const val CMD_AB = "kinako.ab"
        const val CMD_SPEED = "kinako.speed"
        const val CMD_AUDIO = "kinako.audio"
        const val CMD_CLEAR_QUEUE = "kinako.clear_queue"
        const val CMD_LYRIC_LINE = "kinako.lyric_line"
        const val CMD_SPECTRUM = "kinako.spectrum"
        const val EXTRA_SPECTRUM_FOREGROUND = "spectrum_foreground"
        const val CMD_SELECT = "kinako.select"
        const val EXTRA_IDS = "ids"
        const val EXTRA_START_ID = "startId"
        const val EXTRA_ID = "id"
        const val EXTRA_PLAY = "play"
        const val EXTRA_SEEK_MS = "seekMs"
        const val EXTRA_FROM = "from"
        const val EXTRA_TO = "to"
        const val EXTRA_MODE = "mode"
        const val EXTRA_MINUTES = "minutes"
        const val EXTRA_SLEEP_SONGS = "sleepSongs"
        const val EXTRA_SLEEP_CANCEL = "sleepCancel"
        const val EXTRA_AB_START = "abStart"
        const val EXTRA_AB_END = "abEnd"
        const val EXTRA_AB_CLEAR = "abClear"
        const val EXTRA_SPEED = "speed"
        const val EXTRA_PITCH = "pitch"
        const val EXTRA_LYRIC_LINE = "lyricLine"
        const val EXTRA_SLEEP_ENDS = "sleepEnds"
        const val EXTRA_VERSION = "version"
        const val EXTRA_ERROR = "error"
        const val EXTRA_ENTRY_IDS = "entryIds"
        const val EXTRA_ENTRY_ID = "entryId"
        const val EXTRA_CURRENT_ENTRY = "currentEntry"
        const val EXTRA_SHUFFLE = "shuffle"
        const val EXTRA_SPECTRUM_ON = "spectrumOn"
        const val EXTRA_DECODER = "decoder"
        const val EXTRA_SAMPLE_RATE = "sampleRate"
        const val EXTRA_CHANNELS = "channels"
    }
}

object SpectrumStore {
    @Volatile
    var latest: com.example.music.audio.SpectrumFrame? = null
        private set

    fun publish(frame: com.example.music.audio.SpectrumFrame?) {
        latest = frame
    }
}

fun Song.toMediaItem(entryId: String = id): MediaItem {
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setTrackNumber(trackNumber.takeIf { it > 0 })
        .build()
    val playable = if (mediaUri.startsWith("smb://") || mediaUri.startsWith("http://") || mediaUri.startsWith("https://")) {
        runCatching {
            (com.example.music.MusicApplication.instance.streamProxy).playableUrl(mediaUri)
        }.getOrDefault(mediaUri)
    } else {
        mediaUri
    }
    val builder = MediaItem.Builder()
        .setMediaId(entryId)
        .setUri(playable)
        .setMediaMetadata(metadata)
        .setCustomCacheKey(id)
    if (cueStartMs > 0L || cueEndMs > 0L) {
        builder.setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(cueStartMs)
                .setEndPositionMs(if (cueEndMs > cueStartMs) cueEndMs else C.TIME_END_OF_SOURCE)
                .build(),
        )
    }
    return builder.build()
}
