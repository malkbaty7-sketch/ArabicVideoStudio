package com.arabicvideostudio.app

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaCodec
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------
// 2.4 pure logic: render modes/hash/ETA + audio analysis math (unit-tested)
// ---------------------------------------------------------------------------

/** Smart render modes: speed vs quality trade-off applied to the project. */
fun applyRenderMode(project: VideoProject, mode: String): VideoProject =
    when (mode) {
        // سريع: 720p/24fps/4Mbps, transitions kept, effects as-is.
        "fast" -> project.copy(renderMode = "fast", resolution = "720",
            fps = 24, bitrateMbps = 4)
        // أقصى جودة: 1080p/30fps/16Mbps.
        "max" -> project.copy(renderMode = "max", resolution = "1080",
            fps = 30, bitrateMbps = 16)
        // متوازن: 1080p/30fps/8Mbps.
        else -> project.copy(renderMode = "balanced", resolution = "1080",
            fps = 30, bitrateMbps = 8)
    }

fun renderModeLabel(mode: String): String = when (mode) {
    "fast" -> tr("سريع", "Fast")
    "max" -> tr("أقصى جودة", "Max quality")
    else -> tr("متوازن", "Balanced")
}

/** Heuristic render-time estimate (seconds). Honest estimate only: real
 *  time depends on the phone encoder, effects and thermals. */
fun estimateRenderSeconds(durationSec: Int, width: Int, height: Int,
                          fps: Int, mode: String): Int {
    if (durationSec <= 0) return 0
    val megapixels = width.toLong() * height / 1_000_000.0
    val perSecond = when (mode) {
        "fast" -> 0.18
        "max" -> 0.65
        else -> 0.38
    } * megapixels * (fps.coerceIn(1, 60) / 30.0)
    return max(1, (durationSec * perSecond).toInt())
}

/** SHA-256 of everything that changes the rendered output. Media file
 *  sizes are included so replacing a file at the same URI invalidates. */
fun renderInputHash(project: VideoProject, mediaSizes: List<Long>): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val payload = serializeProjects(listOf(project.copy(updatedAt = 0L))) +
        "|" + mediaSizes.joinToString(",")
    return digest.digest(payload.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
}

/** Human summary of what changed between two scene lists. */
fun sceneChangeSummary(old: List<Scene>, new: List<Scene>): String {
    if (old == new) return tr("لا تغيير في المشاهد منذ آخر إنتاج",
        "No scene changes since the last production")
    val parts = mutableListOf<String>()
    if (new.size > old.size) parts += tr("أُضيف ${new.size - old.size} مشهد",
        "${new.size - old.size} scene(s) added")
    if (new.size < old.size) parts += tr("حُذف ${old.size - new.size} مشهد",
        "${old.size - new.size} scene(s) removed")
    val changed = new.count { scene ->
        old.firstOrNull { it.id == scene.id }?.let { it != scene } == true }
    if (changed > 0) parts += tr("تغيّر $changed مشهد", "$changed scene(s) changed")
    if (parts.isEmpty()) parts += tr("تغيّر ترتيب المشاهد", "The scene order changed")
    return parts.joinToString(tr("، ", ", "))
}

/** Smoothed ETA: exponential blend so the displayed number stops jumping. */
fun smoothEtaSeconds(previous: Int?, raw: Int?): Int? = when {
    raw == null -> previous
    previous == null -> raw
    else -> max(0, (previous * 0.6 + raw * 0.4).toInt())
}

/** Render speed as a multiple of realtime (video seconds per wall second). */
fun renderSpeedFactor(elapsedMs: Long, progress: Int?,
                      durationSec: Int): Float? {
    if (elapsedMs <= 0 || progress == null || progress <= 0 ||
        durationSec <= 0) return null
    val doneSec = durationSec * progress / 100f
    return doneSec / (elapsedMs / 1000f)
}

data class SilenceSegment(val startMs: Long, val endMs: Long)

data class AudioAnalysis(
    val peaks: List<Float>,          // 0..1 per bucket, for waveform
    val peakDb: Double,              // dBFS of loudest sample
    val rmsDb: Double,               // dBFS RMS loudness estimate
    val clippingSamples: Int,        // samples at/near full scale
    val silenceSegments: List<SilenceSegment>,
    val leadingSilenceMs: Long,
    val trailingSilenceMs: Long,
    val durationMs: Long,
    val sampleRate: Int,
    val channels: Int,
    val sampled: Boolean             // true when decoded with stride
)

fun amplitudeToDb(amplitude: Double): Double =
    if (amplitude <= 0.0) -96.0 else 20.0 * log10(amplitude)

/** Analyze mono PCM samples in -1..1. Pure math, unit-tested on synthetic
 *  PCM. Silence = below [silenceThreshold] for at least [minSilenceMs]. */
