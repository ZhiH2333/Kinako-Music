package com.example.music.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.example.music.RepeatMode
import com.example.music.Song
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlaybackUiState(
    val connected: Boolean = false,
    val queueLoaded: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val currentId: String? = null,
    val currentEntryId: String? = null,
    val queueIds: List<String> = emptyList(),
    val queueEntryIds: List<String> = emptyList(),
    val index: Int = 0,
    val repeatMode: RepeatMode = RepeatMode.All,
    val shuffle: Boolean = false,
    val sleepEndsAtMs: Long = 0L,
    val queueVersion: Long = 0L,
    val decoderName: String = "未知",
    val sampleRate: Int = 0,
    val channels: Int = 0,
    val lastError: String? = null,
)

class PlaybackConnection(context: Context) {
    private val appContext = context.applicationContext
    private var controller: MediaController? = null
    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    fun connect() {
        if (controller != null) return
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener(
            {
                val mediaController = future.get()
                controller = mediaController
                mediaController.addListener(playerListener)
                publish()
            },
            MoreExecutors.directExecutor(),
        )
    }

    fun release() {
        controller?.release()
        controller = null
        _state.value = PlaybackUiState()
    }

    fun playQueue(songs: List<Song>, startId: String?, play: Boolean = true, seekMs: Long = 0L) {
        val args = Bundle().apply {
            putStringArrayList(PlaybackService.EXTRA_IDS, ArrayList(songs.map { it.id }))
            putString(PlaybackService.EXTRA_START_ID, startId)
            putBoolean(PlaybackService.EXTRA_PLAY, play)
            putLong(PlaybackService.EXTRA_SEEK_MS, seekMs)
        }
        send(PlaybackService.CMD_SET_QUEUE, args)
    }

    fun playNext(songId: String) = sendId(PlaybackService.CMD_PLAY_NEXT, songId)

    fun append(songId: String) = sendId(PlaybackService.CMD_APPEND, songId)

    fun appendAll(songIds: List<String>) {
        send(
            PlaybackService.CMD_APPEND_MANY,
            Bundle().apply { putStringArrayList(PlaybackService.EXTRA_IDS, ArrayList(songIds)) },
        )
    }

    fun move(from: Int, to: Int) {
        send(
            PlaybackService.CMD_MOVE,
            Bundle().apply {
                putInt(PlaybackService.EXTRA_FROM, from)
                putInt(PlaybackService.EXTRA_TO, to)
                putLong(PlaybackService.EXTRA_VERSION, _state.value.queueVersion)
            },
        )
    }

    fun removeAt(index: Int) {
        send(
            PlaybackService.CMD_REMOVE,
            Bundle().apply {
                putInt(PlaybackService.EXTRA_FROM, index)
                putLong(PlaybackService.EXTRA_VERSION, _state.value.queueVersion)
            },
        )
    }

    fun selectVisible(index: Int) {
        val entryId = _state.value.queueEntryIds.getOrNull(index) ?: return
        send(
            PlaybackService.CMD_SELECT,
            Bundle().apply { putString(PlaybackService.EXTRA_ENTRY_ID, entryId) },
        )
    }

    fun setRepeatMode(mode: RepeatMode) {
        send(
            PlaybackService.CMD_SET_MODE,
            Bundle().apply { putString(PlaybackService.EXTRA_MODE, mode.name) },
        )
    }

    fun setShuffle(enabled: Boolean) {
        send(
            PlaybackService.CMD_SET_SHUFFLE,
            Bundle().apply { putBoolean(PlaybackService.EXTRA_SHUFFLE, enabled) },
        )
    }

    fun cycleRepeatMode(): RepeatMode {
        val current = _state.value.repeatMode
        val next = RepeatMode.entries[(current.ordinal + 1) % RepeatMode.entries.size]
        setRepeatMode(next)
        return next
    }

    fun play() {
        controller?.play()
    }

    fun pause() {
        controller?.pause()
    }

    fun toggle() {
        val current = controller ?: return
        if (current.isPlaying) current.pause() else current.play()
    }

    fun seekTo(progress: Float) {
        val current = controller ?: return
        val duration = current.duration.takeIf { it > 0 } ?: return
        current.seekTo((duration * progress.coerceIn(0f, 1f)).toLong())
    }

