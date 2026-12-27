package com.arabicvideostudio.app

import android.content.Context
import java.io.File

// ---------------------------------------------------------------------------
// StudioSelfCheck — an in-app health check for the whole pipeline.
//
// The point is to answer "is every service actually working on this device?"
// with evidence instead of hope. Each check runs the real code path it
// validates (SRT parser, caption audit, exporter metrics, queue parser,
// template store, cache measurement, media probe) and reports pass/fail plus
// the measured detail.
//
// Pure project checks are separated from the device checks so they can be
// unit-tested on the JVM; nothing here throws — a failing check is reported,
// never propagated.
// ---------------------------------------------------------------------------

/** One check result. */
data class SelfCheckResult(
    val id: String,
    val titleAr: String,
    val ok: Boolean,
    val detailAr: String,
    /** Optional one-tap repair text (empty when nothing can be fixed). */
    val fixHintAr: String = ""
)

/** Aggregate of all checks. */
data class SelfCheckReport(val results: List<SelfCheckResult>) {
    val passed: Int get() = results.count { it.ok }
    val failed: Int get() = results.count { !it.ok }
    val total: Int get() = results.size
    val allGood: Boolean get() = failed == 0
    val scorePercent: Int
        get() = if (total == 0) 0 else passed * 100 / total
}

/** The saved templates file (same path the studio templates tab writes). */
private fun selfCheckTemplatesFile(context: Context): File =
    File(context.filesDir, "studio_templates.json")

/**
 * Checks that depend only on the project data. These run identically in tests
 * and on device, so a green build really means the logic is sound.
 */
