package com.arabicvideostudio.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// ---------------------------------------------------------------------------
// 3.6 smart import + on-device clip quality + per-scene regenerate.
// Pure logic first (unit-tested on synthetic data), then Android probing
// (MediaMetadataRetriever, background thread, bounded frame samples) and UI.
// Fully local: no network, no new permission. Honest limits: frame sampling
// is an estimate (<=8 downscaled frames); a very slow pan can look frozen
// and a fade-to-black can look black. Thresholds are documented below and
// shown in the details dialog; the user always decides.
// ---------------------------------------------------------------------------

// --- Smart import matching -------------------------------------------------

const val IMPORT_NEW_SCENE = -1
const val IMPORT_SKIP = -2

data class ImportClipCandidate(
    val uri: String, val displayName: String,
    val durationMs: Long? = null
)

data class ImportMatch(
    val clipIndex: Int, val sceneIndex: Int,
    val confidence: Int, val reason: String
)

/** Arabic-Indic (٠-٩) and Eastern Arabic (۰-۹) digits -> ASCII digits. */
fun normalizeDigits(text: String): String = buildString {
    text.forEach { c ->
        append(when (c) {
            in '٠'..'٩' -> '0' + (c - '٠')
            in '۰'..'۹' -> '0' + (c - '۰')
            else -> c
        })
    }
}

/**
 * Scene number named in a clip filename, 1-based, or null.
 * Recognises scene_03 / scene-3 / SH03 / shot 12 / مشهد3 / لقطة_٧ and a
 * bare numbered name like 03.mp4 or clip_03.mp4. A trailing unit such as
 * 720p or 10s is not a scene number.
 */
fun sceneNumberFromFilename(name: String): Int? {
    val base = normalizeDigits(name).substringBeforeLast('.')
    val named = Regex(
        "(?i)(?:^|[^a-z0-9])(?:scene|shot|sc|sh)[\\s_\\-.#]*0*(\\d{1,3})(?!\\d)")
        .find(base)
    if (named != null) return named.groupValues[1].toIntOrNull()
    val arabic = Regex("(?:مشهد|لقطة)[\\s_\\-.#]*0*(\\d{1,3})(?!\\d)")
        .find(base)
    if (arabic != null) return arabic.groupValues[1].toIntOrNull()
    val bare = Regex("(?:^|[_\\-. ])0*(\\d{1,3})(?:[_\\-. ]|$)")
        .find(base)
    return bare?.groupValues?.get(1)?.toIntOrNull()
}

/** Scenes still waiting for a clip, most urgent state first, then order.
 *  Approved scenes are never auto-targeted. */
fun pendingImportSceneIndices(scenes: List<Scene>): List<Int> {
    val priority = listOf("awaiting", "redo", "prompt_ready", "idea",
        "imported", "checked")
    return priority.flatMap { state ->
        scenes.indices.filter { effectiveGenState(scenes[it]) == state } }
}

/**
 * Propose a scene for every imported clip: filename number first
 * (confidence 95), then closest duration within 35% (greedy best pairs),
 * then remaining clips in order to remaining pending scenes. Clips left
 * over become new scenes. The user reviews/edits before anything applies.
 */
fun proposeImportMatches(
    scenes: List<Scene>, clips: List<ImportClipCandidate>
): List<ImportMatch> {
    val targets = pendingImportSceneIndices(scenes).toMutableList()
    val result = arrayOfNulls<ImportMatch>(clips.size)
    // 1) Filename numbers.
    clips.forEachIndexed { i, clip ->
        val number = sceneNumberFromFilename(clip.displayName)
        val sceneIndex = number?.minus(1)
        if (sceneIndex != null && sceneIndex in targets) {
            result[i] = ImportMatch(i, sceneIndex, 95, "رقم المشهد في اسم الملف")
            targets.remove(sceneIndex)
        }
    }
    // 2) Duration closeness, best pairs first.
    val pairs = mutableListOf<Triple<Double, Int, Int>>()
    clips.forEachIndexed { i, clip ->
        if (result[i] != null) return@forEachIndexed
        val clipSec = (clip.durationMs ?: return@forEachIndexed) / 1000.0
        if (clipSec <= 0) return@forEachIndexed
        targets.forEach { sceneIndex ->
            val want = effectiveGenDurationSec(scenes[sceneIndex])
                .coerceAtLeast(1).toDouble()
            val diff = abs(clipSec - want) / want
            if (diff <= 0.35) pairs += Triple(diff, i, sceneIndex)
        }
    }
    pairs.sortedBy { it.first }.forEach { (diff, i, sceneIndex) ->
        if (result[i] == null && sceneIndex in targets) {
            result[i] = ImportMatch(i, sceneIndex,
                (85 - (diff * 100).toInt()).coerceIn(55, 85),
                "مدة المقطع قريبة من مدة المشهد")
            targets.remove(sceneIndex)
        }
    }
    // 3) Order for the rest; extras become new scenes.
    clips.forEachIndexed { i, _ ->
        if (result[i] == null) {
            val sceneIndex = targets.firstOrNull()
            result[i] = if (sceneIndex != null) {
                targets.remove(sceneIndex)
                ImportMatch(i, sceneIndex, 50, "بالترتيب بين المشاهد المعلّقة")
            } else ImportMatch(i, IMPORT_NEW_SCENE, 40,
                "لا مشهد معلّق متبقٍّ — مشهد جديد")
        }
    }
    return result.filterNotNull()
}

/** Next manual assignment when cycling: scenes, then new, then skip. */
fun nextImportAssignment(current: Int, sceneCount: Int): Int = when {
    current == IMPORT_SKIP -> if (sceneCount > 0) 0 else IMPORT_NEW_SCENE
    current == IMPORT_NEW_SCENE -> IMPORT_SKIP
    current + 1 < sceneCount -> current + 1
    else -> IMPORT_NEW_SCENE
}

