package com.namiplayer.app.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Fully off-main-thread LRU-cached seekbar thumbnail preview extractor.
 * Lazily initializes MediaMetadataRetriever on Dispatchers.IO only when the user begins scrubbing
 * so opening large 10-bit HEVC / 4K MKV files never stalls playback startup.
 */
class ThumbnailExtractor(private val context: Context) {
    private val cache = LruCache<String, Bitmap>(20)
    private val mutex = Mutex()

    @Volatile
    private var targetUri: Uri? = null
    private var preparedUri: Uri? = null
    private var retriever: MediaMetadataRetriever? = null

    fun setMediaUri(uri: Uri) {
        if (targetUri == uri) return
        targetUri = uri
    }

    suspend fun getFrameAt(positionMs: Long): Bitmap? = withContext(Dispatchers.IO) {
        val uri = targetUri ?: return@withContext null
        val scheme = uri.scheme?.lowercase()
        if (scheme != "content" && scheme != "file") return@withContext null

        val bucketSec = (positionMs / 2000L) * 2L
        val key = "${uri}_$bucketSec"
        cache.get(key)?.let { return@withContext it }

        mutex.withLock {
            if (preparedUri != uri) {
                runCatching { retriever?.release() }
                retriever = runCatching {
                    MediaMetadataRetriever().apply { setDataSource(context, uri) }
                }.getOrNull()
                preparedUri = uri
                cache.evictAll()
            }

            val mmr = retriever ?: return@withLock null
            val frame = runCatching {
                val raw = mmr.getFrameAtTime(
                    bucketSec * 1_000_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: return@runCatching null
                val targetW = 224
                val targetH = ((raw.height.toFloat() / raw.width.coerceAtLeast(1)) * targetW)
                    .toInt()
                    .coerceIn(90, 180)
                val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
                if (scaled != raw) raw.recycle()
                scaled
            }.getOrNull()

            if (frame != null) {
                cache.put(key, frame)
            }
            frame
        }
    }

    fun release() {
        targetUri = null
        preparedUri = null
        runCatching { retriever?.release() }
        retriever = null
        cache.evictAll()
    }
}
