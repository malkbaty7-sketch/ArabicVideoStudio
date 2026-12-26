package com.arabicvideostudio.app

import org.junit.Assert.*
import org.junit.Test

class StudioLogicTest {

    // ---------- formatDuration ----------

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("00:00", formatDuration(0))
        assertEquals("01:05", formatDuration(65))
        assertEquals("01:01:01", formatDuration(3661))
        assertEquals("00:00", formatDuration(-5))
    }

    @Test
    fun formatDuration_padsAndRollsOver() {
        assertEquals("00:59", formatDuration(59))
        assertEquals("01:00", formatDuration(60))
        assertEquals("59:59", formatDuration(3599))
        assertEquals("01:00:00", formatDuration(3600))
        assertEquals("10:00:00", formatDuration(36000))
    }

    // ---------- outputSizeForPlatform ----------

    @Test
    fun outputSizeForPlatform_matchesPlatform() {
        assertEquals(1920 to 1080, outputSizeForPlatform("YouTube 16:9"))
        assertEquals(1080 to 1920, outputSizeForPlatform("Shorts 9:16"))
        assertEquals(1920 to 1080, outputSizeForPlatform("أي منصة أخرى"))
    }

    @Test
    fun outputSizeForPlatform_defaultsToLandscape() {
        assertEquals(1920 to 1080, outputSizeForPlatform(""))
        assertEquals(1080 to 1920, outputSizeForPlatform("TikTok 9:16"))
        assertEquals(1080 to 1920, outputSizeForPlatform("9:16"))
    }

    // ---------- outputSizeFor ----------

    @Test
    fun outputSizeFor_720pLandscapeAndPortrait() {
        assertEquals(1280 to 720, outputSizeFor("YouTube 16:9", "720"))
        assertEquals(720 to 1280, outputSizeFor("Shorts 9:16", "720"))
        assertEquals(1280 to 720, outputSizeFor("منصة غير معروفة", "720"))
    }

    @Test
    fun outputSizeFor_non720FallsBackTo1080p() {
        assertEquals(1920 to 1080, outputSizeFor("YouTube 16:9", "1080"))
        assertEquals(1080 to 1920, outputSizeFor("Shorts 9:16", "1080"))
        assertEquals(1920 to 1080, outputSizeFor("YouTube 16:9", ""))
        assertEquals(1080 to 1920, outputSizeFor("Shorts 9:16", "4K"))
        assertEquals(1920 to 1080, outputSizeFor("", "anything"))
    }

    // ---------- parseSrt ----------

    @Test
    fun parseSrt_parsesStandardBlocks() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,500
            مرحبا بالعالم

            2
            00:00:04,000 --> 00:00:06,250
            السطر الثاني
        """.trimIndent()

        val (cues, errors) = parseSrt(srt)

        assertTrue("expected no errors, got $errors", errors.isEmpty())
        assertEquals(2, cues.size)
        assertEquals(SubtitleCue(1000L, 3500L, "مرحبا بالعالم"), cues[0])
        assertEquals(SubtitleCue(4000L, 6250L, "السطر الثاني"), cues[1])
    }

    @Test
    fun parseSrt_parsesHoursMinutesAndMillis() {
        val srt = "1\n01:02:03,004 --> 01:02:05,999\nنص"

        val (cues, errors) = parseSrt(srt)

        assertTrue(errors.isEmpty())
        assertEquals(1, cues.size)
        assertEquals(3723004L, cues[0].startMs)
        assertEquals(3725999L, cues[0].endMs)
        assertEquals("نص", cues[0].text)
    }

    @Test
    fun parseSrt_keepsMultiLineText() {
        val srt = "1\n00:00:00,000 --> 00:00:02,000\nالسطر الأول\nالسطر الثاني"

        val (cues, errors) = parseSrt(srt)

        assertTrue(errors.isEmpty())
        assertEquals(1, cues.size)
        assertEquals("السطر الأول\nالسطر الثاني", cues[0].text)
    }

    @Test
    fun parseSrt_emptyInputGivesNoCuesNoErrors() {
        val (cues, errors) = parseSrt("")

        assertTrue(cues.isEmpty())
        assertTrue(errors.isEmpty())
    }

    @Test
    fun parseSrt_reportsMalformedBlockAndKeepsValidCues() {
        val srt = """
            1
            ليست طابعا زمنيا
            نص تالف

            2
            00:00:05,000 --> 00:00:07,000
            نص سليم
        """.trimIndent()

        val (cues, errors) = parseSrt(srt)

        assertTrue("malformed block should be reported", errors.isNotEmpty())
        assertEquals(1, cues.size)
        assertEquals(SubtitleCue(5000L, 7000L, "نص سليم"), cues[0])
    }

    @Test
    fun parseSrt_handlesCrLfLineEndings() {
        val srt = "1\r\n00:00:01,000 --> 00:00:02,000\r\nنص\r\n"

        val (cues, errors) = parseSrt(srt)

        assertTrue("expected no errors, got $errors", errors.isEmpty())
        assertEquals(listOf(SubtitleCue(1000L, 2000L, "نص")), cues)
    }

    // ---------- formatSrt ----------

    @Test
    fun formatSrt_producesStandardSrtWithCommaMillis() {
        val cues = listOf(
            SubtitleCue(1000L, 3500L, "مرحبا بالعالم"),
            SubtitleCue(4000L, 6250L, "السطر الثاني")
        )

        val expected = """
            1
            00:00:01,000 --> 00:00:03,500
            مرحبا بالعالم

            2
            00:00:04,000 --> 00:00:06,250
            السطر الثاني
        """.trimIndent()

        // Trailing blank line(s) after the last cue are optional in SRT.
        assertEquals(expected, formatSrt(cues).trimEnd())
    }

    @Test
    fun formatSrt_padsHoursAndMillis() {
        val srt = formatSrt(listOf(SubtitleCue(3661001L, 3723004L, "نص")))

        assertTrue(srt.contains("01:01:01,001 --> 01:02:03,004"))
        assertFalse("millis must use a comma, not a dot", srt.contains(".001"))
    }

    @Test
    fun formatSrt_emptyListGivesEmptyString() {
        assertEquals("", formatSrt(emptyList()).trim())
    }

    @Test
    fun srt_roundTripPreservesCues() {
        val cues = listOf(
            SubtitleCue(0L, 1500L, "الأول"),
            SubtitleCue(2000L, 4750L, "الثاني\nعلى سطرين"),
            SubtitleCue(3600000L, 3602500L, "الثالث")
        )

        val (parsed, errors) = parseSrt(formatSrt(cues))

        assertTrue("expected no errors, got $errors", errors.isEmpty())
        assertEquals(cues, parsed)
    }

    // ---------- cueAt ----------

    @Test
    fun cueAt_findsActiveCue() {
        val cues = listOf(
            SubtitleCue(1000L, 3000L, "الأول"),
            SubtitleCue(4000L, 6000L, "الثاني")
        )

        assertEquals("الأول", cueAt(cues, 1000L)?.text)
        assertEquals("الأول", cueAt(cues, 2000L)?.text)
        assertEquals("الأول", cueAt(cues, 2999L)?.text)
        assertEquals("الثاني", cueAt(cues, 4000L)?.text)
        assertEquals("الثاني", cueAt(cues, 5999L)?.text)
    }

    @Test
    fun cueAt_returnsNullOutsideCues() {
        val cues = listOf(
            SubtitleCue(1000L, 3000L, "الأول"),
            SubtitleCue(4000L, 6000L, "الثاني")
        )

        assertNull(cueAt(cues, 0L))
        assertNull(cueAt(cues, 999L))
        assertNull(cueAt(cues, 3500L))
        assertNull(cueAt(cues, 6001L))
        assertNull(cueAt(emptyList(), 1000L))
    }

    // ---------- buildImagePrompt / buildVideoPrompt ----------

    @Test
    fun buildImagePrompt_containsStyleAndSceneTitle() {
        val project = VideoProject(title = "ملوك اليمن", style = "سينمائي واقعي")
        val scene = Scene(title = "قصر الملك عند الفجر")

        val prompt = buildImagePrompt(project, scene)

        assertTrue(prompt.isNotBlank())
        assertTrue("prompt should contain the project style", prompt.contains("سينمائي واقعي"))
        assertTrue("prompt should contain the scene title", prompt.contains("قصر الملك عند الفجر"))
    }

    @Test
    fun buildVideoPrompt_containsStyleAndSceneTitle() {
        val project = VideoProject(title = "ملوك اليمن", style = "رسوم متحركة ثلاثية الأبعاد")
        val scene = Scene(title = "معركة على أسوار المدينة")

        val prompt = buildVideoPrompt(project, scene)

        assertTrue(prompt.isNotBlank())
        assertTrue("prompt should contain the project style", prompt.contains("رسوم متحركة ثلاثية الأبعاد"))
        assertTrue("prompt should contain the scene title", prompt.contains("معركة على أسوار المدينة"))
    }

    @Test
    fun buildPrompts_reflectGivenStyleAndTitle() {
        val project = VideoProject(title = "مشروع", style = "أسلوب-مميز-123")
        val scene = Scene(title = "عنوان-مميز-456")

        assertTrue(buildImagePrompt(project, scene).contains("أسلوب-مميز-123"))
        assertTrue(buildImagePrompt(project, scene).contains("عنوان-مميز-456"))
        assertTrue(buildVideoPrompt(project, scene).contains("أسلوب-مميز-123"))
        assertTrue(buildVideoPrompt(project, scene).contains("عنوان-مميز-456"))
    }

    // ---------- splitScene ----------

    @Test
    fun splitScene_halvesEvenDuration() {
        val scene = Scene(title = "مشهد طويل", duration = 8)

        val (first, second) = splitScene(scene)

        assertEquals(4, first.duration)
        assertEquals(4, second.duration)
        assertEquals(scene.duration, first.duration + second.duration)
    }

    @Test
    fun splitScene_oddDurationSplitsNearlyEvenly() {
        val scene = Scene(title = "مشهد", duration = 7)

        val (first, second) = splitScene(scene)

        assertEquals(7, first.duration + second.duration)
        assertTrue(first.duration >= 1)
        assertTrue(second.duration >= 1)
        assertTrue(
            "halves should differ by at most one second",
            kotlin.math.abs(first.duration - second.duration) <= 1
        )
    }

    @Test
    fun splitScene_minimumOneSecondEach() {
        val (first, second) = splitScene(Scene(title = "قصير", duration = 1))

        assertEquals(1, first.duration)
        assertEquals(1, second.duration)
    }

    @Test
    fun splitScene_secondHalfGetsNewId() {
        val scene = Scene(title = "مشهد", duration = 10)

        val (first, second) = splitScene(scene)

        assertNotEquals(scene.id, second.id)
        assertNotEquals(first.id, second.id)
        assertTrue(second.id.isNotBlank())
    }


    // ---------- 1.1 deepening ----------

    @Test
    fun moveScene_reordersAndGuardsBounds() {
        val scenes = listOf(Scene(title = "أ"), Scene(title = "ب"), Scene(title = "ج"))
        assertEquals(listOf("ب", "أ", "ج"), moveScene(scenes, 0, 1).map { it.title })
        assertEquals(listOf("ج", "أ", "ب"), moveScene(scenes, 2, 0).map { it.title })
        assertEquals(scenes, moveScene(scenes, 0, 9))
        assertEquals(scenes, moveScene(scenes, -1, 1))
        assertEquals(scenes, moveScene(scenes, 1, 1))
    }

    @Test
    fun templateProject_kindsHaveScenesAndPlatforms() {
        val muluk = templateProject("muluk", "أبرهة")
        assertEquals("أبرهة", muluk.title)
        assertTrue(muluk.platform.contains("16:9"))
        assertTrue(muluk.scenes.size >= 5)
        val shorts = templateProject("shorts", "")
        assertTrue(shorts.platform.contains("9:16"))
        assertTrue(shorts.scenes.isNotEmpty())
        assertTrue(shorts.subtitleBurnIn)
        val edu = templateProject("education", "درس")
        assertTrue(edu.scenes.isNotEmpty())
    }

    @Test
    fun narrationToCues_splitsSentencesWithTiming() {
        val cues = narrationToCues("جملة أولى قصيرة. جملة ثانية أطول منها بكثير هنا! هل انتهينا؟", 30)
        assertEquals(3, cues.size)
        assertEquals(0L, cues.first().startMs)
        assertEquals(30000L, cues.last().endMs)
        assertTrue(cues.zipWithNext().all { (a, b) -> a.endMs == b.startMs })
        assertTrue(narrationToCues("", 30).isEmpty())
        assertTrue(narrationToCues("نص", 0).isEmpty())
    }

    @Test
    fun fadeGain_rampsInAndOut() {
        assertEquals(0f, fadeGain(0, 10000, 2000, 2000), 0.001f)
        assertEquals(0.5f, fadeGain(1000, 10000, 2000, 2000), 0.001f)
        assertEquals(1f, fadeGain(5000, 10000, 2000, 2000), 0.001f)
        assertEquals(0.5f, fadeGain(9000, 10000, 2000, 2000), 0.001f)
        assertEquals(1f, fadeGain(0, 10000, 0, 0), 0.001f)
    }

    @Test
    fun sceneHasFilter_detectsNonNeutral() {
        assertFalse(sceneHasFilter(Scene()))
        assertTrue(sceneHasFilter(Scene(brightness = 0.2f)))
        assertTrue(sceneHasFilter(Scene(saturation = 0f)))
    }

    @Test
    fun parseProjects_11FieldsDefaultAndRoundTrip() {
        val old = parseProjects("""[{"title":"قديم","scenes":[{"title":"م"}]}]""")
        assertEquals(1, old.size)
        assertEquals(0f, old[0].scenes[0].brightness, 0.001f)
        assertEquals(1f, old[0].scenes[0].contrast, 0.001f)
        assertEquals("", old[0].watermarkUri)
        val project = templateProject("muluk", "حلقة").copy(
            watermarkUri = "content://logo", watermarkOpacity = 0.5f,
            musicFadeOutSec = 3f,
            scenes = listOf(Scene(title = "م", brightness = 0.1f,
                contrast = 1.2f, saturation = 0.8f)))
        val restored = parseProjects(serializeProjects(listOf(project)))[0]
        assertEquals("content://logo", restored.watermarkUri)
        assertEquals(0.5f, restored.watermarkOpacity, 0.001f)
        assertEquals(3f, restored.musicFadeOutSec, 0.001f)
        assertEquals(0.1f, restored.scenes[0].brightness, 0.001f)
        assertEquals(1.2f, restored.scenes[0].contrast, 0.001f)
        assertEquals(0.8f, restored.scenes[0].saturation, 0.001f)
    }

    // ---------- 1.2 efficiency ----------

    @Test
    fun shouldSaveProjects_dirtyCheck() {
        assertFalse(shouldSaveProjects("[1]", "[1]"))
        assertTrue(shouldSaveProjects("[1]", "[2]"))
        assertTrue(shouldSaveProjects(null, "[]"))
    }

    @Test
    fun isDebounceDue_waitsForQuietPeriod() {
        assertFalse(isDebounceDue(1000, 1500, 700))
        assertTrue(isDebounceDue(1000, 1700, 700))
        assertTrue(isDebounceDue(1000, 5000, 700))
    }

    @Test
    fun calculateInSampleSize_powersOfTwo() {
        assertEquals(1, calculateInSampleSize(100, 100, 112, 112))
        assertEquals(16, calculateInSampleSize(4000, 3000, 112, 112))
        assertEquals(4, calculateInSampleSize(1920, 1080, 256, 256))
        assertEquals(1, calculateInSampleSize(0, 0, 112, 112))
        assertEquals(1, calculateInSampleSize(4000, 3000, 0, 0))
    }

    @Test
    fun thumbnailCacheKey_includesSize() {
        assertEquals("112|content://a", thumbnailCacheKey("content://a", 112))
        assertNotEquals(thumbnailCacheKey("content://a", 112),
            thumbnailCacheKey("content://a", 512))
    }

    @Test
    fun sceneNeedsVideoEffects_skipsIdentity() {
        assertFalse(sceneNeedsVideoEffects(Scene(), "image", false, false))
        assertFalse(sceneNeedsVideoEffects(Scene(motion = "zoom_in"), "video", false, false))
        assertTrue(sceneNeedsVideoEffects(Scene(motion = "zoom_in"), "image", false, false))
        assertTrue(sceneNeedsVideoEffects(Scene(brightness = 0.2f), "video", false, false))
        assertTrue(sceneNeedsVideoEffects(Scene(), "video", true, false))
    }

    @Test
    fun audioNeedsProcessors_skipsIdentity() {
        assertFalse(audioNeedsProcessors(1f, 0f, 0f))
        assertTrue(audioNeedsProcessors(0.5f, 0f, 0f))
        assertTrue(audioNeedsProcessors(1f, 0f, 2f))
    }

    @Test
    fun quickExportPreset_is720p24() {
        val quick = quickExportPreset(templateProject("muluk", "حلقة"))
        assertEquals("720", quick.resolution)
        assertEquals(24, quick.fps)
        assertEquals(4, quick.bitrateMbps)
        assertTrue(quick.platform.contains("16:9"))
    }

    @Test
    fun filterAndSortProjects_filtersAndSorts() {
        val a = VideoProject(title = "أبرهة", style = "وثائقي", updatedAt = 1)
        val b = VideoProject(title = "بلقيس", style = "سينمائي", updatedAt = 2,
            scenes = listOf(Scene(), Scene()))
        val all = listOf(a, b)
        assertEquals(listOf("بلقيس", "أبرهة"),
            filterAndSortProjects(all, "", "recent").map { it.title })
        assertEquals(listOf("بلقيس"),
            filterAndSortProjects(all, "سينمائي", "recent").map { it.title })
        assertEquals("بلقيس", filterAndSortProjects(all, "", "scenes").first().title)
        assertEquals(2, filterAndSortProjects(all, "  ", "title").size)
    }

    @Test
    fun timelineBlockWidthDp_scalesWithZoomAndFloor() {
        assertEquals(48f, timelineBlockWidthDp(1, 0.5f), 0.001f)
        assertEquals(112f, timelineBlockWidthDp(8, 1f), 0.001f)
        assertEquals(224f, timelineBlockWidthDp(8, 2f), 0.001f)
    }

    @Test
    fun shouldUpdateNotification_throttlesToOneSecond() {
        assertFalse(shouldUpdateNotification(1000, 1500, 40))
        assertTrue(shouldUpdateNotification(1000, 2000, 40))
        assertTrue(shouldUpdateNotification(1000, 1100, 100))
        assertFalse(shouldUpdateNotification(1000, 1100, null))
    }

    @Test
    fun editorSections_allLinkedInOrder() {
        assertEquals(listOf("المشاهد", "الصوت", "الترجمة", "التصدير", "المعاينة"),
            editorSections.map { it.label })
        assertEquals(5, editorSections.distinct().size)
    }

    @Test
    fun sectionForQcIssue_routesToFixLocation() {
        assertEquals(EditorSection.SUBTITLES,
            sectionForQcIssue("أخطاء في الترجمة"))
        assertEquals(EditorSection.AUDIO,
            sectionForQcIssue("لا يوجد صوت راوٍ"))
        assertEquals(EditorSection.AUDIO,
            sectionForQcIssue("الموسيقى أقصر من الفيديو"))
        assertEquals(EditorSection.SCENES,
            sectionForQcIssue("مشهد بلا وسائط"))
    }

    @Test
    fun backTarget_editorReturnsHome() {
        assertEquals(null, backTarget("project-1"))
        assertEquals(null, backTarget(null))
    }

    // ---------- 1.4 UX logic ----------

    @Test
    fun exportEtaSeconds_estimatesRemaining() {
        assertEquals(10, exportEtaSeconds(10_000, 50))
        assertEquals(30, exportEtaSeconds(10_000, 25))
        assertEquals(null, exportEtaSeconds(10_000, null))
        assertEquals(null, exportEtaSeconds(10_000, 0))
        assertEquals(null, exportEtaSeconds(10_000, 100))
        assertEquals(null, exportEtaSeconds(0, 50))
    }

    @Test
    fun shouldShowOnboarding_onceUnlessReopened() {
        assertTrue(shouldShowOnboarding(done = false, reopened = false))
        assertFalse(shouldShowOnboarding(done = true, reopened = false))
        assertTrue(shouldShowOnboarding(done = true, reopened = true))
        assertEquals(5, onboardingSlides.size)
    }

    @Test
    fun scenesFromImageUris_bulkCreatesNumberedScenes() {
        val scenes = scenesFromImageUris(
            listOf("content://a", "", "content://b"), startIndex = 2)
        assertEquals(2, scenes.size)
        assertEquals("مشهد 3", scenes[0].title)
        assertEquals("مشهد 4", scenes[1].title)
        assertEquals("image", scenes[0].preferredMedia)
        assertEquals("content://b", scenes[1].imageUri)
        assertTrue(scenesFromImageUris(emptyList(), 0).isEmpty())
    }

    @Test
    fun applyToAll_motionFilterAndCopySettings() {
        val a = Scene(title = "أ", motion = "zoom_in", brightness = 0.2f,
            contrast = 1.2f, saturation = 0.8f, duration = 5,
            transition = "fade", imageUri = "content://x")
        val b = Scene(title = "ب", imageUri = "content://y")
        assertTrue(applyMotionToAll(listOf(a, b), "pan_left")
            .all { it.motion == "pan_left" })
        val filtered = applyFilterToAll(listOf(a, b), a)
        assertEquals(0.2f, filtered[1].brightness, 0.001f)
        val copied = copySceneSettings(a, b)
        assertEquals("ب", copied.title)
        assertEquals("content://y", copied.imageUri)
        assertEquals(5, copied.duration)
        assertEquals("zoom_in", copied.motion)
        assertEquals("fade", copied.transition)
    }

    @Test
    fun recentProjects_newestFirstLimited() {
        val old = VideoProject(title = "قديم", updatedAt = 1)
        val mid = VideoProject(title = "وسط", updatedAt = 5)
        val new = VideoProject(title = "جديد", updatedAt = 9)
        assertEquals(listOf("جديد", "وسط"),
            recentProjects(listOf(old, new, mid), 2).map { it.title })
        assertTrue(recentProjects(listOf(old), 0).isEmpty())
    }

    @Test
    fun sectionHints_coverEverySection() {
        assertEquals(editorSections.toSet(), sectionHints.keys)
        assertTrue(sectionHints.values.all { it.isNotBlank() })
    }

    // ---------- 2.0 real-app logic ----------

    @Test
    fun estimateExportBytes_explicitBitrate() {
        // 8 Mbps video + 128 kbps audio, 10 s
        assertEquals((8_000_000L + 128_000L) * 10 / 8,
            estimateExportBytes(10, 8, 1920, 1080, 30))
    }

    @Test
    fun estimateExportBytes_autoScalesWithPixels() {
        val hd = estimateExportBytes(60, 0, 1920, 1080, 30)
        val sd = estimateExportBytes(60, 0, 1280, 720, 30)
        assertTrue(hd > sd)
        assertTrue(sd > 0)
    }

    @Test
    fun formatBytes_units() {
        assertEquals("512 بايت", formatBytes(512))
        assertTrue(formatBytes(2048).contains("KB"))
        assertTrue(formatBytes(5L * 1024 * 1024).contains("MB"))
        assertTrue(formatBytes(3L * 1024 * 1024 * 1024).contains("GB"))
        assertEquals("غير معروف", formatBytes(-1))
    }

    @Test
    fun speakingEstimate_arabicRate() {
        val words135 = (1..135).joinToString(" ") { "كلمة" }
        assertEquals(135, countWords(words135))
        assertEquals(60, estimateSpeakingSeconds(words135))
        assertEquals(0, estimateSpeakingSeconds(""))
        assertTrue(estimateSpeakingSeconds("كلمة واحدة") >= 1)
    }

    @Test
    fun nudgeCues_shiftsAndClamps() {
        val cues = listOf(SubtitleCue(1000, 3000, "أ"), SubtitleCue(4000, 5000, "ب"))
        val forward = nudgeCues(cues, 500)
        assertEquals(1500L, forward[0].startMs)
        assertEquals(3500L, forward[0].endMs)
        val back = nudgeCues(cues, -5000)
        assertEquals(0L, back[0].startMs)
        assertEquals(2000L, back[0].endMs) // duration preserved
    }

    @Test
    fun replaceCounted_textAndCues() {
        val (text, count) = replaceTextCounted("ملك ملك ملك", "ملك", "سلطان")
        assertEquals("سلطان سلطان سلطان", text)
        assertEquals(3, count)
        assertEquals(0, replaceTextCounted("نص", "غير موجود", "x").second)
        val cues = listOf(SubtitleCue(0, 1000, "أبرهة ذو المنار"),
            SubtitleCue(1000, 2000, "أبرهة"))
        val (updated, cueCount) = replaceInCues(cues, "أبرهة", "الملك أبرهة")
        assertEquals(2, cueCount)
        assertEquals("الملك أبرهة ذو المنار", updated[0].text)
    }

    @Test
    fun integrity_healthyAndCorrupt() {
        val project = templateProject("muluk", "اختبار")
        assertTrue(projectsIntegrityProblems(
            serializeProjects(listOf(project))).isEmpty())
        assertTrue(projectsIntegrityProblems("{broken").isNotEmpty())
        val dup = listOf(project, project)
        assertTrue(projectsIntegrityProblems(
            serializeProjects(dup)).isNotEmpty())
    }

    @Test
    fun atomicWrite_replacesAndBacksUp() {
        val dir = java.io.File.createTempFile("studio", "dir")
        dir.delete(); dir.mkdirs()
        try {
            val target = java.io.File(dir, "projects.json")
            assertTrue(atomicWriteText(target, "one"))
            assertEquals("one", target.readText())
            assertTrue(atomicWriteText(target, "two"))
            assertEquals("two", target.readText())
            assertEquals("one",
                java.io.File(dir, "projects.json.bak").readText())
            assertFalse(java.io.File(dir, "projects.json.tmp").exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun sceneNewFields_roundTripAndDefaults() {
        val scene = Scene(title = "م", trimStartSec = 3.5f,
            videoVolume = 0.4f, muteVideoAudio = true,
            focusX = 0.2f, focusY = 0.8f)
        val project = VideoProject(title = "p", scenes = listOf(scene))
        val parsed = parseProjects(serializeProjects(listOf(project))).first()
        val s = parsed.scenes.first()
        assertEquals(3.5f, s.trimStartSec, 0.001f)
        assertEquals(0.4f, s.videoVolume, 0.001f)
        assertTrue(s.muteVideoAudio)
        assertEquals(0.2f, s.focusX, 0.001f)
        assertEquals(0.8f, s.focusY, 0.001f)
        // Old payload without the fields still loads with defaults.
        val old = parseProjects(
            "[{\"title\":\"قديم\",\"scenes\":[{\"title\":\"م\"}]}]").first()
        assertEquals(0f, old.scenes.first().trimStartSec, 0.001f)
        assertEquals(1f, old.scenes.first().videoVolume, 0.001f)
        assertFalse(old.scenes.first().muteVideoAudio)
    }

    @Test
    fun promptPack_containsScenesAndNarration() {
        val project = templateProject("shorts", "شورتس")
            .copy(narration = "نص التعليق هنا")
        val pack = buildPromptPack(project)
        assertTrue(pack.contains("برومبت الصورة"))
        assertTrue(pack.contains("برومبت الفيديو"))
        assertTrue(pack.contains("نص التعليق هنا"))
        assertTrue(pack.contains("دون أي اتصال"))
    }

    @Test
    fun exportHistory_roundTrip() {
        val record = ExportRecord("حلقة", "/cache/a.mp4", "content://x",
            123456L, 60, 1920, 1080, 999L)
        val parsed = parseExportHistory(serializeExportHistory(listOf(record)))
        assertEquals(listOf(record), parsed)
        assertTrue(parseExportHistory("broken").isEmpty())
    }

    @Test
    fun probeVerdict_passAndFail() {
        val pass = probeVerdict(60, 1920, 1080, 60500, 1920, 1080, 8000000)
        assertTrue(pass.all { it.startsWith("✓") })
        val fail = probeVerdict(60, 1920, 1080, 30000, 1280, 720, null)
        assertTrue(fail.all { it.startsWith("✗") })
        val missing = probeVerdict(60, 1920, 1080, null, null, null, null)
        assertTrue(missing.all { it.startsWith("✗") })
    }

    @Test
    fun mediaBin_listsAllAttached() {
        val project = VideoProject(title = "p",
            narrationAudioUri = "content://n", musicAudioUri = "content://m",
            watermarkUri = "content://w",
            scenes = listOf(Scene(imageUri = "content://i",
                videoUri = "content://v"), Scene()))
        val kinds = mediaBinEntries(project).map { it.kind }
        assertEquals(listOf("image", "video", "narration", "music",
            "watermark"), kinds)
    }

    // ---------- 2.2 interlinking: scene <-> cue time mapping ----------

    private fun threeScenes() = listOf(
        Scene(title = "أ", duration = 8),
        Scene(title = "ب", duration = 10),
        Scene(title = "ج", duration = 5))

    @Test
    fun sceneStartSeconds_cumulative() {
        assertEquals(listOf(0, 8, 18), sceneStartSeconds(threeScenes()))
        assertTrue(sceneStartSeconds(emptyList()).isEmpty())
    }

    @Test
    fun sceneTimeRangeMs_bounds() {
        assertEquals(0L to 8000L, sceneTimeRangeMs(threeScenes(), 0))
        assertEquals(8000L to 18000L, sceneTimeRangeMs(threeScenes(), 1))
        assertEquals(18000L to 23000L, sceneTimeRangeMs(threeScenes(), 2))
        assertNull(sceneTimeRangeMs(threeScenes(), 3))
        assertNull(sceneTimeRangeMs(threeScenes(), -1))
    }

    @Test
    fun sceneIndexAtTimeMs_clampsAndBoundaries() {
        val scenes = threeScenes()
        assertEquals(0, sceneIndexAtTimeMs(scenes, 0))
        assertEquals(0, sceneIndexAtTimeMs(scenes, 7999))
        assertEquals(1, sceneIndexAtTimeMs(scenes, 8000))
        assertEquals(2, sceneIndexAtTimeMs(scenes, 22999))
        assertEquals(2, sceneIndexAtTimeMs(scenes, 999999))
        assertEquals(0, sceneIndexAtTimeMs(scenes, -500))
        assertNull(sceneIndexAtTimeMs(emptyList(), 1000))
    }

    @Test
    fun cueSceneMapping_bothDirections() {
        val scenes = threeScenes()
        val cues = listOf(
            SubtitleCue(1000, 3000, "أ"),
            SubtitleCue(7000, 9000, "يعبر حد المشهد"),
            SubtitleCue(10000, 12000, "ب"),
            SubtitleCue(20000, 21000, "ج"))
        assertEquals(0, sceneIndexForCue(cues[0], scenes))
        assertEquals(1, sceneIndexForCue(cues[2], scenes))
        assertEquals(2, sceneIndexForCue(cues[3], scenes))
        // Overlapping cue belongs to both neighbouring scenes' ranges.
        assertEquals(listOf(0, 1), cueIndicesForScene(cues, scenes, 0))
        assertEquals(listOf(1, 2), cueIndicesForScene(cues, scenes, 1))
        assertEquals(listOf(3), cueIndicesForScene(cues, scenes, 2))
        assertTrue(cueIndicesForScene(cues, scenes, 9).isEmpty())
    }

    // ---------- 2.2 QC routing / media kind / mismatch ----------

    @Test
    fun sectionForQcIssue_routesToFixSection() {
        assertEquals(EditorSection.SUBTITLES,
            sectionForQcIssue("ترجمة: سطر بلا توقيت"))
        assertEquals(EditorSection.AUDIO,
            sectionForQcIssue("تعذّرت قراءة ملف الموسيقى"))
        assertEquals(EditorSection.AUDIO,
            sectionForQcIssue("مدة الراوي تختلف عن مدة المشاهد"))
        assertEquals(EditorSection.AUDIO,
            sectionForQcIssue("الشعار غير مقروء"))
        assertEquals(EditorSection.EXPORT,
            sectionForQcIssue("المساحة الحرة لا تكفي"))
        assertEquals(EditorSection.SCENES,
            sectionForQcIssue("المشهد 2 بلا صورة أو فيديو"))
    }

    @Test
    fun qcSceneIndex_parsesSceneNumber() {
        assertEquals(1, qcSceneIndex("المشهد 2 (المعركة) بلا وسائط"))
        assertEquals(11, qcSceneIndex("المشهد 12: المقطع أقصر"))
        assertNull(qcSceneIndex("لا يوجد تعليق صوتي"))
        assertNull(qcSceneIndex("المشهد 0 غير صالح"))
    }

    @Test
    fun sectionForMediaKind_ownsEntry() {
        assertEquals(EditorSection.SCENES, sectionForMediaKind("image"))
        assertEquals(EditorSection.SCENES, sectionForMediaKind("video"))
        assertEquals(EditorSection.AUDIO, sectionForMediaKind("narration"))
        assertEquals(EditorSection.AUDIO, sectionForMediaKind("music"))
        assertEquals(EditorSection.AUDIO, sectionForMediaKind("watermark"))
    }

    @Test
    fun audioMismatchSeconds_threshold() {
        assertNull(audioMismatchSeconds(null, 60))
        assertNull(audioMismatchSeconds(60, 0))
        assertNull(audioMismatchSeconds(61, 60))
        assertEquals(15, audioMismatchSeconds(75, 60))
        assertEquals(15, audioMismatchSeconds(45, 60))
    }

    // ---------- 2.2 breadcrumb / summary / section order ----------

    @Test
    fun breadcrumbAndSummaryLabels() {
        assertEquals("المشاريع / حلقة أبرهة / الصوت",
            breadcrumbLabel("حلقة أبرهة", EditorSection.AUDIO))
        assertEquals("المشاريع / مشروع بلا عنوان / المشاهد",
            breadcrumbLabel("", EditorSection.SCENES))
        val project = VideoProject(title = "p", scenes = listOf(
            Scene(duration = 30, imageUri = "content://i"),
            Scene(duration = 30)))
        assertEquals(listOf("01:00", "2 مشاهد", "1/2 وسائط جاهزة",
            "YouTube 16:9"), projectSummaryLabels(project))
    }

    @Test
    fun sectionOrder_nextPrevious() {
        assertEquals(EditorSection.AUDIO, nextSection(EditorSection.SCENES))
        assertNull(nextSection(EditorSection.PREVIEW))
        assertEquals(EditorSection.EXPORT,
            previousSection(EditorSection.PREVIEW))
        assertNull(previousSection(EditorSection.SCENES))
        assertEquals(editorSections.size, 5)
    }

    @Test
    fun templateDescription_coversAllKinds() {
        templateKinds.forEach { (kind, _) ->
            assertTrue(templateDescription(kind).isNotBlank()) }
        assertTrue(templateDescription("muluk").contains("المشاهد"))
    }

    // ---------- 2.3 tags / archive / clone / stats ----------

    @Test
    fun parseTags_splitsTrimsDedupes() {
        assertEquals(listOf("ملوك اليمن", "تاريخ", "وثائقي"),
            parseTags("ملوك اليمن, تاريخ، وثائقي , تاريخ"))
        assertTrue(parseTags("").isEmpty())
        assertTrue(parseTags(" , ، ").isEmpty())
    }

    @Test
    fun visibleProjects_hidesArchivedUnlessShown() {
        val projects = listOf(
            VideoProject(title = "a"),
            VideoProject(title = "b", archived = true))
        assertEquals(listOf("a"),
            visibleProjects(projects, false).map { it.title })
        assertEquals(2, visibleProjects(projects, true).size)
    }

    @Test
    fun cloneProject_newIdsAndCopyTitle() {
        val source = VideoProject(title = "حلقة", archived = true,
            scenes = listOf(Scene(title = "s", imageUri = "content://i")))
        val clone = cloneProject(source)
        assertEquals("حلقة (نسخة)", clone.title)
        assertNotEquals(source.id, clone.id)
        assertNotEquals(source.scenes[0].id, clone.scenes[0].id)
        assertFalse(clone.archived)
        assertEquals("content://i", clone.scenes[0].imageUri)
    }

    @Test
    fun projectStats_countsEverything() {
        val project = VideoProject(title = "p", scenes = listOf(
            Scene(duration = 10, imageUri = "content://i"),
            Scene(duration = 5)),
            subtitlesSrt = formatSrt(listOf(
                SubtitleCue(0, 1000, "أ"), SubtitleCue(1000, 2000, "ب"))))
        val stats = projectStats(project, 3)
        assertEquals(2, stats.scenes)
        assertEquals(1, stats.readyMedia)
        assertEquals(1, stats.missingMedia)
        assertEquals(15, stats.durationSec)
        assertEquals(2, stats.subtitleCues)
        assertEquals(3, stats.exportsCount)
        assertEquals(2, exportsCountForProject(listOf(
            ExportRecord("p", "f", "", 1, 1, 1, 1, 1),
            ExportRecord("p", "g", "", 1, 1, 1, 1, 2),
            ExportRecord("q", "h", "", 1, 1, 1, 1, 3)), "p"))
    }

    // ---------- 2.3 scene batch tools ----------

    @Test
    fun batchSetDuration_skipsLocked() {
        val scenes = listOf(Scene(duration = 5),
            Scene(duration = 9, locked = true))
        val result = batchSetDuration(scenes, 7)
        assertEquals(7, result[0].duration)
        assertEquals(9, result[1].duration)
        assertEquals(600, batchSetDuration(scenes, 9999)[0].duration)
    }

    @Test
    fun distributeDurations_proportionalExactTotalMinOne() {
        val scenes = listOf(
            Scene(title = "أ", notes = "كلمة كلمة كلمة كلمة"),
            Scene(title = "ب", notes = "كلمة"))
        val result = distributeDurations(scenes, 50)
        assertEquals(50, result.sumOf { it.duration })
        assertTrue(result[0].duration > result[1].duration)
        assertTrue(result.all { it.duration >= 1 })
    }

    @Test
    fun distributeDurations_lockedKeepsDuration() {
        val scenes = listOf(
            Scene(title = "مقفل", duration = 20, locked = true),
            Scene(title = "حر", notes = "نص"))
        val result = distributeDurations(scenes, 30)
        assertEquals(20, result[0].duration)
        assertEquals(10, result[1].duration)
        val lockedOnly = listOf(Scene(locked = true))
        assertEquals(lockedOnly, distributeDurations(lockedOnly, 10))
    }

    @Test
    fun insertSceneAfter_andCanMoveScene() {
        val scenes = listOf(Scene(title = "1"), Scene(title = "2"))
        val inserted = insertSceneAfter(scenes, 0, Scene(title = "x"))
        assertEquals(listOf("1", "x", "2"), inserted.map { it.title })
        assertEquals("x", insertSceneAfter(scenes, -1,
            Scene(title = "x")).first().title)
        assertTrue(canMoveScene(scenes, 0, 1))
        assertFalse(canMoveScene(
            listOf(Scene(locked = true), Scene()), 0, 1))
        assertFalse(canMoveScene(
            listOf(Scene(), Scene(locked = true)), 0, 1))
        assertFalse(canMoveScene(scenes, 0, 5))
    }

    @Test
    fun sceneLabelColorArgb_knownAndNone() {
        assertEquals(0xFFD9A441L, sceneLabelColorArgb("gold"))
        assertNull(sceneLabelColorArgb("none"))
        assertNull(sceneLabelColorArgb("unknown"))
    }

    // ---------- 2.3 motion/filter presets ----------

    @Test
    fun applyMotionPreset_patterns() {
        val scenes = List(4) { Scene() }
        assertEquals(listOf("ken_burns", "none", "ken_burns", "none"),
            applyMotionPreset(scenes, "documentary").map { it.motion })
        assertEquals(listOf("arc_right", "zoom_pan_right", "arc_left",
            "zoom_out"),
            applyMotionPreset(scenes, "energetic").map { it.motion })
        assertTrue(applyMotionPreset(scenes, "cinematic")
            .all { it.motion == "parallax" })
    }

    @Test
    fun filterPresets_valuesAndApply() {
        assertEquals(Triple(0f, 1.1f, 0f), filterPresetValues("bw"))
        assertNull(filterPresetValues("nope"))
        val bw = applyFilterPresetToScene(Scene(), "bw")
        assertEquals(0f, bw.saturation, 0.001f)
        val warm = applyFilterPreset(listOf(Scene(), Scene()), "warm")
        assertTrue(warm.all { it.saturation == 1.2f })
        val untouched = Scene()
        assertEquals(untouched, applyFilterPresetToScene(untouched, "nope"))
    }

    @Test
    fun pasteAdjustmentsToAll_lockedKeepsDuration() {
        val source = Scene(title = "src", duration = 12,
            motion = "zoom_in", saturation = 0f)
        val scenes = listOf(source, Scene(title = "a", duration = 3),
            Scene(title = "b", duration = 4, locked = true))
        val result = pasteAdjustmentsToAll(scenes, source)
        assertEquals(12, result[1].duration)
        assertEquals("zoom_in", result[1].motion)
        assertEquals(4, result[2].duration)
        assertEquals(0f, result[2].saturation, 0.001f)
    }

    @Test
    fun transitionFadeMs_capsAtHalfScene() {
        assertEquals(600L, transitionFadeMs(0.6f, 8000))
        assertEquals(1000L, transitionFadeMs(1.5f, 2000))
        assertEquals(200L, transitionFadeMs(0.01f, 8000))
    }

    // ---------- 2.3 audio ----------

    @Test
    fun narrationSegments_rangesAndWords() {
        val project = VideoProject(title = "p", scenes = listOf(
            Scene(title = "الأول", duration = 10, notes = "ثلاث كلمات هنا"),
            Scene(title = "الثاني", duration = 5)))
        val segments = narrationSegments(project)
        assertEquals(2, segments.size)
        assertEquals(0, segments[0].startSec)
        assertEquals(10, segments[0].endSec)
        assertEquals(10, segments[1].startSec)
        assertEquals(15, segments[1].endSec)
        assertTrue(segments[0].words >= 3)
    }

    @Test
    fun audioCheckLines_honestAndWarns() {
        val lines = audioCheckLines(80, 60, 60, 1f, 0.5f, 5, 3)
        assertTrue(lines.any { it.contains("تختلف") })
        assertTrue(lines.any { it.contains("نهاية قصّ") })
        assertTrue(lines.any { it.contains("تحليل الموجة") })
        val calm = audioCheckLines(60, 60, 60, 1f, 1f, 0, 0)
        assertFalse(calm.any { it.startsWith("⚠") })
    }

    @Test
    fun musicSegmentGain_blendsIntroOutro() {
        assertEquals(0.5f, musicSegmentGain(0, 60000, 3000, 3000,
            0.5f, 0.2f), 0.001f)
        assertEquals(1f, musicSegmentGain(30000, 60000, 3000, 3000,
            0.5f, 0.2f), 0.001f)
        assertEquals(0.2f, musicSegmentGain(60000, 60000, 3000, 3000,
            0.5f, 0.2f), 0.001f)
        assertEquals(1f, musicSegmentGain(0, 0, 3000, 3000,
            0.5f, 0.2f), 0.001f)
    }

    // ---------- 2.3 subtitles ----------

    @Test
    fun subtitleStylePresets_andPositionAnchor() {
        val base = VideoProject(title = "p")
        val hormozi = applySubtitleStylePreset(base, "hormozi")
        assertEquals("yellow", hormozi.subtitleColor)
        assertEquals(1.6f, hormozi.subtitleScale, 0.001f)
        assertTrue(hormozi.subtitleBurnIn)
        assertEquals("white",
            applySubtitleStylePreset(base, "documentary").subtitleColor)
        val cinematic = applySubtitleStylePreset(base, "cinematic")
        assertEquals("cyan", cinematic.subtitleColor)
        assertFalse(cinematic.subtitleBackground)
        assertEquals(-0.82f, subtitlePositionAnchorY("bottom"), 0.001f)
        assertEquals(0f, subtitlePositionAnchorY("center"), 0.001f)
        assertEquals(0.82f, subtitlePositionAnchorY("top"), 0.001f)
    }

    @Test
    fun splitMergeShiftCues() {
        val cues = listOf(SubtitleCue(0, 4000, "واحد اثنان ثلاثة أربعة"),
            SubtitleCue(4000, 6000, "خمسة"))
        val split = splitCue(cues, 0)
        assertEquals(3, split.size)
        assertEquals(2000L, split[0].endMs)
        assertEquals(2000L, split[1].startMs)
        assertEquals("واحد اثنان", split[0].text)
        val merged = mergeCueWithNext(cues, 0)
        assertEquals(1, merged.size)
        assertEquals(6000L, merged[0].endMs)
        assertTrue(merged[0].text.contains("خمسة"))
        assertEquals(cues, mergeCueWithNext(cues, 1))
        val shifted = shiftCuesFrom(cues, 1, 500)
        assertEquals(0L, shifted[0].startMs)
        assertEquals(4500L, shifted[1].startMs)
        assertEquals(0L, shiftCuesFrom(cues, 0, -500)[0].startMs)
    }

    @Test
    fun formatVttAndTxt() {
        val cues = listOf(SubtitleCue(0, 1500, "مرحبا"),
            SubtitleCue(3661000, 3662500, "بالعالم"))
        val vtt = formatVtt(cues)
        assertTrue(vtt.startsWith("WEBVTT"))
        assertTrue(vtt.contains("00:00:00.000 --> 00:00:01.500"))
        assertTrue(vtt.contains("01:01:01.000 --> 01:01:02.500"))
        assertEquals("مرحبا\nبالعالم\n", formatSubtitleTxt(cues))
        assertEquals("", formatSubtitleTxt(emptyList()))
    }

    // ---------- 2.3 export presets / history / filename ----------

    @Test
    fun applyPlatformPreset_values() {
        val base = VideoProject(title = "p")
        val yt = applyPlatformPreset(base, "youtube")
        assertEquals("YouTube 16:9", yt.platform)
        assertEquals("1080", yt.resolution)
        assertEquals(30, yt.fps)
        val tt = applyPlatformPreset(base, "tiktok")
        assertEquals("TikTok 9:16", tt.platform)
        assertEquals(1080 to 1920, outputSizeFor(tt.platform,
            tt.resolution))
        val fb = applyPlatformPreset(base, "facebook")
        assertEquals("720", fb.resolution)
        assertEquals(base, applyPlatformPreset(base, "nope"))
    }

    @Test
    fun exportHistoryStats_andFileName() {
        val history = listOf(
            ExportRecord("a", "f", "", 1000, 10, 1920, 1080, 5000),
            ExportRecord("b", "g", "", 2000, 10, 1080, 1920, 9000))
        val stats = exportHistoryStats(history)
        assertEquals(2, stats.count)
        assertEquals(3000L, stats.totalBytes)
        assertEquals(9000L, stats.lastTimestampMs)
        assertEquals(0L, exportHistoryStats(emptyList()).lastTimestampMs)
        val project = VideoProject(title = "حلقة أبرهة/الأولى")
        assertEquals("حلقة_أبرهة_الأولى_20261225",
            exportFileName(project, "project_date", "20261225"))
        assertEquals("حلقة_أبرهة_الأولى",
            exportFileName(project, "project", "20261225"))
        assertEquals("20261225_حلقة_أبرهة_الأولى",
            exportFileName(project, "date_project", "20261225"))
        assertEquals("حلقة_أبرهة_الأولى_16x9",
            exportFileName(project, "project_platform", "20261225"))
    }

    // ---------- 2.3 QC / publishing / character ----------

    @Test
    fun qcScore_checksAndLines() {
        val empty = VideoProject(title = "p")
        assertTrue(qcScorePercent(qcCheckResults(empty)) < 50)
        val full = VideoProject(title = "p", narration = "نص",
            narrationAudioUri = "content://n",
            musicAudioUri = "content://m", tags = "تاريخ",
            scenes = listOf(Scene(imageUri = "content://i", genState = "approved")))
        assertEquals(100, qcScorePercent(qcCheckResults(full)))
        assertEquals(66, qcScoreFromLines(
            listOf("✓ أ", "✓ ب", "✗ ج", "سطر آخر")))
        assertEquals(0, qcScoreFromLines(emptyList()))
    }

    @Test
    fun buildPublishingText_titleDescriptionHashtags() {
        val project = VideoProject(title = "أبرهة ذو المنار",
            narration = "قصة الملك اليمني العظيم",
            tags = "ملوك اليمن, تاريخ اليمن",
            scenes = listOf(Scene(title = "الهوك")))
        val text = buildPublishingText(project)
        assertTrue(text.startsWith("أبرهة ذو المنار"))
        assertTrue(text.contains("قصة الملك"))
        assertTrue(text.contains("#ملوك_اليمن"))
        assertTrue(text.contains("#يوتيوب"))
    }

    @Test
    fun characterSheet_inPromptPack() {
        val project = VideoProject(title = "p",
            characterName = "أبرهة", characterClothing = "عباءة ذهبية",
            scenes = listOf(Scene(title = "مشهد")))
        assertTrue(characterSheetText(project).contains("أبرهة"))
        assertTrue(buildPromptPack(project).contains("ورقة ثبات الشخصية"))
        assertEquals("", characterSheetText(VideoProject(title = "x")))
    }

    // ---------- 2.3 templates / backup / import / cache ----------

    @Test
    fun newTemplates_cityCuriosityProduct() {
        val city = templateProject("city_yemen", "")
        assertEquals(12, city.scenes.size)
        assertEquals(30, city.scenes.sumOf { it.duration })
        assertTrue(city.platform.contains("9:16"))
        val curiosity = templateProject("curiosity", "فضول")
        assertEquals(6, curiosity.scenes.size)
        assertTrue(curiosity.scenes.first().title.contains("هوك"))
        val ad = templateProject("product_ad", "")
        assertEquals(5, ad.scenes.size)
        templateKinds.forEach { (kind, _) ->
            assertTrue(templateDescription(kind).isNotBlank()) }
    }

    @Test
    fun backupReminderDue_weekRule() {
        val now = 100L * 24 * 60 * 60 * 1000
        assertFalse(backupReminderDue(false, 0, now))
        assertTrue(backupReminderDue(true, 0, now))
        assertFalse(backupReminderDue(true, now - 1000, now))
        assertTrue(backupReminderDue(true,
            now - 8L * 24 * 60 * 60 * 1000, now))
    }

    @Test
    fun parseImportedProjects_singleAndLegacy() {
        val project = VideoProject(title = "مفرد", tags = "أ, ب",
            scenes = listOf(Scene(title = "s", locked = true,
                colorLabel = "red")))
        val roundTrip = parseImportedProjects(
            serializeSingleProject(project))
        assertEquals(1, roundTrip.size)
        assertEquals("مفرد", roundTrip[0].title)
        assertEquals("أ, ب", roundTrip[0].tags)
        assertTrue(roundTrip[0].scenes[0].locked)
        assertEquals("red", roundTrip[0].scenes[0].colorLabel)
        val legacy = parseImportedProjects(projectToJson(project))
        assertEquals("مفرد", legacy[0].title)
        assertEquals(1, legacy[0].scenes.size)
    }

    @Test
    fun serializeParse_newFieldsRoundTripAndOldDefaults() {
        val project = VideoProject(title = "p", tags = "x",
            archived = true, transitionDurationSec = 1.2f,
            musicTrimStartSec = 5, musicTrimEndSec = 40,
            musicIntroLevelPercent = 60, musicOutroLevelPercent = 30,
            subtitlePosition = "top", filenameTemplate = "project",
            characterName = "أبرهة")
        val parsed = parseProjects(serializeProjects(listOf(project)))[0]
        assertEquals("x", parsed.tags)
        assertTrue(parsed.archived)
        assertEquals(1.2f, parsed.transitionDurationSec, 0.001f)
        assertEquals(5, parsed.musicTrimStartSec)
        assertEquals(60, parsed.musicIntroLevelPercent)
        assertEquals("top", parsed.subtitlePosition)
        assertEquals("أبرهة", parsed.characterName)
        // Old save without the new fields loads with defaults.
        val old = parseProjects(
            """[{"id":"1","title":"قديم","scenes":[]}]""")[0]
        assertEquals("", old.tags)
        assertFalse(old.archived)
        assertEquals(0.6f, old.transitionDurationSec, 0.001f)
        assertEquals("bottom", old.subtitlePosition)
    }

    @Test
    fun directorySizeAndClear() {
        val dir = java.io.File.createTempFile("avs", "dir")
        dir.delete(); dir.mkdirs()
        try {
            java.io.File(dir, "a.txt").writeText("12345")
            val sub = java.io.File(dir, "sub"); sub.mkdirs()
            java.io.File(sub, "b.txt").writeText("123")
            assertEquals(8L, directorySizeBytes(dir))
            assertEquals(2, clearDirectoryContents(dir))
            assertEquals(0L, directorySizeBytes(dir))
            assertTrue(dir.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    // ---------- 2.4 video engine + audio max ----------

    @Test
    fun renderModes_mapToSettings() {
        val project = VideoProject(title = "p")
        val fast = applyRenderMode(project, "fast")
        assertEquals("720", fast.resolution); assertEquals(24, fast.fps)
        assertEquals(4, fast.bitrateMbps)
        val max = applyRenderMode(project, "max")
        assertEquals("1080", max.resolution); assertEquals(16, max.bitrateMbps)
        val balanced = applyRenderMode(project, "balanced")
        assertEquals(8, balanced.bitrateMbps)
        assertEquals("سريع", renderModeLabel("fast"))
    }

    @Test
    fun renderHash_stableAndSensitive() {
        val project = VideoProject(title = "p", updatedAt = 111,
            scenes = listOf(Scene(title = "s", duration = 5)))
        val same = project.copy(updatedAt = 999)
        assertEquals(renderInputHash(project, listOf(10L)),
            renderInputHash(same, listOf(10L)))
        assertNotEquals(renderInputHash(project, listOf(10L)),
            renderInputHash(project, listOf(11L)))
        assertNotEquals(renderInputHash(project, listOf(10L)),
            renderInputHash(project.copy(fps = 24), listOf(10L)))
    }

    @Test
    fun sceneChangeSummary_counts() {
        val a = Scene(id = "1", title = "a")
        val b = Scene(id = "2", title = "b")
        assertTrue(sceneChangeSummary(listOf(a), listOf(a))
            .contains("لا تغيير"))
        assertTrue(sceneChangeSummary(listOf(a), listOf(a, b))
            .contains("أُضيف 1"))
        assertTrue(sceneChangeSummary(listOf(a),
            listOf(a.copy(duration = 9))).contains("تغيّر 1"))
    }

    @Test
    fun etaSmoothingAndSpeed() {
        assertEquals(10, smoothEtaSeconds(null, 10))
        assertEquals(10, smoothEtaSeconds(10, null))
        assertEquals(14, smoothEtaSeconds(10, 20))
        assertEquals(2f, renderSpeedFactor(5000, 50, 20)!!, 0.001f)
        assertNull(renderSpeedFactor(0, 50, 20))
        assertTrue(estimateRenderSeconds(60, 1920, 1080, 30, "fast") <
            estimateRenderSeconds(60, 1920, 1080, 30, "max"))
    }

    @Test
    fun analyzePcm_peaksLoudnessSilenceClipping() {
        val rate = 1000
        // 0.5s silence, 1s tone at 0.5, 0.5s silence.
        val samples = FloatArray(2000) { i ->
            if (i in 500 until 1500) 0.5f else 0f }
        val a = analyzePcm(samples, rate, buckets = 20)
        assertEquals(2000L, a.durationMs)
        assertEquals(-6.02, a.peakDb, 0.1)
        assertTrue(a.rmsDb < a.peakDb)
        assertEquals(0, a.clippingSamples)
        assertEquals(500L, a.leadingSilenceMs)
        assertEquals(500L, a.trailingSilenceMs)
        assertEquals(20, a.peaks.size)
        assertTrue(a.peaks.max() > 0.49f)
        val clipped = analyzePcm(FloatArray(100) { 1f }, rate)
        assertEquals(100, clipped.clippingSamples)
        assertEquals(0.0, clipped.peakDb, 0.01)
    }

    @Test
    fun normalizeGain_targetsMinusOneDbCapped() {
        assertEquals(1f, normalizeGain(-96.0), 0.001f)
        // -7 dB peak -> about x2 to reach -1 dB.
        assertEquals(2f, normalizeGain(-7.02), 0.05f)
        // Very quiet: capped at max gain, never into clipping math.
        assertEquals(2f, normalizeGain(-40.0), 0.001f)
        // Hot signal: gain below 1.
        assertTrue(normalizeGain(0.0) < 1f)
    }

    @Test
    fun fadeCurveAndDucking() {
        assertEquals(0.25f, fadeCurveGain(0.25f, "linear"), 0.001f)
        assertEquals(0.5f, fadeCurveGain(0.5f, "smooth"), 0.001f)
        assertTrue(fadeCurveGain(0.25f, "smooth") < 0.25f)
        assertEquals(0f, fadeCurveGain(0f, "smooth"), 0.001f)
        assertEquals(1f, fadeCurveGain(1f, "smooth"), 0.001f)
        assertEquals(0.35f, duckingGain(35), 0.001f)
        assertEquals(1f, duckingGain(150), 0.001f)
    }

    @Test
    fun serializeParse_24FieldsRoundTripAndOldDefaults() {
        val project = VideoProject(title = "p", renderMode = "fast",
            audioBitrateKbps = 192, fadeCurve = "linear",
            duckingLevelPercent = 20, narrationTrimStartSec = 1.5f,
            narrationTrimEndSec = 40f, narrationVolume = 1.4f)
        val parsed = parseProjects(serializeProjects(listOf(project)))[0]
        assertEquals("fast", parsed.renderMode)
        assertEquals(192, parsed.audioBitrateKbps)
        assertEquals("linear", parsed.fadeCurve)
        assertEquals(20, parsed.duckingLevelPercent)
        assertEquals(1.5f, parsed.narrationTrimStartSec, 0.001f)
        assertEquals(1.4f, parsed.narrationVolume, 0.001f)
        val old = parseProjects(
            """[{"id":"1","title":"قديم","scenes":[]}]""")[0]
        assertEquals("balanced", old.renderMode)
        assertEquals(128, old.audioBitrateKbps)
        assertEquals(35, old.duckingLevelPercent)
    }

    // 3.0 design-token pure logic.
    @Test
    fun design30Tokens() {
        assertEquals(32, navPillCornerDp())
        assertEquals(18, latticeCellDp(320))
        assertEquals(24, latticeCellDp(411))
        assertEquals(30, latticeCellDp(900))
        assertEquals(4, sprocketCountForWidth(40))
        assertTrue(sprocketCountForWidth(400) in 4..40)
        assertEquals(40, sprocketCountForWidth(4000))
    }

    @Test
    fun goldenBarsDeterministicAndBounded() {
        assertTrue(goldenBarHeights(0).isEmpty())
        val a = goldenBarHeights(120)
        assertEquals(28, a.size)
        assertEquals(a, goldenBarHeights(120))
        assertTrue(a.all { it in 0.06f..1f })
        assertEquals(10, goldenBarHeights(60, bars = 10).size)
    }

    // ---------- 3.1 themes & settings control centre ----------

    @Test
    fun themesSixCompleteAndUnique() {
        // 4.2: approved brand identity added first; six prior kept.
        assertEquals(7, studioThemes.size)
        assertEquals(7, studioThemes.map { it.id }.distinct().size)
        assertEquals(BRAND_THEME_ID, studioThemes.first().id)
        assertEquals(BRAND_THEME_ID, themeById("unknown").id)
        assertEquals("yemeni_gold", themeById("yemeni_gold").id)
        studioThemes.forEach { theme ->
            assertTrue(theme.label.isNotBlank())
            // Dark and light surfaces must actually differ.
            assertTrue(theme.ink != theme.lightBackground)
            assertTrue(theme.surfaceDark != theme.lightSurface)
        }
    }

    @Test
    fun hueToRgbKnownValues() {
        assertEquals(Triple(255, 0, 0), hueToRgb255(0f, 1f, 1f))
        assertEquals(Triple(0, 255, 0), hueToRgb255(120f, 1f, 1f))
        assertEquals(Triple(0, 0, 255), hueToRgb255(240f, 1f, 1f))
        assertEquals(Triple(255, 0, 0), hueToRgb255(360f, 1f, 1f))
        assertEquals(Triple(128, 128, 128), hueToRgb255(200f, 0f, 0.5f))
    }

    @Test
    fun accentFamilyAndTokensFollowHue() {
        val family = accentFamilyForHue(210f)
        assertEquals(4, family.size)
        val themed = tokensFor(themeById("night_blue"), true, -1f)
        assertEquals(themeById("night_blue").accent, themed.accent)
        val custom = tokensFor(themeById("night_blue"), true, 0f)
        assertTrue(custom.accent != themed.accent)
        val light = tokensFor(themeById("emerald"), false, -1f)
        assertEquals(themeById("emerald").lightBackground, light.ink)
    }

    @Test
    fun settingsDefaultsMatchPre31Behaviour() {
        val d = AppSettings()
        assertEquals(BRAND_THEME_ID, d.themeId)
        assertEquals(-1f, d.accentHue, 0.001f)
        // 5.1 speed-first defaults for new settings.
        assertEquals("720", d.defaultResolution)
        assertEquals(24, d.defaultFps)
        assertEquals(8, d.defaultSceneDurationSec)
        assertEquals(7, d.backupIntervalDays)
        assertEquals(50, d.exportHistoryLimit)
        assertTrue(d.haptics)
        assertTrue(d.animations)
    }

    @Test
    fun settingsSerializeParseRoundTrip() {
        val custom = AppSettings(themeId = "emerald", accentHue = 160f,
            fontScale = 1.15f, density = "large", animations = false,
            defaultPlatform = "Shorts 9:16", defaultResolution = "720",
            defaultFps = 24, defaultBitrateMbps = 8,
            defaultRenderMode = "max", defaultMusicVolume = 0.4f,
            defaultDucking = true, defaultAudioBitrateKbps = 192,
            defaultSubtitleStyle = "hormozi",
            defaultSubtitlePosition = "top", defaultSubtitleBurnIn = true,
            defaultSceneDurationSec = 5, defaultSceneMotion = "ken_burns",
            defaultSceneTransition = "fade", backupIntervalDays = 3,
            exportHistoryLimit = 25, haptics = false,
            largerTouch = true, reduceMotion = true)
        assertEquals(normalizeSettings(custom), parseSettings(serializeSettings(custom)))
        assertNull(parseSettings("not json"))
        assertNull(parseSettings(""))
        assertNull(parseSettings(null))
        // Missing fields fall back to defaults (forward compatibility).
        val partial = parseSettings("{\"themeId\":\"soft_rose\",\"language\":\"ar\",\"defaultPlatform\":\"YouTube 16:9\"}")!!
        assertEquals("soft_rose", partial.themeId)
        assertEquals(30, partial.defaultFps)
    }

    @Test
    fun normalizeSettingsClampsAndValidates() {
        val n = normalizeSettings(AppSettings(themeId = "bogus",
            accentHue = 400f, fontScale = 3f, density = "huge",
            defaultFps = 99, defaultSceneMotion = "spin",
            defaultAudioBitrateKbps = 200, backupIntervalDays = 0,
            exportHistoryLimit = 9999))
        assertEquals(BRAND_THEME_ID, n.themeId)
        assertEquals(40f, n.accentHue, 0.001f)
        assertEquals(1.3f, n.fontScale, 0.001f)
        assertEquals("comfortable", n.density)
        assertEquals(30, n.defaultFps)
        assertEquals("none", n.defaultSceneMotion)
        assertEquals(192, n.defaultAudioBitrateKbps)
        assertEquals(1, n.backupIntervalDays)
        assertEquals(200, n.exportHistoryLimit)
    }

    @Test
    fun resetSettingsSectionKeepsOthers() {
        val custom = AppSettings(themeId = "night_blue",
            defaultFps = 24, haptics = false)
        val resetAppearance = resetSettingsSection(custom, "appearance")
        assertEquals(BRAND_THEME_ID, resetAppearance.themeId)
        assertEquals(24, resetAppearance.defaultFps)
        assertFalse(resetAppearance.haptics)
        assertEquals(AppSettings(), resetSettingsSection(custom, "all"))
        assertEquals(custom, resetSettingsSection(custom, "unknown"))
    }

    @Test
    fun settingsSearchMatchesSections() {
        assertTrue(settingsSectionMatches("appearance", ""))
        assertTrue(settingsSectionMatches("appearance", "ثيم"))
        assertTrue(settingsSectionMatches("audio", "موسيقى"))
        assertTrue(settingsSectionMatches("storage", "نسخ احتياطي"))
        assertFalse(settingsSectionMatches("audio", "ثيم"))
        assertEquals(9, settingsSections.size)
    }

    @Test
    fun applyAppSettingsToNewProject() {
        val s = AppSettings(defaultResolution = "720", defaultFps = 24,
            defaultBitrateMbps = 8, defaultRenderMode = "fast",
            defaultNarrationVolume = 1.2f, defaultMusicVolume = 0.3f,
            defaultDucking = true, defaultDuckingLevelPercent = 20,
            defaultAudioBitrateKbps = 256,
            defaultSubtitleStyle = "hormozi",
            defaultSubtitlePosition = "top",
            defaultSubtitleScale = 1.4f,
            defaultSubtitleColor = "cyan",
            defaultSubtitleBurnIn = true)
        val p = applyAppSettingsToProject(
            VideoProject(title = "جديد"), s)
        assertEquals("720", p.resolution)
        assertEquals(24, p.fps)
        assertEquals(8, p.bitrateMbps)
        assertEquals("fast", p.renderMode)
        assertEquals(0.3f, p.musicVolume, 0.001f)
        assertTrue(p.ducking)
        assertEquals(20, p.duckingLevelPercent)
        assertEquals(256, p.audioBitrateKbps)
        assertEquals("top", p.subtitlePosition)
        assertEquals(1.4f, p.subtitleScale, 0.001f)
        assertEquals("cyan", p.subtitleColor)
        assertTrue(p.subtitleBurnIn)
    }

    @Test
    fun defaultSceneUsesUserDefaults() {
        val scene = defaultScene(AppSettings(
            defaultSceneDurationSec = 5,
            defaultSceneMotion = "zoom_in",
            defaultSceneTransition = "fade"), "مشهد 1")
        assertEquals(5, scene.duration)
        assertEquals("zoom_in", scene.motion)
        assertEquals("fade", scene.transition)
        assertEquals("مشهد 1", scene.title)
    }

    @Test
    fun backupReminderIntervalRespected() {
        val now = 100L * 24 * 60 * 60 * 1000
        val threeDaysAgo = now - 3L * 24 * 60 * 60 * 1000
        assertFalse(backupReminderDue(true, threeDaysAgo, now, 7))
        assertTrue(backupReminderDue(true, threeDaysAgo, now, 3))
        assertFalse(backupReminderDue(false, 0L, now, 1))
        assertTrue(backupReminderDue(true, 0L, now, 30))
    }

    // ---------- 3.2 performance + compatibility ----------

    @Test
    fun classifyDevice_tiersAndTuning() {
        assertEquals(DeviceTier.WEAK, classifyDevice(2048, false, 8, 30).tier)
        assertEquals(DeviceTier.WEAK, classifyDevice(8192, true, 8, 30).tier)
        assertEquals(DeviceTier.MEDIUM, classifyDevice(4096, false, 8, 30).tier)
        assertEquals(DeviceTier.STRONG, classifyDevice(12288, false, 8, 34).tier)
        assertEquals("720", classifyDevice(2048, false, 8, 30).recommendedResolution)
        assertEquals(24, classifyDevice(2048, false, 8, 30).recommendedFps)
    }

    @Test
    fun tuneProject_userChoiceWins() {
        val weak = classifyDevice(2048, false, 8, 30)
        val p = VideoProject(title = "x", resolution = "1080", fps = 30)
        assertEquals("720", tuneProjectForDevice(p, weak, false).resolution)
        assertEquals("1080", tuneProjectForDevice(p, weak, true).resolution)
    }

    @Test
    fun fastText_singlePassHelpers() {
        assertEquals(listOf("أول.", "ثانٍ؟", "ثالث"),
            splitSentencesFast("أول. ثانٍ؟\nثالث"))
        assertEquals(4, countWordsFast("  واحد اثنان   ثلاثة أربعة "))
        val (out, n) = replaceCountedFast("باب باب باب", "باب", "نافذة")
        assertEquals("نافذة نافذة نافذة", out); assertEquals(3, n)
        assertTrue(capText("x".repeat(300_000)).truncated)
        assertFalse(capText("قصير").truncated)
    }

    @Test
    fun chunkingAndWorkersBounded() {
        assertEquals(listOf(0..199, 200..399, 400..449), chunkRanges(450, 200))
        assertTrue(needsChunking(500)); assertFalse(needsChunking(50))
        assertEquals(4, boundedWorkers(8, 16))
        assertEquals(2, boundedWorkers(2, 4))
        assertEquals(1, boundedWorkers(0, 4))
    }

    @Test
    fun apiGuards_bySdk() {
        assertEquals("mediaProcessing", fgsTypeForSdk(35))
        assertEquals("dataSync", fgsTypeForSdk(30))
        assertEquals("none", fgsTypeForSdk(26))
        assertFalse(mediaStoreRelativePathSupported(28))
        assertTrue(mediaStoreRelativePathSupported(29))
        assertTrue(notificationsPermissionNeeded(33))
        assertFalse(notificationsPermissionNeeded(32))
        assertTrue(hardwareAcceleratedFlagSupported(29))
        assertTrue(mediaRecorderContextSupported(31))
        assertTrue(playbackParamsSupported(26))
    }

    @Test
    fun perfLog_capsAndFormats() {
        PerfLog.clear()
        repeat(60) { PerfLog.record("عملية $it", it.toLong(), it.toLong()) }
        assertEquals(50, PerfLog.snapshot().size)
        assertEquals("عملية 59", PerfLog.snapshot().first().label)
        PerfLog.clear()
        assertEquals("500 مللي ثانية", formatPerfMs(500))
        assertTrue(formatPerfMs(2500).contains("ثانية"))
    }

    @Test
    fun adaptiveWaveformStep_scales() {
        val weak = classifyDevice(2048, false, 8, 30)
        assertEquals(8, adaptiveWaveformStep(60, weak))
        assertEquals(16, adaptiveWaveformStep(900, weak))
        assertEquals(32, adaptiveWaveformStep(3600, weak))
    }

    @Test
    fun oldProjectJson_migratesWithDefaults() {
        // Minimal pre-1.0 shape: only id/title/platform/scenes basics.
        val json = """[{"id":"p1","title":"قديم","platform":"YouTube 16:9",""" +
            """"scenes":[{"id":"s1","title":"مشهد","duration":5}]}]"""
        val parsed = parseProjects(json)
        assertEquals(1, parsed.size)
        assertEquals("قديم", parsed[0].title)
        assertEquals(1, parsed[0].scenes.size)
        assertEquals(5, parsed[0].scenes[0].duration)
        // Round-trip keeps it valid (no data loss on upgrade).
        val again = parseProjects(serializeProjects(parsed))
        assertEquals("قديم", again[0].title)
        assertTrue(projectsIntegrityProblems(serializeProjects(parsed)).isEmpty())
    }

    @Test
    fun voicePresets_coverCommunityCategories() {
        assertEquals(10, voicePresets.size)
        assertEquals("راوي وثائقي مهيب",
            voicePresetById("documentary").label)
        assertTrue(voicePresetById("child").pitch >
            voicePresetById("elder").pitch)
        assertEquals("documentary", voicePresetById("unknown").id)
    }

    @Test
    fun chunkTextForTts_splitsLongNarration() {
        val sentence = "هذه جملة عربية طويلة للتعليق الصوتي. "
        val chunks = chunkTextForTts(sentence.repeat(60), 200)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 210 })
        assertTrue(chunkTextForTts("  ").isEmpty())
        assertEquals(1, chunkTextForTts("نص قصير").size)
    }

    @Test
    fun pitchFactor_semitones() {
        assertEquals(1f, pitchFactorForSemitones(0f), 0.001f)
        assertEquals(2f, pitchFactorForSemitones(12f), 0.001f)
        assertEquals(0.5f, pitchFactorForSemitones(-12f), 0.001f)
    }

    @Test
    fun biquad_zeroGainIsNearIdentity() {
        val state = BiquadState(peakingBiquad(44100, 1000.0, 0.9, 0.0))
        var last = 0.0
        repeat(200) { last = state.process(0.5) }
        assertEquals(0.5, last, 0.02)
        assertTrue(eqBandsFor("clarity").isNotEmpty())
        assertTrue(eqBandsFor("none").isEmpty())
    }

    @Test
    fun voiceDsp_gateCompressEcho_bounded() {
        val settings = VoiceDspSettings(eq = "cinematic", echo = 0.3f,
            reverb = 0.3f, gate = true, compress = true, deEss = true)
        val input = FloatArray(44100) { i ->
            (kotlin.math.sin(i * 0.05) * 0.9).toFloat() }
        val out = processVoicePcm(input, 44100, settings)
        assertEquals(input.size, out.size)
        assertTrue(out.all { it in -1f..1f })
        val identity = processVoicePcm(input, 44100, VoiceDspSettings())
        assertTrue(identity.contentEquals(input))
    }

    @Test
    fun resamplePitch_changesLength() {
        val input = FloatArray(1000) { 0.5f }
        assertEquals(500, resamplePitch(input, 2f).size)
        assertEquals(2000, resamplePitch(input, 0.5f).size)
        assertEquals(1000, resamplePitch(input, 1f).size)
    }

    @Test
    fun voiceSegments_roundTripAndOffsets() {
        val project = VideoProject(title = "صوت", scenes = listOf(
            Scene(id = "a", duration = 5), Scene(id = "b", duration = 7)))
        assertEquals(0f, sceneStartOffsetSec(project, "a"), 0.001f)
        assertEquals(5f, sceneStartOffsetSec(project, "b"), 0.001f)
        val segments = listOf(VoiceSegment(sceneId = "b", uri = "file:///x.wav",
            offsetSec = 5f, volume = 0.8f, presetId = "elder"))
        val parsed = parseVoiceSegments(serializeVoiceSegments(segments))
        assertEquals(1, parsed.size)
        assertEquals("elder", parsed[0].presetId)
        assertEquals(5f, parsed[0].offsetSec, 0.001f)
        assertTrue(parseVoiceSegments("not json").isEmpty())
        assertTrue(estimateTtsSeconds("نص عربي للتعليق", 1f) >= 1)
    }

    @Test
    fun genState_migrationFromLegacyStatusAndMedia() {
        assertEquals("idea", effectiveGenState(Scene(status = "قيد التخطيط")))
        assertEquals("approved", effectiveGenState(Scene(status = "معتمد")))
        assertEquals("awaiting", effectiveGenState(Scene(status = "بانتظار توليد")))
        assertEquals("redo", effectiveGenState(Scene(status = "يحتاج إعادة")))
        assertEquals("imported", effectiveGenState(
            Scene(status = "قيد التخطيط", videoUri = "file:///a.mp4")))
        assertEquals("prompt_ready", effectiveGenState(
            Scene(status = "", imagePrompt = "king")))
        // explicit new field wins over legacy text
        assertEquals("checked", effectiveGenState(
            Scene(status = "قيد التخطيط", genState = "checked")))
        assertEquals("idea", effectiveGenState(
            Scene(status = "", genState = "bogus")))
    }

    @Test
    fun genState_transitionsValidated() {
        val idea = Scene(genState = "idea")
        assertEquals("prompt_ready",
            transitionSceneGen(idea, "prompt_ready")?.genState)
        assertNull(transitionSceneGen(idea, "approved"))
        assertNull(transitionSceneGen(idea, "imported"))
        val awaiting = transitionSceneGen(
            Scene(genState = "prompt_ready"), "awaiting", nowMs = 1234L)
        assertEquals(1234L, awaiting?.genSentAt)
        assertEquals("بانتظار توليد", awaiting?.status)
        val approved = Scene(genState = "approved")
        assertEquals("redo", transitionSceneGen(approved, "redo")?.genState)
        assertNull(transitionSceneGen(approved, "checked"))
        assertTrue(canGenTransition("checked", "approved"))
        assertFalse(canGenTransition("checked", "awaiting"))
    }

    @Test
    fun genBoard_countsTasksNextAndPending() {
        val scenes = listOf(
            Scene(id = "a", genState = "approved"),
            Scene(id = "b", genState = "awaiting", videoPrompt = "fly"),
            Scene(id = "c", genState = "idea"),
            Scene(id = "d", genState = "prompt_ready"))
        assertEquals(1, approvedSceneCount(scenes))
        assertEquals("1/4 مشهد معتمد", generationProgressLabel(scenes))
        assertEquals(1, nextIncompleteSceneIndex(scenes))
        assertEquals(3, generationTasks(scenes).size)
        assertEquals("فيديو", generationTasks(scenes)[0].kind)
        assertEquals(listOf(2, 3), pendingPromptScenes(scenes))
        assertEquals(1, generationCounts(scenes)["awaiting"])
        val (sent, changed) = markPromptReadySent(scenes, nowMs = 99L)
        assertEquals(1, changed)
        assertEquals("awaiting", effectiveGenState(sent[3]))
        assertEquals(99L, sent[3].genSentAt)
        assertNull(nextIncompleteSceneIndex(
            listOf(Scene(genState = "approved"))))
    }

    @Test
    fun genImport_assignsToAwaitingFirstAndAppendsExtras() {
        val scenes = listOf(
            Scene(id = "a", genState = "approved", videoUri = "old"),
            Scene(id = "b", genState = "awaiting"),
            Scene(id = "c", genState = "idea"))
        val (updated, assigned) = assignImportedClips(
            scenes, listOf("file:///1.mp4", "file:///2.mp4",
                "file:///3.mp4", "file:///4.mp4"))
        assertEquals(2, assigned)
        assertEquals("approved", effectiveGenState(updated[0]))
        assertEquals("old", updated[0].videoUri)
        assertEquals("file:///1.mp4", updated[1].videoUri)
        assertEquals("imported", effectiveGenState(updated[1]))
        assertEquals("file:///2.mp4", updated[2].videoUri)
        assertEquals(5, updated.size)
        assertEquals("imported", effectiveGenState(updated[4]))
        val attached = sceneAfterMediaAttached(
            Scene(genState = "approved"), "video", "file:///x.mp4")
        assertEquals("imported", effectiveGenState(attached))
    }

    @Test
    fun genState_persistsAndPendingPack() {
        val project = VideoProject(title = "حلقة", scenes = listOf(
            Scene(id = "a", title = "هوك", genState = "awaiting",
                genPlatform = "Pavo", genSentAt = 42L),
            Scene(id = "b", title = "منارة", genState = "idea",
                imagePrompt = "tower")))
        val parsed = parseProjects(serializeProjects(listOf(project)))[0]
        assertEquals("awaiting", parsed.scenes[0].genState)
        assertEquals("Pavo", parsed.scenes[0].genPlatform)
        assertEquals(42L, parsed.scenes[0].genSentAt)
        val pack = pendingPromptsText(project)
        assertTrue(pack.contains("منارة"))
        assertFalse(pack.contains("== المشهد 1"))
        assertTrue(buildPromptPack(project).contains("حالة التوليد"))
        assertTrue(qcCheckResults(project).any {
            it.first.contains("معتمدة توليديًا") && !it.second })
    }

    @Test
    fun references_capRolesAndReadiness() {
        var project = VideoProject(title = "ملوك اليمن", scenes = listOf(
            Scene(id = "a", needsCharacter = true),
            Scene(id = "b")))
        assertEquals(listOf(0), scenesMissingCharacterReference(project))
        assertFalse(sceneReferenceReady(project, project.scenes[0]))
        assertTrue(sceneReferenceReady(project, project.scenes[1]))
        repeat(4) { i ->
            project = projectWithCharacterReference(
                project, "file:///ref$i.jpg")!! }
        assertEquals(4, characterReferenceUris(project).size)
        assertEquals(null, projectWithCharacterReference(
            project, "file:///extra.jpg"))
        assertTrue(scenesMissingCharacterReference(project).isEmpty())
        assertTrue(referenceReadinessLabel(project).contains("جاهزة"))
        val scene = sceneWithReference(project.scenes[0],
            "place", "file:///place.jpg")
        assertEquals("file:///place.jpg",
            sceneReferenceUri(scene, "place"))
        assertEquals("مكان", referenceRoleLabel("place"))
        project = projectWithoutCharacterReference(
            project, "file:///ref0.jpg")
        assertEquals(3, characterReferenceUris(project).size)
        assertEquals(emptyList<String>(), parseUriListJson("broken"))
    }

    @Test
    fun styleLock_injectsIntoPromptsAndNegative() {
        val project = VideoProject(title = "حلقة",
            styleLock = "yemeni cinematic gold",
            colorPalette = "sand and bronze",
            eraEnvironment = "ancient Yemen",
            forbiddenElements = "cars, neon",
            scenes = listOf(Scene(title = "هوك")))
        val image = buildImagePrompt(project, project.scenes[0])
        assertTrue(image.contains("locked style"))
        assertTrue(image.contains("yemeni cinematic gold"))
        assertTrue(buildVideoPrompt(project, project.scenes[0])
            .contains("ancient Yemen"))
        assertTrue(negativePromptText(project).contains("cars, neon"))
        assertTrue(styleLockText(project).contains("قفل") ||
            styleLockText(project).contains("الأسلوب المقفل"))
        assertEquals("", styleLockSuffix(VideoProject(title = "x")))
    }

    @Test
    fun generationSettings_sceneOverridesProject() {
        val project = VideoProject(title = "حلقة",
            platform = "Shorts 9:16", projectSeed = "42",
            genModelDefault = "model-a",
            scenes = listOf(
                Scene(id = "a", duration = 5),
                Scene(id = "b", duration = 8, genSeed = "7",
                    genModel = "model-b", genAspect = "1:1",
                    genDurationSec = 10, genPlatform = "Pavo")))
        assertEquals("42", effectiveSeed(project, project.scenes[0]))
        assertEquals("7", effectiveSeed(project, project.scenes[1]))
        assertEquals("model-a",
            effectiveGenModel(project, project.scenes[0]))
        assertEquals("9:16",
            effectiveGenAspect(project, project.scenes[0]))
        assertEquals("1:1",
            effectiveGenAspect(project, project.scenes[1]))
        assertEquals(5, effectiveGenDurationSec(project.scenes[0]))
        assertEquals(10, effectiveGenDurationSec(project.scenes[1]))
        val text = generationSettingsText(project, project.scenes[1])
        assertTrue(text.contains("Pavo") && text.contains("seed: 7"))
    }

    @Test
    fun references_persistAndPackAndMediaBin() {
        val project = VideoProject(title = "ملوك اليمن",
            characterName = "إفريقيس",
            characterRefUrisJson = uriListToJson(
                listOf("file:///face.jpg")),
            styleLock = "golden documentary",
            projectSeed = "99",
            scenes = listOf(Scene(id = "a", title = "هوك",
                needsCharacter = true,
                refPlaceUri = "file:///palace.jpg",
                genSeed = "5", genModel = "m1")))
        val parsed = parseProjects(
            serializeProjects(listOf(project)))[0]
        assertEquals(listOf("file:///face.jpg"),
            characterReferenceUris(parsed))
        assertEquals("golden documentary", parsed.styleLock)
        assertEquals("99", parsed.projectSeed)
        assertTrue(parsed.scenes[0].needsCharacter)
        assertEquals("file:///palace.jpg",
            parsed.scenes[0].refPlaceUri)
        val pack = buildPromptPack(parsed)
        assertTrue(pack.contains("character-reference-1.jpg"))
        assertTrue(pack.contains("scene-1-place-reference.jpg"))
        assertTrue(pack.contains("seed: 5"))
        assertTrue(pack.contains("قفل الأسلوب"))
        assertTrue(pendingPromptsText(parsed)
            .contains("الصور المرجعية"))
        val bin = mediaBinEntries(parsed)
        assertTrue(bin.any { it.kind == "reference" &&
            it.label.contains("مرجع شخصية") })
        assertTrue(bin.any { it.kind == "reference" &&
            it.label.contains("مرجع مكان") })
    }

    @Test
    fun settings_generationDefaultsApplyToNewProject() {
        val settings = AppSettings(defaultGenPlatform = "Pavo",
            defaultGenModel = "m1", defaultStyleLock = "locked",
            defaultForbiddenElements = "cars")
        val project = applyAppSettingsToProject(
            VideoProject(title = "جديد",
                scenes = listOf(Scene(title = "أ"),
                    Scene(title = "ب", genPlatform = "Other"))),
            settings)
        assertEquals("locked", project.styleLock)
        assertEquals("cars", project.forbiddenElements)
        assertEquals("m1", project.genModelDefault)
        assertEquals("Pavo", project.scenes[0].genPlatform)
        assertEquals("Other", project.scenes[1].genPlatform)
        val parsed = parseSettings(serializeSettings(settings))!!
        assertEquals("Pavo", parsed.defaultGenPlatform)
        assertEquals("locked", parsed.defaultStyleLock)
        assertEquals("", resetSettingsSection(
            settings, "generation").defaultGenPlatform)
        assertTrue(settingsSectionMatches("generation", "بذرة"))
    }

    // ---------- 3.6 smart import + clip quality ----------

    @Test
    fun importFilename_sceneNumberPatterns() {
        assertEquals(3, sceneNumberFromFilename("scene_03.mp4"))
        assertEquals(3, sceneNumberFromFilename("SH03.mp4"))
        assertEquals(12, sceneNumberFromFilename("shot-12-final.mp4"))
        assertEquals(3, sceneNumberFromFilename("مشهد3.mp4"))
        assertEquals(7, sceneNumberFromFilename("لقطة_٧.mp4"))
        assertEquals(5, sceneNumberFromFilename("05.mp4"))
        assertEquals(9, sceneNumberFromFilename("clip_09.mp4"))
        assertEquals(null, sceneNumberFromFilename("final-720p.mp4"))
        assertEquals(null, sceneNumberFromFilename("intro10s.mp4"))
        assertEquals(null, sceneNumberFromFilename("king.mp4"))
    }

    @Test
    fun importMatch_filenameDurationOrderAndExtra() {
        val scenes = listOf(
            Scene(id = "a", genState = "approved", videoUri = "old"),
            Scene(id = "b", genState = "awaiting", duration = 10),
            Scene(id = "c", genState = "awaiting", duration = 5),
            Scene(id = "d", genState = "redo", duration = 8))
        val clips = listOf(
            ImportClipCandidate("u1", "scene_04.mp4", 8000),
            ImportClipCandidate("u2", "king.mp4", 5100),
            ImportClipCandidate("u3", "palace.mp4", null),
            ImportClipCandidate("u4", "extra.mp4", null))
        val matches = proposeImportMatches(scenes, clips)
        assertEquals(3, matches[0].sceneIndex)
        assertEquals(95, matches[0].confidence)
        assertEquals(2, matches[1].sceneIndex) // duration 5.1s ~ scene 3
        assertEquals(1, matches[2].sceneIndex) // order: last pending
        assertEquals(IMPORT_NEW_SCENE, matches[3].sceneIndex)
        assertTrue(matches.none { it.sceneIndex == 0 }) // approved skipped
    }

    @Test
    fun importApply_skipNewAndHistory() {
        val scenes = listOf(
            Scene(id = "a", genState = "awaiting",
                videoUri = "file:///old.mp4"),
            Scene(id = "b", genState = "awaiting"))
        val clips = listOf(
            ImportClipCandidate("file:///new.mp4", "scene_01.mp4"),
            ImportClipCandidate("file:///skip.mp4", "x.mp4"),
            ImportClipCandidate("file:///extra.mp4", "y.mp4"))
        val (updated, applied) = applyImportMatches(scenes, clips,
            listOf(0, IMPORT_SKIP, IMPORT_NEW_SCENE), nowMs = 1000L)
        assertEquals(2, applied)
        assertEquals("file:///new.mp4", updated[0].videoUri)
        assertEquals("imported", effectiveGenState(updated[0]))
        assertEquals(1, sceneClipHistory(updated[0]).size)
        assertEquals("file:///old.mp4",
            sceneClipHistory(updated[0])[0].uri)
        assertEquals("", updated[1].videoUri)
        assertEquals(3, updated.size)
        assertEquals("file:///extra.mp4", updated[2].videoUri)
        assertEquals(1, nextImportAssignment(0, 2))
        assertEquals(IMPORT_NEW_SCENE, nextImportAssignment(1, 2))
        assertEquals(IMPORT_SKIP, nextImportAssignment(IMPORT_NEW_SCENE, 2))
        assertEquals(0, nextImportAssignment(IMPORT_SKIP, 2))
    }

    @Test
    fun frameAnalysis_blackFrozenAndMotion() {
        val black = IntArray(16) { 0 }
        val still = IntArray(16) { 120 }
        val moved = IntArray(16) { 180 }
        val frozen = analyzeFrameLumas(listOf(still, still, still))
        assertEquals(0f, frozen.motionScore, 0.001f)
        assertEquals(1f, frozen.frozenRatio, 0.001f)
        assertEquals(0f, frozen.blackRatio, 0.001f)
        val dark = analyzeFrameLumas(listOf(black, black, still))
        assertEquals(2f / 3f, dark.blackRatio, 0.001f)
        val moving = analyzeFrameLumas(listOf(still, moved, still))
        assertEquals(60f, moving.motionScore, 0.001f)
        assertEquals(0f, moving.frozenRatio, 0.001f)
        val luma = lumaFromArgb(intArrayOf(0xFF000000.toInt(),
            0xFFFFFFFF.toInt()))
        assertEquals(0, luma[0])
        assertEquals(255, luma[1])
    }

    @Test
    fun clipQuality_verdictThresholds() {
        val moving = listOf(IntArray(16) { 100 }, IntArray(16) { 140 },
            IntArray(16) { 90 }, IntArray(16) { 150 })
        val good = evaluateClipQuality("u", 1L, 10, 10_000, 720, 1280,
            30f, 4_000_000, moving)
        assertEquals("good", good.verdict)
        val still = listOf(IntArray(16) { 120 }, IntArray(16) { 120 },
            IntArray(16) { 120 }, IntArray(16) { 120 })
        val frozen = evaluateClipQuality("u", 1L, 10, 10_000, 720, 1280,
            30f, 4_000_000, still)
        assertEquals("poor", frozen.verdict)
        assertTrue(frozen.issues.any { it.contains("ثابت") })
        val black = evaluateClipQuality("u", 1L, 10, 10_000, 720, 1280,
            30f, 4_000_000,
            listOf(IntArray(16) { 0 }, IntArray(16) { 2 },
                IntArray(16) { 100 }, IntArray(16) { 140 }))
        assertEquals("warn", black.verdict)
        val shortLow = evaluateClipQuality("u", 1L, 10, 3_000, 320, 568,
            24f, 2_000_000, moving)
        assertEquals("poor", shortLow.verdict)
        val unreadable = evaluateClipQuality("u", 1L, 10, 0, 0, 0,
            0f, 0, emptyList())
        assertEquals("poor", unreadable.verdict)
    }

    @Test
    fun clipQuality_persistsStaleGuardAndHistoryRestore() {
        val quality = evaluateClipQuality("file:///a.mp4", 5L, 10,
            10_000, 720, 1280, 30f, 4_000_000,
            listOf(IntArray(16) { 100 }, IntArray(16) { 150 }))
        var scene = Scene(id = "a", videoUri = "file:///a.mp4",
            genState = "checked",
            clipQualityJson = clipQualityToJson(quality))
        assertEquals("good", sceneQualityVerdict(scene))
        val project = VideoProject(title = "حلقة", scenes = listOf(scene))
        val parsed = parseProjects(serializeProjects(listOf(project)))[0]
        assertEquals("good", sceneQualityVerdict(parsed.scenes[0]))
        // Replacing the clip clears stale quality and keeps history.
        scene = sceneWithImportedClip(scene, "file:///b.mp4", nowMs = 9L)
        assertEquals("unchecked", sceneQualityVerdict(scene))
        assertEquals("imported", effectiveGenState(scene))
        assertEquals(1, sceneClipHistory(scene).size)
        assertTrue(sceneClipHistory(scene)[0].qualitySummary
            .contains("جيد"))
        val restored = restoreHistoryClip(scene,
            sceneClipHistory(scene)[0], nowMs = 11L)
        assertEquals("file:///a.mp4", restored.videoUri)
        assertEquals("file:///b.mp4", sceneClipHistory(restored)[0].uri)
        assertEquals(null, parseClipQuality("broken"))
        assertEquals(emptyList<ClipHistoryEntry>(),
            parseClipHistory("broken"))
    }

    @Test
    fun regenMark_failedQualityAndCohesion() {
        val poor = evaluateClipQuality("file:///a.mp4", 5L, 10,
            10_000, 720, 1280, 30f, 4_000_000,
            listOf(IntArray(16) { 120 }, IntArray(16) { 120 }))
        val scene = markSceneNeedsRegen(
            Scene(id = "a", title = "هوك", videoUri = "file:///a.mp4",
                genState = "checked",
                clipQualityJson = clipQualityToJson(poor)),
            "quality", "حركة ثابتة")
        assertEquals("redo", effectiveGenState(scene))
        assertTrue(regenReasonText(scene).contains("حركة ثابتة"))
        val project = VideoProject(title = "حلقة", scenes = listOf(scene,
            Scene(id = "b", videoUri = "file:///b.mp4")))
        assertEquals(listOf(0), scenesWithFailedQuality(project))
        assertTrue(qualityCountsLabel(project).contains("ضعيف 1"))
        assertTrue(qcCheckResults(project).any {
            it.first.contains("ضعيفة الجودة") && !it.second })
        assertTrue(mediaBinEntries(project).any {
            it.kind == "video" && it.label.contains("جودة: ضعيف") })
        assertTrue(pendingPromptsText(project)
            .contains("سبب إعادة التوليد"))
        val parsed = parseProjects(serializeProjects(listOf(project)))[0]
        assertEquals("حركة ثابتة", parsed.scenes[0].regenReason)
        assertEquals("quality", parsed.scenes[0].regenReasonKind)
    }

    // --- 3.7 generation history + cost/time ---

    @Test
    fun genHistory_logLifecycleAndStats() {
        val scene = Scene(id = "a", title = "هوك", genPlatform = "Pavo",
            genModel = "Agnes", genSeed = "42", genState = "awaiting")
        var project = VideoProject(title = "حلقة", scenes = listOf(scene),
            genCostPerAttempt = 0.5, genCostCurrency = "USD",
            genPlatformCostsJson = platformCostsToJson(
                mapOf("Pavo" to 0.25)))
        project = logGenSent(project, listOf("a"), nowMs = 1_000L)
        var attempts = projectGenHistory(project)
        assertEquals(1, attempts.size)
        assertEquals("Pavo", attempts[0].platform)
        assertEquals("Agnes", attempts[0].model)
        assertEquals("42", attempts[0].seed)
        assertEquals(0.25, attempts[0].cost, 0.001) // platform price wins
        assertEquals("pending", attempts[0].verdict)
        project = logGenImported(project, listOf("a"), nowMs = 61_000L)
        project = logGenQuality(project, "a", "good")
        project = logGenVerdict(project, "a", "approved")
        attempts = projectGenHistory(project)
        assertEquals(1, attempts.size) // same attempt updated, not duplicated
        assertEquals(61_000L, attempts[0].importedAtMs)
        assertEquals("good", attempts[0].quality)
        assertEquals("approved", attempts[0].verdict)
        val stats = generationStats(attempts)
        assertEquals(100, stats.successRatePercent)
        assertEquals(60_000L, stats.avgWaitMs)
        assertEquals(0.25, stats.costByCurrency["USD"] ?: -1.0, 0.001)
        assertEquals(1, stats.attemptsByPlatform["Pavo"])
        assertTrue(genStatsLabel(project).contains("نجاح 100"))
        assertTrue(generationReportText(project).contains("هوك"))
        assertTrue(generationReportText(project).contains("0.25 USD"))
    }

    @Test
    fun genHistory_rejectedRetryAndPersistence() {
        val scene = Scene(id = "a", title = "مشهد", genPlatform = "Kapy")
        var project = VideoProject(title = "حلقة", scenes = listOf(scene),
            genCostPerAttempt = 2.0, genCostCurrency = "نقاط")
        project = logGenSent(project, listOf("a"), nowMs = 1_000_000L)
        project = logGenImported(project, listOf("a"), nowMs = 1_120_000L)
        project = logGenVerdict(project, "a", "rejected", "وجه تغيّر")
        project = logGenSent(project, listOf("a"), nowMs = 1_200_000L)
        project = logGenImported(project, listOf("a"), nowMs = 1_260_000L)
        project = logGenVerdict(project, "a", "approved")
        val stats = generationStats(projectGenHistory(project))
        assertEquals(2, stats.attempts)
        assertEquals(50, stats.successRatePercent)
        assertEquals(90_000L, stats.avgWaitMs)
        assertEquals(4.0, stats.costByCurrency["نقاط"] ?: -1.0, 0.001)
        // Persists through project save/load; old saves default empty.
        val parsed = parseProjects(serializeProjects(listOf(project)))[0]
        assertEquals(2, projectGenHistory(parsed).size)
        assertEquals("وجه تغيّر",
            projectGenHistory(parsed)[0].reason)
        assertEquals(2.0, parsed.genCostPerAttempt, 0.001)
        assertEquals("نقاط", parsed.genCostCurrency)
        val legacy = parseProjects(
            "[{\"title\":\"قديم\",\"scenes\":[]}]")[0]
        assertEquals(0, projectGenHistory(legacy).size)
        assertEquals("USD", legacy.genCostCurrency)
        assertEquals(emptyList<GenAttempt>(), parseGenHistory("broken"))
    }

    @Test
    fun genHistory_platformCostsAndSettingsDefaults() {
        assertEquals(mapOf("Pavo" to 0.25, "Kapy" to 0.0),
            parsePlatformCosts("{\"Pavo\":0.25,\"Kapy\":0,\"\":5}"))
        assertEquals(emptyMap<String, Double>(),
            parsePlatformCosts("broken"))
        val settings = AppSettings(defaultGenPlatform = "Pavo",
            defaultGenCostPerAttempt = 0.5, defaultGenCurrency = "SAR",
            genPlatformCostsJson = platformCostsToJson(
                mapOf("Pavo" to 0.25)))
        val parsedSettings = parseSettings(serializeSettings(settings))!!
        assertEquals(0.5, parsedSettings.defaultGenCostPerAttempt, 0.001)
        assertEquals("SAR", parsedSettings.defaultGenCurrency)
        assertEquals(0.25, parsePlatformCosts(
            parsedSettings.genPlatformCostsJson)["Pavo"] ?: -1.0, 0.001)
        val project = applyAppSettingsToProject(
            VideoProject(title = "جديد",
                scenes = listOf(Scene(id = "a"))), settings)
        assertEquals(0.5, project.genCostPerAttempt, 0.001)
        assertEquals("SAR", project.genCostCurrency)
        assertEquals(0.25, estimatedAttemptCost(project, "Pavo"), 0.001)
        assertEquals(0.5, estimatedAttemptCost(project, "أخرى"), 0.001)
        val reset = resetSettingsSection(settings, "generation")
        assertEquals(0.0, reset.defaultGenCostPerAttempt, 0.001)
        assertEquals("", reset.genPlatformCostsJson)
    }

    @Test
    fun genHistory_capAndOrphanReport() {
        val many = (1..(MAX_GEN_ATTEMPTS + 5)).map {
            GenAttempt(sceneId = "x$it", sentAtMs = it.toLong()) }
        assertEquals(MAX_GEN_ATTEMPTS,
            parseGenHistory(genHistoryToJson(many)).size)
        val project = withGenHistory(
            VideoProject(title = "حلقة", scenes = emptyList()),
            listOf(GenAttempt(sceneId = "gone", sceneTitle = "محذوف",
                platform = "Pavo", verdict = "approved", cost = 1.0)))
        assertTrue(generationReportText(project)
            .contains("مشاهد محذوفة"))
        assertEquals("غير معروف", formatWaitMs(0))
        assertEquals("2د", formatWaitMs(120_000))
    }

    // --- 3.8 richer local motion ---

    @Test
    fun motion38_easingEndpointsAndShapes() {
        listOf("linear", "ease_in", "ease_out", "ease_in_out",
            "cinematic", "unknown").forEach { easing ->
            assertEquals(0f, easeMotionProgress(0f, easing), 0.0001f)
            assertEquals(1f, easeMotionProgress(1f, easing), 0.0001f)
        }
        assertTrue(easeMotionProgress(0.5f, "ease_in") < 0.5f)
        assertTrue(easeMotionProgress(0.5f, "ease_out") > 0.5f)
        assertEquals(0.5f, easeMotionProgress(0.5f, "ease_in_out"), 0.0001f)
        assertEquals("linear", normalizeMotionEasing("broken"))
        assertEquals("none", normalizeMotion38("broken"))
        assertEquals("none", normalizeMotionAtmosphere("broken"))
    }

    @Test
    fun motion38_curvedDiagonalAndCombinedPaths() {
        val arc = Scene(motion = "arc_right", motionEasing = "linear")
        val arcStart = motionTransformAt(arc, 0f)
        val arcMid = motionTransformAt(arc, 0.5f)
        val arcEnd = motionTransformAt(arc, 1f)
        assertTrue(arcStart.translateX < arcMid.translateX)
        assertTrue(arcMid.translateX < arcEnd.translateX)
        assertTrue(arcMid.translateY < arcStart.translateY)
        assertEquals(arcStart.translateY, arcEnd.translateY, 0.0001f)

        val diagonal = Scene(motion = "diagonal_up")
        assertTrue(motionTransformAt(diagonal, 1f).translateX >
            motionTransformAt(diagonal, 0f).translateX)
        assertTrue(motionTransformAt(diagonal, 1f).translateY <
            motionTransformAt(diagonal, 0f).translateY)

        val combined = Scene(motion = "zoom_pan_right")
        assertTrue(motionTransformAt(combined, 1f).scale >
            motionTransformAt(combined, 0f).scale)
        assertTrue(motionTransformAt(combined, 1f).translateX >
            motionTransformAt(combined, 0f).translateX)
    }

    @Test
    fun motion38_intensitySpeedParallaxHandheld() {
        val base = Scene(motion = "zoom_in", motionIntensity = 1f)
        val strong = base.copy(motionIntensity = 2f)
        assertTrue(motionTransformAt(strong, 1f).scale >
            motionTransformAt(base, 1f).scale)
        val slow = base.copy(motionSpeed = 0.5f)
        val fast = base.copy(motionSpeed = 2f)
        assertTrue(motionTransformAt(slow, 1f).scale <
            motionTransformAt(base, 1f).scale)
        assertEquals(motionTransformAt(base, 1f).scale,
            motionTransformAt(fast, 0.5f).scale, 0.0001f)

        val still = Scene(motion = "none")
        val parallax = still.copy(motionParallax = 1f)
        assertTrue(sceneHasAdvancedMotion(parallax))
        assertTrue(motionTransformAt(parallax, 1f).scale > 1f)
        assertTrue(motionTransformAt(parallax, 1f).translateX !=
            motionTransformAt(parallax, 0f).translateX)
        val handheld = still.copy(motionHandheld = 1f)
        assertTrue(sceneHasAdvancedMotion(handheld))
        assertTrue(kotlin.math.abs(
            motionTransformAt(handheld, 0.3f).rotationDeg) > 0f)
        assertFalse(sceneHasAdvancedMotion(still))
    }

    @Test
    fun motion38_recipesApplyAndPersistence() {
        val source = motionRecipePreset(Scene(id = "a"), "living_city")
        assertEquals("arc_right", source.motion)
        assertEquals("light_sweep", source.motionAtmosphere)
        val scenes = listOf(source, Scene(id = "b"), Scene(id = "c"))
        val all = applyMotionRecipeToAll(scenes, source)
        assertEquals("arc_right", all[1].motion)
        assertEquals(source.motionParallax, all[2].motionParallax, 0.0001f)
        val following = applyMotionRecipeToFollowing(scenes, 1, source)
        assertEquals("none", following[1].motion)
        assertEquals("arc_right", following[2].motion)
        assertEquals("arc_right", copySceneSettings(source, scenes[1]).motion)

        val project = VideoProject(title = "مدينة", scenes = listOf(source))
        val parsed = parseProjects(serializeProjects(listOf(project)))[0]
        assertEquals("arc_right", parsed.scenes[0].motion)
        assertEquals("ease_in_out", parsed.scenes[0].motionEasing)
        assertEquals("light_sweep", parsed.scenes[0].motionAtmosphere)
        val legacy = parseProjects(
            "[{\"title\":\"قديم\",\"scenes\":[{\"motion\":\"zoom_in\"}]}]")[0]
        assertEquals("linear", legacy.scenes[0].motionEasing)
        assertEquals(1f, legacy.scenes[0].motionIntensity, 0.0001f)
        assertEquals(0f, legacy.scenes[0].motionParallax, 0.0001f)
        assertTrue(motionDescription38(source).contains("قوس يمين"))
        assertTrue(motionPromptText38(source).contains("curved arc"))
        assertTrue(motionSummaryLabel38(project).contains("بارالاكس 1"))
        assertTrue(sceneNeedsVideoEffects(source, "image", false, false))
        assertFalse(sceneNeedsVideoEffects(source, "video", false, false))
    }

    @Test
    fun recipe39_fullProjectFromOneTitle() {
        val muluk = recipeProject("recipe_muluk", "إفريقيس")
        assertEquals("recipe_muluk", muluk.recipeKind)
        assertEquals("YouTube 16:9", muluk.platform)
        assertTrue(muluk.scenes.size >= 6)
        assertTrue(muluk.scenes.all {
            it.imagePrompt.isNotBlank() && it.videoPrompt.isNotBlank() &&
                it.voiceText.isNotBlank() &&
                effectiveGenState(it) == "prompt_ready" })
        assertTrue(muluk.styleLock.isNotBlank())
        assertTrue(muluk.forbiddenElements.isNotBlank())
        assertEquals("documentary", muluk.voicePreset)
        assertTrue(muluk.narration.contains("إفريقيس"))
        val cues = parseSrt(muluk.subtitlesSrt).first
        assertEquals(muluk.scenes.size, cues.size)
        assertEquals(0L, cues.first().startMs)
        assertEquals(muluk.scenes.sumOf { it.duration } * 1000L,
            cues.last().endMs)
        assertTrue(pendingPromptsText(muluk).contains("قفل الأسلوب"))
        // template entry point routes recipes too
        assertEquals("recipe_muluk",
            templateProject("recipe_muluk", "س").recipeKind)
        assertTrue(templateKinds.any { it.first == "recipe_story" })
        assertTrue(templateDescription("recipe_city30").contains("٣٠"))
    }

    @Test
    fun recipe39_city30AndOtherRecipes() {
        val city = recipeProject("recipe_city30", "شبام")
        assertEquals(12, city.scenes.size)
        assertEquals(30, city.scenes.sumOf { it.duration })
        assertEquals("Shorts 9:16", city.platform)
        assertTrue(city.subtitleBurnIn)
        assertEquals("yellow", city.subtitleColor)
        assertTrue(city.scenes.all { it.genAspect == "9:16" })
        val curiosity = recipeProject("recipe_curiosity", "")
        assertEquals("excited", curiosity.voicePreset)
        assertTrue(curiosity.scenes.first().title.contains("هوك"))
        val story = recipeProject("recipe_story", "حكاية")
        assertEquals("story", story.voicePreset)
        assertTrue(story.scenes.any { it.needsCharacter })
        assertTrue(recipeKinds.all {
            recipeProject(it.kind, "عنوان").scenes.isNotEmpty() })
    }

    @Test
    fun recipe39_applyToExistingModes() {
        val existing = VideoProject(title = "مشروعي", tags = "خاص",
            narrationAudioUri = "content://voice",
            scenes = listOf(Scene(title = "قديم", duration = 5,
                imageUri = "content://img")))
        val replaced = applyRecipeToProject(existing, "recipe_story", "replace")
        assertEquals(existing.id, replaced.id)
        assertEquals("مشروعي", replaced.title)
        assertEquals("content://voice", replaced.narrationAudioUri)
        assertTrue(replaced.tags.contains("خاص"))
        assertTrue(replaced.scenes.none { it.title == "قديم" })
        val appended = applyRecipeToProject(existing, "recipe_city30", "append")
        assertEquals(13, appended.scenes.size)
        assertEquals("قديم", appended.scenes.first().title)
        // Existing scene had no cues; append adds one cue per recipe scene.
        assertEquals(appended.scenes.size - existing.scenes.size,
            parseSrt(appended.subtitlesSrt).first.size)
        val defaults = applyRecipeToProject(existing, "recipe_muluk", "defaults")
        // Defaults mode keeps the user's scenes, only stamping the
        // generation aspect from the recipe platform.
        assertEquals(existing.scenes.map { it.title },
            defaults.scenes.map { it.title })
        assertEquals(existing.scenes.map { it.duration },
            defaults.scenes.map { it.duration })
        assertTrue(defaults.scenes.all { it.genAspect.isNotBlank() })
        assertTrue(defaults.styleLock.isNotBlank())
        assertEquals("recipe_muluk", defaults.recipeKind)
    }

    @Test
    fun recipe39_settingsDoNotFlattenRecipe() {
        val recipe = recipeProject("recipe_city30", "كوكبان")
        val settings = AppSettings(defaultResolution = "720",
            defaultVoicePreset = "news", defaultStyleLock = "أسلوب آخر",
            defaultGenPlatform = "منصة", defaultGenCostPerAttempt = 2.5)
        val applied = applyAppSettingsToProject(recipe, settings)
        assertEquals(recipe.resolution, applied.resolution)
        assertEquals(recipe.voicePreset, applied.voicePreset)
        assertEquals(recipe.styleLock, applied.styleLock)
        assertEquals(2.5, applied.genCostPerAttempt, 0.0001)
        assertTrue(applied.scenes.all { it.genPlatform == "منصة" })
        // persistence + legacy migration
        val parsed = parseProjects(serializeProjects(listOf(recipe)))[0]
        assertEquals("recipe_city30", parsed.recipeKind)
        val legacy = parseProjects(
            "[{\"title\":\"قديم\",\"scenes\":[]}]")[0]
        assertEquals("", legacy.recipeKind)
        assertTrue(recipeSummaryLabel(recipe).contains("مدينة"))
        assertTrue(recipeSummaryLabel(legacy).contains("بلا وصفة"))
    }

    @Test
    fun storyboard39_timingAndNavigation() {
        val scenes = listOf(
            Scene(title = "أ", duration = 3, voiceText = "أول"),
            Scene(title = "ب", duration = 5, voiceText = "ثان"),
            Scene(title = "ج", duration = 2, notes = "ثالث"))
        val frames = storyboardFrames(scenes)
        assertEquals(listOf(0L, 3000L, 8000L), frames.map { it.startMs })
        assertEquals(10000L, storyboardTotalMs(scenes))
        assertEquals(0, storyboardSceneAt(scenes, 0L))
        assertEquals(1, storyboardSceneAt(scenes, 3000L))
        assertEquals(2, storyboardSceneAt(scenes, 99999L))
        assertEquals(null, storyboardSceneAt(emptyList(), 0L))
        assertEquals(0.5f, storyboardProgress(scenes, 5000L), 0.0001f)
        assertEquals(8000L, storyboardJumpMs(scenes, 3500L, 1))
        assertEquals(0L, storyboardJumpMs(scenes, 3500L, -1))
        assertEquals(8000L, storyboardJumpMs(scenes, 9000L, 5))
        assertEquals("ثالث", storyboardNarration(scenes[2]))
        val cues = recipeSubtitleCues(scenes)
        assertEquals("ثان", storyboardCueAt(cues, 4000L)?.text)
        assertEquals(null, storyboardCueAt(cues, 10000L))
    }

    // ---------- 4.0 consolidation ----------

    @Test
    fun appVersion_is400() {
        assertEquals("5.2.1", APP_VERSION)
    }

    // ---------- 4.1 crash fixes + global ----------

    @Test
    fun sanitize41_repairsDuplicateIdsForEditorOpen() {
        val dup = VideoProject(id = "same", title = "", scenes = listOf(
            Scene(id = "s", duration = 0), Scene(id = "s", duration = 9999),
            Scene(id = "", duration = 5)))
        val out = sanitizeProjects41(listOf(dup, dup.copy(title = "ب")))
        assertEquals(2, out.map { it.id }.distinct().size)
        assertEquals(3, out[0].scenes.map { it.id }.distinct().size)
        assertTrue(out[0].scenes.all { it.duration in 1..600 })
        assertTrue(out[0].title.isNotBlank())
    }

    @Test
    fun global41_genericTemplatesFirstAndRecipesNeutral() {
        assertTrue(genericTemplatesFirst(templateKinds.map { it.first }))
        assertTrue(isYemeniTemplate("recipe_muluk"))
        val doc = recipeProject("recipe_documentary", "نهر")
        assertEquals("recipe_documentary", doc.recipeKind)
        assertTrue(!doc.styleLock.contains("Yemeni"))
        val travel = recipeProject("recipe_travel30", "باريس")
        assertEquals(12, travel.scenes.size)
        assertEquals(30, travel.scenes.sumOf { it.duration })
        assertTrue(!travel.style.contains("يمنية"))
        val generic = templateProject("documentary", "")
        assertTrue(generic.scenes.isNotEmpty())
        assertEquals(30, templateProject("travel30", "")
            .scenes.sumOf { it.duration })
    }

    @Test
    fun global41_languageSettingsRoundTripAndLinkMap() {
        val en = parseSettings(serializeSettings(
            AppSettings(language = "en")))!!
        assertEquals("en", en.language)
        assertEquals("ar", parseSettings(serializeSettings(
            AppSettings(language = "fr")))!!.language)
        assertTrue(appLinkMap41.size >= 7)
        assertEquals("ب", listOf("أ", "ب").safeGet41(99))
        assertEquals(null, emptyList<String>().safeGet41(0))
    }

    @Test
    fun crash41_cappedImportRead() {
        val small = readTextCapped(
            java.io.ByteArrayInputStream("abc".toByteArray()), 10)
        assertEquals("abc", small)
        val big = readTextCapped(
            java.io.ByteArrayInputStream(ByteArray(100)), 10)
        assertEquals(null, big)
    }

    // ---------- 4.2 approved brand identity ----------

    @Test
    fun brand42_tokensAndGradient() {
        val dark = tokensFor(themeById(BRAND_THEME_ID), true, -1f)
        assertTrue(dark.isBrand)
        assertEquals(BrandGradientStart, dark.gradientStart)
        assertEquals(BrandGradientEnd, dark.gradientEnd)
        val light = tokensFor(themeById(BRAND_THEME_ID), false, -1f)
        assertTrue(light.isBrand)
        // Prior themes keep their own non-brand gradient family.
        val gold = tokensFor(themeById("yemeni_gold"), true, -1f)
        assertFalse(gold.isBrand)
        assertEquals(themeById("yemeni_gold").accentDeep, gold.gradientStart)
    }

    @Test
    fun brand42_contrastMeetsAA() {
        // DESIGN.md measured pairs must stay >= 4.5:1 (WCAG AA text).
        val pairs = listOf(
            androidx.compose.ui.graphics.Color(0xFFEDEAF6) to
                androidx.compose.ui.graphics.Color(0xFF12101F),
            androidx.compose.ui.graphics.Color(0xFFEDEAF6) to
                androidx.compose.ui.graphics.Color(0xFF1D1930),
            androidx.compose.ui.graphics.Color(0xFFC9C2DE) to
                androidx.compose.ui.graphics.Color(0xFF1D1930),
            androidx.compose.ui.graphics.Color.White to BrandGradientStart,
            androidx.compose.ui.graphics.Color(0xFF1A1025) to BrandGradientEnd,
            androidx.compose.ui.graphics.Color(0xFF17122B) to
                androidx.compose.ui.graphics.Color(0xFFFAF8FF),
            androidx.compose.ui.graphics.Color(0xFF4B4560) to
                androidx.compose.ui.graphics.Color(0xFFFAF8FF),
            androidx.compose.ui.graphics.Color.White to
                androidx.compose.ui.graphics.Color(0xFF6D28D9),
            androidx.compose.ui.graphics.Color(0xFF9A3412) to
                androidx.compose.ui.graphics.Color(0xFFFAF8FF))
        pairs.forEach { (fg, bg) ->
            assertTrue(contrastRatio42(fg, bg) >= 4.5) }
        assertEquals(21.0, contrastRatio42(
            androidx.compose.ui.graphics.Color.Black,
            androidx.compose.ui.graphics.Color.White), 0.01)
    }

    @Test
    fun brand42_oldGoldSettingsMigrateVisually() {
        val old = parseSettings(
            "{\"version\":41,\"themeId\":\"yemeni_gold\"}")!!
        assertEquals(BRAND_THEME_ID, old.themeId)
        // Explicit non-gold choice and new-version gold choice stay.
        assertEquals("soft_rose", parseSettings(
            "{\"version\":41,\"themeId\":\"soft_rose\"}")!!.themeId)
        assertEquals("yemeni_gold", parseSettings(
            "{\"version\":42,\"themeId\":\"yemeni_gold\"}")!!.themeId)
    }

    // ---------- 4.3 cohesion deepening ----------

    @Test
    fun cohesion43_mediaBinReferenceNeverTouchesWatermark() {
        val scene = Scene(id = "s1", refPlaceUri = "old-place")
        val project = VideoProject(title = "p", scenes = listOf(scene),
            watermarkUri = "logo",
            characterRefUrisJson = uriListToJson(listOf("ref-a", "ref-b")))
        val entries = mediaBinEntries(project)
        val sceneRef = entries.first {
            it.kind == "reference" && it.sceneId == "s1" }
        val relinked = relinkMediaEntry(project, sceneRef, "new-place")
        assertEquals("new-place", relinked.scenes[0].refPlaceUri)
        assertEquals("logo", relinked.watermarkUri)
        val charRef = entries.first {
            it.kind == "reference" && it.sceneId == null }
        val unlinked = unlinkMediaEntry(project, charRef)
        assertEquals(listOf("ref-b"), characterReferenceUris(unlinked))
        assertEquals("logo", unlinked.watermarkUri)
    }

    @Test
    fun cohesion43_styleLockInjectedOnceAtPackTime() {
        val project = VideoProject(title = "p",
            styleLock = "locked look",
            scenes = listOf(Scene(title = "s",
                imagePrompt = "a city", videoPrompt = "a city moving")))
        val pack = buildPromptPack(project)
        assertTrue(pack.contains("a city, locked style: locked look"))
        assertEquals("x, locked style: locked look",
            withStyleLock("x, locked style: locked look", project))
        assertTrue(pendingPromptsText(project.copy(scenes =
            listOf(project.scenes[0].copy(genState = "prompt_ready"))))
            .contains("locked style: locked look"))
    }

    @Test
    fun cohesion43_verdictMovesSceneState() {
        val scene = Scene(id = "s1", videoUri = "clip",
            genState = "imported")
        val project = VideoProject(title = "p", scenes = listOf(scene))
        assertEquals("approved",
            applyGenVerdict(project, "s1", "approved")
                .scenes[0].genState)
        assertEquals("redo",
            applyGenVerdict(project, "s1", "rejected")
                .scenes[0].genState)
        val noMedia = VideoProject(title = "p",
            scenes = listOf(Scene(id = "s2", genState = "checked")))
        assertEquals("checked",
            applyGenVerdict(noMedia, "s2", "approved")
                .scenes[0].genState)
    }

    @Test
    fun cohesion43_importNewSceneUsesClipDuration() {
        val (scenes, applied) = applyImportMatches(emptyList(),
            listOf(ImportClipCandidate("u1", "clip.mp4", 12_400L)),
            listOf(IMPORT_NEW_SCENE))
        assertEquals(1, applied)
        assertEquals(12, scenes[0].duration)
    }

    @Test
    fun cohesion43_recipeAppendReplaceDefaultsPreserveUserWork() {
        val mine = VideoProject(title = "mine", platform = "YouTube 16:9",
            scenes = listOf(Scene(title = "old", duration = 10,
                voiceText = "hello")),
            subtitlesSrt = formatSrt(listOf(
                SubtitleCue(0, 9000, "my edited cue"))),
            watermarkUri = "logo", projectSeed = "seed-7",
            genCostPerAttempt = 2.5)
        val appended = applyRecipeToProject(mine, "recipe_travel30",
            "append")
        assertTrue(appended.subtitlesSrt.contains("my edited cue"))
        val cues = parseSrt(appended.subtitlesSrt).first
        assertTrue(cues.any { it.startMs >= 10_000L })
        val replaced = applyRecipeToProject(mine, "recipe_documentary",
            "replace")
        assertEquals("logo", replaced.watermarkUri)
        assertEquals("seed-7", replaced.projectSeed)
        assertEquals(2.5, replaced.genCostPerAttempt, 0.001)
        val defaults = applyRecipeToProject(mine, "recipe_travel30",
            "defaults")
        assertEquals("Shorts 9:16", defaults.platform)
        assertEquals("9:16", defaults.scenes[0].genAspect)
        assertEquals("old", defaults.scenes[0].title)
    }

    @Test
    fun cohesion43_qcPluralSceneAndAudioWarnings() {
        assertEquals(0, qcSceneIndex("مراجع ناقصة في المشاهد 1، 3"))
        val silent = VideoProject(title = "p", narration = "نص",
            scenes = listOf(Scene(title = "s", imageUri = "i")))
        assertEquals(1, exportAudioWarnings(silent).size)
        val doubled = silent.copy(narrationAudioUri = "a",
            voiceSegmentsJson = "[{\"uri\":\"b\"}]")
        assertTrue(exportAudioWarnings(doubled).any {
            it.contains("معًا") })
        assertTrue(exportAudioWarnings(silent.copy(
            narrationAudioUri = "a")).isEmpty())
    }

    @Test
    fun cohesion43_readinessSearchSortAndHistoryScope() {
        val ready = VideoProject(title = "ready", updatedAt = 1,
            narrationAudioUri = "a", subtitlesSrt = "x",
            scenes = listOf(Scene(title = "harbour", imageUri = "i")))
        val empty = VideoProject(title = "empty", updatedAt = 99,
            scenes = listOf(Scene(title = "desert")))
        assertEquals(100, projectReadinessPercent(ready))
        assertEquals(0, projectReadinessPercent(empty))
        assertEquals("ready", filterAndSortProjects(
            listOf(empty, ready), "", "ready")[0].title)
        assertEquals(1, filterAndSortProjects(
            listOf(empty, ready), "harbour", "recent").size)
        val history = listOf(
            ExportRecord("ready", "/a.mp4", "", 1, 1, 1, 1, 1),
            ExportRecord("empty", "/b.mp4", "", 1, 1, 1, 1, 2))
        assertEquals(1, exportHistoryForProject(history, "ready").size)
    }

    @Test
    fun cohesion43_subtitleCoverageAndSettingsGuardAndKeyStrip() {
        val project = VideoProject(title = "p", scenes = listOf(
            Scene(title = "a", duration = 5),
            Scene(title = "b", duration = 5)))
        assertEquals(listOf(1), scenesWithoutCues(project,
            listOf(SubtitleCue(0, 4000, "hi"))))
        assertEquals(null, parseSettings("{}"))
        assertEquals(null, parseSettings(
            "{\"app\":\"other-app\",\"themeId\":\"x\"}"))
        val json = serializeProjects(listOf(
            VideoProject(title = "p", aiKey = "secret-key")))
        assertFalse(json.contains("secret-key"))
    }

    @Test
    fun cohesion43_cacheClearKeepsExports() {
        val dir = java.nio.file.Files.createTempDirectory("cache43")
            .toFile()
        try {
            java.io.File(dir, "tmp.bin").writeText("x")
            java.io.File(dir, "movie.mp4").writeText("x")
            java.io.File(dir, "export_project.json").writeText("x")
            assertEquals(1, clearCacheContents(dir))
            assertTrue(java.io.File(dir, "movie.mp4").exists())
            assertTrue(java.io.File(dir, "export_project.json").exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun assistant50_nluIntentsAndPlan() {
        val doc = parseAssistantRequest("أريد وثائقي عن صنعاء القديمة 60 ثانية أفقي")
        assertEquals(AssistantIntent.CREATE, doc.intent)
        assertEquals(60, doc.plan.durationSec)
        assertEquals("YouTube 16:9", doc.plan.platform)
        assertTrue(doc.plan.topic.contains("صنعاء"))
        val city = parseAssistantRequest("فيديو مدينة ٣٠ ثانية عمودي 12 مشهد")
        assertEquals("recipe_travel30", city.plan.templateKind)
        assertEquals(30, city.plan.durationSec)
        assertEquals(12, city.plan.sceneCount)
        assertEquals("Shorts 9:16", city.plan.platform)
        assertEquals(AssistantIntent.HELP,
            parseAssistantRequest("ماذا تستطيع أن تفعل؟").intent)
        assertEquals(AssistantIntent.GREETING,
            parseAssistantRequest("مرحبا").intent)
        val mins = parseAssistantRequest("قصة عن البحر دقيقتين")
        assertEquals(120, mins.plan.durationSec)
        assertEquals("recipe_story", mins.plan.templateKind)
    }

    @Test
    fun assistant50_conversationFlowCreatesThenGuides() {
        var turn = assistantTurn("وثائقي عن مأرب 90 ثانية",
            AssistantDraft(), emptyList())
        assertEquals(AssistantStage.PLAN_PROPOSED, turn.draft.stage)
        assertTrue(turn.chips.contains("أنشئ المشروع"))
        turn = assistantTurn("أنشئ المشروع", turn.draft, emptyList())
        assertEquals(AssistantAction.CREATE_PROJECT, turn.action)
        assertEquals(AssistantStage.ASK_NARRATION, turn.draft.stage)
        val project = projectFromAssistantPlan(turn.draft.plan)
        assertEquals(90, project.scenes.sumOf { it.duration })
        assertTrue(project.scenes.all { it.imagePrompt.isNotBlank() })
        turn = assistantTurn("ولّد مسودة تعليق",
            turn.draft.copy(projectId = project.id), emptyList())
        assertEquals(AssistantStage.ASK_MEDIA, turn.draft.stage)
        turn = assistantTurn("أعطني البرومبتات", turn.draft, emptyList())
        assertEquals(AssistantAction.OPEN_PROMPTS, turn.action)
        turn = assistantTurn("صوت حماسي", turn.draft, emptyList())
        assertEquals(AssistantStage.READY, turn.draft.stage)
        turn = assistantTurn("أنتج الفيديو الآن", turn.draft, emptyList())
        assertEquals(AssistantAction.OPEN_EXPORT, turn.action)
    }

    @Test
    fun assistant50_chatPersistenceAndOpen() {
        val msgs = listOf(
            ChatMessage(fromUser = true, text = "مرحبا"),
            ChatMessage(fromUser = false, text = "أهلا",
                chips = listOf("فيديو جديد"), projectId = "p1"))
        val back = parseChat(serializeChat(msgs))
        assertEquals(2, back.size)
        assertEquals("p1", back[1].projectId)
        assertEquals(listOf("فيديو جديد"), back[1].chips)
        assertTrue(parseChat("not json").isEmpty())
        val open = assistantTurn("افتح مشروع المدينة",
            AssistantDraft(), listOf("id9" to "المدينة القديمة"))
        assertEquals(AssistantAction.OPEN_EDITOR, open.action)
        assertEquals("id9", open.draft.projectId)
    }

    @Test
    fun reference51_everyToolMapsToRealFeature() {
        // No dead tiles: every chip/card/tool has a section or the chat.
        (quickChips51 + featureCards51 + quickTools51 + editorTools51)
            .forEach { tool ->
                assertTrue(tool.id.isNotBlank() &&
                    tool.labelAr.isNotBlank()) }
        assertEquals(EditorSection.SUBTITLES,
            quickTool51("caption")?.section)
        assertEquals(EditorSection.AUDIO, quickTool51("silence")?.section)
        assertEquals(EditorSection.EXPORT, quickTool51("export")?.section)
        assertEquals(null, quickTool51("auto")?.section) // assistant chat
        assertEquals(6, quickChips51.size)
        assertEquals(12, quickTools51.size)
        assertEquals(4, HomeTab51.entries.size)
    }

    @Test
    fun speed51_fastPresetIsDefaultAndEfficient() {
        val fast = fastExportProject51(VideoProject(title = "x"))
        assertEquals("fast", fast.renderMode)
        assertEquals("720", fast.resolution)
        assertEquals(24, fast.fps)
        assertEquals(4, fast.bitrateMbps)
        val d = AppSettings()
        assertEquals("fast", d.defaultRenderMode)
        assertEquals("720", d.defaultResolution)
        assertEquals(24, d.defaultFps)
        // Fast estimate beats max at same duration/size.
        assertTrue(estimateRenderSeconds(60, 1280, 720, 24, "fast") <
            estimateRenderSeconds(60, 1920, 1080, 30, "max"))
    }
}
