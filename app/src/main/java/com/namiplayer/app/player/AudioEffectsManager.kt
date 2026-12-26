@file:Suppress("DEPRECATION")

package com.namiplayer.app.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Virtualizer
import com.namiplayer.app.data.model.EqualizerConfig

/**
 * Manages Android hardware AudioFX spatial effects (BassBoost & 3D Virtualizer) bound to
 * ExoPlayer's audioSessionId. All 10-band EQ, Preamp, ReplayGain, Night Audio, Dialogue Boost,
 * Stereo Balance, Mono Downmix, and 200% Soft-Clip Volume Boost are handled deterministically
 * inside [NamiDspAudioProcessor] across 16/24/32-bit PCM & Float without double-EQ conflict.
 */
class AudioEffectsManager {
    private var attachedSessionId: Int = 0
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    val bandFrequenciesHz: List<Int>
        get() = NamiDspAudioProcessor.BAND_FREQUENCIES_HZ

    fun attachToSession(audioSessionId: Int, config: EqualizerConfig) {
        if (audioSessionId == 0) return
        if (attachedSessionId != audioSessionId) {
            release()
            attachedSessionId = audioSessionId
        }
        apply(config)
    }

    fun apply(config: EqualizerConfig) {
        val sid = attachedSessionId
        if (sid == 0) return

        val effectiveBass = if (config.nightAudioMode) 0 else config.bassBoostStrength
        val wantBass = config.enabled && effectiveBass > 0
        if (wantBass) {
            if (bassBoost == null) {
                bassBoost = runCatching { BassBoost(0, sid) }.getOrNull()
            }
            runCatching {
                bassBoost?.let { bb ->
                    bb.enabled = true
                    if (bb.strengthSupported) {
                        bb.setStrength(effectiveBass.coerceIn(0, 1000).toShort())
                    }
                }
            }
        } else {
            runCatching { bassBoost?.enabled = false }
            runCatching { bassBoost?.release() }
            bassBoost = null
        }

        val wantVirt = config.enabled && config.virtualizerStrength > 0
        if (wantVirt) {
            if (virtualizer == null) {
                virtualizer = runCatching { Virtualizer(0, sid) }.getOrNull()
            }
            runCatching {
                virtualizer?.let { virt ->
                    virt.enabled = true
                    if (virt.strengthSupported) {
                        virt.setStrength(config.virtualizerStrength.coerceIn(0, 1000).toShort())
                    }
                }
            }
        } else {
            runCatching { virtualizer?.enabled = false }
            runCatching { virtualizer?.release() }
            virtualizer = null
        }
    }

    /**
     * Kept for caller compatibility; volume boost >100% is handled cleanly inside
     * [NamiDspAudioProcessor.setGestureBoostPercent] with tanh soft-clipping.
     */
    @Suppress("UNUSED_PARAMETER")
    fun applyBoostPercent(boostPercent: Float) {
        // Software DSP handles 100%..200% boost across all devices without hardware clipping.
    }

    fun release() {
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        bassBoost = null
        virtualizer = null
        attachedSessionId = 0
    }
}
