package com.arabicvideostudio.app

import android.content.Context
import android.media.MediaCodec
import android.media.MediaFormat
import android.media.MediaExtractor
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min

// ---------------------------------------------------------------------------
// StudioDuckEngine — real sidechain ducking for the export chain.
//
// The old behaviour multiplied the whole music track by one constant gain
// whenever narration existed (a flat -9 dB for the entire video). This file
// replaces it with a measured chain:
//
//   1. Decode the narration track (and any per-scene voice segments) to mono
//      16-bit PCM with MediaExtractor + MediaCodec, capped in duration.
//   2. Project that audio onto the export timeline, at each segment's real
//      offset, and build one RMS envelope for the whole video.
//   3. Detect where the narrator actually speaks (threshold + gap bridging)
//      and build a smoothed gain map (attack/release) from it.
//   4. Apply the map sample-by-sample inside the music AudioProcessor.
//
// Everything is defensive: any decoding failure returns null and the caller
// falls back to the previous constant-gain behaviour, so export never breaks
// because of an exotic codec. The analysis is purely local.
// ---------------------------------------------------------------------------

/** Mono PCM decoded from one audio source. */
data class DecodedPcm(val samples: ShortArray, val sampleRate: Int) {
    val durationMs: Int
        get() = if (sampleRate <= 0) 0
        else ((samples.size.toLong() * 1000L) / sampleRate).toInt()
}

/** One narration source placed on the export timeline. */
data class DuckSource(
    val uriString: String,
    /** Where this source starts in the exported video. */
    val offsetMs: Int,
    /** Skip this much from the start of the file (trim window). */
    val trimStartMs: Int = 0,
    /** Stop after this many ms of the file (0 = whole file). */
    val clipMs: Int = 0
)

/**
 * The finished ducking plan: one linear gain per [hopMs] of the video.
 * `gains[i]` is the multiplier applied to music samples at `i * hopMs`.
 */
data class DuckPlan(
    val hopMs: Int,
    val gains: FloatArray,
    /** Total narrator speech found in the timeline (ms). */
    val speechMs: Int,
    /** Deepest reduction reached, as dB (negative). */
    val deepestDb: Float
) {
    val durationMs: Int get() = gains.size * max(1, hopMs)

    /** Linear-interpolated gain at a point in time; 1 means full music. */
    fun gainAtMs(ms: Long): Float {
        if (gains.isEmpty()) return 1f
        val hop = max(1, hopMs).toLong()
        val exact = if (ms <= 0L) 0.0 else ms.toDouble() / hop
        val index = exact.toInt()
        if (index < 0) return 1f
        if (index >= gains.size - 1) return gains[gains.size - 1]
        val t = (exact - index).toFloat().coerceIn(0f, 1f)
        return gains[index] * (1f - t) + gains[index + 1] * t
    }
}

/** Summary for the UI: honest about what was measured. */
fun duckPlanSummaryAr(plan: DuckPlan?): String = when {
    plan == null -> "لا خطة خفض — لا يوجد تعليق صوتي مقروء أو الخفض متوقف"
    plan.gains.isEmpty() -> "لا خطة خفض — تعذّر تحليل الصوت"
    plan.speechMs <= 0 ->
        "خُفض الموسيقى عبر كامل المسار (لم يُعثر على كلام واضح)"
    else -> "خفض أثناء الكلام: ${formatDuration(plan.speechMs / 1000)} " +
        "من أصل ${formatDuration(plan.durationMs / 1000)} " +
        "(أقصى خفض ${plan.deepestDb.toInt()} dB)"
}

// --- pure helpers (JVM-testable) -------------------------------------------

/**
 * Projects decoded narration sources onto one timeline RMS envelope.
 * Overlapping sources take the louder of the two, and anything outside
 * [timelineMs] is ignored, so a stale offset can never create a crash.
 */
