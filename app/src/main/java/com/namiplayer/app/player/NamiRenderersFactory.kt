package com.namiplayer.app.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.mediacodec.MediaCodecUtil
import com.namiplayer.app.data.model.DecoderMode

/**
 * Pure Apache-2.0 AndroidX Media3 RenderersFactory powering NamiPlayer:
 * - Uses device Hardware / Platform MediaCodec decoders (H.264, HEVC, VP9, AV1, AAC, MP3, FLAC,
 *   OPUS, Vorbis, WAV, plus any device-provided hardware audio codecs) with graceful fallback.
 * - Injects [NamiDspAudioProcessor] directly into [DefaultAudioSink] for 10-Band Biquad EQ,
 *   Preamp, ReplayGain, L/R Stereo Balance, Dialogue Voice Boost, Mono Downmix, and Bluetooth
 *   Audio Lip-Sync Delay.
 */
@OptIn(UnstableApi::class)
class NamiRenderersFactory(
    context: Context,
    decoderMode: DecoderMode = DecoderMode.HARDWARE,
    private val dspAudioProcessor: NamiDspAudioProcessor
) : DefaultRenderersFactory(context) {

    init {
        setExtensionRendererMode(EXTENSION_RENDERER_MODE_OFF)
        setEnableDecoderFallback(true)
        when (decoderMode) {
            DecoderMode.HARDWARE,
            DecoderMode.HARDWARE_PLUS -> {
                // Prefer device hardware MediaCodec pipeline with automatic fallback
            }
            DecoderMode.SOFTWARE -> {
                setMediaCodecSelector(SoftwarePreferredCodecSelector)
            }
        }
    }

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean
    ): AudioSink {
        return DefaultAudioSink.Builder(context)
            .setAudioProcessors(arrayOf(dspAudioProcessor))
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .build()
    }

    private object SoftwarePreferredCodecSelector : MediaCodecSelector {
        override fun getDecoderInfos(
            mimeType: String,
            requiresSecureDecoder: Boolean,
            requiresTunnelingDecoder: Boolean
        ): List<MediaCodecInfo> {
            val all = MediaCodecUtil.getDecoderInfos(mimeType, requiresSecureDecoder, requiresTunnelingDecoder)
            val software = all.filter { it.softwareOnly }
            return if (software.isNotEmpty()) software + all.filterNot { it.softwareOnly } else all
        }
    }
}
