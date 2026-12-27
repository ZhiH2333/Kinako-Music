package com.example.music

import org.junit.Assert.assertEquals
import org.junit.Test

class PitchTest {
    @Test fun semitoneRoundTrip() {
        for (i in -12..12) assertEquals(i, pitchSteps(pitchRatio(i)))
        assertEquals(1f, pitchRatio(0), .00001f)
        assertEquals(.5f, pitchRatio(-13), .00001f)
        assertEquals(2f, pitchRatio(13), .00001f)
        assertEquals(1.498307f, pitchRatio(7), .00001f)
    }
}
