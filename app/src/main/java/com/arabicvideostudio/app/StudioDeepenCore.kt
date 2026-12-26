package com.arabicvideostudio.app

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.sqrt

// ---------------------------------------------------------------------------
// Deepening pack #4 — CORE DEEPENING (additive, local-only, 5.6):
// pure editor-ops engine (undo/redo model, scene merge preview/apply,
// batch duration scaling, duplicate-id freshness), storage recovery-chain
// picker, theme contrast audit + settings-diff preview, per-scene export
// effects plan, subtitle cue operations (split/merge/shift/clamp/retime),
// DSP before/after stats, assistant conversation simulation, and recipe
// apply preview. Everything reuses existing project helpers (verified
// against the current code: tokensFor/contrastRatio42/themeById/
// studioThemes/BRAND_THEME_ID, sceneNeedsVideoEffects/sceneHasFilter/
// sceneHasAdvancedMotion/audioNeedsProcessors, splitCue/mergeCueWithNext/
// shiftCuesFrom/sceneIndexForCue/sceneTimeRangeMs, processVoicePcm/
// amplitudeToDb/voiceDspForProject, assistantTurn, recipeProject/
// recipeLabel, parseProjects/projectsIntegrityProblems/serializeProjects).
// ---------------------------------------------------------------------------

// ---------- A) Editor undo/redo model (mirrors the in-app stacks) ----------

data class DeepCoreHistory(
    val undoStack: List<List<Scene>> = emptyList(),
    val redoStack: List<List<Scene>> = emptyList()
)

fun deepenCorePushHistory(
    history: DeepCoreHistory,
    beforeScenes: List<Scene>,
    cap: Int = 50
): DeepCoreHistory = DeepCoreHistory(
    undoStack = (history.undoStack + listOf(beforeScenes))
        .takeLast(cap.coerceAtLeast(1)),
    redoStack = emptyList()
)

fun deepenCoreUndo(
    history: DeepCoreHistory,
    currentScenes: List<Scene>
): Pair<List<Scene>, DeepCoreHistory>? {
    val previous = history.undoStack.lastOrNull() ?: return null
    return previous to DeepCoreHistory(
        undoStack = history.undoStack.dropLast(1),
        redoStack = history.redoStack + listOf(currentScenes)
    )
}

fun deepenCoreRedo(
    history: DeepCoreHistory,
    currentScenes: List<Scene>
): Pair<List<Scene>, DeepCoreHistory>? {
    val next = history.redoStack.lastOrNull() ?: return null
    return next to DeepCoreHistory(
        undoStack = history.undoStack + listOf(currentScenes),
        redoStack = history.redoStack.dropLast(1)
    )
}

fun deepenCoreCanUndo(history: DeepCoreHistory): Boolean =
    history.undoStack.isNotEmpty()

fun deepenCoreCanRedo(history: DeepCoreHistory): Boolean =
    history.redoStack.isNotEmpty()

// ---------- B) Scene ops: merge / batch scale / duplicate freshness ----------

data class DeepCoreMergePreview(
    val valid: Boolean,
    val fromIndex: Int,
    val toIndex: Int,
    val newDurationSec: Int,
    val lostSec: Int, // seconds dropped by the 600s scene cap
    val title: String
)

fun deepenCoreMergePreview(
    scenes: List<Scene>,
    index: Int
): DeepCoreMergePreview {
    val valid = index in scenes.indices && index + 1 in scenes.indices
    if (!valid) {
        return DeepCoreMergePreview(false, index, index + 1, 0, 0, "")
    }
    val sum = scenes[index].duration + scenes[index + 1].duration
    val capped = sum.coerceIn(1, 600)
    return DeepCoreMergePreview(
        valid = true,
        fromIndex = index,
        toIndex = index + 1,
        newDurationSec = capped,
        lostSec = sum - capped,
        title = scenes[index].title
    )
}

/** Merge scene[index] with the next one. No-op when out of range or when
 *  either scene is locked (locked scenes must never change duration). */
