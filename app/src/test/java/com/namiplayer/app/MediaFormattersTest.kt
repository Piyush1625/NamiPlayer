package com.namiplayer.app

import com.namiplayer.app.data.model.AbRepeatState
import com.namiplayer.app.data.model.MediaFormatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFormattersTest {

    @Test
    fun formatsDurationsSizesSpeedsAndDelays() {
        assertEquals("00:00", MediaFormatters.formatDuration(0L))
        assertEquals("05:09", MediaFormatters.formatDuration(309_000L))
        assertEquals("1:02:03", MediaFormatters.formatDuration(3_723_000L))

        assertEquals("512 B", MediaFormatters.formatFileSize(512L))
        assertEquals("2.00 GB", MediaFormatters.formatFileSize(2L * 1024 * 1024 * 1024))

        assertEquals("1.0x", MediaFormatters.formatSpeed(1.0f))
        assertEquals("1.25x", MediaFormatters.formatSpeed(1.25f))

        assertEquals("+0.5s", MediaFormatters.formatSignedDelay(500L))
        assertEquals("-1.2s", MediaFormatters.formatSignedDelay(-1200L))
    }

    @Test
    fun abRepeatValidatesLoopRange() {
        assertFalse(AbRepeatState(pointAMs = 5000L, pointBMs = null).isLooping)
        assertFalse(AbRepeatState(pointAMs = 5000L, pointBMs = 3000L).isLooping)
        assertTrue(AbRepeatState(pointAMs = 5000L, pointBMs = 15_000L).isLooping)
    }
}
