package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioCaptionLabTest {

    private val rules = CaptionRules()

    @Test
    fun wrapKeepsEveryLineWithinTheLimitAndLosesNoWord() {
        val text = "هذا سطر طويل جدًا يجب أن يُقسم إلى عدة أسطر قصيرة دون فقدان أي كلمة من النص الأصلي"
        val wrapped = wrapCaptionText(text, maxCharsPerLine = 20, maxLines = 4)
        wrapped.split("\n").forEach { line ->
            assertTrue("line too long: $line", captionCharCount(line) <= 20)
        }
        val originalWords = text.split(" ").filter { it.isNotBlank() }
        val wrappedWords = wrapped.replace("\n", " ").split(" ")
            .filter { it.isNotBlank() }
        assertEquals(originalWords.size, wrappedWords.size)
        assertEquals(originalWords, wrappedWords)
    }

    @Test
    fun auditFlagsLongLinesOverlapsAndFastReading() {
        val cues = listOf(
            SubtitleCue(0, 4000, "سطر قصير"),
            SubtitleCue(
                3900, 4400,
                "هذا سطر طويل جدًا جدًا يتجاوز الحد المسموح به بوضوح شديد في الترجمة العربية"),
            SubtitleCue(4300, 4500, "سريع")
        )
        val analysis = analyzeCaptions(cues, rules)
        assertFalse(analysis.isClean)
        assertTrue(analysis.issues.any { it.kind == CaptionIssueKind.OVERLAP })
        assertTrue(analysis.issues.any { it.kind == CaptionIssueKind.LINE_TOO_LONG })
        assertTrue(analysis.issues.any { it.kind == CaptionIssueKind.TOO_FAST })
        assertTrue(analysis.tooFastCount > 0)
        assertTrue(analysis.overlapCount > 0)
        assertTrue(captionAuditSummary(analysis).contains("ملاحظة"))
    }

    @Test
    fun cleanFileReportsNoIssues() {
        val cues = listOf(
            SubtitleCue(0, 2000, "مرحبًا بكم"),
            SubtitleCue(2200, 4200, "نتابع الحكاية")
        )
        val analysis = analyzeCaptions(cues, rules)
        assertTrue(analysis.isClean)
        assertTrue(captionAuditSummary(analysis).contains("سليمة"))
    }

    @Test
    fun emptyCueIsReportedAndRemoved() {
        val cues = listOf(SubtitleCue(0, 2000, "  "), SubtitleCue(2000, 4000, "نص"))
        val analysis = analyzeCaptions(cues, rules)
        assertTrue(analysis.issues.any { it.kind == CaptionIssueKind.EMPTY_CUE })
        val fixed = autoFixCaptions(cues, rules)
        assertEquals(1, fixed.cues.size)
        assertTrue(fixed.changedCount > 0)
    }

    @Test
    fun autoFixRemovesOverlapsAndNeverProducesInvalidTiming() {
        val cues = listOf(
            SubtitleCue(0, 5000, "السطر الأول الطويل نوعًا ما هنا"),
            SubtitleCue(4000, 6000, "السطر الثاني"),
            SubtitleCue(5500, 5600, "سريع جدًا")
        )
        val fixed = autoFixCaptions(cues, rules)
        val after = analyzeCaptions(fixed.cues, rules)
        assertFalse(after.issues.any { it.kind == CaptionIssueKind.OVERLAP })
        assertFalse(after.issues.any { it.kind == CaptionIssueKind.BAD_DURATION })
        fixed.cues.forEach { cue ->
            assertTrue(cue.endMs > cue.startMs)
            assertTrue(cue.text.isNotBlank())
        }
        assertTrue(fixed.changedCount > 0)
    }

    @Test
    fun autoFixIsStableWhenRunTwice() {
        val cues = listOf(
            SubtitleCue(0, 1200, "نص طويل بعض الشيء يحتاج تقسيمًا"),
            SubtitleCue(1300, 2400, "نص آخر")
        )
        val once = autoFixCaptions(cues, rules).cues
        val twice = autoFixCaptions(once, rules).cues
        assertFalse(cuesDiffer(once, twice))
    }

    @Test
    fun wordTimingsCoverTheCueAndKaraokeWalksForward() {
        val cue = SubtitleCue(1000, 4000, "كلمة ثانية ثالثة رابعة")
        val words = splitCueIntoWordTimings(cue)
        assertEquals(4, words.size)
        assertEquals(1000L, words.first().startMs)
        assertEquals(4000L, words.last().endMs)
        for (i in 0 until words.size - 1) {
            assertEquals(words[i].endMs, words[i + 1].startMs)
        }
        assertEquals(-1, karaokeWordIndex(words, 500))
        assertEquals(0, karaokeWordIndex(words, 1200))
        assertEquals(3, karaokeWordIndex(words, 3900))
        val progress = karaokeWordProgress(words, 3900)
        assertTrue(progress in 0f..1f)
    }

    @Test
    fun cpsAndComfortHelpersMatchTheRules() {
        val fast = SubtitleCue(0, 1000, "هذا نص طويل جدًا يقرأ بسرعة كبيرة")
        assertTrue(captionCps(fast) > rules.maxCps)
        assertFalse(isComfortableReadingSpeed(captionCps(fast), rules))
        val slow = SubtitleCue(0, 4000, "قصير")
        assertTrue(isComfortableReadingSpeed(captionCps(slow), rules))
    }

    @Test
    fun overlongCueIsSplitIntoMoreThanOneCue() {
        val long = SubtitleCue(
            0, 2000,
            "هذا نص طويل جدا يحتاج إلى تقسيم على أكثر من مقطع لأن القراءة السريعة متعبة للعين")
        val pieces = splitCueForRules(
            long, CaptionRules(maxCharsPerLine = 20, maxLines = 2))
        assertTrue(pieces.size >= 2)
        pieces.forEach { assertTrue(it.endMs > it.startMs) }
        assertEquals(long.startMs, pieces.first().startMs)
        assertEquals(long.endMs, pieces.last().endMs)
    }

    @Test
    fun fontsAlwaysResolveAndSummariesAreNotEmpty() {
        assertEquals("system", arabicCaptionFontById("nope").id)
        assertEquals("cairo", arabicCaptionFontById("cairo").id)
        assertTrue(arabicCaptionFonts.size >= 4)
        assertTrue(captionAuditSummary(analyzeCaptions(emptyList())).isNotBlank())
        assertEquals(0f, averageWordsPerCue(emptyList()), 0.0001f)
    }

    @Test
    fun sanitizeCueRepairsImpossibleWindows() {
        val bad = SubtitleCue(-500, -100, "نص")
        val fixed = sanitizeCue(bad)
        assertTrue(fixed.startMs >= 0)
        assertTrue(fixed.endMs > fixed.startMs)
        assertTrue(cuesOverlap(SubtitleCue(0, 1000, "أ"), SubtitleCue(500, 1500, "ب")))
        assertFalse(cuesOverlap(SubtitleCue(0, 1000, "أ"), SubtitleCue(1000, 1500, "ب")))
    }
}
