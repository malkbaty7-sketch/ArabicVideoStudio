package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// DeepAudio pack tests (5.3, from محمد's code).
class StudioDeepenAudioTest {

    @Test
    fun session_flagsTooLongAndMissingText() {
        val longText = List(20) { "كلمة" }.joinToString(" ")
        val project = VideoProject(
            title = "جلسة",
            scenes = listOf(
                Scene(title = "أ", duration = 5, voiceText = longText),
                Scene(title = "ب", duration = 5)
            )
        )
        val plan = deepenAudioSessionPlan(project)
        assertEquals("طويل على المشهد", plan.scripts[0].pace)
        assertEquals(listOf(0), plan.tooLongScenes)
        assertEquals(listOf(1), plan.scenesWithoutText)
        assertEquals(listOf(1), deepenAudioMissingTextScenes(project))
    }

    @Test
    fun session_usesGlobalNarrationWhenNoOwnText() {
        val project = VideoProject(
            title = "تعليق كلي",
            narration = "جملة افتتاحية قصيرة هنا. وجملة ثانية تكمل الفكرة.",
            scenes = listOf(
                Scene(title = "أ", duration = 10),
                Scene(title = "ب", duration = 10)
            )
        )
        val plan = deepenAudioSessionPlan(project)
        assertTrue(plan.scripts[0].text.isNotBlank())
        assertEquals("narration", plan.scripts[0].source)
    }

    @Test
    fun takesAudit_detectsDuplicatesOrphansAndBlanks() {
        val first = Scene(title = "أ", duration = 5)
        val second = Scene(title = "ب", duration = 5)
        val segments = listOf(
            VoiceSegment(sceneId = first.id, uri = "content://a1"),
            VoiceSegment(sceneId = first.id, uri = "content://a2"),
            VoiceSegment(sceneId = second.id, uri = ""),
            VoiceSegment(sceneId = "missing-id", uri = "content://orphan"),
            VoiceSegment(sceneId = "", uri = "content://global")
        )
        val project = VideoProject(
            title = "لقطات",
            scenes = listOf(first, second),
            voiceSegmentsJson = serializeVoiceSegments(segments)
        )
        val audit = deepenAudioTakeAudit(project)
        assertEquals(5, audit.totalSegments)
        assertEquals(1, audit.attachedSceneCount)
        assertEquals(listOf(1), audit.missingScenes)
        assertEquals(listOf(0), audit.duplicateScenes)
        assertEquals(1, audit.orphanSegments)
        assertEquals(1, audit.blankUriSegments)
        assertEquals(1, audit.blankSceneSegments)
        assertEquals(
            "content://a2",
            deepenAudioLatestTakeUri(segments, first.id)
        )
    }

    @Test
    fun withLatestTakes_keepsNewestPerSceneAndDropsOrphans() {
        val first = Scene(title = "أ", duration = 5)
        val project = VideoProject(
            title = "توحيد",
            scenes = listOf(first),
            voiceSegmentsJson = serializeVoiceSegments(
                listOf(
                    VoiceSegment(sceneId = first.id, uri = "content://old"),
                    VoiceSegment(sceneId = first.id, uri = "content://new"),
                    VoiceSegment(sceneId = "gone", uri = "content://orphan")
                )
            )
        )
        val canonical = deepenAudioWithLatestTakes(project)
        val kept = parseVoiceSegments(canonical.voiceSegmentsJson)
        assertEquals(1, kept.size)
        assertEquals("content://new", kept[0].uri)
    }

    @Test
    fun dspAudit_warnsHotReverbAndCountsBands() {
        val project = VideoProject(
            title = "معالجة",
            voiceEq = "cinematic",
            voiceReverb = 0.9f,
            scenes = listOf(Scene(duration = 5))
        )
        val audit = deepenAudioDspAudit(project)
        assertEquals(3, audit.eqBandCount)
        assertTrue(audit.warnings.any { it.contains("تردد") })
        assertFalse(audit.isIdentity)
    }

    @Test
    fun levelAdvice_recommendsGainAndFlagsClipping() {
        val quiet = analyzePcm(FloatArray(8_000) { 0.25f }, 8_000)
        val quietAdvice = deepenAudioLevelAdvice(quiet)
        assertTrue(quietAdvice.recommendedGain > 1.5f)
        assertTrue(quietAdvice.warnings.none { it.contains("تشويش") })

        val clipped = analyzePcm(FloatArray(8_000) { 1f }, 8_000)
        val clippedAdvice = deepenAudioLevelAdvice(clipped)
        assertTrue(clippedAdvice.clippingSamples > 0)
        assertTrue(clippedAdvice.warnings.any { it.contains("تشويش") })
    }

    @Test
    fun mixPlan_duckingLowersMusicUnderNarration() {
        val project = VideoProject(
            title = "مزج",
            narrationAudioUri = "content://full",
            musicAudioUri = "content://music",
            musicVolume = 0.8f,
            ducking = true,
            duckingLevelPercent = 35,
            scenes = listOf(
                Scene(duration = 10, imageUri = "content://img")
            )
        )
        val mix = deepenAudioMixPlan(project)
        assertTrue(mix.hasNarration)
        assertEquals(80, mix.musicPercent)
        assertEquals(28, mix.musicPercentUnderNarration)
        assertTrue(mix.lines.any { it.contains("تحت التعليق") })
    }

    @Test
    fun ttsPlan_chunksLongNarration() {
        val longText = buildString { repeat(300) { append("كلمة ") } }
        val project = VideoProject(
            title = "توليد",
            narration = longText,
            voicePreset = "documentary"
        )
        val plan = deepenAudioTtsPlan(project)
        assertEquals("راوي وثائقي مهيب", plan.presetLabel)
        assertTrue(plan.chunks >= 2)
        assertTrue(plan.totalEstimateSec > 0)
        assertEquals(
            plan.chunkEstimatesSec.sum(),
            plan.totalEstimateSec
        )
    }

    @Test
    fun sessionSteps_startWithTextPreparation() {
        val steps = deepenAudioSessionSteps(
            VideoProject(title = "فارغ")
        )
        assertEquals(7, steps.size)
        assertFalse(steps.first().done)
        assertEquals("جهّز نص كل مشهد", steps.first().title)
        assertEquals("صدّر الفيديو واستمع للناتج", steps.last().title)
    }
}