    fun seekToMs(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun skipNext() {
        controller?.seekToNextMediaItem()
    }

    fun skipPrevious() {
        controller?.seekToPreviousMediaItem()
    }

    fun playIndex(index: Int) = selectVisible(index)

    fun setSleepTimer(minutes: Int, songs: Int = 0) {
        send(
            PlaybackService.CMD_SLEEP,
            Bundle().apply {
                putInt(PlaybackService.EXTRA_MINUTES, minutes)
                putInt(PlaybackService.EXTRA_SLEEP_SONGS, songs)
                putBoolean(PlaybackService.EXTRA_SLEEP_CANCEL, minutes <= 0 && songs <= 0)
            },
        )
    }

    fun setLyricLine(line: String) {
        send(
            PlaybackService.CMD_LYRIC_LINE,
            Bundle().apply { putString(PlaybackService.EXTRA_LYRIC_LINE, line) },
        )
    }

    fun clearQueue() {
        send(PlaybackService.CMD_CLEAR_QUEUE, Bundle.EMPTY)
    }

    fun setAbLoop(startMs: Long?, endMs: Long?) {
        val args = Bundle()
        if (startMs == null || endMs == null) {
            args.putBoolean(PlaybackService.EXTRA_AB_CLEAR, true)
        } else {
            args.putLong(PlaybackService.EXTRA_AB_START, startMs)
            args.putLong(PlaybackService.EXTRA_AB_END, endMs)
        }
        send(PlaybackService.CMD_AB, args)
    }

    fun applyAudioSettings() {
        send(PlaybackService.CMD_AUDIO, Bundle.EMPTY)
    }

    fun setSpeedPitch(speed: Float, pitch: Float) {
        send(
            PlaybackService.CMD_SPEED,
            Bundle().apply {
                putFloat(PlaybackService.EXTRA_SPEED, speed)
                putFloat(PlaybackService.EXTRA_PITCH, pitch)
            },
        )
    }

    fun setSpectrumEnabled(enabled: Boolean, foreground: Boolean = true) {
        send(
            PlaybackService.CMD_SPECTRUM,
            Bundle().apply {
                putBoolean(PlaybackService.EXTRA_SPECTRUM_ON, enabled)
                putBoolean(PlaybackService.EXTRA_SPECTRUM_FOREGROUND, foreground)
            },
        )
    }

    fun refreshProgress() {
        publish()
    }

    private fun sendId(action: String, id: String) {
        send(action, Bundle().apply { putString(PlaybackService.EXTRA_ID, id) })
    }

    private fun send(action: String, args: Bundle) {
        val current = controller ?: return
        val future = current.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args)
        future.addListener(
            {
                val result = runCatching { future.get() }.getOrNull()
                if (result != null && result.resultCode != SessionResult.RESULT_SUCCESS) {
                    _state.value = _state.value.copy(lastError = result.extras.getString(PlaybackService.EXTRA_ERROR) ?: "操作失败")
                }
                publish(result?.extras)
            },
            MoreExecutors.directExecutor(),
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish()
        }
    }

    private fun publish(commandExtras: Bundle? = null) {
        val current = controller
        if (current == null) {
            _state.value = PlaybackUiState()
            return
        }
        val extras = commandExtras ?: current.sessionExtras
        val entryIds = extras.getStringArrayList(PlaybackService.EXTRA_ENTRY_IDS)
            ?: (0 until current.mediaItemCount).map { current.getMediaItemAt(it).mediaId }
        val trackIds = extras.getStringArrayList(PlaybackService.EXTRA_IDS) ?: entryIds
        val mode = extras.getString(PlaybackService.EXTRA_MODE)?.let { runCatching { RepeatMode.valueOf(it) }.getOrNull() }
            ?: _state.value.repeatMode
        _state.value = PlaybackUiState(
            connected = true,
            queueLoaded = true,
            isPlaying = current.isPlaying,
            positionMs = current.currentPosition.coerceAtLeast(0L),
            durationMs = current.duration.takeIf { it > 0 } ?: 0L,
            currentId = current.currentMediaItem?.mediaMetadata?.let { current.currentMediaItem?.mediaId }?.let { entry ->
                // mediaId is entryId; track mapping happens in UI via queueIds aligned with entryIds
                trackIds.getOrNull(entryIds.indexOf(entry))
            } ?: trackIds.getOrNull(current.currentMediaItemIndex.coerceAtLeast(0)),
            currentEntryId = extras.getString(PlaybackService.EXTRA_CURRENT_ENTRY) ?: current.currentMediaItem?.mediaId,
            queueIds = trackIds,
            queueEntryIds = entryIds,
            index = current.currentMediaItemIndex.coerceAtLeast(0),
            repeatMode = mode,
            shuffle = extras.getBoolean(PlaybackService.EXTRA_SHUFFLE, mode == RepeatMode.Shuffle),
            sleepEndsAtMs = extras.getLong(PlaybackService.EXTRA_SLEEP_ENDS, 0L),
            queueVersion = extras.getLong(PlaybackService.EXTRA_VERSION, 0L),
            decoderName = extras.getString(PlaybackService.EXTRA_DECODER) ?: "未知",
            sampleRate = extras.getInt(PlaybackService.EXTRA_SAMPLE_RATE, 0),
            channels = extras.getInt(PlaybackService.EXTRA_CHANNELS, 0),
            lastError = _state.value.lastError,
        )
    }
}