fun importAssignmentLabel(assignment: Int, scenes: List<Scene>): String =
    when {
        assignment == IMPORT_SKIP -> tr("تخطي هذا المقطع", "Skip this clip")
        assignment == IMPORT_NEW_SCENE -> tr("مشهد جديد في النهاية", "A new scene at the end")
        assignment in scenes.indices ->
            tr("المشهد ${assignment + 1}: ${scenes[assignment].title}", "Scene ${assignment + 1}: ${scenes[assignment].title}")
        else -> tr("مشهد جديد في النهاية", "A new scene at the end")
    }

/**
 * Apply reviewed assignments. A replaced clip is kept in the scene's
 * history; the scene becomes «مقطع مستورد» awaiting quality check and any
 * regenerate reason is cleared. Returns scenes + applied clip count.
 */
fun applyImportMatches(
    scenes: List<Scene>, clips: List<ImportClipCandidate>,
    assignments: List<Int>, nowMs: Long = System.currentTimeMillis()
): Pair<List<Scene>, Int> {
    val updated = scenes.toMutableList()
    var applied = 0
    clips.forEachIndexed { i, clip ->
        when (val target = assignments.getOrNull(i) ?: IMPORT_SKIP) {
            IMPORT_SKIP -> Unit
            IMPORT_NEW_SCENE -> {
                // 4.3: new scene inherits the clip's measured duration.
                val clipSec = ((clip.durationMs ?: 0L) + 500L) / 1000L
                updated += Scene(title = tr("مشهد ${updated.size + 1}", "Scene ${updated.size + 1}"),
                    duration = if (clipSec > 0)
                        clipSec.toInt().coerceIn(1, 600) else 8,
                    videoUri = clip.uri, preferredMedia = "video",
                    genState = "imported", status = genStateLabel("imported"))
                applied++
            }
            else -> if (target in updated.indices) {
                updated[target] = sceneWithImportedClip(
                    updated[target], clip.uri, nowMs)
                applied++
            }
        }
    }
    return updated to applied
}

// --- Clip history + regenerate ---------------------------------------------

data class ClipHistoryEntry(
    val uri: String, val atMs: Long, val qualitySummary: String = ""
)

const val MAX_CLIP_HISTORY = 10

fun parseClipHistory(json: String): List<ClipHistoryEntry> = try {
    val arr = JSONArray(json.ifBlank { "[]" })
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val uri = o.optString("uri")
        if (uri.isBlank()) null else ClipHistoryEntry(uri,
            o.optLong("atMs"), o.optString("quality"))
    }.take(MAX_CLIP_HISTORY)
} catch (_: Exception) {
    emptyList()
}

fun clipHistoryToJson(entries: List<ClipHistoryEntry>): String {
    val arr = JSONArray()
    entries.take(MAX_CLIP_HISTORY).forEach { e ->
        arr.put(JSONObject().put("uri", e.uri).put("atMs", e.atMs)
            .put("quality", e.qualitySummary))
    }
    return arr.toString()
}

fun sceneClipHistory(scene: Scene): List<ClipHistoryEntry> =
    parseClipHistory(scene.clipHistoryJson)

/** Scene with [uri] as its clip; the previous different clip is pushed to
 *  history (uri + time + quality summary) and stale quality is cleared. */
fun sceneWithImportedClip(
    scene: Scene, uri: String, nowMs: Long = System.currentTimeMillis()
): Scene {
    val history = if (scene.videoUri.isNotBlank() &&
        scene.videoUri != uri) {
        listOf(ClipHistoryEntry(scene.videoUri, nowMs,
            sceneClipQuality(scene)?.let { clipQualitySummary(it) } ?: "")) +
            sceneClipHistory(scene)
    } else sceneClipHistory(scene)
    return scene.copy(videoUri = uri, preferredMedia = "video",
        genState = "imported", status = genStateLabel("imported"),
        clipQualityJson = "", regenReason = "", regenReasonKind = "",
        clipHistoryJson = clipHistoryToJson(history))
}

/** Swap the current clip with a history entry (current goes to history). */
fun restoreHistoryClip(
    scene: Scene, entry: ClipHistoryEntry,
    nowMs: Long = System.currentTimeMillis()
): Scene {
    val rest = sceneClipHistory(scene).filterNot {
        it.uri == entry.uri && it.atMs == entry.atMs }
    val withCurrent = if (scene.videoUri.isNotBlank() &&
        scene.videoUri != entry.uri) {
        listOf(ClipHistoryEntry(scene.videoUri, nowMs,
            sceneClipQuality(scene)?.let { clipQualitySummary(it) } ?: "")) +
            rest
    } else rest
    return scene.copy(videoUri = entry.uri, preferredMedia = "video",
        genState = "imported", status = genStateLabel("imported"),
        clipQualityJson = "",
        clipHistoryJson = clipHistoryToJson(withCurrent))
}

val regenReasonKinds: List<Pair<String, String>> = listOf(
    "quality" to "جودة ضعيفة",
    "manual" to "يدوي",
    "other" to "سبب آخر"
)

/** English label per reason id; the ids stay the stored keys. */
private val regenReasonLabelsEn: Map<String, String> = mapOf(
    "quality" to "weak quality",
    "manual" to "manual",
    "other" to "another reason"
)

fun regenReasonKindLabel(kind: String): String {
    val arabic = regenReasonKinds.firstOrNull { it.first == kind }?.second ?: "يدوي"
    return tr(arabic, regenReasonLabelsEn[kind] ?: "manual")
}

