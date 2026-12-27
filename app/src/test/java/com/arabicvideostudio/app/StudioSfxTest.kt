package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioSfxTest {

    @Test
    fun everyEffectGeneratesBoundedAudio() {
        sfxSpecs.filter { it.id != "none" }.forEach { spec ->
            val pcm = generateSfx(spec.id, 44100)
            val expected = 44100 * spec.durationMs / 1000
            assertEquals(spec.id, expected, pcm.size)
            val peak = sfxPeak(pcm)
            assertTrue("$spec.id peak=$peak", peak in 0.05f..1.0f)
        }
        assertTrue(generateSfx("none").isEmpty())
        assertTrue(generateSfx("unknown-id").isEmpty())
    }

    @Test
    fun generationIsDeterministic() {
        val a = generateSfx("whoosh", 22050)
        val b = generateSfx("whoosh", 22050)
        assertEquals(a.size, b.size)
        assertTrue(a.contentEquals(b))
        // A different effect must actually sound different.
        val c = generateSfx("impact", 22050)
        assertTrue(c.size != a.size || !c.contentEquals(a))
    }

    @Test
    fun wavContainerRoundTripsExactly() {
        val pcm = generateSfx("chime", 8000)
        val wav = pcmToWav(pcm, 8000)
        assertEquals(44 + pcm.size * 2, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
        val (back, rate) = wavToPcm(wav)!!
        assertEquals(8000, rate)
        assertTrue(back.contentEquals(pcm))
        assertEquals(null, wavToPcm(ByteArray(10)))
        assertEquals(null, wavToPcm(ByteArray(64)))
    }

    @Test
    fun normalizationRespectsTheTargetPeak() {
        val pcm = generateSfx("impact", 8000)
        val normalized = normalizeSfx(pcm, targetPeak = 0.5f)
        assertEquals(0.5f, sfxPeak(normalized), 0.02f)
        assertTrue(normalizeSfx(ShortArray(0)).isEmpty())
        assertTrue(normalizeSfx(ShortArray(10), 0.7f).all { it.toInt() == 0 })
    }

    @Test
    fun cuesAppearOnRealTransitionsOnly() {
        val scenes = (1..5).map { Scene(title = "م$it", duration = 6) }
        val cues = sfxCuesFor(scenes, "whoosh")
        assertEquals(4, cues.size)
        assertEquals(6000L, cues[0].atMs)
        assertEquals(12000L, cues[1].atMs)
        assertEquals(1, cues[0].sceneIndex)
        assertTrue(sfxCuesFor(scenes, "none").isEmpty())
        assertEquals(0, sfxCuesFor(emptyList(), "whoosh").size)
        assertEquals(1, sfxCuesFor(scenes, "whoosh", maxCues = 1).size)
        // Very short scenes are thinned out by the minimum gap.
        // 1-second scenes: the 1200 ms minimum gap keeps every other one.
        val fast = (1..6).map { Scene(title = "x", duration = 1) }
        assertEquals(3, sfxCuesFor(fast, "chime").size)
    }

    @Test
    fun summaryMentionsTheRealCount() {
        val scenes = (1..4).map { Scene(title = "م$it", duration = 6) }
        val summary = sfxSummaryAr(scenes, "impact")
        assertTrue(summary.contains("3"))
        assertTrue(summary.contains("نبضة"))
        assertTrue(sfxSummaryAr(scenes, "none").contains("بلا"))
    }

    @Test
    fun specLookupNeverFails() {
        assertEquals("none", sfxSpecById("garbage").id)
        assertEquals("whoosh", sfxSpecById("whoosh").id)
        assertNotEquals(0, sfxSpecs.size)
    }
}
