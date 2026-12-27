package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioAssistantProTest {

    private fun project(): VideoProject = VideoProject(
        title = "اختبار المساعد",
        narration = "نص التعليق الطويل هنا بما يكفي لبناء ترجمة موقوتة للمشاهد كلها",
        musicVolume = 0.4f,
        scenes = listOf(
            Scene(title = "المشهد الأول", duration = 1),
            Scene(title = "المشهد الثاني", duration = 5,
                videoUri = "content://media/1")
        )
    )

    @Test
    fun auditFindsTheRealProblems() {
        val issues = analyzeProjectIssues(project())
        assertTrue(issues.any { it.fixId == AssistantFixes.FILL_PROMPTS })
        assertTrue(issues.any { it.id == "missing_media" })
        assertTrue(issues.any { it.fixId == AssistantFixes.FIX_SUBTITLES })
        assertTrue(issues.any { it.fixId == AssistantFixes.ENABLE_DUCKING })
        assertTrue(issues.any { it.fixId == AssistantFixes.ADD_MISSING_SCENE_TEXT })
        assertTrue(issues.any { it.fixId == AssistantFixes.BALANCE_SCENE_DURATIONS })
        // Highest severity must come first.
        assertTrue(issues.first().severity >= issues.last().severity)
    }

    @Test
    fun emptyProjectReportsTheBlockingIssueAndNothingElse() {
        val issues = analyzeProjectIssues(VideoProject(title = "فارغ"))
        assertEquals(1, issues.size)
        assertEquals(ISSUE_SEVERITY_HIGH, issues[0].severity)
        assertEquals("", issues[0].fixId)
    }

    @Test
    fun cleanProjectHasNoRepairableIssues() {
        val clean = VideoProject(
            title = "سليم",
            narration = "",
            ducking = true,
            renderMode = "fast",
            scenes = listOf(
                Scene(title = "أ", duration = 6, videoUri = "content://1",
                    videoPrompt = "prompt", voiceText = "نص")
            )
        )
        val issues = analyzeProjectIssues(clean)
        assertTrue(issues.none { it.fixId == AssistantFixes.FILL_PROMPTS })
        assertTrue(issues.none { it.id == "no_ducking" })
        assertTrue(issues.none { it.id == "missing_media" })
    }

    @Test
    fun fillPromptsWritesUsablePromptsForEveryScene() {
        val fixed = applyAssistantFix(project(), AssistantFixes.FILL_PROMPTS)
        assertTrue(fixed.scenes.all { it.videoPrompt.isNotBlank() })
        assertTrue(fixed.scenes.all { it.imagePrompt.isNotBlank() })
        assertTrue(fixed.scenes.all { it.genState == "prompt_ready" })
        assertTrue(fixed.scenes[0].videoPrompt.contains("المشهد الأول"))
        assertNotEquals(project(), fixed)
    }

    @Test
    fun fixSubtitlesBuildsTimedCaptionsFromNarration() {
        val fixed = applyAssistantFix(project(), AssistantFixes.FIX_SUBTITLES)
        assertTrue(fixed.subtitlesSrt.isNotBlank())
        assertTrue(fixed.subtitlesSrt.contains("-->"))
        assertTrue(fixed.subtitleBurnIn)
        // The generated captions must be valid when parsed back.
        val parsed = parseSrt(fixed.subtitlesSrt).first
        assertTrue(parsed.isNotEmpty())
        parsed.forEach { assertTrue(it.endMs > it.startMs) }
    }

    @Test
    fun singleFieldFixesAreExact() {
        val ducked = applyAssistantFix(project(), AssistantFixes.ENABLE_DUCKING)
        assertTrue(ducked.ducking)

        val fast = applyAssistantFix(project(), AssistantFixes.FAST_EXPORT)
        assertEquals("fast", fast.renderMode)
        assertEquals("720", fast.resolution)
        assertEquals(24, fast.fps)

        val balanced = applyAssistantFix(project(), AssistantFixes.BALANCE_SCENE_DURATIONS)
        assertTrue(balanced.scenes.all { it.duration >= 2 })

        val narrated = applyAssistantFix(project(), AssistantFixes.ADD_MISSING_SCENE_TEXT)
        assertTrue(narrated.scenes.all { it.voiceText.isNotBlank() })
    }

    @Test
    fun unknownFixIsANoOp() {
        val original = project()
        assertEquals(original, applyAssistantFix(original, "totally-unknown"))
        assertEquals(original, applyAssistantFix(original, ""))
    }

    @Test
    fun applyAllFixesCountsOnlyRealChanges() {
        val original = project()
        val issues = analyzeProjectIssues(original)
        val (fixed, applied) = applyAllAssistantFixes(original, issues)
        assertTrue(applied >= 3)
        assertNotEquals(original, fixed)
        assertTrue(fixed.scenes.all { it.videoPrompt.isNotBlank() })
        assertTrue(fixed.subtitlesSrt.isNotBlank())
        assertTrue(fixed.ducking)
        // Running again must be idempotent for the fields it touches.
        val again = applyAssistantFix(fixed, AssistantFixes.FILL_PROMPTS)
        assertEquals(fixed.scenes.map { it.videoPrompt },
            again.scenes.map { it.videoPrompt })
    }

    @Test
    fun chatReplyIsHonestAboutFindings() {
        val issues = analyzeProjectIssues(project())
        val reply = assistantIssuesReply("اختبار المساعد", issues)
        assertTrue(reply.contains("اختبار المساعد"))
        assertTrue(reply.contains("ملاحظة"))
        val clean = assistantIssuesReply("مشروع سليم", emptyList())
        assertTrue(clean.contains("لا ملاحظات"))
        assertFalse(clean.contains("ملاحظة:"))
    }

    @Test
    fun fixIdsAreUniqueAndNonBlank() {
        val ids = oneTapFixIds(analyzeProjectIssues(project()))
        assertTrue(ids.isNotEmpty())
        assertEquals(ids.size, ids.distinct().size)
        assertTrue(ids.all { it.isNotBlank() })
    }

    @Test
    fun promptsRespectPlatformAndLocks() {
        val vertical = project().copy(
            platform = "Shorts 9:16",
            style = "سينمائي",
            styleLock = "lock",
            forbiddenElements = "نصوص")
        val prompt = buildAssistantPrompt(vertical, vertical.scenes[0], 0)
        assertTrue(prompt.contains("عمودي"))
        assertTrue(prompt.contains("سينمائي"))
        assertTrue(prompt.contains("lock"))
        assertTrue(prompt.contains("نصوص"))
        val image = buildAssistantImagePrompt(vertical, vertical.scenes[0], 0)
        assertTrue(image.contains("عمودي"))
        assertTrue(image.contains("المشهد الأول"))
    }
}
