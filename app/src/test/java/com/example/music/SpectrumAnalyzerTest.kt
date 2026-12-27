package com.example.music

import com.example.music.audio.DspMath
import com.example.music.audio.ParametricEq
import com.example.music.audio.PcmRingBuffer
import com.example.music.audio.SpectrumAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SpectrumAnalyzerTest {
    @Test
    fun sinePeaksLandInExpectedBands() {
        assertPeakNear(100.0, 48_000)
        assertPeakNear(1_000.0, 48_000)
        assertPeakNear(8_000.0, 48_000)
        assertPeakNear(1_000.0, 44_100)
        assertPeakNear(1_000.0, 96_000)
    }

    @Test
    fun sixDbDropChangesMeasuredLevel() {
        val analyzer = SpectrumAnalyzer()
        val loud = SpectrumAnalyzer.sine(1000.0, 48_000, 4096, amplitude = 0.5f)
        val quiet = SpectrumAnalyzer.sine(1000.0, 48_000, 4096, amplitude = 0.25f)
        val a = analyzer.analyze(loud, 4096, 2, 48_000)
        analyzer.reset()
        val b = analyzer.analyze(quiet, 4096, 2, 48_000)
        val band = analyzer.peakBand(a)
        val delta = a.bandsDb[band] - b.bandsDb[band]
        assertEquals(6f, delta, 1.0f)
    }

    @Test
    fun silenceHasNoFakeBarsAndOppositePhaseStillHasEnergy() {
        val analyzer = SpectrumAnalyzer()
        val silent = FloatArray(4096 * 2)
        val silentFrame = analyzer.analyze(silent, 4096, 2, 48_000)
        assertTrue(silentFrame.silent)
        assertTrue(silentFrame.bandsDb.all { it <= SpectrumAnalyzer.FLOOR_DB + 0.1f })

        analyzer.reset()
        val inverted = SpectrumAnalyzer.sine(1000.0, 48_000, 4096, invertRight = true)
        val invertedFrame = analyzer.analyze(inverted, 4096, 2, 48_000)
        assertFalse(invertedFrame.silent)
        assertTrue(invertedFrame.bandsDb.max() > -40f)

        analyzer.reset()
        val left = SpectrumAnalyzer.sine(1000.0, 48_000, 4096, leftOnly = true)
        val leftFrame = analyzer.analyze(left, 4096, 2, 48_000)
        assertTrue(leftFrame.bandsDb.max() > -40f)
    }

    @Test
    fun ringBufferDoesNotInventSamples() {
        val ring = PcmRingBuffer(8)
        ring.write(floatArrayOf(1f, 2f, 3f, 4f))
        val out = FloatArray(4)
        assertEquals(4, ring.snapshot(out))
        assertTrue(out.contentEquals(floatArrayOf(1f, 2f, 3f, 4f)))
    }

    @Test
    fun monoDownmixKeepsBothChannelsAndPeakingEqBoostsCenter() {
        val pcm = floatArrayOf(0.8f, -0.2f, 0.4f, 0.0f)
        DspMath.applyMono(pcm, 2)
        assertEquals(pcm[0], pcm[1], 0.0001f)
        assertEquals(pcm[2], pcm[3], 0.0001f)
        val eq = ParametricEq(1)
        eq.configure(48_000, floatArrayOf(1000f), floatArrayOf(6f), q = 1.0f)
        val boost = eq.magnitudeDb(1000f)
        val off = eq.magnitudeDb(80f)
        assertTrue("center boost $boost", boost > 3f)
        assertTrue("off-center $off should be lower than center", off < boost - 1f)
    }

    private fun assertPeakNear(freq: Double, sampleRate: Int) {
        val analyzer = SpectrumAnalyzer()
        val pcm = SpectrumAnalyzer.sine(freq, sampleRate, 4096, amplitude = 0.6f)
        val frame = analyzer.analyze(pcm, 4096, 2, sampleRate)
        val peak = analyzer.peakBand(frame)
        val expected = expectedBand(freq, sampleRate)
        assertTrue(
            "freq=$freq sr=$sampleRate peak=$peak expected=$expected bands=${frame.bandsDb.joinToString()}",
            abs(peak - expected) <= 1,
        )
    }

    private fun expectedBand(freq: Double, sampleRate: Int): Int {
        val maxHz = minOf(20_000.0, sampleRate / 2.0)
        val logMin = kotlin.math.ln(20.0)
        val logMax = kotlin.math.ln(maxHz)
        val t = ((kotlin.math.ln(freq) - logMin) / (logMax - logMin) * 32).toInt()
        return t.coerceIn(0, 31)
    }
}
