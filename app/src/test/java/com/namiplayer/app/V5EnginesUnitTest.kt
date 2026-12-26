package com.namiplayer.app

import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import com.namiplayer.app.data.model.DecoderMode
import com.namiplayer.app.data.model.EpisodeMetadataParser
import com.namiplayer.app.data.model.EqualizerConfig
import com.namiplayer.app.data.repository.LyricsAndAudioMetaRepository
import com.namiplayer.app.data.repository.M3uPlaylistCodec
import com.namiplayer.app.data.repository.SubtitleParser
import com.namiplayer.app.player.IntroFingerprintDetector
import com.namiplayer.app.player.NamiDspAudioProcessor
import com.namiplayer.app.player.PlaybackRecoveryPolicy
import com.namiplayer.app.player.RecoveryAction
import com.namiplayer.app.player.ReplayGainParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

class V5EnginesUnitTest {

    @Test
    fun episodeMetadataParser_extractsSeasonEpisodeAndLanguageBadges() {
        assertEquals(
            "S01E08 · Hindi",
            EpisodeMetadataParser.extractBadge("Better.Call.Saul.S01E08.1080p.Hindi.HEVC.mkv")
        )
        assertEquals(
            "EP12 · Japanese",
            EpisodeMetadataParser.extractBadge("Anime_Show_EP12_Japanese_10bit.mkv")
        )
        assertNull(EpisodeMetadataParser.extractBadge("Holiday_Vacation_2026.mp4"))
    }

    @Test
    fun introFingerprintDetector_findsShiftedSharedIntroSegment() {
        val profA = FloatArray(180) { i -> 20f + ((i * 7) % 13).toFloat() }
        val profB = FloatArray(180) { i -> 85f - ((i * 5) % 19).toFloat() }

        // Inject identical 60-second intro signature at 14s..74s in A and 26s..86s in B
        for (k in 0 until 60) {
            val sig = 500f + 240f * sin(k * 0.45).toFloat() + (k % 5) * 45f
            profA[14 + k] = sig
            profB[26 + k] = sig * 1.02f
        }

        val segment = IntroFingerprintDetector.findMatchingIntroSegment(profA, profB)
        assertNotNull(segment)
        val (startSec, endSec) = segment!!
        assertTrue("Expected start near 14s, was $startSec", startSec in 12..18)
        assertTrue("Expected end >= 68s, was $endSec", endSec in 68..78)
    }

    @Test
    fun introFingerprintDetector_rejectsUncorrelatedProfiles() {
        val profA = FloatArray(180) { i -> sin(i * 0.31).toFloat() }
        val profB = FloatArray(180) { i -> sin(i * 1.13 + kotlin.math.cos(i * 0.7)).toFloat() }
        val segment = IntroFingerprintDetector.findMatchingIntroSegment(profA, profB)
        assertNull(segment)
    }

    @Test
    fun replayGainParser_parsesTrackAlbumAndR128Correctly() {
        val trackGain = ReplayGainParser.parseGainFromVorbisComments(
            listOf("REPLAYGAIN_ALBUM_GAIN=+2.10 dB", "REPLAYGAIN_TRACK_GAIN=-6.45 dB")
        )
        assertEquals(-6.45f, trackGain, 0.01f)

        val albumFallback = ReplayGainParser.parseGainFromVorbisComments(
            listOf("REPLAYGAIN_ALBUM_GAIN=+2.10 dB")
        )
        assertEquals(2.10f, albumFallback, 0.01f)

        val r128 = ReplayGainParser.parseGainFromVorbisComments(
            listOf("R128_TRACK_GAIN=-512")
        )
        assertEquals(3.0f, r128, 0.01f)

        val clamped = ReplayGainParser.parseGainFromVorbisComments(
            listOf("REPLAYGAIN_TRACK_GAIN=-42.0 dB")
        )
        assertEquals(-18.0f, clamped, 0.01f)
    }

    @Test
    fun m3uPlaylistCodec_parsesBomExtinfAndPaths() {
        val raw = "\uFEFF#EXTM3U\r\n" +
            "#EXTINF:215,Aimer - Brave Shine\r\n" +
            "C:\\Music\\FLAC\\Brave Shine.flac\r\n" +
            "\r\n" +
            "# Comment line\r\n" +
            "/storage/emulated/0/Music/Unravel.mp3\r\n"

        val entries = M3uPlaylistCodec.parse(raw)
        assertEquals(2, entries.size)
        assertEquals("Aimer - Brave Shine", entries[0].title)
        assertEquals(215, entries[0].durationSec)
        assertEquals("C:\\Music\\FLAC\\Brave Shine.flac", entries[0].location)
        assertEquals("Unravel", entries[1].title)
        assertEquals(-1, entries[1].durationSec)
    }

