package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// 3.2 — professional performance + compatibility.
//
// Goal: the app never hangs, on weak and strong phones alike. Heavy work
// (file IO, JSON, bitmap decode, waveform analysis, media probing, export)
// already runs off the main thread (single writer executor, analysis pool,
// ExportService); 3.2 adds: a device capability profile that auto-tunes
// defaults for weak phones (user can override), single-pass fast text
// processing with honest caps, chunking helpers for huge projects, pure
// API-guard decisions (unit-tested), and a real measured timing log shown
// in Settings. Fully local, no new dependencies, no format change.
// ---------------------------------------------------------------------------

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

// ---------------------------------------------------------------------------
// Measured timing log (real ms, capped, thread-safe)
// ---------------------------------------------------------------------------

data class PerfEntry(val label: String, val ms: Long, val atMs: Long)

object PerfLog {
    private const val MAX_ENTRIES = 50
    private val entries = ArrayDeque<PerfEntry>()

    @Synchronized
    fun record(label: String, ms: Long, atMs: Long = System.currentTimeMillis()) {
        entries.addLast(PerfEntry(label, ms.coerceAtLeast(0), atMs))
        while (entries.size > MAX_ENTRIES) entries.removeFirst()
    }

    @Synchronized
    fun snapshot(): List<PerfEntry> = entries.toList().asReversed()

    @Synchronized
    fun clear() = entries.clear()
}

/** Run [block], record its real duration under [label], return its value. */
inline fun <T> timed(label: String, block: () -> T): T {
    val start = System.nanoTime()
    try {
        return block()
    } finally {
        PerfLog.record(label, (System.nanoTime() - start) / 1_000_000)
    }
}

fun formatPerfMs(ms: Long): String = when {
    ms < 1000 -> "$ms مللي ثانية"
    ms < 60_000 -> String.format(Locale.US, "%.1f ثانية", ms / 1000.0)
    else -> "${ms / 60_000} دقيقة ${(ms % 60_000) / 1000} ثانية"
}

// ---------------------------------------------------------------------------
// Device capability profile -> auto-tuned defaults (user override wins)
// ---------------------------------------------------------------------------

enum class DeviceTier { WEAK, MEDIUM, STRONG }

data class DeviceProfile(
    val tier: DeviceTier,
    val totalRamMb: Long,
    val isLowRam: Boolean,
    val cores: Int,
    val sdkInt: Int,
    val recommendedResolution: String,
    val recommendedFps: Int,
    val recommendedRenderMode: String,
    val waveformSampleStep: Int,
    val thumbnailMaxPx: Int
) {
    val tierLabel: String get() = when (tier) {
        DeviceTier.WEAK -> "هاتف اقتصادي — إعدادات خفيفة تلقائيًا"
        DeviceTier.MEDIUM -> "هاتف متوسط — إعدادات متوازنة"
        DeviceTier.STRONG -> "هاتف قوي — أقصى جودة متاحة"
    }
}

/** Pure classification (unit-tested). RAM is the dominant signal. */
fun classifyDevice(totalRamMb: Long, isLowRam: Boolean, cores: Int,
                   sdkInt: Int): DeviceProfile {
    val tier = when {
        isLowRam || totalRamMb in 1..3072 || cores in 1..4 -> DeviceTier.WEAK
        totalRamMb in 3073..6144 -> DeviceTier.MEDIUM
        totalRamMb > 6144 -> DeviceTier.STRONG
        else -> DeviceTier.MEDIUM // unknown RAM: safe middle
    }
    return when (tier) {
        DeviceTier.WEAK -> DeviceProfile(tier, totalRamMb, isLowRam, cores,
            sdkInt, "720", 24, "fast", waveformSampleStep = 8,
            thumbnailMaxPx = 96)
        DeviceTier.MEDIUM -> DeviceProfile(tier, totalRamMb, isLowRam, cores,
            sdkInt, "1080", 30, "balanced", waveformSampleStep = 4,
            thumbnailMaxPx = 128)
        DeviceTier.STRONG -> DeviceProfile(tier, totalRamMb, isLowRam, cores,
            sdkInt, "1080", 30, "max", waveformSampleStep = 2,
            thumbnailMaxPx = 160)
    }
}

/** Read the real device profile (ActivityManager, documented API). */
fun readDeviceProfile(context: Context): DeviceProfile {
    var totalMb = 0L
    var lowRam = false
    runCatching {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE)
            as? ActivityManager
        if (am != null) {
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            totalMb = info.totalMem / (1024 * 1024)
            lowRam = am.isLowRamDevice
        }
    }
    val cores = runCatching { Runtime.getRuntime().availableProcessors() }
        .getOrDefault(0)
    return classifyDevice(totalMb, lowRam, cores, Build.VERSION.SDK_INT)
}

/**
 * Apply device-tuned defaults to a NEW project only when the user has not
 * explicitly chosen otherwise in Settings. [userChose] = the user touched
 * production defaults; their choice always wins.
 */
fun tuneProjectForDevice(project: VideoProject, profile: DeviceProfile,
                         userChose: Boolean): VideoProject =
    if (userChose) project else project.copy(
        resolution = profile.recommendedResolution,
        fps = profile.recommendedFps,
        renderMode = profile.recommendedRenderMode)

// ---------------------------------------------------------------------------
// Fast single-pass text processing with honest caps
// ---------------------------------------------------------------------------

const val MAX_TEXT_CHARS = 200_000
const val MAX_CUES = 5_000
const val MAX_SCENES_SOFT = 1_000

data class CappedText(val text: String, val truncated: Boolean,
                      val originalChars: Int)

fun capText(text: String, maxChars: Int = MAX_TEXT_CHARS): CappedText =
    if (text.length <= maxChars) CappedText(text, false, text.length)
    else CappedText(text.substring(0, maxChars), true, text.length)

