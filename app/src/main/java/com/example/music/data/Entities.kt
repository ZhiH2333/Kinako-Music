package com.example.music.data

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.music.Song
import com.example.music.looksLossless
import com.example.music.seedColorArgb

@Entity(
    tableName = "tracks",
    indices = [
        Index("title"),
        Index("artist"),
        Index("album"),
        Index("folder"),
        Index("libraryId"),
        Index("favorite"),
        Index("missing"),
        Index("albumArtist"),
        Index("rating"),
    ],
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val mediaStoreId: Long = 0L,
    val uri: String,
    val path: String = "",
    val folder: String = "",
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String = "",
    val trackNumber: Int = 0,
    val discNumber: Int = 0,
    val year: Int = 0,
    val genre: String = "",
    val composer: String = "",
    val durationMs: Long = 0L,
    val mimeType: String = "",
    val sampleRate: Int = 0,
    val bitDepth: Int = 0,
    val bitrate: Int = 0,
    val channels: Int = 0,
    val sizeBytes: Long = 0L,
    val dateAdded: Long = 0L,
    val dateModified: Long = 0L,
    val rating: Int = 0,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val favorite: Boolean = false,
    val lyrics: String = "",
    val replayGainTrack: Float? = null,
    val replayGainAlbum: Float? = null,
    val cuePath: String? = null,
    val cueStartMs: Long = 0L,
    val cueEndMs: Long = 0L,
    val libraryId: String = "local",
    val missing: Boolean = false,
    val lossless: Boolean = false,
    val artworkUri: String? = null,
    val lyricsOffsetMs: Long = 0L,
) {
    fun toSong(): Song = Song(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationSeconds = (durationMs / 1000L).toInt().coerceAtLeast(1),
        seedColorArgb = seedColorArgb(title + artist),
        year = if (year > 0) year.toString() else "",
        genre = genre,
        artworkUrl = artworkUri,
        hasVocals = !looksInstrumental(title, album),
        sourceTag = if (libraryId == "local") "本地文件" else libraryId,
        mediaUri = uri,
        albumId = mediaStoreId,
        filePath = path,
        albumArtist = albumArtist,
        trackNumber = trackNumber,
        discNumber = discNumber,
        composer = composer,
        folder = folder,
        path = path,
        mimeType = mimeType,
        sampleRate = sampleRate,
        bitDepth = bitDepth,
        bitrate = bitrate,
        channels = channels,
        sizeBytes = sizeBytes,
        dateAdded = dateAdded,
        rating = rating,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt,
        favorite = favorite,
        lyricsText = lyrics,
        replayGainTrack = replayGainTrack,
        replayGainAlbum = replayGainAlbum,
        cueStartMs = cueStartMs,
        cueEndMs = cueEndMs,
        libraryId = libraryId,
        missing = missing,
        lossless = lossless || looksLossless(mimeType, path),
        durationMs = durationMs,
        lyricsOffsetMs = lyricsOffsetMs,
    )
}

@Fts4(contentEntity = TrackEntity::class)
@Entity(tableName = "tracks_fts")
data class TrackFts(
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val genre: String,
    val folder: String,
    val composer: String,
    val lyrics: String,
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val smartRule: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "position"])
data class PlaylistTrackEntity(
    val playlistId: String,
    val trackId: String,
    val position: Int,
)

@Entity(tableName = "queue_items")
data class QueueItemEntity(
    @PrimaryKey val position: Int,
    val trackId: String,
    val entryId: String = "",
)

@Entity(tableName = "queue_meta")
data class QueueMetaEntity(
    @PrimaryKey val id: Int = 1,
    val playOrder: String = "",
    val currentEntryId: String? = null,
    val shuffleEnabled: Boolean = false,
    val repeatMode: String = "All",
    val version: Long = 0L,
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: String,
    val positionMs: Long,
    val label: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "play_history")
data class PlayHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: String,
    val playedAt: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L,
)

@Entity(tableName = "libraries")
data class LibraryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val root: String,
    val enabled: Boolean = true,
)

@Entity(tableName = "scan_state")
data class ScanStateEntity(
    @PrimaryKey val libraryId: String,
    val lastScanAt: Long = 0L,
    val lastModifiedWatermark: Long = 0L,
)

private fun looksInstrumental(title: String, album: String): Boolean {
    val text = "$title $album".lowercase()
    return "instrumental" in text || "纯音乐" in text
}
