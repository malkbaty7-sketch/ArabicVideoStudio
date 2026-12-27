package com.arabicvideostudio.app

import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

// ---------------------------------------------------------------------------
// StudioAudioLab — real PCM analysis for the export engine (pure Kotlin:
// no Android, no Media3, unit-tested on the JVM).
//
// What it actually computes, so the UI never lies:
//  • RMS envelope from real 16-bit samples (hop = 20 ms by default).
//  • Speech regions from that envelope (threshold + gap bridging + guards).
//  • A per-frame ducking gain map: music dips only where the narrator
//    actually speaks, with attack/release smoothing (true sidechain shape),
//    instead of one flat reduction for the whole track.
//  • Silence regions + a trim plan (auto-trim of long pauses).
//  • Peak-per-bucket waveform for real timeline drawing.
//  • A gated loudness approximation (one-pole 60 Hz high-pass + 400 ms
//    gated mean-square) used for per-scene level matching. This is an
//    approximation, NOT EBU R128 / ITU-R BS.1770 loudness: no full
//    K-weighting filter bank, no true-peak, no LUFS certification.
// ---------------------------------------------------------------------------

/** Half-open time range in milliseconds: [startMs, endMs). */
data class AudioRegion(val startMs: Int, val endMs: Int) {
    val durationMs: Int get() = max(0, endMs - startMs)
    fun overlaps(other: AudioRegion): Boolean =
        startMs < other.endMs && other.startMs < endMs
}

/** RMS envelope: rms[i] is normalized 0..1 for the frame starting at i*hopMs. */
data class PcmEnvelope(
    val hopMs: Int,
    val sampleRate: Int,
    val rms: FloatArray
) {
    val frames: Int get() = rms.size
    val durationMs: Int get() = frames * hopMs
    fun frameStartMs(index: Int): Int = index * hopMs
    fun frameIndexAt(ms: Int): Int =
        if (hopMs <= 0) 0 else (ms / hopMs).coerceIn(0, max(0, frames - 1))
}

/** Advice for one narration/music track measured against a target loudness. */
data class MixAdvice(
    val measuredLufs: Float,
    val gain: Float,
    val gainDb: Float,
    val peakDb: Float,
    val noteAr: String,
    val noteEn: String
)

/** Result of an auto-trim pass: which pauses go, and how much time they free. */
data class SilenceTrimPlan(
    val silences: List<AudioRegion>,
    val keptMs: Int,
    val removedMs: Int,
    val totalMs: Int
) {
    val removedPercent: Float
        get() = if (totalMs <= 0) 0f else removedMs.toFloat() / totalMs * 100f
}

private const val MIN_RMS = 1e-6f

/** Normalized RMS -> decibels (0 dB == full scale). */
fun rmsToDb(rms: Float): Float =
    (20f * log10(max(abs(rms), MIN_RMS)))

/** Linear amplitude 0..1 from decibels. */
fun dbToLinear(db: Float): Float = 10f.pow(db / 20f)

/** One 16-bit sample to normalized float. */
private fun pcmSampleToFloat(sample: Short): Float = sample / 32768f

/**
 * Builds an RMS envelope from interleaved 16-bit PCM.
 * [channels] 1 = mono, 2 = stereo (channels are averaged per frame).
 */
fun computeRmsEnvelope(
    samples: ShortArray,
    sampleRate: Int,
    hopMs: Int = 20,
    channels: Int = 1
): PcmEnvelope {
    val safeRate = max(8000, sampleRate)
    val safeHop = max(5, hopMs)
    val safeChannels = channels.coerceIn(1, 8)
    val framesPerHop = max(1, safeRate / 1000 * safeHop)
    val totalFrames = samples.size / safeChannels
    if (totalFrames <= 0) return PcmEnvelope(safeHop, safeRate, FloatArray(0))
    val hops = (totalFrames + framesPerHop - 1) / framesPerHop
    val out = FloatArray(hops)
    for (h in 0 until hops) {
        val from = h * framesPerHop
        val to = min(totalFrames, from + framesPerHop)
        if (to <= from) { out[h] = 0f; continue }
        var sum = 0.0
        for (f in from until to) {
            var acc = 0f
            for (c in 0 until safeChannels) {
                val idx = f * safeChannels + c
                if (idx < samples.size) acc += pcmSampleToFloat(samples[idx])
            }
            val mono = acc / safeChannels
            sum += (mono * mono).toDouble()
        }
        out[h] = sqrt(sum / (to - from)).toFloat().coerceIn(0f, 1f)
    }
    return PcmEnvelope(safeHop, safeRate, out)
}

