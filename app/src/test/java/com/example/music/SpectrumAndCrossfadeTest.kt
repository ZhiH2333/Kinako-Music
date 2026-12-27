package com.example.music

import com.example.music.library.PlayCountGate
import com.example.music.playback.CrossfadeEngine
import com.example.music.playback.SpectrumCapturePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class SpectrumAndCrossfadeTest {
    @Test
    fun disabledPreferenceDoesNotRecaptureAfterPauseResume() {
        assertFalse(
            SpectrumCapturePolicy.shouldCapture(
                spectrumWanted = true,
                visualizerPref = false,
                playing = true,
                uiVisible = true,
                foreground = true,
            ),
        )
        assertTrue(
            SpectrumCapturePolicy.shouldCapture(
                spectrumWanted = true,
                visualizerPref = true,
                playing = true,
                uiVisible = true,
                foreground = true,
            ),
        )
        assertFalse(
            SpectrumCapturePolicy.shouldCapture(
                spectrumWanted = true,
                visualizerPref = true,
                playing = true,
                uiVisible = true,
                foreground = false,
            ),
        )
        assertFalse(
            SpectrumCapturePolicy.shouldCapture(
                spectrumWanted = true,
                visualizerPref = true,
                playing = false,
                uiVisible = true,
                foreground = true,
            ),
        )
        assertFalse(
            SpectrumCapturePolicy.shouldCapture(
                spectrumWanted = false,
                visualizerPref = true,
                playing = true,
                uiVisible = true,
                foreground = true,
            ),
        )
    }

    @Test
    fun dualToneOverlapPeakAndHandover() {
        val sampleRate = 8_000
        val fadeMs = 3_000
        val durationMs = 64_000L
        val outgoing = ShortArray(sampleRate) { i -> (12_000 * sin(2 * PI * 440.0 * i / sampleRate)).toInt().toShort() }
        val incoming = ShortArray(sampleRate) { i -> (12_000 * sin(2 * PI * 880.0 * i / sampleRate)).toInt().toShort() }
        var peak = 0
        var overlapSamples = 0
        var handoverSeen = false
        var incomingPos = 0L
        for (positionMs in 60_000L until durationMs step 50L) {
            val tick = CrossfadeEngine.tick(
                fadeMs = fadeMs,
                durationMs = durationMs,
                positionMs = positionMs,
                playing = true,
                paused = false,
                sameAlbum = false,
                incomingPlaying = overlapSamples > 0,
                incomingPositionMs = incomingPos,
            )
            if (tick.overlapping) {
                overlapSamples += 1
                val mixed = CrossfadeEngine.mix(outgoing[0], incoming[0], tick)
                peak = maxOf(peak, abs(mixed))
            }
            if (tick.handover) {
                handoverSeen = true
                assertEquals(incomingPos, tick.incomingPositionMs)
                assertTrue(tick.stopIncoming)
                assertTrue(tick.incomingPositionMs > 0L)
            }
            if (tick.overlapping) incomingPos += 50L
        }
        assertTrue(overlapSamples > 10)
        assertTrue(peak <= Short.MAX_VALUE.toInt())
        assertTrue(handoverSeen)
    }

    @Test
    fun pauseDoesNotKeepIncomingAudibleAndSkipDoesNotRestartCount() {
        val paused = CrossfadeEngine.tick(3_000, 64_000L, 62_000L, playing = false, paused = true, sameAlbum = false, incomingPlaying = true, incomingPositionMs = 800L)
        assertEquals(0f, paused.incomingVolume, 0.001f)
        assertFalse(paused.handover)
        var counted: String? = null
        assertTrue(PlayCountGate.shouldCount(counted, "entry-a", 16_000L, ended = false))
        counted = "entry-a"
        assertFalse(PlayCountGate.shouldCount(counted, "entry-a", 100L, ended = false))
        val next = CrossfadeEngine.tick(3_000, 64_000L, 63_950L, playing = true, paused = false, sameAlbum = false, incomingPlaying = true, incomingPositionMs = 2_900L)
        assertTrue(next.handover)
        assertTrue(next.incomingPositionMs > 0L)
    }

    @Test
    fun sameAlbumDoesNotOverlap() {
        val tick = CrossfadeEngine.tick(3_000, 64_000L, 62_000L, true, false, sameAlbum = true, incomingPlaying = false, incomingPositionMs = 0L)
        assertFalse(tick.overlapping)
        assertFalse(tick.startIncoming)
    }
}
