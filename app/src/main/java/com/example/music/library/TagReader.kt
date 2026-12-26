package com.example.music.library

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import java.io.File
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.Tag

data class AudioTags(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val albumArtist: String? = null,
    val trackNumber: Int = 0,
    val discNumber: Int = 0,
    val year: Int = 0,
    val genre: String? = null,
    val composer: String? = null,
    val lyrics: String? = null,
    val durationMs: Long? = null,
    val sampleRate: Int = 0,
    val bitDepth: Int = 0,
    val bitrate: Int = 0,
    val channels: Int = 0,
    val replayGainTrack: Float? = null,
    val replayGainAlbum: Float? = null,
    val artwork: ByteArray? = null,
)

object TagReader {
    fun read(context: Context, uri: Uri, pathHint: String = ""): AudioTags {
        val fromFile = pathHint.takeIf { it.isNotBlank() }?.let { readWithJaudiotagger(File(it)) }
        if (fromFile != null) return fromFile
        return readWithRetriever(context, uri)
    }

    fun write(path: String, tags: AudioTags): Boolean = runCatching {
        val file = File(path)
        if (!file.exists() || !file.canWrite()) return false
        val audio = AudioFileIO.read(file)
        val tag = audio.tagOrCreateAndSetDefault
        tags.title?.let { tag.setField(FieldKey.TITLE, it) }
        tags.artist?.let { tag.setField(FieldKey.ARTIST, it) }
        tags.album?.let { tag.setField(FieldKey.ALBUM, it) }
        tags.albumArtist?.let { tag.setField(FieldKey.ALBUM_ARTIST, it) }
        if (tags.trackNumber > 0) tag.setField(FieldKey.TRACK, tags.trackNumber.toString())
        if (tags.discNumber > 0) tag.setField(FieldKey.DISC_NO, tags.discNumber.toString())
        if (tags.year > 0) tag.setField(FieldKey.YEAR, tags.year.toString())
        tags.genre?.let { tag.setField(FieldKey.GENRE, it) }
        tags.composer?.let { tag.setField(FieldKey.COMPOSER, it) }
        tags.lyrics?.let { tag.setField(FieldKey.LYRICS, it) }
        AudioFileIO.write(audio)
        true
    }.getOrDefault(false)

    fun writeArtwork(path: String, bytes: ByteArray): Boolean = runCatching {
        val file = File(path)
        if (!file.exists() || !file.canWrite() || bytes.isEmpty()) return false
        val audio = AudioFileIO.read(file)
        val tag = audio.tagOrCreateAndSetDefault
        val artwork = org.jaudiotagger.tag.images.ArtworkFactory.getNew()
        artwork.binaryData = bytes
        artwork.mimeType = "image/jpeg"
        tag.deleteArtworkField()
        tag.setField(artwork)
        AudioFileIO.write(audio)
        true
    }.getOrDefault(false)

    private fun readWithJaudiotagger(file: File): AudioTags? = runCatching {
        if (!file.exists() || !file.canRead()) return null
        val audio = AudioFileIO.read(file)
        val header = audio.audioHeader
        val tag = audio.tag
        AudioTags(
            title = tag.field(FieldKey.TITLE)?.let(TextEncoding::repairLatin1),
            artist = tag.multi(FieldKey.ARTIST)?.let(TextEncoding::repairLatin1),
            album = tag.field(FieldKey.ALBUM)?.let(TextEncoding::repairLatin1),
            albumArtist = tag.field(FieldKey.ALBUM_ARTIST)?.let(TextEncoding::repairLatin1),
            trackNumber = tag.field(FieldKey.TRACK)?.substringBefore('/')?.toIntOrNull() ?: 0,
            discNumber = tag.field(FieldKey.DISC_NO)?.substringBefore('/')?.toIntOrNull() ?: 0,
            year = tag.field(FieldKey.YEAR)?.take(4)?.toIntOrNull() ?: 0,
            genre = tag.field(FieldKey.GENRE)?.let(TextEncoding::repairLatin1),
            composer = tag.field(FieldKey.COMPOSER)?.let(TextEncoding::repairLatin1),
            lyrics = tag.field(FieldKey.LYRICS)?.let(TextEncoding::repairLatin1),
            durationMs = header?.trackLength?.toLong()?.times(1000L),
            sampleRate = header?.sampleRateAsNumber ?: 0,
            bitDepth = header?.bitsPerSample ?: 0,
            bitrate = header?.bitRateAsNumber?.toInt() ?: 0,
            channels = header?.channels?.filter { it.isDigit() }?.toIntOrNull() ?: 0,
            replayGainTrack = parseGain(tag, "REPLAYGAIN_TRACK_GAIN"),
            replayGainAlbum = parseGain(tag, "REPLAYGAIN_ALBUM_GAIN"),
            artwork = tag?.firstArtwork?.binaryData,
        )
    }.getOrNull()

    private fun readWithRetriever(context: Context, uri: Uri): AudioTags = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            AudioTags(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE),
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM),
                albumArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST),
                trackNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                    ?.substringBefore('/')?.toIntOrNull() ?: 0,
                discNumber = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)
                    ?.substringBefore('/')?.toIntOrNull() ?: 0,
                year = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR)?.take(4)?.toIntOrNull() ?: 0,
                genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE),
                composer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COMPOSER),
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull(),
                sampleRate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0,
                bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0,
                channels = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_NUM_TRACKS)?.toIntOrNull() ?: 0,
                artwork = retriever.embeddedPicture,
            )
        } finally {
            retriever.release()
        }
    }.getOrDefault(AudioTags())

    private fun Tag?.field(key: FieldKey): String? =
        this?.getFirst(key)?.takeIf { it.isNotBlank() }

    private fun Tag?.multi(key: FieldKey): String? {
        if (this == null) return null
        val values = getAll(key).map { it.trim() }.filter { it.isNotEmpty() }
        return values.takeIf { it.isNotEmpty() }?.joinToString(" / ")
    }

    private fun parseGain(tag: Tag?, key: String): Float? {
        val raw = tag?.getFirst(key)?.replace(" dB", "", ignoreCase = true)?.trim() ?: return null
        return raw.toFloatOrNull()
    }
}