/** Peak level in dB (full scale = 0 dB). */
fun peakDb(samples: ShortArray): Float {
    var peak = 0
    for (s in samples) {
        val v = abs(s.toInt())
        if (v > peak) peak = v
    }
    if (peak == 0) return -120f
    return max(-120f, 20f * log10(peak / 32768f))
}

/**
 * Frames whose level is above [thresholdDb] become speech. Gaps shorter than
 * [minGapMs] are bridged (so a breath does not pump the music), and regions
 * shorter than [minSpeechMs] are discarded (so a click is not treated as a
 * word). Fully deterministic and cheap: one pass plus a merge pass.
 */
fun speechRegionsFromEnvelope(
    envelope: PcmEnvelope,
    thresholdDb: Float = -38f,
    minSpeechMs: Int = 160,
    minGapMs: Int = 240
): List<AudioRegion> {
    if (envelope.frames == 0) return emptyList()
    val regions = mutableListOf<AudioRegion>()
    var start = -1
    for (i in 0 until envelope.frames) {
        val voiced = rmsToDb(envelope.rms[i]) >= thresholdDb
        if (voiced && start < 0) start = i
        if (!voiced && start >= 0) {
            regions += AudioRegion(
                envelope.frameStartMs(start),
                envelope.frameStartMs(i))
            start = -1
        }
    }
    if (start >= 0) {
        regions += AudioRegion(
            envelope.frameStartMs(start),
            envelope.frameStartMs(envelope.frames))
    }
    // Bridge short gaps.
    val bridged = mutableListOf<AudioRegion>()
    for (region in regions) {
        val last = bridged.lastOrNull()
        if (last != null && region.startMs - last.endMs < minGapMs) {
            bridged[bridged.lastIndex] = AudioRegion(last.startMs, region.endMs)
        } else bridged += region
    }
    return bridged.filter { it.durationMs >= minSpeechMs }
}

/**
 * True sidechain ducking: returns one linear gain per envelope frame, so the
 * music is reduced only inside narrator speech and returns smoothly in pauses.
 *
 * [duckDb] is the depth applied during speech (e.g. -12 dB). [attackMs] and
 * [releaseMs] shape the transition with a one-pole smoother, which prevents
 * audible clicks and pumping.
 */
fun buildDuckGainMap(
    envelope: PcmEnvelope,
    speech: List<AudioRegion>,
    duckDb: Float = -12f,
    attackMs: Int = 120,
    releaseMs: Int = 260
): FloatArray {
    if (envelope.frames == 0) return FloatArray(0)
    val duck = dbToLinear(duckDb.coerceIn(-48f, 0f)).coerceIn(0f, 1f)
    val target = FloatArray(envelope.frames) { index ->
        val ms = envelope.frameStartMs(index)
        val speaking = speech.any { ms >= it.startMs && ms < it.endMs }
        if (speaking) duck else 1f
    }
    val hop = max(1, envelope.hopMs)
    val attackCoeff = attackSmoothing(hop, attackMs)
    val releaseCoeff = attackSmoothing(hop, releaseMs)
    val out = FloatArray(envelope.frames)
    var current = 1f
    for (i in 0 until envelope.frames) {
        val goal = target[i]
        val coeff = if (goal < current) attackCoeff else releaseCoeff
        current += (goal - current) * coeff
        out[i] = current.coerceIn(0f, 1f)
    }
    return out
}

/** One-pole coefficient for a time constant in ms over a hop of [hopMs]. */
fun attackSmoothing(hopMs: Int, timeConstantMs: Int): Float {
    val tc = max(1, timeConstantMs)
    val h = max(1, hopMs)
    if (tc <= h) return 1f
    return (1.0 - kotlin.math.exp(-h.toDouble() / tc)).toFloat().coerceIn(0.01f, 1f)
}

