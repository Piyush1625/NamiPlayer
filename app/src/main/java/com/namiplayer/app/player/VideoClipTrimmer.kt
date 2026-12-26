package com.namiplayer.app.player

import android.content.ContentValues
import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

/**
 * Lossless fast video clip cutter powered by native Android MediaExtractor + MediaMuxer
 * (saves trimmed clips directly into Movies/NamiPlayer/Clips/).
 */
object VideoClipTrimmer {
    suspend fun trimClip(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        startMs: Long,
        endMs: Long
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(endMs > startMs + 500L) { "Clip must be at least 0.5 seconds long" }
            val startUs = startMs * 1000L
            val endUs = endMs * 1000L

            val safeBase = baseTitle.substringBeforeLast('.')
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .take(40)
                .ifBlank { "NamiClip" }
            val outName = "${safeBase}_clip_${System.currentTimeMillis() % 100000}.mp4"
            val tempFile = File(context.cacheDir, outName)

            val extractor = MediaExtractor()
            var muxer: MediaMuxer? = null
            var muxerStarted = false
            try {
                extractor.setDataSource(context, sourceUri, null)

                val m = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                muxer = m
                val trackIndexMap = mutableMapOf<Int, Int>()
                var maxBufSize = 256 * 1024

                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                    if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                        extractor.selectTrack(i)
                        val dstTrack = runCatching { m.addTrack(fmt) }.getOrDefault(-1)
                        if (dstTrack >= 0) {
                            trackIndexMap[i] = dstTrack
                            if (fmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                                maxBufSize = maxOf(maxBufSize, fmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                            }
                        }
                    }
                }

                require(trackIndexMap.isNotEmpty()) { "Unsupported container codecs for lossless MP4 remux" }

                m.start()
                muxerStarted = true
                val buffer = ByteBuffer.allocate(maxBufSize.coerceAtMost(2 * 1024 * 1024))
                val bufferInfo = MediaCodec.BufferInfo()

                extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                var firstSampleUs = -1L

                while (true) {
                    bufferInfo.offset = 0
                    bufferInfo.size = extractor.readSampleData(buffer, 0)
                    if (bufferInfo.size < 0) break

                    val sampleTimeUs = extractor.sampleTime
                    if (sampleTimeUs > endUs) break

                    val srcTrack = extractor.sampleTrackIndex
                    val dstTrack = trackIndexMap[srcTrack]
                    if (dstTrack != null && sampleTimeUs >= startUs) {
                        if (firstSampleUs < 0L) firstSampleUs = sampleTimeUs
                        bufferInfo.presentationTimeUs = (sampleTimeUs - firstSampleUs).coerceAtLeast(0L)
                        bufferInfo.flags = extractor.sampleFlags
                        m.writeSampleData(dstTrack, buffer, bufferInfo)
                    }
                    extractor.advance()
                }
            } finally {
                if (muxerStarted) runCatching { muxer?.stop() }
                runCatching { muxer?.release() }
                runCatching { extractor.release() }
            }

            try {
                // Publish cleanly to Movies/NamiPlayer/Clips
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, outName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/NamiPlayer/Clips")
                        put(MediaStore.Video.Media.IS_PENDING, 1)
                    }
                }
                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
                val destUri = context.contentResolver.insert(collection, values)
                    ?: error("Could not save clip into Movies/NamiPlayer/Clips")

                context.contentResolver.openOutputStream(destUri)?.use { out ->
                    tempFile.inputStream().use { input -> input.copyTo(out, 64 * 1024) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                    context.contentResolver.update(destUri, done, null, null)
                }
            } finally {
                tempFile.delete()
            }
            outName
        }
    }
}
