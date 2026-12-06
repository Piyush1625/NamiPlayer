package com.namiplayer.app

import com.namiplayer.app.data.model.EpisodeMetadataParser
import com.namiplayer.app.data.repository.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LrcAndEpisodeParserTest {

    @Test
    fun parsesSyncedLrcAndFindsActiveLineWithOffset() {
        val lrc = """
            [00:12.50]Got me feelin' (No way), like it's all too much
            [00:16.20]I feel beaten (No way), but I can't give up
            [00:21.00]I can't find it in myself to just walk away
        """.trimIndent()

        val lines = LrcParser.parse(lrc)
        assertEquals(3, lines.size)
        assertEquals(12_500L, lines[0].timestampMs)
        assertEquals("I feel beaten (No way), but I can't give up", lines[1].text)

        assertEquals(0, LrcParser.findActiveLineIndex(lines, 13_000L, 0L))
        assertEquals(1, LrcParser.findActiveLineIndex(lines, 16_500L, 0L))
        // Sync +500ms shifts timeline earlier so line 2 activates at 20.5s
        assertEquals(2, LrcParser.findActiveLineIndex(lines, 20_600L, 500L))
    }

    @Test
    fun extractsSeasonEpisodeAndLanguageFromFilename() {
        assertEquals(
            "S01E08 · Hindi",
            EpisodeMetadataParser.extractBadge("Better.Call.Saul.S01.E08.1080p.10bit.BluRay.Hindi.2.0-English.5.1.HEVC.mkv")
        )
        assertEquals(
            "S05E01 · Hindi",
            EpisodeMetadataParser.extractBadge("The Great Indian Kapil Show S05E01 Hindi.mp4")
        )
        assertNull(EpisodeMetadataParser.extractBadge("IMG_20261205_001.mp4"))
    }
}
