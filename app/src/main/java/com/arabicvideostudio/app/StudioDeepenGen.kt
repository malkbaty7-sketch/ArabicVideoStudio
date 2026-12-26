package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// Deepening pack B — GENERATION + SMART IMPORT (additive, local-only):
// board summary, per-scene transition gates, regenerate queue, reference
// readiness, bulk-send prompt pack, smart-import review before applying,
// and generation-history statistics. Pure logic over the existing model —
// generation itself stays external; no network, no new dependencies.
// Integrated in 5.4. Verified against current code: effectiveGenState,
// canGenTransition, generationTasks/Counts, pendingPromptScenes,
// propose/applyImportMatches, IMPORT_NEW_SCENE/IMPORT_SKIP,
// sceneQualityVerdict/sceneClipQuality/clipQualityToJson, withStyleLock/
// styleLockSuffix/negativePromptText, effectiveSeed, generationStats/
// projectGenHistory/GenAttempt/genHistoryToJson, sceneReferenceReady/
// scenesMissingCharacterReference/characterReferenceUris/uriListToJson,
// regenReasonText/regenReasonKindLabel. Adaptations: the pack's
// effectiveModel/Aspect/DurationSec are effectiveGenModel/
// effectiveGenAspect/effectiveGenDurationSec in this codebase.
// ---------------------------------------------------------------------------

private fun deepenGenNumbers(indices: List<Int>): String =
    indices.joinToString("، ") { (it + 1).toString() }

// ---------- A) Board summary ----------

data class DeepGenBoard(
    val totalScenes: Int,
    val approvedCount: Int,
    val progressPercent: Int,
    val countsByState: Map<String, Int>,
    val taskCount: Int,
    val pendingPromptCount: Int,
    val nextSceneIndex: Int?,
    val failedQualityScenes: List<Int>,
    val uncheckedClipScenes: List<Int>,
    val missingReferenceScenes: List<Int>,
    val isComplete: Boolean,
    val lines: List<String>
)

fun deepenGenBoard(project: VideoProject): DeepGenBoard {
    val total = project.scenes.size
    val approved = approvedSceneCount(project.scenes)
    val counts = generationCounts(project.scenes)
    val tasks = generationTasks(project.scenes)
    val pending = pendingPromptScenes(project.scenes)
    val failed = scenesWithFailedQuality(project)
    val unchecked = scenesWithQualityVerdict(project, "unchecked")
    val missingRefs = scenesMissingCharacterReference(project)
    val lines = mutableListOf<String>()
    lines += "التقدم: $approved من $total مشهد معتمد" +
        if (total > 0) " (${approved * 100 / total}٪)" else ""
    lines += genStates.filter { (counts[it.first] ?: 0) > 0 }
        .joinToString(" • ") { "${it.second}: ${counts[it.first]}" }
        .ifBlank { "لا مشاهد بعد" }
    lines += "مهام معلّقة: ${tasks.size} • برومبتات بانتظار الإرسال: ${pending.size}"
    if (failed.isNotEmpty()) lines +=
        "مقاطع ضعيفة الجودة: ${deepenGenNumbers(failed)} — يُنصح بإعادة توليدها."
    if (unchecked.isNotEmpty()) lines +=
        "مقاطع لم تُفحص جودتها: ${deepenGenNumbers(unchecked)}."
    if (missingRefs.isNotEmpty()) lines +=
        "مشاهد شخصية بلا مرجع: ${deepenGenNumbers(missingRefs)} — " +
            "أرفق صورة مرجعية قبل الإرسال."
    return DeepGenBoard(
        totalScenes = total,
        approvedCount = approved,
        progressPercent = if (total == 0) 0 else approved * 100 / total,
        countsByState = counts,
        taskCount = tasks.size,
        pendingPromptCount = pending.size,
        nextSceneIndex = nextIncompleteSceneIndex(project.scenes),
        failedQualityScenes = failed,
        uncheckedClipScenes = unchecked,
        missingReferenceScenes = missingRefs,
        isComplete = total > 0 && tasks.isEmpty(),
        lines = lines.toList()
    )
}

// ---------- B) Transition gates (why a scene cannot advance) ----------

data class DeepGenGate(
    val sceneIndex: Int,
    val state: String,
    val nextState: String?,
    val canAdvance: Boolean,
    val blockers: List<String>
)

