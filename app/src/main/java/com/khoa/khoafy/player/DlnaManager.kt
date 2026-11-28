package com.khoa.khoafy.player

import android.content.Context
import android.net.wifi.WifiManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URI
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory

data class DlnaDevice(
    val id: String,
    val name: String,
    val model: String,
    val avTransportUrl: String,
    val renderingControlUrl: String?
)

data class DlnaPositionInfo(
    val positionMs: Long,
    val durationMs: Long
)

class DlnaManager(private val context: Context) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    suspend fun discoverRenderers(timeoutMs: Long = 2800L): List<DlnaDevice> = withContext(Dispatchers.IO) {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = wifi?.createMulticastLock("khoafy_dlna_lock")
        lock?.setReferenceCounted(true)
        try {
            lock?.acquire()
        } catch (_: Throwable) {
        }

        val locations = LinkedHashSet<String>()
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            socket.soTimeout = 500
            val group = InetAddress.getByName("239.255.255.250")

            val searchTargets = listOf(
                "urn:schemas-upnp-org:service:AVTransport:1",
                "urn:schemas-upnp-org:device:MediaRenderer:1"
            )
            for (st in searchTargets) {
                val msg = buildString {
                    append("M-SEARCH * HTTP/1.1\r\n")
                    append("HOST: 239.255.255.250:1900\r\n")
                    append("MAN: \"ssdp:discover\"\r\n")
                    append("MX: 2\r\n")
                    append("ST: $st\r\n")
                    append("\r\n")
                }.toByteArray(Charsets.UTF_8)
                val packet = DatagramPacket(msg, msg.size, group, 1900)
                socket.send(packet)
            }

