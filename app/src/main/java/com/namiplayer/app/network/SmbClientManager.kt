package com.namiplayer.app.network

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.SmbConfig
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import com.namiplayer.app.data.model.WebDavEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.EnumSet
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class SmbTarget(
    val host: String,
    val port: Int = 445,
    val share: String,
    val path: String = ""
)

object SmbUrlParser {
    /**
     * Parses `smb://192.168.1.10/Movies/Anime/ep1.mkv` or `//192.168.1.10/Movies` into structured SmbTarget.
     */
    fun parse(rawUrl: String): SmbTarget? {
        val cleaned = rawUrl.trim()
            .removePrefix("smb://")
            .removePrefix("SMB://")
            .removePrefix("//")
            .replace('\\', '/')
            .trimStart('/')
        if (cleaned.isBlank()) return null

        val parts = cleaned.split('/').filter { it.isNotBlank() }
        if (parts.size < 2) return null

        val hostPort = parts[0]
        val host = hostPort.substringBefore(':')
        val port = hostPort.substringAfter(':', "445").toIntOrNull() ?: 445
        val share = parts[1]
        val path = parts.drop(2).joinToString("\\")
        return SmbTarget(host = host, port = port, share = share, path = path)
    }

    fun buildUrl(host: String, port: Int, share: String, path: String): String {
        val portSuffix = if (port != 445) ":$port" else ""
        val normPath = path.replace('\\', '/').trim('/')
        return if (normPath.isBlank()) "smb://$host$portSuffix/$share"
        else "smb://$host$portSuffix/$share/$normPath"
    }
}

/**
 * Thread-safe SMBv2/v3 Connection & DiskShare Pool:
 * Reuses active SMB TCP connections & authenticated sessions across rapid Media3 seeks
 * so scrubbing 4K NAS MKVs feels instant, with automatic stale-handle eviction (45s TTL).
 */
object SmbConnectionPool {
    private const val IDLE_TTL_MS = 180_000L

    data class PoolKey(
        val host: String,
        val port: Int,
        val share: String,
        val username: String
    )

    data class PooledShare(
        val key: PoolKey,
        val client: SMBClient,
        val connection: Connection,
        val session: Session,
        val diskShare: DiskShare,
        @Volatile var lastUsedMs: Long = System.currentTimeMillis(),
        val activeReaders: AtomicInteger = AtomicInteger(0)
    ) {
        fun touch() {
            lastUsedMs = System.currentTimeMillis()
        }

        fun isAlive(): Boolean = runCatching {
            connection.isConnected && diskShare.isConnected
        }.getOrDefault(false)

        fun closeQuietly() {
            runCatching { diskShare.close() }
            runCatching { session.close() }
            runCatching { connection.close() }
            runCatching { client.close() }
        }
    }

    private val pool = ConcurrentHashMap<PoolKey, PooledShare>()
    private val poolLock = Any()

    fun acquireShare(target: SmbTarget, username: String, password: String): PooledShare {
        val now = System.currentTimeMillis()
        evictExpired(now)
        val key = PoolKey(target.host, target.port, target.share, username)

        synchronized(poolLock) {
            val existing = pool[key]
            if (existing != null && existing.isAlive()) {
                existing.lastUsedMs = now
                return existing
            } else if (existing != null) {
                pool.remove(key)
                existing.closeQuietly()
            }

            val cfg = SmbConfig.builder()
                .withTimeout(15, TimeUnit.SECONDS)
                .withSoTimeout(25, TimeUnit.SECONDS)
                .build()
            val client = SMBClient(cfg)
            try {
                val conn = client.connect(target.host, target.port)
                val sess = conn.authenticate(SmbClientManager.buildAuth(username, password))
                val disk = sess.connectShare(target.share) as? DiskShare
                    ?: error("Share '${target.share}' is not a readable SMB folder")
                val entry = PooledShare(key, client, conn, sess, disk, now)
                pool[key] = entry
                return entry
            } catch (e: Exception) {
                runCatching { client.close() }
                throw e
            }
        }
    }

    fun invalidate(target: SmbTarget, username: String) {
        val key = PoolKey(target.host, target.port, target.share, username)
        synchronized(poolLock) {
            pool.remove(key)?.closeQuietly()
        }
    }

