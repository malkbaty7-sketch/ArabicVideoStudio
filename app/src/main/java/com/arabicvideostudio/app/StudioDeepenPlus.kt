package com.arabicvideostudio.app

// DeepPlus pack (5.2): A scene readiness, B voice coverage, C subtitle
// advice, D export advice by device tier, E publishing checklist,
// F integrity summary, G generation summary, H import summary,
// I motion summary, J project search ranking, K assistant plan brief.
// Pure logic, DeepPlus* names, local-only.

data class DeepPlusAdvice(val title: String, val detail: String,
    val section: EditorSection = EditorSection.EXPORT)

fun deepPlusSceneReadiness(project: VideoProject): List<DeepPlusAdvice> {
    val report = analyzeProjectDeepen(project)
    val out = mutableListOf<DeepPlusAdvice>()
    out += DeepPlusAdvice("جاهزية المشاهد",
        "معتمد ${report.approvedCount}/${report.totalScenes} • " +
            "بلا وسائط ${report.missingMediaScenes.size} • " +
            "يحتاج إعادة ${report.redoScenes.size}",
        EditorSection.SCENES)
    val tasks = runCatching { generationTasks(project.scenes) }
        .getOrDefault(emptyList())
    if (tasks.isNotEmpty()) out += DeepPlusAdvice("مهام توليد معلّقة",
        "${tasks.size} مهمة بانتظار توليد أو استيراد.",
        EditorSection.SCENES)
    val motion = project.scenes.count {
        runCatching { sceneHasAdvancedMotion(it) }.getOrDefault(false) }
    out += DeepPlusAdvice("حركة متقدمة",
        "$motion من ${project.scenes.size} مشهد بحركة متقدمة.",
        EditorSection.SCENES)
    return out
}

fun deepPlusVoiceCoverage(project: VideoProject): DeepPlusAdvice {
    val segments = parseVoiceSegments(project.voiceSegmentsJson)
    val covered = segments.map { it.sceneId }.toSet()
    val missing = project.scenes.filter { it.id !in covered }
    return DeepPlusAdvice("تغطية الصوت",
        when {
            project.narrationAudioUri.isNotBlank() ->
                "تعليق رئيسي مرفق + ${segments.size} مقطع صوت مشهد."
            segments.isNotEmpty() ->
                "${segments.size} مقطع صوت يغطي ${covered.size} مشهد، " +
                    "و${missing.size} مشهد بلا صوت خاص."
            else -> "لا صوت بعد: سجّل صوتك أو ولّد تعليقًا محليًا."
        }, EditorSection.AUDIO)
}

fun deepPlusSubtitleAdvice(project: VideoProject): DeepPlusAdvice {
    val without = deepenScenesWithoutSubtitles(project)
    return DeepPlusAdvice("الترجمة",
        when {
            project.subtitlesSrt.isBlank() ->
                "لا ترجمة بعد. ولّدها من التعليق بضغطة."
            without.isNotEmpty() ->
                "${without.size} مشهد بلا أسطر ترجمة."
            project.subtitleBurnIn -> "ترجمة كاملة ومحروقة عند التصدير."
            else -> "ترجمة كاملة؛ فعّل الحرق إن أردتها داخل الفيديو."
        }, EditorSection.SUBTITLES)
}

fun deepPlusExportAdvice(project: VideoProject,
                         profile: DeviceProfile): DeepPlusAdvice {
    val blockers = deepenExportBlockers(project)
    val detail = buildString {
        append(profile.tierLabel).append(" • ")
        append("المقترح: ${profile.recommendedResolution}p/" +
            "${profile.recommendedFps}fps/${profile.recommendedRenderMode}")
        append(" • الحالي: ${project.resolution}p/${project.fps}fps/" +
            project.renderMode)
        if (blockers.isNotEmpty())
            append(" • موانع: ${blockers.size}")
        else append(" • لا موانع إنتاج")
    }
    return DeepPlusAdvice("نصيحة التصدير لجهازك", detail,
        EditorSection.EXPORT)
}

fun deepPlusPublishingChecklist(project: VideoProject): List<String> {
    val report = analyzeProjectDeepen(project)
    return listOf(
        (if (report.missingMediaScenes.isEmpty()) "✓" else "✗") +
            " وسائط كل المشاهد مرفقة",
        (if (report.hasNarrationAudio) "✓" else "✗") + " صوت التعليق جاهز",
        (if (report.hasSubtitles) "✓" else "✗") + " الترجمة جاهزة",
        (if (report.hasMusic) "✓" else "○") + " موسيقى خلفية (اختيارية)",
        (if (report.failedQualityScenes.isEmpty()) "✓" else "✗") +
            " لا مقاطع ضعيفة الجودة",
        (if (report.approvedCount == report.totalScenes &&
            report.totalScenes > 0) "✓" else "○") +
            " كل المشاهد معتمدة توليديًا",
        "○ عنوان ووصف ووسوم قبل الرفع",
        "○ إفصاح محتوى ذكاء اصطناعي عند النشر إن لزم")
}

fun deepPlusIntegritySummary(projects: List<VideoProject>): String {
    val scenes = projects.sumOf { it.scenes.size }
    val missing = projects.sumOf { p ->
        p.scenes.count { it.imageUri.isBlank() && it.videoUri.isBlank() } }
    val dupIds = projects.size - projects.map { it.id }.toSet().size
    return "مشاريع: ${projects.size} • مشاهد: $scenes • " +
        "مشاهد بلا وسائط: $missing • معرّفات مكررة: $dupIds • " +
        "محلي ١٠٠٪ بلا إنترنت"
}

fun deepPlusImportSummary(scenes: List<Scene>,
                          clips: List<ImportClipCandidate>): String {
    if (clips.isEmpty()) return "لا مقاطع للاستيراد."
    val matches = proposeImportMatches(scenes, clips)
    val high = matches.count { it.confidence >= 90 }
    return "${clips.size} مقطع: ${matches.size} مطابقة مقترحة " +
        "($high بثقة عالية)، والباقي مشاهد جديدة بعد معاينتك."
}

fun deepPlusSearchRank(projects: List<VideoProject>,
                       query: String): List<VideoProject> {
    val q = normalizeAssistantText(query)
    if (q.isBlank()) return projects
    fun score(p: VideoProject): Int {
        var s = 0
        if (normalizeAssistantText(p.title).contains(q)) s += 10
        if (normalizeAssistantText(p.tags).contains(q)) s += 5
        if (normalizeAssistantText(p.narration).contains(q)) s += 3
        if (p.scenes.any {
                normalizeAssistantText(it.title).contains(q) }) s += 2
        return s
    }
    return projects.map { it to score(it) }.filter { it.second > 0 }
        .sortedByDescending { it.second }.map { it.first }
}

fun deepPlusPlanBrief(plan: AssistantPlan): String =
    "${plan.label} • ${plan.topic.ifBlank { "بلا موضوع بعد" }} • " +
        "${plan.durationSec} ثانية" +
        (if (plan.sceneCount > 0) " • ${plan.sceneCount} مشهد" else "") +
        (if (plan.subtitles) " • ترجمة مفعّلة" else "")
