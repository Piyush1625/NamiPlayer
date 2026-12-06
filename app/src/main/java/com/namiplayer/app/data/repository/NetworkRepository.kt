package com.namiplayer.app.data.repository

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.namiplayer.app.data.local.NetworkSourceDao
import com.namiplayer.app.data.local.NetworkSourceEntity
import com.namiplayer.app.data.model.WebDavEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.net.URLDecoder
import java.util.concurrent.TimeUnit

object WebDavXmlParser {
    private val responseRegex = Regex("""<(?:\w+:)?response\b[^>]*>(.*?)</(?:\w+:)?response>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val hrefRegex = Regex("""<(?:\w+:)?href\b[^>]*>(.*?)</(?:\w+:)?href>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val collectionRegex = Regex("""<(?:\w+:)?collection\s*/?>""", RegexOption.IGNORE_CASE)
    private val contentLengthRegex = Regex("""<(?:\w+:)?getcontentlength\b[^>]*>(\d+)</(?:\w+:)?getcontentlength>""", RegexOption.IGNORE_CASE)
    private val contentTypeRegex = Regex("""<(?:\w+:)?getcontenttype\b[^>]*>(.*?)</(?:\w+:)?getcontenttype>""", RegexOption.IGNORE_CASE)
    private val lastModRegex = Regex("""<(?:\w+:)?getlastmodified\b[^>]*>(.*?)</(?:\w+:)?getlastmodified>""", RegexOption.IGNORE_CASE)

    fun parsePropfind(xml: String, baseUrl: String): List<WebDavEntry> {
        val baseUri = runCatching { URI(baseUrl.trimEnd('/') + "/") }.getOrNull() ?: return emptyList()
        val normalizedBasePath = baseUri.path.trimEnd('/')
        val entries = mutableListOf<WebDavEntry>()

        responseRegex.findAll(xml).forEach { match ->
            val block = match.groupValues[1]
            val rawHref = hrefRegex.find(block)?.groupValues?.get(1)?.trim() ?: return@forEach
            val resolvedUri = runCatching { baseUri.resolve(rawHref) }.getOrNull() ?: return@forEach
            val resolvedPath = resolvedUri.path.trimEnd('/')

            // Skip self directory entry
            if (resolvedPath == normalizedBasePath) return@forEach

            val isDir = collectionRegex.containsMatchIn(block) || rawHref.endsWith("/")
            val decodedName = runCatching {
                URLDecoder.decode(resolvedPath.substringAfterLast('/'), "UTF-8")
            }.getOrDefault(resolvedPath.substringAfterLast('/'))

            if (decodedName.isBlank()) return@forEach

            val size = contentLengthRegex.find(block)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val mime = contentTypeRegex.find(block)?.groupValues?.get(1)?.trim().orEmpty()
            val lastMod = lastModRegex.find(block)?.groupValues?.get(1)?.trim().orEmpty()

            entries.add(
                WebDavEntry(
                    name = decodedName,
                    href = rawHref,
                    fullUrl = resolvedUri.toString(),
                    isDirectory = isDir,
                    sizeBytes = size,
                    mimeType = mime,
                    lastModified = lastMod
                )
            )
        }

        return entries.sortedWith(compareByDescending<WebDavEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
    }
}

class NetworkRepository(
    private val context: Context,
    private val dao: NetworkSourceDao
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun observeSources(): Flow<List<NetworkSourceEntity>> = dao.observeSources()

    suspend fun saveSource(source: NetworkSourceEntity): Long = dao.upsert(source)

    suspend fun deleteSource(source: NetworkSourceEntity) = dao.delete(source)

    suspend fun markUsed(id: Long) = dao.touch(id)

    suspend fun listWebDavDirectory(
        url: String,
        username: String = "",
        password: String = ""
    ): Result<List<WebDavEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val propfindXml = """
                <?xml version="1.0" encoding="utf-8" ?>
                <D:propfind xmlns:D="DAV:">
                  <D:prop>
                    <D:resourcetype/>
                    <D:getcontentlength/>
                    <D:getcontenttype/>
                    <D:getlastmodified/>
                  </D:prop>
                </D:propfind>
            """.trimIndent()

            val builder = Request.Builder()
                .url(url)
                .method("PROPFIND", propfindXml.toRequestBody("application/xml; charset=utf-8".toMediaType()))
                .header("Depth", "1")
                .header("User-Agent", "NamiPlayer/1.0")

            if (username.isNotBlank()) {
                builder.header("Authorization", Credentials.basic(username, password))
            }

            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 207) {
                    error("WebDAV server returned HTTP ${resp.code}: ${resp.message}")
                }
                val body = resp.body?.string().orEmpty()
                WebDavXmlParser.parsePropfind(body, url)
            }
        }
    }

    suspend fun downloadRemoteFileToDevice(
        url: String,
        fileName: String,
        username: String = "",
        password: String = "",
        onProgress: (Float) -> Unit = {}
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val reqBuilder = Request.Builder().url(url).header("User-Agent", "NamiPlayer/1.0")
            if (username.isNotBlank()) {
                reqBuilder.header("Authorization", Credentials.basic(username, password))
            }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed: HTTP ${resp.code}")
                val body = resp.body ?: error("Empty response body")
                val totalBytes = body.contentLength()
                val mime = resp.header("Content-Type") ?: "video/mp4"

                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/NamiPlayer")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                }

                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }

                val destUri = context.contentResolver.insert(collection, values)
                    ?: error("Could not create destination file in Downloads")

                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var copied = 0L
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            out.write(buffer, 0, read)
                            copied += read
                            if (totalBytes > 0) {
                                onProgress((copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    context.contentResolver.update(destUri, done, null, null)
                }
                onProgress(1f)
                destUri
            }
        }
    }
}
