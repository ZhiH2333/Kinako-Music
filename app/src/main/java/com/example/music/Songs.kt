package com.example.music

data class Song(val title: String, val artist: String, val durationSeconds: Int)

val songs = listOf(
    Song("On & On", "Cartoon, Jéja feat. Daniel Levi", 207),
    Song("Heroes Tonight", "Janji feat. Johnning", 208),
    Song("Sky High", "Elektronomia", 236),
    Song("Invincible", "DEAF KEV", 280),
    Song("My Heart", "Different Heaven & EH!DE", 267),
    Song("Feel Good", "Syn Cole", 182),
    Song("Symbolism", "Electro-Light", 293),
    Song("Why We Lose", "Cartoon, Jéja feat. Coleman Trapp", 198),
)

fun formatTime(seconds: Int): String =
    "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
