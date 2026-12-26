package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// Deepening pack (additive, local-only): project-wide health analysis,
// subtitle coverage per scene, assistant brief / next steps, prompt copy
// per scene, export blockers, and safe paging/chunking for smooth lists.
// Pure logic (no Android/UI deps) so it is unit-testable on the JVM.
// Every public name is prefixed with Deep* to avoid collisions.
// Integrated in 5.2 from محمد's code pack; all referenced project
// functions/fields verified against the current codebase.
// ---------------------------------------------------------------------------

enum class DeepSeverity { BLOCKER, WARNING, TIP }

data class DeepIssue(
    val severity: DeepSeverity,
    val title: String,
    val message: String,
    val sceneIndex: Int? = null,
    val section: EditorSection = EditorSection.SCENES
)

data class DeepSceneSubtitle(
    val sceneIndex: Int,
    val coveredMs: Long,
    val sceneDurationMs: Long,
    val ratio: Float, // 0f..1f of the scene covered by cues
    val cueCount: Int
)

data class DeepProjectReport(
    val readinessPercent: Int,
    val totalScenes: Int,
    val approvedCount: Int,
    val totalDurationSec: Int,
    val narrationEstimateSec: Int,
    val missingMediaScenes: List<Int>,
    val scenesWithoutPrompts: List<Int>,
    val failedQualityScenes: List<Int>,
    val unapprovedScenes: List<Int>,
    val redoScenes: List<Int>,
    val scenesWithoutSubtitles: List<Int>,
    val hasNarrationAudio: Boolean,
    val hasMusic: Boolean,
    val hasSubtitles: Boolean,
    val issues: List<DeepIssue>
)

data class DeepNextStep(
    val title: String,
    val detail: String,
    val sceneIndex: Int? = null,
    val section: EditorSection = EditorSection.SCENES
)

data class DeepPage<T>(
    val items: List<T>,
    val shownCount: Int,
    val totalCount: Int,
    val hasMore: Boolean
)

private fun deepenSceneNumbers(indices: List<Int>): String =
    indices.joinToString("، ") { (it + 1).toString() }

/** Per-scene subtitle coverage: how much of each scene's time range is
 *  actually covered by overlapping cues. */
fun deepenSubtitleCoverage(
    cues: List<SubtitleCue>,
    scenes: List<Scene>
): List<DeepSceneSubtitle> = scenes.indices.map { index ->
    val range = sceneTimeRangeMs(scenes, index)
    if (range == null) {
        DeepSceneSubtitle(index, 0L, 0L, 0f, 0)
    } else {
        val cueIdx = cueIndicesForScene(cues, scenes, index)
        var covered = 0L
        for (ci in cueIdx) {
            val cue = cues[ci]
            val start = cue.startMs.coerceAtLeast(range.first)
            val end = cue.endMs.coerceAtMost(range.second)
            if (end > start) covered += end - start
        }
        val duration = (range.second - range.first).coerceAtLeast(1L)
        DeepSceneSubtitle(
            sceneIndex = index,
            coveredMs = covered.coerceAtMost(duration),
            sceneDurationMs = duration,
            ratio = (covered.toFloat() / duration.toFloat()).coerceIn(0f, 1f),
            cueCount = cueIdx.size
        )
    }
}

fun deepenScenesWithoutSubtitles(project: VideoProject): List<Int> {
    val cues = parseSrt(project.subtitlesSrt).first
    return deepenSubtitleCoverage(cues, project.scenes)
        .filter { it.cueCount == 0 }
        .map { it.sceneIndex }
}

/** Full cohesion report: one pass that checks media, prompts, generation
 *  state, clip quality, narration length, music and subtitles together,
 *  and routes every issue to its editor section (and scene when known). */
