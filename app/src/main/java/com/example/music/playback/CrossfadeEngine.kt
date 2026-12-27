package com.example.music.playback

data class CrossfadeTick(
    val overlapping: Boolean,
    val outgoingVolume: Float,
    val incomingVolume: Float,
    val startIncoming: Boolean,
    val handover: Boolean,
    val stopIncoming: Boolean,
    val incomingPositionMs: Long,
)

/**
 * Dual-player overlap clock. Independent of the 10s progress persist loop.
 */
object CrossfadeEngine {
    fun sameAlbumSkip(currentAlbum: String, currentArtist: String, nextAlbum: String, nextArtist: String): Boolean =
        currentAlbum == nextAlbum && currentArtist == nextArtist

    fun tick(
        fadeMs: Int,
        durationMs: Long,
        positionMs: Long,
        playing: Boolean,
        paused: Boolean,
        sameAlbum: Boolean,
        incomingPlaying: Boolean,
        incomingPositionMs: Long,
    ): CrossfadeTick {
        if (fadeMs <= 0 || durationMs <= 0L || sameAlbum) {
            return CrossfadeTick(
                overlapping = false,
                outgoingVolume = 1f,
                incomingVolume = 0f,
                startIncoming = false,
                handover = false,
                stopIncoming = incomingPlaying,
                incomingPositionMs = incomingPositionMs,
            )
        }
        if (!playing || paused) {
            return CrossfadeTick(
                overlapping = incomingPlaying,
                outgoingVolume = 1f,
                incomingVolume = if (incomingPlaying) 0f else 0f,
                startIncoming = false,
                handover = false,
                stopIncoming = false,
                incomingPositionMs = incomingPositionMs,
            )
        }
        val remain = durationMs - positionMs
        if (remain in 1 until fadeMs) {
            val t = (1f - remain.toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)
            val handover = remain < 80L
            return CrossfadeTick(
                overlapping = true,
                outgoingVolume = if (handover) 1f else (1f - t),
                incomingVolume = if (handover) 1f else t,
                startIncoming = !incomingPlaying,
                handover = handover,
                stopIncoming = handover,
                incomingPositionMs = incomingPositionMs.coerceAtLeast(0L),
            )
        }
        return CrossfadeTick(
            overlapping = false,
            outgoingVolume = 1f,
            incomingVolume = 0f,
            startIncoming = false,
            handover = false,
            stopIncoming = incomingPlaying && remain >= fadeMs,
            incomingPositionMs = incomingPositionMs,
        )
    }

    fun mix(outgoing: Short, incoming: Short, tick: CrossfadeTick): Int {
        val mixed = outgoing * tick.outgoingVolume + incoming * tick.incomingVolume
        return mixed.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
    }
}
