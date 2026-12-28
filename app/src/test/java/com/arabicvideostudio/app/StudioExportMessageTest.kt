package com.arabicvideostudio.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The export notice banner decides between a check mark and a warning icon. */
class StudioExportMessageTest {

    @Test
    fun arabicSuccessMessagesAreRecognised() {
        assertTrue(exportMessageIsSuccess("تم حفظ الفيديو MP4 على الهاتف"))
        assertTrue(exportMessageIsSuccess("أُعيد ربط التعليق الصوتي بنجاح"))
    }

    @Test
    fun englishSuccessMessagesAreRecognised() {
        assertTrue(exportMessageIsSuccess("The MP4 video was saved to the phone"))
        assertTrue(exportMessageIsSuccess("Narration was re-linked successfully"))
    }

    @Test
    fun warningsAndEmptyTextAreNotSuccess() {
        assertFalse(exportMessageIsSuccess(""))
        assertFalse(exportMessageIsSuccess("   "))
        assertFalse(exportMessageIsSuccess("تعذّرت المشاركة"))
        assertFalse(exportMessageIsSuccess("Sharing failed"))
        assertFalse(exportMessageIsSuccess("Export cancelled"))
    }
}
