package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// StudioAssistantPro — turns the local assistant from a text responder into
// something that inspects the *real* project and offers one-tap repairs.
// Pure Kotlin, unit-tested; every fix is a plain VideoProject transformation
// that the editor can push through its undo history.
// ---------------------------------------------------------------------------

/** Severity order used for sorting: 3 = blocking, 2 = hurts quality, 1 = polish. */
const val ISSUE_SEVERITY_HIGH = 3
const val ISSUE_SEVERITY_MEDIUM = 2
const val ISSUE_SEVERITY_LOW = 1

/** Fix identifiers, stable strings so the UI and chat can reference them. */
object AssistantFixes {
    const val FILL_PROMPTS = "fill_prompts"
    const val FIX_SUBTITLES = "fix_subtitles"
    const val ENABLE_DUCKING = "enable_ducking"
    const val FAST_EXPORT = "fast_export"
    const val BALANCE_SCENE_DURATIONS = "balance_scene_durations"
    const val ADD_MISSING_SCENE_TEXT = "add_missing_scene_text"
}

/** One detected problem with the fix that resolves it. */
data class AssistantIssue(
    val id: String,
    val fixId: String,
    val severity: Int,
    val count: Int,
    val titleAr: String,
    val titleEn: String,
    val detailAr: String
)

/**
 * Audits a project and returns actionable issues, most important first.
 * Only conditions the app can actually repair produce an issue, so a "fix"
 * button always changes something visible.
 */
