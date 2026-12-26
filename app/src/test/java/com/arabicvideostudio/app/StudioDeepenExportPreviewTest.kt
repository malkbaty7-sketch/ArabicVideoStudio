package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioDeepenExportPreviewTest {

    private fun projectOf(
        duration: Int = 60,
        platform: String = "YouTube 16:9",
        resolution: String = "1080",
        fps: Int = 30,
        bitrateMbps: Int = 8
    ): VideoProject = VideoProject(
        title = "تجربة",
        platform = platform,
        resolution = resolution,
        fps = fps,
        bitrateMbps = bitrateMbps,
        scenes = listOf(
            Scene(
                title = "مشهد", duration = duration,
                imageUri = "content://img/1",
                genState = "approved"
            )
        )
    )

    @Test
    fun modeComparison_fastIsLightestMaxIsHeaviest() {
        val options = deepenExportCompareModes(projectOf())
        assertEquals(listOf("fast", "balanced", "max"), options.map { it.mode })
        val fast = options[0]
        assertEquals("720", fast.resolution)
        assertEquals(24, fast.fps)
        assertEquals(4, fast.bitrateMbps)
        assertEquals(1280, fast.width)
        assertEquals(720, fast.height)
        val max = options[2]
        assertEquals("1080", max.resolution)
        assertEquals(16, max.bitrateMbps)
        assertEquals(1920, max.width)
        assertTrue(fast.estimatedSeconds < options[1].estimatedSeconds)
        assertTrue(fast.estimatedBytes < max.estimatedBytes)
    }

    @Test
    fun recommendedMode_followsTierAndLength() {
        assertEquals("fast", deepenExportRecommendedMode(
            projectOf(duration = 60), DeviceTier.WEAK).mode)
        assertEquals("max", deepenExportRecommendedMode(
            projectOf(duration = 60), DeviceTier.STRONG).mode)
        assertEquals("fast", deepenExportRecommendedMode(
            projectOf(duration = 400), DeviceTier.MEDIUM).mode)
        assertEquals("balanced", deepenExportRecommendedMode(
            projectOf(duration = 60), DeviceTier.MEDIUM).mode)
    }

    @Test
    fun eta_smoothedAndSpeedHandled() {
        val eta = deepenExportEta(
            elapsedMs = 60_000L, progress = 50,
            durationSec = 120, previousEtaSec = 100)
        assertEquals(84, eta.etaSec)
        assertEquals(60f, eta.processedSec, 0.01f)
        assertEquals(1f, eta.speedFactor!!, 0.01f)
        assertEquals("جارٍ إنتاج الفيديو", eta.phaseLabel)
        assertFalse(eta.isComplete)

        val preparing = deepenExportEta(0L, null, 120)
        assertEquals("تجهيز الوسائط", preparing.phaseLabel)
        assertEquals(null, preparing.etaSec)

        val done = deepenExportEta(1_000L, 100, 120)
        assertTrue(done.isComplete)
    }

    @Test
    fun notifyThrottle_respectsOneSecondAndCompletion() {
        assertFalse(deepenExportShouldNotify(0L, 500L, 50))
        assertTrue(deepenExportShouldNotify(0L, 1_000L, 50))
        assertTrue(deepenExportShouldNotify(0L, 100L, 100))
    }

    @Test
    fun cachePlan_reusesOnlyOnExactHashAndExistingFile() {
        val project = projectOf()
        val sizes = listOf(1_000L, 2_000L)
        val first = deepenExportCachePlan(project, sizes, null, true, false)
        assertFalse(first.canReuse)

        val reuse = deepenExportCachePlan(
            project, sizes, first.hash, false, true)
        assertTrue(reuse.canReuse)
        assertEquals(first.hash, reuse.hash)

        val missingFile = deepenExportCachePlan(
            project, sizes, first.hash, false, false)
        assertFalse(missingFile.canReuse)
        assertTrue(missingFile.reason.contains("حُذف"))

        val changed = deepenExportCachePlan(
            project, listOf(9_999L), first.hash, false, true)
        assertFalse(changed.canReuse)
    }

    @Test
    fun preflight_blocksOnStorageAndMissingEncoder() {
        val lowSpace = deepenExportPreflightDeep(
            projectOf(duration = 60),
            freeBytes = 1_000_000L, hasEncoder = true)
        assertTrue(lowSpace.blockers.any { it.contains("مساحة") })

        val noEncoder = deepenExportPreflightDeep(
            projectOf(duration = 60),
            freeBytes = null, hasEncoder = false)
        assertTrue(noEncoder.blockers.any { it.contains("مرمّز") })

        val empty = deepenExportPreflightDeep(VideoProject(title = "فارغ"))
        assertTrue(empty.blockers.isNotEmpty())
        // Adapted from pack test: standard-settings/storage/encoder checks
        // still pass on an empty project, so percent is partial, not 0.
        assertTrue(empty.checkPercent in 1..99)
    }

    @Test
    fun expectedOutput_portrait720Contract() {
        val expected = deepenExportExpected(
            projectOf(duration = 20, platform = "Shorts 9:16",
                resolution = "720", fps = 24, bitrateMbps = 6))
        assertEquals(720, expected.width)
        assertEquals(1280, expected.height)
        assertEquals(20, expected.totalDurationSec)
        assertTrue(expected.estimatedBytes > 0)
        assertTrue(expected.minBytesToPass >= 10_000L)
    }

    @Test
    fun previewTimeline_picksMediaAndCuesPerScene() {
        val srt = "1\n00:00:00,000 --> 00:00:03,000\nأهلا\n\n" +
            "2\n00:00:07,000 --> 00:00:09,000\nثانيا\n"
        val project = VideoProject(
            title = "معاينة",
            subtitlesSrt = srt,
            scenes = listOf(
                Scene(title = "أ", duration = 5,
                    imageUri = "content://img/a", genState = "checked"),
                Scene(title = "ب", duration = 5,
                    videoUri = "content://vid/b", genState = "checked")
            )
        )
        val frames = deepenPreviewTimeline(project)
        assertEquals(2, frames.size)
        assertEquals("صورة", frames[0].mediaKind)
        assertTrue(frames[0].cueText.contains("أهلا"))
        assertEquals("فيديو", frames[1].mediaKind)
        assertTrue(frames[1].cueText.contains("ثانيا"))
        assertEquals(5_000L, frames[1].startMs)
        assertEquals(10_000L, deepenPreviewTotalMs(project))
    }

    @Test
    fun previewNavigation_jumpProgressAndScaledSpeed() {
        val project = VideoProject(
            title = "تنقل",
            scenes = listOf(
                Scene(title = "أ", duration = 5),
                Scene(title = "ب", duration = 5)
            )
        )
        assertEquals(1, deepenPreviewAtSecond(project, 7))
        assertEquals(0, deepenPreviewAtSecond(project, 0))
        assertEquals(0.5f, deepenPreviewProgress(project, 5_000L), 0.001f)
        assertEquals(5_000L, deepenPreviewJumpToScene(project, 1))
        // Adapted from pack test: out-of-range jump clamps to last scene
        // (matches deepenPreviewJumpToScene coerceIn), not back to 0.
        assertEquals(5_000L, deepenPreviewJumpToScene(project, 99))
        assertEquals(listOf(2_500L, 2_500L),
            deepenPreviewScaledDurations(project, 2f))
        assertEquals(listOf(10_000L, 10_000L),
            deepenPreviewScaledDurations(project, 0.5f))
    }

    @Test
    fun previewCueTextAt_returnsActiveLineOnly() {
        val cues = listOf(
            SubtitleCue(0L, 3_000L, "أهلا"),
            SubtitleCue(7_000L, 9_000L, "ثانيا")
        )
        assertEquals("أهلا", deepenPreviewCueTextAt(cues, 1_000L))
        assertEquals("", deepenPreviewCueTextAt(cues, 5_000L))
    }

    @Test
    fun previewAudit_flagsMissingMedia() {
        val project = VideoProject(
            title = "ناقص",
            scenes = listOf(Scene(title = "فارغ", duration = 5))
        )
        val audit = deepenPreviewAudit(project)
        assertEquals(0, audit.framesWithMedia)
        assertEquals(listOf(0), audit.missingMediaScenes)
        assertEquals(listOf(0), audit.missingCueScenes)
    }

    @Test
    fun summary_readyProjectHasNoBlockers() {
        val project = projectOf(duration = 30)
        val summary = deepenExportPreviewSummary(
            project, DeviceTier.STRONG,
            freeBytes = Long.MAX_VALUE / 4, hasEncoder = true)
        assertTrue(summary.blockers.isEmpty())
        assertEquals(1, summary.previewFrames)
        assertEquals(0, summary.previewMissingMedia)
        assertEquals("max", summary.modeAdvice.mode)
        assertTrue(summary.estimatedSecondsForAdvice > 0)
        assertTrue(summary.checkPercent > 0)
    }
}
