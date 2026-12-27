package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioCinemaEngineTest {

    @Test
    fun projectGradeWinsOverSceneValues() {
        val scene = Scene(title = "أ", duration = 5,
            brightness = 0.3f, contrast = 0.7f, saturation = 1.4f)
        val graded = effectiveGrade(scene, VideoProject(title = "t",
            colorGrade = "yemeni_gold"))
        val preset = colorGradeById("yemeni_gold")
        assertEquals(preset.brightness, graded.brightness, 0.0001f)
        assertEquals(preset.contrast, graded.contrast, 0.0001f)
        assertEquals(preset.saturation, graded.saturation, 0.0001f)
        assertFalse(graded.isNeutral)
    }

    @Test
    fun noGradeKeepsManualSceneChannelsClamped() {
        val scene = Scene(title = "أ", duration = 5,
            brightness = 5f, contrast = -3f, saturation = 9f)
        val effective = effectiveGrade(scene, VideoProject(title = "t"))
        assertEquals(1f, effective.brightness, 0.0001f)
        assertEquals(0f, effective.contrast, 0.0001f)
        assertEquals(2f, effective.saturation, 0.0001f)

        val neutral = effectiveGrade(Scene(title = "أ", duration = 5),
            VideoProject(title = "t"))
        assertTrue(neutral.isNeutral)
    }

    @Test
    fun audioExportDurationMatchesTheRealTimeline() {
        val project = VideoProject(title = "t", scenes = listOf(
            Scene(title = "أ", duration = 10),
            Scene(title = "ب", duration = 20)))
        assertEquals(30, audioExportDurationSec(project))
        val withSlates = project.copy(
            introCardEnabled = true, introCardSeconds = 2f,
            outroCardEnabled = true, outroCardSeconds = 3f)
        assertEquals(35, audioExportDurationSec(withSlates))
        assertEquals(1, audioExportDurationSec(VideoProject(title = "t")))
    }

    @Test
    fun audioFileNameIsSafeAndMarkedAsPodcast() {
        val name = audioExportFileName(
            VideoProject(title = "حلقة / الأولى: تجربة"))
        assertTrue(name.endsWith("-podcast.m4a"))
        assertFalse(name.contains("/"))
        assertFalse(name.contains(":"))
        assertTrue(audioExportFileName(VideoProject(title = ""))
            .endsWith("-podcast.m4a"))
    }

    @Test
    fun storyboardGradeCoversEverySceneWithoutTouchingMedia() {
        val scenes = listOf(
            Scene(title = "أ", duration = 5, videoUri = "content://v1"),
            Scene(title = "ب", duration = 7, imageUri = "content://i1"))
        val graded = applyColorGrade(scenes, "high_contrast")
        assertEquals("content://v1", graded[0].videoUri)
        assertEquals("content://i1", graded[1].imageUri)
        assertEquals(1.3f, graded[0].contrast, 0.0001f)
        assertEquals(1.3f, graded[1].contrast, 0.0001f)
        assertEquals(5, graded[0].duration)
    }
}