fun analyzeProjectIssues(
    project: VideoProject,
    rules: CaptionRules = CaptionRules()
): List<AssistantIssue> {
    val issues = mutableListOf<AssistantIssue>()
    val scenes = project.scenes

    if (scenes.isEmpty()) {
        issues += AssistantIssue(
            id = "no_scenes",
            fixId = "",
            severity = ISSUE_SEVERITY_HIGH,
            count = 1,
            titleAr = tr("المشروع بلا مشاهد", "The project has no scenes"),
            titleEn = "The project has no scenes",
            detailAr = tr("أضف مشاهد أو طبّق وصفة توليد قبل الإنتاج",
                "Add scenes or apply a generation recipe before producing"))
        return issues
    }

    val missingPrompts = scenes.count { it.videoPrompt.isBlank() }
    if (missingPrompts > 0) {
        issues += AssistantIssue(
            id = "missing_prompts",
            fixId = AssistantFixes.FILL_PROMPTS,
            severity = ISSUE_SEVERITY_HIGH,
            count = missingPrompts,
            titleAr = tr("$missingPrompts مشاهد بلا برومبت فيديو",
                "$missingPrompts scenes without a video prompt"),
            titleEn = "$missingPrompts scenes without a video prompt",
            detailAr = tr(
                "الإصلاح يبني برومبتًا من عنوان المشهد وقفل الأسلوب",
                "The repair builds a prompt from the scene title and the style lock"))
    }

    val withoutMedia = scenes.count {
        it.videoUri.isBlank() && it.imageUri.isBlank()
    }
    if (withoutMedia > 0) {
        issues += AssistantIssue(
            id = "missing_media",
            fixId = "",
            severity = ISSUE_SEVERITY_MEDIUM,
            count = withoutMedia,
            titleAr = tr("$withoutMedia مشاهد بلا وسائط",
                "$withoutMedia scenes have no media"),
            titleEn = "$withoutMedia scenes without media",
            detailAr = tr(
                "ولّد المقاطع من البرومبتات أو استوردها من الاستيراد الذكي",
                "Generate the clips from the prompts or import them from smart import"))
    }

    val cues = runCatching { parseSrt(project.subtitlesSrt).first }
        .getOrDefault(emptyList())
    val audit = analyzeCaptions(cues, rules)
    if (audit.issues.isNotEmpty()) {
        issues += AssistantIssue(
            id = "caption_issues",
            fixId = AssistantFixes.FIX_SUBTITLES,
            severity = ISSUE_SEVERITY_MEDIUM,
            count = audit.issues.size,
            titleAr = tr("${audit.issues.size} ملاحظة في الترجمة",
                "${audit.issues.size} caption issues"),
            titleEn = "${audit.issues.size} caption problems",
            detailAr = audit.issues.first().messageAr
        )
    }
    if (cues.isEmpty() && project.narration.isNotBlank()) {
        issues += AssistantIssue(
            id = "no_subtitles",
            fixId = AssistantFixes.FIX_SUBTITLES,
            severity = ISSUE_SEVERITY_MEDIUM,
            count = 1,
            titleAr = tr("تعليق موجود بلا ترجمة",
                "Narration exists without captions"),
            titleEn = "Narration exists but no captions",
            detailAr = tr("الإصلاح يبني ترجمة موقوتة من نص التعليق",
                "The repair builds timed captions from the narration text"))
    }

    if (!project.ducking && project.musicVolume > 0f) {
        issues += AssistantIssue(
            id = "no_ducking",
            fixId = AssistantFixes.ENABLE_DUCKING,
            severity = ISSUE_SEVERITY_LOW,
            count = 1,
            titleAr = tr("الموسيقى بلا خفض تلقائي عند الكلام",
                "Music without automatic ducking under speech"),
            titleEn = "Music is not ducked under speech",
            detailAr = tr("التفعيل يجعل الموسيقى تنخفض أثناء الراوي فقط",
                "Enabling it drops the music only while the narrator speaks"))
    }

    if (project.renderMode != "fast") {
        issues += AssistantIssue(
            id = "slow_render",
            fixId = AssistantFixes.FAST_EXPORT,
            severity = ISSUE_SEVERITY_LOW,
            count = 1,
            titleAr = tr("وضع الإنتاج الحالي أبطأ من اللازم",
                "The current production mode is slower than needed"),
            titleEn = "Render mode is slower than needed",
            detailAr = tr("التحويل إلى الوضع السريع 720p يقلل وقت التصدير",
                "Switching to the fast 720p mode cuts the export time"))
    }

    val silents = scenes.count { it.voiceText.isBlank() }
    if (silents > 0) {
        issues += AssistantIssue(
            id = "silent_scenes",
            fixId = AssistantFixes.ADD_MISSING_SCENE_TEXT,
            severity = ISSUE_SEVERITY_LOW,
            count = silents,
            titleAr = tr("$silents مشاهد بلا نص تعليق",
                "$silents scenes have no narration text"),
            titleEn = "$silents scenes without narration text",
            detailAr = tr("الإصلاح يكتب سطر تعليق مبدئيًا يمكنك تعديله",
                "The repair writes a starter narration line you can edit"))
    }

    val shortest = scenes.minOfOrNull { it.duration } ?: 0
    if (shortest < 2) {
        issues += AssistantIssue(
            id = "short_scenes",
            fixId = AssistantFixes.BALANCE_SCENE_DURATIONS,
            severity = ISSUE_SEVERITY_LOW,
            count = scenes.count { it.duration < 2 },
            titleAr = tr("مشاهد أقصر من ثانيتين",
                "Scenes shorter than two seconds"),
            titleEn = "Scenes shorter than 2 seconds",
            detailAr = tr("الرفع إلى ثانيتين يمنع وميض المشهد في التصدير",
                "Raising them to two seconds prevents a flashing scene in export"))
    }

    return issues.sortedByDescending { it.severity }
}

/**
 * Applies one fix and returns the new project. Unknown fix ids return the
 * same project unchanged, so a stale UI button can never corrupt data.
 */
fun applyAssistantFix(
    project: VideoProject,
    fixId: String,
    rules: CaptionRules = CaptionRules()
): VideoProject = when (fixId) {
    AssistantFixes.FILL_PROMPTS -> {
        val filled = project.scenes.mapIndexed { index, scene ->
            if (scene.videoPrompt.isNotBlank()) scene else scene.copy(
                videoPrompt = buildAssistantPrompt(project, scene, index),
                imagePrompt = scene.imagePrompt.ifBlank {
                    buildAssistantImagePrompt(project, scene, index) },
                genState = scene.genState.ifBlank { "prompt_ready" })
        }
        project.copy(scenes = filled, updatedAt = System.currentTimeMillis())
    }
    AssistantFixes.FIX_SUBTITLES -> {
        val parsed = runCatching { parseSrt(project.subtitlesSrt).first }
            .getOrDefault(emptyList())
        val source = if (parsed.isNotEmpty()) parsed else narrationToCues(
            project.narration,
            project.scenes.sumOf { it.duration }.coerceAtLeast(1))
        val fixed = autoFixCaptions(source, rules).cues
        project.copy(
            subtitlesSrt = formatSrt(fixed),
            subtitleBurnIn = project.subtitleBurnIn || fixed.isNotEmpty(),
            updatedAt = System.currentTimeMillis())
    }
    AssistantFixes.ENABLE_DUCKING ->
        project.copy(ducking = true, updatedAt = System.currentTimeMillis())
    AssistantFixes.FAST_EXPORT -> applyRenderMode(project, "fast")
    AssistantFixes.BALANCE_SCENE_DURATIONS -> project.copy(
        scenes = project.scenes.map {
            if (it.duration < 2) it.copy(duration = 2) else it },
        updatedAt = System.currentTimeMillis())
    AssistantFixes.ADD_MISSING_SCENE_TEXT -> project.copy(
        scenes = project.scenes.mapIndexed { index, scene ->
            if (scene.voiceText.isNotBlank()) scene else scene.copy(
                voiceText = "المشهد ${index + 1}: ${scene.title} — " +
                    "نكمل الحكاية في السطور التالية.")
        },
        updatedAt = System.currentTimeMillis())
    else -> project
}

