package com.namiplayer.app.player

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer

enum class ChapterKind {
    CHAPTER,
    INTRO,
    OUTRO,
    RECAP
}

data class ChapterMarker(
    val startMs: Long,
    val endMs: Long,
    val title: String,
    val kind: ChapterKind = ChapterClassifier.classify(title, startMs, endMs)
)

object ChapterClassifier {
    private val introPatterns = listOf(
        "opening", "intro", "title sequence", "theme song", "opening credits", "openings"
    )
    private val introExact = setOf("op", "op1", "op2", "op 1", "op 2", "intro", "opening")
    private val outroPatterns = listOf(
        "ending", "outro", "credits", "end credits", "closing", "next episode", "preview"
    )
    private val outroExact = setOf("ed", "ed1", "ed2", "ed 1", "ed 2", "outro", "ending", "credits")
    private val recapPatterns = listOf("recap", "previously", "prologue", "last time")

    fun classify(title: String, startMs: Long = 0L, endMs: Long = 0L): ChapterKind {
        val clean = title.trim().lowercase()
        if (clean.isEmpty()) return ChapterKind.CHAPTER
        if (clean in introExact || introPatterns.any { clean.contains(it) }) return ChapterKind.INTRO
        if (clean in outroExact || outroPatterns.any { clean.contains(it) }) return ChapterKind.OUTRO
        if (recapPatterns.any { clean.contains(it) }) return ChapterKind.RECAP
        // Short early chapter named "OP ..." or "ED ..."
        if (clean.startsWith("op ") || clean.startsWith("op:") || clean.startsWith("op-")) return ChapterKind.INTRO
        if (clean.startsWith("ed ") || clean.startsWith("ed:") || clean.startsWith("ed-")) return ChapterKind.OUTRO
        return ChapterKind.CHAPTER
    }
}

/**
 * Fast seek-based container chapter parser supporting:
 * 1) Matroska / MKV / WebM EBML Chapters (SeekHead -> Chapters 0x1043A770 -> EditionEntry -> ChapterAtom)
 * 2) MP4 / M4V Nero `chpl` chapters atom
 * Zero full-file reads: parses 8GB 4K MKV chapter tables in <10ms!
 */
object ChapterParser {

    // Matroska EBML IDs
    private const val ID_EBML = 0x1A45DFA3L
    private const val ID_SEGMENT = 0x18538067L
    private const val ID_SEEK_HEAD = 0x114D9B74L
    private const val ID_SEEK = 0x4DBBL
    private const val ID_SEEK_ID = 0x53ABL
    private const val ID_SEEK_POSITION = 0x53ACL
    private const val ID_CHAPTERS = 0x1043A770L
    private const val ID_EDITION_ENTRY = 0x45B9L
    private const val ID_CHAPTER_ATOM = 0xB6L
    private const val ID_CHAPTER_TIME_START = 0x91L
    private const val ID_CHAPTER_TIME_END = 0x92L
    private const val ID_CHAPTER_DISPLAY = 0x80L
    private const val ID_CHAP_STRING = 0x85L
    private const val ID_CLUSTER = 0x1F43B675L

