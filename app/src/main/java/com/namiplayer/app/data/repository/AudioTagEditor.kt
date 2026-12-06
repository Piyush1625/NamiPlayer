package com.namiplayer.app.data.repository

import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import com.namiplayer.app.data.local.AudioMetadataOverrideDao
import com.namiplayer.app.data.local.AudioMetadataOverrideEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class AudioTagEditRequest(
    val audioUri: Uri,
    val filePath: String,
    val title: String,
    val artist: String,
    val album: String,
    val year: Int = 0,
    val coverArtUri: Uri? = null
)

/**
 * Zero-bloat Pure-Kotlin Audio Tag & Cover-Art Editor:
 * - Directly rewrites MP3 ID3v2.3 tags (TIT2, TPE1, TALB, TYER, APIC cover art) in-place safely!
 * - Directly rewrites FLAC VORBIS_COMMENT metadata blocks while preserving 100% lossless audio frames!
 * - Always saves an instant Room override + triggers Android MediaScanner so edits reflect IMMEDIATELY
 *   across Android 11–15 even on scoped storage / read-only URIs.
 */
class AudioTagEditor(
    private val context: Context,
    private val overrideDao: AudioMetadataOverrideDao
) {
    private val coverCacheDir: File
        get() = File(context.filesDir, "custom_covers").apply { if (!exists()) mkdirs() }

    suspend fun saveTags(req: AudioTagEditRequest): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            var coverBytes: ByteArray? = null
            var savedCoverPath: String? = null

            if (req.coverArtUri != null) {
                coverBytes = context.contentResolver.openInputStream(req.coverArtUri)?.use { it.readBytes() }
                if (coverBytes != null && coverBytes.isNotEmpty()) {
                    val coverFile = File(coverCacheDir, "cover_${req.audioUri.toString().hashCode().toUInt()}.jpg")
                    coverFile.writeBytes(coverBytes)
                    savedCoverPath = coverFile.absolutePath
                }
            }

            // 1. Always persist instant local override in Room
            val existing = overrideDao.getByUri(req.audioUri.toString())
            overrideDao.upsert(
                AudioMetadataOverrideEntity(
                    audioUri = req.audioUri.toString(),
                    title = req.title.trim(),
                    artist = req.artist.trim(),
                    album = req.album.trim(),
                    year = req.year,
                    customArtPath = savedCoverPath ?: existing?.customArtPath,
                    updatedAt = System.currentTimeMillis()
                )
            )

            // 2. Directly write embedded file tags when writable on disk (MP3 ID3v2.3 or FLAC VorbisComment)
            var wroteToDisk = false
            val file = req.filePath.takeIf { it.isNotBlank() }?.let { File(it) }
            if (file != null && file.exists() && file.canWrite()) {
                val ext = file.extension.lowercase()
                wroteToDisk = when (ext) {
                    "mp3" -> runCatching {
                        Mp3Id3v2Writer.writeId3v23(file, req.title, req.artist, req.album, req.year, coverBytes)
                        true
                    }.getOrDefault(false)
                    "flac" -> runCatching {
                        FlacVorbisWriter.writeVorbisComments(file, req.title, req.artist, req.album, req.year)
                        true
                    }.getOrDefault(false)
                    else -> false
                }
                if (wroteToDisk) {
                    runCatching {
                        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
                    }
                }
            }
            wroteToDisk
        }
    }
}

object Mp3Id3v2Writer {
    fun buildId3v23Header(
        title: String,
        artist: String,
        album: String,
        year: Int,
        coverJpegBytes: ByteArray? = null
    ): ByteArray {
        val frames = ByteArrayOutputStream()
        fun addTextFrame(frameId: String, value: String) {
            if (value.isBlank()) return
            val utf16 = value.toByteArray(Charsets.UTF_16)
            val payloadSize = 1 + utf16.size
            frames.write(frameId.toByteArray(Charsets.US_ASCII))
            frames.write(intToBigEndian4(payloadSize))
            frames.write(byteArrayOf(0, 0)) // flags
            frames.write(1) // encoding = UTF-16 with BOM (ID3v2.3 standard)
            frames.write(utf16)
        }

        addTextFrame("TIT2", title)
        addTextFrame("TPE1", artist)
        addTextFrame("TALB", album)
        if (year > 1900) addTextFrame("TYER", year.toString())

        if (coverJpegBytes != null && coverJpegBytes.isNotEmpty()) {
            val mime = "image/jpeg".toByteArray(Charsets.US_ASCII)
            val payloadSize = 1 + mime.size + 1 + 1 + 1 + coverJpegBytes.size
            frames.write("APIC".toByteArray(Charsets.US_ASCII))
            frames.write(intToBigEndian4(payloadSize))
            frames.write(byteArrayOf(0, 0))
            frames.write(0) // ISO-8859-1
            frames.write(mime)
            frames.write(0) // null terminator
            frames.write(3) // Front Cover picture type
            frames.write(0) // empty description null terminator
            frames.write(coverJpegBytes)
        }

        val frameBytes = frames.toByteArray()
        val out = ByteArrayOutputStream(10 + frameBytes.size)
        out.write("ID3".toByteArray(Charsets.US_ASCII))
        out.write(byteArrayOf(3, 0, 0)) // v2.3.0, flags = 0
        out.write(encodeSyncSafeInt(frameBytes.size))
        out.write(frameBytes)
        return out.toByteArray()
    }

