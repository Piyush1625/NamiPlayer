package com.namiplayer.app.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.namiplayer.app.data.model.EqualizerConfig
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Audiophile 10-Band Peaking Biquad IIR Equalizer + ReplayGain + Preamp + Soft-Clip Limiter +
 * L/R Stereo Balance + Dialogue Voice Boost + Mono Downmix + Bluetooth Audio Delay Buffer
 * running natively inside ExoPlayer.
 */
@OptIn(UnstableApi::class)
class NamiDspAudioProcessor : BaseAudioProcessor() {

    companion object {
        val BAND_FREQUENCIES_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
        private const val FILTER_Q = 1.41421356
        private const val MAX_DELAY_MS = 5000L

        fun computePeakingBiquad(sampleRate: Double, freqHz: Double, gainDb: Double, q: Double = FILTER_Q): BiquadCoeffs {
            val safeFreq = freqHz.coerceIn(20.0, (sampleRate * 0.45).coerceAtLeast(100.0))
            if (abs(gainDb) < 0.05) return BiquadCoeffs.IDENTITY
            val a = 10.0.pow(gainDb / 40.0)
            val omega = 2.0 * PI * safeFreq / sampleRate
            val sinW = sin(omega)
            val cosW = cos(omega)
            val alpha = sinW / (2.0 * q)

            val b0 = 1.0 + alpha * a
            val b1 = -2.0 * cosW
            val b2 = 1.0 - alpha * a
            val a0 = 1.0 + alpha / a
            val a1 = -2.0 * cosW
            val a2 = 1.0 - alpha / a

            return BiquadCoeffs(
                b0 = b0 / a0,
                b1 = b1 / a0,
                b2 = b2 / a0,
                a1 = a1 / a0,
                a2 = a2 / a0
            )
        }
    }

    data class BiquadCoeffs(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    ) {
        companion object {
            val IDENTITY = BiquadCoeffs(1.0, 0.0, 0.0, 0.0, 0.0)
        }
    }

    private class BiquadState {
        var z1 = 0.0
        var z2 = 0.0

        fun reset() {
            z1 = 0.0
            z2 = 0.0
        }

        fun process(x: Double, c: BiquadCoeffs): Double {
            val safeX = if (x.isFinite()) x else 0.0
            val y = c.b0 * safeX + z1
            var nz1 = c.b1 * safeX - c.a1 * y + z2
            var nz2 = c.b2 * safeX - c.a2 * y
            if (!y.isFinite() || !nz1.isFinite() || !nz2.isFinite()) {
                reset()
                return 0.0
            }
            if (abs(nz1) < 1e-18) nz1 = 0.0
            if (abs(nz2) < 1e-18) nz2 = 0.0
            z1 = nz1
            z2 = nz2
            return y
        }
    }

    @Volatile
    private var config: EqualizerConfig = EqualizerConfig()

    @Volatile
    private var audioDelayMs: Long = 0L

    @Volatile
    private var delayConfigDirty: Boolean = false

    @Volatile
    private var replayGainDb: Float = 0f

    @Volatile
    private var gestureBoostPercent: Float = 100f

    @Volatile
    private var coeffs: Array<BiquadCoeffs> = Array(10) { BiquadCoeffs.IDENTITY }

    @Volatile
    private var dialogueCoeffs: BiquadCoeffs = BiquadCoeffs.IDENTITY

    @Volatile
    private var preampLinear: Double = 1.0

    @Volatile
    private var replayGainLinear: Double = 1.0

    @Volatile
    private var loudnessLinear: Double = 1.0

    private var sampleRateHz: Int = 48000
    private var channelCount: Int = 2
    private var pcmEncoding: Int = C.ENCODING_PCM_16BIT
    private var bytesPerSample: Int = 2
    private var eqStates: Array<Array<BiquadState>> = Array(2) { Array(10) { BiquadState() } }
    private var dialogueStates: Array<BiquadState> = Array(2) { BiquadState() }
    private var frameScratch = DoubleArray(8)

    // Circular normalized float delay line across channels for Bluetooth Lip-Sync (works on 16/24/32/Float)
    private var delayBuffer: FloatArray = FloatArray(0)
    private var delayWritePos: Int = 0
    private var currentDelaySamples: Int = 0

    fun updateConfig(newConfig: EqualizerConfig) {
        config = newConfig
        recomputeCoefficients()
    }

    fun setReplayGainDb(db: Float) {
        replayGainDb = db.coerceIn(-18f, 12f)
        recomputeCoefficients()
    }

    fun getReplayGainDb(): Float = replayGainDb

    fun setGestureBoostPercent(percent: Float) {
        val clamped = percent.coerceIn(100f, 200f)
        if (gestureBoostPercent != clamped) {
            gestureBoostPercent = clamped
            recomputeCoefficients()
        }
    }