fun analyzePcm(samples: FloatArray, sampleRate: Int, buckets: Int = 120,
               silenceThreshold: Float = 0.01f,
               minSilenceMs: Long = 400L): AudioAnalysis {
    val rate = sampleRate.coerceAtLeast(1)
    val durationMs = samples.size * 1000L / rate
    if (samples.isEmpty()) return AudioAnalysis(emptyList(), -96.0, -96.0,
        0, emptyList(), 0, 0, 0, rate, 1, false)
    var peak = 0f
    var sumSquares = 0.0
    var clipping = 0
    for (s in samples) {
        val a = abs(s)
        if (a > peak) peak = a
        sumSquares += s.toDouble() * s
        if (a >= 0.999f) clipping++
    }
    val rms = sqrt(sumSquares / samples.size)
    val bucketCount = buckets.coerceIn(1, samples.size)
    val perBucket = samples.size / bucketCount
    val peaks = (0 until bucketCount).map { b ->
        var m = 0f
        val from = b * perBucket
        val to = if (b == bucketCount - 1) samples.size
            else from + perBucket
        for (i in from until to) m = max(m, abs(samples[i]))
        m.coerceIn(0f, 1f)
    }
    // Silence runs on a 10ms hop of max amplitude.
    val hop = max(1, rate / 100)
    val segments = mutableListOf<SilenceSegment>()
    var runStart = -1
    var i = 0
    while (i < samples.size) {
        var m = 0f
        val end = min(samples.size, i + hop)
        for (j in i until end) m = max(m, abs(samples[j]))
        if (m < silenceThreshold) {
            if (runStart < 0) runStart = i
        } else if (runStart >= 0) {
            val startMs = runStart * 1000L / rate
            val endMs = i * 1000L / rate
            if (endMs - startMs >= minSilenceMs)
                segments += SilenceSegment(startMs, endMs)
            runStart = -1
        }
        i += hop
    }
    if (runStart >= 0) {
        val startMs = runStart * 1000L / rate
        if (durationMs - startMs >= minSilenceMs)
            segments += SilenceSegment(startMs, durationMs)
    }
    val leading = segments.firstOrNull()
        ?.takeIf { it.startMs <= 50 }?.endMs ?: 0L
    val trailing = segments.lastOrNull()
        ?.takeIf { durationMs - it.endMs <= 50 }
        ?.let { durationMs - it.startMs } ?: 0L
    return AudioAnalysis(peaks, amplitudeToDb(peak.toDouble()),
        amplitudeToDb(rms), clipping, segments, leading, trailing,
        durationMs, rate, 1, false)
}

/** Gain that brings the peak to [targetPeakDb] (default -1 dBFS headroom),
 *  capped so normalization never boosts into clipping. */
fun normalizeGain(peakDb: Double, targetPeakDb: Double = -1.0,
                  maxGain: Float = 2.0f): Float {
    if (peakDb <= -95.0) return 1f
    val gain = 10.0.pow((targetPeakDb - peakDb) / 20.0)
    return gain.toFloat().coerceIn(0.05f, maxGain)
}

/** Fade curve shaping: linear or smooth (raised-cosine-ish) gain. */
fun fadeCurveGain(linearGain: Float, curve: String): Float {
    val g = linearGain.coerceIn(0f, 1f)
    return if (curve == "linear") g else g * g * (3f - 2f * g)
}

/** Ducking music gain from the user's level percent. */
fun duckingGain(levelPercent: Int): Float =
    levelPercent.coerceIn(0, 100) / 100f

// ---------------------------------------------------------------------------
// 2.4 Android services: encoders, audio decode/analysis, render cache
// ---------------------------------------------------------------------------

data class EncoderInfo(val name: String, val hardware: Boolean)

/** All H.264 encoders supporting w×h, hardware first (documented
 *  MediaCodecList + isHardwareAccelerated on API 29+; name heuristic
 *  below that). */
fun h264EncodersFor(width: Int, height: Int): List<EncoderInfo> =
    runCatching {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { info ->
                info.isEncoder && info.supportedTypes.any {
                    it.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) }
            }
            .filter { info ->
                runCatching {
                    info.getCapabilitiesForType(
                        MediaFormat.MIMETYPE_VIDEO_AVC)
                        .videoCapabilities?.isSizeSupported(width, height)
                        ?: false
                }.getOrDefault(false)
            }
            .map { info ->
                val hardware = if (Build.VERSION.SDK_INT >= 29)
                    info.isHardwareAccelerated
                else !info.name.startsWith("OMX.google") &&
                    !info.name.startsWith("c2.android")
                EncoderInfo(info.name, hardware)
            }
            .sortedByDescending { it.hardware }
    }.getOrDefault(emptyList())

fun preferredH264Encoder(width: Int, height: Int): EncoderInfo? =
    h264EncodersFor(width, height).firstOrNull()

/** Warm duration/readability/thumbnail caches in parallel-safe background
 *  threads so export preflight is one fast pass. */
fun warmMediaCaches(context: Context, project: VideoProject) {
    val uris = (project.scenes.flatMap {
        listOf(it.imageUri, it.videoUri) } +
        listOf(project.narrationAudioUri, project.musicAudioUri,
            project.watermarkUri)).filter { it.isNotBlank() }.distinct()
    val imageUris = project.scenes.map { it.imageUri }
        .filter { it.isNotBlank() }.toSet()
    val pool = java.util.concurrent.Executors.newFixedThreadPool(
        boundedWorkers(Runtime.getRuntime().availableProcessors(), 4))
    uris.forEach { uri ->
        pool.execute {
            runCatching { uriReadable(context, uri) }
            runCatching { mediaDurationMs(context, uri) }
            // 4.3: never try to bitmap-decode audio/watermark URIs.
            if (uri in imageUris)
                runCatching { decodeDownsampled(context, uri, 112) }
        }
    }
    pool.shutdown()
}

object AudioAnalysisCache {
    private val entries = HashMap<String, AudioAnalysis>()
    @Synchronized fun get(key: String): AudioAnalysis? = entries[key]
    @Synchronized fun put(key: String, value: AudioAnalysis) {
        if (entries.size > 16) entries.clear()
        entries[key] = value
    }
}

/** Real on-device waveform/loudness analysis: MediaExtractor + MediaCodec
 *  decode to PCM (documented APIs), sampled stride for large files so a
 *  long narration never loads fully into memory. Blocking: call off the
 *  main thread. Returns null when the file cannot be decoded. */