/** Single-pass sentence split (no regex backtracking on huge narration). */
fun splitSentencesFast(text: String): List<String> {
    val out = ArrayList<String>()
    val sb = StringBuilder()
    for (ch in text) {
        if (ch == '\n' || ch == '\r') {
            if (sb.isNotEmpty() && sb.last() != ' ') sb.append(' ')
            continue
        }
        sb.append(ch)
        if (ch == '.' || ch == '!' || ch == '؟' || ch == '?' || ch == '؛') {
            val s = sb.toString().trim()
            if (s.isNotEmpty()) out += s
            sb.setLength(0)
            if (out.size >= MAX_CUES) break
        }
    }
    val tail = sb.toString().trim()
    if (tail.isNotEmpty() && out.size < MAX_CUES) out += tail
    return out
}

/** Single-pass word count (no split allocations). */
fun countWordsFast(text: String): Int {
    var count = 0
    var inWord = false
    for (ch in text) {
        if (ch.isWhitespace()) inWord = false
        else if (!inWord) { inWord = true; count++ }
    }
    return count
}

/** Single-pass counted replace via StringBuilder (large-text safe). */
fun replaceCountedFast(text: String, from: String, to: String):
        Pair<String, Int> {
    if (from.isEmpty() || text.isEmpty()) return text to 0
    val sb = StringBuilder(text.length)
    var count = 0
    var i = 0
    while (i < text.length) {
        if (text.startsWith(from, i)) {
            sb.append(to); count++; i += from.length
        } else {
            sb.append(text[i]); i++
        }
    }
    return sb.toString() to count
}

// ---------------------------------------------------------------------------
// Chunking for huge projects (watchdog-friendly batches)
// ---------------------------------------------------------------------------

fun chunkRanges(size: Int, chunkSize: Int): List<IntRange> {
    if (size <= 0 || chunkSize <= 0) return emptyList()
    val out = ArrayList<IntRange>()
    var start = 0
    while (start < size) {
        val end = minOf(size - 1, start + chunkSize - 1)
        out += start..end
        start = end + 1
    }
    return out
}

fun needsChunking(itemCount: Int, threshold: Int = 200): Boolean =
    itemCount > threshold

/** Bounded parallelism: never more workers than cores, never more than 4. */
fun boundedWorkers(cores: Int, requested: Int): Int =
    requested.coerceIn(1, 4).coerceAtMost(maxOf(1, cores))

/** Adaptive waveform sampling: longer file / weaker phone -> bigger step. */
fun adaptiveWaveformStep(durationSec: Int, profile: DeviceProfile): Int {
    val base = profile.waveformSampleStep
    return when {
        durationSec > 1800 -> base * 4
        durationSec > 600 -> base * 2
        else -> base
    }
}

// ---------------------------------------------------------------------------
// Pure API-guard decisions (unit-tested; call sites use these)
// ---------------------------------------------------------------------------

/** Foreground-service type name for the export service per Android version. */
fun fgsTypeForSdk(sdkInt: Int): String = when {
    sdkInt >= 35 -> "mediaProcessing"
    sdkInt >= 29 -> "dataSync"
    else -> "none"
}

fun mediaStoreRelativePathSupported(sdkInt: Int): Boolean = sdkInt >= 29
fun notificationsPermissionNeeded(sdkInt: Int): Boolean = sdkInt >= 33
fun hardwareAcceleratedFlagSupported(sdkInt: Int): Boolean = sdkInt >= 29
fun mediaRecorderContextSupported(sdkInt: Int): Boolean = sdkInt >= 31
fun playbackParamsSupported(sdkInt: Int): Boolean = sdkInt >= 23

/** Honest compatibility line for Settings/README. */
fun compatibilitySummary(sdkInt: Int): String =
    "يعمل على أندرويد 8.0 فأحدث (API 26+)؛ جهازك الآن API $sdkInt. " +
        "الهواتف الأقدم من 2017 غير مدعومة لأن محرك الإنتاج " +
        "وخدمة التصدير الأمامية يتطلبان هذا الحد."

// ---------------------------------------------------------------------------
// Settings card: device profile + measured timings (real values only)
// ---------------------------------------------------------------------------

@Composable
fun PerformanceSettingsCard() {
    val context = LocalContext.current
    val profile = remember { readDeviceProfile(context) }
    val timings = remember { PerfLog.snapshot() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Speed, contentDescription = "الأداء والتوافق",
                tint = MaterialTheme.colorScheme.primary)
            Text("الأداء والتوافق مع هاتفك",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall)
        }
        Text(profile.tierLabel,
            style = MaterialTheme.typography.bodySmall)
        Text("الذاكرة: ${profile.totalRamMb}MB · الأنوية: ${profile.cores} · " +
            "أندرويد API ${profile.sdkInt}" +
            if (profile.isLowRam) " · جهاز منخفض الذاكرة" else "",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("المُوصى به لهاتفك: ${profile.recommendedResolution}p · " +
            "${profile.recommendedFps} إطارًا · وضع ${profile.recommendedRenderMode} " +
            "(توصية فقط؛ افتراضيات الإنتاج في الإعدادات هي التي تُطبَّق على المشاريع الجديدة)",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(compatibilitySummary(profile.sdkInt),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider()
        Text("أزمنة مقاسة فعليًا على هاتفك",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodySmall)
        if (timings.isEmpty()) {
            Text("لا قياسات بعد؛ صدّر فيديو أو حلّل صوتًا وستظهر هنا.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            timings.take(8).forEach { entry ->
                Row(modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(entry.label,
                        style = MaterialTheme.typography.labelSmall)
                    Text(formatPerfMs(entry.ms),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