fun timelineRmsFromSources(
    sources: List<Pair<DuckSource, PcmEnvelope>>,
    timelineMs: Long,
    hopMs: Int = 20
): PcmEnvelope {
    val hop = max(5, hopMs)
    val frames = max(1, (timelineMs / hop).toInt() + 1)
    val rms = FloatArray(frames)
    sources.forEach { (source, envelope) ->
        if (envelope.hopMs <= 0) return@forEach
        for (i in 0 until envelope.frames) {
            val ms = source.offsetMs + envelope.frameStartMs(i)
            if (ms < 0) continue
            val slot = ms / hop
            if (slot !in 0 until frames) continue
            // Scale rate differences between the source hop and our hop.
            val ratio = envelope.hopMs.toFloat() / hop.toFloat()
            val scaled = envelope.rms[i] * if (ratio <= 1f) 1f
                else kotlin.math.sqrt(ratio)
            if (scaled > rms[slot]) rms[slot] = scaled.coerceIn(0f, 1f)
        }
    }
    return PcmEnvelope(hop, 16000, rms)
}

/** Builds the plan from an already-projected envelope (pure, testable). */
fun buildDuckPlanFromEnvelope(
    envelope: PcmEnvelope,
    duckPercent: Int,
    attackMs: Int = 140,
    releaseMs: Int = 300
): DuckPlan {
    val speech = speechRegionsFromEnvelope(envelope)
    val targetGain = duckingGain(duckPercent).coerceIn(0.05f, 1f)
    val duckDb = rmsToDb(targetGain)
    val gains = buildDuckGainMap(
        envelope, speech, duckDb, attackMs, releaseMs)
    val deepest = if (gains.isEmpty()) 0f else rmsToDb(gains.minOrNull() ?: 1f)
    return DuckPlan(
        hopMs = envelope.hopMs,
        gains = gains,
        speechMs = speech.sumOf { it.durationMs },
        deepestDb = deepest
    )
}

// --- decoding ---------------------------------------------------------------

private class ShortSink(private val limit: Int) {
    private var data = ShortArray(min(limit, 1 shl 16))
    var size = 0
        private set

    fun add(value: Short): Boolean {
        if (size >= limit) return false
        if (size == data.size) {
            val grown = ShortArray(min(limit, data.size * 2))
            System.arraycopy(data, 0, grown, 0, size)
            data = grown
        }
        data[size++] = value
        return true
    }

    fun toArray(): ShortArray = data.copyOf(size)
}

/**
 * Decodes the first audio track of [uriString] to mono 16-bit PCM.
 * Returns null on any failure — the caller keeps the old behaviour.
 */
fun decodeMonoPcmSafe(
    context: Context,
    uriString: String,
    maxSeconds: Int = 600,
    maxSamples: Int = 8_000_000
): DecodedPcm? = try {
    if (uriString.isBlank()) null
    else runCatching { decodeMonoPcm(context, uriString, maxSeconds, maxSamples) }
        .getOrNull()
} catch (_: Throwable) {
    null
}

private fun decodeMonoPcm(
    context: Context,
    uriString: String,
    maxSeconds: Int,
    maxSamples: Int
): DecodedPcm? {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    try {
        extractor.setDataSource(context, Uri.parse(uriString), null)
        var track = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = runCatching { extractor.getTrackFormat(i) }.getOrNull() ?: continue
            val mime = runCatching { f.getString(MediaFormat.KEY_MIME) }.getOrNull()
                ?: continue
            if (mime.startsWith("audio/")) { track = i; format = f; break }
        }
        val fmt = format ?: return null
        if (track < 0) return null
        extractor.selectTrack(track)
        val mime = fmt.getString(MediaFormat.KEY_MIME) ?: return null
        if (mime.startsWith("audio/raw")) {
            // Already PCM in the container: read it directly, no decoder.
            return readRawPcm(extractor, fmt, maxSamples)
        }
        val sampleRate = runCatching {
            fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        }.getOrDefault(44100)
        val channels = runCatching {
            fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        }.getOrDefault(1).coerceIn(1, 8)
        val created = MediaCodec.createDecoderByType(mime)
        codec = created
        created.configure(fmt, null, null, 0)
        created.start()
        val sink = ShortSink(min(maxSamples, max(1024, sampleRate * maxSeconds)))
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var encoding = C.ENCODING_PCM_16BIT
        var guard = 0
        while (!outputDone && sink.size < maxSamples && guard < 2_000_000) {
            guard++
            if (!inputDone) {
                val inIndex = created.dequeueInputBuffer(10_000)
                if (inIndex >= 0) {
                    val buffer = created.getInputBuffer(inIndex)
                    val size = if (buffer == null) -1
                        else runCatching { extractor.readSampleData(buffer, 0) }
                            .getOrDefault(-1)
                    if (size < 0) {
                        created.queueInputBuffer(inIndex, 0, 0, 0,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        created.queueInputBuffer(inIndex, 0, size,
                            extractor.sampleTime.coerceAtLeast(0L), 0)
                        runCatching { extractor.advance() }
                    }
                }
            }
            val outIndex = created.dequeueOutputBuffer(info, 10_000)
            when {
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val outFormat = runCatching { created.outputFormat }.getOrNull()
                    val enc = outFormat?.let {
                        runCatching { it.getInteger(MediaFormat.KEY_PCM_ENCODING) }
                            .getOrDefault(C.ENCODING_PCM_16BIT)
                    } ?: C.ENCODING_PCM_16BIT
                    encoding = enc
                }
                outIndex >= 0 -> {
                    val buffer = created.getOutputBuffer(outIndex)
                    if (buffer != null && info.size > 0) {
                        appendOutput(buffer, info, channels, encoding, sink)
                    }
                    created.releaseOutputBuffer(outIndex, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                }
            }
        }
        created.stop()
        val samples = sink.toArray()
        if (samples.isEmpty()) return null
        return DecodedPcm(samples, sampleRate.coerceAtLeast(8000))
    } finally {
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        runCatching { extractor.release() }
    }
}

