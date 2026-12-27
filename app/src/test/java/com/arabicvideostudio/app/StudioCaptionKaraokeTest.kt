package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioCaptionKaraokeTest {

    @Test
    fun highlightFollowsTheSpokenWord() {
        val text = "مرحبا بالعالم"
        val first = karaokeHighlightRange(text, 0, 2000, 100)
        assertEquals(0 to 5, first)
        val second = karaokeHighlightRange(text, 0, 2000, 1500)
        assertEquals(6 to 13, second)
    }

    @Test
    fun newlinesAreFlattenedSoOffsetsMatchWhatIsDrawn() {
        val text = "السطر الأول\nالسطر الثاني"
        val range = karaokeHighlightRange(text, 0, 2000, 1900)
        assertTrue(range != null)
        val flat = text.replace('\n', ' ')
        val (from, to) = range!!
        // The last spoken word is highlighted, and the offsets index the
        // flattened string the renderer actually draws.
        assertEquals("الثاني", flat.substring(from, to))
    }

    @Test
    fun repeatedWordsAdvanceToTheRightCopy() {
        val text = "لا لا"
        val first = karaokeHighlightRange(text, 0, 1000, 10)
        val second = karaokeHighlightRange(text, 0, 1000, 900)
        assertEquals(0 to 2, first)
        assertEquals(3 to 5, second)
    }

    @Test
    fun nothingIsHighlightedBeforeTheCueOrForBlankText() {
        assertNull(karaokeHighlightRange("نص", 1000, 2000, 500))
        assertNull(karaokeHighlightRange("", 0, 2000, 100))
        assertNull(karaokeHighlightRange("   \n ", 0, 2000, 100))
    }
}
