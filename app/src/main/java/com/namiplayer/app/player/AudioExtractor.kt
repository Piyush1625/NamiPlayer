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
 * Lossless Video-to-Audio Extractor powered by native Android MediaExtractor + MediaMuxer.
 * Copies the video's embedded audio track bit-for-bit (zero re-encoding!) directly into
 * Music/NamiPlayer/ so it appears immediately inside the Nami Music tab.
 */
object AudioExtractor {

    suspend fun extractAudioFromVideo(
        context: Context,
        sourceUri: Uri,
        baseTitle: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeBase = baseTitle.substringBeforeLast('.')
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .take(48)
                .ifBlank { "NamiAudio" }

            val extractor = MediaExtractor()
            extractor.setDataSource(context, sourceUri, null)

            var audioTrackIdx = -1
            var audioFormat: MediaFormat? = null
            var audioMime = ""
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    audioFormat = fmt
                    audioMime = mime
                    break
                }
            }

            if (audioTrackIdx < 0 || audioFormat == null) {
                extractor.release()
                error("No audio track found in this video")
            }

            extractor.selectTrack(audioTrackIdx)

            // Determine optimal lossless output container (MP4/M4A for AAC/MP3/ALAC, WebM/OGG for Opus/Vorbis)
            val isOpusOrVorbis = audioMime.contains("opus", true) || audioMime.contains("vorbis", true)
            val muxerFormat = if (isOpusOrVorbis && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG
            } else {
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            }
            val outExt = if (isOpusOrVorbis && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) "ogg" else "m4a"
            val outMime = if (outExt == "ogg") "audio/ogg" else "audio/mp4"
            val outName = "${safeBase}_${System.currentTimeMillis() % 10000}.$outExt"
            val tempFile = File(context.cacheDir, outName)

            val muxer = MediaMuxer(tempFile.absolutePath, muxerFormat)
            val dstTrack = runCatching { muxer.addTrack(audioFormat) }.getOrElse {
                muxer.release()
                extractor.release()
                tempFile.delete()
                error("Audio codec ($audioMime) cannot be losslessly remuxed into .$outExt")
            }

            val maxBufSize = if (audioFormat.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                audioFormat.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE).coerceIn(64 * 1024, 1024 * 1024)
            } else 256 * 1024

            val buffer = ByteBuffer.allocate(maxBufSize)
            val info = MediaCodec.BufferInfo()

            muxer.start()
            while (true) {
                info.offset = 0
                info.size = extractor.readSampleData(buffer, 0)
                if (info.size < 0) break
                info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                info.flags = extractor.sampleFlags
                muxer.writeSampleData(dstTrack, buffer, info)
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            extractor.release()

            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, outName)
                put(MediaStore.Audio.Media.TITLE, baseTitle.substringBeforeLast('.'))
                put(MediaStore.Audio.Media.ARTIST, "NamiPlayer Extracted Audio")
                put(MediaStore.Audio.Media.MIME_TYPE, outMime)
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/NamiPlayer")
                    put(MediaStore.Audio.Media.IS_PENDING, 1)
                }
            }

            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val destUri = context.contentResolver.insert(collection, values)
                ?: error("Could not save audio to Music/NamiPlayer")

            context.contentResolver.openOutputStream(destUri)?.use { out ->
                tempFile.inputStream().use { input -> input.copyTo(out, 64 * 1024) }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
                context.contentResolver.update(destUri, done, null, null)
            }

            tempFile.delete()
            outName
        }
    }
}