fun analyzeProjectDeepen(project: VideoProject): DeepProjectReport {
    val cues = parseSrt(project.subtitlesSrt).first
    val coverage = deepenSubtitleCoverage(cues, project.scenes)

    val missingMedia = project.scenes.indices.filter {
        project.scenes[it].imageUri.isBlank() &&
            project.scenes[it].videoUri.isBlank()
    }
    val withoutPrompts = project.scenes.indices.filter {
        project.scenes[it].imagePrompt.isBlank() &&
            project.scenes[it].videoPrompt.isBlank()
    }
    val failedQuality = scenesWithFailedQuality(project)
    val unapproved = project.scenes.indices.filter {
        effectiveGenState(project.scenes[it]) != "approved"
    }
    val redo = project.scenes.indices.filter {
        effectiveGenState(project.scenes[it]) == "redo"
    }
    val scenesWithoutSubs = coverage
        .filter { it.cueCount == 0 }.map { it.sceneIndex }

    val totalDurationSec = project.scenes.sumOf { it.duration }
    val narrationEstimateSec = estimateSpeakingSeconds(project.narration)
    val hasNarrationAudio = project.narrationAudioUri.isNotBlank() ||
        project.voiceSegmentsJson.isNotBlank()
    val hasSubtitles = project.subtitlesSrt.isNotBlank() && cues.isNotEmpty()

    val issues = mutableListOf<DeepIssue>()
    if (project.scenes.isEmpty()) {
        issues += DeepIssue(
            DeepSeverity.BLOCKER, "لا مشاهد بعد",
            "أضف مشهدًا واحدًا على الأقل قبل أي إنتاج.",
            section = EditorSection.SCENES
        )
    }
    if (missingMedia.isNotEmpty()) {
        issues += DeepIssue(
            DeepSeverity.BLOCKER, "مشاهد بلا وسائط",
            "المشاهد ${deepenSceneNumbers(missingMedia)} بلا صورة أو فيديو مرفق.",
            sceneIndex = missingMedia.first(),
            section = EditorSection.SCENES
        )
    }
    if (failedQuality.isNotEmpty()) {
        issues += DeepIssue(
            DeepSeverity.BLOCKER, "مقاطع ضعيفة الجودة",
            "المشاهد ${deepenSceneNumbers(failedQuality)} فشلت في فحص الجودة ويُنصح بإعادة توليدها.",
            sceneIndex = failedQuality.first(),
            section = EditorSection.SCENES
        )
    }
    if (redo.isNotEmpty()) {
        issues += DeepIssue(
            DeepSeverity.WARNING, "مشاهد تحتاج إعادة توليد",
            "المشاهد ${deepenSceneNumbers(redo)} معلّمة «يحتاج إعادة».",
            sceneIndex = redo.first(),
            section = EditorSection.SCENES
        )
    }
    if (withoutPrompts.isNotEmpty()) {
        issues += DeepIssue(
            DeepSeverity.WARNING, "مشاهد بلا برومبتات",
            "المشاهد ${deepenSceneNumbers(withoutPrompts)} لا تحمل برومبت صورة ولا فيديو.",
            sceneIndex = withoutPrompts.first(),
            section = EditorSection.SCENES
        )
    }
    if (totalDurationSec > 0 &&
        narrationEstimateSec > (totalDurationSec * 5) / 4
    ) {
        issues += DeepIssue(
            DeepSeverity.WARNING, "التعليق أطول من الفيديو",
            "نص التعليق يُقدَّر بنحو $narrationEstimateSec ثانية بينما مدة المشاهد $totalDurationSec ثانية.",
            section = EditorSection.AUDIO
        )
    }
    if (project.narration.isNotBlank() && !hasNarrationAudio) {
        issues += DeepIssue(
            DeepSeverity.WARNING, "تعليق مكتوب بلا صوت",
            "كتبت نص التعليق ولم تُرفق/تولّد صوت راوٍ بعد.",
            section = EditorSection.AUDIO
        )
    }
    if (!hasSubtitles) {
        issues += DeepIssue(
            DeepSeverity.TIP, "لا ترجمة بعد",
            "ولّد الترجمة من نص التعليق أو استورد ملف SRT ثم احرقها عند التصدير إن رغبت.",
            section = EditorSection.SUBTITLES
        )
    } else if (scenesWithoutSubs.isNotEmpty()) {
        issues += DeepIssue(
            DeepSeverity.WARNING, "مشاهد بلا أسطر ترجمة",
            "المشاهد ${deepenSceneNumbers(scenesWithoutSubs)} لا تغطيها أي أسطر ترجمة.",
            sceneIndex = scenesWithoutSubs.first(),
            section = EditorSection.SUBTITLES
        )
    }
    if (project.musicAudioUri.isBlank()) {
        issues += DeepIssue(
            DeepSeverity.TIP, "لا موسيقى خلفية",
            "أرفق مقطعًا موسيقيًا أو تجاهل هذا التنبيه.",
            section = EditorSection.AUDIO
        )
    }
    if (unapproved.isNotEmpty() && project.scenes.isNotEmpty()) {
        issues += DeepIssue(
            DeepSeverity.TIP, "مشاهد غير معتمدة",
            "يوجد ${unapproved.size} مشهد لم يُعتمد في لوحة التوليد بعد.",
            sceneIndex = unapproved.first(),
            section = EditorSection.SCENES
        )
    }

    return DeepProjectReport(
        readinessPercent = projectReadinessPercent(project),
        totalScenes = project.scenes.size,
        approvedCount = approvedSceneCount(project.scenes),
        totalDurationSec = totalDurationSec,
        narrationEstimateSec = narrationEstimateSec,
        missingMediaScenes = missingMedia,
        scenesWithoutPrompts = withoutPrompts,
        failedQualityScenes = failedQuality,
        unapprovedScenes = unapproved,
        redoScenes = redo,
        scenesWithoutSubtitles = scenesWithoutSubs,
        hasNarrationAudio = hasNarrationAudio,
        hasMusic = project.musicAudioUri.isNotBlank(),
        hasSubtitles = hasSubtitles,
        issues = issues.toList()
    )
}