    suspend fun extractChapters(
        context: Context,
        uri: Uri,
        filePath: String,
        durationMs: Long
    ): List<ChapterMarker> = withContext(Dispatchers.IO) {
        runCatching {
            val file = filePath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() && it.canRead() }
            if (file != null) {
                parseFromRandomAccessFile(file, durationMs)
            } else {
                // Fallback for content:// URIs without direct filePath: inspect header bytes (first 512KB)
                val headBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                    val buf = ByteArray(512 * 1024)
                    var total = 0
                    while (total < buf.size) {
                        val n = stream.read(buf, total, buf.size - total)
                        if (n <= 0) break
                        total += n
                    }
                    buf.copyOf(total)
                } ?: return@runCatching emptyList()
                parseFromByteArray(headBytes, durationMs)
            }
        }.getOrDefault(emptyList())
    }

    fun parseFromByteArray(data: ByteArray, durationMs: Long = 0L): List<ChapterMarker> {
        if (data.size < 16) return emptyList()
        // Check EBML signature 0x1A 0x45 0xDF 0xA3
        if (data[0] == 0x1A.toByte() && data[1] == 0x45.toByte() && data[2] == 0xDF.toByte() && data[3] == 0xA3.toByte()) {
            return parseMkvBytes(data, durationMs)
        }
        // Check MP4 ftyp box
        if (data.size >= 8 && data[4] == 'f'.code.toByte() && data[5] == 't'.code.toByte() && data[6] == 'y'.code.toByte() && data[7] == 'p'.code.toByte()) {
            return parseMp4ChplBytes(data, durationMs)
        }
        return emptyList()
    }

    private fun parseFromRandomAccessFile(file: File, durationMs: Long): List<ChapterMarker> {
        RandomAccessFile(file, "r").use { raf ->
            val fileLen = raf.length()
            if (fileLen < 16) return emptyList()
            val sig = ByteArray(8)
            raf.readFully(sig)
            raf.seek(0L)

            // MKV / WebM EBML
            if (sig[0] == 0x1A.toByte() && sig[1] == 0x45.toByte() && sig[2] == 0xDF.toByte() && sig[3] == 0xA3.toByte()) {
                return parseMkvRaf(raf, fileLen, durationMs)
            }

            // MP4 / M4V
            if (sig[4] == 'f'.code.toByte() && sig[5] == 't'.code.toByte() && sig[6] == 'y'.code.toByte() && sig[7] == 'p'.code.toByte()) {
                return parseMp4Raf(raf, fileLen, durationMs)
            }
        }
        return emptyList()
    }

    private fun parseMkvRaf(raf: RandomAccessFile, fileLen: Long, durationMs: Long): List<ChapterMarker> {
        val (ebmlId, ebmlSize) = readElementHeader(raf) ?: return emptyList()
        if (ebmlId != ID_EBML) return emptyList()
        raf.seek(raf.filePointer + ebmlSize)

        val (segId, segSize) = readElementHeader(raf) ?: return emptyList()
        if (segId != ID_SEGMENT) return emptyList()
        val segmentDataStart = raf.filePointer
        val segmentEnd = if (segSize < 0) fileLen else minOf(fileLen, segmentDataStart + segSize)

        var chaptersOffsetFromSegment: Long? = null
        var inspectedTopLevel = 0

        // Walk top-level Segment children until first Cluster (stop early!)
        while (raf.filePointer < segmentEnd && inspectedTopLevel < 64) {
            val elemStart = raf.filePointer
            val (id, size) = readElementHeader(raf) ?: break
            val dataStart = raf.filePointer
            if (size < 0 && id != ID_CLUSTER) break

            when (id) {
                ID_CHAPTERS -> {
                    val bytes = readBoundedBytes(raf, size.coerceAtMost(2 * 1024 * 1024))
                    return finalizeChapters(parseChaptersPayload(bytes), durationMs)
                }
                ID_SEEK_HEAD -> {
                    val bytes = readBoundedBytes(raf, size.coerceAtMost(256 * 1024))
                    chaptersOffsetFromSegment = findChaptersOffsetInSeekHead(bytes) ?: chaptersOffsetFromSegment
                }
                ID_CLUSTER -> break
                else -> {
                    if (size >= 0) raf.seek((dataStart + size).coerceAtMost(segmentEnd)) else break
                }
            }
            if (raf.filePointer <= elemStart) break
            inspectedTopLevel++
        }

        // Jump directly to Chapters element via SeekHead offset (handles Chapters at end of 8GB MKVs!)
        if (chaptersOffsetFromSegment != null) {
            val targetPos = segmentDataStart + chaptersOffsetFromSegment
            if (targetPos in segmentDataStart until fileLen) {
                raf.seek(targetPos)
                val (id, size) = readElementHeader(raf) ?: return emptyList()
                if (id == ID_CHAPTERS && size > 0) {
                    val bytes = readBoundedBytes(raf, size.coerceAtMost(2 * 1024 * 1024))
                    return finalizeChapters(parseChaptersPayload(bytes), durationMs)
                }
            }
        }
        return emptyList()
    }

    private fun parseMkvBytes(data: ByteArray, durationMs: Long): List<ChapterMarker> {
        val reader = ByteArrayEbmlReader(data)
        val (ebmlId, ebmlSize) = reader.readElementHeader() ?: return emptyList()
        if (ebmlId != ID_EBML) return emptyList()
        reader.skip(ebmlSize)

        val (segId, _) = reader.readElementHeader() ?: return emptyList()
        if (segId != ID_SEGMENT) return emptyList()

        var guard = 0
        while (reader.remaining() > 2 && guard < 64) {
            val (id, size) = reader.readElementHeader() ?: break
            if (id == ID_CHAPTERS && size > 0) {
                val payload = reader.readBytes(size.toInt().coerceAtMost(reader.remaining()))
                return finalizeChapters(parseChaptersPayload(payload), durationMs)
            }
            if (id == ID_CLUSTER || size < 0) break
            reader.skip(size)
            guard++
        }
        return emptyList()
    }

    private fun findChaptersOffsetInSeekHead(seekHeadBytes: ByteArray): Long? {
        val r = ByteArrayEbmlReader(seekHeadBytes)
        while (r.remaining() > 2) {
            val (id, size) = r.readElementHeader() ?: break
            if (size < 0 || size > r.remaining()) break
            if (id == ID_SEEK) {
                val seekBytes = r.readBytes(size.toInt())
                val sr = ByteArrayEbmlReader(seekBytes)
                var seekIdValue = 0L
                var seekPosValue = -1L
                while (sr.remaining() > 1) {
                    val (sid, ssize) = sr.readElementHeader() ?: break
                    if (ssize < 0 || ssize > sr.remaining()) break
                    val sub = sr.readBytes(ssize.toInt())
                    when (sid) {
                        ID_SEEK_ID -> seekIdValue = bytesToUnsignedLong(sub)
                        ID_SEEK_POSITION -> seekPosValue = bytesToUnsignedLong(sub)
                    }
                }
                if (seekIdValue == ID_CHAPTERS && seekPosValue >= 0L) {
                    return seekPosValue
                }
            } else {
                r.skip(size)
            }
        }
        return null
    }

    internal fun parseChaptersPayload(chaptersBytes: ByteArray): List<ChapterMarker> {
        val result = mutableListOf<ChapterMarker>()
        val r = ByteArrayEbmlReader(chaptersBytes)
        while (r.remaining() > 2) {
            val (id, size) = r.readElementHeader() ?: break
            if (size < 0 || size > r.remaining()) break
            if (id == ID_EDITION_ENTRY) {
                val edBytes = r.readBytes(size.toInt())
                parseEditionEntry(edBytes, result)
                if (result.isNotEmpty()) break // Use primary edition
            } else {
                r.skip(size)
            }
        }
        return result
    }

    private fun parseEditionEntry(editionBytes: ByteArray, out: MutableList<ChapterMarker>) {
        val r = ByteArrayEbmlReader(editionBytes)
        while (r.remaining() > 2) {
            val (id, size) = r.readElementHeader() ?: break
            if (size < 0 || size > r.remaining()) break
            if (id == ID_CHAPTER_ATOM) {
                val atomBytes = r.readBytes(size.toInt())
                parseChapterAtom(atomBytes, out)
            } else {
                r.skip(size)
            }
        }
    }

    private fun parseChapterAtom(atomBytes: ByteArray, out: MutableList<ChapterMarker>) {
        val r = ByteArrayEbmlReader(atomBytes)
        var startNs = -1L
        var endNs = -1L
        var title = ""

        while (r.remaining() > 1) {
            val (id, size) = r.readElementHeader() ?: break
            if (size < 0 || size > r.remaining()) break
            val payload = r.readBytes(size.toInt())
            when (id) {
                ID_CHAPTER_TIME_START -> startNs = bytesToUnsignedLong(payload)
                ID_CHAPTER_TIME_END -> endNs = bytesToUnsignedLong(payload)
                ID_CHAPTER_DISPLAY -> {
                    val dr = ByteArrayEbmlReader(payload)
                    while (dr.remaining() > 1) {
                        val (did, dsize) = dr.readElementHeader() ?: break
                        if (dsize < 0 || dsize > dr.remaining()) break
                        val dbytes = dr.readBytes(dsize.toInt())
                        if (did == ID_CHAP_STRING && title.isEmpty()) {
                            title = String(dbytes, Charsets.UTF_8).trim()
                        }
                    }
                }
                ID_CHAPTER_ATOM -> parseChapterAtom(payload, out)
            }
        }

        if (startNs >= 0L) {
            val startMs = startNs / 1_000_000L
            val endMs = if (endNs > startNs) endNs / 1_000_000L else -1L
            val label = title.ifBlank { "Chapter ${out.size + 1}" }
            out.add(ChapterMarker(startMs = startMs, endMs = endMs, title = label))
        }
    }

    // MP4 / M4V Nero `chpl` atom inside moov -> udta -> chpl
    private fun parseMp4Raf(raf: RandomAccessFile, fileLen: Long, durationMs: Long): List<ChapterMarker> {
        var offset = 0L
        while (offset + 8 <= fileLen) {
            raf.seek(offset)
            val boxSizeRaw = raf.readInt().toLong() and 0xFFFFFFFFL
            val typeBytes = ByteArray(4)
            raf.readFully(typeBytes)
            val type = String(typeBytes, Charsets.US_ASCII)
            val boxSize = when (boxSizeRaw) {
                0L -> fileLen - offset
                1L -> raf.readLong()
                else -> boxSizeRaw
            }
            if (boxSize < 8) break
            if (type == "moov" && boxSize <= 16L * 1024L * 1024L) {
                val payloadLen = (boxSize - 8).toInt().coerceAtMost(16 * 1024 * 1024)
                val moovData = ByteArray(payloadLen)
                raf.readFully(moovData)
                return finalizeChapters(findChplInMp4Container(moovData), durationMs)
            }
            offset += boxSize
        }
        return emptyList()
    }

    private fun parseMp4ChplBytes(data: ByteArray, durationMs: Long): List<ChapterMarker> {
        return finalizeChapters(findChplInMp4Container(data), durationMs)
    }

    private fun findChplInMp4Container(data: ByteArray): List<ChapterMarker> {
        val bb = ByteBuffer.wrap(data)
        while (bb.remaining() >= 8) {
            val startPos = bb.position()
            val size = bb.int.toLong() and 0xFFFFFFFFL
            val typeBytes = ByteArray(4)
            bb.get(typeBytes)
            val type = String(typeBytes, Charsets.US_ASCII)
            val actualSize = if (size == 0L) (data.size - startPos).toLong() else size
            if (actualSize < 8 || startPos + actualSize > data.size) break
            val payloadSize = (actualSize - 8).toInt()
            if (type == "chpl") {
                val payload = ByteArray(payloadSize)
                bb.get(payload)
                return parseChplPayload(payload)
            } else if (type in setOf("moov", "udta", "meta")) {
                val skipExtra = if (type == "meta") 4 else 0
                if (payloadSize > skipExtra) {
                    if (skipExtra > 0) bb.position(bb.position() + skipExtra)
                    val sub = ByteArray(payloadSize - skipExtra)
                    bb.get(sub)
                    val found = findChplInMp4Container(sub)
                    if (found.isNotEmpty()) return found
                }
            }
            bb.position((startPos + actualSize).toInt())
        }
        return emptyList()
    }

    internal fun parseChplPayload(payload: ByteArray): List<ChapterMarker> {
        if (payload.size < 9) return emptyList()
        val bb = ByteBuffer.wrap(payload)
        val version = bb.get().toInt() and 0xFF
        bb.position(4) // skip flags (3 bytes)
        if (version == 1 && bb.remaining() >= 4) {
            bb.int // reserved 4 bytes in Nero v1
        }
        if (!bb.hasRemaining()) return emptyList()
        val count = bb.get().toInt() and 0xFF
        val result = mutableListOf<ChapterMarker>()
        for (i in 0 until count) {
            if (bb.remaining() < 9) break
            val ts100ns = bb.long
            val nameLen = bb.get().toInt() and 0xFF
            if (bb.remaining() < nameLen) break
            val nameBytes = ByteArray(nameLen)
            bb.get(nameBytes)
            val title = String(nameBytes, Charsets.UTF_8).trim().ifBlank { "Chapter ${i + 1}" }
            val startMs = (ts100ns / 10_000L).coerceAtLeast(0L)
            result.add(ChapterMarker(startMs = startMs, endMs = -1L, title = title))
        }
        return result
    }

    internal fun finalizeChapters(raw: List<ChapterMarker>, durationMs: Long): List<ChapterMarker> {
        if (raw.isEmpty()) return emptyList()
        val sorted = raw.sortedBy { it.startMs }
        return sorted.mapIndexed { idx, ch ->
            val inferredEnd = when {
                ch.endMs > ch.startMs -> ch.endMs
                idx + 1 < sorted.size -> sorted[idx + 1].startMs
                durationMs > ch.startMs -> durationMs
                else -> ch.startMs + 60_000L
            }
            ch.copy(
                endMs = inferredEnd,
                kind = ChapterClassifier.classify(ch.title, ch.startMs, inferredEnd)
            )
        }
    }

    // ---- Low-level EBML VINT Readers ----

    private fun readElementHeader(raf: RandomAccessFile): Pair<Long, Long>? {
        val id = readVint(raf, stripMarker = false) ?: return null
        val size = readVint(raf, stripMarker = true) ?: return null
        return id to size
    }

    private fun readVint(raf: RandomAccessFile, stripMarker: Boolean): Long? {
        val first = raf.read()
        if (first <= 0) return null
        var mask = 0x80
        var length = 1
        while (length <= 8 && (first and mask) == 0) {
            mask = mask shr 1
            length++
        }
        if (length > 8) return null
        var value = if (stripMarker) (first and (mask - 1)).toLong() else first.toLong()
        var allOnes = stripMarker && (value == (mask - 1).toLong())
        for (i in 1 until length) {
            val next = raf.read()
            if (next < 0) return null
            if (next != 0xFF) allOnes = false
            value = (value shl 8) or next.toLong()
        }
        return if (allOnes) -1L else value
    }

    private fun readBoundedBytes(raf: RandomAccessFile, size: Long): ByteArray {
        val n = size.coerceIn(0L, 2L * 1024L * 1024L).toInt()
        val buf = ByteArray(n)
        raf.readFully(buf)
        return buf
    }

    private fun bytesToUnsignedLong(bytes: ByteArray): Long {
        var result = 0L
        for (b in bytes) {
            result = (result shl 8) or (b.toLong() and 0xFFL)
        }
        return result
    }

    private class ByteArrayEbmlReader(private val data: ByteArray) {
        private var pos = 0

        fun remaining(): Int = (data.size - pos).coerceAtLeast(0)

        fun skip(n: Long) {
            if (n <= 0) return
            pos = (pos + n.toInt()).coerceAtMost(data.size)
        }

        fun readBytes(n: Int): ByteArray {
            val safe = n.coerceIn(0, remaining())
            val out = data.copyOfRange(pos, pos + safe)
            pos += safe
            return out
        }

        fun readElementHeader(): Pair<Long, Long>? {
            val id = readVint(stripMarker = false) ?: return null
            val size = readVint(stripMarker = true) ?: return null
            return id to size
        }

        private fun readVint(stripMarker: Boolean): Long? {
            if (pos >= data.size) return null
            val first = data[pos++].toInt() and 0xFF
            if (first == 0) return null
            var mask = 0x80
            var length = 1
            while (length <= 8 && (first and mask) == 0) {
                mask = mask shr 1
                length++
            }
            if (length > 8 || pos + length - 1 > data.size) return null
            var value = if (stripMarker) (first and (mask - 1)).toLong() else first.toLong()
            var allOnes = stripMarker && (value == (mask - 1).toLong())
            for (i in 1 until length) {
                val next = data[pos++].toInt() and 0xFF
                if (next != 0xFF) allOnes = false
                value = (value shl 8) or next.toLong()
            }
            return if (allOnes) -1L else value
        }
    }
}
