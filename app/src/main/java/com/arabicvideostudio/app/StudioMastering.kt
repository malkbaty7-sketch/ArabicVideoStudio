package com.arabicvideostudio.app

import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// StudioMastering — automatic loudness balancing between narrator and music.
//
// The measurement comes from StudioAudioLab (a documented gated
// approximation, not EBU R128). This file turns those measurements into a
// *safe* plan: every gain is clamped, headroom is preserved against measured
// peaks, and the music is balanced deliberately below the voice instead of
// being pushed to the same loudness.
// ---------------------------------------------------------------------------

/** Target loudness for the narrator track. */
const val NARRATION_TARGET_LUFS: Float = -14f

/** Music sits under the voice by design, so it has its own target. */
const val MUSIC_TARGET_LUFS: Float = -24f

/** Hard limits: never boost/cut more than this from measurements. */
const val MAX_LOUDNESS_GAIN_DB: Float = 9f

/** Peak ceiling (dBFS) kept free after every gain. */
const val PEAK_CEILING_DB: Float = -1f

/** How one track was judged. */
data class TrackAdvice(
    val trackId: String,
    val labelAr: String,
    val measuredLufs: Float,
    val gainDb: Float,
    val peakDb: Float,
    val noteAr: String
) {
    val multiplier: Float get() = 10f.pow(gainDb.coerceIn(-MAX_LOUDNESS_GAIN_DB,
        MAX_LOUDNESS_GAIN_DB) / 20f)
}

/** The complete balancing plan for one project. */
data class AutoLoudnessPlan(
    val narration: TrackAdvice?,
    val music: TrackAdvice?,
    val targetLufs: Float
) {
    val isEmpty: Boolean get() = narration == null && music == null
}

/** Clamps a requested gain so the measured peak stays under the ceiling. */
fun safeGainDb(measuredPeakDb: Float, wantedGainDb: Float): Float {
    if (measuredPeakDb <= -70f) return 0f
    val headroom = PEAK_CEILING_DB - measuredPeakDb
    val capped = min(wantedGainDb, max(-MAX_LOUDNESS_GAIN_DB, headroom))
    return capped.coerceIn(-MAX_LOUDNESS_GAIN_DB, MAX_LOUDNESS_GAIN_DB)
}

private fun adviceFor(
    trackId: String,
    labelAr: String,
    mix: MixAdvice,
    targetLufs: Float
): TrackAdvice? {
    if (mix.measuredLufs <= -70f) return null
    val wanted = targetLufs - mix.measuredLufs
    val gain = safeGainDb(mix.peakDb, wanted)
    val note = when {
        gain >= MAX_LOUDNESS_GAIN_DB - 0.05f ->
            tr("سقف الرفع (±${MAX_LOUDNESS_GAIN_DB.toInt()} dB) — " +
                "المقطع أهدأ من ذلك",
                "Boost ceiling (±${MAX_LOUDNESS_GAIN_DB.toInt()} dB) - " +
                    "the track is quieter than that")
        gain <= -MAX_LOUDNESS_GAIN_DB + 0.05f ->
            tr("سقف الخفض (±${MAX_LOUDNESS_GAIN_DB.toInt()} dB) — " +
                "المقطع أعلى من ذلك",
                "Cut ceiling (±${MAX_LOUDNESS_GAIN_DB.toInt()} dB) - " +
                    "the track is louder than that")
        mix.peakDb + gain > PEAK_CEILING_DB - 0.05f ->
            tr("مقيّد بالذروة: تُرك هامش 1 dB تحت الحد الأقصى",
                "Peak limited: 1 dB headroom kept under the ceiling")
        kotlin.math.abs(gain) < 0.6f ->
            tr("قريب من الهدف؛ لا تعديل يُذكر",
                "Close to target; no meaningful change")
        gain > 0f -> tr("سيُرفع الصوت بحذر", "The level will be raised gently")
        else -> tr("سيُخفض الصوت بحذر", "The level will be lowered gently")
    }
    return TrackAdvice(trackId, labelAr, mix.measuredLufs, gain, mix.peakDb, note)
}

/**
 * Builds the plan from measured narration/music advice. Either side may be
 * null (no track attached), and an empty plan simply means "nothing to do".
 */
