package com.example.music.library

import android.content.Context
import android.net.Uri
import com.example.music.Song
import com.example.music.data.BookmarkEntity
import com.example.music.data.LibraryEntity
import com.example.music.data.MusicDatabase
import com.example.music.data.PlayHistoryEntity
import com.example.music.data.PlaylistEntity
import com.example.music.data.PlaylistTrackEntity
import com.example.music.data.ScanStateEntity
import com.example.music.data.TrackEntity
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class LibraryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val db = MusicDatabase.get(appContext)
    private val dao = db.dao()

    val tracks: Flow<List<Song>> = dao.observeTracks().map { list -> list.map { it.toSong() } }

    suspend fun allSongs(): List<Song> = dao.allTracks().map { it.toSong() }

    suspend fun song(id: String): Song? = dao.track(id)?.toSong()

    suspend fun songsByIds(ids: List<String>): List<Song> {
        val map = dao.tracksByIds(ids).associateBy { it.id }
        return ids.mapNotNull { map[it]?.toSong() }
    }

    suspend fun scanLocal(
        incremental: Boolean,
        enrichTags: Boolean,
        onProgress: (ScanProgress) -> Unit,
    ): Int {
        val watermark = if (incremental) dao.scanState("local")?.lastModifiedWatermark ?: 0L else 0L
        val scanned = LibraryScanner.scanMediaStore(appContext, watermark, enrichTags, onProgress)
        dao.upsertTracks(scanned)
        if (!incremental) {
            val keep = scanned.map { it.id }
            if (keep.isEmpty()) dao.markLibraryMissing("local") else dao.markMissingExcept("local", keep)
        }
        val maxModified = scanned.maxOfOrNull { it.dateModified } ?: System.currentTimeMillis()
        dao.upsertScanState(ScanStateEntity("local", System.currentTimeMillis(), maxModified))
        dao.upsertLibrary(LibraryEntity("local", "本机曲库", "mediastore", "mediastore"))
        return dao.trackCount()
    }

    suspend fun addRemoteLibrary(id: String, name: String, kind: String, uri: String, tracks: List<TrackEntity>): Int {
        dao.upsertLibrary(LibraryEntity(id, name, kind, uri))
        dao.upsertTracks(tracks)
        return tracks.size
    }

    suspend fun addDocumentLibrary(treeUri: Uri, name: String): Int {
        val id = "saf-${treeUri.hashCode().toUInt()}"
        persistTreePermission(treeUri)
        dao.upsertLibrary(LibraryEntity(id, name, "saf", treeUri.toString()))
        val scanned = LibraryScanner.scanDocumentTree(appContext, treeUri, id)
        dao.upsertTracks(scanned)
        return scanned.size
    }

    suspend fun search(query: String): List<Song> {
        val q = query.trim()
        if (q.isEmpty()) return allSongs()
        val fts = runCatching {
            val token = q.split(Regex("\\s+")).joinToString(" ") { "$it*" }
            dao.searchFts(token)
        }.getOrDefault(emptyList())
        val like = dao.searchLike("%$q%")
        return (fts + like).distinctBy { it.id }.map { it.toSong() }
    }

    suspend fun setFavorite(id: String, favorite: Boolean) = dao.setFavorite(id, favorite)

    suspend fun setRating(id: String, rating: Int) = dao.setRating(id, rating.coerceIn(0, 5))

    suspend fun recordPlay(id: String, durationMs: Long) {
        dao.bumpPlayCount(id, System.currentTimeMillis())
        dao.insertHistory(PlayHistoryEntity(trackId = id, durationMs = durationMs))
    }

    suspend fun setLyrics(id: String, lyrics: String) = dao.setLyrics(id, lyrics)

    suspend fun updateTags(song: Song) {
        dao.updateTags(
            id = song.id,
            title = song.title,
            artist = song.artist,
            album = song.album,
            albumArtist = song.albumArtist,
            trackNumber = song.trackNumber,
            discNumber = song.discNumber,
            year = song.year.toIntOrNull() ?: 0,
            genre = song.genre,
            composer = song.composer,
        )
        if (song.path.isNotBlank()) {
            TagReader.write(
                song.path,
                AudioTags(
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    albumArtist = song.albumArtist,
                    trackNumber = song.trackNumber,
                    discNumber = song.discNumber,
                    year = song.year.toIntOrNull() ?: 0,
                    genre = song.genre,
                    composer = song.composer,
                    lyrics = song.lyricsText,
                ),
            )
        }
    }

    suspend fun saveQueue(ids: List<String>) = dao.replaceQueue(ids)

    suspend fun loadQueue(): List<String> = dao.queueItems().map { it.trackId }

    suspend fun playlists() = dao.playlists()

    fun observePlaylists() = dao.observePlaylists()

    suspend fun savePlaylist(id: String, name: String, trackIds: List<String>, smartRule: String? = null) {
        dao.upsertPlaylist(PlaylistEntity(id, name, smartRule, updatedAt = System.currentTimeMillis()))
        dao.clearPlaylistTracks(id)
        dao.insertPlaylistTracks(trackIds.mapIndexed { index, trackId -> PlaylistTrackEntity(id, trackId, index) })
    }

    suspend fun playlistSongs(id: String): List<Song> {
        val ids = dao.playlistTracks(id).map { it.trackId }
        return songsByIds(ids)
    }

    suspend fun deletePlaylist(id: String) {
        dao.clearPlaylistTracks(id)
        dao.deletePlaylist(id)
    }

    suspend fun addBookmark(trackId: String, positionMs: Long, label: String) {
        dao.insertBookmark(BookmarkEntity(trackId = trackId, positionMs = positionMs, label = label))
    }

    suspend fun bookmarks(trackId: String) = dao.bookmarks(trackId)

    suspend fun deleteBookmark(id: Long) = dao.deleteBookmark(id)

    suspend fun missing(): List<Song> = dao.missingTracks().map { it.toSong() }

    suspend fun libraries() = dao.libraries()

    suspend fun history(limit: Int = 200) = dao.recentHistory(limit)

    suspend fun backupTo(file: File) {
        db.close()
        appContext.getDatabasePath("kinako-library.db").copyTo(file, overwrite = true)
    }

    suspend fun restoreFrom(file: File) {
        db.close()
        file.copyTo(appContext.getDatabasePath("kinako-library.db"), overwrite = true)
    }

    suspend fun rebuild() {
        dao.clearTracks()
        scanLocal(incremental = false, enrichTags = false) {}
    }

    fun findSidecarLyrics(song: Song): String? {
        if (song.path.isBlank()) return null
        val base = song.path.substringBeforeLast('.')
        val candidates = listOf("$base.lrc", "$base.LRC", File(song.folder, "lyrics.lrc").absolutePath)
        return candidates.map { File(it) }.firstOrNull { it.exists() }?.readText()
    }

    fun findFolderCover(song: Song): File? {
        if (song.folder.isBlank()) return null
        val dir = File(song.folder)
        return listOf("cover.jpg", "cover.png", "folder.jpg", "folder.png", "AlbumArt.jpg")
            .map { File(dir, it) }
            .firstOrNull { it.exists() }
    }

    private fun persistTreePermission(treeUri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                treeUri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
    }
}
