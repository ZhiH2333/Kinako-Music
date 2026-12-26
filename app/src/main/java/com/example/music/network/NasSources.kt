package com.example.music.network

import com.example.music.data.TrackEntity
import com.example.music.library.LibraryScanner
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import jcifs.CIFSContext
import jcifs.config.PropertyConfiguration
import jcifs.context.BaseContext
import jcifs.smb.NtlmPasswordAuthenticator
import jcifs.smb.SmbFile

object NasSources {
    fun scanSmb(root: String, user: String, password: String, libraryId: String): List<TrackEntity> {
        val props = java.util.Properties().apply {
            setProperty("jcifs.smb.client.minVersion", "SMB202")
            setProperty("jcifs.smb.client.maxVersion", "SMB311")
        }
        val base: CIFSContext = BaseContext(PropertyConfiguration(props))
        val authed = if (user.isBlank()) base else base.withCredentials(NtlmPasswordAuthenticator(null, user, password))
        val start = SmbFile(root, authed)
        val files = mutableListOf<SmbFile>()
        collectSmb(start, files)
        return files.map { file ->
            val name = file.name.trimEnd('/')
            TrackEntity(
                id = "$libraryId-${file.path}",
                uri = file.path,
                path = file.path,
                folder = file.parent,
                title = name.substringBeforeLast('.'),
                artist = "未知艺人",
                album = "NAS",
                durationMs = 0L,
                sizeBytes = file.length(),
                dateAdded = file.lastModified,
                dateModified = file.lastModified,
                libraryId = libraryId,
                mimeType = "audio/*",
            )
        }
    }

    fun scanWebDav(root: String, user: String, password: String, libraryId: String): List<TrackEntity> {
        val listing = propfind(root, user, password)
        return listing.filter { LibraryScanner.isAudioName(it) }.map { href ->
            val name = href.substringAfterLast('/')
            TrackEntity(
                id = "$libraryId-$href",
                uri = href,
                path = href,
                folder = href.substringBeforeLast('/'),
                title = name.substringBeforeLast('.'),
                artist = "未知艺人",
                album = "WebDAV",
                durationMs = 0L,
                libraryId = libraryId,
                mimeType = "audio/*",
            )
        }
    }

    fun discoverDlna(): List<String> = discoverSsdp("urn:schemas-upnp-org:device:MediaServer:1")

    fun discoverRenderers(): List<String> = discoverSsdp("urn:schemas-upnp-org:device:MediaRenderer:1")

