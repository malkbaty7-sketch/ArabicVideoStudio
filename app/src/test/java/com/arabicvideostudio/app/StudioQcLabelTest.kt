package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * QC labels are logic keys (Arabic) that are also shown to the user, so the
 * English rendering must never leak Arabic while the Arabic key keeps driving
 * sectionForQcIssue.
 */
class StudioQcLabelTest {

    private val arabic = Regex("[\\u0600-\\u06FF]")

    private fun sampleProject() = VideoProject(
        title = "t",
        scenes = listOf(Scene(title = "s", duration = 5)),
        narration = "نص",
        narrationAudioUri = "content://a",
        musicAudioUri = "content://b",
        tags = "أ,ب",
        subtitlesSrt = "",
        subtitleBurnIn = false
    )

    @Test
    fun everyCheckLabelHasAnEnglishRendering() {
        val labels = qcCheckResults(sampleProject()).map { it.first }
        assertEquals(9, labels.size)
        labels.forEach { label ->
            val en = qcLabelEn(label)
            assertFalse("no English for: $label", arabic.containsMatchIn(en))
            assertEquals("Arabic mode must keep the key", label, qcLabel(label))
        }
    }

    @Test
    fun unknownLabelsFallBackToTheirArabicText() {
        assertEquals("تسمية جديدة", qcLabelEn("تسمية جديدة"))
    }

    @Test
    fun fixRoutingStillWorksOnTheArabicKey() {
        val labels = qcCheckResults(sampleProject()).map { it.first }
        // Every label maps to a concrete editor section, i.e. the routed fix
        // buttons keep working even when the English text is displayed.
        labels.forEach { label ->
            assertTrue(sectionForQcIssue(label) in EditorSection.entries)
        }
        assertEquals(EditorSection.SUBTITLES,
            sectionForQcIssue("الترجمة جاهزة عند الحرق"))
        assertEquals(EditorSection.AUDIO,
            sectionForQcIssue("التعليق الصوتي مرفق"))
    }
}
