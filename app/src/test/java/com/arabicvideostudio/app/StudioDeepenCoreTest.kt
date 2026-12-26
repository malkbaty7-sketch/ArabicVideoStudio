package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioDeepenCoreTest {

    @Test
    fun history_pushUndoRedoRoundTrip() {
        val scenesA = listOf(Scene(title = "أ", duration = 5))
        val scenesB = listOf(Scene(title = "ب", duration = 5))

        var history = DeepCoreHistory()
        assertFalse(deepenCoreCanUndo(history))
        assertFalse(deepenCoreCanRedo(history))

        history = deepenCorePushHistory(history, scenesA)
        assertTrue(deepenCoreCanUndo(history))
        assertTrue(history.redoStack.isEmpty())

        val undoResult = deepenCoreUndo(history, scenesB)!!
        assertEquals(scenesA, undoResult.first)
        assertTrue(deepenCoreCanRedo(undoResult.second))

        val redoResult = deepenCoreRedo(undoResult.second, scenesA)!!
        assertEquals(scenesB, redoResult.first)
        assertTrue(deepenCoreCanUndo(redoResult.second))
    }

    @Test
    fun history_capKeepsLast50() {
        var history = DeepCoreHistory()
        repeat(55) { step ->
            history = deepenCorePushHistory(
                history,
                listOf(Scene(title = "س$step", duration = 5))
            )
        }
        assertEquals(50, history.undoStack.size)
    }

    @Test
    fun merge_combinesDurationsAndPrompts() {
        val first = Scene(
            title = "أول", duration = 5,
            imagePrompt = "برومبت أول"
        )
        val second = Scene(
            title = "ثان", duration = 7,
            videoPrompt = "برومبت فيديو ثان",
            notes = "ملاحظة ثانية"
        )
        val scenes = listOf(first, second)
        val preview = deepenCoreMergePreview(scenes, 0)
        assertTrue(preview.valid)
        assertEquals(12, preview.newDurationSec)
        assertEquals(0, preview.lostSec)

        val merged = deepenCoreMergeScenes(scenes, 0)
        assertEquals(1, merged.size)
        assertEquals(12, merged[0].duration)
        assertEquals("برومبت أول", merged[0].imagePrompt)
        assertEquals("برومبت فيديو ثان", merged[0].videoPrompt)
        assertTrue(merged[0].notes.contains("ملاحظة ثانية"))
    }

    @Test
    fun merge_lockedSceneIsNeverMerged() {
        val scenes = listOf(
            Scene(title = "مقفل", duration = 5, locked = true),
            Scene(title = "عادي", duration = 5)
        )
        assertEquals(scenes, deepenCoreMergeScenes(scenes, 0))
    }

    @Test
    fun merge_capsAt600AndReportsLoss() {
        val scenes = listOf(
            Scene(title = "أ", duration = 400),
            Scene(title = "ب", duration = 400)
        )
        val preview = deepenCoreMergePreview(scenes, 0)
        assertEquals(600, preview.newDurationSec)
        assertEquals(200, preview.lostSec)
        assertEquals(
            600,
            deepenCoreMergeScenes(scenes, 0)[0].duration
        )
    }

    @Test
    fun scaledDurations_skipLockedScenes() {
        val scenes = listOf(
            Scene(duration = 10),
            Scene(duration = 10, locked = true)
        )
        assertEquals(
            listOf(20, 10),
            deepenCoreScaledDurations(scenes, 200)
        )
    }

    @Test
    fun duplicateIds_mustBeFreshAndUnique() {
        val original = listOf(Scene(title = "أ", duration = 5))
        val copy = original[0].copy(
            id = "new-id"
        )
        assertTrue(
            deepenCoreIdsAreFresh(original, listOf(copy))
        )
        assertFalse(
            deepenCoreIdsAreFresh(original, listOf(original[0]))
        )
        assertFalse(
            deepenCoreIdsAreFresh(
                original,
                listOf(copy, copy)
            )
        )
    }

    @Test
    fun recovery_skipsCorruptAndDuplicateCandidates() {
        val valid = VideoProject(
            id = "ok-1", title = "سليم",
            scenes = listOf(Scene(duration = 5))
        )
        val duplicateIds = listOf(
            VideoProject(id = "dup", title = "أ"),
            VideoProject(id = "dup", title = "ب")
        )
        val pick = deepenCorePickRecovery(
            listOf(
                "تالف" to "{not json",
                "مكرر" to serializeProjects(duplicateIds),
                "احتياطي سليم" to serializeProjects(listOf(valid))
            )
        )
        assertEquals("احتياطي سليم", pick.source)
        assertEquals(1, pick.projects.size)
        assertEquals("سليم", pick.projects[0].title)
    }

    @Test
    fun recovery_allBadReturnsNone() {
        val pick = deepenCorePickRecovery(
            listOf("أ" to null, "ب" to "  ", "ج" to "{broken")
        )
        assertEquals("none", pick.source)
        assertTrue(pick.projects.isEmpty())
    }

    @Test
    fun contrastAudit_primaryTextPassesOnBrandDark() {
        val audit = deepenCoreContrastAudit(
            BRAND_THEME_ID, dark = true
        )
        assertEquals(4, audit.pairs.size)
        assertTrue(audit.pairs.first().passes)
        assertTrue(audit.minRatio > 1.0)
        assertEquals(
            studioThemes.size,
            deepenCoreAllThemesAudit(dark = true).size
        )
    }

    @Test
    fun settingsPreview_listsOnlyChangedFields() {
        val before = AppSettings(
            defaultResolution = "1080", defaultFps = 30)
        val after = before.copy(
            defaultResolution = "720",
            defaultFps = 24
        )
        val lines = deepenCoreSettingsPreview(before, after)
        assertTrue(lines.any { it.contains("الدقة") && it.contains("720") })
        assertTrue(lines.any { it.contains("الإطارات") && it.contains("24") })
        assertTrue(lines.none { it.contains("اللغة") })
        assertTrue(
            deepenCoreSettingsPreview(before, before).isEmpty()
        )
    }

    @Test
    fun effectsPlan_motionOnlyCountsForImages() {
        val project = VideoProject(
            title = "مؤثرات",
            scenes = listOf(
                Scene(
                    title = "صورة متحركة", duration = 5,
                    motion = "zoom_in",
                    imageUri = "content://img",
                    preferredMedia = "image"
                ),
                Scene(
                    title = "فيديو", duration = 5,
                    motion = "zoom_in",
                    videoUri = "content://vid",
                    preferredMedia = "video"
                ),
                Scene(
                    title = "مفلتر", duration = 5,
                    brightness = 0.5f,
                    imageUri = "content://img2",
                    preferredMedia = "image"
                )
            )
        )
        val summary = deepenCoreEffectPlan(project)
        assertTrue(summary.plan[0].needsEffects)
        assertTrue(
            summary.plan[0].reasons.any { it.contains("حركة") }
        )
        assertFalse(summary.plan[1].needsEffects)
        assertTrue(
            summary.plan[2].reasons.any { it.contains("فلتر") }
        )
        assertEquals(1, summary.identityScenes)
    }

    @Test
    fun cueOps_splitMergeShiftClampRetime() {
        val cues = listOf(
            SubtitleCue(0L, 4_000L, "كلمة أولى كلمة ثانية"),
            SubtitleCue(4_000L, 7_000L, "سطر ثان"),
            SubtitleCue(9_000L, 15_000L, "متجاوز الحد")
        )

        val split = deepenCoreSplitCueAt(cues, 0)
        assertTrue(split.applied)
        assertEquals(4, split.cues.size)

        val merged = deepenCoreMergeCueAt(cues, 0)
        assertTrue(merged.applied)
        assertEquals(2, merged.cues.size)

        val noSplit = deepenCoreSplitCueAt(
            listOf(SubtitleCue(0L, 100L, "x")), 0
        )
        assertFalse(noSplit.applied)

        val shifted = deepenCoreShiftCuesFrom(cues, 1, 500L)
        assertTrue(shifted.applied)
        assertEquals(4_500L, shifted.cues[1].startMs)
        assertEquals(0L, shifted.cues[0].startMs)

        val clamped = deepenCoreClampCues(cues, 10_000L)
        assertEquals(10_000L, clamped.last().endMs)

        val scenes = listOf(
            Scene(duration = 5),
            Scene(duration = 5)
        )
        val spanning = listOf(SubtitleCue(4_000L, 7_000L, "عابر"))
        val retimed = deepenCoreRetimedToScenes(spanning, scenes)
        assertEquals(5_000L, retimed[0].endMs)
    }

    @Test
    fun dspStats_identityChainChangesNothing() {
        val project = VideoProject(
            title = "صوت نقي",
            voiceEq = "none",
            voiceEcho = 0f,
            voiceReverb = 0f,
            voiceGate = false,
            voiceCompress = false,
            voiceDeEss = false,
            scenes = listOf(Scene(duration = 5))
        )
        val samples = FloatArray(8_000) { 0.25f }
        val stats = deepenCoreVoicePreviewStats(
            samples, 8_000, project
        )
        assertFalse(stats.changed)
        assertEquals(
            stats.inputPeakDb,
            stats.outputPeakDb,
            0.001
        )
        assertEquals(8_000, stats.sampleCount)
    }

    @Test
    fun dspStats_activeChainReportsLevels() {
        val project = VideoProject(
            title = "صوت معالج",
            voiceEq = "cinematic",
            voiceGate = true,
            voiceCompress = true,
            scenes = listOf(Scene(duration = 5))
        )
        val stats = deepenCoreVoicePreviewStats(
            FloatArray(8_000) { 0.25f }, 8_000, project
        )
        assertTrue(stats.outputPeakDb > -96.0)
        assertTrue(stats.sampleRate == 8_000)
    }

    @Test
    fun assistantSimulation_runsOfflineTurns() {
        val script = deepenCoreSimulateAssistant(
            listOf("وثائقي عن مدينة تاريخية 60 ثانية")
        )
        assertEquals(1, script.turns.size)
        assertTrue(script.turns[0].reply.isNotBlank())
        assertEquals(
            AssistantStage.PLAN_PROPOSED,
            script.finalDraft.stage
        )

        val empty = deepenCoreSimulateAssistant(emptyList())
        assertTrue(empty.turns.isEmpty())
        assertEquals(
            AssistantStage.IDLE,
            empty.finalDraft.stage
        )
    }

    @Test
    fun recipePreview_projectsSceneCountsByMode() {
        val project = VideoProject(
            title = "مشروعي",
            scenes = listOf(
                Scene(duration = 5),
                Scene(duration = 5)
            )
        )
        val append = deepenCoreRecipePreview(
            project, "recipe_documentary", "append"
        )
        assertTrue(append.recipeScenes > 0)
        assertEquals(
            2 + append.recipeScenes,
            append.projectedScenes
        )

        val defaults = deepenCoreRecipePreview(
            project, "recipe_documentary", "defaults"
        )
        assertEquals(2, defaults.projectedScenes)

        val replace = deepenCoreRecipePreview(
            project, "recipe_documentary", "replace"
        )
        assertEquals(append.recipeScenes, replace.projectedScenes)
        assertTrue(replace.label.contains("وثائقي"))
    }
}
