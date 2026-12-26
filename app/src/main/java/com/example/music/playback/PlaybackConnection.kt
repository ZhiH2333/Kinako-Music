package com.example.music.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.music.RepeatMode
import com.example.music.Song
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlaybackUiState(
    val connected: Boolean = false,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val currentId: String? = null,
    val queueIds: List<String> = emptyList(),
    val index: Int = 0,
    val repeatMode: RepeatMode = RepeatMode.All,
    val shuffle: Boolean = false,
    val sleepEndsAtMs: Long = 0L,
)

class PlaybackConnection(context: Context) {
    private val appContext = context.applicationContext
    private var controller: MediaController? = null
    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()
    private var queueIds: List<String> = emptyList()
    private var repeatMode: RepeatMode = RepeatMode.All
    private var sleepEndsAtMs: Long = 0L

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
        queueIds = songs.map { it.id }
        val args = Bundle().apply {
            putStringArrayList(PlaybackService.EXTRA_IDS, ArrayList(queueIds))
            putString(PlaybackService.EXTRA_START_ID, startId)
            putBoolean(PlaybackService.EXTRA_PLAY, play)
            putLong(PlaybackService.EXTRA_SEEK_MS, seekMs)
        }
        controller?.sendCustomCommand(SessionCommand(PlaybackService.CMD_SET_QUEUE, Bundle.EMPTY), args)
        publish()
    }

    fun playNext(songId: String) = sendId(PlaybackService.CMD_PLAY_NEXT, songId)

    fun append(songId: String) = sendId(PlaybackService.CMD_APPEND, songId)

    fun move(from: Int, to: Int) {
        controller?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_MOVE, Bundle.EMPTY),
            Bundle().apply {
                putInt(PlaybackService.EXTRA_FROM, from)
                putInt(PlaybackService.EXTRA_TO, to)
            },
        )
    }

    fun removeAt(index: Int) {
        controller?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_REMOVE, Bundle.EMPTY),
            Bundle().apply { putInt(PlaybackService.EXTRA_FROM, index) },
        )
    }

    fun setRepeatMode(mode: RepeatMode) {
        repeatMode = mode
        controller?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SET_MODE, Bundle.EMPTY),
            Bundle().apply { putString(PlaybackService.EXTRA_MODE, mode.name) },
        )
        publish()
    }

    fun cycleRepeatMode(): RepeatMode {
        val next = RepeatMode.entries[(repeatMode.ordinal + 1) % RepeatMode.entries.size]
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

    fun playIndex(index: Int) {
        controller?.seekTo(index, 0L)
        controller?.play()
    }

    fun setSleepTimer(minutes: Int, songs: Int = 0) {
        sleepEndsAtMs = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        controller?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SLEEP, Bundle.EMPTY),
            Bundle().apply {
                putInt(PlaybackService.EXTRA_MINUTES, minutes)
                putInt(PlaybackService.EXTRA_SLEEP_SONGS, songs)
            },
        )
        publish()
    }

    fun setLyricLine(line: String) {
        controller?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_LYRIC_LINE, Bundle.EMPTY),
            Bundle().apply { putString(PlaybackService.EXTRA_LYRIC_LINE, line) },
        )
    }

    fun clearQueue() {
        controller?.sendCustomCommand(SessionCommand(PlaybackService.CMD_CLEAR_QUEUE, Bundle.EMPTY), Bundle.EMPTY)
    }

    fun setAbLoop(startMs: Long?, endMs: Long?) {
        val args = Bundle()
        if (startMs == null || endMs == null) {
            args.putBoolean(PlaybackService.EXTRA_AB_CLEAR, true)
        } else {
            args.putLong(PlaybackService.EXTRA_AB_START, startMs)
            args.putLong(PlaybackService.EXTRA_AB_END, endMs)
        }
        controller?.sendCustomCommand(SessionCommand(PlaybackService.CMD_AB, Bundle.EMPTY), args)
    }

    fun applyAudioSettings() {
        controller?.sendCustomCommand(SessionCommand(PlaybackService.CMD_AUDIO, Bundle.EMPTY), Bundle.EMPTY)
    }

    fun setSpeedPitch(speed: Float, pitch: Float) {
        controller?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SPEED, Bundle.EMPTY),
            Bundle().apply {
                putFloat(PlaybackService.EXTRA_SPEED, speed)
                putFloat(PlaybackService.EXTRA_PITCH, pitch)
            },
        )
    }

    fun refreshProgress() {
        publish()
    }

    private fun sendId(action: String, id: String) {
        controller?.sendCustomCommand(
            SessionCommand(action, Bundle.EMPTY),
            Bundle().apply { putString(PlaybackService.EXTRA_ID, id) },
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            publish()
        }
    }

    private fun publish() {
        val current = controller
        if (current == null) {
            _state.value = PlaybackUiState()
            return
        }
        val ids = (0 until current.mediaItemCount).map { current.getMediaItemAt(it).mediaId }
        queueIds = ids.ifEmpty { queueIds }
        _state.value = PlaybackUiState(
            connected = true,
            isPlaying = current.isPlaying,
            positionMs = current.currentPosition.coerceAtLeast(0L),
            durationMs = current.duration.takeIf { it > 0 } ?: 0L,
            currentId = current.currentMediaItem?.mediaId,
            queueIds = queueIds,
            index = current.currentMediaItemIndex.coerceAtLeast(0),
            repeatMode = repeatMode,
            shuffle = repeatMode == RepeatMode.Shuffle,
            sleepEndsAtMs = sleepEndsAtMs,
        )
    }
}