    fun getGestureBoostPercent(): Float = gestureBoostPercent

    fun setAudioDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-MAX_DELAY_MS, MAX_DELAY_MS)
        if (audioDelayMs != clamped) {
            audioDelayMs = clamped
            // Reallocate safely on ExoPlayer's audio thread inside queueInput/onConfigure
            delayConfigDirty = true
        }
    }

    fun resetSessionState() {
        delayConfigDirty = true
        recomputeCoefficients()
    }

    fun getAudioDelayMs(): Long = audioDelayMs

    private fun recomputeCoefficients() {
        val cfg = config
        val sr = sampleRateHz.coerceAtLeast(8000).toDouble()
        val bands = cfg.normalized10BandLevelsMb()

        val nextCoeffs = Array(10) { idx ->
            var gainDb = if (cfg.enabled) bands[idx] / 100.0 else 0.0
            if (cfg.nightAudioMode) {
                gainDb += when (idx) {
                    0, 1 -> -4.5
                    2 -> -2.0
                    5, 6 -> +3.2
                    7 -> +2.2
                    9 -> -2.5
                    else -> 0.0
                }
            }
            computePeakingBiquad(sr, BAND_FREQUENCIES_HZ[idx].toDouble(), gainDb)
        }
        coeffs = nextCoeffs
        dialogueCoeffs = if (cfg.dialogueBoost) {
            computePeakingBiquad(sr, 2200.0, 6.5, q = 0.85)
        } else {
            BiquadCoeffs.IDENTITY
        }
        preampLinear = if (cfg.enabled) 10.0.pow(cfg.preampDb.toDouble() / 20.0) else 1.0
        replayGainLinear = if (cfg.replayGainEnabled && abs(replayGainDb) > 0.05f) {
            10.0.pow(replayGainDb.toDouble() / 20.0)
        } else 1.0

        val eqBoostDb = if (cfg.loudnessGainMb > 0) cfg.loudnessGainMb.coerceIn(0, 1500) / 100.0 else 0.0
        val gestureDb = ((gestureBoostPercent - 100f).coerceIn(0f, 100f) / 100.0) * 12.0
        val effectiveBoostDb = maxOf(eqBoostDb, gestureDb)
        loudnessLinear = if (effectiveBoostDb > 0.05) 10.0.pow(effectiveBoostDb / 20.0) else 1.0
    }

    private fun reconfigureDelayLine() {
        delayConfigDirty = false
        val positiveMs = audioDelayMs.coerceAtLeast(0L)
        if (positiveMs == 0L || sampleRateHz <= 0 || channelCount <= 0) {
            currentDelaySamples = 0
            delayBuffer = FloatArray(0)
            delayWritePos = 0
            return
        }
        val frames = ((sampleRateHz.toLong() * positiveMs) / 1000L).toInt().coerceAtLeast(1)
        val maxSamples = (sampleRateHz.toLong() * channelCount.toLong() * 5L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val totalSamples = (frames.toLong() * channelCount.toLong()).coerceIn(1L, maxSamples.toLong()).toInt()
        if (delayBuffer.size != totalSamples) {
            delayBuffer = FloatArray(totalSamples)
            delayWritePos = 0
        }
        currentDelaySamples = totalSamples
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val bps = when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT -> 4
            C.ENCODING_PCM_FLOAT -> 4
            else -> return AudioFormat.NOT_SET
        }
        pcmEncoding = inputAudioFormat.encoding
        bytesPerSample = bps
        sampleRateHz = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount.coerceAtLeast(1)
        if (frameScratch.size < channelCount) {
            frameScratch = DoubleArray(channelCount)
        }
        eqStates = Array(channelCount) { Array(10) { BiquadState() } }
        dialogueStates = Array(channelCount) { BiquadState() }
        recomputeCoefficients()
        reconfigureDelayLine()
        return inputAudioFormat
    }

    override fun onFlush() {
        eqStates.forEach { ch -> ch.forEach { it.reset() } }
        dialogueStates.forEach { it.reset() }
        if (delayBuffer.isNotEmpty()) {
            delayBuffer.fill(0f)
            delayWritePos = 0
        }
    }

    override fun onReset() {
        delayBuffer = FloatArray(0)
        delayWritePos = 0
        currentDelaySamples = 0
    }

    private fun readNormalizedSample(buf: ByteBuffer, encoding: Int): Double = when (encoding) {
        C.ENCODING_PCM_16BIT -> buf.short.toDouble() / 32768.0
        C.ENCODING_PCM_24BIT -> {
            val b0 = buf.get().toInt() and 0xFF
            val b1 = buf.get().toInt() and 0xFF
            val b2 = buf.get().toInt() // sign-extended high byte
            val s24 = (b2 shl 16) or (b1 shl 8) or b0
            s24.toDouble() / 8388608.0
        }
        C.ENCODING_PCM_32BIT -> buf.int.toDouble() / 2147483648.0
        C.ENCODING_PCM_FLOAT -> buf.float.toDouble()
        else -> 0.0
    }

    private fun writeNormalizedSample(buf: ByteBuffer, encoding: Int, sample: Double) {
        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                val pcm = (sample * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
                buf.putShort(pcm)
            }
            C.ENCODING_PCM_24BIT -> {
                val pcm = (sample * 8388607.0).toInt().coerceIn(-8388608, 8388607)
                buf.put((pcm and 0xFF).toByte())
                buf.put(((pcm ushr 8) and 0xFF).toByte())
                buf.put(((pcm ushr 16) and 0xFF).toByte())
            }
            C.ENCODING_PCM_32BIT -> {
                val pcm = (sample * 2147483647.0).toLong().coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
                buf.putInt(pcm)
            }
            C.ENCODING_PCM_FLOAT -> {
                buf.putFloat(sample.toFloat().coerceIn(-1f, 1f))
            }
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        if (delayConfigDirty) {
            reconfigureDelayLine()
        }

        val cfg = config
        val hasEq = cfg.enabled || cfg.nightAudioMode
        val hasReplayGain = abs(replayGainLinear - 1.0) > 0.002
        val hasBoost = abs(loudnessLinear - 1.0) > 0.002
        val hasDialogue = cfg.dialogueBoost
        val hasMono = cfg.monoDownmix && channelCount >= 2
        val hasBalance = channelCount >= 2 && abs(cfg.stereoBalance) > 0.01f
        val hasDelay = currentDelaySamples > 0 && delayBuffer.size == currentDelaySamples

        // Fast zero-overhead bypass when DSP is inactive
        if (!hasEq && !hasReplayGain && !hasBoost && !hasDialogue && !hasMono && !hasBalance && !hasDelay) {
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(remaining)
        val localCoeffs = coeffs
        val localDialCoeffs = dialogueCoeffs
        val masterGain = preampLinear * replayGainLinear * loudnessLinear
        val applyMasterGain = hasEq || hasReplayGain || hasBoost
        val chCount = channelCount
        val enc = pcmEncoding
        val leftGain = if (cfg.stereoBalance > 0f) (1f - cfg.stereoBalance).toDouble().coerceIn(0.0, 1.0) else 1.0
        val rightGain = if (cfg.stereoBalance < 0f) (1f + cfg.stereoBalance).toDouble().coerceIn(0.0, 1.0) else 1.0
        val delayBuf = delayBuffer
        val delayLen = currentDelaySamples

        val frameSamples = frameScratch
        val frameByteSize = bytesPerSample * chCount
        val totalFrames = remaining / frameByteSize.coerceAtLeast(1)

        for (f in 0 until totalFrames) {
            for (c in 0 until chCount) {
                var sample = readNormalizedSample(inputBuffer, enc)
                if (applyMasterGain) {
                    sample *= masterGain
                }
                if (hasEq) {
                    val states = eqStates[c]
                    for (b in 0 until 10) {
                        val bc = localCoeffs[b]
                        if (bc !== BiquadCoeffs.IDENTITY) {
                            sample = states[b].process(sample, bc)
                        }
                    }
                }
                if (hasDialogue) {
                    sample = dialogueStates[c].process(sample, localDialCoeffs)
                    sample = tanh(sample * 1.35) / 1.1
                }
                frameSamples[c] = sample
            }

            if (hasMono) {
                var sum = 0.0
                for (c in 0 until chCount) sum += frameSamples[c]
                val avg = sum / chCount.toDouble()
                for (c in 0 until chCount) frameSamples[c] = avg
            }

            if (hasBalance) {
                frameSamples[0] *= leftGain
                frameSamples[1] *= rightGain
            }

            for (c in 0 until chCount) {
                var limited = if (abs(frameSamples[c]) > 0.90) {
                    tanh(frameSamples[c])
                } else {
                    frameSamples[c]
                }

                if (hasDelay && delayLen > 0) {
                    val delayed = delayBuf[delayWritePos].toDouble()
                    delayBuf[delayWritePos] = limited.toFloat()
                    delayWritePos++
                    if (delayWritePos >= delayLen) delayWritePos = 0
                    limited = delayed
                }
                writeNormalizedSample(out, enc, limited)
            }
        }

        while (inputBuffer.hasRemaining()) {
            out.put(inputBuffer.get())
        }
        out.flip()
    }
}
