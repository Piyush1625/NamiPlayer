package com.namiplayer.app.player

import android.media.MediaExtractor
import android.media.MediaFormat
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

/**
 * Tier 2 #14 — Cross-Episode Audio Fingerprint Intro Auto-Detector:
 * Extracts 1-second resolution compressed audio packet-size envelopes (first 240s of each episode)
 * and performs normalized sliding cross-correlation against an adjacent episode to pinpoint shared
 * intro sequences (35s..115s long) even when MKV/MP4 files lack embedded chapters!
 */
object IntroFingerprintDetector {

    /**
     * Pure-Kotlin normalized sliding correlation finder (exposed for unit tests).
     * Returns `Pair(startSecInA, endSecInA)` if a matching opening segment is detected.
     */
    fun findMatchingIntroSegment(
        profileA: FloatArray,
        profileB: FloatArray,
        minIntroSec: Int = 35,
        maxIntroSec: Int = 115,
        searchWindowSec: Int = 220,
        similarityThreshold: Float = 0.62f
    ): Pair<Int, Int>? {
        val lenA = minOf(profileA.size, searchWindowSec)
        val lenB = minOf(profileB.size, searchWindowSec)
        if (lenA < minIntroSec + 10 || lenB < minIntroSec + 10) return null

        val normA = zNormalize(profileA, lenA)
        val normB = zNormalize(profileB, lenB)

        val windowSec = 45.coerceAtMost(minOf(lenA, lenB) - 5)
        var bestScore = -1f
        var bestStartA = -1
        var bestStartB = -1

        // Slide 45s window across the first 3.5 minutes of both episodes
        for (startA in 0..(lenA - windowSec) step 2) {
            for (startB in 0..(lenB - windowSec) step 2) {
                var dot = 0f
                for (k in 0 until windowSec) {
                    dot += normA[startA + k] * normB[startB + k]
                }
                val corr = dot / windowSec.toFloat()
                if (corr > bestScore) {
                    bestScore = corr
                    bestStartA = startA
                    bestStartB = startB
                }
            }
        }

        if (bestScore < similarityThreshold || bestStartA < 0) return null

        // Expand forward using 6-second lookahead centered Pearson correlation so flat post-intro
        // dialogue never falsely extends the intro cutoff.
        var endA = (bestStartA + windowSec).coerceAtMost(lenA)
        var endB = (bestStartB + windowSec).coerceAtMost(lenB)
        while (endA + 6 <= lenA && endB + 6 <= lenB && (endA - bestStartA) < maxIntroSec) {
            if (localWindowCorrelation(profileA, profileB, endA, endB, 6) < 0.55f) break
            endA++
            endB++
        }

        val length = endA - bestStartA
        return if (length >= minIntroSec) bestStartA to endA else null
    }

    private fun localWindowCorrelation(
        a: FloatArray,
        b: FloatArray,
        startA: Int,
        startB: Int,
        len: Int
    ): Float {
        var meanA = 0.0
        var meanB = 0.0
        for (k in 0 until len) {
            meanA += a[startA + k]
            meanB += b[startB + k]
        }
        meanA /= len
        meanB /= len

        var num = 0.0
        var varA = 0.0
        var varB = 0.0
        for (k in 0 until len) {
            val da = a[startA + k] - meanA
            val db = b[startB + k] - meanB
            num += da * db
            varA += da * da
            varB += db * db
        }
        val denom = sqrt(varA * varB)
        return if (denom < 1e-5) 0f else (num / denom).toFloat()
    }

    private fun zNormalize(arr: FloatArray, len: Int): FloatArray {
        var mean = 0.0
        for (i in 0 until len) mean += arr[i]
        mean /= len.coerceAtLeast(1)

        var variance = 0.0
        for (i in 0 until len) {
            val d = arr[i] - mean
            variance += d * d
        }
        val std = sqrt(variance / len.coerceAtLeast(1)).coerceAtLeast(1e-5)
        return FloatArray(len) { i -> ((arr[i] - mean) / std).toFloat() }
    }

    /**
     * Reads fast keyframe-stepped compressed audio packet sizes from two local episodes on IO thread (~35ms each).
     */
    suspend fun detectIntro(
        context: Context,
        currentUri: Uri,
        comparisonUri: Uri
    ): ChapterMarker? = withContext(Dispatchers.IO) {
        runCatching {
            val profA = extractSecondEnvelope(context, currentUri, maxSeconds = 220) ?: return@withContext null
            val profB = extractSecondEnvelope(context, comparisonUri, maxSeconds = 220) ?: return@withContext null
            val match = findMatchingIntroSegment(profA, profB) ?: return@withContext null
            ChapterMarker(
                title = "Detected Intro",
                startMs = match.first * 1000L,
                endMs = match.second * 1000L,
                kind = ChapterKind.INTRO
            )
        }.getOrNull()
    }

    private fun extractSecondEnvelope(context: Context, uri: Uri, maxSeconds: Int): FloatArray? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            var audioTrack = -1
            for (i in 0 until extractor.trackCount) {
                val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    break
                }
            }
            if (audioTrack < 0) return null
            extractor.selectTrack(audioTrack)
            val fmt = extractor.getTrackFormat(audioTrack)
            val durSec = if (fmt.containsKey(MediaFormat.KEY_DURATION)) {
                (fmt.getLong(MediaFormat.KEY_DURATION) / 1_000_000L).toInt()
            } else 0
            val count = minOf(maxSeconds, durSec)
            if (count < 55) return null

            FloatArray(count) { sec ->
                extractor.seekTo(sec * 1_000_000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                val size = extractor.sampleSize
                if (size > 0) size.toFloat() else 0f
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { extractor.release() }
        }
    }
}