fun deepenCoreMergeScenes(
    scenes: List<Scene>,
    index: Int
): List<Scene> {
    if (index !in scenes.indices || index + 1 !in scenes.indices) {
        return scenes
    }
    val first = scenes[index]
    val second = scenes[index + 1]
    if (first.locked || second.locked) return scenes
    val preview = deepenCoreMergePreview(scenes, index)
    val notes = listOf(first.notes, second.notes)
        .filter { it.isNotBlank() }.joinToString(" • ")
    val merged = first.copy(
        duration = preview.newDurationSec,
        imagePrompt = first.imagePrompt.ifBlank { second.imagePrompt },
        videoPrompt = first.videoPrompt.ifBlank { second.videoPrompt },
        imageUri = first.imageUri.ifBlank { second.imageUri },
        videoUri = first.videoUri.ifBlank { second.videoUri },
        notes = notes
    )
    return scenes.toMutableList().apply {
        set(index, merged)
        removeAt(index + 1)
    }
}

/** Batch duration scaling preview: locked scenes keep their duration. */
fun deepenCoreScaledDurations(
    scenes: List<Scene>,
    percent: Int
): List<Int> {
    val safePercent = percent.coerceIn(10, 400)
    return scenes.map { scene ->
        if (scene.locked) scene.duration
        else (scene.duration * safePercent / 100).coerceIn(1, 600)
    }
}

fun deepenCoreIdsAreFresh(
    original: List<Scene>,
    duplicates: List<Scene>
): Boolean {
    val oldIds = original.map { it.id }.toSet()
    val newIds = duplicates.map { it.id }
    return newIds.none { it.isBlank() } &&
        newIds.none { it in oldIds } &&
        newIds.distinct().size == newIds.size
}

// ---------- C) Storage recovery chain picker ----------

data class DeepCoreRecoveryPick(
    val source: String,
    val projects: List<VideoProject>,
    val problems: List<String>,
    val message: String
)

const val DEEP_CORE_MAX_JSON_CHARS = 33_554_432

/** Walk main -> backup -> mirror candidates in order and pick the first
 *  whose JSON parses AND passes projectsIntegrityProblems (duplicate or
 *  blank ids, invalid durations). Pure: caller supplies the raw strings. */
fun deepenCorePickRecovery(
    candidates: List<Pair<String, String?>>
): DeepCoreRecoveryPick {
    var lastProblems: List<String> = emptyList()
    for ((source, raw) in candidates) {
        val json = raw ?: continue
        if (json.isBlank() || json.length > DEEP_CORE_MAX_JSON_CHARS) {
            continue
        }
        val parsed = runCatching { parseProjects(json) }.getOrNull()
            ?: continue
        val problems = projectsIntegrityProblems(json)
        if (problems.isEmpty()) {
            return DeepCoreRecoveryPick(
                source = source,
                projects = parsed,
                problems = emptyList(),
                message = "تمت الاستعادة من مصدر سليم: $source " +
                    "(${parsed.size} مشروع)."
            )
        }
        lastProblems = problems
    }
    return DeepCoreRecoveryPick(
        source = "none",
        projects = emptyList(),
        problems = lastProblems,
        message = "تعذرت الاستعادة من أي مصدر سليم. " +
            lastProblems.firstOrNull().orEmpty()
    )
}

// ---------- D) Theme contrast audit + settings diff preview ----------

data class DeepCoreContrastPair(
    val label: String,
    val ratio: Double,
    val required: Double,
    val passes: Boolean
)

data class DeepCoreContrastAudit(
    val themeId: String,
    val themeLabel: String,
    val dark: Boolean,
    val pairs: List<DeepCoreContrastPair>,
    val allPass: Boolean,
    val minRatio: Double
)

private fun deepenCorePair(
    label: String,
    foreground: Color,
    background: Color,
    required: Double
): DeepCoreContrastPair {
    val ratio = contrastRatio42(foreground, background)
    return DeepCoreContrastPair(label, ratio, required, ratio >= required)
}

fun deepenCoreContrastAudit(
    themeId: String,
    dark: Boolean,
    accentHue: Float = -1f
): DeepCoreContrastAudit {
    val theme = themeById(themeId)
    val tokens = tokensFor(theme, dark, accentHue)
    val pairs = listOf(
        deepenCorePair(
            "النص الأساسي على الخلفية", tokens.ivory, tokens.ink, 4.5
        ),
        deepenCorePair(
            "اللون المميز على الخلفية", tokens.accent, tokens.ink, 4.5
        ),
        deepenCorePair(
            "نص التدرج على بدايته", tokens.onGradient,
            tokens.gradientStart, 3.0
        ),
        deepenCorePair(
            "نص التدرج على نهايته", tokens.onGradient,
            tokens.gradientEnd, 3.0
        )
    )
    return DeepCoreContrastAudit(
        themeId = theme.id,
        themeLabel = theme.label,
        dark = dark,
        pairs = pairs,
        allPass = pairs.all { it.passes },
        minRatio = pairs.minOf { it.ratio }
    )
}

