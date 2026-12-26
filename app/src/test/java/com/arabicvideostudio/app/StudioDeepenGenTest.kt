package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// DeepGen pack tests (5.4).
class StudioDeepenGenTest {

    @Test
    fun board_countsStatesAndNext() {
        val project = VideoProject(
            title = "لوحة",
            scenes = listOf(
                Scene(title = "جاهز", duration = 5, genState = "approved"),
                Scene(title = "ينتظر", duration = 5, genState = "awaiting")
            )
        )
        val board = deepenGenBoard(project)
        assertEquals(1, board.approvedCount)
        assertEquals(50, board.progressPercent)
        assertEquals(1, board.nextSceneIndex)
        assertFalse(board.isComplete)
    }

    @Test
    fun gate_blocksIdeaWithoutPromptAndAwaitingWithoutClip() {
        val project = VideoProject(
            title = "بوابات",
            scenes = listOf(
                Scene(title = "فكرة", duration = 5, genState = "idea"),
                Scene(title = "ينتظر", duration = 5, genState = "awaiting"),
                Scene(title = "جاهز", duration = 5, genState = "prompt_ready",
                    imagePrompt = "منارة")
            )
        )
        assertFalse(deepenGenGate(project, 0)!!.canAdvance)
        assertFalse(deepenGenGate(project, 1)!!.canAdvance)
        assertTrue(deepenGenGate(project, 2)!!.canAdvance)
        assertEquals(listOf(0, 1),
            deepenGenBlockedScenes(project).map { it.sceneIndex })
    }

    @Test
    fun regenQueue_includesRedoAndFailedQuality() {
        val poor = Scene(title = "ضعيف", duration = 5,
            genState = "checked", videoUri = "content://v1",
            clipQualityJson = clipQualityToJson(ClipQuality(
                verdict = "poor", uri = "content://v1", checkedAtMs = 1L,
                durationMs = 5000L, width = 720, height = 1280, fps = 24f,
                bitrate = 1_000_000, motionScore = 0.1f, blackRatio = 0f,
                frozenRatio = 0.9f, sampledFrames = 8,
                issues = listOf("مجمد"))))
        val project = VideoProject(
            title = "إعادة",
            scenes = listOf(
                Scene(title = "إعادة", duration = 5, genState = "redo",
                    regenReasonKind = "manual", regenReason = "وجه مختلف"),
                poor
            )
        )
        val queue = deepenGenRegenQueue(project)
        assertEquals(listOf(0, 1), queue.map { it.sceneIndex })
        assertTrue(queue[0].reasonText.contains("وجه مختلف"))
        assertEquals("quality", queue[1].reasonKind)
    }

    @Test
    fun references_flagsMissingCharacterReference() {
        val project = VideoProject(
            title = "مراجع",
            scenes = listOf(
                Scene(title = "شخصية", duration = 5, needsCharacter = true),
                Scene(title = "مكان", duration = 5)
            )
        )
        val refs = deepenGenReferences(project)
        assertEquals(listOf(0), refs.missingScenes)
        assertFalse(refs.ready)
        val withRef = project.copy(characterRefUrisJson =
            uriListToJson(listOf("content://ref1")))
        assertTrue(deepenGenReferences(withRef).ready)
    }

    @Test
    fun bulkSend_includesPendingOnlyWithStyleLockAndNegative() {
        val project = VideoProject(
            title = "إرسال",
            platform = "Shorts 9:16",
            styleLock = "سينمائي يمني",
            forbiddenElements = "سيارات حديثة",
            scenes = listOf(
                Scene(title = "معلق", duration = 6,
                    genState = "prompt_ready",
                    imagePrompt = "منارة قديمة",
                    videoPrompt = "كاميرا تقترب"),
                Scene(title = "معتمد", duration = 6, genState = "approved",
                    imagePrompt = "لا يظهر")
            )
        )
        val text = deepenGenBulkSendText(project)
        assertTrue(text.contains("المشهد 1"))
        assertFalse(text.contains("لا يظهر"))
        assertTrue(text.contains("locked style"))
        assertTrue(text.contains("سيارات حديثة"))
        assertTrue(text.contains("9:16"))
    }

    @Test
    fun importReview_flagsDuplicatesLowConfidenceAndNewScenes() {
        val scenes = listOf(
            Scene(title = "١", duration = 5, genState = "awaiting"),
            Scene(title = "٢", duration = 5, genState = "approved",
                videoUri = "content://old")
        )
        val clips = listOf(
            ImportClipCandidate("content://1", "scene_01.mp4", 5_000L),
            ImportClipCandidate("content://2", "random.mp4", 5_000L),
            ImportClipCandidate("content://3", "extra.mp4", 9_000L)
        )
        val review = deepenGenImportReview(
            scenes, clips, assignments = listOf(0, 0, IMPORT_NEW_SCENE))
        assertEquals(listOf(0), review.duplicateTargets)
        assertEquals(1, review.toNewScenes)
        assertEquals(2, review.toExistingScenes)
        assertTrue(review.warnings.isNotEmpty())
        assertTrue(review.summary.contains("مراجعة الاستيراد"))
    }

    @Test
    fun statsSummary_countsAttempts() {
        val project = VideoProject(
            title = "إحصاء",
            genHistoryJson = genHistoryToJson(listOf(
                GenAttempt(sceneId = "a", platform = "Pavo",
                    sentAtMs = 0L, importedAtMs = 60_000L,
                    verdict = "approved"),
                GenAttempt(sceneId = "b", platform = "Pavo",
                    verdict = "rejected")
            ))
        )
        val summary = deepenGenStatsSummary(project)
        assertEquals(2, summary.attempts)
        assertEquals(1, summary.approved)
        assertEquals(50, summary.successRatePercent)
    }
}