fun analyzeAudioUri(context: Context, uriString: String): AudioAnalysis? {
    if (uriString.isBlank()) return null
    val cacheKey = uriString + "|" + uriSizeBytes(context, uriString)
    AudioAnalysisCache.get(cacheKey)?.let { return it }
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    return try {
        extractor.setDataSource(context, Uri.parse(uriString), null)
        var trackIndex = -1
        var trackFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) {
                trackIndex = i; trackFormat = format; break
            }
        }
        val format = trackFormat ?: return null
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
        extractor.selectTrack(trackIndex)
        var sampleRate = runCatching {
            format.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrDefault(44100)
        var channels = runCatching {
            format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrDefault(1)
        val durationUs = runCatching {
            format.getLong(MediaFormat.KEY_DURATION) }.getOrDefault(0L)
        // Cap analyzed frames at ~240k mono samples via stride.
        val estimatedFrames = if (durationUs > 0)
            durationUs * sampleRate / 1_000_000L else 0L
        val stride = if (estimatedFrames > 240_000L)
            (estimatedFrames / 240_000L).toInt().coerceAtLeast(1) else 1
        codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()
        val collected = ArrayList<Float>(240_000)
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var frameCounter = 0L
        var guard = 0
        while (!outputDone && guard++ < 200_000) {
            if (!inputDone) {
                val inIndex = codec.dequeueInputBuffer(10_000)
                if (inIndex >= 0) {
                    val buffer = codec.getInputBuffer(inIndex)
                    val size = if (buffer != null)
                        extractor.readSampleData(buffer, 0) else -1
                    if (size < 0) {
                        codec.queueInputBuffer(inIndex, 0, 0, 0,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inIndex, 0, size,
                            extractor.sampleTime.coerceAtLeast(0), 0)
                        extractor.advance()
                    }
                }
            }
            val outIndex = codec.dequeueOutputBuffer(info, 10_000)
            when {
                outIndex >= 0 -> {
                    if (info.size > 0) {
                        val buffer = codec.getOutputBuffer(outIndex)
                        if (buffer != null) {
                            buffer.position(info.offset)
                            buffer.limit(info.offset + info.size)
                            val frameBytes = 2 * channels.coerceAtLeast(1)
                            while (buffer.remaining() >= frameBytes) {
                                var sum = 0f
                                for (c in 0 until channels.coerceAtLeast(1)) {
                                    sum += buffer.short / 32768f
                                }
                                if (frameCounter % stride == 0L) {
                                    collected.add(
                                        sum / channels.coerceAtLeast(1))
                                }
                                frameCounter++
                            }
                        }
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (info.flags and
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                        outputDone = true
                    }
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val out = codec.outputFormat
                    sampleRate = runCatching {
                        out.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }.getOrDefault(sampleRate)
                    channels = runCatching {
                        out.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }.getOrDefault(channels)
                }
            }
        }
        if (collected.isEmpty()) return null
        val effectiveRate = (sampleRate / stride).coerceAtLeast(1)
        val analysis = analyzePcm(
            collected.toFloatArray(), effectiveRate)
            .copy(channels = channels, sampled = stride > 1)
        AudioAnalysisCache.put(cacheKey, analysis)
        analysis
    } catch (_: Exception) {
        null
    } finally {
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        runCatching { extractor.release() }
    }
}

/** Render cache: last successful export hash + path per project. */
class RenderCacheStore(context: Context) {
    private val prefs =
        context.getSharedPreferences("studio_render_cache",
            Context.MODE_PRIVATE)
    fun lastHash(projectId: String): String? =
        prefs.getString("hash_$projectId", null)
    fun lastPath(projectId: String): String? =
        prefs.getString("path_$projectId", null)
    fun save(projectId: String, hash: String, path: String) {
        prefs.edit().putString("hash_$projectId", hash)
            .putString("path_$projectId", path).apply()
    }
}

/** Verify a rendered file really exists with plausible size/duration. */
fun verifyOutputFile(path: String, expectedDurationSec: Int): Boolean {
    val file = File(path)
    if (!file.exists() || file.length() < 10_000L) return false
    val lines = probeExportedFile(path, expectedDurationSec, 0, 0)
    return lines.none { it.startsWith("✗ الملف") ||
        it.startsWith("✗ تعذّرت") }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val manager = context.getSystemService(ClipboardManager::class.java)
    manager?.setPrimaryClip(ClipData.newPlainText(label, text))
}

// ---------------------------------------------------------------------------
// 2.4 UI: video engine card (export section) + audio max card (audio section)
// ---------------------------------------------------------------------------

@Composable
fun VideoEngine24Card(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onMessage: (String) -> Unit,
    onReuseCached: (String) -> Unit,
    onSavePromptPack: () -> Unit
) {
    val context = LocalContext.current
    val (outW, outH) = outputSizeFor(project.platform, project.resolution)
    val encoders by produceState<List<EncoderInfo>>(
        emptyList(), outW, outH) {
        value = kotlinx.coroutines.withContext(
            kotlinx.coroutines.Dispatchers.IO) {
            runCatching { h264EncodersFor(outW, outH) }
                .getOrDefault(emptyList()) } }
    val durationSec = project.scenes.filter {
        it.imageUri.isNotBlank() || it.videoUri.isNotBlank()
    }.sumOf { it.duration }
    var mediaSizes by remember(project.id) {
        mutableStateOf<List<Long>>(emptyList()) }
    LaunchedEffect(project) {
        Thread { runCatching {
            val sizes = (project.scenes.flatMap {
                listOf(it.imageUri, it.videoUri) } +
                listOf(project.narrationAudioUri, project.musicAudioUri))
                .map { if (it.isBlank()) 0L
                    else uriSizeBytes(context, it) }
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                mediaSizes = sizes
            }
        } }.start()
    }
    val hash by produceState("", project, mediaSizes) {
        value = kotlinx.coroutines.withContext(
            kotlinx.coroutines.Dispatchers.Default) {
            renderInputHash(project, mediaSizes) } }
    val cacheStore = remember { RenderCacheStore(context) }
    val cachedPath = remember(hash) {
        if (hash.isNotBlank() && cacheStore.lastHash(project.id) == hash)
            cacheStore.lastPath(project.id)
                ?.takeIf { File(it).exists() } else null
    }
    var promptsOpen by remember { mutableStateOf(false) }
    LaunchedEffect(project.id) {
        Thread { runCatching { warmMediaCaches(context, project) } }.start()
    }
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Speed,
                contentDescription = tr("محرك إنتاج الفيديو", "Video production engine"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("محرك الإنتاج المحلي 2.4", "Local engine 2.4"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        Text(tr("الإنتاج كله على هاتفك دون خادم. التوليد بالذكاء ", "Everything renders on your phone without a server. AI generation is ") +
            tr("الاصطناعي خارجي فقط عبر حزمة البرومبتات بالأسفل.", "external only, through the prompt pack below."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        ChoiceRow(tr("وضع الإنتاج", "Production mode"),
            listOf("fast" to tr("سريع", "Fast"),
                "balanced" to tr("متوازن", "Balanced"),
                "max" to tr("أقصى جودة", "Max quality")),
            project.renderMode) { mode ->
                onChange(applyRenderMode(project, mode))
                onMessage(tr("وضع الإنتاج: ${renderModeLabel(mode)}",
                    "Production mode: ${renderModeLabel(mode)}"))
            }
        SummaryRow(tr("الوقت التقديري للإنتاج", "Estimated production time"),
            tr("نحو ${estimateRenderSeconds(durationSec, outW, outH, project.fps, project.renderMode)} ثانية (تقدير يختلف حسب الهاتف)", "About ${estimateRenderSeconds(durationSec, outW, outH, project.fps, project.renderMode)} seconds (the estimate varies by phone)"))
        val preferred = encoders.firstOrNull()
        SummaryRow(tr("مرمّز H.264 المفضل", "Preferred H.264 encoder"),
            preferred?.let {
                it.name + if (it.hardware) tr(" (عتادي)", " (hardware)") else tr(" (برمجي)", " (software)")
            } ?: tr("لا مرمّز يدعم $outW×$outH", "No encoder supports $outW×$outH"))
        if (encoders.size > 1) Text(
            tr("مرمّزات بديلة عند الفشل: ", "Fallback encoders: ") +
                encoders.drop(1).joinToString("، ") {
                    it.name + if (it.hardware) tr(" (عتادي)", " (hardware)") else tr(" (برمجي)", " (software)") } +
                tr(" — وعند فشل الترميز تُعاد المحاولة تلقائيًا بدقة 720p مرة واحدة.", " - if encoding fails it retries once at 720p automatically."),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (cachedPath != null) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CheckCircle,
                    contentDescription = tr("نسخة مخزنة مطابقة", "Matching cached copy"),
                    tint = MaterialTheme.colorScheme.primary)
                Text(tr("مدخلات الإنتاج لم تتغير منذ آخر إنتاج؛ ", "The production inputs are unchanged since the last render; ") +
                    tr("يمكن إعادة استخدام النسخة الجاهزة دون ترميز.", "the ready copy can be reused without re-encoding."),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall)
            }
            OutlinedButton(onClick = { onReuseCached(cachedPath) },
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 52.dp)) {
                Icon(Icons.Default.Refresh,
                    contentDescription = tr("إعادة استخدام النسخة الجاهزة", "Reuse the ready copy"))
                Spacer(Modifier.width(6.dp))
                Text(tr("إعادة استخدام النسخة الجاهزة", "Reuse the ready copy"))
            }
        }
        OutlinedButton(onClick = {
                Thread { runCatching { warmMediaCaches(context, project) } }.start()
                onMessage(tr("جارٍ تجهيز ذاكرة الوسائط في الخلفية", "Preparing the media cache in the background"))
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Icon(Icons.Default.Speed,
                contentDescription = tr("تجهيز ذاكرة الوسائط", "Media cache warm-up"))
            Spacer(Modifier.width(6.dp))
            Text(tr("تجهيز الوسائط مسبقًا لتسريع الفحص والإنتاج", "Warm up the media ahead of time to speed up checks and production"))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                    copyToClipboard(context, tr("برومبتات", "Prompts"),
                        buildPromptPack(project))
                    onMessage(tr("نُسخت حزمة البرومبتات كاملة", "The full prompt pack was copied"))
                }, modifier = Modifier.heightIn(min = 52.dp)) {
                Icon(Icons.Default.ContentCopy,
                    contentDescription = tr("نسخ حزمة البرومبتات", "Copy the prompt pack"))
                Spacer(Modifier.width(6.dp)); Text(tr("نسخ الكل", "Copy all"))
            }
            OutlinedButton(onClick = onSavePromptPack,
                modifier = Modifier.heightIn(min = 52.dp)) {
                Text(tr("حفظ الحزمة ملفًا", "Save the pack as a file"))
            }
            SmartImportButton(project, onChange, onMessage,
                label = tr("استيراد ذكي للمقاطع المولّدة", "Smart import of generated clips"))
            OutlinedButton(onClick = { promptsOpen = !promptsOpen },
                modifier = Modifier.heightIn(min = 52.dp)) {
                Text(if (promptsOpen) tr("إخفاء برومبتات المشاهد", "Hide the scene prompts")
                    else tr("برومبتات كل مشهد", "Every scene's prompts"))
            }
        }
        if (promptsOpen) {
            Column(Modifier.heightIn(max = 300.dp)
                .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                project.scenes.forEachIndexed { index, scene ->
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                            .heightIn(min = 48.dp)) {
                        Text("${index + 1}. ${scene.title}",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1)
                        OutlinedButton(onClick = {
                                copyToClipboard(context, tr("برومبت صورة", "Image prompt"),
                                    scene.imagePrompt.ifBlank {
                                        buildImagePrompt(project, scene) })
                                onMessage(tr("نُسخ برومبت صورة المشهد ${index + 1}", "Scene ${index + 1} image prompt copied"))
                            }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("صورة", "Image")) }
                        OutlinedButton(onClick = {
                                copyToClipboard(context, tr("برومبت فيديو", "Video prompt"),
                                    scene.videoPrompt.ifBlank {
                                        buildVideoPrompt(project, scene) })
                                onMessage(tr("نُسخ برومبت فيديو المشهد ${index + 1}", "Scene ${index + 1} video prompt copied"))
                            }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(tr("فيديو", "Video")) }
                    }
                }
                if (project.scenes.isEmpty()) Text(
                    tr("لا مشاهد بعد؛ أضف مشاهد لتظهر برومبتاتها.", "No scenes yet; add scenes to see their prompts."),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun WaveformView(peaks: List<Float>) {
    // 3.0: real peaks rendered as golden cinema bars on an ink bed.
    Box(Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        .background(cinemaBrush())
        .border(1.dp, StudioGold.copy(alpha = 0.45f),
            RoundedCornerShape(16.dp))
        .padding(horizontal = 10.dp, vertical = 8.dp)) {
        Canvas(Modifier.fillMaxWidth().height(64.dp)) {
            if (peaks.isEmpty()) return@Canvas
            val step = size.width / peaks.size
            drawLine(StudioGold.copy(alpha = 0.35f),
                Offset(0f, size.height / 2f),
                Offset(size.width, size.height / 2f), strokeWidth = 1.5f)
            peaks.forEachIndexed { index, peak ->
                val x = index * step + step / 2
                val half = (peak.coerceIn(0.02f, 1f) * size.height / 2)
                drawLine(
                    brush = Brush.verticalGradient(listOf(
                        StudioGoldPale, StudioGold, StudioGoldDeep)),
                    start = Offset(x, size.height / 2 - half),
                    end = Offset(x, size.height / 2 + half),
                    strokeWidth = (step * 0.62f).coerceAtLeast(1.5f),
                    cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
fun AudioMax24Card(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var narrationAnalysis by remember(project.narrationAudioUri) {
        mutableStateOf<AudioAnalysis?>(null) }
    var musicAnalysis by remember(project.musicAudioUri) {
        mutableStateOf<AudioAnalysis?>(null) }
    var analyzing by remember { mutableStateOf("") }

    fun analyze(kind: String) {
        val uri = if (kind == "narration")
            project.narrationAudioUri else project.musicAudioUri
        if (uri.isBlank()) {
            onMessage(tr("أرفق الملف الصوتي أولًا", "Attach the audio file first")); return
        }
        analyzing = kind
        Thread {
            val result = runCatching {
                timed(tr("تحليل الصوت", "Audio analysis")) { analyzeAudioUri(context, uri) }
            }.getOrNull()
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                analyzing = ""
                if (result == null) {
                    onMessage(tr("تعذّر تحليل الملف الصوتي على هذا الهاتف", "This phone could not analyse the audio file"))
                } else if (kind == "narration") {
                    narrationAnalysis = result
                } else {
                    musicAnalysis = result
                }
            }
        }.start()
    }

    var normalizedKeys by remember {
        mutableStateOf<Set<String>>(emptySet()) }

    @Composable
    fun AnalysisBlock(title: String, analysis: AudioAnalysis?,
                      kind: String) {
        if (analysis == null) return
        val normalizeKey = kind + "|" + analysis.peakDb + "|" +
            analysis.durationMs
        WaveformView(analysis.peaks)
        Text(tr("$title: ذروة ", "$title: peak ") +
            "${String.format(Locale.US, "%.1f", analysis.peakDb)} dBFS • " +
            tr("جهارة RMS ", "RMS loudness ") +
            "${String.format(Locale.US, "%.1f", analysis.rmsDb)} dBFS • " +
            tr("تشويش ${analysis.clippingSamples} عينة • ", "clipping on ${analysis.clippingSamples} samples • ") +
            tr("صمت بادئ ${analysis.leadingSilenceMs}ms • ", "leading silence ${analysis.leadingSilenceMs}ms • ") +
            tr("خاتم ${analysis.trailingSilenceMs}ms • ", "trailing ${analysis.trailingSilenceMs}ms • ") +
            tr("مقاطع صمت ${analysis.silenceSegments.size}", "silence segments ${analysis.silenceSegments.size}") +
            if (analysis.sampled) tr(" (تحليل بعينة مختصرة لملف كبير)", " (sampled analysis of a large file)")
            else "",
            style = MaterialTheme.typography.bodySmall)
        // 5.3 DeepAudio: measured level advice over this analysis.
        runCatching { deepenAudioLevelAdvice(analysis) }.getOrNull()
            ?.let { DeepAudioLevelCard(it) }
        if (analysis.silenceSegments.isNotEmpty()) Text(
            tr("مواضع الصمت: ", "Silence positions: ") + analysis.silenceSegments.take(8)
                .joinToString("، ") {
                    "${formatDuration((it.startMs / 1000).toInt())}–" +
                        formatDuration((it.endMs / 1000).toInt()) },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                    normalizedKeys = normalizedKeys + normalizeKey
                    val gain = normalizeGain(analysis.peakDb)
                    onChange(if (kind == "narration")
                        project.copy(narrationVolume =
                            (project.narrationVolume * gain)
                                .coerceIn(0.05f, 1.5f))
                    else project.copy(musicVolume =
                        (project.musicVolume * gain)
                            .coerceIn(0.05f, 1.5f)))
                    onMessage(tr("طُبّق ضبط مستوى $title ",
                        "Level normalisation applied to $title ") +
                        tr("(كسب ×${String.format(Locale.US, "%.2f", gain)}، ",
                            "(gain ×${String.format(Locale.US, "%.2f", gain)}, ") +
                        tr("ذروة مستهدفة ‎-1 dBFS دون تشويش)",
                            "peak target -1 dBFS without clipping)"))
                }, enabled = normalizeKey !in normalizedKeys,
                modifier = Modifier.heightIn(min = 52.dp)) {
                Icon(Icons.Default.GraphicEq,
                    contentDescription = tr("ضبط مستوى الصوت تلقائيًا", "Normalise the level automatically"))
                Spacer(Modifier.width(6.dp))
                Text(if (normalizeKey in normalizedKeys)
                    tr("ضُبط المستوى", "Level normalised") else tr("ضبط المستوى تلقائيًا", "Normalise the level"))
            }
            if (kind == "narration" &&
                (analysis.leadingSilenceMs > 100 ||
                    analysis.trailingSilenceMs > 100)) {
                OutlinedButton(onClick = {
                        val endSec = if (analysis.trailingSilenceMs > 100)
                            (analysis.durationMs -
                                analysis.trailingSilenceMs) / 1000f
                            else 0f
                        onChange(project.copy(
                            narrationTrimStartSec =
                                analysis.leadingSilenceMs / 1000f,
                            narrationTrimEndSec = endSec))
                        onMessage(tr("سيُقصّ صمت بداية ونهاية الراوي ", "The narration's leading and trailing silence will be trimmed ") +
                            tr("عند التصدير", "on export"))
                    }, modifier = Modifier.heightIn(min = 52.dp)) {
                    Text(tr("قصّ صمت البداية والنهاية", "Trim the leading and trailing silence"))
                }
            }
        }
    }

    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.GraphicEq,
                contentDescription = tr("تحليل الصوت الحقيقي", "Real audio analysis"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("تحليل الصوت الحقيقي 2.4", "Real audio analysis 2.4"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        Text(tr("فكّ ترميز فعلي على الهاتف: موجة صوتية وجهارة ", "Real on-phone decoding: waveform, loudness, ") +
            tr("وتشويش ومقاطع صمت، دون أي اتصال.", "clipping and silence segments, with no network."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (analyzing.isNotBlank()) {
            LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(tr("جارٍ تحليل الصوت في الخلفية…", "Analysing the audio in the background…"),
                style = MaterialTheme.typography.bodySmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { analyze("narration") },
                enabled = analyzing.isBlank() &&
                    project.narrationAudioUri.isNotBlank(),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Icon(Icons.Default.RecordVoiceOver,
                    contentDescription = tr("تحليل الراوي", "Analyse the narration"))
                Spacer(Modifier.width(6.dp)); Text(tr("تحليل الراوي", "Analyse the narration"))
            }
            OutlinedButton(onClick = { analyze("music") },
                enabled = analyzing.isBlank() &&
                    project.musicAudioUri.isNotBlank(),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Icon(Icons.Default.LibraryMusic,
                    contentDescription = tr("تحليل الموسيقى", "Analyse the music"))
                Spacer(Modifier.width(6.dp)); Text(tr("تحليل الموسيقى", "Analyse the music"))
            }
        }
        AnalysisBlock(tr("الراوي", "Narration"), narrationAnalysis, "narration")
        AnalysisBlock(tr("الموسيقى", "Music"), musicAnalysis, "music")
        if (project.narrationTrimStartSec > 0f ||
            project.narrationTrimEndSec > 0f) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("قصّ صمت الراوي مفعّل: من ",
                        "Narration silence trim is on: from ") +
                    tr("${String.format(Locale.US, "%.1f", project.narrationTrimStartSec)}ث",
                        "${String.format(Locale.US, "%.1f", project.narrationTrimStartSec)}s") +
                    if (project.narrationTrimEndSec > 0f)
                        tr(" إلى ${String.format(Locale.US, "%.1f", project.narrationTrimEndSec)}ث",
                            " to ${String.format(Locale.US, "%.1f", project.narrationTrimEndSec)}s")
                    else "",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = {
                        onChange(project.copy(
                            narrationTrimStartSec = 0f,
                            narrationTrimEndSec = 0f))
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("إلغاء القصّ", "Cancel the trim")) }
            }
        }
        Text(tr("عمق خفض الموسيقى عند الراوي: ", "Music ducking depth under narration: ") +
            tr("${project.duckingLevelPercent}٪ (Sidechain حقيقي أثناء الكلام فقط)", "${project.duckingLevelPercent}% (real sidechain, only while speaking)"),
            style = MaterialTheme.typography.bodySmall)
        GoldSlider(value = project.duckingLevelPercent / 100f,
            onValueChange = { onChange(project.copy(
                duckingLevelPercent = (it * 100).toInt()
                    .coerceIn(0, 100))) },
            valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
        ChoiceRow(tr("منحنى التلاشي", "Fade curve"),
            listOf("smooth" to tr("ناعم", "Smooth"), "linear" to tr("خطي", "Linear")),
            project.fadeCurve) { onChange(project.copy(fadeCurve = it)) }
        ChoiceRow(tr("معدل بت الصوت AAC", "AAC audio bitrate"),
            listOf("96" to "96 kbps", "128" to "128 kbps",
                "192" to "192 kbps", "256" to "256 kbps"),
            project.audioBitrateKbps.toString()) {
                onChange(project.copy(
                    audioBitrateKbps = it.toIntOrNull() ?: 128)) }
        Text(tr("معدل العينة والقنوات يتبعان ملف المصدر؛ ", "The sample rate and channels follow the source file; ") +
            tr("قد يتجاهل المرمّز معدل البت المطلوب لتحسين الجودة.", "the encoder may ignore the requested bitrate to improve quality."),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(10.dp))
    AudioPreview24Card(project, onMessage)
    Spacer(Modifier.height(10.dp))
    VoiceRecorder24Card(project, onChange, onMessage)
}

@Composable
private fun AudioPreview24Card(
    project: VideoProject, onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var source by remember { mutableStateOf("") }
    var playing by remember { mutableStateOf(false) }
    var positionMs by remember { mutableStateOf(0) }
    var durationMs by remember { mutableStateOf(0) }
    var loop by remember { mutableStateOf(false) }
    var speed by remember { mutableStateOf(1f) }

    DisposableEffect(Unit) {
        onDispose { runCatching { player?.release() }; player = null }
    }
    LaunchedEffect(playing, source) {
        while (playing) {
            positionMs = runCatching {
                player?.currentPosition ?: 0 }.getOrDefault(0)
            delay(250)
        }
    }
    fun load(kind: String, keepPosition: Boolean) {
        val uri = if (kind == "narration")
            project.narrationAudioUri else project.musicAudioUri
        if (uri.isBlank()) {
            onMessage(tr("أرفق الملف الصوتي أولًا", "Attach the audio file first")); return
        }
        val resumeAt = if (keepPosition) positionMs else 0
        val ok = runCatching {
            val p = player ?: MediaPlayer().also { player = it }
            p.reset()
            p.setDataSource(context, Uri.parse(uri))
            p.isLooping = loop
            p.setOnCompletionListener {
                if (!loop) { playing = false; positionMs = 0 } }
            p.prepare()
            durationMs = p.duration.coerceAtLeast(0)
            if (resumeAt > 0) p.seekTo(resumeAt)
            p.playbackParams = PlaybackParams().setSpeed(speed)
            p.start()
        }.isSuccess
        if (ok) { source = kind; playing = true }
        else onMessage(tr("تعذّر تشغيل المعاينة الصوتية", "The audio preview could not play"))
    }
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.PlayArrow,
                contentDescription = tr("معاينة صوت متقدمة", "Advanced audio preview"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("معاينة متقدمة: تقديم وسرعة وتكرار ومقارنة A/B", "Advanced preview: seek, speed, loop and A/B comparison"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                    if (source == "narration" && playing) {
                        runCatching { player?.pause() }; playing = false
                    } else if (source == "narration") {
                        runCatching { player?.start() }; playing = true
                    } else load("narration", keepPosition = false)
                }, enabled = project.narrationAudioUri.isNotBlank(),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Icon(if (source == "narration" && playing)
                        Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = tr("تشغيل الراوي", "Play the narration"))
                Spacer(Modifier.width(6.dp)); Text(tr("أ: الراوي", "A: narration"))
            }
            OutlinedButton(onClick = {
                    if (source == "music" && playing) {
                        runCatching { player?.pause() }; playing = false
                    } else if (source == "music") {
                        runCatching { player?.start() }; playing = true
                    } else load("music", keepPosition = false)
                }, enabled = project.musicAudioUri.isNotBlank(),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)) {
                Icon(if (source == "music" && playing)
                        Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = tr("تشغيل الموسيقى", "Play the music"))
                Spacer(Modifier.width(6.dp)); Text(tr("ب: الموسيقى", "B: music"))
            }
        }
        if (source.isNotBlank()) {
            Text("${formatDuration(positionMs / 1000)} / " +
                formatDuration(durationMs / 1000),
                style = MaterialTheme.typography.bodySmall)
            GoldSlider(
                value = if (durationMs > 0)
                    positionMs.toFloat() / durationMs else 0f,
                onValueChange = { fraction ->
                    val target = (fraction * durationMs).toInt()
                    positionMs = target
                    runCatching { player?.seekTo(target) }
                },
                valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75f, 1f, 1.25f).forEach { option ->
                    OutlinedButton(onClick = {
                            speed = option
                            runCatching {
                                player?.playbackParams =
                                    PlaybackParams().setSpeed(option) }
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text((if (speed == option) "✓ " else "") +
                            "${option}×")
                    }
                }
                OutlinedButton(onClick = {
                        loop = !loop
                        runCatching { player?.isLooping = loop }
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (loop) tr("✓ التكرار مفعّل", "✓ Loop on") else tr("التكرار", "Loop"))
                }
                OutlinedButton(onClick = {
                        // A/B at the same position.
                        load(if (source == "narration")
                            "music" else "narration", keepPosition = true)
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("تبديل A/B بنفس الموضع", "Switch A/B at the same position"))
                }
            }
        }
    }
}

@Composable
private fun VoiceRecorder24Card(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var recording by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var level by remember { mutableStateOf(0f) }
    var elapsedSec by remember { mutableStateOf(0) }
    val prompterScroll = rememberScrollState()

    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder?.release() }
            recorder = null
        }
    }
    LaunchedEffect(recording, paused) {
        while (recording && !paused) {
            level = runCatching {
                (recorder?.maxAmplitude ?: 0) / 32767f
            }.getOrDefault(0f).coerceIn(0f, 1f)
            delay(120)
        }
        if (!recording) level = 0f
    }
    LaunchedEffect(recording, paused) {
        while (recording && !paused) {
            delay(1000)
            elapsedSec++
            val max = prompterScroll.maxValue
            if (max > 0) {
                val target = min(max,
                    prompterScroll.value + max / 60 + 1)
                runCatching { prompterScroll.animateScrollTo(target) }
            }
        }
    }
    fun startRecording() {
        val dir = File(context.filesDir, "recordings").apply { mkdirs() }
        val file = File(dir,
            "voice_${System.currentTimeMillis()}.m4a")
        val created = runCatching {
            @Suppress("DEPRECATION")
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                MediaRecorder(context) else MediaRecorder()
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioEncodingBitRate(128_000)
            rec.setAudioSamplingRate(44_100)
            rec.setAudioChannels(1)
            rec.setOutputFile(file.absolutePath)
            try { rec.prepare(); rec.start() } catch (e: Exception) {
                runCatching { rec.release() }; throw e }
            rec
        }.getOrNull()
        if (created == null) {
            onMessage(tr("تعذّر بدء التسجيل؛ تحقق من إذن الميكروفون", "Recording could not start; check the microphone permission"))
            return
        }
        recorder = created
        recordingFile = file
        recording = true
        paused = false
        elapsedSec = 0
        onMessage(tr("بدأ تسجيل التعليق الصوتي", "Narration recording started"))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startRecording()
        else onMessage(tr("لم يُمنح إذن الميكروفون؛ التسجيل يحتاجه", "The microphone permission was not granted; recording needs it"))
    }
    fun stopRecording() {
        val file = recordingFile
        val ok = runCatching { recorder?.stop() }.isSuccess
        runCatching { recorder?.release() }
        recorder = null
        recording = false
        paused = false
        if (ok && file != null && file.exists() && file.length() > 0) {
            onChange(project.copy(
                narrationAudioUri = Uri.fromFile(file).toString()))
            onMessage(tr("حُفظ التسجيل وأُرفق تعليقًا صوتيًا للمشروع", "The recording was saved and attached as the project narration"))
        } else {
            file?.delete()
            onMessage(tr("التسجيل قصير جدًا أو تعذّر حفظه؛ جرّب مجددًا", "The recording is too short or could not be saved; try again"))
        }
    }
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Mic,
                contentDescription = tr("تسجيل التعليق الصوتي", "Record the narration"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("تسجيل التعليق داخل التطبيق", "Record the narration inside the app"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium)
        }
        Text(tr("سجّل بصوتك مع ملقّن يمرّر نص التعليق، ", "Record your voice with a teleprompter scrolling the script, ") +
            tr("ويُحفظ التسجيل على هاتفك ويُرفق مباشرة.", "and the take is saved to your phone and attached directly."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (project.narration.isNotBlank()) {
            Box(Modifier.fillMaxWidth().heightIn(max = 150.dp)
                .verticalScroll(prompterScroll)
                .padding(8.dp)) {
                Text(project.narration,
                    style = MaterialTheme.typography.titleMedium)
            }
        }
        if (recording) {
            Text(tr("● جارٍ التسجيل ${formatDuration(elapsedSec)}", "● Recording ${formatDuration(elapsedSec)}") +
                if (paused) tr(" (موقوف مؤقتًا)", " (paused)") else "",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error)
            LinearProgressIndicator(progress = { level },
                modifier = Modifier.fillMaxWidth().height(10.dp),
                color = MaterialTheme.colorScheme.primary)
            Text(tr("مستوى الميكروفون", "Microphone level"),
                style = MaterialTheme.typography.labelSmall)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!recording) {
                Button(onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                        if (granted) startRecording()
                        else permissionLauncher.safeLaunch(
                            Manifest.permission.RECORD_AUDIO)
                    }, modifier = Modifier.weight(1f)
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Default.Mic,
                        contentDescription = tr("بدء التسجيل", "Start recording"))
                    Spacer(Modifier.width(6.dp)); Text(tr("بدء التسجيل", "Start recording"))
                }
            } else {
                OutlinedButton(onClick = {
                        if (paused) {
                            runCatching { recorder?.resume() }
                            paused = false
                        } else {
                            runCatching { recorder?.pause() }
                            paused = true
                        }
                    }, modifier = Modifier.weight(1f)
                        .heightIn(min = 52.dp)) {
                    Icon(if (paused) Icons.Default.PlayArrow
                        else Icons.Default.Pause,
                        contentDescription = tr("إيقاف مؤقت أو استئناف", "Pause or resume"))
                    Spacer(Modifier.width(6.dp))
                    Text(if (paused) tr("استئناف", "Resume") else tr("إيقاف مؤقت", "Pause"))
                }
                Button(onClick = { stopRecording() },
                    modifier = Modifier.weight(1f)
                        .heightIn(min = 52.dp),
                    shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Default.Stop,
                        contentDescription = tr("إنهاء التسجيل وحفظه", "Finish and save the recording"))
                    Spacer(Modifier.width(6.dp)); Text(tr("إنهاء وحفظ", "Finish and save"))
                }
            }
        }
        if (!recording && project.narrationAudioUri
                .startsWith("file:")) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.CheckCircle,
                    contentDescription = tr("تسجيل مرفق", "Recorded take attached"),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp))
                Text(tr("التعليق الحالي تسجيل من داخل التطبيق", "The current narration was recorded inside the app"),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        if (recording) Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Warning,
                contentDescription = tr("تنبيه التسجيل", "Recording notice"),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp))
            Text(tr("ابقَ داخل التطبيق أثناء التسجيل", "Stay inside the app while recording"),
                style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.height(2.dp))
        Text(tr("جودة التسجيل: AAC ‏128 kbps • ‏44.1 kHz • أحادي", "Recording quality: AAC 128 kbps • 44.1 kHz • mono"),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
