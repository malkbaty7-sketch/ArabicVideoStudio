package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioDuckEngineTest {

    private fun envelope(hopMs: Int, vararg values: Float) =
        PcmEnvelope(hopMs, 16000, values)

    @Test
    fun sourcesLandOnTheirTimelineOffsets() {
        val speech = envelope(20, *FloatArray(10) { 0.5f })
        val sources = listOf(DuckSource("content://a", offsetMs = 1000) to speech)
        val timeline = timelineRmsFromSources(sources, timelineMs = 2000, hopMs = 20)
        assertEquals(101, timeline.frames)
        assertEquals(0f, timeline.rms[0], 0.0001f)
        assertEquals(0.5f, timeline.rms[50], 0.0001f)
        assertEquals(0.5f, timeline.rms[59], 0.0001f)
        assertEquals(0f, timeline.rms[60], 0.0001f)
        assertEquals(0f, timeline.rms[100], 0.0001f)
    }

    @Test
    fun overlappingSourcesKeepTheLouderLevel() {
        val quiet = envelope(20, *FloatArray(10) { 0.2f })
        val loud = envelope(20, *FloatArray(10) { 0.8f })
        val timeline = timelineRmsFromSources(
            listOf(DuckSource("a", 0) to quiet, DuckSource("b", 100) to loud),
            timelineMs = 600, hopMs = 20)
        assertEquals(0.2f, timeline.rms[1], 0.0001f)
        assertEquals(0.8f, timeline.rms[5], 0.0001f)
    }

    @Test
    fun negativeOffsetAndOutOfRangeSourcesAreIgnored() {
        val speech = envelope(20, *FloatArray(10) { 0.5f })
        val timeline = timelineRmsFromSources(
            listOf(
                DuckSource("late", 100_000) to speech,
                DuckSource("before", -500) to speech),
            timelineMs = 1000, hopMs = 20)
        assertTrue(timeline.rms.all { it == 0f })
        val empty = timelineRmsFromSources(emptyList(), 1000, 20)
        assertEquals(51, empty.frames)
    }

    @Test
    fun planDucksOnlyWhileSpeaking() {
        val rms = FloatArray(150)
        for (i in 50 until 110) rms[i] = 0.5f
        val plan = buildDuckPlanFromEnvelope(envelope(20, *rms), duckPercent = 35)
        assertTrue(plan.speechMs >= 1000)
        assertEquals(150, plan.gains.size)
        // Silence before the speech keeps the music at full level.
        assertEquals(1f, plan.gainAtMs(0), 0.02f)
        assertTrue(plan.gainAtMs(1400) < 0.8f)
        assertTrue((plan.gains.minOrNull() ?: 1f) < 0.75f)
        assertTrue(plan.deepestDb < -2f)
        assertEquals(3000, plan.durationMs)
    }

    @Test
    fun fullDuckPercentIsClampedInsteadOfSilencing() {
        val rms = FloatArray(100) { 0.5f }
        val plan = buildDuckPlanFromEnvelope(envelope(20, *rms), duckPercent = 0)
        assertTrue((plan.gains.minOrNull() ?: 0f) > 0f)
        assertTrue(plan.gainAtMs(1000) < 1f)
    }

    @Test
    fun noSpeechStillProducesAUsablePlan() {
        val plan = buildDuckPlanFromEnvelope(
            envelope(20, *FloatArray(100) { 0.0005f }), duckPercent = 35)
        assertEquals(0, plan.speechMs)
        assertEquals(100, plan.gains.size)
        assertEquals(1f, plan.gainAtMs(500), 0.001f)
    }

    @Test
    fun gainInterpolationIsSmoothAndSafe() {
        val plan = DuckPlan(hopMs = 20,
            gains = floatArrayOf(1f, 0.5f, 0.2f), speechMs = 0, deepestDb = -6f)
        assertEquals(1f, plan.gainAtMs(0), 0.0001f)
        // Halfway between 0.5 at 20 ms and 0.2 at 40 ms.
        assertEquals(0.35f, plan.gainAtMs(30), 0.0001f)
        assertEquals(0.5f, plan.gainAtMs(20), 0.0001f)
        // Past the last frame the map holds its final value (no extrapolation).
        assertEquals(0.2f, plan.gainAtMs(100_000), 0.0001f)
        assertEquals(1f, plan.gainAtMs(-50), 0.0001f)
        assertEquals(60, plan.durationMs)
        val blank = DuckPlan(20, FloatArray(0), 0, 0f)
        assertEquals(1f, blank.gainAtMs(500), 0.0001f)
    }

    @Test
    fun summaryTellsTheTruth() {
        assertTrue(duckPlanSummaryAr(null).contains("لا خطة"))
        assertTrue(duckPlanSummaryAr(
            DuckPlan(20, FloatArray(0), 0, 0f)).contains("تعذّر تحليل"))
        assertTrue(duckPlanSummaryAr(
            DuckPlan(20, floatArrayOf(1f), 0, 0f)).contains("كامل المسار"))
        val measured = DuckPlan(20, floatArrayOf(0.4f), speechMs = 12_000,
            deepestDb = -9f)
        val summary = duckPlanSummaryAr(measured)
        assertTrue(summary.contains("خفض أثناء الكلام"))
        assertTrue(summary.contains("dB"))
    }

    @Test
    fun emptyEnvelopeNeverProducesAGainMap() {
        val plan = buildDuckPlanFromEnvelope(
            PcmEnvelope(20, 16000, FloatArray(0)), duckPercent = 60)
        assertTrue(plan.gains.isEmpty())
        assertEquals(1f, plan.gainAtMs(1000), 0.0001f)
        assertEquals(0, plan.speechMs)
    }
}
