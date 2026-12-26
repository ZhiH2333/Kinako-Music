package com.example.music.network

import fi.iki.elonen.NanoHTTPD
import java.io.InputStream
import jcifs.CIFSContext
import jcifs.config.PropertyConfiguration
import jcifs.context.BaseContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbFile
import jcifs.smb.SmbRandomAccessFile

class RemoteStreamProxy : NanoHTTPD("127.0.0.1", 17991) {
    @Volatile
    var user: String = ""
    @Volatile
    var password: String = ""

    override fun serve(session: IHTTPSession): Response {
        val target = session.parameters["url"]?.firstOrNull().orEmpty()
        if (target.isBlank()) return newFixedLengthResponse(Response.Status.BAD_REQUEST, "text/plain", "missing url")
        return runCatching {
            if (target.startsWith("smb://")) serveSmb(session, target) else serveHttp(session, target)
        }.getOrElse {
            newFixedLengthResponse(Response.Status.INTERNAL_ERROR, "text/plain", it.message ?: "stream failed")
        }
    }

    fun playableUrl(remote: String): String =
        "http://127.0.0.1:17991/stream?url=${java.net.URLEncoder.encode(remote, "UTF-8")}"

    private fun serveSmb(session: IHTTPSession, target: String): Response {
        val file = SmbFile(target, context())
        val size = file.length()
        val range = parseRange(session.headers["range"], size)
        val raf = SmbRandomAccessFile(file, "r")
        raf.seek(range.first)
        val length = range.second - range.first + 1
        val stream = object : InputStream() {
            var remaining = length
            override fun read(): Int {
                if (remaining <= 0) return -1
                val value = raf.read()
                if (value >= 0) remaining -= 1
                return value
            }
            override fun close() {
                raf.close()
            }
        }
        val status = if (session.headers["range"] != null) Response.Status.PARTIAL_CONTENT else Response.Status.OK
        val response = newFixedLengthResponse(status, "audio/*", stream, length)
        response.addHeader("Accept-Ranges", "bytes")
        response.addHeader("Content-Range", "bytes ${range.first}-${range.second}/$size")
        return response
    }

    private fun serveHttp(session: IHTTPSession, target: String): Response {
        val conn = java.net.URL(target).openConnection() as java.net.HttpURLConnection
        session.headers["range"]?.let { conn.setRequestProperty("Range", it) }
        if (user.isNotBlank()) {
            val token = android.util.Base64.encodeToString("$user:$password".toByteArray(), android.util.Base64.NO_WRAP)
            conn.setRequestProperty("Authorization", "Basic $token")
        }
        val status = if (conn.responseCode == 206) Response.Status.PARTIAL_CONTENT else Response.Status.OK
        val length = conn.contentLengthLong.coerceAtLeast(0L)
        val response = newFixedLengthResponse(status, conn.contentType ?: "audio/*", conn.inputStream, length)
        conn.getHeaderField("Content-Range")?.let { response.addHeader("Content-Range", it) }
        response.addHeader("Accept-Ranges", "bytes")
        return response
    }

    private fun parseRange(header: String?, size: Long): Pair<Long, Long> {
        if (header.isNullOrBlank() || !header.startsWith("bytes=")) return 0L to (size - 1).coerceAtLeast(0L)
        val parts = header.removePrefix("bytes=").split("-")
        val start = parts.getOrNull(0)?.toLongOrNull() ?: 0L
        val end = parts.getOrNull(1)?.toLongOrNull() ?: (size - 1)
        return start.coerceAtLeast(0L) to end.coerceAtMost(size - 1).coerceAtLeast(start)
    }

    private fun context(): CIFSContext {
        val props = java.util.Properties().apply {
            setProperty("jcifs.smb.client.minVersion", "SMB202")
            setProperty("jcifs.smb.client.maxVersion", "SMB311")
        }
        val base: CIFSContext = BaseContext(PropertyConfiguration(props))
        return if (user.isBlank()) base else base.withCredentials(NtlmPasswordAuthenticator(null, user, password))
    }
}
