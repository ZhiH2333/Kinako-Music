package com.example.music.analysis

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlin.math.log10
import kotlin.math.sqrt

object LoudnessScanner {
    fun gainDbFromRms(rms: Double): Float {
        if (rms <= 1e-9) return 0f
        val db = 20.0 * log10(rms)
        return (-18.0 - db).toFloat().coerceIn(-12f, 12f)
    }

    fun measureGainDb(context: Context, uri: Uri): Float? {
        val extractor = MediaExtractor()
        return runCatching {
            extractor.setDataSource(context, uri, null)
            val track = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var sumSquares = 0.0
            var samples = 0L
            var inputDone = false
            var outputDone = false
            val deadline = System.currentTimeMillis() + 8_000L
            while (!outputDone && System.currentTimeMillis() < deadline && samples < 44100L * 20) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(5_000)
                    if (inIndex >= 0) {
                        val buffer = codec.getInputBuffer(inIndex) ?: continue
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIndex = codec.dequeueOutputBuffer(info, 5_000)
                if (outIndex >= 0) {
                    val out = codec.getOutputBuffer(outIndex)
                    if (out != null && info.size > 0) {
                        out.position(info.offset)
                        out.limit(info.offset + info.size)
                        while (out.remaining() >= 2) {
                            val sample = out.short / 32768.0
                            sumSquares += sample * sample
                            samples += 1
                        }
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                }
            }
            codec.stop()
            codec.release()
            if (samples < 1000) null else gainDbFromRms(sqrt(sumSquares / samples.toDouble()))
        }.getOrNull().also {
            extractor.release()
        }
    }
}
