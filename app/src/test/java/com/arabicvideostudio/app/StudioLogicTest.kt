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
}
