package com.namiplayer.app.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.TimeUnit

data class DlnaDevice(
    val id: String,
    val friendlyName: String,
    val locationUrl: String,
    val avTransportControlUrl: String,
    val serviceType: String = "urn:schemas-upnp-org:service:AVTransport:1"
)

/**
 * Pure-Kotlin UPnP / SSDP Smart TV & DLNA MediaRenderer Discovery + SOAP Cast Controller.
 * Zero Google Play Services required — works with standard DLNA / UPnP Smart TVs and receivers.
 */
object DlnaCastManager {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private const val SSDP_ADDRESS = "239.255.255.250"
    private const val SSDP_PORT = 1900

    private val locationRegex = Regex("""(?im)^LOCATION:\s*(.+)$""")
    private val friendlyNameRegex = Regex("""<friendlyName>(.*?)</friendlyName>""", RegexOption.IGNORE_CASE)
    private val udnRegex = Regex("""<UDN>(.*?)</UDN>""", RegexOption.IGNORE_CASE)
    private val serviceBlockRegex = Regex("""<service>(.*?)</service>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val serviceTypeRegex = Regex("""<serviceType>(.*?)</serviceType>""", RegexOption.IGNORE_CASE)
    private val controlUrlRegex = Regex("""<controlURL>(.*?)</controlURL>""", RegexOption.IGNORE_CASE)

    suspend fun discoverRenderers(timeoutMs: Int = 2500): List<DlnaDevice> = withContext(Dispatchers.IO) {
        val locations = LinkedHashSet<String>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = 600
                socket.broadcast = true

                val targets = listOf(
                    "urn:schemas-upnp-org:device:MediaRenderer:1",
                    "urn:schemas-upnp-org:service:AVTransport:1"
                )
                val group = InetAddress.getByName(SSDP_ADDRESS)
                for (st in targets) {
                    val mSearch = buildString {
                        append("M-SEARCH * HTTP/1.1\r\n")
                        append("HOST: $SSDP_ADDRESS:$SSDP_PORT\r\n")
                        append("MAN: \"ssdp:discover\"\r\n")
                        append("MX: 2\r\n")
                        append("ST: $st\r\n\r\n")
                    }.toByteArray(Charsets.US_ASCII)
                    socket.send(DatagramPacket(mSearch, mSearch.size, group, SSDP_PORT))
                }

                val deadline = System.currentTimeMillis() + timeoutMs
                val recvBuf = ByteArray(4096)
                while (System.currentTimeMillis() < deadline) {
                    val packet = DatagramPacket(recvBuf, recvBuf.size)
                    val gotPacket = runCatching { socket.receive(packet); true }.getOrDefault(false)
                    if (!gotPacket) continue
                    val text = String(packet.data, 0, packet.length, Charsets.UTF_8)
                    locationRegex.find(text)?.groupValues?.get(1)?.trim()?.let { loc ->
                        if (loc.startsWith("http", ignoreCase = true)) locations.add(loc)
                    }
                }
            }
        }

        val devices = mutableListOf<DlnaDevice>()
        for (loc in locations) {
            fetchDeviceDescription(loc)?.let { devices.add(it) }
        }
        devices.distinctBy { it.avTransportControlUrl }
    }

    private fun fetchDeviceDescription(locationUrl: String): DlnaDevice? {
        return runCatching {
            val req = Request.Builder().url(locationUrl).get().build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val xml = resp.body?.string().orEmpty()
                parseDeviceXml(xml, locationUrl)
            }
        }.getOrNull()
    }

    internal fun parseDeviceXml(xml: String, locationUrl: String): DlnaDevice? {
        val baseUri = runCatching { URI(locationUrl) }.getOrNull() ?: return null
        val friendlyName = friendlyNameRegex.find(xml)?.groupValues?.get(1)?.trim()?.ifBlank { null }
            ?: baseUri.host
            ?: "Smart TV"
        val udn = udnRegex.find(xml)?.groupValues?.get(1)?.trim() ?: locationUrl

        for (match in serviceBlockRegex.findAll(xml)) {
            val block = match.groupValues[1]
            val st = serviceTypeRegex.find(block)?.groupValues?.get(1)?.trim().orEmpty()
            if (st.contains("AVTransport", ignoreCase = true)) {
                val rawControl = controlUrlRegex.find(block)?.groupValues?.get(1)?.trim() ?: continue
                val resolvedControl = runCatching { baseUri.resolve(rawControl).toString() }.getOrNull() ?: continue
                return DlnaDevice(
                    id = udn,
                    friendlyName = friendlyName,
                    locationUrl = locationUrl,
                    avTransportControlUrl = resolvedControl,
                    serviceType = st
                )
            }
        }
        return null
    }

    suspend fun castMediaUrl(
        device: DlnaDevice,
        mediaUrl: String,
        title: String,
        mimeType: String = "video/mp4"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val escapedUrl = xmlEscape(mediaUrl)
            val escapedTitle = xmlEscape(title)
            val didl = """
                &lt;DIDL-Lite xmlns=&quot;urn:schemas-upnp-org:metadata-1-0/DIDL-Lite/&quot; xmlns:dc=&quot;http://purl.org/dc/elements/1.1/&quot; xmlns:upnp=&quot;urn:schemas-upnp-org:metadata-1-0/upnp/&quot;&gt;
                &lt;item id=&quot;0&quot; parentID=&quot;-1&quot; restricted=&quot;1&quot;&gt;
                &lt;dc:title&gt;$escapedTitle&lt;/dc:title&gt;
                &lt;upnp:class&gt;object.item.videoItem&lt;/upnp:class&gt;
                &lt;res protocolInfo=&quot;http-get:*:$mimeType:*&quot;&gt;$escapedUrl&lt;/res&gt;
                &lt;/item&gt;&lt;/DIDL-Lite&gt;
            """.trimIndent().replace("\n", "")

            val setUriBody = """
                <?xml version="1.0" encoding="utf-8"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                  <s:Body>
                    <u:SetAVTransportURI xmlns:u="${device.serviceType}">
                      <InstanceID>0</InstanceID>
                      <CurrentURI>$escapedUrl</CurrentURI>
                      <CurrentURIMetaData>$didl</CurrentURIMetaData>
                    </u:SetAVTransportURI>
                  </s:Body>
                </s:Envelope>
            """.trimIndent()

            sendSoapAction(device, "SetAVTransportURI", setUriBody)

            val playBody = """
                <?xml version="1.0" encoding="utf-8"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                  <s:Body>
                    <u:Play xmlns:u="${device.serviceType}">
                      <InstanceID>0</InstanceID>
                      <Speed>1</Speed>
                    </u:Play>
                  </s:Body>
                </s:Envelope>
            """.trimIndent()

            sendSoapAction(device, "Play", playBody)
        }
    }

    suspend fun stopCasting(device: DlnaDevice): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val stopBody = """
                <?xml version="1.0" encoding="utf-8"?>
                <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/" s:encodingStyle="http://schemas.xmlsoap.org/soap/encoding/">
                  <s:Body>
                    <u:Stop xmlns:u="${device.serviceType}">
                      <InstanceID>0</InstanceID>
                    </u:Stop>
                  </s:Body>
                </s:Envelope>
            """.trimIndent()
            sendSoapAction(device, "Stop", stopBody)
        }
    }

    private fun sendSoapAction(device: DlnaDevice, action: String, soapXml: String) {
        val req = Request.Builder()
            .url(device.avTransportControlUrl)
            .header("SOAPACTION", "\"${device.serviceType}#$action\"")
            .post(soapXml.toRequestBody("text/xml; charset=utf-8".toMediaType()))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                error("DLNA $action failed with HTTP ${resp.code}")
            }
        }
    }

    private fun xmlEscape(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
