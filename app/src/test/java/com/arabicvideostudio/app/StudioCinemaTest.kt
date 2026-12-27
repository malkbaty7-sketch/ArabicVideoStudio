package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioCinemaTest {

    private fun scenes(vararg durations: Int): List<Scene> =
        durations.mapIndexed { index, seconds ->
            Scene(title = "مشهد ${index + 1}", duration = seconds)
        }

    @Test
    fun everyGradeMapsToTheSupportedChannels() {
        colorGrades.forEach { grade ->
            assertTrue(grade.brightness in -1f..1f)
            assertTrue(grade.contrast in 0f..2f)
            assertTrue(grade.saturation in 0f..2f)
        }
        assertEquals(6, colorGrades.size)
        assertTrue(colorGradeById("none").isIdentity)
        assertTrue(colorGradeById("does-not-exist").isIdentity)
    }

    @Test
    fun applyingAGradeRewritesAllScenes() {
        val graded = applyColorGrade(scenes(5, 7), "yemeni_gold")
        assertTrue(graded.all { it.saturation > 1.1f && it.contrast > 1.1f })
        // After grading, no scene differs from the chosen preset any more.
        assertEquals(0, scenesDifferingFromGrade(graded, "yemeni_gold"))
        val summary = colorGradeSummaryAr(graded, "yemeni_gold")
        assertTrue(summary.contains("ذهبي"))
        assertTrue(summary.contains("0 من 2"))
        assertTrue(colorGradeSummaryAr(graded, "none").contains("بلا تلوين"))
    }

    @Test
    fun chaptersFollowRealDurations() {
        val chapters = buildChapters(scenes(30, 45, 60))
        assertEquals(3, chapters.size)
        assertEquals(0, chapters[0].startSec)
        assertEquals(30, chapters[1].startSec)
        assertEquals(75, chapters[2].startSec)
        assertEquals("00:00 مشهد 1", chapters[0].timestamp + " مشهد 1")
        assertTrue(chaptersText(scenes(30, 45, 60)).startsWith("00:00"))
    }

    @Test
    fun chaptersReportRealYouTubeRuleViolations() {
        assertTrue(chapterWarnings(scenes(5, 6)).any { it.contains("3 فصول") })
        assertTrue(chapterWarnings(scenes(4, 30, 30))
            .any { it.contains("أقصر من 10") })
        val clean = chapterWarnings(scenes(30, 30, 30))
        assertTrue(clean.isEmpty())
        assertFalse(chaptersClipboardText(scenes(30, 30, 30)).contains("ملاحظات"))
        assertTrue(chaptersClipboardText(scenes(30, 30))
            .contains("ملاحظات"))
        assertEquals("", chaptersClipboardText(emptyList()))
    }

    @Test
    fun safeZonesMatchEachPlatform() {
        val shorts = safeZoneGuides("Shorts 9:16")
        assertEquals(3, shorts.size)
        assertTrue(shorts.any { it.vertical })
        val youtube = safeZoneGuides("YouTube 16:9")
        assertEquals(2, youtube.size)
        assertTrue(youtube.none { it.vertical })
        assertEquals(1, safeZoneGuides("Square 1:1").size)
    }

    @Test
    fun subtitleWarningFiresOnlyWhenTheCaptionIsBehindTheUI() {
        // Portrait: a bottom caption sits in the app's caption block.
        assertTrue(subtitleAnchorUnsafe("Shorts 9:16", "bottom"))
        assertFalse(subtitleAnchorUnsafe("Shorts 9:16", "center"))
        // Landscape: the bottom anchor is well above the progress bar.
        assertFalse(subtitleAnchorUnsafe("YouTube 16:9", "bottom"))
        assertTrue(subtitleSafetyWarningArSafelyContains("Shorts 9:16", "bottom"))
        assertEquals("", subtitleSafeZoneWarningAr("YouTube 16:9", "bottom"))
    }

    private fun subtitleSafetyWarningArSafelyContains(
        platform: String,
        position: String
    ): Boolean = subtitleSafeZoneWarningAr(platform, position).contains("موضع")

    @Test
    fun slatePlanHonoursSettingsAndFallsBackToRealText() {
        val project = VideoProject(title = "الحلقة الأولى")
        val off = buildSlatePlan(project)
        assertFalse(off.hasIntro)
        assertFalse(off.hasOutro)
        assertEquals(0L, off.extraMs)
        assertTrue(slateSummaryAr(off).contains("بلا مقدمة"))

        val on = buildSlatePlan(project.copy(
            introCardEnabled = true, introCardSeconds = 2f,
            outroCardEnabled = true, outroCardSeconds = 4f,
            outroCtaText = "اشترك الآن", brandText = "قناة حضرموت"))
        assertTrue(on.hasIntro)
        assertEquals(2000L, on.introMs)
        assertEquals(4000L, on.outroMs)
        assertEquals(6000L, on.extraMs)
        assertEquals("الحلقة الأولى", on.titleText)
        assertEquals("اشترك الآن", on.ctaText)
        assertTrue(slateSummaryAr(on).contains("اشترك الآن"))
    }

    @Test
    fun slateDurationsAreClampedAndCounted() {
        val project = VideoProject(
            title = "اختبار",
            introCardEnabled = true, introCardSeconds = 99f,
            outroCardEnabled = true, outroCardSeconds = 0.1f)
        val plan = buildSlatePlan(project)
        assertEquals(8000L, plan.introMs)
        assertTrue(plan.hasOutro) // clamped up to 1 second, not disabled
        assertEquals(9000L, plan.extraMs)
        val list = scenes(20, 20, 20)
        assertEquals(69, totalDurationWithSlates(list, plan))
        assertEquals(13, slateSharePercent(list, plan))
    }

    @Test
    fun chaptersShiftWithTheIntroCard() {
        val list = scenes(30, 45)
        val plan = buildSlatePlan(VideoProject(title = "x",
            introCardEnabled = true, introCardSeconds = 3f))
        val shifted = chaptersWithSlates(list, plan)
        assertEquals(3, shifted[0].startSec)
        assertEquals(33, shifted[1].startSec)
        assertEquals(listOf(3, 33), slateShiftedSceneStarts(list, plan))
    }
}