    @Test
    fun subtitleParser_parsesAssStylesPositionFadeAndKaraoke() {
        val ass = """
            [Script Info]
            PlayResX: 1920
            PlayResY: 1080

            [V4+ Styles]
            Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Alignment
            Style: OP,Sans,20,&H0000FFFF,&H000000FF,&H00FF0000,&H80000000,-1,1,8

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:04.00,OP,,0,0,0,,{\pos(960,108)\fad(250,300)\fs30\u1\s1}{\k50}Na{\k40}mi
        """.trimIndent()

        val cues = SubtitleParser.parse(ass, "ass")
        assertEquals(1, cues.size)
        val cue = cues[0]
        assertEquals(1000L, cue.startMs)
        assertEquals(4000L, cue.endMs)
        assertEquals("Nami", cue.text)
        assertEquals(8, cue.alignment)
        assertTrue(cue.isBold)
        assertTrue(cue.isItalic)
        assertTrue(cue.underline)
        assertTrue(cue.strikeout)
        assertEquals(0xFFFFFF00L, cue.textColorArgb)
        assertEquals(0xFF0000FFL, cue.outlineColorArgb)
        assertEquals(0.5f, cue.posXFrac!!, 0.02f)
        assertEquals(0.1f, cue.posYFrac!!, 0.02f)
        assertEquals(250L, cue.fadeInMs)
        assertEquals(300L, cue.fadeOutMs)
        assertEquals(1.5f, cue.fontScale, 0.02f)
        assertEquals(2, cue.karaokeTokens.size)
        assertEquals(1000L to "Na", cue.karaokeTokens[0])
        assertEquals(1500L to "mi", cue.karaokeTokens[1])
    }

    @Test
    fun dspAudioProcessor_processes24BitPcmAndAppliesSoftwareBoost() {
        val dsp = NamiDspAudioProcessor()
        val fmt24 = AudioFormat(96000, 2, C.ENCODING_PCM_24BIT)
        val configured = dsp.configure(fmt24)
        assertEquals(C.ENCODING_PCM_24BIT, configured.encoding)
        assertTrue(dsp.isActive)

        dsp.updateConfig(EqualizerConfig(enabled = true, loudnessGainMb = 600))
        dsp.flush()

        val frames = 16
        val input = ByteBuffer.allocateDirect(frames * 2 * 3).order(ByteOrder.LITTLE_ENDIAN)
        val inVal = (0.25 * 8388607.0).toInt()
        repeat(frames * 2) {
            input.put((inVal and 0xFF).toByte())
            input.put(((inVal ushr 8) and 0xFF).toByte())
            input.put(((inVal ushr 16) and 0xFF).toByte())
        }
        input.flip()

        dsp.queueInput(input)
        val out = dsp.output
        assertEquals(frames * 2 * 3, out.remaining())

        val b0 = out.get().toInt() and 0xFF
        val b1 = out.get().toInt() and 0xFF
        val b2 = out.get().toInt()
        val outSample = ((b2 shl 16) or (b1 shl 8) or b0).toDouble() / 8388608.0
        assertTrue("Expected boosted 24-bit sample > 0.42, was $outSample", outSample > 0.42)
        assertTrue("Expected sample <= 1.0, was $outSample", outSample <= 1.0)
    }

    @Test
    fun dspAudioProcessor_processesFloatPcmMonoAndStereoBalance() {
        val dsp = NamiDspAudioProcessor()
        val fmtFloat = AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT)
        val configured = dsp.configure(fmtFloat)
        assertEquals(C.ENCODING_PCM_FLOAT, configured.encoding)

        dsp.updateConfig(EqualizerConfig(enabled = false, monoDownmix = true))
        dsp.flush()

        val input = ByteBuffer.allocateDirect(8 * 2 * 4).order(ByteOrder.LITTLE_ENDIAN)
        repeat(8) {
            input.putFloat(0.6f)
            input.putFloat(0.2f)
        }
        input.flip()

