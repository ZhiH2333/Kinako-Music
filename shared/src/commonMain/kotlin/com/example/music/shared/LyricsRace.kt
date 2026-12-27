package com.example.music.shared

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

enum class LyricLookupStatus {
    Hit,
    Empty,
    Invalid,
    Offline,
    RateLimited,
    Unavailable,
    Timeout,
    Forbidden,
}

data class LyricLookupHit(
    val source: String,
    val lines: List<LyricLine>,
    val rawText: String,
    val synced: Boolean,
    val trusted: Boolean,
    val status: LyricLookupStatus = LyricLookupStatus.Hit,
    val retryAfterMs: Long? = null,
)

data class LyricSourceJob(
    val name: String,
    val timeoutMs: Long,
    val block: suspend () -> LyricLookupHit?,
)

object LyricsRace {
    suspend fun firstTrusted(
        jobs: List<LyricSourceJob>,
        overallTimeoutMs: Long,
        parallelism: Int = 3,
    ): LyricLookupHit? = coroutineScope {
        if (jobs.isEmpty()) return@coroutineScope null
        val channel = Channel<LyricLookupHit?>(jobs.size)
        val limited = jobs.take(parallelism.coerceAtLeast(1))
        val workers = limited.map { job ->
            async {
                val hit = try {
                    withTimeoutOrNull(job.timeoutMs) { job.block() }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Throwable) {
                    null
                }
                channel.send(hit)
                hit
            }
        }
        val winner = withTimeoutOrNull(overallTimeoutMs) {
            var remaining = workers.size
            var fallback: LyricLookupHit? = null
            while (remaining > 0) {
                val hit = channel.receive()
                remaining -= 1
                if (hit != null && hit.trusted && hit.lines.size >= 2 && hit.synced) {
                    workers.forEach { it.cancel() }
                    return@withTimeoutOrNull hit
                }
                if (hit != null && hit.lines.size >= 2 && fallback == null) {
                    fallback = hit
                }
            }
            fallback
        }
        workers.forEach { it.cancel() }
        channel.close()
        winner
    }
}
