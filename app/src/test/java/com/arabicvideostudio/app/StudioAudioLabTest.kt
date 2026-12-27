package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class StudioAudioLabTest {

    private val rate = 16000

    private fun tone(ms: Int, amplitude: Float): ShortArray {
        val n = rate * ms / 1000
        return ShortArray(n) { i ->
            (Math.sin(2.0 * Math.PI * 440.0 * i / rate) * amplitude * 32767)
                .toInt().toShort()
        }
    }

    private fun silence(ms: Int): ShortArray = ShortArray(rate * ms / 1000)

    private fun concat(vararg parts: ShortArray): ShortArray {
        val total = parts.sumOf { it.size }
        val out = ShortArray(total)
        var cursor = 0
        parts.forEach { part ->
            part.copyInto(out, cursor)
            cursor += part.size
        }
        return out
    }

    @Test
    fun envelopeHasOneFramePerHopAndMatchesAmplitude() {
        val samples = tone(1000, 0.5f)
        val envelope = computeRmsEnvelope(samples, rate, hopMs = 20)
        assertEquals(50, envelope.frames)
        assertEquals(1000, envelope.durationMs)
        // RMS of a sine at amplitude 0.5 is ~0.354
        assertTrue(envelope.rms[10] in 0.30f..0.40f)
    }

    @Test
    fun emptyInputProducesEmptyEnvelope() {
        val envelope = computeRmsEnvelope(ShortArray(0), rate)
        assertEquals(0, envelope.frames)
        assertEquals(1f, averageDuckGain(buildDuckGainMap(envelope, emptyList())), 0.0001f)
    }

    @Test
    fun speechRegionsIgnorePureSilenceAndFindTheTone() {
        val silent = computeRmsEnvelope(silence(1000), rate)
        assertTrue(speechRegionsFromEnvelope(silent).isEmpty())

        val loud = computeRmsEnvelope(tone(800, 0.6f), rate)
        val regions = speechRegionsFromEnvelope(loud)
        assertEquals(1, regions.size)
        assertTrue(regions[0].durationMs > 500)
        assertTrue(hasDetectedSpeech(loud))
    }

    @Test
    fun duckingLowersMusicOnlyWhileSpeaking() {
        val samples = concat(tone(500, 0.6f), silence(1000), tone(500, 0.6f))
        val envelope = computeRmsEnvelope(samples, rate)
        val speech = speechRegionsFromEnvelope(envelope)
        val gains = buildDuckGainMap(envelope, speech, duckDb = -12f)
        assertEquals(envelope.frames, gains.size)
        // Deep inside the first sentence the music is pushed down.
        assertTrue(duckGainAt(gains, envelope, 400) < 0.45f)
        // Late in the pause it is back up.
        assertTrue(duckGainAt(gains, envelope, 1400) > 0.9f)
        // Every gain is a sane linear factor.
        gains.forEach { assertTrue(it in 0f..1f) }
    }

    @Test
    fun duckingWithoutSpeechLeavesGainFlat() {
        val envelope = computeRmsEnvelope(tone(600, 0.5f), rate)
        val gains = buildDuckGainMap(envelope, emptyList(), duckDb = -18f)
        gains.forEach { assertEquals(1f, it, 0.0001f) }
    }

    @Test
    fun attackSmoothingIsBoundedAndReachesOne() {
        assertEquals(1f, attackSmoothing(20, 10), 0.0001f)
        val coeff = attackSmoothing(20, 200)
        assertTrue(coeff > 0f && coeff < 1f)
    }

    @Test
    fun silenceDetectionFindsThePauseAndTheTrimPlanSavesTime() {
        val samples = concat(tone(500, 0.5f), silence(1000), tone(500, 0.5f))
        val regions = detectSilenceRegions(samples, rate)
        assertTrue(regions.isNotEmpty())
        val plan = planSilenceTrim(samples, rate)
        assertEquals(2000, plan.totalMs)
        assertTrue(plan.removedMs > 0)
        assertTrue(plan.keptMs < plan.totalMs)
        assertTrue(plan.removedPercent > 0f)
    }

    @Test
    fun waveformHasOneBucketPerRequestAndStaysNormalized() {
        val samples = concat(tone(500, 0.8f), silence(500))
        val wave = downsampleWaveform(samples, buckets = 40)
        assertEquals(40, wave.size)
        wave.forEach { assertTrue(it in 0f..1f) }
        // First half (the tone) must peak above the silent half.
        val loudHalf = wave.take(20).maxOrNull() ?: 0f
        val quietHalf = wave.drop(20).maxOrNull() ?: 0f
        assertTrue(loudHalf > quietHalf)
    }

    @Test
    fun loudnessApproximationReportsSilenceAsVeryQuiet() {
        val quiet = integratedLufsApprox(silence(1000), rate)
        assertTrue(quiet < -40f)
        val loud = integratedLufsApprox(tone(1000, 0.9f), rate)
        assertTrue(loud > quiet)
        assertTrue(gainForTargetLufs(loud) in 0.25f..4f)
    }

    @Test
    fun mixAdviceExplainsWhatItWillDo() {
        val advice = analyzeNarrationMix(tone(1000, 0.8f), rate)
        assertTrue(advice.measuredLufs > -40f)
        assertTrue(advice.gain in 0.25f..4f)
        assertTrue(advice.noteAr.isNotBlank())
        assertTrue(advice.noteEn.isNotBlank())
        assertTrue(abs(advice.gainDb) >= 0f)
    }

    @Test
    fun silentNarrationIsReportedHonestly() {
        val advice = analyzeNarrationMix(silence(1000), rate)
        assertTrue(advice.measuredLufs <= -40f)
        assertEquals(1f, advice.gain, 0.0001f)
        assertTrue(advice.noteAr.contains("لا صوت"))
    }

    @Test
    fun duckDepthLabelDescribesTheDepth() {
        assertTrue(duckDepthLabel(0f).contains("بلا"))
        assertTrue(duckDepthLabel(-12f).contains("12"))
        assertTrue(duckDepthLabel(-30f).contains("قوي"))
        assertFalse(duckDepthLabel(-12f).contains("خفيف"))
    }

    @Test
    fun regionHelpersBehave() {
        val a = AudioRegion(0, 100)
        val b = AudioRegion(50, 150)
        val c = AudioRegion(200, 300)
        assertEquals(100, a.durationMs)
        assertTrue(a.overlaps(b))
        assertFalse(a.overlaps(c))
        assertEquals(0, c.endMs - c.startMs - c.durationMs)
    }
}