    fun browseDlna(location: String): List<TrackEntity> {
        val description = httpGet(location) ?: return emptyList()
        val control = Regex("""<controlURL>(.*?)</controlURL>""", RegexOption.IGNORE_CASE)
            .findAll(description)
            .map { it.groupValues[1] }
            .firstOrNull { it.contains("ContentDirectory", true) || it.contains("control", true) }
            ?: return emptyList()
        val base = location.substringBeforeLast('/')
        val controlUrl = if (control.startsWith("http")) control else base + "/" + control.trimStart('/')
        val body = """
            <?xml version="1.0"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
              <s:Body>
                <u:Browse xmlns:u="urn:schemas-upnp-org:service:ContentDirectory:1">
                  <ObjectID>0</ObjectID>
                  <BrowseFlag>BrowseDirectChildren</BrowseFlag>
                  <Filter>*</Filter>
                  <StartingIndex>0</StartingIndex>
                  <RequestedCount>200</RequestedCount>
                  <SortCriteria></SortCriteria>
                </u:Browse>
              </s:Body>
            </s:Envelope>
        """.trimIndent()
        val response = soap(controlUrl, "urn:schemas-upnp-org:service:ContentDirectory:1#Browse", body) ?: return emptyList()
        val decoded = response.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&amp;", "&")
        return Regex("""<item[^>]*>.*?</item>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
            .findAll(decoded)
            .mapNotNull { match ->
                val item = match.value
                val title = Regex("""<dc:title>(.*?)</dc:title>""", RegexOption.IGNORE_CASE).find(item)?.groupValues?.get(1).orEmpty()
                val uri = Regex("""<res[^>]*>(.*?)</res>""", RegexOption.IGNORE_CASE).find(item)?.groupValues?.get(1).orEmpty()
                if (uri.isBlank()) return@mapNotNull null
                TrackEntity(
                    id = "dlna-$uri",
                    uri = uri,
                    path = uri,
                    title = title.ifBlank { uri.substringAfterLast('/') },
                    artist = "DLNA",
                    album = "DLNA",
                    libraryId = "dlna",
                    mimeType = "audio/*",
                )
            }.toList()
    }

    fun castToRenderer(location: String, mediaUrl: String, title: String): Boolean {
        val description = httpGet(location) ?: return false
        val control = Regex("""<controlURL>(.*?)</controlURL>""", RegexOption.IGNORE_CASE)
            .findAll(description)
            .map { it.groupValues[1] }
            .firstOrNull { it.contains("AVTransport", true) }
            ?: return false
        val base = location.substringBeforeLast('/')
        val controlUrl = if (control.startsWith("http")) control else base + "/" + control.trimStart('/')
        val setUri = """
            <?xml version="1.0"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
              <s:Body>
                <u:SetAVTransportURI xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                  <InstanceID>0</InstanceID>
                  <CurrentURI>$mediaUrl</CurrentURI>
                  <CurrentURIMetaData>$title</CurrentURIMetaData>
                </u:SetAVTransportURI>
              </s:Body>
            </s:Envelope>
        """.trimIndent()
        soap(controlUrl, "urn:schemas-upnp-org:service:AVTransport:1#SetAVTransportURI", setUri) ?: return false
        val play = """
            <?xml version="1.0"?>
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
              <s:Body>
                <u:Play xmlns:u="urn:schemas-upnp-org:service:AVTransport:1">
                  <InstanceID>0</InstanceID>
                  <Speed>1</Speed>
                </u:Play>
              </s:Body>
            </s:Envelope>
        """.trimIndent()
        return soap(controlUrl, "urn:schemas-upnp-org:service:AVTransport:1#Play", play) != null
    }

    private fun discoverSsdp(target: String): List<String> {
        val socket = java.net.DatagramSocket()
        socket.soTimeout = 1500
        val payload = """
            M-SEARCH * HTTP/1.1
            HOST: 239.255.255.250:1900
            MAN: "ssdp:discover"
            MX: 1
            ST: $target
            
        """.trimIndent().replace("\n", "\r\n") + "\r\n"
        val data = payload.toByteArray()
        socket.send(java.net.DatagramPacket(data, data.size, java.net.InetAddress.getByName("239.255.255.250"), 1900))
        val found = mutableListOf<String>()
        val buf = ByteArray(2048)
        val deadline = System.currentTimeMillis() + 1500
        while (System.currentTimeMillis() < deadline) {
            val packet = java.net.DatagramPacket(buf, buf.size)
            val ok = runCatching { socket.receive(packet) }.isSuccess
            if (!ok) break
            val text = String(packet.data, 0, packet.length)
            Regex("LOCATION: *(.*)", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.trim()?.let { found += it }
        }
        socket.close()
        return found.distinct()
    }

    private fun httpGet(url: String): String? = runCatching {
        val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        conn.connectTimeout = 4_000
        conn.readTimeout = 4_000
        conn.inputStream.bufferedReader().use { it.readText() }
    }.getOrNull()

    private fun soap(url: String, action: String, body: String): String? = runCatching {
        val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.connectTimeout = 4_000
        conn.readTimeout = 4_000
        conn.setRequestProperty("Content-Type", "text/xml; charset=\"utf-8\"")
        conn.setRequestProperty("SOAPACTION", "\"$action\"")
        conn.outputStream.use { it.write(body.toByteArray()) }
        conn.inputStream.bufferedReader().use { it.readText() }
    }.getOrNull()

    private fun collectSmb(file: SmbFile, out: MutableList<SmbFile>) {
        if (file.isDirectory) {
            file.listFiles()?.forEach { collectSmb(it, out) }
        } else if (LibraryScanner.isAudioName(file.name)) {
            out += file
        }
    }

    private fun propfind(root: String, user: String, password: String): List<String> {
        val conn = (URL(root).openConnection() as HttpURLConnection).apply {
            requestMethod = "PROPFIND"
            setRequestProperty("Depth", "1")
            connectTimeout = 6_000
            readTimeout = 8_000
            if (user.isNotBlank()) {
                val token = android.util.Base64.encodeToString("$user:$password".toByteArray(), android.util.Base64.NO_WRAP)
                setRequestProperty("Authorization", "Basic $token")
            }
        }
        return try {
            val body = BufferedReader(InputStreamReader(conn.inputStream)).readText()
            Regex("<[^>]*href>(.*?)</", RegexOption.IGNORE_CASE).findAll(body).map {
                val href = it.groupValues[1]
                if (href.startsWith("http")) href else root.trimEnd('/') + "/" + href.trimStart('/')
            }.toList()
        } catch (_: Exception) {
            emptyList()
        } finally {
            conn.disconnect()
        }
    }
}
