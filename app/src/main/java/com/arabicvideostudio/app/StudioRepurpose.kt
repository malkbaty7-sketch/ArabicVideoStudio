package com.arabicvideostudio.app

import kotlin.math.max
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// StudioRepurpose — turning one project into a version for another platform.
//
// Real work only: the platform/aspect and export size change, subtitles are
// re-wrapped to portrait-friendly lines with the same engine the burn-in
// uses, the caption scale and position are corrected for vertical video, and
// the caller gets a plain list of what actually changed. Scenes, media,
// prompts and narration are never rewritten, so nothing is lost silently.
// ---------------------------------------------------------------------------

/** Portrait caption rules: short lines, fewer characters per second margin. */
val portraitCaptionRules: CaptionRules = CaptionRules(
    maxCharsPerLine = 24, maxLines = 2, maxCps = 15f,
    minDurationMs = 650, minGapMs = 60
)

/** Landscape caption rules (wider safe area). */
val landscapeCaptionRules: CaptionRules = CaptionRules(
    maxCharsPerLine = 42, maxLines = 2, maxCps = 17f,
    minDurationMs = 700, minGapMs = 40
)

fun captionRulesForPlatform(platform: String): CaptionRules =
    if (platform.contains("9:16")) portraitCaptionRules
    else if (platform.contains("1:1")) landscapeCaptionRules.copy(
        maxCharsPerLine = 34)
    else landscapeCaptionRules

/** Shortest acceptable scene length in a portrait edit. */
const val PORTRAIT_MIN_SCENE_SEC: Int = 3

/**
 * Builds the cross-platform copy. Returns the new project and the list of
 * changes in Arabic so the UI can show exactly what happened.
 */
fun buildRepurposedProject(
    project: VideoProject,
    targetPlatform: String,
    targetResolution: String = "1080"
): Pair<VideoProject, List<String>> {
    val changes = mutableListOf<String>()
    val portrait = targetPlatform.contains("9:16")
    var next = project

    if (next.platform != targetPlatform) {
        changes += tr("المنصة: ${project.platform} ← $targetPlatform",
            "Platform: ${project.platform} → $targetPlatform")
        next = next.copy(platform = targetPlatform)
    }
    if (next.resolution != targetResolution) {
        val (w, h) = outputSizeFor(targetPlatform, targetResolution)
        changes += tr("الدقة: ${w}×$h", "Resolution: ${w}×$h")
        next = next.copy(resolution = targetResolution)
    }
    // Portrait edits keep the whole frame; landscape crops the sides.
    val wantedLayout = if (portrait) "fit" else "crop"
    if (next.frameLayout != wantedLayout) {
        changes += if (portrait) tr("تأطير: احتواء كامل للصورة في 9:16",
            "Framing: the whole frame is fitted into 9:16")
        else tr("تأطير: قصّ لملء 16:9", "Framing: cropped to fill 16:9")
        next = next.copy(frameLayout = wantedLayout)
    }

    // Captions: re-wrap for the new width with the real caption engine.
    if (next.subtitlesSrt.isNotBlank()) {
        val cues = parseSrt(next.subtitlesSrt).first
        if (cues.isNotEmpty()) {
            val rules = captionRulesForPlatform(targetPlatform)
            val fixed = autoFixCaptions(cues, rules)
            val rebuilt = formatSrt(fixed.cues)
            if (rebuilt != next.subtitlesSrt) {
                val longest = fixed.cues.maxOfOrNull {
                    it.text.split("\n").maxOfOrNull { line ->
                        captionCharCount(line)
                    } ?: 0
                } ?: 0
                changes += tr(
                    "الترجمة: أُعيد لفّها لأسطر ≤ ${rules.maxCharsPerLine} " +
                        "حرفًا (أطول سطر الآن $longest)",
                    "Captions: re-wrapped to ≤ ${rules.maxCharsPerLine} " +
                        "characters (longest line now $longest)")
                next = next.copy(subtitlesSrt = rebuilt)
            }
        }
    }

    // Portrait needs slightly larger captions and cannot sit behind the UI.
    if (portrait) {
        val wantedScale = max(project.subtitleScale, 1.15f).coerceAtMost(1.8f)
        if (wantedScale != next.subtitleScale) {
            changes += tr(
                "حجم الترجمة: ${(wantedScale * 100).roundToInt()}٪",
                "Caption size: ${(wantedScale * 100).roundToInt()}%")
            next = next.copy(subtitleScale = wantedScale)
        }
        if (next.subtitlePosition == "bottom" &&
            subtitleAnchorUnsafe(targetPlatform, "bottom")) {
            changes += tr(
                "موضع الترجمة: من الأسفل إلى الوسط (منطقة أزرار التطبيقات)",
                "Caption position: bottom → center (app button area)")
            next = next.copy(subtitlePosition = "center")
        }
    }

    // Very short scenes read badly in vertical feeds: report, never rewrite.
    val shortScenes = next.scenes.count {
        it.duration < PORTRAIT_MIN_SCENE_SEC
    }
    if (portrait && shortScenes > 0) {
        changes += tr("تنبيه: $shortScenes مشهدًا أقصر من " +
            "$PORTRAIT_MIN_SCENE_SEC ثوانٍ — قد يمرّ سريعًا في الشورتس",
            "Warning: $shortScenes scenes are shorter than " +
                "$PORTRAIT_MIN_SCENE_SEC s - they may pass too fast in Shorts")
    }
    return next to changes
}

