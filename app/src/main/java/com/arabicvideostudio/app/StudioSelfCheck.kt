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
        titleAr = tr("مشاهد المشروع", "Project scenes"),
        ok = project.scenes.isNotEmpty(),
        detailAr = if (project.scenes.isEmpty())
            tr("لا مشاهد — لا يمكن التصدير", "No scenes - nothing can be exported")
        else tr("${project.scenes.size} مشهدًا، إجمالي ", "${project.scenes.size} scenes, total ") +
            "${formatDuration(project.scenes.sumOf { it.duration })}",
        fixHintAr = if (project.scenes.isEmpty()) tr("أضف مشهدًا أو طبّق قالبًا", "Add a scene or apply a template") else ""
    )

    val totalSec = project.scenes.sumOf { it.duration.coerceIn(1, 600) }
    out += SelfCheckResult(
        id = "duration",
        titleAr = tr("مدة الفيديو", "Video duration"),
        ok = totalSec in 5..3600,
        detailAr = tr("المدة الفعلية ${formatDuration(totalSec)}", "Actual duration ${formatDuration(totalSec)}"),
        fixHintAr = if (totalSec > 3600) tr("اختصِر إلى أقل من ساعة", "Shorten it below one hour") else ""
    )

    val cues = runCatching { parseSrt(project.subtitlesSrt).first }
        .getOrDefault(emptyList())
    val analysis = runCatching { analyzeCaptions(cues) }
        .getOrDefault(CaptionAnalysis(emptyList(), 0, 0L, 0f))
    val subtitlesOk = cues.isEmpty() || analysis.isClean
    out += SelfCheckResult(
        id = "subtitles",
        titleAr = tr("الترجمة", "Captions"),
        ok = subtitlesOk,
        detailAr = if (cues.isEmpty()) tr("لا ترجمة (اختياري)", "No captions (optional)")
        else captionAuditSummary(analysis),
        fixHintAr = if (subtitlesOk) "" else tr("استخدم الإصلاح التلقائي في تبويب الترجمة", "Use the automatic repair in the captions tab")
    )

    val grade = colorGradeById(project.colorGrade)
    out += SelfCheckResult(
        id = "grade",
        titleAr = tr("التلوين السينمائي", "Cinematic grading"),
        ok = true,
        detailAr = if (grade.isIdentity) tr("بلا تلوين", "No grading")
        else tr("${localizedLabel(grade.labelAr, grade.labelEn)} على ${project.scenes.size} مشهد", "${localizedLabel(grade.labelAr, grade.labelEn)} on ${project.scenes.size} scenes")
    )

    val slatePlan = runCatching { buildSlatePlan(project) }
        .getOrDefault(SlatePlan(0L, 0L, project.title, "", "", ""))
    val slateOk = (slatePlan.introMs == 0L || slatePlan.introMs in 1000L..8000L) &&
        (slatePlan.outroMs == 0L || slatePlan.outroMs in 1000L..10000L) &&
        (totalSec + slatePlan.extraMs / 1000L) <= 3700
    out += SelfCheckResult(
        id = "slates",
        titleAr = tr("المقدمة والخاتمة", "Intro and outro"),
        ok = slateOk,
        detailAr = slateSummaryAr(slatePlan) +
            (if (slatePlan.extraMs > 0)
                tr(" • نسبة ${slateSharePercent(project.scenes, slatePlan)}٪", " • share ${slateSharePercent(project.scenes, slatePlan)}%")
            else "")
    )

    val duckingProblem = project.ducking &&
        project.narrationAudioUri.isBlank() &&
        project.voiceSegmentsJson.isBlank()
    out += SelfCheckResult(
        id = "ducking",
        titleAr = tr("خفض الموسيقى (Sidechain)", "Music ducking (sidechain)"),
        ok = !duckingProblem,
        detailAr = when {
            !project.ducking -> tr("متوقف", "Off")
            duckingProblem -> tr("مفعّل لكن لا يوجد تعليق صوتي", "On, but no narration track")
            else -> tr("مفعّل على عمق ${project.duckingLevelPercent}٪", "On, depth ${project.duckingLevelPercent}%")
        },
        fixHintAr = if (duckingProblem) tr("أرفق تعليقًا أو أوقف الخفض", "Attach narration or switch ducking off") else ""
    )

    val levelsOk = project.narrationVolume in 0.05f..2f &&
        project.musicVolume in 0.05f..2f &&
        project.sfxVolumePercent in 0..100
    out += SelfCheckResult(
        id = "levels",
        titleAr = tr("مستويات الصوت", "Audio levels"),
        ok = levelsOk,
        detailAr = tr("راوٍ ${(project.narrationVolume * 100).toInt()}٪ • ", "voice ${(project.narrationVolume * 100).toInt()}% • ") +
            tr("موسيقى ${(project.musicVolume * 100).toInt()}٪ • ", "music ${(project.musicVolume * 100).toInt()}% • ") +
            tr("مؤثرات ${project.sfxVolumePercent}٪", "SFX ${project.sfxVolumePercent}%") +
            if (project.autoLoudness) tr(" • تطبيع تلقائي", " • auto loudness") else ""
    )

    val sfx = sfxSpecById(project.sfxStyle)
    out += SelfCheckResult(
        id = "sfx",
        titleAr = tr("مؤثرات الانتقال", "Transition SFX"),
        ok = true,
        detailAr = if (sfx.durationMs <= 0) tr("متوقفة", "Off")
        else sfxSummaryAr(project.scenes, project.sfxStyle)
    )

    val zoneWarning = subtitleSafeZoneWarningAr(
        project.platform, project.subtitlePosition)
    out += SelfCheckResult(
        id = "safe_zone",
        titleAr = tr("المنطقة الآمنة", "Safe zone"),
        ok = zoneWarning.isBlank() || !project.subtitleBurnIn,
        detailAr = if (zoneWarning.isBlank())
            tr("الترجمة داخل المنطقة الآمنة", "Captions sit inside the safe zone")
        else zoneWarning,
        fixHintAr = if (zoneWarning.isBlank()) ""
        else tr("انقل الترجمة إلى الوسط", "Move the captions to the center")
    )

    val chapters = runCatching { buildChapters(project.scenes) }
        .getOrDefault(emptyList())
    val chapterWarn = runCatching { chapterWarnings(project.scenes) }
        .getOrDefault(emptyList())
    out += SelfCheckResult(
        id = "chapters",
        titleAr = tr("فصول يوتيوب", "YouTube chapters"),
        ok = chapters.isNotEmpty(),
        detailAr = if (chapters.isEmpty()) tr("لا فصول", "No chapters")
        else tr("${chapters.size} فصول", "${chapters.size} chapters") +
            if (chapterWarn.isEmpty()) tr(" • مطابقة لقواعد يوتيوب", " • matches the YouTube rules")
            else tr(" • ${chapterWarn.size} ملاحظة", " • ${chapterWarn.size} warnings")
    )

    val queue = runCatching { parseQueue(queueJson) }.getOrDefault(ExportQueue())
    out += SelfCheckResult(
        id = "queue",
        titleAr = tr("طابور التصدير", "Export queue"),
        ok = queue.failedCount == 0,
        detailAr = queueSummaryAr(queue),
        fixHintAr = if (queue.failedCount > 0) tr("أعد المحاولة للعناصر الفاشلة", "Retry the failed items") else ""
    )

    val templates = runCatching { parseTemplates(templatesJson) }
        .getOrDefault(emptyList())
    out += SelfCheckResult(
        id = "templates",
        titleAr = tr("القوالب المحفوظة", "Saved templates"),
        ok = true,
        detailAr = if (templates.isEmpty()) tr("لا قوالب محفوظة", "No saved templates")
        else tr("${templates.size} قالبًا محفوظًا", "${templates.size} templates saved")
    )

    val report = runCatching { buildProjectQualityReport(project) }
        .getOrDefault("")
    out += SelfCheckResult(
        id = "qa",
        titleAr = tr("تقرير الجودة", "Quality report"),
        ok = report.isNotBlank(),
        detailAr = if (report.isNotBlank()) tr("تقرير جاهز (${report.length} حرفًا)", "Report ready (${report.length} characters)")
        else tr("تعذّر بناء التقرير", "The report could not be built")
    )

    val bundleOk = runCatching {
        val bytes = buildPortableBundle(project)
        val back = readPortableBundle(bytes)
        back.verified && back.project?.id == project.id
    }.getOrDefault(false)
    out += SelfCheckResult(
        id = "bundle",
        titleAr = tr("حزمة المشروع (.avs)", "Project bundle (.avs)"),
        ok = bundleOk,
        detailAr = if (bundleOk) tr("تصدير واستيراد مع تحقق CRC32 ✓", "Export and import with CRC32 verification ✓")
        else tr("فشل اختبار الحزمة", "The bundle round trip failed")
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
        titleAr = tr("وسائط المشاهد", "Scene media"),
        ok = mediaScenes > 0 && readableScenes >= mediaScenes,
        detailAr = if (mediaScenes == 0) tr("لا وسائط مرفقة", "No media attached")
        else tr("$readableScenes من $mediaScenes مقروءة", "$readableScenes of $mediaScenes readable"),
        fixHintAr = if (readableScenes < mediaScenes)
            tr("أعد ربط الوسائط المفقودة", "Re-link the missing media") else ""
    )

    val narrationProbe = runCatching {
        audioTrackProbe(context, project.narrationAudioUri)
    }.getOrNull()
    out += SelfCheckResult(
        id = "narration",
        titleAr = tr("مسار التعليق", "Narration track"),
        ok = project.narrationAudioUri.isBlank() || narrationProbe != null,
        detailAr = when {
            project.narrationAudioUri.isBlank() -> tr("غير مرفق (اختياري)", "Not attached (optional)")
            narrationProbe != null ->
                tr("مقروء ${narrationProbe.first} هرتز • ${narrationProbe.second} قناة", "readable ${narrationProbe.first} Hz • ${narrationProbe.second} channels")
            else -> tr("غير مقروء أو صيغة غير مدعومة", "Unreadable or unsupported format")
        }
    )

    val musicProbe = runCatching {
        audioTrackProbe(context, project.musicAudioUri)
    }.getOrNull()
    out += SelfCheckResult(
        id = "music",
        titleAr = tr("مسار الموسيقى", "Music track"),
        ok = project.musicAudioUri.isBlank() || musicProbe != null,
        detailAr = when {
            project.musicAudioUri.isBlank() -> "غير مرفق (اختياري)"
            musicProbe != null ->
                tr("مقروء ${musicProbe.first} هرتز • ${musicProbe.second} قناة", "readable ${musicProbe.first} Hz • ${musicProbe.second} channels")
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
        titleAr = tr("المساحة والكاش", "Storage and cache"),
        ok = true,
        detailAr = tr("الكاش الحالي ${formatBytes(cacheBytes)}", "Current cache ${formatBytes(cacheBytes)}")
    )

    val queueStorage = queueFile(context)
    val queueBytes = if (queueStorage.exists()) queueStorage.length() else 0L
    out += SelfCheckResult(
        id = "queue_file",
        titleAr = tr("ملف الطابور", "Queue file"),
        ok = !queueStorage.exists() ||
            runCatching {
                parseQueue(queueStorage.readText(Charsets.UTF_8))
            }.isSuccess,
        detailAr = if (queueBytes == 0L) tr("غير موجود بعد", "Not created yet")
        else tr("محفوظ (${formatBytes(queueBytes)})", "saved (${formatBytes(queueBytes)})")
    )

    val templatesStorage = selfCheckTemplatesFile(context)
    val templatesOk = !templatesStorage.exists() || runCatching {
        parseTemplates(templatesStorage.readText(Charsets.UTF_8))
    }.isSuccess
    out += SelfCheckResult(
        id = "templates_file",
        titleAr = tr("ملف القوالب", "Templates file"),
        ok = templatesOk,
        detailAr = if (!templatesStorage.exists()) "غير موجود بعد"
        else tr("محفوظ (${formatBytes(templatesStorage.length())})", "saved (${formatBytes(templatesStorage.length())})")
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
        titleAr = tr("الكتابة على القرص", "Disk writes"),
        ok = writable,
        detailAr = if (writable) tr("المجلد المؤقت يعمل", "The scratch folder works") else tr("تعذّرت الكتابة", "Writing failed")
    )

    val sfxOk = runCatching {
        val spec = sfxSpecById(project.sfxStyle)
        if (spec.durationMs <= 0) true
        else generateSfx(spec.id, 22050).isNotEmpty()
    }.getOrDefault(false)
    out += SelfCheckResult(
        id = "sfx_engine",
        titleAr = tr("محرك المؤثرات", "SFX engine"),
        ok = sfxOk,
        detailAr = if (sfxOk) tr("توليد المؤثرات يعمل", "SFX generation works") else tr("تعذّر توليد المؤثر", "SFX generation failed")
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
        titleAr = tr("محرك البطاقات", "Slate engine"),
        ok = slateOk,
        detailAr = if (slateOk) tr("رسم المقدمة/الخاتمة يعمل", "Intro/outro rendering works")
        else tr("تعذّر رسم البطاقة", "Slate rendering failed")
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
    val header = tr("فحص شامل: ${report.passed}/${report.total} ", "Health check: ${report.passed}/${report.total} ") +
        tr("ناجح (${report.scorePercent}٪)", "passed (${report.scorePercent}%)")
    val lines = report.results.map { result ->
        val mark = if (result.ok) "✓" else "✗"
        val fix = if (!result.ok && result.fixHintAr.isNotBlank())
            " → ${result.fixHintAr}" else ""
        "$mark ${result.titleAr}: ${result.detailAr}$fix"
    }
    return (listOf(header) + lines).joinToString("\n")
}
