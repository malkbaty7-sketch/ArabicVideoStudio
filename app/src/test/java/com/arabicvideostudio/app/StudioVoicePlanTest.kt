package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioVoicePlanTest {

    private fun scenes(count: Int): List<Scene> = (1..count).map { i ->
        Scene(title = "مشهد $i", duration = 5, voiceText = "نص المشهد $i")
    }

    @Test
    fun oneAssignmentPerSceneForSingleRole() {
        val plan = buildSceneVoiceAssignments(
            scenes(3), "hadhrami", "narrator_boy14")
        assertEquals(3, plan.size)
        assertTrue(plan.all { it.roleId == "narrator_boy14" })
        assertTrue(plan.all { it.dialectId == "hadhrami" })
        assertEquals("narrator_boy14", taifVoiceRoleById("narrator_boy14").id)
        assertEquals(0, plan[0].sceneIndex)
        assertEquals(2, plan[2].sceneIndex)
        assertTrue(plan[0].labelAr.contains("حضرمي"))
    }

    @Test
    fun alternatingPlanUsesSeveralRoles() {
        val plan = buildSceneVoiceAssignments(
            scenes(4), "sanaani", "narrator_boy14", alternateRoles = true)
        assertEquals(4, plan.size)
        assertEquals(4, plan.map { it.roleId }.distinct().size)
        assertEquals(taifVoiceRoles[0].id, plan[0].roleId)
        assertEquals(taifVoiceRoles[1].id, plan[1].roleId)
    }

    @Test
    fun unknownIdsFallBackInsteadOfThrowing() {
        val plan = buildSceneVoiceAssignments(
            scenes(2), "لا-توجد", "لا-يوجد")
        assertEquals(2, plan.size)
        assertTrue(plan.all { it.presetId.isNotBlank() })
        assertTrue(plan.all { it.pitch > 0f && it.rate > 0f })
        assertEquals(taifDialectById("nope").id, taifDialects.last().id)
    }

    @Test
    fun applyingPlanWritesPerSceneVoicesAndLeadVoice() {
        val project = VideoProject(title = "حلقة", scenes = scenes(4))
        val plan = buildSceneVoiceAssignments(
            project.scenes, "adeni", "narrator_boy14", alternateRoles = true)
        val applied = applySceneVoiceAssignments(project, plan)
        assertEquals(4, applied.scenes.size)
        plan.forEach { assignment ->
            assertEquals(
                assignment.presetId,
                applied.scenes[assignment.sceneIndex].voicePreset)
        }
        assertEquals(plan[0].presetId, applied.voicePreset)
        assertEquals(plan[0].pitch, applied.voicePitch, 0.001f)
        assertEquals(plan[0].rate, applied.voiceRate, 0.001f)
        // Scene titles and text must be untouched by a voice pass.
        assertEquals("مشهد 1", applied.scenes[0].title)
        assertEquals("نص المشهد 1", applied.scenes[0].voiceText)
    }

    @Test
    fun emptyPlanLeavesProjectIdentical() {
        val project = VideoProject(title = "حلقة", scenes = scenes(2))
        assertEquals(project, applySceneVoiceAssignments(project, emptyList()))
    }

    @Test
    fun previewLineMentionsRoleAndDialect() {
        val line = taifPreviewLine("taizi", "elder_historian")
        assertTrue(line.contains("مؤرخ حكيم"))
        assertTrue(line.contains("تعزي"))
        assertTrue(line.isNotBlank())
    }

    @Test
    fun summaryAndHelpersAreSafe() {
        val plan = buildSceneVoiceAssignments(scenes(2), "fusha_warm", "king_character")
        assertTrue(voicePlanSummary(plan).contains("2"))
        assertTrue(voicePlanSummary(emptyList()).contains("لا خطة"))
        assertEquals(2, narratedSceneCount(scenes(2)))
        assertEquals(1, narratedSceneCount(
            listOf(Scene(title = "أ", voiceText = "نص"), Scene(title = "ب"))))
        assertTrue(sceneVoiceDiffers(Scene(title = "أ", voicePreset = "epic"), "story"))
        assertFalse(sceneVoiceDiffers(Scene(title = "أ", voicePreset = "story"), "story"))
        assertFalse(sceneVoiceDiffers(Scene(title = "أ"), "story"))
    }

    @Test
    fun roleHelpersCycleThroughEveryRole() {
        val size = taifVoiceRoles.size
        assertEquals(taifVoiceRoles[0].id, roleIdForScene(0))
        assertEquals(taifVoiceRoles[1].id, roleIdForScene(1))
        assertEquals(taifVoiceRoles[0].id, roleIdForScene(size))
        assertTrue(roleLabelForScene(0).isNotBlank())
        assertTrue(roleIdForScene(size * 3 + 2).isNotBlank())
    }
}
