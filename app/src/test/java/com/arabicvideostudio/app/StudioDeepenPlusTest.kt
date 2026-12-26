package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioDeepenPlusTest {
    private val project = VideoProject(title = "حلقة المنارة",
        narration = "نص تعليق",
        scenes = listOf(Scene(title = "افتتاح", duration = 5,
            imageUri = "content://x/1")))

    @Test fun adviceAndChecklist() {
        assertTrue(deepPlusSceneReadiness(project).isNotEmpty())
        assertTrue(deepPlusVoiceCoverage(project).detail.isNotBlank())
        assertTrue(deepPlusSubtitleAdvice(project).detail.isNotBlank())
        assertEquals(8, deepPlusPublishingChecklist(project).size)
    }

    @Test fun integrityAndSearch() {
        assertTrue(deepPlusIntegritySummary(listOf(project))
            .contains("مشاريع: 1"))
        val ranked = deepPlusSearchRank(
            listOf(VideoProject(title = "أخرى"), project), "المنارة")
        assertEquals("حلقة المنارة", ranked.first().title)
    }

    @Test fun planBrief() {
        assertTrue(deepPlusPlanBrief(AssistantPlan(topic = "شبام"))
            .contains("شبام"))
    }
}
