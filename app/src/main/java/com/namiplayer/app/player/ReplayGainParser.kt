package com.namiplayer.app.player

import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset

/**
 * Pure-Kotlin ReplayGain & EBU R128 loudness parser for FLAC VorbisComments and MP3 ID3v2 TXXX tags.
 * Returns track gain adjustment in dB (clamped -18f..+12f dB) so quiet & hot albums play at uniform loudness.
 */
object ReplayGainParser {
    private val dbRegex = Regex("""([+-]?\d+(?:\.\d+)?)\s*(?:dB)?""", RegexOption.IGNORE_CASE)

    fun parseGainDb(filePath: String): Float {
        if (filePath.isBlank()) return 0f
        val file = File(filePath)
        if (!file.exists() || !file.canRead() || file.length() < 64) return 0f
        return runCatching {
            val headSize = minOf(file.length(), 196 * 1024L).toInt()
            val bytes = ByteArray(headSize)
            RandomAccessFile(file, "r").use { it.readFully(bytes) }
            when {
                bytes.size >= 4 && bytes[0] == 'f'.code.toByte() && bytes[1] == 'L'.code.toByte() &&
                    bytes[2] == 'a'.code.toByte() && bytes[3] == 'C'.code.toByte() ->
                    parseGainFromFlacBytes(bytes)
                bytes.size >= 10 && bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() &&
                    bytes[2] == '3'.code.toByte() ->
                    parseGainFromId3Bytes(bytes)
                else -> 0f
            }
        }.getOrDefault(0f)
    }

    fun parseGainFromVorbisComments(comments: List<String>): Float {
        var albumGain: Float? = null
        var r128Track: Float? = null
        for (c in comments) {
            val idx = c.indexOf('=')
            if (idx <= 0) continue
            val key = c.substring(0, idx).trim().uppercase()
            val rawVal = c.substring(idx + 1).trim()
            when (key) {
                "REPLAYGAIN_TRACK_GAIN" -> {
                    parseDbValue(rawVal)?.let { return it.coerceIn(-18f, 12f) }
                }
                "REPLAYGAIN_ALBUM_GAIN" -> albumGain = parseDbValue(rawVal)
                "R128_TRACK_GAIN" -> {
                    rawVal.toFloatOrNull()?.let { q78 -> r128Track = (q78 / 256f) + 5f }
                }
            }
        }
        return (r128Track ?: albumGain ?: 0f).coerceIn(-18f, 12f)
    }

    internal fun parseGainFromFlacBytes(bytes: ByteArray): Float {
        var pos = 4
        while (pos + 4 <= bytes.size) {
            val header = bytes[pos].toInt() and 0xFF
            val isLast = (header and 0x80) != 0
            val blockType = header and 0x7F
            val len = ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
                ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
                (bytes[pos + 3].toInt() and 0xFF)
            pos += 4
            if (pos + len > bytes.size) break

            if (blockType == 4) { // VORBIS_COMMENT
                val comments = readFlacVorbisComments(bytes, pos, len)
                return parseGainFromVorbisComments(comments)
            }
            pos += len
            if (isLast) break
        }
        return 0f
    }

    private fun readFlacVorbisComments(buf: ByteArray, start: Int, len: Int): List<String> {
        val comments = mutableListOf<String>()
        var p = start
        val end = start + len
        if (p + 4 > end) return comments
        val vendorLen = readLeInt(buf, p)
        p += 4 + vendorLen
        if (p + 4 > end) return comments
        val count = readLeInt(buf, p).coerceIn(0, 256)
        p += 4
        for (i in 0 until count) {
            if (p + 4 > end) break
            val itemLen = readLeInt(buf, p)
            p += 4
            if (itemLen < 0 || p + itemLen > end) break
            comments.add(String(buf, p, itemLen, Charsets.UTF_8))
            p += itemLen
        }
        return comments
    }

    fun parseGainFromId3Bytes(bytes: ByteArray): Float {
        if (bytes.size < 10) return 0f
        if (bytes[0] != 'I'.code.toByte() || bytes[1] != 'D'.code.toByte() || bytes[2] != '3'.code.toByte()) return 0f
        val major = bytes[3].toInt() and 0xFF
        val tagSize = ((bytes[6].toInt() and 0x7F) shl 21) or
            ((bytes[7].toInt() and 0x7F) shl 14) or
            ((bytes[8].toInt() and 0x7F) shl 7) or
            (bytes[9].toInt() and 0x7F)
        val end = minOf(bytes.size, 10 + tagSize)
        var p = 10
        var albumGain: Float? = null

        while (p + 10 <= end) {
            val id = String(bytes, p, 4, Charsets.US_ASCII)
            if (id[0] == '\u0000') break
            val frameSize = if (major >= 4) {
                ((bytes[p + 4].toInt() and 0x7F) shl 21) or
                    ((bytes[p + 5].toInt() and 0x7F) shl 14) or
                    ((bytes[p + 6].toInt() and 0x7F) shl 7) or
                    (bytes[p + 7].toInt() and 0x7F)
            } else {
                ((bytes[p + 4].toInt() and 0xFF) shl 24) or
                    ((bytes[p + 5].toInt() and 0xFF) shl 16) or
                    ((bytes[p + 6].toInt() and 0xFF) shl 8) or
                    (bytes[p + 7].toInt() and 0xFF)
            }
            p += 10
            if (frameSize <= 1 || p + frameSize > end) break

            if (id == "TXXX") {
                val encByte = bytes[p].toInt() and 0xFF
                val cs: Charset = when (encByte) {
                    1, 2 -> Charsets.UTF_16
                    3 -> Charsets.UTF_8
                    else -> Charsets.ISO_8859_1
                }
                val textPayload = String(bytes, p + 1, frameSize - 1, cs)
                val parts = textPayload.split('\u0000').filter { it.isNotEmpty() }
                if (parts.size >= 2) {
                    val desc = parts[0].trim().uppercase()
                    val v = parseDbValue(parts[1])
                    if (desc == "REPLAYGAIN_TRACK_GAIN" && v != null) return v.coerceIn(-18f, 12f)
                    if (desc == "REPLAYGAIN_ALBUM_GAIN" && v != null) albumGain = v
                }
            }
            p += frameSize
        }
        return (albumGain ?: 0f).coerceIn(-18f, 12f)
    }

    private fun parseDbValue(raw: String): Float? =
        dbRegex.find(raw)?.groupValues?.get(1)?.toFloatOrNull()

    private fun readLeInt(b: ByteArray, offset: Int): Int =
        (b[offset].toInt() and 0xFF) or
            ((b[offset + 1].toInt() and 0xFF) shl 8) or
            ((b[offset + 2].toInt() and 0xFF) shl 16) or
            ((b[offset + 3].toInt() and 0xFF) shl 24)
}