/** Gain (linear) for a frame of the ducking map, clamped. */
fun duckGainAt(gainMap: FloatArray, envelope: PcmEnvelope, ms: Int): Float {
    if (gainMap.isEmpty()) return 1f
    return gainMap[envelope.frameIndexAt(ms)].coerceIn(0f, 1f)
}

/**
 * Gated loudness approximation used to match scene-to-scene levels.
 * One-pole 60 Hz high-pass, 400 ms mean-square blocks, absolute gate at
 * -70 LUFS and relative gate 10 dB below the ungated mean.
 * Approximation only — see the file header.
 */
fun integratedLufsApprox(samples: ShortArray, sampleRate: Int): Float {
    if (samples.isEmpty()) return -70f
    val rate = max(8000, sampleRate)
    val blockFrames = max(1, rate * 400 / 1000)
    // One-pole high-pass (removes rumble that would inflate the measurement).
    val alpha = (kotlin.math.exp(-2.0 * Math.PI * 60.0 / rate)).toFloat()
    var prevIn = 0f
    var prevOut = 0f
    val blockPower = mutableListOf<Double>()
    var acc = 0.0
    var count = 0
    for (i in samples.indices) {
        val x = pcmSampleToFloat(samples[i])
        val y = alpha * (prevOut + x - prevIn)
        prevIn = x
        prevOut = y
        acc += (y * y).toDouble()
        count++
        if (count == blockFrames) {
            blockPower += acc / count
            acc = 0.0
            count = 0
        }
    }
    if (count > 0) blockPower += acc / count
    if (blockPower.isEmpty()) return -70f
    fun lufsOf(power: Double): Float =
        (-0.691 + 10.0 * log10(max(power, 1e-12))).toFloat()
    val ungated = lufsOf(blockPower.average())
    val relativeGate = ungated - 10f
    val kept = blockPower.filter { lufsOf(it) >= -70f && lufsOf(it) >= relativeGate }
    if (kept.isEmpty()) return -70f
    return lufsOf(kept.average()).coerceIn(-70f, 0f)
}

/** Linear gain that moves [measured] to [target] (clamped to a sane range). */
fun gainForTargetLufs(measuredLufs: Float, targetLufs: Float = -14f): Float {
    if (measuredLufs <= -70f) return 1f
    val gain = 10f.pow((targetLufs - measuredLufs) / 20f)
    return gain.coerceIn(0.25f, 4f)
}

/** Measures a narration track and suggests the gain to match other scenes. */
fun analyzeNarrationMix(
    samples: ShortArray,
    sampleRate: Int,
    targetLufs: Float = -14f
): MixAdvice {
    val lufs = integratedLufsApprox(samples, sampleRate)
    val gain = gainForTargetLufs(lufs, targetLufs)
    val gainDb = 20f * log10(max(gain, MIN_RMS))
    val peak = peakDb(samples)
    val noteAr = when {
        lufs <= -70f -> "لا صوت مقروء في هذا المقطع"
        gainDb > 6f -> "مستوى منخفض: سيُرفع الصوت فقط"
        gainDb < -6f -> "مستوى مرتفع: سيُخفض الصوت دون تشويه"
        else -> "المستوى قريب من الهدف؛ فرق بسيط فقط"
    }
    val noteEn = when {
        lufs <= -70f -> "No readable audio in this clip"
        gainDb > 6f -> "Quiet track: gain will be raised"
        gainDb < -6f -> "Hot track: gain will be reduced"
        else -> "Already close to target; tiny correction"
    }
    return MixAdvice(lufs, gain, gainDb, peak, noteAr, noteEn)
}

/**
 * Finds pauses longer than [minSilenceMs] at level below [thresholdDb] and
 * leaves [keepPaddingMs] of air on both sides of each pause so words are not
 * clipped.
 */
