package com.example.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.Equalizer
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.SessionResult
import com.example.music.MainActivity
import com.example.music.RepeatMode
import com.example.music.Song
import com.example.music.audio.AudioPipeline
import com.example.music.audio.applySpeedPitch
import com.example.music.data.SettingsStore
import com.example.music.library.LibraryRepository
import com.example.music.library.PlayCountGate
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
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
    private lateinit var repository: LibraryRepository
    private lateinit var settingsStore: SettingsStore
    private var session: MediaSession? = null
    private var queue = QueueSnapshot()
    private var songsById: Map<String, Song> = emptyMap()
    private var equalizer: Equalizer? = null
    private var sleepJob: Job? = null
    private var sleepEndsAtMs: Long = 0L
    private var lyricLine: String = ""
    private var persistJob: Job? = null
    private var abStartMs: Long? = null
    private var abEndMs: Long? = null
    private var countedTrackId: String? = null
    private var abJob: Job? = null
    private var sleepSongsLeft: Int = 0

    override fun onCreate() {
        super.onCreate()
        repository = LibraryRepository(this)
        settingsStore = SettingsStore(this)
        val renderers = NextRenderersFactory(this).apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            setEnableDecoderFallback(true)
        }
        player = ExoPlayer.Builder(this, renderers)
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
        player.addListener(playerListener)
        val activityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaLibraryService.MediaLibrarySession.Builder(this, player, libraryCallback)
            .setSessionActivity(activityIntent)
            .build()
        scope.launch { restoreState() }
        persistJob = scope.launch {
            while (isActive) {
                delay(500L)
                persistSnapshot()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibraryService.MediaLibrarySession? =
        session as? MediaLibraryService.MediaLibrarySession

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.playWhenReady) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        persistJob?.cancel()
        runBlocking { persistSnapshot() }
        equalizer?.release()
        session?.release()
        player.release()
        scope.cancel()
        super.onDestroy()
    }

    private val libraryCallback = object : MediaLibraryService.MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult = sessionCallback.onConnect(session, controller)

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ) = sessionCallback.onCustomCommand(session, controller, customCommand, args)

        override fun onGetLibraryRoot(
            session: MediaLibraryService.MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: MediaLibraryService.LibraryParams?,
        ) = Futures.immediateFuture(
            androidx.media3.session.LibraryResult.ofItem(
                MediaItem.Builder().setMediaId("root").setMediaMetadata(
                    MediaMetadata.Builder().setTitle("Kinako").setIsBrowsable(true).setIsPlayable(false).build(),
                ).build(),
                params,
            ),
        )

        override fun onGetChildren(
            session: MediaLibraryService.MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: MediaLibraryService.LibraryParams?,
        ): com.google.common.util.concurrent.ListenableFuture<androidx.media3.session.LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>> {
            val songs = runBlocking { repository.allSongs() }
            val items = when (parentId) {
                "root" -> listOf(
                    browseFolder("recent", "最近播放"),
                    browseFolder("favorites", "收藏"),
                    browseFolder("albums", "专辑"),
                    browseFolder("artists", "艺人"),
                )
                "favorites" -> songs.filter { it.favorite }.map { it.toMediaItem() }
                "recent" -> songs.filter { it.lastPlayedAt > 0 }.sortedByDescending { it.lastPlayedAt }.map { it.toMediaItem() }
                "albums" -> songs.map { it.album }.distinct().map { browseFolder("album:$it", it) }
                "artists" -> songs.map { it.displayAlbumArtist }.distinct().map { browseFolder("artist:$it", it) }
                else -> when {
                    parentId.startsWith("album:") -> songs.filter { it.album == parentId.removePrefix("album:") }.map { it.toMediaItem() }
                    parentId.startsWith("artist:") -> songs.filter { it.displayAlbumArtist == parentId.removePrefix("artist:") }.map { it.toMediaItem() }
                    else -> emptyList()
                }
            }
            return Futures.immediateFuture(
                androidx.media3.session.LibraryResult.ofItemList(
                    com.google.common.collect.ImmutableList.copyOf(items),
                    params,
                ),
            )
        }
    }

    private fun browseFolder(id: String, title: String): MediaItem =
        MediaItem.Builder().setMediaId(id).setMediaMetadata(
            MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false).build(),
        ).build()

    private val sessionCallback = object : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_SET_QUEUE, Bundle.EMPTY))
                .add(SessionCommand(CMD_PLAY_NEXT, Bundle.EMPTY))
                .add(SessionCommand(CMD_APPEND, Bundle.EMPTY))
                .add(SessionCommand(CMD_MOVE, Bundle.EMPTY))
                .add(SessionCommand(CMD_REMOVE, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_MODE, Bundle.EMPTY))
                .add(SessionCommand(CMD_SLEEP, Bundle.EMPTY))
                .add(SessionCommand(CMD_AB, Bundle.EMPTY))
                .add(SessionCommand(CMD_SPEED, Bundle.EMPTY))
                .add(SessionCommand(CMD_AUDIO, Bundle.EMPTY))
                .add(SessionCommand(CMD_CLEAR_QUEUE, Bundle.EMPTY))
                .add(SessionCommand(CMD_LYRIC_LINE, Bundle.EMPTY))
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
            scope.launch { handleCommand(customCommand.customAction, args) }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId ?: return
            val logical = QueueEngine.orderedIds(queue).indexOf(id)
            if (logical >= 0) queue = queue.copy(index = logical)
            scope.launch { applyTrackGain(id) }
            countedTrackId = null
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                scope.launch { onTrackEnded() }
                if (sleepSongsLeft > 0) {
                    sleepSongsLeft -= 1
                    if (sleepSongsLeft == 0) player.pause()
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            scope.launch { persistSnapshot() }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            scope.launch { refreshEqualizer(audioSessionId) }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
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
                songsById = repository.songsByIds(ids).associateBy { it.id }
                queue = QueueEngine.replace(ids, startIndex, queue.repeatMode)
                applyQueueToPlayer(playWhenReady = play, seekMs = args.getLong(EXTRA_SEEK_MS, 0L))
                repository.saveQueue(queue.trackIds)
            }
            CMD_PLAY_NEXT -> args.getString(EXTRA_ID)?.let {
                songsById = songsById + repository.songsByIds(listOf(it)).associateBy { song -> song.id }
                queue = QueueEngine.playNext(queue, it)
                applyQueueToPlayer(playWhenReady = player.playWhenReady, seekMs = player.currentPosition, keepPosition = true)
                repository.saveQueue(queue.trackIds)
            }
            CMD_APPEND -> args.getString(EXTRA_ID)?.let {
                songsById = songsById + repository.songsByIds(listOf(it)).associateBy { song -> song.id }
                queue = QueueEngine.append(queue, it)
                applyQueueToPlayer(playWhenReady = player.playWhenReady, seekMs = player.currentPosition, keepPosition = true)
                repository.saveQueue(queue.trackIds)
            }
            CMD_MOVE -> {
                queue = QueueEngine.move(queue, args.getInt(EXTRA_FROM), args.getInt(EXTRA_TO))
                applyQueueToPlayer(playWhenReady = player.playWhenReady, seekMs = player.currentPosition, keepPosition = true)
                repository.saveQueue(queue.trackIds)
            }
            CMD_REMOVE -> {
                queue = QueueEngine.removeAt(queue, args.getInt(EXTRA_FROM))
                applyQueueToPlayer(playWhenReady = player.playWhenReady && queue.trackIds.isNotEmpty(), seekMs = 0L)
                repository.saveQueue(queue.trackIds)
            }
            CMD_SET_MODE -> {
                val mode = args.getString(EXTRA_MODE)?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() }
                    ?: RepeatMode.All
                queue = QueueEngine.setMode(queue, mode)
                applyRepeatToPlayer()
                applyQueueToPlayer(playWhenReady = player.playWhenReady, seekMs = player.currentPosition, keepPosition = true)
            }
            CMD_SLEEP -> {
                val minutes = args.getInt(EXTRA_MINUTES)
                val songs = args.getInt(EXTRA_SLEEP_SONGS)
                sleepJob?.cancel()
                sleepSongsLeft = songs.coerceAtLeast(0)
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
                        player.volume = startVolume
                        sleepEndsAtMs = 0L
                    }
                }
            }
            CMD_LYRIC_LINE -> {
                lyricLine = args.getString(EXTRA_LYRIC_LINE).orEmpty()
                applyLyricMetadata()
            }
            CMD_AB -> {
                abStartMs = args.getLong(EXTRA_AB_START).takeIf { args.containsKey(EXTRA_AB_START) }
                abEndMs = args.getLong(EXTRA_AB_END).takeIf { args.containsKey(EXTRA_AB_END) }
                if (args.getBoolean(EXTRA_AB_CLEAR)) {
                    abStartMs = null
                    abEndMs = null
                    abJob?.cancel()
                } else {
                    startAbWatcher()
                }
            }
            CMD_SPEED -> {
                player.applySpeedPitch(args.getFloat(EXTRA_SPEED, 1f), args.getFloat(EXTRA_PITCH, 1f))
            }
            CMD_AUDIO -> applyLiveAudioSettings()
            CMD_CLEAR_QUEUE -> {
                queue = QueueSnapshot()
                applyQueueToPlayer(playWhenReady = false, seekMs = 0L)
                repository.saveQueue(emptyList())
            }
        }
        persistSnapshot()
    }

    private suspend fun restoreState() {
        val settings = settingsStore.current()
        val snapshot = settingsStore.playbackSnapshot()
        val ids = repository.loadQueue()
        songsById = repository.songsByIds(ids).associateBy { it.id }
        val startIndex = snapshot.trackId?.let { ids.indexOf(it) }?.takeIf { it >= 0 } ?: 0
        queue = QueueEngine.replace(ids, startIndex, snapshot.repeatMode)
        player.applySpeedPitch(settings.playbackSpeed, settings.playbackPitch)
        player.skipSilenceEnabled = settings.skipSilence
        AudioPipeline.applyPreferredDevice(player, this, settings.preferredDeviceId)
        applyRepeatToPlayer()
        if (ids.isNotEmpty() && settings.resumeOnStart) {
            applyQueueToPlayer(
                playWhenReady = snapshot.wasPlaying,
                seekMs = snapshot.positionMs,
            )
        }
        applyLiveAudioSettings()
        if (settings.sleepTimerMinutes > 0) {
            handleCommand(CMD_SLEEP, Bundle().apply { putInt(EXTRA_MINUTES, settings.sleepTimerMinutes) })
        }
    }

    private suspend fun applyLiveAudioSettings() {
        val settings = settingsStore.current()
        player.skipSilenceEnabled = settings.skipSilence
        player.setPauseAtEndOfMediaItems(!settings.gapless)
        AudioPipeline.applyPreferredDevice(player, this, settings.preferredDeviceId)
        refreshEqualizer(player.audioSessionId)
        player.currentMediaItem?.mediaId?.let { applyTrackGain(it) }
    }

    private fun startAbWatcher() {
        abJob?.cancel()
        abJob = scope.launch {
            while (isActive && abStartMs != null && abEndMs != null) {
                enforceAbLoop()
                delay(200L)
            }
        }
    }

    private fun applyQueueToPlayer(playWhenReady: Boolean, seekMs: Long, keepPosition: Boolean = false) {
        val ordered = QueueEngine.orderedIds(queue).mapNotNull { id -> songsById[id]?.toMediaItem() }
        if (ordered.isEmpty()) {
            player.stop()
            player.clearMediaItems()
            return
        }
        val startIndex = queue.index.coerceIn(ordered.indices)
        val position = if (keepPosition) seekMs else seekMs
        player.setMediaItems(ordered, startIndex, position.coerceAtLeast(0L))
        player.prepare()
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

    private suspend fun onTrackEnded() {
        val currentId = player.currentMediaItem?.mediaId
        if (currentId != null && PlayCountGate.shouldCount(countedTrackId, currentId, player.currentPosition, ended = true)) {
            countedTrackId = currentId
            repository.recordPlay(currentId, player.duration.coerceAtLeast(0L))
        }
        if (queue.repeatMode == RepeatMode.Sequential && queue.index >= queue.trackIds.lastIndex) {
            player.pause()
        }
    }

    private suspend fun applyTrackGain(id: String) {
        val settings = settingsStore.current()
        val song = songsById[id] ?: repository.song(id)
        player.volume = AudioPipeline.replayGainVolume(song ?: return, settings.replayGain).coerceAtMost(1f)
        val end = abEndMs
        val start = abStartMs
        if (start != null && end != null && player.currentPosition >= end) {
            player.seekTo(start)
        }
        if (PlayCountGate.shouldCount(countedTrackId, id, player.currentPosition, ended = false)) {
            countedTrackId = id
            repository.recordPlay(id, player.duration.coerceAtLeast(0L))
        }
    }

    private fun enforceAbLoop() {
        val start = abStartMs ?: return
        val end = abEndMs ?: return
        if (player.currentPosition >= end) player.seekTo(start)
    }

    private suspend fun refreshEqualizer(sessionId: Int) {
        equalizer?.release()
        val settings = settingsStore.current()
        equalizer = AudioPipeline.applyEqualizer(sessionId, settings.equalizerEnabled, settings.eqBands)
    }

    private suspend fun persistSnapshot() {
        val id = player.currentMediaItem?.mediaId
        settingsStore.savePlaybackSnapshot(
            trackId = id,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            repeatMode = queue.repeatMode,
            playing = player.isPlaying,
        )
        if (queue.trackIds.isNotEmpty()) repository.saveQueue(queue.trackIds)
        enforceAbLoop()
        val settings = settingsStore.current()
        val fade = settings.crossfadeMs
        val currentSong = songsById[player.currentMediaItem?.mediaId]
            ?: player.currentMediaItem?.mediaId?.let { repository.song(it) }
        val base = AudioPipeline.replayGainVolume(currentSong ?: return, settings.replayGain).coerceAtMost(1f)
        val sleepFading = sleepJob?.isActive == true && sleepEndsAtMs > 0L &&
            sleepEndsAtMs - System.currentTimeMillis() <= 8_000L
        if (sleepFading) {
            return
        } else if (fade > 0 && player.duration > 0 && player.isPlaying) {
            val remain = player.duration - player.currentPosition
            player.volume = if (remain in 1 until fade) {
                (base * remain.toFloat() / fade.toFloat()).coerceIn(0.05f, 1f)
            } else {
                base
            }
        } else {
            player.volume = base
        }
    }

    companion object {
        const val CMD_SET_QUEUE = "kinako.set_queue"
        const val CMD_PLAY_NEXT = "kinako.play_next"
        const val CMD_APPEND = "kinako.append"
        const val CMD_MOVE = "kinako.move"
        const val CMD_REMOVE = "kinako.remove"
        const val CMD_SET_MODE = "kinako.set_mode"
        const val CMD_SLEEP = "kinako.sleep"
        const val CMD_AB = "kinako.ab"
        const val CMD_SPEED = "kinako.speed"
        const val CMD_AUDIO = "kinako.audio"
        const val CMD_CLEAR_QUEUE = "kinako.clear_queue"
        const val CMD_LYRIC_LINE = "kinako.lyric_line"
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
        const val EXTRA_AB_START = "abStart"
        const val EXTRA_AB_END = "abEnd"
        const val EXTRA_AB_CLEAR = "abClear"
        const val EXTRA_SPEED = "speed"
        const val EXTRA_PITCH = "pitch"
        const val EXTRA_LYRIC_LINE = "lyricLine"
        const val EXTRA_SLEEP_ENDS = "sleepEnds"
    }

    private fun applyLyricMetadata() {
        val index = player.currentMediaItemIndex
        val item = player.currentMediaItem ?: return
        val song = songsById[item.mediaId] ?: return
        val metadata = item.mediaMetadata.buildUpon()
            .setTitle(song.title)
            .setArtist(if (lyricLine.isBlank()) song.artist else lyricLine)
            .setSubtitle(lyricLine.ifBlank { song.artist })
            .setAlbumTitle(song.album)
            .build()
        val position = player.currentPosition
        val playWhenReady = player.playWhenReady
        player.replaceMediaItem(index, item.buildUpon().setMediaMetadata(metadata).build())
        player.seekTo(index, position)
        player.playWhenReady = playWhenReady
    }
}

fun Song.toMediaItem(): MediaItem {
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
        .setMediaId(id)
        .setUri(playable)
        .setMediaMetadata(metadata)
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