fun deepenCoreAllThemesAudit(
    dark: Boolean,
    accentHue: Float = -1f
): List<DeepCoreContrastAudit> =
    studioThemes.map { deepenCoreContrastAudit(it.id, dark, accentHue) }

private fun deepenCoreAddChange(
    lines: MutableList<String>,
    label: String,
    before: String,
    after: String
) {
    if (before != after) lines += "$label: $before ← $after"
}

/** Human diff between two settings snapshots (preview قبل الاعتماد). */
fun deepenCoreSettingsPreview(
    before: AppSettings,
    after: AppSettings
): List<String> {
    val lines = mutableListOf<String>()
    deepenCoreAddChange(lines, "اللغة", before.language, after.language)
    deepenCoreAddChange(
        lines, "الثيم",
        themeById(before.themeId).label, themeById(after.themeId).label
    )
    deepenCoreAddChange(
        lines, "حجم الخط",
        "${(before.fontScale * 100).toInt()}٪",
        "${(after.fontScale * 100).toInt()}٪"
    )
    deepenCoreAddChange(lines, "الكثافة", before.density, after.density)
    deepenCoreAddChange(
        lines, "المنصة الافتراضية",
        before.defaultPlatform, after.defaultPlatform
    )
    deepenCoreAddChange(
        lines, "الدقة الافتراضية",
        before.defaultResolution, after.defaultResolution
    )
    deepenCoreAddChange(
        lines, "الإطارات الافتراضية",
        before.defaultFps.toString(), after.defaultFps.toString()
    )
    deepenCoreAddChange(
        lines, "معدل البت الافتراضي",
        before.defaultBitrateMbps.toString(),
        after.defaultBitrateMbps.toString()
    )
    deepenCoreAddChange(
        lines, "وضع الإنتاج الافتراضي",
        before.defaultRenderMode, after.defaultRenderMode
    )
    deepenCoreAddChange(
        lines, "شخصية الصوت الافتراضية",
        voicePresetById(before.defaultVoicePreset).label,
        voicePresetById(after.defaultVoicePreset).label
    )
    deepenCoreAddChange(
        lines, "حرق الترجمة افتراضيًا",
        if (before.defaultSubtitleBurnIn) "نعم" else "لا",
        if (after.defaultSubtitleBurnIn) "نعم" else "لا"
    )
    deepenCoreAddChange(
        lines, "مدة المشهد الافتراضية",
        "${before.defaultSceneDurationSec} ثانية",
        "${after.defaultSceneDurationSec} ثانية"
    )
    deepenCoreAddChange(
        lines, "فترة تذكير النسخ",
        "${before.backupIntervalDays} يوم",
        "${after.backupIntervalDays} يوم"
    )
    deepenCoreAddChange(
        lines, "منصة التوليد الافتراضية",
        before.defaultGenPlatform.ifBlank { "غير محددة" },
        after.defaultGenPlatform.ifBlank { "غير محددة" }
    )
    return lines.toList()
}

// ---------- E) Per-scene export effects plan ----------

data class DeepCoreSceneEffects(
    val sceneIndex: Int,
    val title: String,
    val mediaKind: String, // image | video | none (chosen for export)
    val needsEffects: Boolean,
    val reasons: List<String>,
    val audioProcessors: Boolean,
    val mutedVideo: Boolean
)

data class DeepCoreEffectSummary(
    val totalScenes: Int,
    val scenesNeedingEffects: Int,
    val identityScenes: Int,
    val plan: List<DeepCoreSceneEffects>,
    val lines: List<String>
)