/** Builds a usable video prompt from the scene + project locks. */
fun buildAssistantPrompt(
    project: VideoProject,
    scene: Scene,
    index: Int
): String = buildString {
    append("حركة كاميرا سينمائية ناعمة حول «${scene.title}»")
    append(" — لقطة ${index + 1} من ${project.scenes.size}")
    if (project.style.isNotBlank()) append(" — أسلوب: ${project.style}")
    if (project.eraEnvironment.isNotBlank()) append(" — بيئة: ${project.eraEnvironment}")
    if (project.styleLock.isNotBlank()) append(". قفل الأسلوب: ${project.styleLock}")
    if (project.forbiddenElements.isNotBlank()) {
        append(". تجنّب: ${project.forbiddenElements}")
    }
    append(". تكوين ${if (project.platform.contains("9:16")) "عمودي 9:16" else "أفقي 16:9"}")
}

/** Image counterpart of [buildAssistantPrompt]. */
fun buildAssistantImagePrompt(
    project: VideoProject,
    scene: Scene,
    index: Int
): String = buildString {
    append("لقطة سينمائية ${index + 1}: ${scene.title}")
    if (project.style.isNotBlank()) append(" — ${project.style}")
    if (project.colorPalette.isNotBlank()) append(" — ألوان: ${project.colorPalette}")
    append(" — ${if (project.platform.contains("9:16")) "عمودي 9:16" else "أفقي 16:9"}")
}

/** Chat-ready Arabic summary of the audit. */
fun assistantIssuesReply(
    projectTitle: String,
    issues: List<AssistantIssue>
): String {
    if (issues.isEmpty()) {
        return tr("فحصت مشروع «$projectTitle»: لا ملاحظات. " +
            "المشاهد والبرومبتات والترجمة والصوت جاهزة للإنتاج.",
            "I checked \"$projectTitle\": no issues. Scenes, prompts, " +
                "captions and audio are ready to produce.")
    }
    val builder = StringBuilder(
        tr("فحصت مشروع «$projectTitle» ووجدت " +
            "${issues.size} ملاحظة:\n",
            "I checked \"$projectTitle\" and found " +
                "${issues.size} issues:\n"))
    issues.take(5).forEach { issue ->
        builder.appendLine("• ${issue.titleAr} — ${issue.detailAr}")
    }
    val auto = issues.count { it.fixId.isNotBlank() }
    if (auto > 0) {
        builder.append(tr(
            "يمكنني إصلاح $auto منها بنقرة واحدة من اللوحة.",
            "I can repair $auto of them in one tap from the panel."))
    }
    return builder.toString()
}

/** Fixes the user can apply in one tap, resolved from the current audit. */
fun oneTapFixIds(issues: List<AssistantIssue>): List<String> =
    issues.mapNotNull { it.fixId }.filter { it.isNotBlank() }.distinct()

/**
 * Applies every automatic fix in order, returning the new project and how many
 * fixes actually changed something. Used by the "أصلح كل شيء" button.
 */
fun applyAllAssistantFixes(
    project: VideoProject,
    issues: List<AssistantIssue>,
    rules: CaptionRules = CaptionRules()
): Pair<VideoProject, Int> {
    var current = project
    var applied = 0
    oneTapFixIds(issues).forEach { fixId ->
        val next = applyAssistantFix(current, fixId, rules)
        if (next != current) {
            current = next
            applied++
        }
    }
    return current to applied
}
