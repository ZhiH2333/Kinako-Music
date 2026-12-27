package com.example.music.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object DspMath {
    fun dbToLinear(db: Float): Float = 10f.pow(db / 20f)

    fun downmixMono(left: Float, right: Float): Float = ((left + right) * 0.5f)

    fun applyMono(interleaved: FloatArray, channels: Int) {
        if (channels < 2) return
        var i = 0
        while (i + 1 < interleaved.size) {
            val mono = downmixMono(interleaved[i], interleaved[i + 1])
            interleaved[i] = mono
            interleaved[i + 1] = mono
            i += channels
        }
    }

    fun applyGain(interleaved: FloatArray, gain: Float, peakLimit: Float = 0.99f) {
        if (gain == 1f && peakLimit >= 1f) return
        var peak = 0f
        for (sample in interleaved) peak = maxOf(peak, abs(sample * gain))
        val limited = if (peak > peakLimit && peak > 0f) gain * (peakLimit / peak) else gain
        for (i in interleaved.indices) interleaved[i] *= limited
    }

    fun replayGainLinear(trackDb: Float?, albumDb: Float?, albumMode: Boolean, preampDb: Float): Float {
        val base = when {
            albumMode && albumDb != null -> albumDb
            trackDb != null -> trackDb
            albumDb != null -> albumDb
            else -> 0f
        }
        return dbToLinear(base + preampDb)
    }
}

class Biquad {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f
    private var z1 = 0f
    private var z2 = 0f

    fun setPeaking(sampleRate: Int, freq: Float, q: Float, gainDb: Float) {
        val a = 10f.pow(gainDb / 40f)
        val w0 = (2.0 * PI * freq / sampleRate).toFloat()
        val alpha = (sin(w0) / (2f * q.coerceAtLeast(0.1f)))
        val cosw = cos(w0)
        val nb0 = 1 + alpha * a
        val nb1 = -2 * cosw
        val nb2 = 1 - alpha * a
        val na0 = 1 + alpha / a
        val na1 = -2 * cosw
        val na2 = 1 - alpha / a
        b0 = nb0 / na0
        b1 = nb1 / na0
        b2 = nb2 / na0
        a1 = na1 / na0
        a2 = na2 / na0
    }

    fun process(x: Float): Float {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    fun reset() {
        z1 = 0f
        z2 = 0f
    }
}

class ParametricEq(private val bands: Int = 5) {
    private val filters = Array(bands) { Biquad() }
    var sampleRate: Int = 48000
        private set

    fun configure(sampleRate: Int, centersHz: FloatArray, gainsDb: FloatArray, q: Float = 1.1f) {
        this.sampleRate = sampleRate
        for (i in 0 until bands) {
            val freq = centersHz.getOrElse(i) { 1000f }.coerceIn(20f, sampleRate / 2f - 1f)
            filters[i].setPeaking(sampleRate, freq, q, gainsDb.getOrElse(i) { 0f })
        }
    }

    fun process(sample: Float): Float {
        var value = sample
        for (filter in filters) value = filter.process(value)
        return value
    }

    fun reset() = filters.forEach { it.reset() }

    fun magnitudeDb(freq: Float): Float {
        // Evaluate cascade magnitude by probing a short sine; used by tests.
        val frames = 2048
        var sum = 0.0
        reset()
        repeat(frames) { i ->
            val x = sin(2.0 * PI * freq * i / sampleRate).toFloat()
            val y = process(x)
            if (i > frames / 2) sum += (y * y).toDouble()
        }
        val rms = sqrt(sum / (frames / 2))
        return (20.0 * kotlin.math.log10(rms / 0.70710678118)).toFloat()
    }
}