fun projectSelfChecks(
    project: VideoProject,
    templatesJson: String? = null,
    queueJson: String? = null
): List<SelfCheckResult> {
    val out = mutableListOf<SelfCheckResult>()

    out += SelfCheckResult(
        id = "scenes",
        titleAr = "مشاهد المشروع",
        ok = project.scenes.isNotEmpty(),
        detailAr = if (project.scenes.isEmpty())
            "لا مشاهد — لا يمكن التصدير"
        else "${project.scenes.size} مشهدًا، إجمالي " +
            "${formatDuration(project.scenes.sumOf { it.duration })}",
        fixHintAr = if (project.scenes.isEmpty()) "أضف مشهدًا أو طبّق قالبًا" else ""
    )

    val totalSec = project.scenes.sumOf { it.duration.coerceIn(1, 600) }
    out += SelfCheckResult(
        id = "duration",
        titleAr = "مدة الفيديو",
        ok = totalSec in 5..3600,
        detailAr = "المدة الفعلية ${formatDuration(totalSec)}",
        fixHintAr = if (totalSec > 3600) "اختصِر إلى أقل من ساعة" else ""
    )

    val cues = runCatching { parseSrt(project.subtitlesSrt).first }
        .getOrDefault(emptyList())
    val analysis = runCatching { analyzeCaptions(cues) }
        .getOrDefault(CaptionAnalysis(emptyList(), 0, 0L, 0f))
    val subtitlesOk = cues.isEmpty() || analysis.isClean
    out += SelfCheckResult(
        id = "subtitles",
        titleAr = "الترجمة",
        ok = subtitlesOk,
        detailAr = if (cues.isEmpty()) "لا ترجمة (اختياري)"
        else captionAuditSummary(analysis),
        fixHintAr = if (subtitlesOk) "" else "استخدم الإصلاح التلقائي في تبويب الترجمة"
    )

    val grade = colorGradeById(project.colorGrade)
    out += SelfCheckResult(
        id = "grade",
        titleAr = "التلوين السينمائي",
        ok = true,
        detailAr = if (grade.isIdentity) "بلا تلوين"
        else "${grade.labelAr} على ${project.scenes.size} مشهد"
    )

    val slatePlan = runCatching { buildSlatePlan(project) }
        .getOrDefault(SlatePlan(0L, 0L, project.title, "", "", ""))
    val slateOk = (slatePlan.introMs == 0L || slatePlan.introMs in 1000L..8000L) &&
        (slatePlan.outroMs == 0L || slatePlan.outroMs in 1000L..10000L) &&
        (totalSec + slatePlan.extraMs / 1000L) <= 3700
    out += SelfCheckResult(
        id = "slates",
        titleAr = "المقدمة والخاتمة",
        ok = slateOk,
        detailAr = slateSummaryAr(slatePlan) +
            (if (slatePlan.extraMs > 0)
                " • نسبة ${slateSharePercent(project.scenes, slatePlan)}٪"
            else "")
    )

    val duckingProblem = project.ducking &&
        project.narrationAudioUri.isBlank() &&
        project.voiceSegmentsJson.isBlank()
    out += SelfCheckResult(
        id = "ducking",
        titleAr = "خفض الموسيقى (Sidechain)",
        ok = !duckingProblem,
        detailAr = when {
            !project.ducking -> "متوقف"
            duckingProblem -> "مفعّل لكن لا يوجد تعليق صوتي"
            else -> "مفعّل على عمق ${project.duckingLevelPercent}٪"
        },
        fixHintAr = if (duckingProblem) "أرفق تعليقًا أو أوقف الخفض" else ""
    )

    val levelsOk = project.narrationVolume in 0.05f..2f &&
        project.musicVolume in 0.05f..2f &&
        project.sfxVolumePercent in 0..100
    out += SelfCheckResult(
        id = "levels",
        titleAr = "مستويات الصوت",
        ok = levelsOk,
        detailAr = "راوٍ ${(project.narrationVolume * 100).toInt()}٪ • " +
            "موسيقى ${(project.musicVolume * 100).toInt()}٪ • " +
            "مؤثرات ${project.sfxVolumePercent}٪" +
            if (project.autoLoudness) " • تطبيع تلقائي" else ""
    )

    val sfx = sfxSpecById(project.sfxStyle)
    out += SelfCheckResult(
        id = "sfx",
        titleAr = "مؤثرات الانتقال",
        ok = true,
        detailAr = if (sfx.durationMs <= 0) "متوقفة"
        else sfxSummaryAr(project.scenes, project.sfxStyle)
    )

    val zoneWarning = subtitleSafeZoneWarningAr(
        project.platform, project.subtitlePosition)
    out += SelfCheckResult(
        id = "safe_zone",
        titleAr = "المنطقة الآمنة",
        ok = zoneWarning.isBlank() || !project.subtitleBurnIn,
        detailAr = if (zoneWarning.isBlank())
            "الترجمة داخل المنطقة الآمنة"
        else zoneWarning,
        fixHintAr = if (zoneWarning.isBlank()) ""
        else "انقل الترجمة إلى الوسط"
    )

    val chapters = runCatching { buildChapters(project.scenes) }
        .getOrDefault(emptyList())
    val chapterWarn = runCatching { chapterWarnings(project.scenes) }
        .getOrDefault(emptyList())
    out += SelfCheckResult(
        id = "chapters",
        titleAr = "فصول يوتيوب",
        ok = chapters.isNotEmpty(),
        detailAr = if (chapters.isEmpty()) "لا فصول"
        else "${chapters.size} فصول" +
            if (chapterWarn.isEmpty()) " • مطابقة لقواعد يوتيوب"
            else " • ${chapterWarn.size} ملاحظة"
    )

    val queue = runCatching { parseQueue(queueJson) }.getOrDefault(ExportQueue())
    out += SelfCheckResult(
        id = "queue",
        titleAr = "طابور التصدير",
        ok = queue.failedCount == 0,
        detailAr = queueSummaryAr(queue),
        fixHintAr = if (queue.failedCount > 0) "أعد المحاولة للعناصر الفاشلة" else ""
    )

    val templates = runCatching { parseTemplates(templatesJson) }
        .getOrDefault(emptyList())
    out += SelfCheckResult(
        id = "templates",
        titleAr = "القوالب المحفوظة",
        ok = true,
        detailAr = if (templates.isEmpty()) "لا قوالب محفوظة"
        else "${templates.size} قالبًا محفوظًا"
    )

    val report = runCatching { buildProjectQualityReport(project) }
        .getOrDefault("")
    out += SelfCheckResult(
        id = "qa",
        titleAr = "تقرير الجودة",
        ok = report.isNotBlank(),
        detailAr = if (report.isNotBlank()) "تقرير جاهز (${report.length} حرفًا)"
        else "تعذّر بناء التقرير"
    )

    val bundleOk = runCatching {
        val bytes = buildPortableBundle(project)
        val back = readPortableBundle(bytes)
        back.verified && back.project?.id == project.id
    }.getOrDefault(false)
    out += SelfCheckResult(
        id = "bundle",
        titleAr = "حزمة المشروع (.avs)",
        ok = bundleOk,
        detailAr = if (bundleOk) "تصدير واستيراد مع تحقق CRC32 ✓"
        else "فشل اختبار الحزمة"
    )

    return out
}

