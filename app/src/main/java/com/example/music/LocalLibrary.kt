package com.example.music

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import com.example.music.library.LibraryRepository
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

    fun notificationPermission(): String? =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null

    fun hasAudioPermission(context: Context): Boolean =
        context.checkSelfPermission(audioPermission()) == PackageManager.PERMISSION_GRANTED

    suspend fun scan(context: Context): List<Song> = withContext(Dispatchers.IO) {
        if (!hasAudioPermission(context)) return@withContext emptyList()
        val repo = LibraryRepository(context)
        repo.scanLocal(incremental = false, enrichTags = false) {}
        repo.allSongs()
    }

    suspend fun loadArtwork(context: Context, song: Song): Bitmap? = withContext(Dispatchers.IO) {
        song.artworkUrl?.takeIf { it.startsWith("/") }?.let { path ->
            BitmapFactory.decodeFile(path)?.let { return@withContext it }
        }
        LibraryRepository(context).findFolderCover(song)?.let { file ->
            BitmapFactory.decodeFile(file.absolutePath)?.let { return@withContext it }
        }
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
        val path = song.filePath.ifBlank { song.path }
        val audio = path.takeIf { it.isNotBlank() }?.let { File(it) }
        if (audio != null) {
            val sibling = listOf(
                File(audio.parentFile, audio.nameWithoutExtension + ".lrc"),
                File(audio.parentFile, audio.nameWithoutExtension + ".LRC"),
            ).firstOrNull { it.isFile }
            if (sibling != null) {
                val parsed = parseLrc(readLyricText(sibling))
                if (parsed.isNotEmpty()) return@withContext parsed
            }
        }
        if (song.lyricsText.isNotBlank()) {
            val parsed = parseLrc(song.lyricsText).ifEmpty { parsePlainLyrics(song.lyricsText, song.durationSeconds) }
            if (parsed.isNotEmpty()) return@withContext parsed
        }
        val embedded = audio?.let { readEmbeddedLyrics(it) } ?: return@withContext emptyList()
        parseLrc(embedded).ifEmpty { parsePlainLyrics(embedded, song.durationSeconds) }
    }

    private fun readLyricText(file: File): String =
        com.example.music.library.TextEncoding.decode(file.readBytes())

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
}
