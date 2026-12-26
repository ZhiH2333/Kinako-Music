package com.example.music

private val BracketRegex = Regex("""[\(\[（【].*?[\)\]）】]""")
private val NonWordRegex = Regex("""[^\p{L}\p{N}]+""")

fun normalizeTrackText(raw: String): String =
    raw.lowercase()
        .replace(BracketRegex, " ")
        .replace(NonWordRegex, " ")
        .trim()
        .replace(Regex("""\s+"""), " ")

fun baseTrackTitle(raw: String): String = normalizeTrackText(raw.substringBefore(" - ").substringBefore(" feat"))

fun artistMatches(expected: String, candidate: String): Boolean {
    val wanted = normalizeTrackText(expected)
    val found = normalizeTrackText(candidate)
    if (wanted.isEmpty() || found.isEmpty()) return false
    return found == wanted || found.contains(wanted) || wanted.contains(found)
}

fun titleMatches(expected: String, candidate: String): Boolean {
    val wanted = normalizeTrackText(expected)
    val found = normalizeTrackText(candidate)
    if (wanted.isEmpty() || found.isEmpty()) return false
    if (found == wanted) return true
    if (baseTrackTitle(candidate) == baseTrackTitle(expected)) return true
    return found.contains(wanted) || wanted.contains(found)
}

/**
 * Picks the best Meting search hit. Weak artist matches are dropped so covers
 * and karaoke versions do not replace the requested recording.
 */
fun bestMetingCandidate(
    candidates: List<MetingCandidate>,
    title: String,
    artist: String,
): MetingCandidate? {
    val wantedTitle = normalizeTrackText(title)
    val wantedBase = baseTrackTitle(title)
    return candidates.mapNotNull { candidate ->
        if (candidate.title.isBlank() || candidate.artist.isBlank() || candidate.lrcUrl.isBlank()) {
            return@mapNotNull null
        }
        if (!artistMatches(artist, candidate.artist)) return@mapNotNull null
        val normalizedTitle = normalizeTrackText(candidate.title)
        var score = 0
        score += when {
            normalizedTitle == wantedTitle -> 4
            baseTrackTitle(candidate.title) == wantedBase -> 3
            titleMatches(title, candidate.title) -> 1
            else -> return@mapNotNull null
        }
        score += if (normalizeTrackText(candidate.artist) == normalizeTrackText(artist)) 5 else 2
        candidate to score
    }.maxByOrNull { it.second }?.first
}

data class MetingCandidate(
    val title: String,
    val artist: String,
    val lrcUrl: String,
)
