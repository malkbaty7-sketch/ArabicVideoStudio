package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioMasteringTest {

    private fun advice(lufs: Float, peak: Float): MixAdvice =
        MixAdvice(lufs, 1f, 0f, peak, "ملاحظة", "note")

    @Test
    fun quietNarrationIsRaisedButNeverAboveThePeakCeiling() {
        val quiet = advice(-30f, -20f)
        val plan = planAutoLoudness(quiet, null)
        val narration = plan.narration!!
        // Wants +16 dB to reach -14, but the ceiling limits it to +9.
        assertEquals(MAX_LOUDNESS_GAIN_DB, narration.gainDb, 0.001f)
        assertTrue(narration.noteAr.contains("سقف"))
    }

    @Test
    fun peaksLimitTheGainBeforeTheCeilingDoes() {
        // Hot track: peak at -3 dB leaves only 2 dB of headroom.
        val hot = advice(-20f, -3f)
        val plan = planAutoLoudness(hot, null)
        val narration = plan.narration!!
        assertEquals(2f, narration.gainDb, 0.001f)
        assertTrue(narration.noteAr.contains("الذروة"))
    }

    @Test
    fun alreadyLoudTracksAreReduced() {
        val loud = advice(-6f, -1.5f)
        val plan = planAutoLoudness(loud, null)
        val narration = plan.narration!!
        assertTrue(narration.gainDb < 0f)
        // -14 - (-6) = -8 dB requested; within the allowed cut range.
        assertEquals(-8f, narration.gainDb, 0.001f)
    }

    @Test
    fun musicTargetsSitBelowTheVoice() {
        val narration = advice(-20f, -10f)
        val music = advice(-20f, -10f)
        val plan = planAutoLoudness(narration, music)
        val narrationGain = plan.narration!!.gainDb
        val musicGain = plan.music!!.gainDb
        assertTrue("music must sit lower than the voice",
            musicGain < narrationGain)
        assertTrue(planRespectsGap(plan))
    }

    @Test
    fun silentTracksProduceNoAdvice() {
        val plan = planAutoLoudness(advice(-70f, -70f), advice(-70f, -70f))
        assertTrue(plan.isEmpty)
        assertTrue(autoLoudnessSummaryAr(plan).contains("لا قياسات"))
        assertTrue(planRespectsGap(plan))
        assertNull(voiceMusicGapDb(plan))
    }

    @Test
    fun applyingThePlanKeepsVolumesInsideTheEngineRange() {
        val project = VideoProject(title = "x",
            narrationVolume = 1.9f, musicVolume = 0.02f)
        val plan = planAutoLoudness(advice(-40f, -20f), advice(-5f, -2f))
        val applied = applyAutoLoudness(project, plan)
        assertTrue(applied.narrationVolume <= 2f)
        assertTrue(applied.musicVolume >= 0.05f)
        assertEquals(1f, resetLoudness(applied).narrationVolume, 0.0001f)
        assertEquals(1f, resetLoudness(applied).musicVolume, 0.0001f)
    }

    @Test
    fun summaryReportsRealNumbers() {
        val plan = planAutoLoudness(advice(-24f, -6f), advice(-18f, -8f))
        val summary = autoLoudnessSummaryAr(plan)
        assertTrue(summary.contains("الراوي"))
        assertTrue(summary.contains("الموسيقى"))
        assertTrue(summary.contains("dB"))
    }

    @Test
    fun formattingIsStable() {
        assertEquals("+3 dB", formatSignedDb(3f))
        assertEquals("-2.5 dB", formatSignedDb(-2.5f))
        assertEquals("0 dB", formatSignedDb(0f))
        assertTrue(safeGainDb(-70f, 12f) == 0f)
        assertTrue(safeGainDb(-6f, 20f) <= MAX_LOUDNESS_GAIN_DB)
    }

    @Test
    fun combinedLoudnessAddsPowerNotAmplitude() {
        val two = combinedLufsApprox(listOf(-20f, -20f))
        assertEquals(-17f, two, 0.2f)
        assertEquals(-70f, combinedLufsApprox(listOf(-70f, -80f)), 0.001f)
        assertEquals(-20f, combinedLufsApprox(listOf(-20f)), 0.01f)
    }

    @Test
    fun planIsEmptyWhenNoTracksExist() {
        val plan = planAutoLoudness(null, null)
        assertTrue(plan.isEmpty)
        assertNotNull(autoLoudnessSummaryAr(plan))
    }
}