        dsp.queueInput(input)
        val out = dsp.output
        assertEquals(8 * 2 * 4, out.remaining())
        val left = out.float
        val right = out.float
        assertEquals(0.4f, left, 0.01f)
        assertEquals(0.4f, right, 0.01f)
    }

    @Test
    fun waveformNormalizer_preservesQuietIntroAndLoudChorusDynamics() {
        val raw = FloatArray(80) { i ->
            when {
                i < 20 -> 0.04f
                i == 40 -> 1.0f
                i < 60 -> 0.65f
                else -> 0.12f
            }
        }
        val bars = LyricsAndAudioMetaRepository.normalizeWaveformRms(raw, 80)
        assertEquals(80, bars.size)
        assertTrue(bars.all { it in 0.10f..1.0f })

        val introAvg = bars.subList(0, 18).average()
        val chorusAvg = bars.subList(24, 56).average()
        val outroAvg = bars.subList(64, 80).average()

        assertTrue("Expected chorus ($chorusAvg) much taller than quiet intro ($introAvg)", chorusAvg > introAvg + 0.45)
        assertTrue("Expected chorus ($chorusAvg) not squashed by single spike", chorusAvg > 0.80)
        assertTrue("Expected outro ($outroAvg) above intro ($introAvg) and below chorus ($chorusAvg)", outroAvg > introAvg && outroAvg < chorusAvg)
    }

    @Test
    fun playbackRecoveryPolicy_recoversMidVideoErrorsAndCompletesNearEof() {
        val thirtyMinMs = 30L * 60L * 1000L
        val oneHourMs = 60L * 60L * 1000L

        // Transient mid-video IO / timeout / AudioTrack errors auto-recover in place first, then rebuild
        assertEquals(
            RecoveryAction.RETRY_IN_PLACE,
            PlaybackRecoveryPolicy.decide(
                errorCode = PlaybackException.ERROR_CODE_TIMEOUT,
                positionMs = thirtyMinMs,
                durationMs = oneHourMs,
                decoderMode = DecoderMode.HARDWARE,
                hasQueue = true,
                consecutiveAttempts = 0
            )
        )
        assertEquals(
            RecoveryAction.REBUILD_AT_POSITION,
            PlaybackRecoveryPolicy.decide(
                errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                positionMs = thirtyMinMs,
                durationMs = oneHourMs,
                decoderMode = DecoderMode.HARDWARE,
                hasQueue = true,
                consecutiveAttempts = 1
            )
        )
        assertEquals(
            RecoveryAction.SHOW_ERROR,
            PlaybackRecoveryPolicy.decide(
                errorCode = PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED,
                positionMs = thirtyMinMs,
                durationMs = oneHourMs,
                decoderMode = DecoderMode.HARDWARE,
                hasQueue = true,
                consecutiveAttempts = 2
            )
        )

        // Decoder error falls back to SW for the session without exhausting retries prematurely
        assertEquals(
            RecoveryAction.FALLBACK_SOFTWARE_SESSION,
            PlaybackRecoveryPolicy.decide(
                errorCode = PlaybackException.ERROR_CODE_DECODING_FAILED,
                positionMs = thirtyMinMs,
                durationMs = oneHourMs,
                decoderMode = DecoderMode.HARDWARE,
                hasQueue = true,
                consecutiveAttempts = 0
            )
        )

        // Near-EOF source error completes episode cleanly
        assertEquals(
            RecoveryAction.COMPLETE_NEAR_EOF,
            PlaybackRecoveryPolicy.decide(
                errorCode = PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                positionMs = oneHourMs - 10_000L,
                durationMs = oneHourMs,
                decoderMode = DecoderMode.HARDWARE,
                hasQueue = true,
                consecutiveAttempts = 0
            )
        )
    }

    @Test
    fun dspAudioProcessor_sanitizesNonFiniteSamplesAndHandlesLiveDelayChange() {
        val dsp = NamiDspAudioProcessor()
        dsp.configure(AudioFormat(48000, 2, C.ENCODING_PCM_FLOAT))
        dsp.updateConfig(EqualizerConfig(enabled = true, bandLevelsMb = listOf(400, 300, 200, 0, 0, 0, 200, 300, 400, 200)))
        dsp.flush()

        // Mutate delay live (simulating Main-thread call) before audio-thread queueInput
        dsp.setAudioDelayMs(100L)

        val input = ByteBuffer.allocateDirect(8 * 2 * 4).order(ByteOrder.LITTLE_ENDIAN)
        input.putFloat(Float.NaN)
        input.putFloat(Float.POSITIVE_INFINITY)
        repeat(14) { input.putFloat(0.25f) }
        input.flip()

        dsp.queueInput(input)
        val out = dsp.output
        assertEquals(8 * 2 * 4, out.remaining())
        while (out.hasRemaining()) {
            val s = out.float
            assertTrue("Expected finite sanitized sample, got $s", s.isFinite())
        }
    }
}
