package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioTaifTest {

    @Test
    fun stripArabicDiacritics_removesTashkeelAndKeepsLetters() {
        val vocalized = "بِسْمِ اللهِ الرَّحْمٰنِ الرَّحِيمِ"
        val clean = stripArabicDiacritics(vocalized)
        assertFalse(clean.contains("\u064E"))
        assertFalse(clean.contains("\u0650"))
        assertTrue(clean.contains("بسم"))
        assertTrue(clean.contains("الرحيم"))
    }

    @Test
    fun buildTaif3DPrompt_includesLockedIdPaletteAndBeat() {
        val prompt = buildTaif3DPrompt("مملكة سبأ", 3, "hadhrami", "narrator_boy14")
        assertTrue(prompt.contains(TAIF_NARRATOR_ID))
        assertTrue(prompt.contains("#39678B"))
        assertTrue(prompt.contains("#577D6F"))
        assertTrue(prompt.contains("مملكة سبأ"))
        assertTrue(prompt.contains("Beat 3/5"))
        assertTrue(prompt.contains("Hadhrami"))
    }

    @Test
    fun applyTaifLockToProject_populatesStyleAndVoiceFields() {
        val base = VideoProject(title = "تجربة")
        val locked = applyTaifLockToProject(base, "sanaani", "elder_historian")
        assertEquals(TAIF_STYLE_LOCK, locked.styleLock)
        assertEquals(TAIF_COLOR_PALETTE, locked.colorPalette)
        assertEquals(TAIF_FORBIDDEN_ELEMENTS, locked.forbiddenElements)
        assertEquals("wise_elder", locked.voicePreset)
        assertEquals(0.78f, locked.voicePitch, 0.001f)
    }

    @Test
    fun applyTaifEpisodeToProject_buildsSixOpenLoopScenesAndCleanSubtitles() {
        val base = VideoProject(title = "سد مأرب")
        val episode = applyTaifEpisodeToProject(base, "سد مأرب", "fusha_warm", "narrator_boy14")
        assertEquals(6, episode.scenes.size)
        assertTrue(episode.subtitleBurnIn)
        assertTrue(episode.subtitlesSrt.isNotBlank())
        assertTrue(episode.scenes.all { it.voiceText.isNotBlank() && it.videoPrompt.contains(TAIF_NARRATOR_ID) })
        // Subtitles must be stripped of Arabic diacritics for readability.
        assertFalse(episode.subtitlesSrt.contains("\u064E"))
        assertFalse(episode.subtitlesSrt.contains("\u0650"))
    }

    @Test
    fun buildTaifPublishingPack_returnsFiveTitlesAndMetadata() {
        val project = VideoProject(title = "شبام حضرموت")
        val pack = buildTaifPublishingPack(project, "hadhrami")
        assertEquals(5, pack.titles.size)
        assertTrue(pack.titles.all { it.contains("شبام حضرموت") })
        assertTrue(pack.hashtags.contains("#طيف"))
        assertTrue(pack.description.contains("حضرمي"))
        assertTrue(pack.pinnedComment.isNotBlank())
    }
}