/** Mark one scene as needing regeneration, keeping its clip and history. */
fun markSceneNeedsRegen(scene: Scene, kind: String, reason: String): Scene =
    scene.copy(genState = "redo", status = genStateLabel("redo"),
        regenReasonKind = if (regenReasonKinds.any { it.first == kind })
            kind else "manual",
        regenReason = reason.trim())

fun regenReasonText(scene: Scene): String =
    if (scene.regenReasonKind.isBlank() && scene.regenReason.isBlank()) ""
    else regenReasonKindLabel(scene.regenReasonKind) +
        if (scene.regenReason.isNotBlank()) ": ${scene.regenReason}" else ""

// --- Clip quality (pure evaluation) ----------------------------------------

data class ClipQuality(
    val verdict: String, // good | warn | poor
    val uri: String,
    val checkedAtMs: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val fps: Float,
    val bitrate: Int,
    val motionScore: Float,
    val blackRatio: Float,
    val frozenRatio: Float,
    val sampledFrames: Int,
    val issues: List<String>
)

fun clipQualityLabel(verdict: String): String = when (verdict) {
    "good" -> tr("جيد", "Good")
    "warn" -> tr("تحذير", "Warning")
    "poor" -> tr("ضعيف", "Poor")
    else -> tr("غير مفحوص", "Not checked")
}

fun clipQualitySummary(q: ClipQuality): String {
    val parts = mutableListOf(clipQualityLabel(q.verdict))
    if (q.durationMs > 0) parts +=
        String.format(Locale.US, "%.1fث", q.durationMs / 1000.0)
    if (q.width > 0 && q.height > 0) parts += "${q.width}×${q.height}"
    if (q.fps > 0) parts +=
        String.format(Locale.US, "%.0f إطار/ث", q.fps)
    if (q.bitrate > 0) parts +=
        String.format(Locale.US, "%.1f Mbps", q.bitrate / 1_000_000.0)
    if (q.sampledFrames > 0) parts +=
        String.format(Locale.US, "حركة %.1f", q.motionScore)
    return parts.joinToString(" — ")
}

fun clipQualityToJson(q: ClipQuality): String = JSONObject()
    .put("verdict", q.verdict).put("uri", q.uri)
    .put("checkedAtMs", q.checkedAtMs).put("durationMs", q.durationMs)
    .put("width", q.width).put("height", q.height)
    .put("fps", q.fps.toDouble()).put("bitrate", q.bitrate)
    .put("motionScore", q.motionScore.toDouble())
    .put("blackRatio", q.blackRatio.toDouble())
    .put("frozenRatio", q.frozenRatio.toDouble())
    .put("sampledFrames", q.sampledFrames)
    .put("issues", JSONArray(q.issues)).toString()

fun parseClipQuality(json: String): ClipQuality? = try {
    if (json.isBlank()) null else {
        val o = JSONObject(json)
        val issuesArr = o.optJSONArray("issues") ?: JSONArray()
        ClipQuality(
            verdict = o.optString("verdict", "poor"),
            uri = o.optString("uri"),
            checkedAtMs = o.optLong("checkedAtMs"),
            durationMs = o.optLong("durationMs"),
            width = o.optInt("width"), height = o.optInt("height"),
            fps = o.optDouble("fps", 0.0).toFloat(),
            bitrate = o.optInt("bitrate"),
            motionScore = o.optDouble("motionScore", 0.0).toFloat(),
            blackRatio = o.optDouble("blackRatio", 0.0).toFloat(),
            frozenRatio = o.optDouble("frozenRatio", 0.0).toFloat(),
            sampledFrames = o.optInt("sampledFrames"),
            issues = (0 until issuesArr.length())
                .map { issuesArr.optString(it) }.filter { it.isNotBlank() })
    }
} catch (_: Exception) {
    null
}

/** Stored quality, only while it still describes the scene's current clip. */
fun sceneClipQuality(scene: Scene): ClipQuality? =
    parseClipQuality(scene.clipQualityJson)
        ?.takeIf { it.uri == scene.videoUri && scene.videoUri.isNotBlank() }

fun sceneQualityVerdict(scene: Scene): String =
    sceneClipQuality(scene)?.verdict ?: "unchecked"

fun scenesWithQualityVerdict(
    project: VideoProject, verdict: String
): List<Int> = project.scenes.indices.filter {
    project.scenes[it].videoUri.isNotBlank() &&
        sceneQualityVerdict(project.scenes[it]) == verdict }

/** Failed-quality scenes (verdict poor) for QC / export preflight. */
fun scenesWithFailedQuality(project: VideoProject): List<Int> =
    scenesWithQualityVerdict(project, "poor")

fun qualityCountsLabel(project: VideoProject): String {
    val withClip = project.scenes.count { it.videoUri.isNotBlank() }
    if (withClip == 0) return tr("لا مقاطع فيديو مرفقة لفحص جودتها",
        "No video clips attached to check their quality")
    val good = scenesWithQualityVerdict(project, "good").size
    val warn = scenesWithQualityVerdict(project, "warn").size
    val poor = scenesWithFailedQuality(project).size
    val unchecked = scenesWithQualityVerdict(project, "unchecked").size
    return tr("جودة المقاطع: جيد $good، تحذير $warn، ضعيف $poor، " +
        "غير مفحوص $unchecked من $withClip مقطعًا",
        "Clip quality: $good good, $warn warning, $poor poor, " +
            "$unchecked unchecked of $withClip clips")
}

/** Luma (0..255) per ARGB pixel: 0.299R + 0.587G + 0.114B. */
fun lumaFromArgb(pixels: IntArray): IntArray = IntArray(pixels.size) { i ->
    val p = pixels[i]
    val r = (p shr 16) and 0xFF
    val g = (p shr 8) and 0xFF
    val b = p and 0xFF
    (r * 299 + g * 587 + b * 114) / 1000
}

