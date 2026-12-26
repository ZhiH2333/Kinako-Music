package com.example.music

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs

@Composable
fun rememberSmoothPositionMs(
    positionMs: Long,
    isPlaying: Boolean,
    speed: Float,
    durationMs: Long,
): Long {
    var displayed by remember { mutableLongStateOf(positionMs) }
    val latestPosition = rememberUpdatedState(positionMs)
    val latestPlaying = rememberUpdatedState(isPlaying)
    val latestSpeed = rememberUpdatedState(speed)
    val latestDuration = rememberUpdatedState(durationMs)

    LaunchedEffect(Unit) {
        var anchorPosition = latestPosition.value
        var anchorElapsed = SystemClock.elapsedRealtime()
        while (true) {
            withFrameNanos {
                val sampled = latestPosition.value
                val now = SystemClock.elapsedRealtime()
                if (abs(sampled - displayed) > 180L || !latestPlaying.value) {
                    displayed = sampled
                    anchorPosition = sampled
                    anchorElapsed = now
                } else {
                    val advanced = anchorPosition + ((now - anchorElapsed) * latestSpeed.value).toLong()
                    displayed = if (latestDuration.value > 0L) {
                        advanced.coerceIn(0L, latestDuration.value)
                    } else {
                        advanced.coerceAtLeast(0L)
                    }
                    if (abs(sampled - displayed) > 180L) {
                        displayed = sampled
                        anchorPosition = sampled
                        anchorElapsed = now
                    }
                }
            }
        }
    }
    return displayed
}
