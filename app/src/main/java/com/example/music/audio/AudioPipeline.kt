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

    fun describePath(
        song: Song?,
        settings: AppSettings,
        device: OutputDevice?,
        decoderName: String,
    ): AudioPathInfo {
        val exclusive = settings.exclusiveUsb && device?.isUsb == true
        val dsp = buildList {
            if (settings.replayGain) add("ReplayGain")
            if (settings.equalizerEnabled) add("EQ")
            if (settings.channelMode != "stereo") add(settings.channelMode)
            add("音量")
        }.joinToString(" → ")
        return AudioPathInfo(
            inputFormat = song?.let { "${it.formatLabel} ${it.sampleRate.takeIf { sr -> sr > 0 } ?: "?"}Hz" } ?: "无",
            decoder = decoderName,
            dsp = dsp,
            outputDevice = device?.name ?: "系统默认",
            sampleRate = song?.sampleRate ?: 0,
            exclusive = exclusive,
            mixerNote = if (exclusive) "USB 设备优先独占" else "系统混音路径",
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