data class FrameAnalysis(
    val motionScore: Float, val blackRatio: Float,
    val frozenRatio: Float, val pairs: Int
)

// Documented thresholds (also shown in the UI details dialog):
//  black frame  = mean luma < 16;  frozen pair = mean |luma diff| < 0.35.
const val BLACK_FRAME_LUMA = 16.0
const val FROZEN_DIFF = 0.35

fun analyzeFrameLumas(frames: List<IntArray>): FrameAnalysis {
    val usable = frames.filter { it.isNotEmpty() }
    if (usable.isEmpty()) return FrameAnalysis(0f, 0f, 0f, 0)
    val black = usable.count { frame ->
        frame.average() < BLACK_FRAME_LUMA }
    var diffSum = 0.0
    var frozen = 0
    var pairs = 0
    for (i in 1 until usable.size) {
        val a = usable[i - 1]
        val b = usable[i]
        val n = minOf(a.size, b.size)
        if (n == 0) continue
        var sum = 0L
        for (j in 0 until n) sum += abs(a[j] - b[j])
        val diff = sum.toDouble() / n
        diffSum += diff
        if (diff < FROZEN_DIFF) frozen++
        pairs++
    }
    return FrameAnalysis(
        motionScore = if (pairs > 0) (diffSum / pairs).toFloat() else 0f,
        blackRatio = black.toFloat() / usable.size,
        frozenRatio = if (pairs > 0) frozen.toFloat() / pairs else 0f,
        pairs = pairs)
}

/**
 * Verdict from measured values. Worst finding wins:
 * poor = unreadable/too short (<50% of scene)/short side <360/black >=80%/
 *        frozen-static (motion <0.35 and frozen >=80%)/very low bitrate
 *        per pixel-frame (<0.02 bits).
 * warn = shorter than scene (<90%)/much longer (>250%)/short side <720/
 *        fps <12/black >=40%/frozen >=50%/low motion (<1.0)/
 *        low bitrate per pixel-frame (<0.05 bits).
 * Unknown fps/bitrate is noted, never punished.
 */
fun evaluateClipQuality(
    uri: String, checkedAtMs: Long, sceneDurationSec: Int,
    durationMs: Long, width: Int, height: Int, fps: Float, bitrate: Int,
    frameLumas: List<IntArray>
): ClipQuality {
    val analysis = analyzeFrameLumas(frameLumas)
    val issues = mutableListOf<String>()
    var level = 0 // 0 good, 1 warn, 2 poor
    fun warn(text: String) { issues += text; if (level < 1) level = 1 }
    fun poor(text: String) { issues += text; level = 2 }
    if (durationMs <= 0 || width <= 0 || height <= 0) {
        poor(tr("تعذّرت قراءة المقطع أو لا مسار فيديو فيه", "The clip could not be read or has no video track"))
    } else {
        val clipSec = durationMs / 1000.0
        val want = sceneDurationSec.coerceAtLeast(1).toDouble()
        when {
            clipSec < want * 0.5 -> poor(String.format(Locale.US,
                "المقطع %.1fث، أقصر بكثير من مدة المشهد %.0fث",
                clipSec, want))
            clipSec < want * 0.9 -> warn(String.format(Locale.US,
                "المقطع %.1fث، أقصر من مدة المشهد %.0fث", clipSec, want))
            clipSec > want * 2.5 -> warn(String.format(Locale.US,
                "المقطع %.1fث، أطول بكثير من مدة المشهد %.0fث (سيُقصّ)",
                clipSec, want))
        }
        val shortSide = minOf(width, height)
        when {
            shortSide < 360 -> poor(tr("الدقة $width×$height منخفضة جدًا", "The resolution $width×$height is far too low"))
            shortSide < 720 -> warn(tr("الدقة $width×$height دون 720p", "The resolution $width×$height is below 720p"))
        }
        if (fps > 0 && fps < 12) warn(String.format(Locale.US,
            "معدل الإطارات %.0f منخفض؛ الحركة قد تبدو متقطعة", fps))
        if (bitrate > 0 && fps > 0) {
            val bitsPerPixelFrame =
                bitrate.toDouble() / (width.toDouble() * height * fps)
            when {
                bitsPerPixelFrame < 0.02 ->
                    poor(tr("معدل البت منخفض جدًا بالنسبة للدقة؛ تشويش ضغط متوقع", "The bitrate is far too low for the resolution; compression artefacts are expected"))
                bitsPerPixelFrame < 0.05 ->
                    warn(tr("معدل البت منخفض بالنسبة للدقة", "The bitrate is low for the resolution"))
            }
        } else if (bitrate in 1 until 300_000) {
            warn(tr("معدل البت منخفض جدًا", "The bitrate is far too low"))
        }
    }
    if (frameLumas.count { it.isNotEmpty() } >= 2) {
        when {
            analysis.blackRatio >= 0.8f ->
                poor(tr("أغلب الإطارات المعاينة سوداء", "Most sampled frames are black"))
            analysis.blackRatio >= 0.4f ->
                warn(tr("جزء كبير من الإطارات المعاينة أسود", "A large share of the sampled frames is black"))
        }
        when {
            analysis.motionScore < FROZEN_DIFF &&
                analysis.frozenRatio >= 0.8f ->
                poor(tr("لا حركة فعلية: المقطع ثابت/مجمّد في العينات", "No real motion: the clip is static/frozen in the samples"))
            analysis.frozenRatio >= 0.5f ->
                warn(tr("نصف العينات أو أكثر بلا تغيّر؛ تجميد جزئي محتمل", "Half the samples or more show no change; partial freeze likely"))
            analysis.motionScore < 1.0f ->
                warn(tr("الحركة ضعيفة جدًا في العينات", "Motion is very weak in the samples"))
        }
    } else if (durationMs > 0) {
        warn(tr("تعذّرت معاينة إطارات كافية لفحص الحركة", "Not enough frames could be sampled to check motion"))
    }
    if (fps <= 0f) issues += tr("معدل الإطارات غير مذكور في الملف", "The frame rate is not reported in the file")
    if (bitrate <= 0) issues += tr("معدل البت غير مذكور في الملف", "The bitrate is not reported in the file")
    return ClipQuality(
        verdict = when (level) { 2 -> "poor"; 1 -> "warn"; else -> "good" },
        uri = uri, checkedAtMs = checkedAtMs, durationMs = durationMs,
        width = width, height = height, fps = fps, bitrate = bitrate,
        motionScore = analysis.motionScore,
        blackRatio = analysis.blackRatio,
        frozenRatio = analysis.frozenRatio,
        sampledFrames = frameLumas.count { it.isNotEmpty() },
        issues = issues)
}

