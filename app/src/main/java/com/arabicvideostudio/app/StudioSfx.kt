package com.arabicvideostudio.app

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ---------------------------------------------------------------------------
// StudioSfx — procedural transition sound effects generated on the device.
//
// No sample files, no downloads, no licensing: each effect is synthesised from
// math (a band-limited noise sweep, a pitch-dropping body, decaying partials)
// and returned as 16-bit mono PCM, plus a real WAV container so the export
// engine can feed it as an ordinary audio item.
//
// The generator is deterministic (a small LCG drives the noise, not
// Random), so the same effect always sounds the same and is unit-testable.
// ---------------------------------------------------------------------------

/** One procedural effect. */
data class SfxSpec(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val durationMs: Int
)

val sfxSpecs: List<SfxSpec> = listOf(
    SfxSpec("none", "بلا مؤثرات", "No SFX", 0),
    SfxSpec("whoosh", "مرور سريع (Whoosh)", "Whoosh", 420),
    SfxSpec("impact", "نبضة انتقال", "Transition impact", 300),
    SfxSpec("chime", "نغمة كشف", "Reveal chime", 520),
    SfxSpec("riser", "صعود توتر (Riser)", "Tension riser", 700)
)

fun sfxSpecById(id: String): SfxSpec =
    sfxSpecs.firstOrNull { it.id == id } ?: sfxSpecs.first()

/** Deterministic pseudo-random source in -1..1 (LCG, no java.util.Random). */
private class Lcg(seed: Int) {
    private var state: Int = if (seed == 0) 0x2545F491 else seed
    fun nextUnit(): Float {
        state = state * 1103515245 + 12345
        return ((state ushr 8) and 0xFFFF) / 32768f - 1f
    }
}

/**
 * Synthesises [specId] as mono 16-bit PCM at [sampleRate].
 * Returns an empty array for "none" or unknown ids, so callers can chain.
 */
