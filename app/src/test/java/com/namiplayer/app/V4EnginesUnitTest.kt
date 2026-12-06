package com.namiplayer.app

import com.namiplayer.app.data.model.EqualizerConfig
import com.namiplayer.app.data.model.SeriesGrouper
import com.namiplayer.app.data.repository.FlacVorbisWriter
import com.namiplayer.app.data.repository.Mp3Id3v2Writer
import com.namiplayer.app.data.repository.SubtitleParser
import com.namiplayer.app.network.DlnaCastManager
import com.namiplayer.app.network.SmbUrlParser
import com.namiplayer.app.player.ChapterClassifier
import com.namiplayer.app.player.ChapterKind
import com.namiplayer.app.player.ChapterParser
import com.namiplayer.app.player.GifEncoder
import com.namiplayer.app.player.NamiDspAudioProcessor
import com.namiplayer.app.security.VaultCrypto
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import javax.crypto.spec.SecretKeySpec

class V4EnginesUnitTest {

    @Test
    fun chapterParser_parsesMkvEbmlChaptersAndClassifiesIntroOutro() {
        fun vintSize(len: Int): ByteArray = byteArrayOf((0x80 or len).toByte())
        fun uintBe(value: Long): ByteArray = ByteBuffer.allocate(8).putLong(value).array()
        fun elem(idBytes: ByteArray, payload: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(idBytes)
            out.write(vintSize(payload.size))
            out.write(payload)
            return out.toByteArray()
        }
        fun chapterAtom(startMs: Long, title: String): ByteArray {
            val startNs = startMs * 1_000_000L
            val timeElem = elem(byteArrayOf(0x91.toByte()), uintBe(startNs))
            val strElem = elem(byteArrayOf(0x85.toByte()), title.toByteArray(Charsets.UTF_8))
            val dispElem = elem(byteArrayOf(0x80.toByte()), strElem)
            val body = ByteArrayOutputStream().apply { write(timeElem); write(dispElem) }.toByteArray()
            return elem(byteArrayOf(0xB6.toByte()), body)
        }

        val atoms = ByteArrayOutputStream().apply {
            write(chapterAtom(0L, "Opening"))
            write(chapterAtom(90_000L, "Part A"))
            write(chapterAtom(1_320_000L, "Ending Credits"))
        }.toByteArray()
        val edition = elem(byteArrayOf(0x45, 0xB9.toByte()), atoms)

        val raw = ChapterParser.parseChaptersPayload(edition)
        val finalized = ChapterParser.finalizeChapters(raw, durationMs = 1_440_000L)

        assertEquals(3, finalized.size)
        assertEquals("Opening", finalized[0].title)
        assertEquals(0L, finalized[0].startMs)
        assertEquals(90_000L, finalized[0].endMs)
        assertEquals(ChapterKind.INTRO, finalized[0].kind)

        assertEquals("Part A", finalized[1].title)
        assertEquals(ChapterKind.CHAPTER, finalized[1].kind)

        assertEquals("Ending Credits", finalized[2].title)
        assertEquals(1_320_000L, finalized[2].startMs)
        assertEquals(1_440_000L, finalized[2].endMs)
        assertEquals(ChapterKind.OUTRO, finalized[2].kind)
    }

    @Test
    fun chapterParser_parsesMp4NeroChplPayload() {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(1, 0, 0, 0)) // version 1 + flags
        out.write(byteArrayOf(0, 0, 0, 0)) // reserved
        out.write(2) // 2 chapters
        // Chapter 1: 0ms "Recap"
        out.write(ByteBuffer.allocate(8).putLong(0L).array())
        out.write(5)
        out.write("Recap".toByteArray(Charsets.UTF_8))
        // Chapter 2: 45s "Main Story"
        out.write(ByteBuffer.allocate(8).putLong(45_000L * 10_000L).array())
        out.write(10)
        out.write("Main Story".toByteArray(Charsets.UTF_8))