fun deepenCoreEffectPlan(project: VideoProject): DeepCoreEffectSummary {
    val lastIndex = project.scenes.lastIndex
    val plan = project.scenes.mapIndexed { index, scene ->
        val chosen = when {
            scene.preferredMedia == "image" &&
                scene.imageUri.isNotBlank() -> "image"
            scene.videoUri.isNotBlank() -> "video"
            scene.imageUri.isNotBlank() -> "image"
            else -> "none"
        }
        val fadeIn = index == 0 && scene.transition == "fade"
        val fadeOut = index == lastIndex && scene.transition == "fade"
        val needs = sceneNeedsVideoEffects(scene, chosen, fadeIn, fadeOut)

        val reasons = mutableListOf<String>()
        if (sceneHasFilter(scene)) reasons += "فلتر لون"
        if (chosen == "image" && sceneHasAdvancedMotion(scene)) {
            reasons += "حركة محلية على صورة"
        }
        if (chosen == "image" && scene.motionEasing != "linear") {
            reasons += "منحنى تسارع (${scene.motionEasing})"
        }
        if (fadeIn) reasons += "ظهور تدريجي من الأسود"
        if (fadeOut) reasons += "اختفاء تدريجي إلى الأسود"

        val audioProc = chosen == "video" &&
            audioNeedsProcessors(scene.videoVolume, 0f, 0f)

        DeepCoreSceneEffects(
            sceneIndex = index,
            title = scene.title,
            mediaKind = chosen,
            needsEffects = needs,
            reasons = reasons.toList(),
            audioProcessors = audioProc,
            mutedVideo = scene.muteVideoAudio
        )
    }

    val identity = plan.count { !it.needsEffects && !it.audioProcessors }
    val lines = listOf(
        "مشاهد تحتاج مؤثرات فعلية عند الإنتاج: " +
            "${plan.count { it.needsEffects }} من ${plan.size}.",
        "مشاهد محايدة بلا مؤثرات (تخطي سريع): $identity.",
        "معالجات صوت مشهد مطلوبة في: " +
            "${plan.count { it.audioProcessors }} مشهد."
    )
    return DeepCoreEffectSummary(
        totalScenes = project.scenes.size,
        scenesNeedingEffects = plan.count { it.needsEffects },
        identityScenes = identity,
        plan = plan,
        lines = lines
    )
}

// ---------- F) Subtitle cue operations (deep wrappers) ----------

data class DeepCoreCueOpResult(
    val cues: List<SubtitleCue>,
    val applied: Boolean,
    val detail: String
)

fun deepenCoreSplitCueAt(
    cues: List<SubtitleCue>,
    index: Int
): DeepCoreCueOpResult {
    val result = splitCue(cues, index)
    val applied = result.size == cues.size + 1
    return DeepCoreCueOpResult(
        result, applied,
        if (applied) "قُسم السطر ${index + 1} إلى سطرين عند المنتصف."
        else "تعذر تقسيم السطر ${index + 1} (قصير جدًا أو خارج النطاق)."
    )
}

fun deepenCoreMergeCueAt(
    cues: List<SubtitleCue>,
    index: Int
): DeepCoreCueOpResult {
    val result = mergeCueWithNext(cues, index)
    val applied = result.size == cues.size - 1
    return DeepCoreCueOpResult(
        result, applied,
        if (applied) "دُمج السطران ${index + 1} و${index + 2}."
        else "تعذر الدمج عند السطر ${index + 1}."
    )
}

fun deepenCoreShiftCuesFrom(
    cues: List<SubtitleCue>,
    fromIndex: Int,
    deltaMs: Long
): DeepCoreCueOpResult {
    if (fromIndex !in cues.indices || deltaMs == 0L) {
        return DeepCoreCueOpResult(
            cues, false, "لم تتغير الأسطر (نقطة بداية أو إزاحة غير صالحة)."
        )
    }
    return DeepCoreCueOpResult(
        shiftCuesFrom(cues, fromIndex, deltaMs), true,
        "أُزيحت الأسطر من ${fromIndex + 1} بمقدار ${deltaMs}ms."
    )
}

/** Clamp every cue into [0,totalMs], drop empties, sort by start. */
fun deepenCoreClampCues(
    cues: List<SubtitleCue>,
    totalMs: Long
): List<SubtitleCue> {
    if (totalMs <= 0L) return emptyList()
    return cues.mapNotNull { cue ->
        val start = cue.startMs.coerceIn(0L, totalMs)
        val end = cue.endMs.coerceIn(0L, totalMs)
        if (end > start) cue.copy(startMs = start, endMs = end)
        else null
    }.sortedBy { it.startMs }
}

/** Clamp each cue to its own scene's time range (by cue start scene),
 *  so burned subtitles never bleed across a scene boundary. */
fun deepenCoreRetimedToScenes(
    cues: List<SubtitleCue>,
    scenes: List<Scene>
): List<SubtitleCue> = cues.mapNotNull { cue ->
    val index = sceneIndexForCue(cue, scenes) ?: return@mapNotNull null
    val range = sceneTimeRangeMs(scenes, index)
        ?: return@mapNotNull null
    val start = cue.startMs.coerceIn(range.first, range.second)
    val end = cue.endMs.coerceIn(range.first, range.second)
    if (end > start) cue.copy(startMs = start, endMs = end) else null
}