private fun appendOutput(
    buffer: ByteBuffer,
    info: MediaCodec.BufferInfo,
    channels: Int,
    encoding: Int,
    sink: ShortSink
) {
    val safeStart = info.offset.coerceIn(0, buffer.capacity())
    val safeEnd = (info.offset + info.size).coerceIn(safeStart, buffer.capacity())
    runCatching { buffer.position(safeStart); buffer.limit(safeEnd) }
    buffer.order(ByteOrder.nativeOrder())
    if (encoding == C.ENCODING_PCM_FLOAT) {
        val floats = info.size / 4
        for (i in 0 until floats step channels) {
            var sum = 0f
            var count = 0
            for (c in 0 until channels) {
                val index = (i + c) * 4
                if (index + 4 > info.size) break
                sum += buffer.getFloat(safeStart + index)
                count++
            }
            if (count == 0) break
            val mono = (sum / count).coerceIn(-1f, 1f)
            if (!sink.add((mono * 32767f).toInt().toShort())) return
        }
    } else {
        val shorts = info.size / 2
        for (i in 0 until shorts step channels) {
            var sum = 0
            var count = 0
            for (c in 0 until channels) {
                val index = (i + c) * 2
                if (index + 2 > info.size) break
                sum += buffer.getShort(safeStart + index).toInt()
                count++
            }
            if (count == 0) break
            if (!sink.add((sum / count).toShort())) return
        }
    }
}

private fun readRawPcm(
    extractor: MediaExtractor,
    format: MediaFormat,
    maxSamples: Int
): DecodedPcm? {
    val sampleRate = runCatching {
        format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
    }.getOrDefault(44100).coerceAtLeast(8000)
    val channels = runCatching {
        format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
    }.getOrDefault(1).coerceIn(1, 8)
    val sink = ShortSink(maxSamples)
    val buffer = ByteBuffer.allocateDirect(64 * 1024).order(ByteOrder.nativeOrder())
    var guard = 0
    while (sink.size < maxSamples && guard < 200_000) {
        guard++
        buffer.clear()
        val read = runCatching { extractor.readSampleData(buffer, 0) }.getOrDefault(-1)
        if (read <= 0) break
        buffer.position(0)
        buffer.limit(read)
        val shorts = read / 2
        for (i in 0 until shorts step channels) {
            var sum = 0
            var count = 0
            for (c in 0 until channels) {
                if (i + c >= shorts) break
                sum += buffer.getShort((i + c) * 2).toInt()
                count++
            }
            if (count == 0) break
            if (!sink.add((sum / count).toShort())) break
        }
        if (!runCatching { extractor.advance() }.getOrDefault(false)) break
    }
    val samples = sink.toArray()
    if (samples.isEmpty()) return null
    return DecodedPcm(samples, sampleRate)
}

