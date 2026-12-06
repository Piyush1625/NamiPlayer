package com.namiplayer.app.network

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder

import android.net.Uri
import java.io.FileInputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class WifiTransferStatus(
    val isRunning: Boolean = false,
    val url: String = "",
    val transferredFiles: List<String> = emptyList(),
    val error: String? = null
)

private data class CastMediaRegistration(
    val uri: Uri,
    val mimeType: String
)

/**
 * Lightweight embedded HTTP server powering BOTH:
 * 1) Drag-and-drop Wi-Fi media transfer from any PC/mobile browser straight into Movies/Music/NamiPlayer
 * 2) Byte-range HTTP/206 local media serving (`/cast/<token>`) for DLNA / Smart TV Casting!
 */
class WifiTransferServer(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private val castEntries = ConcurrentHashMap<String, CastMediaRegistration>()
    private var activePort: Int = 8899

    private val _status = MutableStateFlow(WifiTransferStatus())
    val status: StateFlow<WifiTransferStatus> = _status.asStateFlow()

    fun registerCastMedia(uri: Uri, mimeType: String = "video/mp4"): String {
        if (!_status.value.isRunning) start(activePort)
        val token = UUID.randomUUID().toString().replace("-", "").take(12)
        castEntries[token] = CastMediaRegistration(uri, mimeType)
        val ip = findLocalIpv4() ?: "127.0.0.1"
        return "http://$ip:$activePort/cast/$token"
    }

    fun start(port: Int = 8899) {
        if (_status.value.isRunning) return
        activePort = port
        acceptJob = scope.launch {
            runCatching {
                val socket = ServerSocket(port)
                serverSocket = socket
                val ip = findLocalIpv4() ?: "127.0.0.1"
                _status.value = WifiTransferStatus(
                    isRunning = true,
                    url = "http://$ip:$port",
                    transferredFiles = _status.value.transferredFiles
                )
                while (isActive && !socket.isClosed) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    launch { handleClient(client) }
                }
            }.onFailure { err ->
                if (_status.value.isRunning) {
                    _status.value = _status.value.copy(isRunning = false, error = err.message)
                }
            }
        }
    }

    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        acceptJob?.cancel()
        acceptJob = null
        _status.value = _status.value.copy(isRunning = false, url = "", error = null)
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            client.soTimeout = 30_000
            val input = BufferedInputStream(client.getInputStream())
            val output = client.getOutputStream()

            val headerBytes = readUntilHeaderEnd(input) ?: return
            val headerText = headerBytes.toString(Charsets.UTF_8)
            val headerLines = headerText.split("\r\n")
            val requestLine = headerLines.firstOrNull() ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val path = parts[1]

            val headers = headerLines.drop(1)
                .mapNotNull { line ->
                    val idx = line.indexOf(':')
                    if (idx > 0) line.substring(0, idx).trim().lowercase() to line.substring(idx + 1).trim() else null
                }
                .toMap()

            when {
                method == "GET" && (path == "/" || path.startsWith("/index")) -> {
                    sendHtml(output, buildUploadPageHtml())
                }
                (method == "GET" || method == "HEAD") && path.startsWith("/cast/") -> {
                    val token = path.removePrefix("/cast/").substringBefore("?").substringBefore("/")
                    val reg = castEntries[token]
                    if (reg == null) {
                        sendJson(output, 404, """{"ok":false,"error":"Cast media expired"}""")
                    } else {
                        serveCastMedia(output, reg, headers["range"], headOnly = method == "HEAD")
                    }
                }
                method == "POST" && path.startsWith("/upload") -> {
                    val contentLength = headers["content-length"]?.toLongOrNull() ?: 0L
                    val rawFileName = path.substringAfter("name=", "")
                        .substringBefore("&")
                        .let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                        .ifBlank { "Nami_Upload_${System.currentTimeMillis()}.mp4" }

                    if (contentLength <= 0L) {
                        sendJson(output, 400, """{"ok":false,"error":"Empty body"}""")
                        return
                    }

                    val saved = saveStreamToMediaStore(rawFileName, input, contentLength)
                    if (saved) {
                        val updated = listOf(rawFileName) + _status.value.transferredFiles
                        _status.value = _status.value.copy(transferredFiles = updated.take(30))
                        sendJson(output, 200, """{"ok":true,"file":"${rawFileName.replace("\"", "")}"}""")
                    } else {
                        sendJson(output, 500, """{"ok":false,"error":"Failed saving file"}""")
                    }
                }
                else -> {
                    sendJson(output, 404, """{"ok":false,"error":"Not found"}""")
                }
            }
        }
    }

    private fun serveCastMedia(
        out: OutputStream,
        reg: CastMediaRegistration,
        rangeHeader: String?,
        headOnly: Boolean
    ) {
        runCatching {
            val pfd = context.contentResolver.openFileDescriptor(reg.uri, "r") ?: return
            pfd.use { fd ->
                val totalLen = fd.statSize.coerceAtLeast(0L)
                var rangeStart = 0L
                var rangeEnd = (totalLen - 1L).coerceAtLeast(0L)
                var isPartial = false

                if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=", ignoreCase = true) && totalLen > 0L) {
                    val spec = rangeHeader.substringAfter("bytes=").substringBefore(",")
                    val startPart = spec.substringBefore("-").trim()
                    val endPart = spec.substringAfter("-", "").trim()
                    rangeStart = startPart.toLongOrNull()?.coerceIn(0L, totalLen - 1L) ?: 0L
                    rangeEnd = endPart.toLongOrNull()?.coerceIn(rangeStart, totalLen - 1L) ?: (totalLen - 1L)
                    isPartial = true
                }

                val contentLen = if (totalLen > 0L) (rangeEnd - rangeStart + 1L) else 0L
                val statusLine = if (isPartial) "HTTP/1.1 206 Partial Content" else "HTTP/1.1 200 OK"
                val hdr = buildString {
                    append("$statusLine\r\n")
                    append("Content-Type: ${reg.mimeType}\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    append("transferMode.dlna.org: Streaming\r\n")
                    if (totalLen > 0L) {
                        append("Content-Length: $contentLen\r\n")
                        if (isPartial) {
                            append("Content-Range: bytes $rangeStart-$rangeEnd/$totalLen\r\n")
                        }
                    }
                    append("Connection: close\r\n\r\n")
                }
                out.write(hdr.toByteArray(Charsets.US_ASCII))
                if (headOnly) {
                    out.flush()
                    return
                }

                FileInputStream(fd.fileDescriptor).use { fis ->
                    if (rangeStart > 0L) fis.channel.position(rangeStart)
                    val buf = ByteArray(128 * 1024)
                    var remaining = if (totalLen > 0L) contentLen else Long.MAX_VALUE
                    while (remaining > 0L) {
                        val toRead = minOf(buf.size.toLong(), remaining).toInt()
                        val n = fis.read(buf, 0, toRead)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        remaining -= n
                    }
                }
                out.flush()
            }
        }
    }

    private fun readUntilHeaderEnd(input: BufferedInputStream): ByteArray? {
        val baos = ByteArrayOutputStream()
        var state = 0
        while (baos.size() < 65_536) {
            val b = input.read()
            if (b == -1) return null
            baos.write(b)
            state = when {
                state == 0 && b == '\r'.code -> 1
                state == 1 && b == '\n'.code -> 2
                state == 2 && b == '\r'.code -> 3
                state == 3 && b == '\n'.code -> return baos.toByteArray()
                b == '\r'.code -> 1
                else -> 0
            }
        }
        return null
    }

    private fun saveStreamToMediaStore(fileName: String, input: BufferedInputStream, length: Long): Boolean {
        return runCatching {
            val lower = fileName.lowercase()
            val isAudio = lower.endsWith(".mp3") || lower.endsWith(".flac") || lower.endsWith(".wav") ||
                lower.endsWith(".m4a") || lower.endsWith(".aac") || lower.endsWith(".ogg") || lower.endsWith(".opus")
            val mime = if (isAudio) "audio/*" else "video/*"

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val dir = if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "$dir/NamiPlayer")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val collection = if (isAudio) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }

            val uri = context.contentResolver.insert(collection, values) ?: return false
            context.contentResolver.openOutputStream(uri)?.use { out ->
                val buf = ByteArray(64 * 1024)
                var remaining = length
                while (remaining > 0) {
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val n = input.read(buf, 0, toRead)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                    remaining -= n
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                context.contentResolver.update(uri, done, null, null)
            }
            true
        }.getOrDefault(false)
    }

    private fun sendHtml(out: OutputStream, html: String) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray())
        out.write(bytes)
        out.flush()
    }

    private fun sendJson(out: OutputStream, code: Int, json: String) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $code OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray())
        out.write(bytes)
        out.flush()
    }

    private fun findLocalIpv4(): String? {
        return runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList()?.flatMap { it.inetAddresses.toList() }
                ?.firstOrNull { addr ->
                    addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress
                }?.hostAddress
        }.getOrNull()
    }

    private fun buildUploadPageHtml(): String = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
        <meta charset="utf-8"/>
        <meta name="viewport" content="width=device-width,initial-scale=1"/>
        <title>NamiPlayer Wi-Fi Transfer</title>
        <style>
          body { margin:0; font-family: system-ui, -apple-system, sans-serif; background:#000; color:#eaf6ff; display:flex; align-items:center; justify-content:center; min-height:100vh; }
          .card { width:92%; max-width:540px; background:#0b111a; border:1px solid #1b2c40; border-radius:24px; padding:28px; box-shadow:0 20px 60px rgba(0,212,255,.12); }
          h1 { margin:0 0 8px; font-size:24px; background:linear-gradient(90deg,#00d4ff,#00f5d4); -webkit-background-clip:text; -webkit-text-fill-color:transparent; }
          p { color:#8ca3ba; margin:0 0 22px; font-size:14px; }
          .drop { border:2px dashed #00d4ff66; border-radius:18px; padding:34px 20px; text-align:center; cursor:pointer; transition:.2s; background:#070c12; }
          .drop:hover { border-color:#00f5d4; background:#0c1724; }
          input[type=file] { display:none; }
          #log { margin-top:18px; font-size:13px; color:#9ceeff; max-height:180px; overflow:auto; }
          .bar { height:6px; background:#142233; border-radius:99px; margin-top:14px; overflow:hidden; display:none; }
          .fill { height:100%; width:0%; background:linear-gradient(90deg,#008cff,#00f5d4); transition:width .15s; }
        </style>
        </head>
        <body>
          <div class="card">
            <h1>NamiPlayer Wi-Fi Transfer</h1>
            <p>Drop videos or music below to transfer directly into Movies/NamiPlayer or Music/NamiPlayer over your local Wi-Fi.</p>
            <label class="drop" id="drop">
              <strong>Tap or Drag & Drop Media Files</strong><br/><span style="color:#6d88a3;font-size:12px;">MP4, MKV, MOV, AVI, MP3, FLAC, SRT...</span>
              <input id="picker" type="file" multiple accept="video/*,audio/*"/>
            </label>
            <div class="bar" id="bar"><div class="fill" id="fill"></div></div>
            <div id="log"></div>
          </div>
          <script>
            const picker = document.getElementById('picker');
            const log = document.getElementById('log');
            const bar = document.getElementById('bar');
            const fill = document.getElementById('fill');
            async function uploadFiles(files) {
              bar.style.display = 'block';
              for (const file of files) {
                log.innerHTML = 'Uploading ' + file.name + '...<br/>' + log.innerHTML;
                await new Promise((resolve) => {
                  const xhr = new XMLHttpRequest();
                  xhr.open('POST', '/upload?name=' + encodeURIComponent(file.name));
                  xhr.upload.onprogress = (e) => { if (e.lengthComputable) fill.style.width = Math.round(e.loaded / e.total * 100) + '%'; };
                  xhr.onload = () => { log.innerHTML = '✓ Saved ' + file.name + '<br/>' + log.innerHTML; resolve(); };
                  xhr.onerror = () => { log.innerHTML = '✕ Failed ' + file.name + '<br/>' + log.innerHTML; resolve(); };
                  xhr.send(file);
                });
              }
              fill.style.width = '100%';
            }
            picker.addEventListener('change', (e) => uploadFiles(e.target.files));
            const drop = document.getElementById('drop');
            drop.addEventListener('dragover', (e) => { e.preventDefault(); });
            drop.addEventListener('drop', (e) => { e.preventDefault(); uploadFiles(e.dataTransfer.files); });
          </script>
        </body>
        </html>
    """.trimIndent()
}
