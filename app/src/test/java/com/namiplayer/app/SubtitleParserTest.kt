package com.namiplayer.app

import com.namiplayer.app.data.repository.SubtitleParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubtitleParserTest {

    @Test
    fun parsesSrtSubtitlesWithMarkupAndFindsActiveCueWithDelay() {
        val srt = """
            1
            00:00:01,500 --> 00:00:04,000
            <i>Welcome to NamiPlayer!</i>

            2
            00:00:05,250 --> 00:00:08,500
            Line one
            <b>Line two</b>
        """.trimIndent()

        val cues = SubtitleParser.parse(srt, "srt")
        assertEquals(2, cues.size)
        assertEquals(1500L, cues[0].startMs)
        assertEquals(4000L, cues[0].endMs)
        assertEquals("Welcome to NamiPlayer!", cues[0].text)
        assertEquals("Line one\nLine two", cues[1].text)

        assertEquals("Welcome to NamiPlayer!", SubtitleParser.findActiveCueText(cues, 2000L, 0L))
        // With +1000ms subtitle delay, cue 1 appears at 2500ms..5000ms
        assertNull(SubtitleParser.findActiveCueText(cues, 2000L, 1000L))
        assertEquals("Welcome to NamiPlayer!", SubtitleParser.findActiveCueText(cues, 3000L, 1000L))
    }

    @Test
    fun parsesWebVttShortTimestamps() {
        val vtt = """
            WEBVTT

            00:10.500 --> 00:14.200
            Ocean waves rolling in
        """.trimIndent()

        val cues = SubtitleParser.parse(vtt, "vtt")
        assertEquals(1, cues.size)
        assertEquals(10_500L, cues[0].startMs)
        assertEquals(14_200L, cues[0].endMs)
        assertEquals("Ocean waves rolling in", cues[0].text)
    }

    @Test
    fun parsesAssSubtitlesAndStripsOverrideTags() {
        val ass = """
            [Script Info]
            Title: Sample

            [Events]
            Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
            Dialogue: 0,0:01:02.50,0:01:05.75,Default,,0,0,0,,{\an8\b1}Hello,\NWorld!
        """.trimIndent()

        val cues = SubtitleParser.parse(ass, "ass")
        assertEquals(1, cues.size)
        assertEquals(62_500L, cues[0].startMs)
        assertEquals(65_750L, cues[0].endMs)
        assertEquals("Hello,\nWorld!", cues[0].text)
    }
}