        val parsed = ChapterParser.finalizeChapters(ChapterParser.parseChplPayload(out.toByteArray()), 600_000L)
        assertEquals(2, parsed.size)
        assertEquals(ChapterKind.RECAP, parsed[0].kind)
        assertEquals(45_000L, parsed[1].startMs)
        assertEquals("Main Story", parsed[1].title)
        assertEquals(ChapterKind.INTRO, ChapterClassifier.classify("OP 1"))
    }

    @Test
    fun dspAudioProcessor_biquadCoefficientsAnd10BandMigration() {
        val identity = NamiDspAudioProcessor.computePeakingBiquad(48000.0, 1000.0, 0.0)
        assertEquals(1.0, identity.b0, 1e-6)
        assertEquals(0.0, identity.a1, 1e-6)

        for (hz in NamiDspAudioProcessor.BAND_FREQUENCIES_HZ) {
            val boost = NamiDspAudioProcessor.computePeakingBiquad(48000.0, hz.toDouble(), 9.0)
            assertTrue("b0 finite for $hz Hz", boost.b0.isFinite())
            assertTrue("a1 finite for $hz Hz", boost.a1.isFinite())
            assertTrue("b0 > 1.0 on boost for $hz Hz", boost.b0 > 1.0)
        }

        val legacy5 = EqualizerConfig(bandLevelsMb = listOf(100, 200, 300, 400, 500))
        val migrated = legacy5.normalized10BandLevelsMb()
        assertEquals(10, migrated.size)
        assertEquals(listOf(100, 100, 200, 200, 300, 300, 400, 400, 500, 500), migrated)
    }

    @Test
    fun subtitleParser_preservesStyledAssPositionColorAndItalic() {
        val ass = """
            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:00:01.00,0:00:04.50,Default,,0,0,0,,{\an8\i1\c&H00FFFF&}Top Yellow Sign
            Dialogue: 0,0:00:05.00,0:00:08.00,Default,,0,0,0,,{\b1}Bold bottom dialogue
        """.trimIndent()

        val cues = SubtitleParser.parse(ass, "ass")
        assertEquals(2, cues.size)
        assertEquals(8, cues[0].alignment)
        assertTrue(cues[0].isItalic)
        assertEquals(0xFFFFFF00L, cues[0].textColorArgb) // BGR 00FFFF -> RGB FFFF00
        assertEquals("Top Yellow Sign", cues[0].text)

        assertEquals(2, cues[1].alignment)
        assertTrue(cues[1].isBold)
        assertEquals("Bold bottom dialogue", cues[1].text)
    }

    @Test
    fun vaultCrypto_aes256CtrRoundTripAndArbitraryOffsetSeek() {
        val key = SecretKeySpec(ByteArray(32) { (it * 13 + 5).toByte() }, "AES")
        val plain = ByteArray(100_000) { ((it * 31 + 7) and 0xFF).toByte() }

        val encryptedOut = ByteArrayOutputStream()
        val plainSize = VaultCrypto.encryptStream(ByteArrayInputStream(plain), encryptedOut, key)
        assertEquals(plain.size.toLong(), plainSize)

        val encBytes = encryptedOut.toByteArray()
        assertEquals(VaultCrypto.HEADER_SIZE + plain.size, encBytes.size)
        assertArrayEquals(VaultCrypto.HEADER_MAGIC, encBytes.copyOfRange(0, 8))

        val baseIv = encBytes.copyOfRange(8, 24)
        val ciphertext = encBytes.copyOfRange(24, encBytes.size)
        assertFalse(ciphertext.contentEquals(plain))

        // Full stream decrypt via temp file
        val tmp = File.createTempFile("nami_vault_test_", ".nenc")
        try {
            tmp.writeBytes(encBytes)
            assertTrue(VaultCrypto.isEncryptedFile(tmp))
            val decOut = ByteArrayOutputStream()
            VaultCrypto.decryptStream(tmp, decOut, key)
            assertArrayEquals(plain, decOut.toByteArray())
        } finally {
            tmp.delete()
        }

        // O(1) arbitrary non-block-aligned seeking tests (37, 4099, 65537)
        for (offset in listOf(0, 1, 15, 16, 37, 4099, 65537)) {
            val len = 512
            val cipher = VaultCrypto.createSeekedDecryptCipher(baseIv, offset.toLong(), key)
            val slice = ciphertext.copyOfRange(offset, offset + len)
            val decryptedSlice = cipher.update(slice)
            assertArrayEquals("Mismatch at seek offset $offset", plain.copyOfRange(offset, offset + len), decryptedSlice)
        }
    }

    @Test
    fun seriesGrouper_parsesTvAndAnimeFilenames() {
        val p1 = SeriesGrouper.parseEpisodeInfo("Breaking.Bad.S02E05.1080p.10bit.HEVC.Hindi-English.mkv")
        assertNotNull(p1)
        assertEquals("Breaking Bad", p1!!.seriesTitle)
        assertEquals(2, p1.season)
        assertEquals(5, p1.episode)

        val p2 = SeriesGrouper.parseEpisodeInfo("[SubsPlease] Solo Leveling - 08 (1080p).mkv")
        assertNotNull(p2)
        assertEquals("Solo Leveling", p2!!.seriesTitle)
        assertEquals(1, p2.season)
        assertEquals(8, p2.episode)

        val p3 = SeriesGrouper.parseEpisodeInfo("Attack_on_Titan_Episode_12.mp4")
        assertNotNull(p3)
        assertEquals("Attack On Titan", p3!!.seriesTitle)
        assertEquals(12, p3.episode)
    }

    @Test
    fun smbUrlParser_andDlnaXmlParser() {
        val target = SmbUrlParser.parse("smb://192.168.1.50/Movies/Anime/ep01.mkv")
        assertNotNull(target)
        assertEquals("192.168.1.50", target!!.host)
        assertEquals(445, target.port)
        assertEquals("Movies", target.share)
        assertEquals("Anime\\ep01.mkv", target.path)
        assertEquals("smb://192.168.1.50/Movies/Anime/ep01.mkv", SmbUrlParser.buildUrl(target.host, target.port, target.share, target.path))

        val xml = """
            <root><device>
              <friendlyName>Living Room LG OLED</friendlyName>
              <UDN>uuid:tv-1234</UDN>
              <serviceList><service>
                <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
                <controlURL>/upnp/control/AVTransport1</controlURL>
              </service></serviceList>
            </device></root>
        """.trimIndent()
        val dev = DlnaCastManager.parseDeviceXml(xml, "http://192.168.1.88:49152/desc.xml")
        assertNotNull(dev)
        assertEquals("Living Room LG OLED", dev!!.friendlyName)
        assertEquals("http://192.168.1.88:49152/upnp/control/AVTransport1", dev.avTransportControlUrl)
    }

    @Test
    fun gifEncoder_andAudioTagWriters_produceValidBinaryHeaders() {
        val frame1 = ByteArray(8 * 8) { (it % 16).toByte() }
        val frame2 = ByteArray(8 * 8) { ((it + 5) % 16).toByte() }
        val gifOut = ByteArrayOutputStream()
        GifEncoder.encodeFrames(8, 8, listOf(frame1, frame2), delayCentiseconds = 10, out = gifOut)
        val gif = gifOut.toByteArray()
        assertEquals("GIF89a", String(gif, 0, 6, Charsets.US_ASCII))
        assertEquals(0x3B.toByte(), gif.last())

        val id3 = Mp3Id3v2Writer.buildId3v23Header("No Cap", "KR\$NA", "Still Here", 2021)
        assertEquals("ID3", String(id3, 0, 3, Charsets.US_ASCII))
        assertEquals(3.toByte(), id3[3]) // ID3v2.3

        val vorbis = FlacVorbisWriter.buildVorbisCommentBlock("Superhero", "Metro Boomin", "Heroes & Villains", 2022)
        val vorbisText = String(vorbis, Charsets.UTF_8)
        assertTrue(vorbisText.contains("TITLE=Superhero"))
        assertTrue(vorbisText.contains("ARTIST=Metro Boomin"))
    }
}