fun planAutoLoudness(
    narration: MixAdvice?,
    music: MixAdvice?,
    targetLufs: Float = NARRATION_TARGET_LUFS
): AutoLoudnessPlan {
    val narrationAdvice = narration?.let {
        adviceFor("narration", tr("الراوي", "Narration"), it, targetLufs)
    }
    val musicAdvice = music?.let {
        adviceFor("music", tr("الموسيقى", "Music"), it,
            min(targetLufs, MUSIC_TARGET_LUFS))
    }
    return AutoLoudnessPlan(narrationAdvice, musicAdvice, targetLufs)
}

/**
 * Applies the plan to real project volumes, clamped to the ranges the export
 * engine accepts (0.05..2.0) so a bad measurement cannot silence the mix.
 */
fun applyAutoLoudness(
    project: VideoProject,
    plan: AutoLoudnessPlan
): VideoProject {
    var next = project
    plan.narration?.let { advice ->
        next = next.copy(
            narrationVolume = (next.narrationVolume * advice.multiplier)
                .coerceIn(0.05f, 2f))
    }
    plan.music?.let { advice ->
        next = next.copy(
            musicVolume = (next.musicVolume * advice.multiplier)
                .coerceIn(0.05f, 2f))
    }
    return next
}

/** Reset both volumes to the neutral 100% used before balancing. */
fun resetLoudness(project: VideoProject): VideoProject =
    project.copy(narrationVolume = 1f, musicVolume = 1f)

/** Human report of the plan, per track, with the measured numbers. */
fun autoLoudnessSummaryAr(plan: AutoLoudnessPlan): String {
    if (plan.isEmpty) {
        return tr("لا قياسات: أرفق تعليقًا أو موسيقى ليُبنى تطبيع فعلي",
            "No measurements: attach narration or music so a real " +
                "normalisation can be planned")
    }
    val parts = mutableListOf<String>()
    plan.narration?.let {
        parts += tr("الراوي ${it.measuredLufs.roundToInt()} → " +
            "${(it.measuredLufs + it.gainDb).roundToInt()} " +
            "(تعديل ${formatSignedDb(it.gainDb)}، ${it.noteAr})",
            "Narration ${it.measuredLufs.roundToInt()} → " +
                "${(it.measuredLufs + it.gainDb).roundToInt()} " +
                "(gain ${formatSignedDb(it.gainDb)}, ${it.noteAr})")
    }
    plan.music?.let {
        parts += tr("الموسيقى ${it.measuredLufs.roundToInt()} → " +
            "${(it.measuredLufs + it.gainDb).roundToInt()} " +
            "(تعديل ${formatSignedDb(it.gainDb)}، ${it.noteAr})",
            "Music ${it.measuredLufs.roundToInt()} → " +
                "${(it.measuredLufs + it.gainDb).roundToInt()} " +
                "(gain ${formatSignedDb(it.gainDb)}, ${it.noteAr})")
    }
    return parts.joinToString(" • ")
}

fun formatSignedDb(value: Float): String {
    val rounded = (value * 10).roundToInt() / 10f
    val text = if (rounded == rounded.toInt().toFloat())
        rounded.toInt().toString()
    else rounded.toString()
    return when {
        rounded > 0f -> "+$text dB"
        else -> "$text dB"
    }
}

/**
 * Balance between narrator and music *as heard* after the plan, using the
 * measured levels (music should stay at least [minGapDb] below the voice).
 */
fun voiceMusicGapDb(plan: AutoLoudnessPlan, minGapDb: Float = 6f): Float? {
    val narration = plan.narration ?: return null
    val music = plan.music ?: return null
    val narrationAfter = narration.measuredLufs + narration.gainDb
    val musicAfter = music.measuredLufs + music.gainDb
    return narrationAfter - musicAfter - minGapDb
}

/** True when the plan already respects the intended voice-over-music gap. */
fun planRespectsGap(plan: AutoLoudnessPlan, minGapDb: Float = 6f): Boolean {
    val gap = voiceMusicGapDb(plan, minGapDb) ?: return true
    return gap >= 0f
}

/**
 * Loudness of a mix after combining tracks (power sum), used to explain the
 * real result instead of claiming a certification.
 */
fun combinedLufsApprox(levels: List<Float>): Float {
    val usable = levels.filter { it > -70f }
    if (usable.isEmpty()) return -70f
    val power = usable.sumOf { 10.0.pow(it / 10.0) }
    return (10.0 * log10(max(power, 1e-12))).toFloat()
}
