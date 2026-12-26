package com.example.music.library

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.music.data.TrackEntity
import com.example.music.looksLossless
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ScanProgress(
    val scanned: Int,
    val total: Int,
    val currentName: String = "",
)

object LibraryScanner {
    suspend fun scanMediaStore(
        context: Context,
        incrementalSince: Long = 0L,
        enrichTags: Boolean = false,
        onProgress: (ScanProgress) -> Unit = {},
        options: ScanOptions = ScanOptions(),
    ): List<TrackEntity> = withContext(Dispatchers.IO) {
        val resolver = context.applicationContext.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.IS_MUSIC,
            MediaStore.Audio.Media.IS_RINGTONE,
            MediaStore.Audio.Media.IS_ALARM,
            MediaStore.Audio.Media.IS_NOTIFICATION,
        )
        if (Build.VERSION.SDK_INT >= 29) {
            projection += MediaStore.Audio.Media.RELATIVE_PATH
        }
        @Suppress("DEPRECATION")
        projection += MediaStore.Audio.Media.DATA
        if (Build.VERSION.SDK_INT >= 30) {
            projection += MediaStore.Audio.Media.ALBUM_ARTIST
            projection += MediaStore.Audio.Media.GENRE
        }
        val selection = if (incrementalSince > 0L) "${MediaStore.Audio.Media.DATE_MODIFIED} >= ?" else null
        val args = if (incrementalSince > 0L) arrayOf((incrementalSince / 1000L).toString()) else null
        val tracks = mutableListOf<TrackEntity>()
        resolver.query(collection, projection.toTypedArray(), selection, args, null)?.use { cursor ->
            val total = cursor.count
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val modifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val musicCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC)
            val ringtoneCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_RINGTONE)
            val alarmCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_ALARM)
            val notificationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_NOTIFICATION)
            val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val relativeCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            val albumArtistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
            val genreCol = cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            var scanned = 0
            while (cursor.moveToNext()) {
                scanned += 1
                if (cursor.getInt(ringtoneCol) == 1 || cursor.getInt(alarmCol) == 1 || cursor.getInt(notificationCol) == 1) {
                    continue
                }
                if (!cursor.isNull(musicCol) && cursor.getInt(musicCol) == 0) continue
                val durationMs = cursor.getLong(durationCol)
                if (durationMs in 1L until options.minDurationMs) continue
                val id = cursor.getLong(idCol)
                val displayName = cursor.getString(nameCol).orEmpty()
                val uri = ContentUris.withAppendedId(collection, id)
                val relative = if (relativeCol >= 0) cursor.getString(relativeCol) else null
                val path = MediaPath.resolve(
                    data = if (dataCol >= 0) cursor.getString(dataCol) else null,
                    relativePath = relative,
                    displayName = displayName,
                    storageRoot = Environment.getExternalStorageDirectory()?.absolutePath.orEmpty(),
                )
                val folder = MediaPath.folderOf(path, relative)
                if (options.hides(folder, path)) continue
                val mime = cursor.getString(mimeCol).orEmpty()
                val title = cursor.getString(titleCol)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: displayName.substringBeforeLast('.').ifBlank { "未知曲目" }
                val artist = cursor.getString(artistCol)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: "未知艺人"
                val album = cursor.getString(albumCol)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: "未知专辑"
                val tags = if (enrichTags) TagReader.read(context, uri, path) else AudioTags()
                val trackNumberRaw = cursor.getInt(trackCol)
                val trackNumber = if (trackNumberRaw >= 1000) trackNumberRaw % 1000 else trackNumberRaw
                val discNumber = if (trackNumberRaw >= 1000) trackNumberRaw / 1000 else 0
                val yearValue = cursor.getInt(yearCol).takeIf { it > 0 } ?: tags.year
                val entity = TrackEntity(
                    id = "local-$id",
                    mediaStoreId = id,
                    uri = uri.toString(),
                    path = path,
                    folder = folder,
                    title = tags.title ?: title,
                    artist = tags.artist ?: artist,
                    album = tags.album ?: album,
                    albumArtist = tags.albumArtist
                        ?: albumArtistCol.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty(),
                    trackNumber = tags.trackNumber.takeIf { it > 0 } ?: trackNumber,
                    discNumber = tags.discNumber.takeIf { it > 0 } ?: discNumber,
                    year = yearValue,
                    genre = tags.genre
                        ?: genreCol.takeIf { it >= 0 }?.let { cursor.getString(it) }.orEmpty(),
                    composer = tags.composer.orEmpty(),
                    durationMs = tags.durationMs ?: durationMs,
                    mimeType = mime,
                    sampleRate = tags.sampleRate,
                    bitDepth = tags.bitDepth,
                    bitrate = tags.bitrate,
                    channels = tags.channels,
                    sizeBytes = cursor.getLong(sizeCol),
                    dateAdded = cursor.getLong(addedCol) * 1000L,
                    dateModified = cursor.getLong(modifiedCol) * 1000L,
                    lyrics = tags.lyrics.orEmpty(),
                    replayGainTrack = tags.replayGainTrack,
                    replayGainAlbum = tags.replayGainAlbum,
                    libraryId = "local",
                    lossless = looksLossless(mime, path.ifBlank { displayName }),
                )
                tracks += expandCueIfPresent(entity)
                if (scanned % 25 == 0 || scanned == total) {
                    onProgress(ScanProgress(scanned, total, displayName))
                }
            }
        }
        tracks
    }

    suspend fun listLocalIds(context: Context, options: ScanOptions = ScanOptions()): List<String> = withContext(Dispatchers.IO) {
        val resolver = context.applicationContext.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val ids = mutableListOf<String>()
        resolver.query(
            collection,
            buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.IS_MUSIC)
                add(MediaStore.Audio.Media.IS_RINGTONE)
                add(MediaStore.Audio.Media.IS_ALARM)
                add(MediaStore.Audio.Media.IS_NOTIFICATION)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                if (Build.VERSION.SDK_INT >= 29) add(MediaStore.Audio.Media.RELATIVE_PATH)
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }.toTypedArray(),
            null,
            null,
            null,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val musicCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC)
            val ringtoneCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_RINGTONE)
            val alarmCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_ALARM)
            val notificationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_NOTIFICATION)
            val nameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val relativeCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            while (cursor.moveToNext()) {
                if (cursor.getInt(ringtoneCol) == 1 || cursor.getInt(alarmCol) == 1 || cursor.getInt(notificationCol) == 1) {
                    continue
                }
                if (!cursor.isNull(musicCol) && cursor.getInt(musicCol) == 0) continue
                val durationMs = cursor.getLong(durationCol)
                if (durationMs in 1L until options.minDurationMs) continue
                val displayName = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                val relative = if (relativeCol >= 0) cursor.getString(relativeCol) else null
                val path = MediaPath.resolve(
                    data = if (dataCol >= 0) cursor.getString(dataCol) else null,
                    relativePath = relative,
                    displayName = displayName,
                    storageRoot = Environment.getExternalStorageDirectory()?.absolutePath.orEmpty(),
                )
                if (options.hides(MediaPath.folderOf(path, relative), path)) continue
                ids += "local-${cursor.getLong(idCol)}"
            }
        }
        ids
    }

    suspend fun scanDocumentTree(
        context: Context,
        treeUri: Uri,
        libraryId: String,
        onProgress: (ScanProgress) -> Unit = {},
    ): List<TrackEntity> = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext emptyList()
        val files = mutableListOf<DocumentFile>()
        collectAudio(root, files)
        files.mapIndexed { index, file ->
            onProgress(ScanProgress(index + 1, files.size, file.name.orEmpty()))
            val name = file.name.orEmpty()
            val tags = TagReader.read(context, file.uri)
            TrackEntity(
                id = "$libraryId-${file.uri}",
                uri = file.uri.toString(),
                path = name,
                folder = root.name.orEmpty(),
                title = tags.title ?: name.substringBeforeLast('.'),
                artist = tags.artist ?: "未知艺人",
                album = tags.album ?: "未知专辑",
                albumArtist = tags.albumArtist.orEmpty(),
                trackNumber = tags.trackNumber,
                discNumber = tags.discNumber,
                year = tags.year,
                genre = tags.genre.orEmpty(),
                composer = tags.composer.orEmpty(),
                durationMs = tags.durationMs ?: 0L,
                mimeType = file.type.orEmpty(),
                sampleRate = tags.sampleRate,
                bitDepth = tags.bitDepth,
                bitrate = tags.bitrate,
                channels = tags.channels,
                sizeBytes = file.length(),
                dateAdded = file.lastModified(),
                dateModified = file.lastModified(),
                lyrics = tags.lyrics.orEmpty(),
                libraryId = libraryId,
                lossless = looksLossless(file.type.orEmpty(), name),
            )
        }
    }

    private fun expandCueIfPresent(entity: TrackEntity): List<TrackEntity> {
        val audioPath = entity.path
        if (audioPath.isBlank()) return listOf(entity)
        val cueFile = File(audioPath.substringBeforeLast('.') + ".cue")
        if (!cueFile.exists()) return listOf(entity)
        val sheet = CueParser.parse(cueFile.readText(), entity.durationMs) ?: return listOf(entity)
        return sheet.tracks.map { cue ->
            entity.copy(
                id = "${entity.id}-cue-${cue.number}",
                title = cue.title,
                artist = cue.performer.ifBlank { entity.artist },
                album = sheet.albumTitle.ifBlank { entity.album },
                albumArtist = sheet.albumPerformer.ifBlank { entity.albumArtist },
                trackNumber = cue.number,
                durationMs = (cue.endMs - cue.startMs).coerceAtLeast(1L),
                cuePath = cueFile.absolutePath,
                cueStartMs = cue.startMs,
                cueEndMs = cue.endMs,
            )
        }
    }

    private fun collectAudio(dir: DocumentFile, out: MutableList<DocumentFile>) {
        dir.listFiles().forEach { file ->
            if (file.isDirectory) {
                collectAudio(file, out)
            } else if (isAudioName(file.name.orEmpty()) || file.type?.startsWith("audio/") == true) {
                out += file
            }
        }
    }

    fun isAudioName(name: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf(
            "mp3", "aac", "m4a", "ogg", "oga", "opus", "flac", "wav", "aiff", "aif",
            "ape", "wv", "tak", "dsf", "dff", "alac", "wma",
        )
    }
}
