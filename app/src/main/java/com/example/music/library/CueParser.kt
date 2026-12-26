package com.example.music.library

data class CueTrack(
    val number: Int,
    val title: String,
    val performer: String,
    val startMs: Long,
    val endMs: Long,
)

data class CueSheet(
    val fileName: String,
    val albumTitle: String,
    val albumPerformer: String,
    val tracks: List<CueTrack>,
)

object CueParser {
    private val fileRegex = Regex("""^\s*FILE\s+"?(.+?)"?\s+\w+\s*$""", RegexOption.IGNORE_CASE)
    private val trackRegex = Regex("""^\s*TRACK\s+(\d+)\s+AUDIO\s*$""", RegexOption.IGNORE_CASE)
    private val titleRegex = Regex("""^\s*TITLE\s+"?(.*?)"?\s*$""", RegexOption.IGNORE_CASE)
    private val performerRegex = Regex("""^\s*PERFORMER\s+"?(.*?)"?\s*$""", RegexOption.IGNORE_CASE)
    private val indexRegex = Regex("""^\s*INDEX\s+0*1\s+(\d+):(\d+):(\d+)\s*$""", RegexOption.IGNORE_CASE)

    fun parse(text: String, audioDurationMs: Long = 0L): CueSheet? {
        var fileName = ""
        var albumTitle = ""
        var albumPerformer = ""
        var inTrack = false
        var currentNumber = 0
        var currentTitle = ""
        var currentPerformer = ""
        var currentStart = 0L
        val raw = mutableListOf<CueTrack>()

        fun flush(endMs: Long) {
            if (currentNumber <= 0) return
            raw += CueTrack(
                number = currentNumber,
                title = currentTitle.ifBlank { "Track $currentNumber" },
                performer = currentPerformer.ifBlank { albumPerformer },
                startMs = currentStart,
                endMs = endMs,
            )
        }

        for (line in text.lineSequence()) {
            fileRegex.matchEntire(line)?.let {
                fileName = it.groupValues[1].trim()
                return@let
            }
            trackRegex.matchEntire(line)?.let {
                if (inTrack) flush(0L)
                inTrack = true
                currentNumber = it.groupValues[1].toInt()
                currentTitle = ""
                currentPerformer = albumPerformer
                currentStart = 0L
                return@let
            }
            titleRegex.matchEntire(line)?.let {
                if (inTrack) currentTitle = it.groupValues[1].trim() else albumTitle = it.groupValues[1].trim()
                return@let
            }
            performerRegex.matchEntire(line)?.let {
                if (inTrack) currentPerformer = it.groupValues[1].trim() else albumPerformer = it.groupValues[1].trim()
                return@let
            }
            indexRegex.matchEntire(line)?.let {
                val min = it.groupValues[1].toLong()
                val sec = it.groupValues[2].toLong()
                val frames = it.groupValues[3].toLong()
                currentStart = ((min * 60L + sec) * 1000L) + (frames * 1000L / 75L)
            }
        }
        if (inTrack) flush(0L)
        if (raw.isEmpty() || fileName.isBlank()) return null
        val filled = raw.mapIndexed { index, track ->
            val end = raw.getOrNull(index + 1)?.startMs ?: audioDurationMs
            track.copy(endMs = if (end > track.startMs) end else audioDurationMs)
        }
        return CueSheet(fileName, albumTitle, albumPerformer, filled)
    }

    fun framesToMs(min: Int, sec: Int, frames: Int): Long =
        ((min * 60L + sec) * 1000L) + (frames * 1000L / 75L)
}
