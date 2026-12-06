package com.namiplayer.app.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.OutputStream

/**
 * Pure-Kotlin Animated GIF89a Encoder + Video-to-GIF exporter for Nami Clip Studio.
 * Uses a fast 256-color RGB 6x7x6 perceptual palette + variable-width LZW compression
 * so zero native binaries or external libraries are needed.
 */
object GifEncoder {

    private val PALETTE_RGB: ByteArray by lazy {
        // 6 R x 7 G x 6 B = 252 perceptual colors + 4 neutral greys = 256-color table
        val table = ByteArray(256 * 3)
        var idx = 0
        for (r in 0 until 6) {
            for (g in 0 until 7) {
                for (b in 0 until 6) {
                    table[idx++] = (r * 51).toByte()
                    table[idx++] = ((g * 255) / 6).toByte()
                    table[idx++] = (b * 51).toByte()
                }
            }
        }
        val greys = intArrayOf(32, 96, 160, 224)
        for (v in greys) {
            table[idx++] = v.toByte()
            table[idx++] = v.toByte()
            table[idx++] = v.toByte()
        }
        table
    }

    internal fun quantizeRgbToIndex(argb: Int): Int {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        val ri = (r * 5 + 127) / 255
        val gi = (g * 6 + 127) / 255
        val bi = (b * 5 + 127) / 255
        return (ri * 42 + gi * 6 + bi).coerceIn(0, 251)
    }

    /**
     * Encodes a list of indexed frames (each ByteArray of length width * height) into a valid GIF89a stream.
     */
    fun encodeFrames(
        width: Int,
        height: Int,
        indexedFrames: List<ByteArray>,
        delayCentiseconds: Int,
        out: OutputStream
    ) {
        // GIF89a Header
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        // Logical Screen Descriptor
        writeShortLE(out, width)
        writeShortLE(out, height)
        out.write(0xF7) // Global Color Table flag (1), color res (7), sort (0), size (7 -> 256 colors)
        out.write(0x00) // Background color index
        out.write(0x00) // Pixel aspect ratio
        // Global Color Table (768 bytes)
        out.write(PALETTE_RGB)

        // NETSCAPE 2.0 Application Extension for infinite looping
        out.write(byteArrayOf(0x21, 0xFF.toByte(), 0x0B))
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(0x03, 0x01, 0x00, 0x00, 0x00))

        for (frame in indexedFrames) {
            // Graphic Control Extension
            out.write(byteArrayOf(0x21, 0xF9.toByte(), 0x04, 0x04))
            writeShortLE(out, delayCentiseconds.coerceIn(2, 100))
            out.write(0x00) // Transparent color index (unused)
            out.write(0x00) // Block terminator

            // Image Descriptor
            out.write(0x2C)
            writeShortLE(out, 0)
            writeShortLE(out, 0)
            writeShortLE(out, width)
            writeShortLE(out, height)
            out.write(0x00) // No local color table

            // LZW Compressed Image Data (min code size = 8)
            out.write(0x08)
            val lzwBytes = lzwCompress(frame)
            var offset = 0
            while (offset < lzwBytes.size) {
                val chunk = minOf(255, lzwBytes.size - offset)
                out.write(chunk)
                out.write(lzwBytes, offset, chunk)
                offset += chunk
            }
            out.write(0x00) // Block terminator
        }