// ---------- G) DSP before/after stats (pure preview) ----------

data class DeepCoreVoiceStats(
    val sampleCount: Int,
    val sampleRate: Int,
    val inputPeakDb: Double,
    val outputPeakDb: Double,
    val inputRmsDb: Double,
    val outputRmsDb: Double,
    val changed: Boolean
)

private fun deepenCorePeakDb(samples: FloatArray): Double {
    if (samples.isEmpty()) return -96.0
    var peak = 0.0
    for (sample in samples) {
        val value = abs(sample.toDouble())
        if (value > peak) peak = value
    }
    return amplitudeToDb(peak)
}

private fun deepenCoreRmsDb(samples: FloatArray): Double {
    if (samples.isEmpty()) return -96.0
    var sumSquares = 0.0
    for (sample in samples) {
        val value = sample.toDouble()
        sumSquares += value * value
    }
    return amplitudeToDb(sqrt(sumSquares / samples.size))
}

/** Run the project's DSP chain over a sample buffer and report
 *  before/after levels. Pure math — for preview/audit, not playback. */
fun deepenCoreVoicePreviewStats(
    samples: FloatArray,
    sampleRate: Int,
    project: VideoProject
): DeepCoreVoiceStats {
    val processed = processVoicePcm(
        samples, sampleRate, voiceDspForProject(project)
    )
    return DeepCoreVoiceStats(
        sampleCount = samples.size,
        sampleRate = sampleRate,
        inputPeakDb = deepenCorePeakDb(samples),
        outputPeakDb = deepenCorePeakDb(processed),
        inputRmsDb = deepenCoreRmsDb(samples),
        outputRmsDb = deepenCoreRmsDb(processed),
        changed = !processed.contentEquals(samples)
    )
}

// ---------- H) Assistant conversation simulation (pure) ----------

data class DeepCoreAssistantScript(
    val turns: List<AssistantTurn>,
    val finalDraft: AssistantDraft
)

/** Feed lines through the existing assistantTurn state machine offline —
 *  for testing flows and previewing replies without any UI or network. */
fun deepenCoreSimulateAssistant(
    inputs: List<String>,
    initialDraft: AssistantDraft = AssistantDraft(),
    projectTitles: List<Pair<String, String>> = emptyList()
): DeepCoreAssistantScript {
    var draft = initialDraft
    val turns = inputs.map { input ->
        val turn = assistantTurn(input, draft, projectTitles)
        draft = turn.draft
        turn
    }
    return DeepCoreAssistantScript(turns, draft)
}

// ---------- I) Recipe apply preview (counts before applying) ----------

data class DeepCoreRecipePreview(
    val kind: String,
    val label: String,
    val mode: String, // replace | append | defaults
    val currentScenes: Int,
    val recipeScenes: Int,
    val projectedScenes: Int,
    val lines: List<String>
)

fun deepenCoreRecipePreview(
    project: VideoProject,
    kind: String,
    mode: String
): DeepCoreRecipePreview {
    val recipe = recipeProject(kind, project.title)
    val current = project.scenes.size
    val recipeCount = recipe.scenes.size
    val projected = when (mode) {
        "append" -> current + recipeCount
        "defaults" -> current
        else -> recipeCount
    }
    val lines = mutableListOf<String>()
    lines += "الوصفة: ${recipeLabel(kind).ifBlank { recipe.recipeKind }} " +
        "(${recipeCount} مشهدًا جاهزًا)."
    lines += when (mode) {
        "append" -> "ستُضاف مشاهد الوصفة إلى الحالية مع حفظ ترجمة المستخدم " +
            "بإزاحتها وشعاره وبذرته وكلفةه."
        "defaults" -> "ستُطبق افتراضيات الوصفة (أسلوب/صوت/ترجمة/تصدير) " +
            "دون تغيير المشاهد الحالية."
        else -> "ستُستبدل المشاهد الحالية بمشاهد الوصفة — " +
            "الشعار والبذرة والكلفة وورقة الشخصية تُحفظ."
    }
    lines += "الناتج المتوقع: $projected مشهد " +
        "(حاليًا $current). اللقطة ستُدفع للتراجع قبل التطبيق."
    return DeepCoreRecipePreview(
        kind = recipe.recipeKind,
        label = recipeLabel(kind),
        mode = mode,
        currentScenes = current,
        recipeScenes = recipeCount,
        projectedScenes = projected,
        lines = lines.toList()
    )
}
