package com.example.music.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

data class DspSettings(
    val replayGain: Boolean = false,
    val replayGainAlbumMode: Boolean = false,
    val replayGainTrackDb: Float? = null,
    val replayGainAlbumDb: Float? = null,
    val preampDb: Float = 0f,
    val peakProtect: Boolean = true,
    val equalizerEnabled: Boolean = false,
    val eqBandsDb: FloatArray = FloatArray(5),
    val eqCentersHz: FloatArray = floatArrayOf(60f, 230f, 910f, 3600f, 14000f),
    val parametric: Boolean = false,
    val mono: Boolean = false,
    val dspOrder: String = "replaygain,eq,channel,volume",
    val volume: Float = 1f,
)

@UnstableApi
object PcmAudioEngine {
    val tap = PcmTapProcessor()
    val dsp = DspProcessor()
}

@UnstableApi
class PcmTapProcessor : BaseAudioProcessor() {
    val ring = PcmRingBuffer(4096 * 8)
    @Volatile var sampleRate: Int = 0
    @Volatile var channelCount: Int = 0
    @Volatile var encoding: Int = C.ENCODING_PCM_16BIT
    @Volatile var capturing: Boolean = false
    @Volatile var lastRms: Float = 0f
    private var scratch = FloatArray(4096)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        val duplicate = inputBuffer.asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN)
        if (capturing) copyToRing(duplicate)
        out.put(inputBuffer)
        out.flip()
    }

    override fun onFlush() {
        ring.clear()
    }

    private fun copyToRing(buffer: ByteBuffer) {
        val needed = when (encoding) {
            C.ENCODING_PCM_FLOAT -> buffer.remaining() / 4
            else -> buffer.remaining() / 2
        }
        if (needed <= 0) return
        if (scratch.size < needed) scratch = FloatArray(needed)
        var sum = 0.0
        var count = 0
        when (encoding) {
            C.ENCODING_PCM_FLOAT -> {
                while (buffer.remaining() >= 4 && count < scratch.size) {
                    val value = buffer.float
                    scratch[count] = value
                    sum += value * value
                    count += 1
                }
            }
            else -> {
                while (buffer.remaining() >= 2 && count < scratch.size) {
                    val value = buffer.short / 32768f
                    scratch[count] = value
                    sum += value * value
                    count += 1
                }
            }
        }
        if (count > 0) {
            ring.write(scratch, count)
            lastRms = kotlin.math.sqrt(sum / count).toFloat()
        }
    }
}

@UnstableApi
class DspProcessor : BaseAudioProcessor() {
    @Volatile var settings: DspSettings = DspSettings()
    private val eq = ParametricEq(5)
    private var configuredRate = 0
    private var configuredChannels = 0
    private var encoding = C.ENCODING_PCM_16BIT

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        configuredRate = inputAudioFormat.sampleRate
        configuredChannels = inputAudioFormat.channelCount
        encoding = inputAudioFormat.encoding
        eq.configure(configuredRate, settings.eqCentersHz, settings.eqBandsDb)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val frames = when (encoding) {
            C.ENCODING_PCM_FLOAT -> inputBuffer.remaining() / 4 / configuredChannels.coerceAtLeast(1)
            else -> inputBuffer.remaining() / 2 / configuredChannels.coerceAtLeast(1)
        }
        if (frames <= 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        val channels = configuredChannels.coerceAtLeast(1)
        val pcm = FloatArray(frames * channels)
        val input = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        for (i in pcm.indices) {
            pcm[i] = if (encoding == C.ENCODING_PCM_FLOAT) input.float else input.short / 32768f
        }
        process(pcm, channels)
        val out = replaceOutputBuffer(
            if (encoding == C.ENCODING_PCM_FLOAT) pcm.size * 4 else pcm.size * 2,
        ).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in pcm) {
            val clipped = sample.coerceIn(-1f, 1f)
            if (encoding == C.ENCODING_PCM_FLOAT) out.putFloat(clipped) else out.putShort((clipped * 32767f).toInt().toShort())
        }
        out.flip()
    }

    override fun onFlush() {
        eq.reset()
    }

    private fun process(pcm: FloatArray, channels: Int) {
        val cfg = settings
        val order = cfg.dspOrder.split(',').map { it.trim() }.ifEmpty { listOf("replaygain", "eq", "channel", "volume") }
        order.forEach { stage ->
            when (stage) {
                "replaygain" -> if (cfg.replayGain) {
                    val gain = DspMath.replayGainLinear(
                        cfg.replayGainTrackDb,
                        cfg.replayGainAlbumDb,
                        cfg.replayGainAlbumMode,
                        cfg.preampDb,
                    )
                    DspMath.applyGain(pcm, gain, if (cfg.peakProtect) 0.99f else 8f)
                }
                "eq" -> if (cfg.equalizerEnabled || cfg.parametric) {
                    if (eq.sampleRate != configuredRate) {
                        eq.configure(configuredRate, cfg.eqCentersHz, cfg.eqBandsDb)
                    }
                    var i = 0
                    while (i < pcm.size) {
                        for (ch in 0 until channels) {
                            pcm[i + ch] = eq.process(pcm[i + ch])
                        }
                        i += channels
                    }
                }
                "channel" -> if (cfg.mono) DspMath.applyMono(pcm, channels)
                "volume" -> if (cfg.volume != 1f) DspMath.applyGain(pcm, cfg.volume, 1f)
            }
        }
        if (cfg.peakProtect) {
            var peak = 0f
            pcm.forEach { peak = maxOf(peak, abs(it)) }
            if (peak > 0.99f) DspMath.applyGain(pcm, 0.99f / peak, 1f)
        }
    }
}