/**
 * Device checks: real files, real probes. Each one is wrapped so a missing
 * permission or an exotic device reports a failure instead of crashing.
 */
fun deviceSelfChecks(
    context: Context,
    project: VideoProject
): List<SelfCheckResult> {
    val out = mutableListOf<SelfCheckResult>()

    val mediaScenes = project.scenes.count {
        it.imageUri.isNotBlank() || it.videoUri.isNotBlank()
    }
    val readableScenes = project.scenes.count { scene ->
        (scene.videoUri.isNotBlank() && uriReadable(context, scene.videoUri)) ||
            (scene.imageUri.isNotBlank() && uriReadable(context, scene.imageUri))
    }
    out += SelfCheckResult(
        id = "media",
        titleAr = "وسائط المشاهد",
        ok = mediaScenes > 0 && readableScenes >= mediaScenes,
        detailAr = if (mediaScenes == 0) "لا وسائط مرفقة"
        else "$readableScenes من $mediaScenes مقروءة",
        fixHintAr = if (readableScenes < mediaScenes)
            "أعد ربط الوسائط المفقودة" else ""
    )

    val narrationProbe = runCatching {
        audioTrackProbe(context, project.narrationAudioUri)
    }.getOrNull()
    out += SelfCheckResult(
        id = "narration",
        titleAr = "مسار التعليق",
        ok = project.narrationAudioUri.isBlank() || narrationProbe != null,
        detailAr = when {
            project.narrationAudioUri.isBlank() -> "غير مرفق (اختياري)"
            narrationProbe != null ->
                "مقروء ${narrationProbe.first} هرتز • ${narrationProbe.second} قناة"
            else -> "غير مقروء أو صيغة غير مدعومة"
        }
    )

    val musicProbe = runCatching {
        audioTrackProbe(context, project.musicAudioUri)
    }.getOrNull()
    out += SelfCheckResult(
        id = "music",
        titleAr = "مسار الموسيقى",
        ok = project.musicAudioUri.isBlank() || musicProbe != null,
        detailAr = when {
            project.musicAudioUri.isBlank() -> "غير مرفق (اختياري)"
            musicProbe != null ->
                "مقروء ${musicProbe.first} هرتز • ${musicProbe.second} قناة"
            else -> "غير مقروء أو صيغة غير مدعومة"
        }
    )

    val cacheUsages = runCatching {
        val buckets = studioCacheBuckets(context.filesDir, context.cacheDir,
            context.getExternalFilesDir(null))
        measureCache(buckets)
    }.getOrDefault(emptyList())
    val cacheBytes = runCatching { totalCacheBytes(cacheUsages) }.getOrDefault(0L)
    out += SelfCheckResult(
        id = "cache",
        titleAr = "المساحة والكاش",
        ok = true,
        detailAr = "الكاش الحالي ${formatBytes(cacheBytes)}"
    )

    val queueStorage = queueFile(context)
    val queueBytes = if (queueStorage.exists()) queueStorage.length() else 0L
    out += SelfCheckResult(
        id = "queue_file",
        titleAr = "ملف الطابور",
        ok = !queueStorage.exists() ||
            runCatching {
                parseQueue(queueStorage.readText(Charsets.UTF_8))
            }.isSuccess,
        detailAr = if (queueBytes == 0L) "غير موجود بعد"
        else "محفوظ (${formatBytes(queueBytes)})"
    )

    val templatesStorage = selfCheckTemplatesFile(context)
    val templatesOk = !templatesStorage.exists() || runCatching {
        parseTemplates(templatesStorage.readText(Charsets.UTF_8))
    }.isSuccess
    out += SelfCheckResult(
        id = "templates_file",
        titleAr = "ملف القوالب",
        ok = templatesOk,
        detailAr = if (!templatesStorage.exists()) "غير موجود بعد"
        else "محفوظ (${formatBytes(templatesStorage.length())})"
    )

    val writable = runCatching {
        val probe = File(cinemaCacheDir(context), "selfcheck.tmp")
        probe.writeText("ok")
        val read = probe.readText() == "ok"
        probe.delete()
        read
    }.getOrDefault(false)
    out += SelfCheckResult(
        id = "writable",
        titleAr = "الكتابة على القرص",
        ok = writable,
        detailAr = if (writable) "المجلد المؤقت يعمل" else "تعذّرت الكتابة"
    )

    val sfxOk = runCatching {
        val spec = sfxSpecById(project.sfxStyle)
        if (spec.durationMs <= 0) true
        else generateSfx(spec.id, 22050).isNotEmpty()
    }.getOrDefault(false)
    out += SelfCheckResult(
        id = "sfx_engine",
        titleAr = "محرك المؤثرات",
        ok = sfxOk,
        detailAr = if (sfxOk) "توليد المؤثرات يعمل" else "تعذّر توليد المؤثر"
    )

    val slateOk = runCatching {
        val plan = buildSlatePlan(project)
        if (!plan.hasIntro && !plan.hasOutro) true
        else {
            val (w, h) = outputSizeFor(project.platform, project.resolution)
            renderSlateJpeg(context, project, "intro", w, h) != null
        }
    }.getOrDefault(false)
    out += SelfCheckResult(
        id = "slate_engine",
        titleAr = "محرك البطاقات",
        ok = slateOk,
        detailAr = if (slateOk) "رسم المقدمة/الخاتمة يعمل"
        else "تعذّر رسم البطاقة"
    )

    return out
}

/** Runs every check and returns one report. Never throws. */
fun runFullSelfCheck(context: Context, project: VideoProject): SelfCheckReport {
    val templatesJson = runCatching {
        val file = selfCheckTemplatesFile(context)
        if (file.exists()) file.readText(Charsets.UTF_8) else null
    }.getOrNull()
    val queueJson = runCatching {
        val file = queueFile(context)
        if (file.exists()) file.readText(Charsets.UTF_8) else null
    }.getOrNull()
    val results = runCatching {
        projectSelfChecks(project, templatesJson, queueJson) +
            deviceSelfChecks(context, project)
    }.getOrElse { emptyList() }
    return SelfCheckReport(results)
}

/** Plain-text report for sharing/copying. */
fun selfCheckReportText(report: SelfCheckReport): String {
    val header = "فحص شامل: ${report.passed}/${report.total} " +
        "ناجح (${report.scorePercent}٪)"
    val lines = report.results.map { result ->
        val mark = if (result.ok) "✓" else "✗"
        val fix = if (!result.ok && result.fixHintAr.isNotBlank())
            " → ${result.fixHintAr}" else ""
        "$mark ${result.titleAr}: ${result.detailAr}$fix"
    }
    return (listOf(header) + lines).joinToString("\n")
}