/** Ordered next actions derived from the report (blockers first). */
fun deepenNextSteps(project: VideoProject): List<DeepNextStep> {
    val report = analyzeProjectDeepen(project)
    if (report.issues.isEmpty()) {
        return listOf(
            DeepNextStep(
                title = "جاهز للإنتاج",
                detail = "كل الفحوص الأساسية سليمة. تابع إلى قسم التصدير.",
                section = EditorSection.EXPORT
            )
        )
    }
    return report.issues.map {
        DeepNextStep(
            title = it.title,
            detail = it.message,
            sceneIndex = it.sceneIndex,
            section = it.section
        )
    }
}

/** Arabic one-shot brief the assistant (or any screen) can speak/show. */
fun deepenAssistantBrief(project: VideoProject): String {
    val report = analyzeProjectDeepen(project)
    return buildString {
        appendLine("المشروع: ${project.title}")
        appendLine("الجاهزية العامة: ${report.readinessPercent}%")
        appendLine(
            "المشاهد: ${report.totalScenes} • معتمد منها: " +
                "${report.approvedCount} • مدة المشاهد: " +
                "${report.totalDurationSec} ثانية"
        )
        if (report.issues.isEmpty()) {
            append("لا توجد مشكلات ظاهرة. يمكنك الانتقال إلى التصدير.")
        } else {
            appendLine("أهم ما يحتاج عملًا:")
            report.issues.take(5).forEach {
                appendLine("- ${it.title}: ${it.message}")
            }
            append("ابدأ بأول عنصر وسأرافقك خطوة بخطوة.")
        }
    }.trim()
}

/** Copy-ready prompt text for one scene (for external generation). */
fun deepenScenePromptCopy(
    scene: Scene,
    sceneIndex: Int,
    styleLock: String = ""
): String = buildString {
    appendLine("المشهد ${sceneIndex + 1}: ${scene.title}")
    if (styleLock.isNotBlank()) {
        appendLine("قفل الأسلوب: ${styleLock.trim()}")
    }
    appendLine("برومبت الصورة: ${scene.imagePrompt.ifBlank { "(اكتب برومبت الصورة)" }}")
    appendLine("برومبت الفيديو: ${scene.videoPrompt.ifBlank { "(اكتب برومبت الفيديو)" }}")
    appendLine("المدة: ${scene.duration} ثانية")
    if (scene.genAspect.isNotBlank()) {
        appendLine("نسبة التوليد: ${scene.genAspect}")
    }
    if (scene.genModel.isNotBlank()) {
        appendLine("النموذج المقصود: ${scene.genModel}")
    }
    if (scene.genDurationSec > 0) {
        appendLine("مدة التوليد المقصودة: ${scene.genDurationSec} ثانية")
    }
    if (scene.needsCharacter) {
        appendLine("تنبيه: هذا مشهد شخصية — أرفق صورة مرجعية للشخصية مع البرومبت.")
    }
    if (scene.regenReason.isNotBlank()) {
        appendLine("سبب إعادة التوليد: ${scene.regenReason}")
    }
}.trim()

/** Indices of scenes not yet approved (generation board worklist). */
fun deepenPendingSceneIndices(project: VideoProject): List<Int> =
    project.scenes.indices.filter {
        effectiveGenState(project.scenes[it]) != "approved"
    }

/** Export must-not-pass blockers, from a report or directly. */
fun deepenExportBlockers(report: DeepProjectReport): List<String> =
    report.issues
        .filter { it.severity == DeepSeverity.BLOCKER }
        .map { it.message }

fun deepenExportBlockers(project: VideoProject): List<String> =
    deepenExportBlockers(analyzeProjectDeepen(project))

fun deepenIsExportReady(project: VideoProject): Boolean =
    deepenExportBlockers(project).isEmpty()

/** Safe list paging for smooth scrolling of huge projects:
 *  show pageSize * pagesShown items, never more than exist. */
fun <T> deepenPage(
    items: List<T>,
    pagesShown: Int = 1,
    pageSize: Int = 30
): DeepPage<T> {
    val safePageSize = pageSize.coerceIn(1, 200)
    val safePages = pagesShown.coerceAtLeast(1)
    val wantedLong = safePages.toLong() * safePageSize.toLong()
    val wanted = minOf(wantedLong, items.size.toLong()).toInt()
    val shown = items.take(wanted)
    return DeepPage(
        items = shown,
        shownCount = shown.size,
        totalCount = items.size,
        hasMore = shown.size < items.size
    )
}

fun deepenHasMore(totalCount: Int, shownCount: Int): Boolean =
    shownCount < totalCount

/** Index ranges for chunked background work over huge lists/texts. */
fun deepenChunkRanges(total: Int, chunkSize: Int = 500): List<IntRange> {
    if (total <= 0) return emptyList()
    val step = chunkSize.coerceAtLeast(1)
    return (0 until total step step).map {
        it..minOf(it + step - 1, total - 1)
    }
}