/** One-line confirmation for the snackbar, or a warning when nothing changed. */
fun repurposeSummaryAr(changes: List<String>): String =
    if (changes.isEmpty()) tr(
        "لا تغيير: المشروع مهيأ لهذه المنصة أصلًا",
        "No change: the project already matches this platform")
    else changes.joinToString(" • ")

/** True when a project can be repurposed (has media to reuse). */
fun canRepurpose(project: VideoProject): Boolean =
    project.scenes.isNotEmpty()

/** The opposite platform of [platform]. */
fun oppositePlatform(platform: String): String = when {
    platform.contains("9:16") -> "YouTube 16:9"
    platform.contains("1:1") -> "Shorts 9:16"
    else -> "Shorts 9:16"
}

// ---------------------------------------------------------------------------
// StudioTimelineEdit — split / trim at the playhead.
//
// Splitting a clip is more than dividing the duration: for a video scene the
// second half must start further inside the source file (trim start moves by
// the first half's length), locked scenes are never touched, and captions are
// re-timed only when the caller asks for it.
// ---------------------------------------------------------------------------

/** Result of splitting one scene at a playhead position. */
data class SceneSplit(val first: Scene, val second: Scene, val atSec: Int)

/**
 * Splits [scene] at [atMs] measured **inside** the scene (not the timeline).
 * Returns null when the split would create an unusable clip (under 1 second
 * on either side) or when the scene is locked.
 */
fun splitSceneAt(scene: Scene, atMs: Long): SceneSplit? {
    if (scene.locked) return null
    val totalSec = scene.duration.coerceIn(1, 600)
    val atSec = ((atMs / 1000.0).roundToInt()).coerceIn(0, totalSec)
    if (atSec < 1 || atSec > totalSec - 1) return null
    val firstDuration = atSec
    val secondDuration = totalSec - atSec
    val first = scene.copy(duration = firstDuration)
    val second = scene.copy(
        id = "${scene.id}-b",
        duration = secondDuration,
        trimStartSec = (scene.trimStartSec + firstDuration)
            .coerceAtLeast(0f)
    )
    return SceneSplit(first, second, atSec)
}

/** Splits the scene under the global playhead; returns null when not possible. */
fun splitProjectAt(project: VideoProject, playheadMs: Long): Pair<VideoProject, String>? {
    val index = sceneIndexAtTimeMs(project.scenes, playheadMs) ?: return null
    val scene = project.scenes.getOrNull(index) ?: return null
    val startMs = sceneStartSeconds(project.scenes).getOrNull(index)?.times(1000L)
        ?: 0L
    val split = splitSceneAt(scene, playheadMs - startMs) ?: return null
    val scenes = project.scenes.toMutableList()
    scenes[index] = split.first
    scenes.add(index + 1, split.second)
    val label = tr("قُسّم «${scene.title}» عند ${formatDuration(split.atSec)}",
        "\"${scene.title}\" split at ${formatDuration(split.atSec)}")
    return project.copy(scenes = scenes) to label
}

/**
 * Trims a scene to [newDurationSec] from its start, keeping video trim valid.
 * Locked scenes are returned unchanged.
 */
fun trimSceneDuration(scene: Scene, newDurationSec: Int): Scene {
    if (scene.locked) return scene
    return scene.copy(duration = newDurationSec.coerceIn(1, 600))
}

/**
 * Retimes captions after a split so text keeps following the media: cues that
 * start at or after the split point move by the inserted gap (zero here, so
 * only the split cue is divided).
 */
fun retimeCuesAfterSplit(
    cues: List<SubtitleCue>,
    atMs: Long
): List<SubtitleCue> {
    if (cues.isEmpty()) return cues
    return cues.map { cue ->
        when {
            cue.endMs <= atMs || cue.startMs >= atMs -> cue
            else -> {
                // The split falls inside this cue: shorten it to the split so
                // it never overlaps the next scene's captions.
                cue.copy(endMs = atMs)
            }
        }
    }.filter { it.endMs > it.startMs }
}
