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
import java.io.File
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
            MediaStore.Audio.Media.DATA,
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
            val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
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
                    filePath = if (dataCol >= 0) cursor.getString(dataCol).orEmpty() else "",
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

    suspend fun readLocalLyrics(song: Song): List<LyricLine> = withContext(Dispatchers.IO) {
        val audio = song.filePath.takeIf { it.isNotBlank() }?.let { File(it) } ?: return@withContext emptyList()
        val sibling = listOf(
            File(audio.parentFile, audio.nameWithoutExtension + ".lrc"),
            File(audio.parentFile, audio.nameWithoutExtension + ".LRC"),
        ).firstOrNull { it.isFile }
        if (sibling != null) {
            val parsed = parseLrc(readLyricText(sibling))
            if (parsed.isNotEmpty()) return@withContext parsed
        }
        val embedded = readEmbeddedLyrics(audio) ?: return@withContext emptyList()
        parseLrc(embedded).ifEmpty { parsePlainLyrics(embedded, song.durationSeconds) }
    }

    private fun readLyricText(file: File): String {
        val bytes = file.readBytes()
        val utf8 = bytes.toString(Charsets.UTF_8)
        return if ('\uFFFD' in utf8) bytes.toString(charset("GBK")) else utf8
    }

    private fun readEmbeddedLyrics(file: File): String? {
        if (!file.isFile || file.length() < 10L) return null
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(10)
                if (input.read(header) != 10) return@runCatching null
                if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
                    return@runCatching null
                }
                val size = ((header[6].toInt() and 0x7F) shl 21) or
                    ((header[7].toInt() and 0x7F) shl 14) or
                    ((header[8].toInt() and 0x7F) shl 7) or
                    (header[9].toInt() and 0x7F)
                val body = ByteArray(size.coerceAtMost(1_500_000))
                val read = input.read(body)
                if (read <= 0) return@runCatching null
                parseId3UnsyncedLyrics(body, read, major = header[3].toInt())
            }
        }.getOrNull()
    }

    private fun parseId3UnsyncedLyrics(body: ByteArray, length: Int, major: Int): String? {
        var offset = 0
        while (offset + 10 <= length) {
            val id = String(body, offset, 4, Charsets.ISO_8859_1)
            if (id[0] == '\u0000') break
            val frameSize = if (major >= 4) {
                ((body[offset + 4].toInt() and 0x7F) shl 21) or
                    ((body[offset + 5].toInt() and 0x7F) shl 14) or
                    ((body[offset + 6].toInt() and 0x7F) shl 7) or
                    (body[offset + 7].toInt() and 0x7F)
            } else {
                ((body[offset + 4].toInt() and 0xFF) shl 24) or
                    ((body[offset + 5].toInt() and 0xFF) shl 16) or
                    ((body[offset + 6].toInt() and 0xFF) shl 8) or
                    (body[offset + 7].toInt() and 0xFF)
            }
            if (frameSize <= 0 || offset + 10 + frameSize > length) break
            if (id == "USLT" && frameSize > 5) {
                val encoding = body[offset + 10].toInt() and 0xFF
                var cursor = offset + 14
                val end = offset + 10 + frameSize
                cursor = skipEncodedTerminator(body, cursor, end, encoding)
                if (cursor < end) return decodeId3Text(body, cursor, end, encoding).trim().ifBlank { null }
            }
            offset += 10 + frameSize
        }
        return null
    }

    private fun skipEncodedTerminator(body: ByteArray, start: Int, end: Int, encoding: Int): Int {
        var index = start
        if (encoding == 1 || encoding == 2) {
            while (index + 1 < end) {
                if (body[index] == 0.toByte() && body[index + 1] == 0.toByte()) return index + 2
                index += 2
            }
        } else {
            while (index < end) {
                if (body[index] == 0.toByte()) return index + 1
                index += 1
            }
        }
        return end
    }

    private fun decodeId3Text(body: ByteArray, start: Int, end: Int, encoding: Int): String {
        val slice = body.copyOfRange(start, end)
        return when (encoding) {
            1 -> slice.toString(Charsets.UTF_16)
            2 -> slice.toString(Charsets.UTF_16BE)
            3 -> slice.toString(Charsets.UTF_8)
            else -> slice.toString(Charsets.ISO_8859_1)
        }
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
