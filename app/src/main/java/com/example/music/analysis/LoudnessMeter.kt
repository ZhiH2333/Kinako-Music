package com.example.music.analysis

import kotlin.math.log10
import kotlin.math.sqrt

data class LoudnessMeasurement(
    val integratedLufs: Float,
    val peakDb: Float,
    val method: String,
    val measuredMs: Long,
)

object LoudnessMeter {
    fun rmsEstimate(samples: FloatArray): LoudnessMeasurement {
        if (samples.isEmpty()) return LoudnessMeasurement(0f, -90f, "快速估算", 0L)
        var sum = 0.0
        var peak = 0f
        samples.forEach { sample ->
            sum += sample * sample
            peak = maxOf(peak, kotlin.math.abs(sample))
        }
        val rms = sqrt(sum / samples.size)
        val lufs = if (rms <= 1e-9) -90f else (20.0 * log10(rms)).toFloat()
        val peakDb = if (peak <= 1e-9f) -90f else (20.0 * log10(peak.toDouble())).toFloat()
        return LoudnessMeasurement(lufs, peakDb, "快速估算", 0L)
    }

    fun integrated(samples: FloatArray, sampleRate: Int): LoudnessMeasurement {
        if (samples.isEmpty() || sampleRate <= 0) return LoudnessMeasurement(0f, -90f, "实际测量", 0L)
        val block = (sampleRate * 0.4).toInt().coerceAtLeast(1)
        val hop = (sampleRate * 0.1).toInt().coerceAtLeast(1)
        val blocks = mutableListOf<Double>()
        var peak = 0f
        var i = 0
        while (i + block <= samples.size) {
            var sum = 0.0
            for (j in 0 until block) {
                val s = samples[i + j]
                sum += s * s
                peak = maxOf(peak, kotlin.math.abs(s))
            }
            val mean = sum / block
            if (mean > 1e-12) blocks += mean
            i += hop
        }
        if (blocks.isEmpty()) return rmsEstimate(samples).copy(method = "实际测量")
        val ungated = blocks.average()
        val gate = ungated * 0.1
        val gated = blocks.filter { it >= gate }.ifEmpty { blocks }
        val integrated = gated.average()
        val lufs = (-0.691 + 10.0 * log10(integrated)).toFloat()
        val peakDb = if (peak <= 1e-9f) -90f else (20.0 * log10(peak.toDouble())).toFloat()
        val measuredMs = samples.size * 1000L / sampleRate
        return LoudnessMeasurement(lufs, peakDb, "实际测量", measuredMs)
    }

    fun gainToTarget(measurement: LoudnessMeasurement, targetLufs: Float = -18f): Float =
        (targetLufs - measurement.integratedLufs).coerceIn(-12f, 12f)
}
