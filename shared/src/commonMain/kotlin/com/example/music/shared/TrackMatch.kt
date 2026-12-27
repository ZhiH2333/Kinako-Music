package com.example.music.shared

private val BracketRegex = Regex("""[\(\[（【].*?[\)\]）】]""")
private val NonWordRegex = Regex("""[^\p{L}\p{N}]+""")
private val VersionConflict = listOf(
    "live", "remix", "伴奏", "karaoke", "instrumental", "off vocal", "offvocal",
    "sped up", "slowed", "nightcore", "cover", "翻唱", "重录", "acoustic",
)

data class MatchQuery(
    val title: String,
    val artist: String,
    val album: String = "",
    val durationSeconds: Int = 0,
)

data class MatchCandidate(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationSeconds: Int = 0,
)

data class MatchScore(
    val candidate: MatchCandidate,
    val score: Double,
    val blocked: Boolean,
    val reason: String,
)

object TrackMatch {
    fun normalize(raw: String): String =
        raw.lowercase()
            .replace(BracketRegex, " ")
            .replace(NonWordRegex, " ")
            .trim()
            .replace(Regex("""\s+"""), " ")

    fun versionConflict(left: String, right: String): Boolean {
        val a = left.lowercase()
        val b = right.lowercase()
        return VersionConflict.any { token -> (token in a) != (token in b) }
    }

    fun score(query: MatchQuery, candidate: MatchCandidate): MatchScore {
        if (versionConflict(query.title, candidate.title)) {
            return MatchScore(candidate, 0.0, blocked = true, reason = "版本冲突")
        }
        val title = similarity(normalize(query.title), normalize(candidate.title))
        val artist = similarity(normalize(query.artist), normalize(candidate.artist))
        val album = if (query.album.isBlank() || candidate.album.isBlank()) {
            0.4
        } else {
            similarity(normalize(query.album), normalize(candidate.album))
        }
        val duration = when {
            query.durationSeconds <= 0 || candidate.durationSeconds <= 0 -> 0.4
            kotlin.math.abs(query.durationSeconds - candidate.durationSeconds) <= 2 -> 1.0
            kotlin.math.abs(query.durationSeconds - candidate.durationSeconds) <= 8 -> 0.6
            else -> 0.0
        }
        val score = title * 0.40 + artist * 0.30 + duration * 0.20 + album * 0.10
        val blocked = title < 0.55 || artist < 0.45
        return MatchScore(candidate, score, blocked, if (blocked) "低可信" else "可配对")
    }

    fun best(query: MatchQuery, candidates: List<MatchCandidate>, minScore: Double = 0.72): MatchScore? =
        candidates.map { score(query, it) }
            .filter { !it.blocked }
            .maxByOrNull { it.score }
            ?.takeIf { it.score >= minScore }

    private fun similarity(left: String, right: String): Double {
        if (left.isEmpty() || right.isEmpty()) return 0.0
        if (left == right) return 1.0
        if (left.contains(right) || right.contains(left)) return 0.82
        val leftTokens = left.split(' ').toSet()
        val rightTokens = right.split(' ').toSet()
        val inter = leftTokens.intersect(rightTokens).size.toDouble()
        val union = leftTokens.union(rightTokens).size.toDouble().coerceAtLeast(1.0)
        return inter / union
    }
}
