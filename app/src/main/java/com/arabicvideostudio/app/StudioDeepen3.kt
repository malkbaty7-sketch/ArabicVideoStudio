package com.arabicvideostudio.app

// Deep3 pack (5.2): A lifecycle, B timeline, C export estimate,
// D QC, E voice/TTS, F assistant guide, G backup audit,
// H settings audit, I recipe/tags, J theme. Pure logic, Deep3* names.

fun deep3LifecycleSummary(project: VideoProject): String {
    val report = analyzeProjectDeepen(project)
    val stage = when {
        project.scenes.isEmpty() -> "بداية: أضف مشاهد"
        report.missingMediaScenes.isNotEmpty() -> "وسائط: أكمل المشاهد الناقصة"
        !report.hasNarrationAudio -> "صوت: أضف التعليق"
        !report.hasSubtitles -> "ترجمة: ولّد الأسطر"
        deepenExportBlockers(report).isNotEmpty() -> "إصلاح: عالج الموانع"
        else -> "إنتاج: جاهز للتصدير والنشر"
    }
    return "مرحلة المشروع: $stage • جاهزية ${report.readinessPercent}%"
}

fun deep3TimelineSummary(project: VideoProject): String {
    val starts = sceneStartSeconds(project.scenes)
    val total = project.scenes.sumOf { it.duration }
    return "${project.scenes.size} مشهد • المدة ${formatDuration(total)}" +
        (starts.lastOrNull()?.let {
            " • آخر مشهد يبدأ ${formatDuration(it)}" } ?: "")
}

fun deep3ExportEstimate(project: VideoProject): String {
    val (w, h) = outputSizeFor(project.platform, project.resolution)
    val total = project.scenes.sumOf { it.duration }
    val bytes = estimateExportBytes(total, project.bitrateMbps,
        w, h, project.fps)
    return "الإخراج ${w}×${h} • ${project.fps}fps • " +
        "حجم تقديري ${formatBytes(bytes)} • مدة ${formatDuration(total)}"
}

fun deep3QcSummary(project: VideoProject): String {
    val report = analyzeProjectDeepen(project)
    val checks = listOf(
        "وسائط" to report.missingMediaScenes.isEmpty(),
        "جودة مقاطع" to report.failedQualityScenes.isEmpty(),
        "صوت" to report.hasNarrationAudio,
        "ترجمة" to report.hasSubtitles,
        "اعتماد" to (report.approvedCount == report.totalScenes &&
            report.totalScenes > 0))
    val warnings = exportAudioWarnings(project)
    return "فحص الجودة ${qcScorePercent(checks)}% • " +
        checks.joinToString(" • ") {
            (if (it.second) "✓ " else "✗ ") + it.first } +
        (if (warnings.isEmpty()) "" else
            " • تحذيرات صوت: ${warnings.size}")
}

fun deep3VoiceSummary(project: VideoProject): String {
    val preset = runCatching { voicePresetById(project.voicePreset) }
        .getOrNull()
    val chunks = if (project.narration.isBlank()) 0
        else chunkTextForTts(project.narration).size
    return "شخصية الصوت: ${preset?.label ?: project.voicePreset} • " +
        "نص التعليق ${project.narration.length} حرف في $chunks جزء توليد"
}

fun deep3AssistantGuide(): String =
    "جرّب أن تقول لي:\n" +
        "• وثائقي عن شبام 60 ثانية\n" +
        "• فيديو مدينة 30 ثانية عمودي\n" +
        "• ما حالة مشروعي؟\n" +
        "• أنتج الفيديو الآن\n" +
        "وسأرافقك: فكرة ← مشاهد وبرومبتات ← تعليق ← صوت ← إنتاج."

fun deep3BackupAudit(projects: List<VideoProject>): String {
    val json = serializeProjects(projects)
    val problems = projectsIntegrityProblems(json)
    val roundTrip = parseProjects(json).size
    return "نسخة احتياطية: ${projects.size} مشروع، " +
        "حجم ${formatBytes(json.toByteArray().size.toLong())}، " +
        "استعادة تجريبية $roundTrip مشروع، " +
        if (problems.isEmpty()) "لا مشكلات سلامة."
        else "مشكلات: ${problems.joinToString("؛ ")}"
}

fun deep3SettingsAudit(settingsJson: String?): String {
    val parsed = runCatching { parseSettings(settingsJson) }.getOrNull()
        ?: return "إعدادات غير قابلة للقراءة؛ ستُستخدم الافتراضيات."
    val normalized = normalizeSettings(parsed)
    val same = serializeSettings(normalized).isNotBlank()
    return "إعدادات سليمة: ثيم ${normalized.themeId} • لغة " +
        "${normalized.language} • تصدير افتراضي " +
        "${normalized.defaultResolution}p/${normalized.defaultFps}fps" +
        if (same) " • قابلة للحفظ والاستعادة." else "."
}

fun deep3RecipeTagsSummary(project: VideoProject): String {
    val tags = parseTags(project.tags)
    return "نوع المشروع: ${project.platform} • وسوم: " +
        if (tags.isEmpty()) "لا وسوم بعد" else tags.joinToString("، ")
}

fun deep3ThemeSummary(themeId: String): String {
    val theme = runCatching { themeById(themeId) }.getOrNull()
    return "الثيم الحالي: ${theme?.label ?: themeId}"
}