    private fun evictExpired(nowMs: Long) {
        val expired = pool.values.filter {
            it.activeReaders.get() <= 0 && (nowMs - it.lastUsedMs > IDLE_TTL_MS || !it.isAlive())
        }
        if (expired.isEmpty()) return
        synchronized(poolLock) {
            expired.forEach { entry ->
                if (entry.activeReaders.get() <= 0 && pool.remove(entry.key, entry)) {
                    entry.closeQuietly()
                }
            }
        }
    }
}

/**
 * Real SMBv2 / SMBv3 LAN Client powered by SMBJ for browsing Windows PCs, Synology, TrueNAS, & Samba NAS shares.
 */
object SmbClientManager {

    internal fun buildAuth(username: String, password: String): AuthenticationContext {
        if (username.isBlank()) return AuthenticationContext.anonymous()
        val domain = if (username.contains("\\")) username.substringBefore("\\") else ""
        val user = if (username.contains("\\")) username.substringAfter("\\") else username
        return AuthenticationContext(user, password.toCharArray(), domain)
    }

    suspend fun listDirectory(
        smbUrl: String,
        username: String = "",
        password: String = ""
    ): Result<List<WebDavEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val target = SmbUrlParser.parse(smbUrl)
                ?: error("Use format smb://HOST/SHARE (e.g. smb://192.168.1.50/Movies)")
            val list = runCatching {
                val pooled = SmbConnectionPool.acquireShare(target, username, password)
                pooled.diskShare.list(target.path)
            }.getOrElse {
                SmbConnectionPool.invalidate(target, username)
                SmbConnectionPool.acquireShare(target, username, password).diskShare.list(target.path)
            }
            list.mapNotNull { info ->
                val name = info.fileName
                if (name == "." || name == ".." || name.isBlank()) return@mapNotNull null
                val isDir = (info.fileAttributes and FileAttributes.FILE_ATTRIBUTE_DIRECTORY.value) != 0L
                val childPath = if (target.path.isBlank()) name else "${target.path}\\$name"
                val fullUrl = SmbUrlParser.buildUrl(target.host, target.port, target.share, childPath)
                WebDavEntry(
                    name = name,
                    href = childPath,
                    fullUrl = fullUrl,
                    isDirectory = isDir,
                    sizeBytes = if (isDir) 0L else info.endOfFile,
                    mimeType = if (isDir) "inode/directory" else guessMime(name)
                )
            }.sortedWith(compareByDescending<WebDavEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
        }
    }

    suspend fun downloadFile(
        context: Context,
        smbUrl: String,
        fileName: String,
        username: String = "",
        password: String = "",
        onProgress: (Float) -> Unit = {}
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val target = SmbUrlParser.parse(smbUrl) ?: error("Invalid SMB URL")
            val pooled = SmbConnectionPool.acquireShare(target, username, password)
            val smbFile = pooled.diskShare.openFile(
                target.path,
                EnumSet.of(AccessMask.GENERIC_READ),
                null,
                SMB2ShareAccess.ALL,
                SMB2CreateDisposition.FILE_OPEN,
                null
            )
            smbFile.use { remote ->
                val totalBytes = remote.fileInformation.standardInformation.endOfFile
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, guessMime(fileName))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/NamiPlayer")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                }
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else MediaStore.Video.Media.EXTERNAL_CONTENT_URI

                val destUri = context.contentResolver.insert(collection, values)
                    ?: error("Cannot allocate destination in Downloads")

                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    remote.inputStream.use { input ->
                        val buf = ByteArray(128 * 1024)
                        var copied = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n <= 0) break
                            out.write(buf, 0, n)
                            copied += n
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

    private fun guessMime(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "mkv" -> "video/x-matroska"
        "mp4", "m4v" -> "video/mp4"
        "webm" -> "video/webm"
        "avi" -> "video/x-msvideo"
        "mov" -> "video/quicktime"
        "flac" -> "audio/flac"
        "mp3" -> "audio/mpeg"
        "wav" -> "audio/wav"
        else -> "application/octet-stream"
    }
}