/** The natural next state in the pipeline for [state], or null at the end. */
fun deepenGenNextState(state: String): String? = when (state) {
    "idea" -> "prompt_ready"
    "prompt_ready" -> "awaiting"
    "awaiting" -> "imported"
    "imported" -> "checked"
    "checked" -> "approved"
    "redo" -> "prompt_ready"
    else -> null // approved
}

fun deepenGenGate(project: VideoProject, sceneIndex: Int): DeepGenGate? {
    val scene = project.scenes.getOrNull(sceneIndex) ?: return null
    val state = effectiveGenState(scene)
    val next = deepenGenNextState(state)
    val blockers = mutableListOf<String>()
    when (state) {
        "idea" -> {
            if (scene.imagePrompt.isBlank() && scene.videoPrompt.isBlank())
                blockers += "لا برومبت صورة ولا فيديو بعد"
        }
        "prompt_ready", "redo" -> {
            if (!sceneReferenceReady(project, scene))
                blockers += "مشهد شخصية بلا صورة مرجعية"
            if (scene.imagePrompt.isBlank() && scene.videoPrompt.isBlank())
                blockers += "البرومبتات فارغة"
        }
        "awaiting" -> {
            if (scene.videoUri.isBlank() && scene.imageUri.isBlank())
                blockers += "بانتظار عودة المقطع من المنصة الخارجية"
        }
        "imported" -> {
            if (sceneQualityVerdict(scene) == "unchecked")
                blockers += "جودة المقطع لم تُفحص بعد"
            if (sceneQualityVerdict(scene) == "poor")
                blockers += "جودة المقطع ضعيفة — إعادة توليد أولى من الاعتماد"
        }
        "checked" -> {
            if (sceneQualityVerdict(scene) == "poor")
                blockers += "جودة ضعيفة رغم الفحص"
            if (scene.videoUri.isBlank() && scene.imageUri.isBlank())
                blockers += "لا وسائط مرفقة للاعتماد"
        }
    }
    if (next != null && !canGenTransition(state, next))
        blockers += "الانتقال إلى «${genStateLabel(next)}» غير مسموح من «${genStateLabel(state)}»"
    return DeepGenGate(
        sceneIndex = sceneIndex,
        state = state,
        nextState = next,
        canAdvance = next != null && blockers.isEmpty(),
        blockers = blockers.toList()
    )
}

fun deepenGenBlockedScenes(project: VideoProject): List<DeepGenGate> =
    project.scenes.indices.mapNotNull { deepenGenGate(project, it) }
        .filter { it.nextState != null && it.blockers.isNotEmpty() }

// ---------- C) Regenerate queue ----------

data class DeepGenRegenItem(
    val sceneIndex: Int,
    val title: String,
    val reasonKind: String,
    val reasonLabel: String,
    val reasonText: String,
    val qualityVerdict: String
)

fun deepenGenRegenQueue(project: VideoProject): List<DeepGenRegenItem> {
    val redo = project.scenes.indices.filter {
        effectiveGenState(project.scenes[it]) == "redo" }
    val failedNotRedo = scenesWithFailedQuality(project)
        .filter { it !in redo }
    return (redo + failedNotRedo).sorted().map { index ->
        val scene = project.scenes[index]
        DeepGenRegenItem(
            sceneIndex = index,
            title = scene.title,
            reasonKind = scene.regenReasonKind.ifBlank {
                if (index in failedNotRedo) "quality" else "manual" },
            reasonLabel = regenReasonKindLabel(
                scene.regenReasonKind.ifBlank {
                    if (index in failedNotRedo) "quality" else "manual" }),
            reasonText = regenReasonText(scene).ifBlank {
                if (index in failedNotRedo)
                    "جودة ضعيفة: " +
                        (sceneClipQuality(scene)?.let {
                            clipQualitySummary(it) } ?: "")
                else "يحتاج إعادة توليد" },
            qualityVerdict = sceneQualityVerdict(scene)
        )
    }
}

// ---------- D) Reference readiness ----------

data class DeepGenReferences(
    val characterReferenceCount: Int,
    val scenesNeedingCharacter: Int,
    val missingScenes: List<Int>,
    val placeReferenceCount: Int,
    val styleReferenceCount: Int,
    val ready: Boolean,
    val lines: List<String>
)

