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
    private val db get() = MusicDatabase.get(appContext)
    private val dao get() = db.dao()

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
        val settings = com.example.music.data.SettingsStore(appContext).current()
        val options = ScanOptions.from(settings.scanMinDurationSec, settings.hiddenFolders)
        val scanned = LibraryScanner.scanMediaStore(appContext, watermark, enrichTags, onProgress, options)
        val existing = dao.tracksForLibrary("local").associateBy { it.id }
        dao.upsertTracks(scanned.map { ScanMerge.merge(existing[it.id], it) })
        val mediaIds = LibraryScanner.listLocalIds(appContext, options).toSet()
        val present = (mediaIds + scanned.map { it.id } + existing.keys.filter { id ->
            mediaIds.any { mediaId -> id == mediaId || id.startsWith("$mediaId-cue-") }
        }).distinct()
        if (present.isEmpty()) dao.markLibraryMissing("local") else dao.markMissingExcept("local", present)
        if (!enrichTags) enrichMissingTags()
        val maxModified = scanned.maxOfOrNull { it.dateModified } ?: System.currentTimeMillis()
        dao.upsertScanState(ScanStateEntity("local", System.currentTimeMillis(), maxModified))
        dao.upsertLibrary(LibraryEntity("local", "本机曲库", "mediastore", "mediastore"))
        return dao.trackCount()
    }

    suspend fun enrichMissingTags(limit: Int = 400) {
        dao.tracksNeedingTags().take(limit).forEach { track ->
            val tags = TagReader.read(appContext, android.net.Uri.parse(track.uri), track.path)
            dao.updateScannedTags(
                id = track.id,
                title = tags.title ?: track.title,
                artist = tags.artist ?: track.artist,
                album = tags.album ?: track.album,
                albumArtist = tags.albumArtist ?: track.albumArtist,
                trackNumber = tags.trackNumber.takeIf { it > 0 } ?: track.trackNumber,
                discNumber = tags.discNumber.takeIf { it > 0 } ?: track.discNumber,
                year = tags.year.takeIf { it > 0 } ?: track.year,
                genre = tags.genre ?: track.genre,
                composer = tags.composer ?: track.composer,
                durationMs = tags.durationMs ?: track.durationMs,
                sampleRate = tags.sampleRate.takeIf { it > 0 } ?: track.sampleRate,
                bitDepth = tags.bitDepth.takeIf { it > 0 } ?: track.bitDepth,
                bitrate = tags.bitrate.takeIf { it > 0 } ?: track.bitrate,
                channels = tags.channels.takeIf { it > 0 } ?: track.channels,
                lyrics = tags.lyrics?.ifBlank { track.lyrics } ?: track.lyrics,
                replayGainTrack = tags.replayGainTrack ?: track.replayGainTrack,
                replayGainAlbum = tags.replayGainAlbum ?: track.replayGainAlbum,
            )
        }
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

    suspend fun setLyricsOffset(id: String, offsetMs: Long) = dao.setLyricsOffset(id, offsetMs)

    suspend fun setArtworkUri(id: String, artworkUri: String?) = dao.setArtworkUri(id, artworkUri)

    suspend fun setReplayGainTrack(id: String, gain: Float) = dao.setReplayGainTrack(id, gain)

    suspend fun relocate(id: String, uri: String, path: String, folder: String) = dao.relocate(id, uri, path, folder)

    suspend fun tracksMissingReplayGain() = dao.tracksMissingReplayGain().map { it.toSong() }

    suspend fun renamePlaylist(id: String, name: String) =
        dao.renamePlaylist(id, name, System.currentTimeMillis())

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

    suspend fun writeCover(song: Song, bytes: ByteArray): Boolean {
        val dir = File(appContext.filesDir, "covers").apply { mkdirs() }
        val file = File(dir, "${song.id.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.jpg")
        file.writeBytes(bytes)
        dao.setArtworkUri(song.id, file.absolutePath)
        if (song.path.isNotBlank()) {
            TagReader.writeArtwork(song.path, bytes)
        }
        return true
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

    suspend fun backupTo(file: File, password: String? = null) {
        MusicDatabase.checkpoint(appContext)
        val source = appContext.getDatabasePath(MusicDatabase.NAME)
        if (password.isNullOrBlank()) {
            source.copyTo(file, overwrite = true)
        } else {
            file.writeBytes(BackupCrypto.encrypt(source.readBytes(), password))
        }
    }

    suspend fun restoreFrom(file: File, password: String? = null) {
        val raw = file.readBytes()
        val bytes = if (BackupCrypto.looksEncrypted(raw)) {
            BackupCrypto.decrypt(raw, password ?: error("备份已加密，需要密码"))
        } else {
            raw
        }
        MusicDatabase.closeAndReset()
        val dest = appContext.getDatabasePath(MusicDatabase.NAME)
        dest.parentFile?.mkdirs()
        dest.writeBytes(bytes)
        File(dest.path + "-wal").delete()
        File(dest.path + "-shm").delete()
        MusicDatabase.get(appContext)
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