    fun writeId3v23(
        file: File,
        title: String,
        artist: String,
        album: String,
        year: Int,
        coverJpegBytes: ByteArray?
    ) {
        val existingHeaderSize = detectExistingId3v2Size(file)
        val newTag = buildId3v23Header(title, artist, album, year, coverJpegBytes)
        val temp = File(file.parentFile, "${file.name}.nami_tmp")

        FileOutputStream(temp).use { out ->
            out.write(newTag)
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(existingHeaderSize)
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = raf.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                }
            }
        }
        if (!temp.renameTo(file)) {
            temp.copyTo(file, overwrite = true)
            temp.delete()
        }
    }

    internal fun detectExistingId3v2Size(file: File): Long {
        if (file.length() < 10) return 0L
        RandomAccessFile(file, "r").use { raf ->
            val hdr = ByteArray(10)
            raf.readFully(hdr)
            if (hdr[0] == 'I'.code.toByte() && hdr[1] == 'D'.code.toByte() && hdr[2] == '3'.code.toByte()) {
                val size = ((hdr[6].toInt() and 0x7F) shl 21) or
                    ((hdr[7].toInt() and 0x7F) shl 14) or
                    ((hdr[8].toInt() and 0x7F) shl 7) or
                    (hdr[9].toInt() and 0x7F)
                return (10L + size).coerceAtMost(file.length())
            }
        }
        return 0L
    }

    private fun intToBigEndian4(v: Int): ByteArray = byteArrayOf(
        ((v ushr 24) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        (v and 0xFF).toByte()
    )

    private fun encodeSyncSafeInt(v: Int): ByteArray = byteArrayOf(
        ((v ushr 21) and 0x7F).toByte(),
        ((v ushr 14) and 0x7F).toByte(),
        ((v ushr 7) and 0x7F).toByte(),
        (v and 0x7F).toByte()
    )
}

object FlacVorbisWriter {
    fun buildVorbisCommentBlock(title: String, artist: String, album: String, year: Int): ByteArray {
        val vendor = "NamiPlayer 4.0".toByteArray(Charsets.UTF_8)
        val comments = buildList {
            if (title.isNotBlank()) add("TITLE=$title")
            if (artist.isNotBlank()) add("ARTIST=$artist")
            if (album.isNotBlank()) add("ALBUM=$album")
            if (year > 1900) add("DATE=$year")
        }
        val out = ByteArrayOutputStream()
        fun writeLE32(v: Int) {
            val bb = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v)
            out.write(bb.array())
        }
        writeLE32(vendor.size)
        out.write(vendor)
        writeLE32(comments.size)
        for (c in comments) {
            val bytes = c.toByteArray(Charsets.UTF_8)
            writeLE32(bytes.size)
            out.write(bytes)
        }
        return out.toByteArray()
    }

    fun writeVorbisComments(file: File, title: String, artist: String, album: String, year: Int) {
        val blocks = mutableListOf<Pair<Int, ByteArray>>()
        var audioStartOffset = 0L

        RandomAccessFile(file, "r").use { raf ->
            val magic = ByteArray(4)
            raf.readFully(magic)
            require(String(magic, Charsets.US_ASCII) == "fLaC") { "Not a FLAC file" }

            var isLast = false
            while (!isLast) {
                val hdr = ByteArray(4)
                raf.readFully(hdr)
                isLast = (hdr[0].toInt() and 0x80) != 0
                val blockType = hdr[0].toInt() and 0x7F
                val len = ((hdr[1].toInt() and 0xFF) shl 16) or
                    ((hdr[2].toInt() and 0xFF) shl 8) or
                    (hdr[3].toInt() and 0xFF)
                val payload = ByteArray(len)
                raf.readFully(payload)
                if (blockType != 4) { // Replace existing VORBIS_COMMENT (type 4)
                    blocks.add(blockType to payload)
                }
            }
            audioStartOffset = raf.filePointer
        }

        val vorbisPayload = buildVorbisCommentBlock(title, artist, album, year)
        blocks.add(4 to vorbisPayload)

        val temp = File(file.parentFile, "${file.name}.nami_tmp")
        FileOutputStream(temp).use { out ->
            out.write("fLaC".toByteArray(Charsets.US_ASCII))
            blocks.forEachIndexed { idx, (type, payload) ->
                val isLast = idx == blocks.lastIndex
                val firstByte = (type and 0x7F) or (if (isLast) 0x80 else 0)
                val len = payload.size
                out.write(firstByte)
                out.write((len ushr 16) and 0xFF)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
                out.write(payload)
            }
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(audioStartOffset)
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = raf.read(buf)
                    if (n <= 0) break
                    out.write(buf, 0, n)
                }
            }
        }
        if (!temp.renameTo(file)) {
            temp.copyTo(file, overwrite = true)
            temp.delete()
        }
    }
}