        out.write(0x3B) // GIF Trailer
        out.flush()
    }

    internal fun lzwCompress(pixels: ByteArray): ByteArray {
        val clearCode = 256
        val eoiCode = 257
        val out = ByteArrayOutputStream(pixels.size / 2 + 64)

        var codeSize = 9
        var nextCode = 258
        var bitBuf = 0
        var bitCount = 0

        fun emit(code: Int) {
            bitBuf = bitBuf or (code shl bitCount)
            bitCount += codeSize
            while (bitCount >= 8) {
                out.write(bitBuf and 0xFF)
                bitBuf = bitBuf ushr 8
                bitCount -= 8
            }
        }

        // Fast flat hash table: key = (prefix << 8) | pixel
        val tableSize = 8192
        val keys = IntArray(tableSize) { -1 }
        val values = IntArray(tableSize)

        fun resetTable() {
            keys.fill(-1)
            nextCode = 258
            codeSize = 9
        }

        emit(clearCode)
        if (pixels.isEmpty()) {
            emit(eoiCode)
            if (bitCount > 0) out.write(bitBuf and 0xFF)
            return out.toByteArray()
        }

        var prefix = pixels[0].toInt() and 0xFF
        for (i in 1 until pixels.size) {
            val k = pixels[i].toInt() and 0xFF
            val composite = (prefix shl 8) or k
            var slot = ((composite * 2654435761L).toInt() ushr 19) and (tableSize - 1)
            var foundCode = -1
            while (keys[slot] != -1) {
                if (keys[slot] == composite) {
                    foundCode = values[slot]
                    break
                }
                slot = (slot + 1) and (tableSize - 1)
            }
            if (foundCode >= 0) {
                prefix = foundCode
            } else {
                emit(prefix)
                if (nextCode < 4096) {
                    keys[slot] = composite
                    values[slot] = nextCode++
                    if (nextCode > (1 shl codeSize) && codeSize < 12) {
                        codeSize++
                    }
                } else {
                    emit(clearCode)
                    resetTable()
                }
                prefix = k
            }
        }

        emit(prefix)
        emit(eoiCode)
        if (bitCount > 0) {
            out.write(bitBuf and 0xFF)
        }
        return out.toByteArray()
    }

    private fun writeShortLE(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    suspend fun exportVideoToGif(
        context: Context,
        sourceUri: Uri,
        baseTitle: String,
        startMs: Long,
        endMs: Long,
        fps: Int = 10,
        targetWidth: Int = 360
    ): Result<Pair<Uri, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val clampedEnd = endMs.coerceAtMost(startMs + 15_000L) // Cap GIF length at 15s for fast, shareable size
            require(clampedEnd > startMs + 400L) { "GIF clip must be at least 0.5 seconds" }
            val safeFps = fps.coerceIn(5, 15)
            val stepMs = (1000L / safeFps).coerceAtLeast(66L)
            val delayCs = (100 / safeFps).coerceIn(6, 20)

            val mmr = MediaMetadataRetriever()
            mmr.setDataSource(context, sourceUri)

            val frames = mutableListOf<ByteArray>()
            var outW = 0
            var outH = 0
            var tsMs = startMs
            var pixels = IntArray(0)

            while (tsMs <= clampedEnd && frames.size < 160) {
                val raw = mmr.getFrameAtTime(tsMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (raw != null) {
                    if (outW == 0) {
                        val aspect = raw.height.toFloat() / raw.width.coerceAtLeast(1).toFloat()
                        outW = targetWidth.coerceAtMost(raw.width).coerceAtLeast(120)
                        outH = (outW * aspect).toInt().coerceIn(80, 480)
                        pixels = IntArray(outW * outH)
                    }
                    val scaled = if (raw.width != outW || raw.height != outH) {
                        Bitmap.createScaledBitmap(raw, outW, outH, true).also { raw.recycle() }
                    } else raw

                    scaled.getPixels(pixels, 0, outW, 0, 0, outW, outH)
                    scaled.recycle()

                    val indexed = ByteArray(outW * outH)
                    for (p in pixels.indices) {
                        indexed[p] = quantizeRgbToIndex(pixels[p]).toByte()
                    }
                    frames.add(indexed)
                }
                tsMs += stepMs
            }
            mmr.release()

            require(frames.isNotEmpty() && outW > 0 && outH > 0) { "Could not decode frames for GIF export" }

            val safeBase = baseTitle.substringBeforeLast('.')
                .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                .take(36)
                .ifBlank { "NamiClip" }
            val outName = "${safeBase}_${System.currentTimeMillis() % 100000}.gif"

            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, outName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NamiPlayer/GIFs")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val destUri = context.contentResolver.insert(collection, values)
                ?: error("Could not save GIF to Pictures/NamiPlayer/GIFs")

            context.contentResolver.openOutputStream(destUri)?.use { out ->
                encodeFrames(outW, outH, frames, delayCs, out)
            } ?: error("Failed to open GIF output stream")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                context.contentResolver.update(destUri, done, null, null)
            }
            destUri to outName
        }
    }
}
