package com.example.music

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer

class PlaybackController(context: Context) {
    private val player = ExoPlayer.Builder(context.applicationContext).build()
    private var loadedUri: String? = null

    val isPlaying: Boolean
        get() = player.isPlaying

    val positionMs: Long
        get() = player.currentPosition.coerceAtLeast(0L)

    val durationMs: Long
        get() = player.duration.takeIf { it > 0L } ?: 0L

    val hasEnded: Boolean
        get() = player.playbackState == Player.STATE_ENDED

    fun load(song: Song, playWhenReady: Boolean, startProgress: Float = 0f) {
        if (song.mediaUri.isBlank()) {
            player.stop()
            loadedUri = null
            return
        }
        if (loadedUri != song.mediaUri) {
            player.setMediaItem(MediaItem.fromUri(Uri.parse(song.mediaUri)))
            player.prepare()
            loadedUri = song.mediaUri
            val duration = durationMs
            if (startProgress > 0f && duration > 0L) {
                player.seekTo((duration * startProgress.coerceIn(0f, 1f)).toLong())
            }
        }
        player.playWhenReady = playWhenReady
    }

    fun play() {
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
        }
        player.play()
    }

    fun pause() {
        player.pause()
    }

    fun seekTo(progress: Float) {
        val duration = durationMs
        if (duration <= 0L) return
        player.seekTo((duration * progress.coerceIn(0f, 1f)).toLong())
    }

    fun release() {
        player.release()
        loadedUri = null
    }
}