fun deepenGenReferences(project: VideoProject): DeepGenReferences {
    val charRefs = characterReferenceUris(project).size
    val needing = project.scenes.count { it.needsCharacter }
    val missing = scenesMissingCharacterReference(project)
    val place = project.scenes.count { it.refPlaceUri.isNotBlank() }
    val style = project.scenes.count { it.refStyleUri.isNotBlank() }
    val lines = mutableListOf<String>()
    lines += "مراجع شخصية للمشروع: $charRefs من $MAX_CHARACTER_REFERENCES • " +
        "مشاهد شخصية: $needing"
    lines += "مراجع مكان: $place • مراجع أسلوب: $style"
    lines += if (missing.isEmpty())
        "كل مشاهد الشخصية لها مرجع جاهز للإرفاق مع البرومبت."
    else
        "مشاهد بلا مرجع شخصية: ${deepenGenNumbers(missing)} — " +
            "أرفق مرجعًا للمشهد أو للمشروع قبل الإرسال."
    return DeepGenReferences(
        characterReferenceCount = charRefs,
        scenesNeedingCharacter = needing,
        missingScenes = missing,
        placeReferenceCount = place,
        styleReferenceCount = style,
        ready = missing.isEmpty(),
        lines = lines.toList()
    )
}

// ---------- E) Bulk-send prompt pack ----------

/** Copy-ready pack for every scene still to send (idea/prompt-ready/redo),
 *  with locked style injected, generation settings, negative prompt and
 *  reference reminders. Empty when nothing is pending. */
fun deepenGenBulkSendText(project: VideoProject): String {
    val pending = pendingPromptScenes(project.scenes)
    if (pending.isEmpty()) return ""
    val sb = StringBuilder()
    sb.appendLine("إرسال جماعي للتوليد الخارجي: ${project.title} " +
        "(${pending.size} مشهد)")
    val sheet = characterSheetText(project)
    if (sheet.isNotBlank()) {
        sb.appendLine("== ورقة ثبات الشخصية ==")
        sb.appendLine(sheet)
    }
    val lock = styleLockText(project)
    if (lock.isNotBlank()) {
        sb.appendLine("== قفل الأسلوب ==")
        sb.appendLine(lock)
    }
    if (characterReferenceUris(project).isNotEmpty()) {
        sb.appendLine("مراجع الشخصية: ارفع صور المراجع المحفوظة " +
            "(${characterReferenceUris(project).size}) مع كل مشهد شخصية.")
    }
    pending.forEach { index ->
        val scene = project.scenes[index]
        sb.appendLine()
        sb.appendLine("== المشهد ${index + 1}: ${scene.title} " +
            "(${genStateLabel(effectiveGenState(scene))}) ==")
        sb.appendLine("برومبت الصورة: " + withStyleLock(
            scene.imagePrompt.ifBlank { buildImagePrompt(project, scene) },
            project))
        sb.appendLine("برومبت الفيديو: " + withStyleLock(
            scene.videoPrompt.ifBlank { buildVideoPrompt(project, scene) },
            project))
        sb.appendLine("إعدادات: " + generationSettingsText(project, scene) +
            " • النموذج: " +
            effectiveGenModel(project, scene).ifBlank { "افتراضي المنصة" } +
            " • النسبة: ${effectiveGenAspect(project, scene)}" +
            " • المدة: ${effectiveGenDurationSec(scene)}ث" +
            effectiveSeed(project, scene).takeIf { it.isNotBlank() }
                ?.let { " • البذرة: $it" }.orEmpty())
        if (scene.needsCharacter) sb.appendLine(
            if (sceneReferenceReady(project, scene))
                "تنبيه: مشهد شخصية — أرفق الصورة المرجعية مع البرومبت."
            else
                "تنبيه: مشهد شخصية بلا مرجع بعد — أرفق مرجعًا أولًا.")
        sb.appendLine("البرومبت السلبي: " + negativePromptText(project))
        if (regenReasonText(scene).isNotBlank())
            sb.appendLine("سبب إعادة التوليد: " + regenReasonText(scene))
    }
    return sb.toString().trim()
}

// ---------- F) Smart-import review (before applying) ----------

data class DeepGenImportReview(
    val clipCount: Int,
    val toExistingScenes: Int,
    val toNewScenes: Int,
    val skipped: Int,
    val duplicateTargets: List<Int>,
    val lowConfidenceClips: List<Int>,
    val clipsWithoutFilenameNumber: List<Int>,
    val approvedTargets: List<Int>,
    val summary: String,
    val warnings: List<String>
)

/** Review proposed matches + current assignments before applyImportMatches.
 *  [assignments] defaults to the proposed scene indices. */
