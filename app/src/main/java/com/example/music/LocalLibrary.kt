package com.example.music

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object LocalLibrary {
    fun audioPermission(): String =
        if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasAudioPermission(context: Context): Boolean =
        context.checkSelfPermission(audioPermission()) == PackageManager.PERMISSION_GRANTED

    suspend fun scan(context: Context): List<Song> = withContext(Dispatchers.IO) {
        if (!hasAudioPermission(context)) return@withContext emptyList()
        val resolver = context.applicationContext.contentResolver
        val collection = if (Build.VERSION.SDK_INT >= 29) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.IS_MUSIC,
            MediaStore.Audio.Media.IS_RINGTONE,
            MediaStore.Audio.Media.IS_ALARM,
            MediaStore.Audio.Media.IS_NOTIFICATION,
        )
        val songs = mutableListOf<Song>()
        resolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val musicCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC)
            val ringtoneCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_RINGTONE)
            val alarmCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_ALARM)
            val notificationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_NOTIFICATION)
            while (cursor.moveToNext()) {
                if (cursor.getInt(ringtoneCol) == 1 || cursor.getInt(alarmCol) == 1 || cursor.getInt(notificationCol) == 1) {
                    continue
                }
                if (!cursor.isNull(musicCol) && cursor.getInt(musicCol) == 0) continue
                val id = cursor.getLong(idCol)
                val displayName = cursor.getString(nameCol).orEmpty()
                val uri = ContentUris.withAppendedId(collection, id)
                val tags = readTags(context, uri)
                val title = cursor.getString(titleCol)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: tags?.title
                    ?: displayName.substringBeforeLast('.').ifBlank { "未知曲目" }
                val artist = cursor.getString(artistCol)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: tags?.artist
                    ?: "未知艺人"
                val album = cursor.getString(albumCol)
                    ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                    ?: tags?.album
                    ?: "未知专辑"
                val durationMs = cursor.getLong(durationCol).takeIf { it > 0L }
                    ?: tags?.durationMs
                    ?: 0L
                if (durationMs in 1L until 1_000L) continue
                val yearValue = cursor.getInt(yearCol)
                songs += Song(
                    id = "local-$id",
                    title = title,
                    artist = artist,
                    album = album,
                    durationSeconds = (durationMs / 1000L).toInt().coerceAtLeast(1),
                    seedColorArgb = seedColorArgb(title + artist),
                    year = if (yearValue > 0) yearValue.toString() else tags?.year.orEmpty(),
                    genre = tags?.genre.orEmpty(),
                    hasVocals = !looksInstrumental(title, album),
                    sourceTag = "本地文件",
                    mediaUri = uri.toString(),
                    albumId = cursor.getLong(albumIdCol),
                )
            }
        }
        songs
    }

    suspend fun loadArtwork(context: Context, song: Song): Bitmap? = withContext(Dispatchers.IO) {
        if (song.mediaUri.isBlank()) return@withContext null
        val resolver = context.applicationContext.contentResolver
        val uri = Uri.parse(song.mediaUri)
        if (Build.VERSION.SDK_INT >= 29) {
            runCatching {
                resolver.loadThumbnail(uri, Size(512, 512), null)
            }.getOrNull()?.let { return@withContext it }
        }
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val bytes = retriever.embeddedPicture ?: return@runCatching null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            } finally {
                retriever.release()
            }
        }.getOrNull()
    }

    private fun looksInstrumental(title: String, album: String): Boolean {
        val text = "$title $album".lowercase()
        return "instrumental" in text || "纯音乐" in text
    }

    private data class AudioTags(
        val title: String?,
        val artist: String?,
        val album: String?,
        val genre: String?,
        val year: String?,
        val durationMs: Long?,
    )

    private fun readTags(context: Context, uri: Uri): AudioTags? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            AudioTags(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.takeIf { it.isNotBlank() },
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.takeIf { it.isNotBlank() },
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.takeIf { it.isNotBlank() },
                genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                    ?.takeIf { it.isNotBlank() },
                year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)
                    ?.takeIf { it.isNotBlank() },
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull(),
            )
        } finally {
            retriever.release()
        }
    }.getOrNull()
}
