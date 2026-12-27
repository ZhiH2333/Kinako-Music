package com.example.music.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.Equalizer
import android.os.Build
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.music.AppSettings
import com.example.music.Song
import kotlin.math.pow

data class OutputDevice(
    val id: Int,
    val name: String,
    val typeLabel: String,
    val isUsb: Boolean,
)

data class AudioPathInfo(
    val inputFormat: String,
    val decoder: String,
    val dsp: String,
    val outputDevice: String,
    val sampleRate: Int,
    val exclusive: Boolean,
    val mixerNote: String,
)

@UnstableApi
object AudioPipeline {
    fun listOutputs(context: Context): List<OutputDevice> {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter { it.type != AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
            .map { device ->
            OutputDevice(
                id = device.id,
                name = device.productName?.toString()?.ifBlank { typeLabel(device.type) } ?: typeLabel(device.type),
                typeLabel = typeLabel(device.type),
                isUsb = device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                    device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    device.type == AudioDeviceInfo.TYPE_USB_ACCESSORY,
            )
        }
    }

    fun applyPreferredDevice(player: ExoPlayer, context: Context, deviceId: Int) {
        if (Build.VERSION.SDK_INT < 23) return
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val device = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.id == deviceId }
        if (device?.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE) {
            player.setPreferredAudioDevice(null)
            return
        }
        player.setPreferredAudioDevice(device)
    }

    fun replayGainVolume(song: Song, enabled: Boolean): Float {
        if (!enabled) return 1f
        val db = song.replayGainTrack ?: song.replayGainAlbum ?: return 1f
        return 10f.pow(db / 20f).coerceIn(0.1f, 1.5f)
    }

    fun applyEqualizer(sessionId: Int, enabled: Boolean, bandsCsv: String): Equalizer? {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return null
        return runCatching {
            val eq = Equalizer(0, sessionId)
            eq.enabled = enabled
            val values = bandsCsv.split(',').mapNotNull { it.trim().toShortOrNull() }
            val bandCount = eq.numberOfBands.toInt()
            for (i in 0 until bandCount) {
                val millibels = ((values.getOrNull(i) ?: 0) * 100).toShort()
                val range = eq.bandLevelRange
                eq.setBandLevel(i.toShort(), millibels.coerceIn(range[0], range[1]))
            }
            eq
        }.getOrNull()
    }

    fun hardwareEqBands(sessionId: Int): FloatArray {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId == 0) return floatArrayOf()
        return runCatching {
            val eq = Equalizer(0, sessionId)
            val centers = FloatArray(eq.numberOfBands.toInt()) { index ->
                eq.getCenterFreq(index.toShort()) / 1000f
            }
            eq.release()
            centers
        }.getOrDefault(floatArrayOf())
    }

    fun describePath(
        song: Song?,
        settings: AppSettings,
        device: OutputDevice?,
        decoderName: String,
        observedSampleRate: Int = 0,
        observedChannels: Int = 0,
    ): AudioPathInfo {
        val dspActive = PcmAudioEngine.dsp.settings
        val dsp = settings.dspOrder.split(',').map { it.trim() }.filter { stage ->
            when (stage) {
                "replaygain" -> dspActive.replayGain
                "eq" -> dspActive.equalizerEnabled || dspActive.parametric
                "channel" -> dspActive.mono
                "volume" -> true
                else -> false
            }
        }.joinToString(" → ").ifBlank { "直通" }
        val decoder = decoderName.ifBlank { "未知" }
        val rate = observedSampleRate.takeIf { it > 0 } ?: 0
        val preferred = device?.name ?: "未指定偏好"
        return AudioPathInfo(
            inputFormat = song?.let { "${it.formatLabel} ${it.sampleRate.takeIf { sr -> sr > 0 } ?: "未知"}Hz" } ?: "无",
            decoder = decoder,
            dsp = dsp,
            outputDevice = preferred,
            sampleRate = rate,
            exclusive = false,
            mixerNote = buildString {
                append("实际输出采样率：")
                append(if (rate > 0) "${rate}Hz" else "未知")
                append(" · 声道：")
                append(if (observedChannels > 0) observedChannels.toString() else "未知")
                append(" · 系统混音路径，不能视为 bit-perfect 或独占")
                if (settings.followSampleRate) append(" · 跟随采样率仅表示不主动改偏好，硬件是否匹配未知")
            },
        )
    }

    fun channelCountFor(mode: String, sourceChannels: Int): Int = when (mode) {
        "mono" -> 1
        "stereo" -> 2
        else -> sourceChannels.coerceAtLeast(2)
    }

    private fun typeLabel(type: Int): String = when (type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "扬声器"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "有线耳机"
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "蓝牙"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> "USB"
        AudioDeviceInfo.TYPE_HDMI -> "HDMI"
        else -> "输出设备"
    }
}

@UnstableApi
fun Player.applySpeedPitch(speed: Float, pitch: Float) {
    playbackParameters = playbackParameters.withSpeed(speed.coerceIn(0.5f, 2f)).withPitch(pitch.coerceIn(0.5f, 2f))
}