// --- Android probing (call on a background thread) --------------------------

/**
 * Real on-device probe: duration/resolution/fps/bitrate from
 * MediaMetadataRetriever metadata, plus <=8 frames sampled across the clip
 * with getFrameAtTime(OPTION_CLOSEST), downscaled to <=64px wide before
 * luma analysis. Bitmaps are recycled immediately.
 */
fun probeClipQuality(context: Context, scene: Scene): ClipQuality {
    val now = System.currentTimeMillis()
    val uri = scene.videoUri
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, Uri.parse(uri))
        fun meta(key: Int): String? = runCatching {
            retriever.extractMetadata(key) }.getOrNull()
        val durationMs = meta(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
        val width = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull() ?: 0
        val height = meta(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull() ?: 0
        val bitrate = meta(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            ?.toIntOrNull() ?: 0
        val fps = meta(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
            ?.toFloatOrNull() ?: 0f
        val frames = mutableListOf<IntArray>()
        if (durationMs > 0) {
            val samples = if (durationMs < 2000) 4 else 8
            for (i in 0 until samples) {
                val fraction = 0.05 + 0.90 * i / (samples - 1).coerceAtLeast(1)
                val timeUs = (durationMs * 1000.0 * fraction).toLong()
                val frame = runCatching {
                    retriever.getFrameAtTime(timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST)
                }.getOrNull() ?: continue
                try {
                    val scaledW = 64
                    val scaledH = (64.0 * frame.height /
                        frame.width.coerceAtLeast(1)).toInt()
                        .coerceIn(16, 64)
                    val scaled = Bitmap.createScaledBitmap(
                        frame, scaledW, scaledH, true)
                    try {
                        val pixels = IntArray(scaledW * scaledH)
                        scaled.getPixels(pixels, 0, scaledW, 0, 0,
                            scaledW, scaledH)
                        frames += lumaFromArgb(pixels)
                    } finally {
                        if (scaled !== frame) scaled.recycle()
                    }
                } catch (_: Throwable) {
                    // One bad frame never fails the whole check.
                } finally {
                    runCatching { frame.recycle() }
                }
            }
        }
        evaluateClipQuality(uri, now, effectiveGenDurationSec(scene),
            durationMs, width, height, fps, bitrate, frames)
    } catch (_: Throwable) {
        evaluateClipQuality(uri, now, effectiveGenDurationSec(scene),
            0L, 0, 0, 0f, 0, emptyList())
    } finally {
        runCatching { retriever.release() }
    }
}

// --- UI ---------------------------------------------------------------------

private fun copyQualityText(context: Context, label: String, text: String) {
    val manager = context.getSystemService(ClipboardManager::class.java)
    manager?.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
fun ClipQualityBadge(scene: Scene) {
    if (scene.videoUri.isBlank()) return
    val verdict = sceneQualityVerdict(scene)
    MetaChip(tr("جودة المقطع: ${clipQualityLabel(verdict)}", "Clip quality: ${clipQualityLabel(verdict)}"),
        when (verdict) {
            "good" -> Icons.Default.CheckCircle
            "poor", "warn" -> Icons.Default.Warning
            else -> Icons.Default.FactCheck
        })
}

/**
 * Smart-import button + review dialog, shared by the generation board and
 * the export engine card. Nothing is applied until the user confirms the
 * mapping; every clip can be cycled to another scene, a new scene, or skip.
 */
@Composable
fun SmartImportButton(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onMessage: (String) -> Unit,
    label: String = tr("استيراد ذكي للمقاطع", "Smart clip import")
) {
    val context = LocalContext.current
    var clips by remember(project.id) {
        mutableStateOf<List<ImportClipCandidate>>(emptyList()) }
    var matches by remember(project.id) {
        mutableStateOf<List<ImportMatch>>(emptyList()) }
    var assignments by remember(project.id) {
        mutableStateOf<List<Int>>(emptyList()) }
    var reviewing by remember(project.id) { mutableStateOf(false) }
    var loading by remember(project.id) { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri -> runCatching {
                context.contentResolver.takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
            loading = true
            onMessage(tr("جارٍ مطابقة ${uris.size} مقطعًا بالمشاهد المعلّقة...", "Matching ${uris.size} clips to the pending scenes…"))
            val scenesSnapshot = project.scenes
            Thread { runCatching {
                val candidates = uris.map { uri ->
                    ImportClipCandidate(uri.toString(),
                        uriDisplayName(context, uri.toString()),
                        mediaDurationMs(context, uri.toString()))
                }
                val proposed = proposeImportMatches(scenesSnapshot, candidates)
                Handler(Looper.getMainLooper()).post {
                    clips = candidates
                    matches = proposed
                    assignments = proposed.map { it.sceneIndex }
                    loading = false
                    reviewing = true
                }
            }.onFailure { Handler(Looper.getMainLooper()).post {
                loading = false
                onMessage(tr("تعذّرت مطابقة المقاطع على هذا الهاتف", "The clips could not be matched on this phone")) } }
            }.start()
        }
    }
    OutlinedButton(onClick = { picker.safeLaunch(arrayOf("video/*")) },
        enabled = !loading,
        modifier = Modifier.heightIn(min = 52.dp)) {
        Icon(Icons.Default.VideoLibrary,
            contentDescription = tr("استيراد ذكي لمقاطع مولّدة", "Smart import of generated clips"))
        Spacer(Modifier.width(6.dp))
        Text(if (loading) tr("جارٍ المطابقة...", "Matching…") else label)
    }
    if (reviewing) {
        val duplicates = assignments.filter { it >= 0 }
            .groupBy { it }.filterValues { it.size > 1 }.keys
        AlertDialog(
            onDismissRequest = { reviewing = false },
            icon = { Icon(Icons.Default.VideoLibrary,
                contentDescription = tr("مراجعة مطابقة الاستيراد", "Review the import matches")) },
            title = { Text(tr("مراجعة مطابقة المقاطع قبل الربط", "Review the clip matches before linking")) },
            text = {
                Column(Modifier.heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("المطابقة باسم الملف ثم قرب المدة ثم الترتيب، ", "Matching goes by file name, then closest duration, then order; ") +
                        "للمشاهد المعلّقة فقط. غيّر أي ربط بزر التبديل " +
                        "أو تخطَّ المقطع؛ لا يُربط شيء قبل التأكيد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    // 5.4 DeepGen: review card before applying.
                    runCatching {
                        deepenGenImportReview(
                            project.scenes, clips, assignments)
                    }.getOrNull()?.let { DeepGenImportReviewCard(it) }
                    if (duplicates.isNotEmpty()) Text(
                        tr("تنبيه: أكثر من مقطع موجّه للمشهد نفسه ", "Note: more than one clip targets the same scene ") +
                            duplicates.joinToString("، ") { "${it + 1}" } +
                            "؛ الأخير يبقى والأسبق يدخل سجل المشهد.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                    clips.forEachIndexed { i, clip ->
                        val match = matches.getOrNull(i)
                        Column(verticalArrangement =
                            Arrangement.spacedBy(2.dp)) {
                            Text(clip.displayName,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(
                                (clip.durationMs?.let {
                                    String.format(Locale.US, "%.1fث — ",
                                        it / 1000.0) } ?: "") +
                                    "المقترح: " +
                                    importAssignmentLabel(
                                        match?.sceneIndex ?: IMPORT_SKIP,
                                        project.scenes) +
                                    " (ثقة ${match?.confidence ?: 0}٪ — " +
                                    "${match?.reason ?: ""})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant)
                            Row(Modifier.horizontalScroll(
                                rememberScrollState()),
                                horizontalArrangement =
                                    Arrangement.spacedBy(6.dp),
                                verticalAlignment =
                                    Alignment.CenterVertically) {
                                OutlinedButton(onClick = {
                                        assignments = assignments
                                            .toMutableList().also {
                                                it[i] =
                                                    nextImportAssignment(
                                                        it[i],
                                                        project.scenes.size)
                                            }
                                    }, modifier = Modifier
                                        .heightIn(min = 48.dp)) {
                                    Icon(Icons.Default.SwapHoriz,
                                        contentDescription =
                                            tr("تبديل مشهد المقطع", "Change the clip's scene"),
                                        modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(importAssignmentLabel(
                                        assignments.getOrElse(i) {
                                            IMPORT_SKIP }, project.scenes))
                                }
                                TextButton(onClick = {
                                        assignments = assignments
                                            .toMutableList().also {
                                                it[i] = IMPORT_SKIP }
                                    }, modifier = Modifier
                                        .heightIn(min = 48.dp)) {
                                    Text(tr("تخطي", "Skip")) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                        val (scenes, applied) = applyImportMatches(
                            project.scenes, clips, assignments)
                        reviewing = false
                        if (applied > 0) {
                            // 4.3: log new scenes too, not only
                            // pre-existing targets.
                            val targetIds = scenes
                                .filter { it.videoUri.isNotBlank() &&
                                    clips.any { c -> c.uri == it.videoUri } }
                                .map { it.id }
                            onChange(logGenImported(
                                project.copy(scenes = scenes), targetIds))
                            onMessage(tr("رُبط $applied مقطعًا وصارت ", "$applied clip(s) linked and ") +
                                "«مقطع مستورد»؛ افحص جودتها من لوحة " +
                                "التوليد أو بطاقة المشهد")
                        } else onMessage(tr("لم يُربط أي مقطع (الكل متخطًّى)", "No clip was linked (all skipped)"))
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("تأكيد الربط", "Confirm the linking")) }
            },
            dismissButton = {
                TextButton(onClick = { reviewing = false },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("إلغاء", "Cancel")) }
            })
    }
}

/** Check every attached clip on a background thread, then save results. */
@Composable
fun QualityCheckAllButton(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var busy by remember(project.id) { mutableStateOf(false) }
    var done by remember(project.id) { mutableStateOf(0) }
    val total = project.scenes.count { it.videoUri.isNotBlank() }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton(onClick = {
                if (total == 0) {
                    onMessage(tr("لا مقاطع فيديو مرفقة لفحص جودتها",
                        "No video clips attached to check their quality"))
                } else {
                    busy = true
                    done = 0
                    val snapshot = project
                    Thread { runCatching {
                        val checked = snapshot.scenes.map { scene ->
                            if (scene.videoUri.isBlank()) scene else {
                                val quality = probeClipQuality(
                                    context, scene)
                                Handler(Looper.getMainLooper()).post {
                                    done += 1 }
                                scene.copy(clipQualityJson =
                                    clipQualityToJson(quality))
                            }
                        }
                        Handler(Looper.getMainLooper()).post {
                            busy = false
                            var updated = snapshot.copy(scenes = checked)
                            checked.forEach { scene ->
                                sceneClipQuality(scene)?.let { q ->
                                    updated = logGenQuality(
                                        updated, scene.id, q.verdict) } }
                            onChange(updated)
                            onMessage(tr("اكتمل فحص الجودة: ", "Quality check finished: ") +
                                qualityCountsLabel(updated))
                        }
                    }.onFailure { Handler(Looper.getMainLooper()).post {
                        busy = false
                        onMessage(tr("تعذّر فحص جودة المقاطع", "The clips' quality could not be checked")) } }
                    }.start()
                }
            }, enabled = !busy,
            modifier = Modifier.heightIn(min = 52.dp)) {
            Icon(Icons.Default.FactCheck,
                contentDescription = tr("فحص جودة كل المقاطع", "Check every clip's quality"))
            Spacer(Modifier.width(6.dp))
            Text(if (busy) tr("جارٍ فحص الجودة $done/$total...", "Checking quality $done/$total…")
                else "فحص جودة كل المقاطع ($total)")
        }
        if (busy) LinearProgressIndicator(
            progress = { if (total > 0) done.toFloat() / total else 0f },
            modifier = Modifier.fillMaxWidth().height(6.dp))
    }
}

/**
 * Per-scene clip quality + regenerate panel: badge, real check, details,
 * mark needs-regen with reason, copy prompt, replace keeping history,
 * restore a previous clip.
 */
@Composable
fun ClipQualityPanel(
    project: VideoProject,
    scene: Scene,
    onChange: (Scene) -> Unit,
    onProjectChange: (VideoProject) -> Unit = {},
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var busy by remember(scene.id) { mutableStateOf(false) }
    var detailsOpen by remember(scene.id) { mutableStateOf(false) }
    var reasonKind by remember(scene.id) {
        mutableStateOf(scene.regenReasonKind.ifBlank { "manual" }) }
    var reasonText by remember(scene.id) {
        mutableStateOf(scene.regenReason) }
    val quality = sceneClipQuality(scene)
    val history = sceneClipHistory(scene)
    fun projectWith(changed: Scene): VideoProject = project.copy(
        scenes = project.scenes.map {
            if (it.id == changed.id) changed else it })
    val replacePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver
                .takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            onProjectChange(logGenImported(
                projectWith(sceneWithImportedClip(scene, uri.toString())),
                listOf(scene.id)))
            onMessage(tr("استُبدل المقطع وحُفظ السابق في سجل المشهد", "The clip was replaced and the previous one kept in the scene history"))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.FactCheck,
                contentDescription = tr("جودة مقطع المشهد", "Scene clip quality"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("جودة المقطع وإعادة التوليد", "Clip quality and regeneration"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f))
            ClipQualityBadge(scene)
        }
        if (scene.videoUri.isBlank()) {
            Text(tr("لا مقطع فيديو مرفقًا بهذا المشهد بعد؛ الاستيراد الذكي ", "This scene has no video clip yet; smart import ") +
                "من لوحة التوليد يربط المقاطع بالمشاهد المعلّقة.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            if (quality != null) Text(clipQualitySummary(quality) +
                " — فُحص " + SimpleDateFormat("dd/MM HH:mm", Locale.US)
                    .format(Date(quality.checkedAtMs)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = {
                        busy = true
                        val snapshot = scene
                        Thread { runCatching {
                            val result = probeClipQuality(
                                context, snapshot)
                            Handler(Looper.getMainLooper()).post {
                                busy = false
                                onProjectChange(logGenQuality(
                                    projectWith(snapshot.copy(
                                        clipQualityJson =
                                            clipQualityToJson(result))),
                                    scene.id, result.verdict))
                                onMessage(tr("جودة مقطع المشهد: ", "Scene clip quality: ") +
                                    clipQualitySummary(result))
                            }
                        }.onFailure { Handler(Looper.getMainLooper()).post {
                            busy = false
                            onMessage(tr("تعذّر فحص جودة المقطع", "The clip's quality could not be checked")) } }
                        }.start()
                    }, enabled = !busy,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.FactCheck,
                        contentDescription = tr("فحص جودة المقطع", "Check the clip's quality"),
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (busy) tr("جارٍ الفحص...", "Checking…") else "فحص الجودة")
                }
                if (quality != null) OutlinedButton(
                    onClick = { detailsOpen = true },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.Info,
                        contentDescription = tr("تفاصيل فحص الجودة", "Quality check details"),
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr("التفاصيل", "Details"))
                }
                OutlinedButton(onClick = {
                        replacePicker.safeLaunch(arrayOf("video/*")) },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Default.SwapHoriz,
                        contentDescription = tr("استبدال المقطع مع حفظ السابق", "Replace the clip and keep the previous one"),
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr("استبدال المقطع", "Replace the clip"))
                }
            }
        }
        if (effectiveGenState(scene) == "redo" &&
            regenReasonText(scene).isNotBlank()) Text(
            tr("سبب إعادة التوليد: ${regenReasonText(scene)}", "Regeneration reason: ${regenReasonText(scene)}"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            regenReasonKinds.forEach { (kind, label) ->
                FilterChip(selected = reasonKind == kind,
                    onClick = { reasonKind = kind },
                    label = { Text(label) },
                    modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        OutlinedTextField(reasonText, { reasonText = it },
            label = { Text(tr("سبب إعادة التوليد (اختياري)", "Regeneration reason (optional)")) },
            placeholder = { Text(tr("الوجه تغيّر / حركة ثابتة / إضاءة خاطئة", "the face changed / static motion / wrong lighting")) },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = {
                    onProjectChange(logGenVerdict(
                        projectWith(markSceneNeedsRegen(
                            scene, reasonKind, reasonText)),
                        scene.id, "rejected",
                        regenReasonKindLabel(reasonKind) +
                            if (reasonText.isNotBlank())
                                ": $reasonText" else ""))
                    onMessage(tr("عُلّم المشهد «يحتاج إعادة» دون مس بقية ", "The scene was marked 'needs redo' without touching the rest of the ") +
                        "المشاهد؛ مقطعه الحالي محفوظ")
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.Refresh,
                    contentDescription = tr("تعليم يحتاج إعادة توليد", "Mark as needing regeneration"),
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(tr("يحتاج إعادة توليد", "Needs regeneration"))
            }
            OutlinedButton(onClick = {
                    copyQualityText(context, "برومبت إعادة توليد",
                        scene.videoPrompt.ifBlank {
                            buildVideoPrompt(project, scene) } +
                            "\nإعدادات التوليد: " +
                            generationSettingsText(project, scene) +
                            if (regenReasonText(scene).isNotBlank())
                                tr("\nسبب الإعادة: ${regenReasonText(scene)}", "\nRedo reason: ${regenReasonText(scene)}")
                            else "")
                    onMessage(tr("نُسخ برومبت إعادة توليد المشهد", "The scene's regeneration prompt was copied"))
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(Icons.Default.ContentCopy,
                    contentDescription = tr("نسخ برومبت إعادة التوليد", "Copy the regeneration prompt"),
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(tr("نسخ البرومبت", "Copy the prompt"))
            }
        }
        if (history.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.History,
                    contentDescription = tr("سجل مقاطع المشهد السابقة", "Previous clips of the scene"),
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary)
                Text(tr("مقاطع سابقة (${history.size})", "Previous clips (${history.size})"),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall)
            }
            history.forEach { entry ->
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(SimpleDateFormat("dd/MM HH:mm", Locale.US)
                            .format(Date(entry.atMs)) +
                            if (entry.qualitySummary.isNotBlank())
                                " — ${entry.qualitySummary}" else "",
                            style = MaterialTheme.typography.bodySmall)
                        Text(uriDisplayName(context, entry.uri),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant, maxLines = 1)
                    }
                    TextButton(onClick = {
                            onProjectChange(logGenImported(
                                projectWith(restoreHistoryClip(scene, entry)),
                                listOf(scene.id)))
                            onMessage(tr("استُعيد المقطع السابق وصار ", "The previous clip was restored and the scene is now ") +
                                "«مقطع مستورد» للفحص")
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.Restore,
                            contentDescription = tr("استعادة المقطع السابق", "Restore the previous clip"),
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr("استعادة", "Restore"))
                    }
                }
            }
        }
    }
    if (detailsOpen && quality != null) {
        AlertDialog(
            onDismissRequest = { detailsOpen = false },
            icon = { Icon(Icons.Default.FactCheck,
                contentDescription = tr("تفاصيل جودة المقطع", "Clip quality details")) },
            title = { Text(tr("تفاصيل جودة المقطع: ", "Clip quality details: ") +
                clipQualityLabel(quality.verdict)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(clipQualitySummary(quality),
                        fontWeight = FontWeight.Bold)
                    Text(tr("عينات إطارات: ${quality.sampledFrames} — ", "Sampled frames: ${quality.sampledFrames} - ") +
                        "سوداء ${String.format(Locale.US, "%.0f",
                            quality.blackRatio * 100)}٪ — " +
                        "مجمّدة ${String.format(Locale.US, "%.0f",
                            quality.frozenRatio * 100)}٪ — " +
                        "درجة الحركة ${String.format(Locale.US, "%.2f",
                            quality.motionScore)}",
                        style = MaterialTheme.typography.bodySmall)
                    if (quality.issues.isEmpty()) Text(
                        tr("لا ملاحظات؛ المقطع ضمن حدود الفحص.", "No notes; the clip is within the check limits."),
                        style = MaterialTheme.typography.bodySmall)
                    quality.issues.forEach { issue ->
                        Text("• $issue",
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Text(tr("حدود الفحص الصريحة: حتى 8 إطارات مصغّرة ", "Explicit check limits: up to 8 thumbnail frames ") +
                        "موزعة على المقطع؛ إطار أسود = سطوع متوسط " +
                        "أقل من 16، ومجمّد = فرق سطوع أقل من 0.35. " +
                        "بان بطيء جدًا قد يبدو ثابتًا وتلاشٍ للأسود " +
                        "قد يبدو أسود؛ الحكم النهائي لك.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = { detailsOpen = false },
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("حسنًا", "OK")) }
            },
            dismissButton = {
                TextButton(onClick = {
                        detailsOpen = false
                        onProjectChange(logGenVerdict(
                            projectWith(markSceneNeedsRegen(scene, "quality",
                                quality.issues.firstOrNull() ?: "")),
                            scene.id, "rejected",
                            quality.issues.firstOrNull() ?: ""))
                        onMessage(tr("عُلّم المشهد «يحتاج إعادة» بسبب الجودة", "The scene was marked 'needs redo' because of its quality"))
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("يحتاج إعادة", "Needs redo")) }
            })
    }
}
