package com.example.music.library

data class ScanOptions(
    val minDurationMs: Long = 1_000L,
    val hiddenFolders: List<String> = emptyList(),
) {
    fun hides(folder: String, path: String): Boolean {
        if (hiddenFolders.isEmpty()) return false
        val haystack = "$folder\n$path".lowercase()
        return hiddenFolders.any { needle ->
            val trimmed = needle.trim().trimEnd('/').lowercase()
            trimmed.isNotEmpty() && haystack.contains(trimmed)
        }
    }

    companion object {
        fun from(minDurationSec: Int, hiddenFolders: String): ScanOptions = ScanOptions(
            minDurationMs = (minDurationSec.coerceAtLeast(0) * 1_000L).coerceAtLeast(1_000L),
            hiddenFolders = hiddenFolders.split('\n', ',', ';').map { it.trim() }.filter { it.isNotEmpty() },
        )
    }
}