// --- plan building ----------------------------------------------------------

/** Narration sources for a project, in export order, media-checked. */
fun duckSourcesFor(context: Context, project: VideoProject): List<DuckSource> {
    val out = mutableListOf<DuckSource>()
    val narrationTrim = (project.narrationTrimStartSec * 1000).toInt()
    if (uriReadable(context, project.narrationAudioUri)) {
        out += DuckSource(
            uriString = project.narrationAudioUri,
            offsetMs = (project.narrationOffsetSec * 1000).toInt(),
            trimStartMs = narrationTrim.coerceAtLeast(0),
            clipMs = 0
        )
    }
    runCatching {
        parseVoiceSegments(project.voiceSegmentsJson).forEach { segment ->
            if (uriReadable(context, segment.uri)) {
                out += DuckSource(
                    uriString = segment.uri,
                    offsetMs = (segment.offsetSec * 1000).toInt()
                )
            }
        }
    }
    return out
}

/**
 * Builds the real ducking plan for [project] (null when ducking is off, no
 * narration, or analysis failed). Bounded so a 40-minute narration cannot
 * stall the export: only the exported duration is analysed.
 */
fun buildProjectDuckPlan(
    context: Context,
    project: VideoProject,
    timelineMs: Long
): DuckPlan? {
    if (!project.ducking) return null
    val safeTimeline = timelineMs.coerceIn(1000L, 3_600_000L)
    val sources = runCatching { duckSourcesFor(context, project) }
        .getOrDefault(emptyList())
    if (sources.isEmpty()) return null
    val maxSeconds = (safeTimeline / 1000).toInt() + 5
    val measured = sources.mapNotNull { source ->
        val pcm = decodeMonoPcmSafe(context, source.uriString, maxSeconds)
            ?: return@mapNotNull null
        val hop = 20
        val envelope = computeRmsEnvelope(pcm.samples, pcm.sampleRate, hop, 1)
        source to envelope
    }
    if (measured.isEmpty()) return null
    val trimmed = measured.map { (source, envelope) ->
        val clipped = if (source.clipMs > 0 && source.clipMs < envelope.durationMs) {
            val keep = max(1, source.clipMs / max(1, envelope.hopMs))
            PcmEnvelope(envelope.hopMs, envelope.sampleRate,
                envelope.rms.copyOfRange(0, min(keep, envelope.frames)))
        } else envelope
        source to clipped
    }
    val timelineEnvelope = timelineRmsFromSources(
        trimmed, safeTimeline, hopMs = 20)
    return buildDuckPlanFromEnvelope(
        timelineEnvelope, project.duckingLevelPercent)
}

// --- export processor -------------------------------------------------------

/**
 * Applies a [DuckPlan] sample-by-sample to the music stream. Non-16-bit
 * input passes through untouched, exactly like [FadeAudioProcessor].
 */
@OptIn(UnstableApi::class)
class DuckAudioProcessor(
    private val plan: DuckPlan
) : BaseAudioProcessor() {
    private var framesProcessed = 0L

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat = inputAudioFormat

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        framesProcessed = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val format = inputAudioFormat
        val remaining = inputBuffer.remaining()
        val output = replaceOutputBuffer(remaining)
        if (format.encoding != C.ENCODING_PCM_16BIT || format.sampleRate <= 0 ||
            format.channelCount <= 0 || plan.gains.isEmpty()) {
            output.put(inputBuffer)
            output.flip()
            return
        }
        inputBuffer.order(ByteOrder.nativeOrder())
        output.order(ByteOrder.nativeOrder())
        val frameSize = 2 * format.channelCount
        var offset = inputBuffer.position()
        val end = inputBuffer.limit()
        while (offset + frameSize <= end) {
            val positionMs = framesProcessed * 1000L / format.sampleRate
            val gain = plan.gainAtMs(positionMs)
            for (channel in 0 until format.channelCount) {
                val sample = inputBuffer.getShort(offset + channel * 2)
                output.putShort((sample * gain).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort())
            }
            offset += frameSize
            framesProcessed++
        }
        output.flip()
    }
}
