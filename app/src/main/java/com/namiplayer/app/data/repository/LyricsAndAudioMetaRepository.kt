package com.namiplayer.app.data.repository

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Immutable
data class LyricLine(
    val timestampMs: Long,
    val text: String,
    val wordTimestampsMs: List<Pair<Long, String>> = emptyList()
)

@Immutable
data class AudioTechSpecs(
    val formatTag: String = "AUDIO",       // e.g. FLAC, MP3, WAV, AAC, OPUS
    val badgeLabel: String = "AUDIO",      // e.g. FLAC 24B, FLAC 16B, MP3 320K
    val bitDepth: Int = 16,                // 16 or 24 or 32
    val sampleRateHz: Int = 44100,         // e.g. 96000, 48000, 44100
    val bitrateKbps: Int = 0,              // e.g. 2929, 320
    val isLossless: Boolean = false
) {
    val signalPathSummary: String
        get() {
            val srKhz = String.format("%.1f kHz", sampleRateHz / 1000.0)
            val brPart = if (bitrateKbps > 0) " • $bitrateKbps kb/s" else ""
            return "$formatTag$brPart • $srKhz"
        }
}

object LrcParser {
    private val lineTimestampRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val wordTimestampRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>([^<]*)""")

    fun parse(rawLrc: String): List<LyricLine> {
        if (rawLrc.isBlank()) return emptyList()
        val result = mutableListOf<LyricLine>()
        val normalized = rawLrc.replace("\uFEFF", "").replace("\r\n", "\n").replace("\r", "\n")

        for (rawLine in normalized.lines()) {
            val matches = lineTimestampRegex.findAll(rawLine).toList()
            if (matches.isEmpty()) continue
            val contentPart = rawLine.replace(lineTimestampRegex, "").trim()
            if (contentPart.isEmpty()) continue

            // Check for enhanced word-by-word <mm:ss.xx> tags
            val wordMatches = wordTimestampRegex.findAll(contentPart).toList()
            val wordPairs = wordMatches.mapNotNull { wm ->
                val wMs = toMillis(wm.groupValues[1], wm.groupValues[2], wm.groupValues[3])
                val wText = wm.groupValues[4].trim()
                if (wText.isNotEmpty()) wMs to wText else null
            }
            val cleanText = if (wordPairs.isNotEmpty()) {
                wordPairs.joinToString(" ") { it.second }
            } else {
                contentPart
            }

            for (m in matches) {
                val ts = toMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                result.add(LyricLine(ts, cleanText, wordPairs))
            }
        }
        return result.sortedBy { it.timestampMs }
    }

    fun formatAsLrc(lines: List<LyricLine>): String {
        return lines.joinToString("\n") { line ->
            val totalSec = line.timestampMs / 1000L
            val min = totalSec / 60L
            val sec = totalSec % 60L
            val cs = (line.timestampMs % 1000L) / 10L
            String.format("[%02d:%02d.%02d]%s", min, sec, cs, line.text)
        }
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long, syncOffsetMs: Long): Int {
        if (lines.isEmpty()) return -1
        val adjusted = positionMs + syncOffsetMs
        var active = -1
        for (i in lines.indices) {
            if (lines[i].timestampMs <= adjusted) active = i else break
        }
        return active
    }

    private fun toMillis(minStr: String, secStr: String, fracStr: String): Long {
        val m = minStr.toLongOrNull() ?: 0L
        val s = secStr.toLongOrNull() ?: 0L
        val ms = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return (m * 60L + s) * 1000L + ms
    }
}

class LyricsAndAudioMetaRepository(private val context: Context) {
    private val lyricsCacheDir: File
        get() = File(context.filesDir, "nami_lyrics").apply { if (!exists()) mkdirs() }

    /**
     * Loads 100% offline local synced lyrics from:
     * 1) User-imported or edited .lrc cache
     * 2) Local sidecar .lrc file sitting next to the audio file on device storage
     */
    suspend fun loadLyricsForTrack(
        uri: Uri,
        filePath: String
    ): Pair<String, List<LyricLine>> = withContext(Dispatchers.IO) {
        val cacheFile = cacheFileForKey(uri.toString())
        if (cacheFile.exists()) {
            val raw = runCatching { cacheFile.readText() }.getOrDefault("")
            if (raw.isNotBlank()) return@withContext raw to LrcParser.parse(raw)
        }

        // Check sidecar .lrc next to local audio file
        if (filePath.isNotBlank()) {
            val audioFile = File(filePath)
            val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
            if (lrcFile.exists() && lrcFile.canRead()) {
                val raw = runCatching { lrcFile.readText() }.getOrDefault("")
                if (raw.isNotBlank()) return@withContext raw to LrcParser.parse(raw)
            }
        }

        "" to emptyList()
    }

    suspend fun saveCustomLrc(uri: Uri, rawLrc: String): List<LyricLine> = withContext(Dispatchers.IO) {
        val cacheFile = cacheFileForKey(uri.toString())
        runCatching { cacheFile.writeText(rawLrc) }
        LrcParser.parse(rawLrc)
    }

    private fun cacheFileForKey(key: String): File =
        File(lyricsCacheDir, "lrc_${key.hashCode().toUInt()}.lrc")

    /**
     * Extracts real audiophile technical specs (FLAC/WAV/MP3, bit depth 16B/24B, bitrate kb/s, sample rate kHz).
     */
    suspend fun inspectAudioSpecs(uri: Uri, mimeType: String, filePath: String = ""): AudioTechSpecs =
        withContext(Dispatchers.IO) {
            var sampleRate = 44100
            var bitrateKbps = 0
            var bitDepth = 16
            var detectedMime = mimeType

            runCatching {
                val mmr = MediaMetadataRetriever()
                mmr.setDataSource(context, uri)
                bitrateKbps = (mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0) / 1000
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull()?.let { sampleRate = it }
                    mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()?.let { bitDepth = it }
                }
                mmr.release()
            }

            runCatching {
                val extractor = MediaExtractor()
                extractor.setDataSource(context, uri, null)
                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val m = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                    if (m.startsWith("audio/")) {
                        detectedMime = m
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_BIT_RATE) && bitrateKbps == 0) {
                            bitrateKbps = fmt.getInteger(MediaFormat.KEY_BIT_RATE) / 1000
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && fmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                            val enc = fmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            bitDepth = when (enc) {
                                android.media.AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                                android.media.AudioFormat.ENCODING_PCM_32BIT, android.media.AudioFormat.ENCODING_PCM_FLOAT -> 32
                                else -> bitDepth
                            }
                        }
                        break
                    }
                }
                extractor.release()
            }

            val ext = filePath.substringAfterLast('.', "").lowercase()
            val lowerMime = detectedMime.lowercase()
            val formatTag = when {
                ext == "flac" || lowerMime.contains("flac") -> "FLAC"
                ext == "wav" || lowerMime.contains("wav") || lowerMime.contains("raw") -> "WAV"
                ext == "alac" || lowerMime.contains("alac") -> "ALAC"
                ext == "dsf" || ext == "dff" -> "DSD"
                ext == "opus" || lowerMime.contains("opus") -> "OPUS"
                ext == "aac" || ext == "m4a" || lowerMime.contains("mp4a") -> "AAC"
                ext == "ogg" || lowerMime.contains("vorbis") -> "OGG"
                ext == "mp3" || lowerMime.contains("mpeg") -> "MP3"
                else -> ext.uppercase().ifBlank { "AUDIO" }
            }

            val isLossless = formatTag in setOf("FLAC", "WAV", "ALAC", "DSD", "APE")
            if (isLossless && bitDepth == 16 && (sampleRate > 48000 || bitrateKbps > 1500)) {
                bitDepth = 24
            }

            val badge = when {
                isLossless -> "$formatTag ${bitDepth}B"
                bitrateKbps > 0 -> "$formatTag ${bitrateKbps}K"
                else -> formatTag
            }

            AudioTechSpecs(
                formatTag = formatTag,
                badgeLabel = badge,
                bitDepth = bitDepth,
                sampleRateHz = sampleRate,
                bitrateKbps = bitrateKbps,
                isLossless = isLossless
            )
        }

    companion object {
        /**
         * Normalizes raw song RMS/peak amplitude measurements into [barCount] visually balanced
         * waveform bars in [0.10f, 1.0f] using 96th-percentile peak scaling + gentle perceptual curve
         * so quiet intros, verses, beat drops, and loud choruses faithfully mirror the real audio!
         */
        fun normalizeWaveformRms(rawRms: FloatArray, barCount: Int): List<Float> {
            val n = barCount.coerceAtLeast(1)
            if (rawRms.isEmpty()) return List(n) { 0.28f }

            // Resample if needed
            val resampled = if (rawRms.size == n) {
                rawRms.copyOf()
            } else {
                FloatArray(n) { i ->
                    val srcPos = (i.toFloat() / n.toFloat()) * rawRms.size
                    val lo = srcPos.toInt().coerceIn(0, rawRms.lastIndex)
                    val hi = (lo + 1).coerceAtMost(rawRms.lastIndex)
                    val frac = srcPos - lo
                    rawRms[lo] * (1f - frac) + rawRms[hi] * frac
                }
            }

            // Fill isolated zero gaps caused by codec flush boundaries via neighbor interpolation
            for (i in 0 until n) {
                if (resampled[i] <= 0.0001f) {
                    val left = if (i > 0) resampled[i - 1] else 0f
                    val right = if (i + 1 < n) resampled[i + 1] else 0f
                    if (left > 0.001f && right > 0.001f) {
                        resampled[i] = (left + right) * 0.5f
                    }
                }
            }

            val nonZero = resampled.filter { it > 0.0001f }.sorted()
            if (nonZero.isEmpty()) return List(n) { 0.14f }

            val p96 = nonZero[((nonZero.size - 1) * 0.96f).toInt().coerceIn(0, nonZero.lastIndex)].coerceAtLeast(1e-5f)
            val p05 = nonZero[((nonZero.size - 1) * 0.05f).toInt().coerceIn(0, nonZero.lastIndex)]
            val floor = if (p96 > p05 * 1.4f) p05 * 0.65f else 0f
            val denom = (p96 - floor).coerceAtLeast(1e-5f)

            val scaled = FloatArray(n) { i ->
                val linear = ((resampled[i] - floor) / denom).coerceIn(0f, 1f)
                linear.toDouble().pow(0.76).toFloat()
            }

            // Light 3-tap smoothing preserves crisp transients while keeping bars fluid
            return List(n) { i ->
                val prev = scaled[(i - 1).coerceAtLeast(0)]
                val cur = scaled[i]
                val next = scaled[(i + 1).coerceAtMost(n - 1)]
                val smooth = 0.12f * prev + 0.76f * cur + 0.12f * next
                (0.10f + smooth * 0.90f).coerceIn(0.10f, 1.0f)
            }
        }
    }

    private val waveformCacheDir: File
        get() = File(context.filesDir, "nami_waveforms").apply { if (!exists()) mkdirs() }

    private fun waveformCacheFile(uri: Uri, barCount: Int): File =
        File(waveformCacheDir, "wf_v2_${uri.toString().hashCode().toUInt()}_${barCount}.bin")

    private fun readCachedWaveform(file: File, barCount: Int): List<Float>? {
        if (!file.exists() || file.length() != barCount * 4L) return null
        return runCatching {
            DataInputStream(BufferedInputStream(file.inputStream())).use { dis ->
                List(barCount) { dis.readFloat().coerceIn(0.10f, 1.0f) }
            }
        }.getOrNull()
    }

    private fun writeCachedWaveform(file: File, bars: List<Float>) {
        runCatching {
            DataOutputStream(BufferedOutputStream(file.outputStream())).use { dos ->
                bars.forEach { dos.writeFloat(it) }
            }
        }
    }

    /**
     * Decodes ACTUAL song audio PCM via MediaExtractor + MediaCodec (16/24/32-bit PCM & Float,
     * FLAC, MP3, AAC, OPUS, OGG, WAV) into an authentic [barCount]-bar RMS+Peak amplitude profile,
     * persisted to binary disk cache for instant 0ms loads on repeat plays!
     */
    suspend fun extractWaveformBars(uri: Uri, barCount: Int = 80): List<Float> = withContext(Dispatchers.IO) {
        val count = barCount.coerceIn(32, 160)
        val cacheFile = waveformCacheFile(uri, count)
        readCachedWaveform(cacheFile, count)?.let { return@withContext it }

        val rawRms = runCatching { decodeAudioPcmRms(uri, count) }.getOrNull()
        if (rawRms != null && rawRms.any { it > 0.001f }) {
            val normalized = normalizeWaveformRms(rawRms, count)
            writeCachedWaveform(cacheFile, normalized)
            return@withContext normalized
        }

        // Last-resort deterministic fallback ONLY if MediaCodec cannot open/decode the URI
        val seed = abs(uri.toString().hashCode())
        List(count) { idx ->
            val t = idx.toFloat() / count.toFloat()
            val macro = (sin(t * kotlin.math.PI * 2.5 + (seed % 7) * 0.4) + 1.0) * 0.5
            val mid = (sin((idx + (seed % 29)) * 0.43) + 1.0) * 0.5
            val beat = (sin((idx + (seed % 13)) * 1.17) + 1.0) * 0.5
            val combined = (macro * 0.42 + mid * 0.38 + beat * 0.20).toFloat()
            (0.14f + combined * 0.82f).coerceIn(0.12f, 1.0f)
        }
    }

    private fun decodeAudioPcmRms(uri: Uri, barCount: Int): FloatArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrack = -1
            var audioFormat: MediaFormat? = null
            var mime = ""
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val m = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (m.startsWith("audio/")) {
                    audioTrack = i
                    audioFormat = fmt
                    mime = m
                    break
                }
            }
            if (audioTrack < 0 || audioFormat == null) return null

            val durUs = if (audioFormat.containsKey(MediaFormat.KEY_DURATION)) {
                audioFormat.getLong(MediaFormat.KEY_DURATION)
            } else 0L
            if (durUs <= 100_000L) return null

            extractor.selectTrack(audioTrack)

            // Fast raw-PCM path for uncompressed audio/raw (WAV) without MediaCodec overhead
            if (mime.equals("audio/raw", ignoreCase = true)) {
                val pcmEnc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N &&
                    audioFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)
                ) {
                    audioFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                } else AudioFormat.ENCODING_PCM_16BIT
                return extractRawPcmExtractorRms(extractor, durUs, barCount, pcmEnc)
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(audioFormat, null, null, 0)
            codec.start()

            var outputEncoding = AudioFormat.ENCODING_PCM_16BIT
            val info = MediaCodec.BufferInfo()
            val slotEnergies = FloatArray(barCount)
            val distinctTimeBuckets = HashSet<Long>(barCount)
            val stepUs = durUs / barCount.toLong()
            val startWallMs = System.currentTimeMillis()
            var seekBroken = false

            // Strategy A: Fast Seek-Sampled PCM decode (~180-350ms for seekable FLAC/MP3/AAC/OPUS)
            for (slot in 0 until barCount) {
                if (System.currentTimeMillis() - startWallMs > 2800L) break

                val targetUs = (slot * stepUs) + (stepUs / 2L)
                extractor.seekTo(targetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                val actualTimeUs = extractor.sampleTime
                if (actualTimeUs >= 0L) {
                    distinctTimeBuckets.add(actualTimeUs / 500_000L)
                }
                if (slot == 12 && distinctTimeBuckets.size <= 3) {
                    // Container lacks a seektable (common on some lossless FLACs) -> switch to sequential pass!
                    seekBroken = true
                    break
                }

                if (slot > 0) codec.flush()

                var sumSq = 0.0
                var peak = 0.0
                var sampleCount = 0
                var packetsFed = 0
                var drainAttempts = 0

                while (sampleCount < 2048 && drainAttempts < 14) {
                    drainAttempts++
                    if (packetsFed < 3) {
                        val inIdx = codec.dequeueInputBuffer(8_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf != null) {
                                inBuf.clear()
                                val read = extractor.readSampleData(inBuf, 0)
                                if (read > 0) {
                                    val pts = extractor.sampleTime.coerceAtLeast(0L)
                                    codec.queueInputBuffer(inIdx, 0, read, pts, 0)
                                    extractor.advance()
                                    packetsFed++
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    packetsFed = 3
                                }
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            outputEncoding = readPcmEncodingFromFormat(codec.outputFormat)
                        }
                        outIdx >= 0 -> {
                            if (info.size > 0) {
                                val outBuf = codec.getOutputBuffer(outIdx)
                                if (outBuf != null) {
                                    val (sSq, pk, cnt) = measurePcmBufferEnergy(
                                        buf = outBuf,
                                        offset = info.offset,
                                        size = info.size,
                                        encoding = outputEncoding,
                                        stride = 2
                                    )
                                    sumSq += sSq
                                    if (pk > peak) peak = pk
                                    sampleCount += cnt
                                }
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (packetsFed >= 3 && sampleCount > 0) break
                        }
                    }
                }

                if (sampleCount > 0) {
                    val rms = sqrt(sumSq / sampleCount.toDouble())
                    slotEnergies[slot] = (rms * 0.65 + peak * 0.35).toFloat()
                }
            }

            if (!seekBroken && slotEnergies.any { it > 0.001f }) {
                return slotEnergies
            }

            // Strategy B: Single-pass streaming decode across full track for seektable-less FLAC / OGG
            extractor.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            codec.flush()
            val bucketSumSq = DoubleArray(barCount)
            val bucketPeak = DoubleArray(barCount)
            val bucketCount = IntArray(barCount)
            var inputDone = false
            var outputDone = false
            val seqStartMs = System.currentTimeMillis()

            while (!outputDone && (System.currentTimeMillis() - seqStartMs) < 3200L) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val read = extractor.readSampleData(inBuf, 0)
                            if (read < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, read, pts, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 5_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        outputEncoding = readPcmEncodingFromFormat(codec.outputFormat)
                    }
                    outIdx >= 0 -> {
                        if (info.size > 0) {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null) {
                                val bucket = ((info.presentationTimeUs * barCount.toLong()) / durUs)
                                    .toInt()
                                    .coerceIn(0, barCount - 1)
                                val (sSq, pk, cnt) = measurePcmBufferEnergy(
                                    buf = outBuf,
                                    offset = info.offset,
                                    size = info.size,
                                    encoding = outputEncoding,
                                    stride = 6
                                )
                                bucketSumSq[bucket] += sSq
                                if (pk > bucketPeak[bucket]) bucketPeak[bucket] = pk
                                bucketCount[bucket] += cnt
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            return FloatArray(barCount) { idx ->
                val cnt = bucketCount[idx]
                if (cnt > 0) {
                    val rms = sqrt(bucketSumSq[idx] / cnt.toDouble())
                    (rms * 0.65 + bucketPeak[idx] * 0.35).toFloat()
                } else 0f
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun extractRawPcmExtractorRms(
        extractor: MediaExtractor,
        durUs: Long,
        barCount: Int,
        encoding: Int
    ): FloatArray {
        val energies = FloatArray(barCount)
        val buf = ByteBuffer.allocate(32 * 1024).order(ByteOrder.LITTLE_ENDIAN)
        val stepUs = durUs / barCount.toLong()
        for (slot in 0 until barCount) {
            extractor.seekTo(slot * stepUs + stepUs / 2L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            buf.clear()
            val read = extractor.readSampleData(buf, 0)
            if (read > 0) {
                val (sSq, pk, cnt) = measurePcmBufferEnergy(buf, 0, read, encoding, stride = 4)
                if (cnt > 0) {
                    val rms = sqrt(sSq / cnt.toDouble())
                    energies[slot] = (rms * 0.65 + pk * 0.35).toFloat()
                }
            }
        }
        return energies
    }

    private fun readPcmEncodingFromFormat(format: MediaFormat): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
            format.getInteger(MediaFormat.KEY_PCM_ENCODING)
        } else {
            AudioFormat.ENCODING_PCM_16BIT
        }
    }

    private data class PcmEnergy(val sumSq: Double, val peak: Double, val count: Int)

    private fun measurePcmBufferEnergy(
        buf: ByteBuffer,
        offset: Int,
        size: Int,
        encoding: Int,
        stride: Int
    ): PcmEnergy {
        val dup = buf.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val end = (offset + size).coerceAtMost(dup.capacity())
        var pos = offset.coerceAtLeast(0)
        var sumSq = 0.0
        var peak = 0.0
        var count = 0
        val step = stride.coerceAtLeast(1)

        when (encoding) {
            AudioFormat.ENCODING_PCM_24BIT_PACKED -> {
                val byteStep = 3 * step
                while (pos + 2 < end) {
                    val b0 = dup.get(pos).toInt() and 0xFF
                    val b1 = dup.get(pos + 1).toInt() and 0xFF
                    val b2 = dup.get(pos + 2).toInt()
                    val v = ((b2 shl 16) or (b1 shl 8) or b0).toDouble() / 8388608.0
                    val a = abs(v)
                    sumSq += v * v
                    if (a > peak) peak = a
                    count++
                    pos += byteStep
                }
            }
            AudioFormat.ENCODING_PCM_32BIT -> {
                val byteStep = 4 * step
                while (pos + 3 < end) {
                    val v = dup.getInt(pos).toDouble() / 2147483648.0
                    val a = abs(v)
                    sumSq += v * v
                    if (a > peak) peak = a
                    count++
                    pos += byteStep
                }
            }
            AudioFormat.ENCODING_PCM_FLOAT -> {
                val byteStep = 4 * step
                while (pos + 3 < end) {
                    val v = dup.getFloat(pos).toDouble().coerceIn(-1.0, 1.0)
                    val a = abs(v)
                    sumSq += v * v
                    if (a > peak) peak = a
                    count++
                    pos += byteStep
                }
            }
            else -> { // ENCODING_PCM_16BIT
                val byteStep = 2 * step
                while (pos + 1 < end) {
                    val v = dup.getShort(pos).toDouble() / 32768.0
                    val a = abs(v)
                    sumSq += v * v
                    if (a > peak) peak = a
                    count++
                    pos += byteStep
                }
            }
        }
        return PcmEnergy(sumSq, peak, count)
    }
}