fun detectSilenceRegions(
    samples: ShortArray,
    sampleRate: Int,
    hopMs: Int = 20,
    channels: Int = 1,
    thresholdDb: Float = -45f,
    minSilenceMs: Int = 400,
    keepPaddingMs: Int = 120
): List<AudioRegion> {
    val envelope = computeRmsEnvelope(samples, sampleRate, hopMs, channels)
    if (envelope.frames == 0) return emptyList()
    val raw = mutableListOf<AudioRegion>()
    var start = -1
    for (i in 0 until envelope.frames) {
        val quiet = rmsToDb(envelope.rms[i]) < thresholdDb
        if (quiet && start < 0) start = i
        if (!quiet && start >= 0) {
            raw += AudioRegion(envelope.frameStartMs(start), envelope.frameStartMs(i))
            start = -1
        }
    }
    if (start >= 0) {
        raw += AudioRegion(envelope.frameStartMs(start), envelope.frameStartMs(envelope.frames))
    }
    val pad = max(0, keepPaddingMs)
    return raw.mapNotNull { region ->
        val trimmed = AudioRegion(region.startMs + pad, region.endMs - pad)
        if (trimmed.durationMs >= max(80, minSilenceMs)) trimmed else null
    }
}

/** Builds a trim plan: which silences to cut and how much time that saves. */
fun planSilenceTrim(
    samples: ShortArray,
    sampleRate: Int,
    thresholdDb: Float = -45f,
    minSilenceMs: Int = 400,
    keepPaddingMs: Int = 120
): SilenceTrimPlan {
    val silences = detectSilenceRegions(
        samples, sampleRate, thresholdDb = thresholdDb,
        minSilenceMs = minSilenceMs, keepPaddingMs = keepPaddingMs)
    val totalMs = ((samples.size.toLong() * 1000L) / max(1, sampleRate)).toInt()
    val removed = silences.sumOf { it.durationMs }
    return SilenceTrimPlan(
        silences = silences,
        keptMs = max(0, totalMs - removed),
        removedMs = removed,
        totalMs = totalMs)
}

/**
 * Peak-per-bucket waveform (normalized 0..1) for drawing a real timeline
 * waveform instead of a decoration.
 */
fun downsampleWaveform(
    samples: ShortArray,
    buckets: Int,
    channels: Int = 1,
    frameFrom: Int = 0,
    frameTo: Int = -1
): FloatArray {
    val safeChannels = channels.coerceIn(1, 8)
    val totalFrames = samples.size / safeChannels
    if (totalFrames <= 0 || buckets <= 0) return FloatArray(max(0, buckets))
    val from = frameFrom.coerceIn(0, totalFrames - 1)
    val to = if (frameTo <= 0) totalFrames else frameTo.coerceIn(from + 1, totalFrames)
    val span = to - from
    val out = FloatArray(buckets)
    for (b in 0 until buckets) {
        val startFrame = from + (span.toLong() * b / buckets).toInt()
        val endFrame = from + (span.toLong() * (b + 1) / buckets).toInt()
        var peak = 0f
        var frame = startFrame
        while (frame < endFrame) {
            val idx = frame * safeChannels
            if (idx < samples.size) {
                val v = abs(pcmSampleToFloat(samples[idx]))
                if (v > peak) peak = v
            }
            frame++
        }
        out[b] = peak.coerceIn(0f, 1f)
    }
    return out
}

/** Human label for a ducking depth, used in the audio panel. */
fun duckDepthLabel(duckDb: Float): String {
    val depth = abs(duckDb.coerceIn(-48f, 0f)).roundToInt()
    return when {
        depth <= 0 -> "بلا خفض"
        depth <= 6 -> "خفض خفيف ($depth ديسيبل)"
        depth <= 14 -> "خفض متوسط ($depth ديسيبل)"
        else -> "خفض قوي ($depth ديسيبل)"
    }
}

/** True when the narrator track leaves at least one clear speech region. */
fun hasDetectedSpeech(envelope: PcmEnvelope): Boolean =
    speechRegionsFromEnvelope(envelope).isNotEmpty()

/** Average gain applied to music inside speech, for an honest UI summary. */
fun averageDuckGain(gainMap: FloatArray): Float {
    if (gainMap.isEmpty()) return 1f
    var sum = 0f
    for (g in gainMap) sum += g
    return (sum / gainMap.size).coerceIn(0f, 1f)
}