fun generateSfx(specId: String, sampleRate: Int = 44100): ShortArray {
    val spec = sfxSpecById(specId)
    if (spec.durationMs <= 0) return ShortArray(0)
    val rate = sampleRate.coerceIn(8000, 48000)
    val total = rate * spec.durationMs / 1000
    if (total <= 0) return ShortArray(0)
    val out = ShortArray(total)
    val noise = Lcg(specId.hashCode())
    var lowPass = 0f
    var phase1 = 0.0
    var phase2 = 0.0
    for (i in 0 until total) {
        val t = i.toFloat() / total          // 0..1 through the effect
        val seconds = i.toFloat() / rate
        val value = when (spec.id) {
            // Whoosh: noise pushed through a moving low-pass, bell envelope.
            "whoosh" -> {
                val cutoff = 0.02f + 0.5f * sin(PI * t).toFloat().coerceIn(0f, 1f)
                lowPass += (noise.nextUnit() - lowPass) * cutoff
                val env = sin(PI * t).toFloat().coerceIn(0f, 1f)
                lowPass * env * 0.9f
            }
            // Impact: pitch-dropping body + short noise transient.
            "impact" -> {
                val freq = 150.0 - 105.0 * t
                phase1 += 2.0 * PI * freq / rate
                val env = exp(-4.5 * t.toDouble()).toFloat()
                val click = if (t < 0.04f) noise.nextUnit() * (1f - t / 0.04f) else 0f
                (sin(phase1).toFloat() * env * 0.85f) + click * 0.35f
            }
            // Chime: three decaying partials (perfect fifth + octave).
            "chime" -> {
                phase1 += 2.0 * PI * 880.0 / rate
                phase2 += 2.0 * PI * 1320.0 / rate
                val env = exp(-3.2 * t.toDouble()).toFloat()
                val env2 = exp(-4.6 * t.toDouble()).toFloat()
                (sin(phase1).toFloat() * env * 0.55f) +
                    (sin(phase2).toFloat() * env2 * 0.3f) +
                    (sin(phase1 * 2.0).toFloat() * env2 * 0.15f)
            }
            // Riser: rising tone + rising noise, cut off hard at the end.
            "riser" -> {
                val freq = 220.0 + 660.0 * t * t
                phase1 += 2.0 * PI * freq / rate
                lowPass += (noise.nextUnit() - lowPass) * (0.05f + 0.35f * t)
                val env = t * t
                (sin(phase1).toFloat() * 0.5f + lowPass * 0.4f) * env
            }
            else -> 0f
        }
        out[i] = (value.coerceIn(-1f, 1f) * 32767f).roundToInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    // Small fade-out guard so a truncated tail cannot click.
    val fade = min(total, max(1, rate / 200))
    for (i in 0 until fade) {
        val index = total - 1 - i
        if (index < 0) break
        val g = i.toFloat() / fade
        out[index] = (out[index] * g).roundToInt().toShort()
    }
    return out
}

/** Peak amplitude of generated PCM, 0..1 (used to auto-trim loud effects). */
fun sfxPeak(samples: ShortArray): Float {
    var peak = 0
    samples.forEach { v ->
        val abs = kotlin.math.abs(v.toInt())
        if (abs > peak) peak = abs
    }
    return peak / 32768f
}

/**
 * Scales PCM so its peak equals [targetPeak]. Effects are generated at very
 * different levels; this keeps the mix predictable without clipping.
 */
fun normalizeSfx(samples: ShortArray, targetPeak: Float = 0.7f): ShortArray {
    val peak = sfxPeak(samples)
    if (peak <= 0.0001f) return samples
    val gain = (targetPeak.coerceIn(0.05f, 0.99f) / peak).coerceIn(0.01f, 8f)
    return ShortArray(samples.size) { index ->
        (samples[index] * gain).roundToInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
}

/** Minimal but valid 16-bit mono PCM WAV container. */
fun pcmToWav(samples: ShortArray, sampleRate: Int = 44100): ByteArray {
    val dataSize = samples.size * 2
    val out = ByteArray(44 + dataSize)
    fun putAscii(offset: Int, text: String) {
        text.forEachIndexed { index, ch -> out[offset + index] = ch.code.toByte() }
    }
    fun putIntLE(offset: Int, value: Int) {
        out[offset] = (value and 0xFF).toByte()
        out[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        out[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        out[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }
    fun putShortLE(offset: Int, value: Int) {
        out[offset] = (value and 0xFF).toByte()
        out[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }
    putAscii(0, "RIFF")
    putIntLE(4, 36 + dataSize)
    putAscii(8, "WAVE")
    putAscii(12, "fmt ")
    putIntLE(16, 16)          // PCM chunk size
    putShortLE(20, 1)         // PCM format
    putShortLE(22, 1)         // mono
    putIntLE(24, sampleRate)
    putIntLE(28, sampleRate * 2) // byte rate
    putShortLE(32, 2)         // block align
    putShortLE(34, 16)        // bits per sample
    putAscii(36, "data")
    putIntLE(40, dataSize)
    samples.forEachIndexed { index, sample ->
        putShortLE(44 + index * 2, sample.toInt())
    }
    return out
}

/** Reads back a 16-bit mono WAV produced by [pcmToWav] (self-check/tests). */
fun wavToPcm(bytes: ByteArray): Pair<ShortArray, Int>? {
    if (bytes.size < 44) return null
    val ascii = { offset: Int, text: String ->
        bytes.size >= offset + text.length &&
            text.indices.all { bytes[offset + it] == text[it].code.toByte() }
    }
    if (!ascii(0, "RIFF") || !ascii(8, "WAVE")) return null
    fun intLE(offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    fun shortLE(offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    if (shortLE(20) != 1 || shortLE(22) != 1 || shortLE(34) != 16) return null
    val sampleRate = intLE(24)
    val dataSize = intLE(40).coerceIn(0, max(0, bytes.size - 44))
    val count = dataSize / 2
    val pcm = ShortArray(count) { index ->
        shortLE(44 + index * 2).toShort()
    }
    return pcm to sampleRate
}

// --- transition plan --------------------------------------------------------

/** One effect dropped at a scene boundary. */
data class SfxCue(
    val atMs: Long,
    val specId: String,
    /** Scene index the effect belongs to (the transition before it). */
    val sceneIndex: Int
)

/**
 * Places one effect at every transition boundary, capped so a 60-scene
 * project does not become a wall of noise. The first scene gets no effect
 * (there is no transition before it) and a boundary is skipped when the
 * previous scene is a hard cut of zero length.
 */
fun sfxCuesFor(
    scenes: List<Scene>,
    specId: String,
    maxCues: Int = 12,
    minGapMs: Int = 1200
): List<SfxCue> {
    if (sfxSpecById(specId).durationMs <= 0) return emptyList()
    val out = mutableListOf<SfxCue>()
    var cursor = 0L
    scenes.forEachIndexed { index, scene ->
        if (index > 0 && (out.isEmpty() || cursor - out.last().atMs >= minGapMs)) {
            out += SfxCue(cursor, specId, index)
        }
        cursor += scene.duration.coerceIn(1, 600) * 1000L
        if (out.size >= maxCues) return@forEachIndexed
    }
    return out.take(maxCues)
}

fun sfxSummaryAr(scenes: List<Scene>, specId: String): String {
    val cues = sfxCuesFor(scenes, specId)
    val spec = sfxSpecById(specId)
    if (cues.isEmpty()) return tr("بلا مؤثرات انتقال", "No transition SFX")
    val label = localizedLabel(spec.labelAr, spec.labelEn)
    return tr("$label: ${cues.size} مؤثرًا عند الانتقالات " +
        "(مدة كل مؤثر ${spec.durationMs} ملم)",
        "$label: ${cues.size} cues at the transitions " +
            "(${spec.durationMs} ms each)")
}
