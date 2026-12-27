package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioSelfCheckTest {

    private fun healthyProject(): VideoProject = VideoProject(
        title = "حلقة سليمة",
        narrationAudioUri = "content://narration",
        musicAudioUri = "content://music",
        ducking = true,
        colorGrade = "none",
        subtitleBurnIn = false,
        sfxStyle = "whoosh",
        subtitlesSrt = formatSrt(listOf(
            SubtitleCue(0, 2000, "مرحبًا"),
            SubtitleCue(2000, 4000, "أهلًا بكم"))),
        scenes = listOf(
            Scene(title = "أ", duration = 20),
            Scene(title = "ب", duration = 25),
            Scene(title = "ج", duration = 15)))

    @Test
    fun healthyProjectPassesEveryProjectCheck() {
        val results = projectSelfChecks(healthyProject())
        assertTrue(results.isNotEmpty())
        assertEquals(results.size, results.count { it.ok })
        results.forEach { assertTrue(it.titleAr.isNotBlank()) }
    }

    @Test
    fun emptyProjectFailsTheRealChecks() {
        val results = projectSelfChecks(VideoProject(title = "فارغ"))
        val failing = results.filter { !it.ok }.map { it.id }
        assertTrue(failing.contains("scenes"))
        assertTrue(failing.contains("duration"))
        assertTrue(failing.contains("chapters"))
        val scenes = results.first { it.id == "scenes" }
        assertTrue(scenes.fixHintAr.isNotBlank())
    }

    @Test
    fun brokenCaptionsAreDetectedWithAFixHint() {
        val project = healthyProject().copy(
            subtitlesSrt = formatSrt(listOf(
                SubtitleCue(0, 300, "قصير جدًا وسريع"),
                SubtitleCue(200, 2600, "متداخل مع سابقه"))))
        val subtitles = projectSelfChecks(project)
            .first { it.id == "subtitles" }
        assertFalse(subtitles.ok)
        assertTrue(subtitles.fixHintAr.contains("الإصلاح التلقائي"))
    }

    @Test
    fun duckingWithoutNarrationIsFlagged() {
        val project = healthyProject().copy(
            narrationAudioUri = "", voiceSegmentsJson = "", ducking = true)
        val ducking = projectSelfChecks(project).first { it.id == "ducking" }
        assertFalse(ducking.ok)
        assertTrue(ducking.detailAr.contains("لا يوجد تعليق"))
        // Turning ducking off clears the problem.
        val fixed = projectSelfChecks(project.copy(ducking = false))
            .first { it.id == "ducking" }
        assertTrue(fixed.ok)
    }

    @Test
    fun unsafeCaptionPlacementIsReportedWhenBurning() {
        val project = healthyProject().copy(
            platform = "Shorts 9:16", subtitlePosition = "bottom",
            subtitleBurnIn = true)
        val zone = projectSelfChecks(project).first { it.id == "safe_zone" }
        assertFalse(zone.ok)
        assertTrue(zone.fixHintAr.contains("الوسط"))
        assertTrue(projectSelfChecks(project.copy(subtitleBurnIn = false))
            .first { it.id == "safe_zone" }.ok)
    }

    @Test
    fun failedQueueItemsAndBundleIntegrityAreChecked() {
        val failedQueue = serializeQueue(
            markQueueFailed(
                enqueueProject(ExportQueue(),
                    VideoProject(id = "a", title = "أ"), now = 1L),
                "a", "خطأ", now = 2L))
        val queueCheck = projectSelfChecks(healthyProject(),
            queueJson = failedQueue).first { it.id == "queue" }
        assertFalse(queueCheck.ok)
        assertTrue(queueCheck.fixHintAr.contains("أعد المحاولة"))

        val bundleCheck = projectSelfChecks(healthyProject())
            .first { it.id == "bundle" }
        assertTrue(bundleCheck.ok)
        assertTrue(bundleCheck.detailAr.contains("CRC32"))
    }

    @Test
    fun corruptQueueAndTemplateJsonNeverThrow() {
        val results = projectSelfChecks(healthyProject(),
            templatesJson = "{not json", queueJson = "[[[")
        assertTrue(results.first { it.id == "queue" }.ok)
        assertTrue(results.first { it.id == "templates" }.ok)
    }

    @Test
    fun reportTextSummarisesAndMarksFailures() {
        val failing = projectSelfChecks(VideoProject(title = "فارغ"))
        val text = selfCheckReportText(SelfCheckReport(failing))
        assertTrue(text.contains("فحص شامل"))
        assertTrue(text.contains("✗"))
        val healthy = SelfCheckReport(projectSelfChecks(healthyProject()))
        assertTrue(healthy.allGood)
        assertEquals(100, healthy.scorePercent)
        assertTrue(selfCheckReportText(healthy).contains("✓"))
    }
}
