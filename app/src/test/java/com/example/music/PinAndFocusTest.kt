package com.example.music

import com.example.music.playback.AudioFocusEvent
import com.example.music.playback.AudioFocusMachine
import com.example.music.playback.AudioFocusState
import com.example.music.security.PinHasher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinAndFocusTest {
    @Test
    fun pinHashIsNotPlaintextAndVerifies() {
        val stored = PinHasher.hash("2468")
        assertFalse(stored.contains("2468"))
        assertTrue(stored.startsWith("pbkdf2$"))
        assertTrue(PinHasher.verify("2468", stored))
        assertFalse(PinHasher.verify("0000", stored))
        assertFalse(PinHasher.verify("2468", "2468".hashCode().toString()))
    }

    @Test
    fun focusLossPausesAndGainResumes() {
        val playing = AudioFocusState(playing = true)
        val lost = AudioFocusMachine.reduce(playing, AudioFocusEvent.IncomingCall)
        assertFalse(lost.playing)
        assertTrue(lost.pausedByFocus)
        val gained = AudioFocusMachine.reduce(lost, AudioFocusEvent.Gain)
        assertTrue(gained.playing)
        assertFalse(gained.pausedByFocus)
    }
}
