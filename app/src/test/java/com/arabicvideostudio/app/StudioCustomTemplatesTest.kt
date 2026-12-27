package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioCustomTemplatesTest {

    private fun sampleProject(): VideoProject = VideoProject(
        title = "حلقة تجريبية",
        platform = "Shorts 9:16",
        styleLock = "yemeni 3d film",
        colorPalette = "ذهبي، حجري",
        voicePreset = "story",
        voicePitch = 0.95f,
        voiceRate = 0.9f,
        subtitleBurnIn = true,
        resolution = "1080",
        fps = 30,
        bitrateMbps = 8,
        renderMode = "balanced",
        scenes = listOf(
            Scene(title = "مشهد أول", duration = 5, motion = "zoom_in"),
            Scene(title = "مشهد ثانٍ", duration = 7, motion = "ken_burns")
        )
    )

    @Test
    fun templateCapturesLocksAndSceneSkeleton() {
        val template = templateFromProject(sampleProject(), "قالبي", "cairo")
        assertEquals("قالبي", template.name)
        assertEquals(2, template.sceneCount)
        assertEquals(12, template.totalSec)
        assertEquals("yemeni 3d film", template.styleLock)
        assertEquals("story", template.voicePreset)
        assertEquals("cairo", template.captionFontId)
        assertEquals("1080", template.resolution)
        assertTrue(templateSummary(template).contains("2"))
    }

    @Test
    fun templateNameFallsBackToProjectTitle() {
        val template = templateFromProject(sampleProject(), "   ")
        assertEquals("حلقة تجريبية", template.name)
    }

    @Test
    fun serializeAndParseRoundTrip() {
        val template = templateFromProject(sampleProject(), "قالب محفوظ", "amiri")
        val json = serializeTemplates(listOf(template))
        val back = parseTemplates(json)
        assertEquals(1, back.size)
        assertEquals("قالب محفوظ", back[0].name)
        assertEquals(2, back[0].sceneCount)
        assertEquals("amiri", back[0].captionFontId)
        assertEquals(0.95f, back[0].voicePitch, 0.001f)
        assertEquals("مشهد ثانٍ", back[0].sceneTitles[1])
        assertEquals(7, back[0].sceneDurationsSec[1])
    }

    @Test
    fun corruptJsonNeverThrows() {
        assertTrue(parseTemplates(null).isEmpty())
        assertTrue(parseTemplates("").isEmpty())
        assertTrue(parseTemplates("{not json").isEmpty())
        assertTrue(parseTemplates("[1,2,3]").isEmpty())
    }

    @Test
    fun upsertReplacesSameNameAndDeleteRemovesById() {
        val a = templateFromProject(sampleProject(), "القالب")
        val b = templateFromProject(sampleProject(), "قالب آخر")
        var list = upsertTemplate(emptyList(), a)
        assertEquals(1, list.size)
        list = upsertTemplate(list, b)
        assertEquals(2, list.size)
        val replacement = a.copy(renderMode = "fast")
        list = upsertTemplate(list, replacement)
        assertEquals(2, list.size)
        assertEquals("fast", list.first { it.name == "القالب" }.renderMode)
        list = deleteTemplate(list, replacement.id)
        assertEquals(1, list.size)
        assertEquals(1, deleteTemplate(list, "unknown-id").size)
    }

    @Test
    fun applyingTemplateKeepsExistingScenes() {
        val project = sampleProject()
        val template = templateFromProject(project, "t").copy(
            styleLock = "new lock", voicePreset = "epic", resolution = "720")
        val applied = applyTemplateToProject(project, template)
        assertEquals("new lock", applied.styleLock)
        assertEquals("epic", applied.voicePreset)
        assertEquals("720", applied.resolution)
        assertEquals(2, applied.scenes.size)
        assertEquals("مشهد أول", applied.scenes[0].title)
        assertEquals(project.narration, applied.narration)
    }

    @Test
    fun applyingTemplateToEmptyProjectMaterialisesSkeleton() {
        val empty = VideoProject(title = "جديد")
        val template = templateFromProject(sampleProject(), "t")
        val applied = applyTemplateToProject(empty, template)
        assertEquals(2, applied.scenes.size)
        assertEquals("مشهد أول", applied.scenes[0].title)
        assertEquals(7, applied.scenes[1].duration)
        assertEquals("ken_burns", applied.scenes[1].motion)
        assertTrue(applied.scenes.all { it.genState == "prompt_ready" })

        val skipped = applyTemplateToProject(empty, template, applySceneSkeleton = false)
        assertTrue(skipped.scenes.isEmpty())
        assertEquals("yemeni 3d film", skipped.styleLock)
    }

    @Test
    fun templatePackRoundTripsThroughText() {
        val list = listOf(
            templateFromProject(sampleProject(), "قالب 1"),
            templateFromProject(sampleProject(), "قالب 2")
        )
        val pack = buildTemplatePack(list, "حزمة الحلقات")
        assertTrue(pack.contains("حزمة الحلقات"))
        val back = readTemplatePack(pack)
        assertEquals(2, back.size)
        assertEquals("قالب 2", back[1].name)
        assertTrue(readTemplatePack("نص عادي بلا حزمة").isEmpty())
        assertTrue(readTemplatePack(null).isEmpty())
    }

    @Test
    fun qualityReportSummarisesRealCounts() {
        val project = sampleProject().copy(
            subtitlesSrt = formatSrt(listOf(SubtitleCue(0, 2000, "مرحبًا"))))
            .copy(
                scenes = listOf(
                    Scene(title = "أ", duration = 5, videoUri = "content://v1"),
                    Scene(title = "ب", duration = 7)
                ))
        val report = buildProjectQualityReport(project)
        assertTrue(report.contains("حلقة تجريبية"))
        assertTrue(report.contains("المشاهد: 2"))
        assertTrue(report.contains("مقاطع فيديو مرفقة: 1"))
        assertTrue(report.contains("الترجمة"))
        assertTrue(report.contains("720p") || report.contains("1080p"))
        assertNotEquals("", report)
    }

    @Test
    fun qualityReportSurvivesBrokenSrt() {
        val project = sampleProject().copy(subtitlesSrt = "نص ليس SRT")
        val report = buildProjectQualityReport(project)
        assertTrue(report.contains("تقري"))
        assertFalse(report.isEmpty())
    }
}