fun deepenGenImportReview(
    scenes: List<Scene>,
    clips: List<ImportClipCandidate>,
    assignments: List<Int> = proposeImportMatches(scenes, clips)
        .map { it.sceneIndex }
): DeepGenImportReview {
    val matches = proposeImportMatches(scenes, clips)
    val duplicates = assignments.filter { it >= 0 }
        .groupBy { it }.filterValues { it.size > 1 }.keys.sorted()
    val lowConfidence = matches.filter { it.confidence < 70 }
        .map { it.clipIndex }
    val withoutNumber = clips.indices.filter {
        sceneNumberFromFilename(clips[it].displayName) == null }
    val approvedTargets = assignments.filter {
        it in scenes.indices &&
            effectiveGenState(scenes[it]) == "approved" }.distinct()
    val warnings = mutableListOf<String>()
    if (duplicates.isNotEmpty()) warnings +=
        "أكثر من مقطع موجّه للمشاهد ${deepenGenNumbers(duplicates)} — " +
            "الأخير يبقى والأسبق يدخل سجل المشهد."
    if (lowConfidence.isNotEmpty()) warnings +=
        "مقاطع بثقة مطابقة منخفضة: " +
            lowConfidence.joinToString("، ") { (it + 1).toString() } +
            " — راجعها يدويًا قبل الربط."
    if (approvedTargets.isNotEmpty()) warnings +=
        "مقاطع موجّهة لمشاهد معتمدة ${deepenGenNumbers(approvedTargets)} — " +
            "ستستبدل مقاطعها المعتمدة وتعيدها للفحص."
    if (withoutNumber.isNotEmpty()) warnings +=
        "${withoutNumber.size} مقطع بلا رقم مشهد في اسمه — " +
            "طُوبق بالمدة/الترتيب فقط."
    val toExisting = assignments.count { it in scenes.indices }
    val toNew = assignments.count { it == IMPORT_NEW_SCENE }
    val skipped = assignments.count { it == IMPORT_SKIP }
    val summary = "مراجعة الاستيراد: ${clips.size} مقطعًا ← " +
        "$toExisting لمشاهد موجودة، $toNew لمشاهد جديدة، $skipped متخطًّى."
    return DeepGenImportReview(
        clipCount = clips.size,
        toExistingScenes = toExisting,
        toNewScenes = toNew,
        skipped = skipped,
        duplicateTargets = duplicates,
        lowConfidenceClips = lowConfidence,
        clipsWithoutFilenameNumber = withoutNumber,
        approvedTargets = approvedTargets,
        summary = summary,
        warnings = warnings.toList()
    )
}

// ---------- G) Generation-history statistics ----------

data class DeepGenStatsSummary(
    val attempts: Int,
    val approved: Int,
    val rejected: Int,
    val pending: Int,
    val successRatePercent: Int,
    val avgWaitLabel: String,
    val lines: List<String>
)

fun deepenGenStatsSummary(project: VideoProject): DeepGenStatsSummary {
    val attempts = projectGenHistory(project)
    val stats = generationStats(attempts)
    val lines = mutableListOf<String>()
    if (stats.attempts == 0) {
        lines += "لا محاولات توليد مسجلة بعد — تُسجَّل تلقائيًا عند " +
            "الإرسال والاستيراد والاعتماد."
    } else {
        lines += "محاولات: ${stats.attempts} • معتمدة: ${stats.approved} • " +
            "مرفوضة: ${stats.rejected} • قيد الانتظار: ${stats.pending}"
        lines += "نسبة النجاح: ${stats.successRatePercent}٪ • " +
            "متوسط الانتظار: ${formatWaitMs(stats.avgWaitMs)}"
        if (stats.attemptsByPlatform.isNotEmpty()) lines +=
            "حسب المنصة: " + stats.attemptsByPlatform.entries
                .joinToString(" • ") { "${it.key}: ${it.value}" }
        if (stats.costByCurrency.isNotEmpty()) lines +=
            "كلفة مدخلة: " + stats.costByCurrency.entries
                .joinToString(" + ") { formatCost(it.value, it.key) }
    }
    return DeepGenStatsSummary(
        attempts = stats.attempts,
        approved = stats.approved,
        rejected = stats.rejected,
        pending = stats.pending,
        successRatePercent = stats.successRatePercent,
        avgWaitLabel = formatWaitMs(stats.avgWaitMs),
        lines = lines.toList()
    )
}
