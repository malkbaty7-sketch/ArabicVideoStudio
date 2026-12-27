package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contract test for the AR/EN surface: every string the cinematic stage and
 * the health check show must really switch language, and the English variant
 * must never leak Arabic script.
 */
class StudioLocaleTest {

    private val arabicScript = Regex("[\\u0600-\\u06FF]")

    private fun <T> withLang(code: String, block: () -> T): T {
        val previous = UiLang.code
        UiLang.code = code
        return try {
            block()
        } finally {
            UiLang.code = previous
        }
    }

    private fun project(): VideoProject = VideoProject(
        title = "Test episode",
        narrationAudioUri = "content://narration",
        subtitlePosition = "bottom",
        subtitlesSrt = formatSrt(listOf(
            SubtitleCue(0, 2000, "First line of captions"),
            SubtitleCue(2000, 4000, "Second line here"))),
        introCardEnabled = true,
        introCardSeconds = 3f,
        outroCardEnabled = true,
        outroCardSeconds = 4f,
        outroCtaText = "Subscribe now",
        scenes = listOf(
            Scene(title = "A", duration = 20),
            Scene(title = "B", duration = 25),
            Scene(title = "C", duration = 15)))

    @Test
    fun tabTitlesFollowTheUiLanguage() {
        assertEquals("Audio", withLang("en") { proToolTabs.first() })
        assertEquals("Health", withLang("en") { proToolTabs.last() })
        assertEquals("الصوت", withLang("ar") { proToolTabs.first() })
        assertEquals("الفحص", withLang("ar") { proToolTabs.last() })
        assertEquals(9, proToolTabs.size)
    }

    @Test
    fun englishEngineSummariesHaveNoArabicScript() {
        val project = project()
        val english = withLang("en") {
            listOf(
                colorGradeSummaryAr(project.scenes, "yemeni_gold"),
                colorGradeSummaryAr(project.scenes, "none"),
                sfxSummaryAr(project.scenes, "whoosh"),
                slateSummaryAr(buildSlatePlan(project)),
                queueSummaryAr(ExportQueue()),
                bundleFormatNoteAr(),
                repurposeSummaryAr(emptyList()),
                autoLoudnessSummaryAr(
                    planAutoLoudness(MixAdvice(-30f, 1f, 4f, -12f, "", ""), null)),
                subTitlesSummary()
            )
        }
        english.forEach { text ->
            assertFalse("Arabic leaked into English: $text",
                arabicScript.containsMatchIn(text))
        }
        assertTrue(english[0].contains("brightness"))
        assertTrue(english[1].contains("No grading"))
        assertTrue(english[2].contains("cues"))
        assertTrue(english[3].contains("Intro"))
        assertTrue(english[4].contains("empty"))
        assertTrue(english[5].contains("CRC32"))
        assertTrue(english[6].contains("No change"))
    }

    private fun subTitlesSummary(): String =
        chaptersClipboardText(listOf(
            Scene(title = "A", duration = 20),
            Scene(title = "B", duration = 20),
            Scene(title = "C", duration = 20)))

    @Test
    fun arabicRemainsTheDefaultLanguage() {
        val project = project()
        val arabic = withLang("ar") {
            listOf(
                colorGradeSummaryAr(project.scenes, "yemeni_gold"),
                queueSummaryAr(ExportQueue()),
                platformLabelAr("Shorts 9:16"),
                repurposeSummaryAr(emptyList()))
        }
        arabic.forEach { assertTrue(arabicScript.containsMatchIn(it)) }
        assertTrue(arabic[0].contains("إضاءة"))
        assertTrue(arabic[2].contains("الشورتس"))
    }

    @Test
    fun healthReportIsFullyBilingual() {
        val project = project()
        val english = withLang("en") {
            selfCheckReportText(SelfCheckReport(projectSelfChecks(project)))
        }
        assertFalse("Arabic leaked into the English report:\n$english",
            arabicScript.containsMatchIn(english))
        assertTrue(english.contains("Health check"))
        assertTrue(english.contains("passed"))
        val arabic = withLang("ar") {
            selfCheckReportText(SelfCheckReport(projectSelfChecks(project)))
        }
        assertTrue(arabic.contains("فحص شامل"))
        assertTrue(arabic.contains("ناجح"))
        assertTrue(arabicScript.containsMatchIn(arabic))
    }

    @Test
    fun queueItemLabelsSwitchLanguage() {
        val queue = markQueueFailed(
            enqueueProject(ExportQueue(),
                VideoProject(id = "p", title = "P"), now = 1L),
            "p", "boom", now = 2L)
        val english = withLang("en") { queueItemLabelAr(queue.items.first()) }
        assertTrue(english.contains("Failed"))
        assertFalse(arabicScript.containsMatchIn(english))
        val arabic = withLang("ar") { queueItemLabelAr(queue.items.first()) }
        assertTrue(arabic.contains("فشل"))
    }

    @Test
    fun languageRestoredAfterEveryBlock() {
        val before = UiLang.code
        withLang("en") { proToolTabs }
        assertEquals(before, UiLang.code)
    }
}
