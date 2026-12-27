package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioRepurposeTest {

    private fun srt(vararg lines: String): String = formatSrt(
        lines.mapIndexed { index, text ->
            SubtitleCue(index * 2000L, index * 2000L + 1800L, text)
        })

    @Test
    fun portraitCopyChangesPlatformSizeAndFraming() {
        val project = VideoProject(
            title = "حلقة طويلة", platform = "YouTube 16:9",
            resolution = "720", frameLayout = "crop",
            scenes = listOf(Scene(title = "أ", duration = 20)))
        val (copy, changes) = buildRepurposedProject(project, "Shorts 9:16")
        assertEquals("Shorts 9:16", copy.platform)
        assertEquals("1080", copy.resolution)
        assertEquals("fit", copy.frameLayout)
        assertEquals(1, copy.scenes.size)
        assertEquals(project.scenes[0].id, copy.scenes[0].id)
        assertTrue(changes.any { it.contains("المنصة") })
        assertTrue(changes.any { it.contains("1920") || it.contains("×") })
        assertTrue(changes.any { it.contains("احتواء") })
        assertTrue(repurposeSummaryAr(changes).isNotBlank())
    }

    @Test
    fun captionsAreRewrappedForPortraitWidth() {
        val long = "هذا سطر طويل جدًا يحتاج إلى إعادة لفّه قبل النشر على الشورتس"
        val project = VideoProject(
            title = "t", platform = "YouTube 16:9",
            subtitlesSrt = srt(long), subtitleScale = 1f,
            subtitlePosition = "bottom",
            scenes = listOf(Scene(title = "أ", duration = 20)))
        val (copy, changes) = buildRepurposedProject(project, "Shorts 9:16")
        val cues = parseSrt(copy.subtitlesSrt).first
        assertTrue(cues.isNotEmpty())
        cues.forEach { cue ->
            cue.text.split("\n").forEach { line ->
                assertTrue(
                    "line too long: $line",
                    captionCharCount(line) <= portraitCaptionRules.maxCharsPerLine)
            }
        }
        assertTrue(changes.any { it.contains("الترجمة") })
        // Bottom captions in portrait are moved out of the app UI area.
        assertEquals("center", copy.subtitlePosition)
        assertTrue(copy.subtitleScale >= 1.15f)
    }

    @Test
    fun landscapeCopyCropsAndKeepsCaptions() {
        val project = VideoProject(
            title = "t", platform = "Shorts 9:16", resolution = "1080",
            frameLayout = "fit", subtitlesSrt = srt("نص قصير"),
            scenes = listOf(Scene(title = "أ", duration = 12)))
        val (copy, changes) = buildRepurposedProject(project, "YouTube 16:9")
        assertEquals("YouTube 16:9", copy.platform)
        assertEquals("crop", copy.frameLayout)
        assertEquals("1080", copy.resolution)
        assertTrue(changes.any { it.contains("قصّ") })
        assertTrue(copy.subtitlesSrt.contains("نص قصير"))
    }

    @Test
    fun repurposingTheSamePlatformIsANoOpForMedia() {
        val project = VideoProject(
            title = "t", platform = "YouTube 16:9",
            scenes = listOf(Scene(title = "أ", duration = 5)))
        val (copy, changes) = buildRepurposedProject(project, "YouTube 16:9")
        assertEquals(project.platform, copy.platform)
        assertTrue(copy.scenes == project.scenes)
        assertTrue(repurposeSummaryAr(changes).let { it.isNotBlank() })
        assertEquals("لا تغيير: المشروع مهيأ لهذه المنصة أصلًا",
            repurposeSummaryAr(emptyList()))
    }

    @Test
    fun shortScenesAreReportedNotSilentlyChanged() {
        val project = VideoProject(
            title = "t", platform = "YouTube 16:9",
            scenes = listOf(Scene(title = "أ", duration = 1)))
        val (copy, changes) = buildRepurposedProject(project, "Shorts 9:16")
        assertEquals(1, copy.scenes[0].duration)
        assertTrue(changes.any { it.contains("أقصر من") })
    }

    @Test
    fun oppositePlatformsAndGuard() {
        assertEquals("YouTube 16:9", oppositePlatform("Shorts 9:16"))
        assertEquals("Shorts 9:16", oppositePlatform("YouTube 16:9"))
        assertEquals("Shorts 9:16", oppositePlatform("Square 1:1"))
        assertTrue(canRepurpose(VideoProject(title = "t",
            scenes = listOf(Scene(title = "أ", duration = 2)))))
        assertFalse(canRepurpose(VideoProject(title = "t")))
    }

    // --- split / trim -------------------------------------------------------

    @Test
    fun splittingASceneAtThePlayheadKeepsBothHalvesUsable() {
        val scene = Scene(title = "مشهد", duration = 10, trimStartSec = 2f,
            videoUri = "content://v")
        val split = splitSceneAt(scene, 4000)!!
        assertEquals(4, split.first.duration)
        assertEquals(6, split.second.duration)
        assertEquals(2f, split.first.trimStartSec, 0.001f)
        // The second half must start 4 s deeper inside the source clip.
        assertEquals(6f, split.second.trimStartSec, 0.001f)
        assertTrue(split.second.id.startsWith(scene.id))
    }

    @Test
    fun splittingRefusesEdgeCasesAndLockedScenes() {
        val scene = Scene(title = "م", duration = 5)
        assertNull(splitSceneAt(scene, 0))
        assertNull(splitSceneAt(scene, 5000))
        assertNull(splitSceneAt(scene, 200))
        assertNull(splitSceneAt(scene.copy(locked = true), 2000))
        assertNotNull(splitSceneAt(scene, 2000))
    }

    @Test
    fun splittingTheProjectInsertsTheNewSceneInPlace() {
        val project = VideoProject(title = "t", scenes = listOf(
            Scene(title = "أ", duration = 6),
            Scene(title = "ب", duration = 6)))
        val (updated, label) = splitProjectAt(project, 9000)!!
        assertEquals(3, updated.scenes.size)
        assertEquals("ب", updated.scenes[1].title)
        assertEquals(3, updated.scenes[1].duration)
        assertEquals(3, updated.scenes[2].duration)
        assertTrue(label.contains("قُسّم"))
        assertNull(splitProjectAt(project, 100_000))
    }

    @Test
    fun trimmingIsClampedAndRespectsLocks() {
        val scene = Scene(title = "م", duration = 10)
        assertEquals(3, trimSceneDuration(scene, 3).duration)
        assertEquals(1, trimSceneDuration(scene, -5).duration)
        assertEquals(600, trimSceneDuration(scene, 5000).duration)
        assertEquals(10, trimSceneDuration(scene.copy(locked = true), 3).duration)
    }

    @Test
    fun captionsAreRetimedWhenASplitCutsThroughThem() {
        val cues = listOf(
            SubtitleCue(0, 1000, "أ"),
            SubtitleCue(2000, 6000, "ب"),
            SubtitleCue(6000, 8000, "ج"))

        val retimed = retimeCuesAfterSplit(cues, 4000)
        assertEquals(3, retimed.size)
        assertEquals(4000L, retimed[1].endMs)
        assertEquals(6000L, retimed[2].startMs)
        // A split exactly on a cue boundary changes nothing.
        assertEquals(cues, retimeCuesAfterSplit(cues, 1000))
        assertTrue(retimeCuesAfterSplit(emptyList(), 1000).isEmpty())
    }
}
