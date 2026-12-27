package com.example.music.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class SpectrumFrame(
    val bandsDb: FloatArray,
    val peaksDb: FloatArray,
    val sampleRate: Int,
    val channelCount: Int,
    val silent: Boolean,
    val source: String,
) {
    override fun equals(other: Any?): Boolean = other is SpectrumFrame &&
        bandsDb.contentEquals(other.bandsDb) &&
        sampleRate == other.sampleRate &&
        silent == other.silent

    override fun hashCode(): Int = bandsDb.contentHashCode()
}

class SpectrumAnalyzer(
    val fftSize: Int = 4096,
    val bandCount: Int = 32,
    private val peakHold: Boolean = true,
) {
    private val window = FloatArray(fftSize) { i ->
        (0.5 - 0.5 * cos(2.0 * PI * i / (fftSize - 1))).toFloat()
    }
    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val peaks = FloatArray(bandCount) { FLOOR_DB }
    private val smooth = FloatArray(bandCount) { FLOOR_DB }

    fun reset() {
        peaks.fill(FLOOR_DB)
        smooth.fill(FLOOR_DB)
    }

    fun analyze(
        interleaved: FloatArray,
        frames: Int,
        channels: Int,
        sampleRate: Int,
        source: String = "pcm",
    ): SpectrumFrame {
        val bands = FloatArray(bandCount) { FLOOR_DB }
        if (frames <= 0 || channels <= 0 || sampleRate <= 0) {
            return SpectrumFrame(bands, peaks.copyOf(), sampleRate, channels, silent = true, source = source)
        }
        val usable = min(frames, fftSize)
        val power = FloatArray(fftSize / 2)
        var energy = 0.0
        for (ch in 0 until channels) {
            real.fill(0f)
            imag.fill(0f)
            var mean = 0.0
            for (i in 0 until usable) {
                mean += interleaved[i * channels + ch]
            }
            mean /= usable
            for (i in 0 until usable) {
                val sample = (interleaved[i * channels + ch] - mean.toFloat()) * window[i]
                real[i] = sample
                energy += sample * sample
            }
            fft(real, imag)
            val scale = 2.0 / fftSize
            for (bin in power.indices) {
                val re = real[bin] * scale
                val im = imag[bin] * scale
                power[bin] = (power[bin] + re * re + im * im).toFloat()
            }
        }
        val silent = energy < 1e-10
        val nyquist = sampleRate / 2.0
        val maxHz = min(20_000.0, nyquist)
        val minHz = 20.0
        val logMin = ln(minHz)
        val logMax = ln(maxHz)
        for (band in 0 until bandCount) {
            val startHz = kotlin.math.exp(logMin + (logMax - logMin) * band / bandCount)
            val endHz = kotlin.math.exp(logMin + (logMax - logMin) * (band + 1) / bandCount)
            val startBin = ((startHz / sampleRate) * fftSize).toInt().coerceIn(1, power.lastIndex)
            val endBin = ((endHz / sampleRate) * fftSize).toInt().coerceIn(startBin, power.lastIndex)
            var sum = 0.0
            var count = 0
            for (bin in startBin..endBin) {
                sum += power[bin]
                count += 1
            }
            val mag = if (count == 0) 0.0 else sqrt(sum / channels)
            val db = if (silent || mag <= 1e-12) FLOOR_DB else (20.0 * log10(mag)).toFloat().coerceIn(FLOOR_DB, 0f)
            val risen = if (db > smooth[band]) db else smooth[band] * 0.65f + db * 0.35f
            smooth[band] = risen
            if (peakHold) {
                peaks[band] = max(peaks[band] - 0.6f, risen)
            } else {
                peaks[band] = risen
            }
            bands[band] = if (silent) FLOOR_DB else risen
        }
        return SpectrumFrame(bands, peaks.copyOf(), sampleRate, channels, silent, source)
    }

    fun peakBand(frame: SpectrumFrame): Int =
        frame.bandsDb.indices.maxBy { frame.bandsDb[it] }

    companion object {
        const val FLOOR_DB = -90f

        fun sine(
            frequencyHz: Double,
            sampleRate: Int,
            frames: Int,
            channels: Int = 2,
            amplitude: Float = 0.5f,
            invertRight: Boolean = false,
            leftOnly: Boolean = false,
        ): FloatArray {
            val out = FloatArray(frames * channels)
            for (i in 0 until frames) {
                val sample = (amplitude * sin(2.0 * PI * frequencyHz * i / sampleRate)).toFloat()
                for (ch in 0 until channels) {
                    out[i * channels + ch] = when {
                        leftOnly && ch > 0 -> 0f
                        invertRight && ch == 1 -> -sample
                        else -> sample
                    }
                }
            }
            return out
        }
    }

    private fun fft(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wlenRe = cos(ang).toFloat()
            val wlenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                for (k in 0 until len / 2) {
                    val uRe = re[i + k]
                    val uIm = im[i + k]
                    val vRe = re[i + k + len / 2] * wRe - im[i + k + len / 2] * wIm
                    val vIm = re[i + k + len / 2] * wIm + im[i + k + len / 2] * wRe
                    re[i + k] = uRe + vRe
                    im[i + k] = uIm + vIm
                    re[i + k + len / 2] = uRe - vRe
                    im[i + k + len / 2] = uIm - vIm
                    val nextRe = wRe * wlenRe - wIm * wlenIm
                    wIm = wRe * wlenIm + wIm * wlenRe
                    wRe = nextRe
                }
                i += len
            }
            len = len shl 1
        }
    }
}
