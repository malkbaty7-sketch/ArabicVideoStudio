package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Test

class StudioLogicTest {

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("00:00", formatDuration(0))
        assertEquals("01:05", formatDuration(65))
        assertEquals("01:01:01", formatDuration(3661))
        assertEquals("00:00", formatDuration(-5))
    }

    @Test
    fun outputSizeForPlatform_matchesPlatform() {
        assertEquals(1920 to 1080, outputSizeForPlatform("YouTube 16:9"))
        assertEquals(1080 to 1920, outputSizeForPlatform("Shorts 9:16"))
        assertEquals(1920 to 1080, outputSizeForPlatform("أي منصة أخرى"))
    }
}
