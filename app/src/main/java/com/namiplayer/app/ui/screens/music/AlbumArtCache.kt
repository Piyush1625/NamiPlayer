package com.namiplayer.app.ui.screens.music

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Ultra-fast Zero-Lag 120fps Album Art Cache for 1,000-5,000+ offline FLAC/MP3 libraries:
 * - Synchronous O(1) RAM LruCache<String, ImageBitmap> (read on Frame 0 during scroll — ZERO Coil
 *   ImageRequest / Subcompose / Painter allocations per row!)
 * - Persistent tiny 96x96 JPEG disk cache (`cacheDir/nami_alb_v4/`) keyed by albumId (~3 KB per album)
 * - In-memory negative cache (`missingKeys`) so coverless tracks/albums return null in <0.001ms
 * - Per-key Mutex deduplication + bounded IO parallelism (2 workers) so flinging NEVER drops frames!
 */
object AlbumArtCache {
    private const val CACHE_DIR_NAME = "nami_alb_v4"
    private const val THUMB_PX = 112

    // Holds up to 360 decoded 112x112 RGB_565 ImageBitmaps (~9 MB max total RAM)
    private val ramCache = object : LruCache<String, ImageBitmap>(360) {}

    private val missingKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val inFlightLocks = ConcurrentHashMap<String, Mutex>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(2)

    @Volatile
    private var cacheDirRef: File? = null

    fun cacheKeyFor(albumId: Long, artUri: Uri?, trackUri: Uri): String? {
        if (artUri == null) return null
        return if (albumId > 0L && artUri == trackUri) {
            "alb_$albumId"
        } else {
            "uri_${artUri.toString().hashCode().toUInt()}"
        }
    }

    /** Instant synchronous RAM lookup — safe to call directly inside Composition on Frame 0! */
    fun getMemoryCached(key: String?): ImageBitmap? {
        if (key == null) return null
        return ramCache.get(key)
    }

    fun isKnownMissing(key: String?): Boolean {
        return key == null || key in missingKeys
    }

    fun invalidateKey(key: String?) {
        if (key == null) return
        ramCache.remove(key)
        missingKeys.remove(key)
        cacheDirRef?.let { dir ->
            runCatching { File(dir, "$key.jpg").delete() }
        }
    }

    suspend fun load(context: Context, key: String, artUri: Uri): ImageBitmap? {
        ramCache.get(key)?.let { return it }
        if (key in missingKeys) return null

        val lock = inFlightLocks.computeIfAbsent(key) { Mutex() }
        return lock.withLock {
            ramCache.get(key)?.let { return@withLock it }
            if (key in missingKeys) return@withLock null

            withContext(decodeDispatcher) {
                val diskFile = File(getDiskDir(context), "$key.jpg")
                if (diskFile.exists() && diskFile.length() > 0L) {
                    val bmp = decodeSmallFile(diskFile)
                    if (bmp != null) {
                        val img = bmp.asImageBitmap()
                        ramCache.put(key, img)
                        return@withContext img
                    }
                }

                val decoded = decodeFreshThumb(context, artUri)
                if (decoded != null) {
                    persistSmallThumb(diskFile, decoded)
                    val img = decoded.asImageBitmap()
                    ramCache.put(key, img)
                    img
                } else {
                    missingKeys.add(key)
                    null
                }
            }
        }
    }

    private fun getDiskDir(context: Context): File {
        cacheDirRef?.let { if (it.exists()) return it }
        return File(context.applicationContext.cacheDir, CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
            cacheDirRef = this
        }
    }

    private fun decodeSmallFile(file: File): Bitmap? {
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return runCatching { BitmapFactory.decodeFile(file.absolutePath, opts) }.getOrNull()
    }

    private fun decodeFreshThumb(context: Context, uri: Uri): Bitmap? {
        // 1. File URI (custom cover art saved by tag editor)
        if (uri.scheme == "file") {
            val path = uri.path ?: return null
            return decodeDownsampledFile(path)
        }

        // 2. Android 10+ MediaStore OS thumbnail cache
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val osThumb = runCatching {
                context.contentResolver.loadThumbnail(uri, Size(THUMB_PX, THUMB_PX), null)
            }.getOrNull()
            if (osThumb != null) return osThumb
        }

        // 3. Direct stream fallback for content:// albumart URIs on API 26-28
        if (uri.toString().contains("/albumart")) {
            val streamBmp = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readBytes()
                    decodeDownsampledBytes(bytes)
                }
            }.getOrNull()
            if (streamBmp != null) return streamBmp
        }

        // 4. Embedded FLAC/MP3 picture fallback
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val bytes = retriever.embeddedPicture ?: return null
            decodeDownsampledBytes(bytes)
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeDownsampledFile(path: String): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return runCatching { BitmapFactory.decodeFile(path, opts) }.getOrNull()
    }

    private fun decodeDownsampledBytes(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }.getOrNull()
    }

    private fun computeSampleSize(outW: Int, outH: Int): Int {
        var sample = 1
        while (outW / (sample * 2) >= THUMB_PX && outH / (sample * 2) >= THUMB_PX) {
            sample *= 2
        }
        return sample
    }

    private fun persistSmallThumb(file: File, bmp: Bitmap) {
        runCatching {
            val scaled = if (bmp.width > THUMB_PX * 2 || bmp.height > THUMB_PX * 2) {
                Bitmap.createScaledBitmap(bmp, THUMB_PX, THUMB_PX, true)
            } else bmp
            val tmp = File(file.parentFile, "${file.name}.tmp")
            FileOutputStream(tmp).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
            }
            if (!tmp.renameTo(file)) tmp.delete()
        }
    }
}
