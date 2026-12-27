package com.example.music.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
    @Query("SELECT * FROM tracks WHERE missing = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE missing = 0 ORDER BY title COLLATE NOCASE ASC")
    suspend fun allTracks(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun track(id: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun tracksByIds(ids: List<String>): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Query("SELECT * FROM tracks WHERE libraryId = :libraryId")
    suspend fun tracksForLibrary(libraryId: String): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE missing = 0 AND (sampleRate = 0 OR lyrics = '')")
    suspend fun tracksNeedingTags(): List<TrackEntity>

    @Query(
        """
        UPDATE tracks SET
            title = :title, artist = :artist, album = :album, albumArtist = :albumArtist,
            trackNumber = :trackNumber, discNumber = :discNumber, year = :year, genre = :genre,
            composer = :composer, durationMs = :durationMs, sampleRate = :sampleRate, bitDepth = :bitDepth,
            bitrate = :bitrate, channels = :channels, lyrics = :lyrics,
            replayGainTrack = :replayGainTrack, replayGainAlbum = :replayGainAlbum
        WHERE id = :id
        """,
    )
    suspend fun updateScannedTags(
        id: String,
        title: String,
        artist: String,
        album: String,
        albumArtist: String,
        trackNumber: Int,
        discNumber: Int,
        year: Int,
        genre: String,
        composer: String,
        durationMs: Long,
        sampleRate: Int,
        bitDepth: Int,
        bitrate: Int,
        channels: Int,
        lyrics: String,
        replayGainTrack: Float?,
        replayGainAlbum: Float?,
    )

    @Query("UPDATE tracks SET missing = 1 WHERE libraryId = :libraryId AND id NOT IN (:keepIds)")
    suspend fun markMissingExcept(libraryId: String, keepIds: List<String>)

    @Query("UPDATE tracks SET missing = 1 WHERE libraryId = :libraryId")
    suspend fun markLibraryMissing(libraryId: String)

    @Query("UPDATE tracks SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE tracks SET rating = :rating WHERE id = :id")
    suspend fun setRating(id: String, rating: Int)

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = :at WHERE id = :id")
    suspend fun bumpPlayCount(id: String, at: Long)

    @Query("UPDATE tracks SET lyrics = :lyrics WHERE id = :id")
    suspend fun setLyrics(id: String, lyrics: String)

    @Query("UPDATE tracks SET lyricsOffsetMs = :offsetMs WHERE id = :id")
    suspend fun setLyricsOffset(id: String, offsetMs: Long)

    @Query("UPDATE tracks SET artworkUri = :artworkUri WHERE id = :id")
    suspend fun setArtworkUri(id: String, artworkUri: String?)

    @Query("UPDATE tracks SET replayGainTrack = :gain WHERE id = :id")
    suspend fun setReplayGainTrack(id: String, gain: Float)

    @Query("UPDATE tracks SET uri = :uri, path = :path, folder = :folder, missing = 0 WHERE id = :id")
    suspend fun relocate(id: String, uri: String, path: String, folder: String)

    @Query("SELECT * FROM tracks WHERE missing = 0 AND replayGainTrack IS NULL AND replayGainAlbum IS NULL")
    suspend fun tracksMissingReplayGain(): List<TrackEntity>

    @Query("UPDATE playlists SET name = :name, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renamePlaylist(id: String, name: String, updatedAt: Long)

    @Query("UPDATE tracks SET title = :title, artist = :artist, album = :album, albumArtist = :albumArtist, trackNumber = :trackNumber, discNumber = :discNumber, year = :year, genre = :genre, composer = :composer WHERE id = :id")
    suspend fun updateTags(
        id: String,
        title: String,
        artist: String,
        album: String,
        albumArtist: String,
        trackNumber: Int,
        discNumber: Int,
        year: Int,
        genre: String,
        composer: String,
    )

    @Query(
        """
        SELECT tracks.* FROM tracks
        JOIN tracks_fts ON tracks.rowid = tracks_fts.rowid
        WHERE tracks.missing = 0 AND tracks_fts MATCH :query
        ORDER BY tracks.title COLLATE NOCASE ASC
        """,
    )
    suspend fun searchFts(query: String): List<TrackEntity>

    @Query(
        """
        SELECT * FROM tracks WHERE missing = 0 AND (
            title LIKE :like OR artist LIKE :like OR album LIKE :like OR
            albumArtist LIKE :like OR folder LIKE :like OR genre LIKE :like OR lyrics LIKE :like OR
            path LIKE :like OR composer LIKE :like
        ) ORDER BY title COLLATE NOCASE ASC
        """,
    )
    suspend fun searchLike(like: String): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE missing = 0 AND favorite = 1 ORDER BY title COLLATE NOCASE ASC")
    suspend fun favorites(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE missing = 1")
    suspend fun missingTracks(): List<TrackEntity>

    @Query("SELECT COUNT(*) FROM tracks WHERE missing = 0")
    suspend fun trackCount(): Int

    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    suspend fun playlists(): List<PlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(items: List<PlaylistTrackEntity>)

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun playlistTracks(playlistId: String): List<PlaylistTrackEntity>

    @Query("SELECT * FROM queue_items ORDER BY position ASC")
    suspend fun queueItems(): List<QueueItemEntity>

    @Query("SELECT * FROM queue_meta WHERE id = 1 LIMIT 1")
    suspend fun queueMeta(): QueueMetaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQueueMeta(meta: QueueMetaEntity)

    @Query("DELETE FROM queue_items")
    suspend fun clearQueue()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueue(items: List<QueueItemEntity>)

    @Transaction
    suspend fun replaceQueue(trackIds: List<String>) {
        replaceQueueEntries(trackIds.mapIndexed { index, id -> QueueItemEntity(index, id, "legacy-$index-$id") })
    }

    @Transaction
    suspend fun replaceQueueEntries(items: List<QueueItemEntity>, meta: QueueMetaEntity? = null) {
        clearQueue()
        insertQueue(items)
        if (meta != null) upsertQueueMeta(meta)
    }

    @Query("UPDATE tracks SET missing = 1 WHERE id = :id")
    suspend fun hideTrack(id: String)

    @Query("UPDATE bookmarks SET label = :label WHERE id = :id")
    suspend fun renameBookmark(id: Long, label: String)

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    suspend fun allBookmarks(): List<BookmarkEntity>

    @Insert
    suspend fun insertBookmark(bookmark: BookmarkEntity)

    @Query("SELECT * FROM bookmarks WHERE trackId = :trackId ORDER BY positionMs ASC")
    suspend fun bookmarks(trackId: String): List<BookmarkEntity>

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    @Insert
    suspend fun insertHistory(item: PlayHistoryEntity)

    @Query("SELECT * FROM play_history ORDER BY playedAt DESC LIMIT :limit")
    suspend fun recentHistory(limit: Int = 200): List<PlayHistoryEntity>

    @Query("SELECT * FROM play_history")
    suspend fun allHistory(): List<PlayHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLibrary(library: LibraryEntity)

    @Query("SELECT * FROM libraries")
    suspend fun libraries(): List<LibraryEntity>

    @Query("DELETE FROM libraries WHERE id = :id")
    suspend fun deleteLibrary(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScanState(state: ScanStateEntity)

    @Query("SELECT * FROM scan_state WHERE libraryId = :libraryId LIMIT 1")
    suspend fun scanState(libraryId: String): ScanStateEntity?

    @Query("DELETE FROM tracks")
    suspend fun clearTracks()

    @Query("SELECT title, artist, durationMs, sizeBytes, COUNT(*) AS cnt FROM tracks WHERE missing = 0 GROUP BY lower(title), lower(artist), durationMs, sizeBytes HAVING cnt > 1")
    suspend fun duplicateGroups(): List<DuplicateGroup>
}

data class DuplicateGroup(
    val title: String,
    val artist: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val cnt: Int,
)