            val endTime = System.currentTimeMillis() + timeoutMs
            val buf = ByteArray(4096)
            while (System.currentTimeMillis() < endTime) {
                try {
                    val resp = DatagramPacket(buf, buf.size)
                    socket.receive(resp)
                    val text = String(resp.data, 0, resp.length, Charsets.UTF_8)
                    val loc = parseLocationHeader(text)
                    if (loc != null) {
                        locations.add(loc)
                    }
                } catch (_: SocketTimeoutException) {
                }
            }
        } catch (_: Throwable) {
        } finally {
            try {
                socket?.close()
            } catch (_: Throwable) {
            }
            try {
                if (lock?.isHeld == true) lock.release()
            } catch (_: Throwable) {
            }
        }

        val found = mutableListOf<DlnaDevice>()
        val seenControlUrls = HashSet<String>()
        for (loc in locations) {
            val dev = fetchDeviceDescription(loc)
            if (dev != null && seenControlUrls.add(dev.avTransportUrl)) {
                found.add(dev)
            }
        }
        found.sortedBy { it.name.lowercase() }
    }

    private fun parseLocationHeader(ssdpResponse: String): String? {
        for (line in ssdpResponse.lines()) {
            val idx = line.indexOf(':')
            if (idx > 0 && line.substring(0, idx).trim().equals("LOCATION", ignoreCase = true)) {
                return line.substring(idx + 1).trim()
            }
        }
        return null
    }

    private fun fetchDeviceDescription(locationUrl: String): DlnaDevice? {
        return try {
            val req = Request.Builder().url(locationUrl).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val xmlBytes = resp.body?.bytes() ?: return null
                val doc = DocumentBuilderFactory.newInstance().apply {
                    isNamespaceAware = false
                }.newDocumentBuilder().parse(ByteArrayInputStream(xmlBytes))

                val friendlyName = firstTagText(doc.documentElement, "friendlyName") ?: "DLNA Speaker"
                val modelName = firstTagText(doc.documentElement, "modelName") ?: ""
                val udn = firstTagText(doc.documentElement, "UDN") ?: locationUrl
                val urlBase = firstTagText(doc.documentElement, "URLBase")?.takeIf { it.isNotBlank() } ?: locationUrl

                var avTransportUrl: String? = null
                var renderingControlUrl: String? = null

                val services = doc.getElementsByTagName("service")
                for (i in 0 until services.length) {
                    val el = services.item(i) as? Element ?: continue
                    val serviceType = firstTagText(el, "serviceType") ?: continue
                    val controlUrl = firstTagText(el, "controlURL") ?: continue
                    val resolved = resolveUrl(urlBase, controlUrl)
                    if (serviceType.contains("AVTransport", ignoreCase = true)) {
                        avTransportUrl = resolved
                    } else if (serviceType.contains("RenderingControl", ignoreCase = true)) {
                        renderingControlUrl = resolved
                    }
                }

                if (avTransportUrl == null) return null
                DlnaDevice(
                    id = udn,
                    name = friendlyName,
                    model = modelName,
                    avTransportUrl = avTransportUrl,
                    renderingControlUrl = renderingControlUrl
                )
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun firstTagText(parent: Element, tag: String): String? {
        val list = parent.getElementsByTagName(tag)
        if (list.length == 0) return null
        return list.item(0)?.textContent?.trim()
    }

    private fun resolveUrl(base: String, relative: String): String {
        if (relative.startsWith("http://") || relative.startsWith("https://")) return relative
        return try {
            URI(base).resolve(relative).toString()
        } catch (_: Throwable) {
            relative
        }
    }

    private fun xmlEscape(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private suspend fun sendSoap(
        controlUrl: String,
        serviceType: String,
        action: String,
        bodyInnerXml: String
    ): String? = withContext(Dispatchers.IO) {
        val envelope = """<?xml version="1.0" encoding="utf-8"?>
<s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
  <s:Body>
    <u:$action xmlns:u="$serviceType">
      $bodyInnerXml
    </u:$action>
  </s:Body>
</s:Envelope>"""

        val reqBody = envelope.toRequestBody("text/xml; charset=\"utf-8\"".toMediaType())
        val req = Request.Builder()
            .url(controlUrl)
            .addHeader("SOAPACTION", "\"$serviceType#$action\"")
            .post(reqBody)
            .build()

        try {
            http.newCall(req).execute().use { resp ->
                resp.body?.string()
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun playUri(
        device: DlnaDevice,
        streamUrl: String,
        title: String,
        artist: String,
        album: String,
        coverUrl: String?,
        mimeType: String = "audio/mp4"
    ): Boolean {
        val artTag = if (!coverUrl.isNullOrBlank()) {
            "<upnp:albumArtURI>${xmlEscape(coverUrl)}</upnp:albumArtURI>"
        } else ""

        val didl = """<DIDL-Lite xmlns="urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:upnp="urn:schemas-upnp-org:metadata-1-0/upnp/">
<item id="1" parentID="0" restricted="1">
<dc:title>${xmlEscape(title)}</dc:title>
<upnp:artist>${xmlEscape(artist)}</upnp:artist>
<upnp:album>${xmlEscape(album)}</upnp:album>
$artTag
<upnp:class>object.item.audioItem.musicTrack</upnp:class>
<res protocolInfo="http-get:*:$mimeType:*">${xmlEscape(streamUrl)}</res>
</item>
</DIDL-Lite>"""

        stop(device)

        val setResp = sendSoap(
            controlUrl = device.avTransportUrl,
            serviceType = "urn:schemas-upnp-org:service:AVTransport:1",
            action = "SetAVTransportURI",
            bodyInnerXml = """
                <InstanceID>0</InstanceID>
                <CurrentURI>${xmlEscape(streamUrl)}</CurrentURI>
                <CurrentURIMetaData>${xmlEscape(didl)}</CurrentURIMetaData>
            """.trimIndent()
        )
        if (setResp == null) return false

        val playResp = play(device)
        return playResp != null
    }

    suspend fun play(device: DlnaDevice): String? = sendSoap(
        controlUrl = device.avTransportUrl,
        serviceType = "urn:schemas-upnp-org:service:AVTransport:1",
        action = "Play",
        bodyInnerXml = "<InstanceID>0</InstanceID><Speed>1</Speed>"
    )

    suspend fun pause(device: DlnaDevice): String? = sendSoap(
        controlUrl = device.avTransportUrl,
        serviceType = "urn:schemas-upnp-org:service:AVTransport:1",
        action = "Pause",
        bodyInnerXml = "<InstanceID>0</InstanceID>"
    )

    suspend fun stop(device: DlnaDevice): String? = sendSoap(
        controlUrl = device.avTransportUrl,
        serviceType = "urn:schemas-upnp-org:service:AVTransport:1",
        action = "Stop",
        bodyInnerXml = "<InstanceID>0</InstanceID>"
    )

    suspend fun seek(device: DlnaDevice, positionMs: Long): String? {
        val target = formatDlnaTime(positionMs)
        return sendSoap(
            controlUrl = device.avTransportUrl,
            serviceType = "urn:schemas-upnp-org:service:AVTransport:1",
            action = "Seek",
            bodyInnerXml = "<InstanceID>0</InstanceID><Unit>REL_TIME</Unit><Target>$target</Target>"
        )
    }

    suspend fun setVolume(device: DlnaDevice, volume0To100: Int): String? {
        val url = device.renderingControlUrl ?: return null
        val vol = volume0To100.coerceIn(0, 100)
        return sendSoap(
            controlUrl = url,
            serviceType = "urn:schemas-upnp-org:service:RenderingControl:1",
            action = "SetVolume",
            bodyInnerXml = "<InstanceID>0</InstanceID><Channel>Master</Channel><DesiredVolume>$vol</DesiredVolume>"
        )
    }

    suspend fun getVolume(device: DlnaDevice): Int? {
        val url = device.renderingControlUrl ?: return null
        val resp = sendSoap(
            controlUrl = url,
            serviceType = "urn:schemas-upnp-org:service:RenderingControl:1",
            action = "GetVolume",
            bodyInnerXml = "<InstanceID>0</InstanceID><Channel>Master</Channel>"
        ) ?: return null
        return extractTag(resp, "CurrentVolume")?.toIntOrNull()
    }

    suspend fun getTransportState(device: DlnaDevice): String? {
        val resp = sendSoap(
            controlUrl = device.avTransportUrl,
            serviceType = "urn:schemas-upnp-org:service:AVTransport:1",
            action = "GetTransportInfo",
            bodyInnerXml = "<InstanceID>0</InstanceID>"
        ) ?: return null
        return extractTag(resp, "CurrentTransportState")
    }

    suspend fun getPositionInfo(device: DlnaDevice): DlnaPositionInfo? {
        val resp = sendSoap(
            controlUrl = device.avTransportUrl,
            serviceType = "urn:schemas-upnp-org:service:AVTransport:1",
            action = "GetPositionInfo",
            bodyInnerXml = "<InstanceID>0</InstanceID>"
        ) ?: return null
        val rel = parseDlnaTimeMs(extractTag(resp, "RelTime"))
        val dur = parseDlnaTimeMs(extractTag(resp, "TrackDuration"))
        return DlnaPositionInfo(rel, dur)
    }

    private fun extractTag(xml: String, tagName: String): String? {
        val regex = Regex("<(?:[a-zA-Z0-9_]+:)?$tagName[^>]*>(.*?)</(?:[a-zA-Z0-9_]+:)?$tagName>", RegexOption.DOT_MATCHES_ALL)
        return regex.find(xml)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun formatDlnaTime(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return "%02d:%02d:%02d".format(h, m, s)
    }

    private fun parseDlnaTimeMs(timeStr: String?): Long {
        if (timeStr.isNullOrBlank() || timeStr.equals("NOT_IMPLEMENTED", true)) return 0L
        val parts = timeStr.substringBefore('.').split(':')
        if (parts.size != 3) return 0L
        val h = parts[0].toLongOrNull() ?: return 0L
        val m = parts[1].toLongOrNull() ?: return 0L
        val s = parts[2].toLongOrNull() ?: return 0L
        return ((h * 3600) + (m * 60) + s) * 1000L
    }
}
