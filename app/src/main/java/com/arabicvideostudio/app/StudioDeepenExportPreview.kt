package com.arabicvideostudio.app

// Deepening pack C — EXPORT PERFORMANCE + PREVIEW only (additive, local):
// render-mode comparison, device-aware recommendation, expected-output
// contract, pure preflight, smoothed ETA/notification decisions,
// render-cache reuse plan, rich preview timeline and preview audit.
// Encoding still runs through ExportService/Media3. Pure logic.

private fun deepenExportNumbers(indices: List<Int>): String =
    indices.joinToString("، ") { (it + 1).toString() }

// ---------- A) Render-mode comparison + recommendation ----------

data class DeepExportModeOption(
    val mode: String,
    val label: String,
    val resolution: String,
    val fps: Int,
    val bitrateMbps: Int,
    val width: Int,
    val height: Int,
    val estimatedSeconds: Int,
    val estimatedBytes: Long,
    val estimatedBytesLabel: String
)

fun deepenExportCompareModes(project: VideoProject): List<DeepExportModeOption> {
    val totalSec = project.scenes.sumOf { it.duration }
    return listOf("fast", "balanced", "max").map { mode ->
        val applied = applyRenderMode(project, mode)
        val size = outputSizeFor(applied.platform, applied.resolution)
        val bytes = estimateExportBytes(
            durationSec = totalSec,
            bitrateMbps = applied.bitrateMbps,
            width = size.first,
            height = size.second,
            fps = applied.fps
        )
        DeepExportModeOption(
            mode = mode,
            label = renderModeLabel(mode),
            resolution = applied.resolution,
            fps = applied.fps,
            bitrateMbps = applied.bitrateMbps,
            width = size.first,
            height = size.second,
            estimatedSeconds = estimateRenderSeconds(
                totalSec, size.first, size.second, applied.fps, mode
            ),
            estimatedBytes = bytes,
            estimatedBytesLabel = formatBytes(bytes)
        )
    }
}

data class DeepExportModeAdvice(val mode: String, val reason: String)

fun deepenExportRecommendedMode(
    project: VideoProject,
    tier: DeviceTier
): DeepExportModeAdvice {
    val totalSec = project.scenes.sumOf { it.duration }
    val sceneCount = project.scenes.size
    return when (tier) {
        DeviceTier.WEAK -> DeepExportModeAdvice(
            "fast",
            "جهاز اقتصادي: وضع سريع 720p لحماية الحرارة والبطارية وإتمام الإنتاج."
        )
        DeviceTier.MEDIUM ->
            if (totalSec >= 300 || sceneCount >= 40) {
                DeepExportModeAdvice(
                    "fast",
                    "مشروع طويل/كبير على جهاز متوسط: الوضع السريع يختصر زمن الإنتاج كثيرًا."
                )
            } else {
                DeepExportModeAdvice(
                    "balanced",
                    "جهاز متوسط ومشروع عادي: توازن بين الجودة والزمن."
                )
            }
        DeviceTier.STRONG ->
            if (totalSec <= 120) {
                DeepExportModeAdvice(
                    "max",
                    "جهاز قوي ومشروع قصير: الجودة القصوى متاحة بأمان."
                )
            } else {
                DeepExportModeAdvice(
                    "balanced",
                    "جهاز قوي لكن المشروع طويل: المتوازن يوفّر زمنًا وحرارة بجودة عالية."
                )
            }
    }
}

// ---------- B) Expected-output contract ----------

data class DeepExportExpected(
    val width: Int,
    val height: Int,
    val resolution: String,
    val fps: Int,
    val bitrateMbps: Int,
    val totalDurationSec: Int,
    val estimatedBytes: Long,
    val estimatedLabel: String,
    val minBytesToPass: Long
)

fun deepenExportExpected(project: VideoProject): DeepExportExpected {
    val size = outputSizeFor(project.platform, project.resolution)
    val totalSec = project.scenes.sumOf { it.duration }
    val bytes = estimateExportBytes(
        totalSec, project.bitrateMbps, size.first, size.second, project.fps
    )
    return DeepExportExpected(
        width = size.first,
        height = size.second,
        resolution = project.resolution,
        fps = project.fps,
        bitrateMbps = project.bitrateMbps,
        totalDurationSec = totalSec,
        estimatedBytes = bytes,
        estimatedLabel = formatBytes(bytes),
        minBytesToPass = maxOf(bytes / 20L, 10_000L)
    )
}

// ---------- C) Pure preflight deepening ----------

data class DeepExportPreflightDeep(
    val blockers: List<String>,
    val warnings: List<String>,
    val checks: List<Pair<String, Boolean>>,
    val checkPercent: Int,
    val estimatedBytes: Long,
    val estimatedLabel: String
)

fun deepenExportPreflightDeep(
    project: VideoProject,
    freeBytes: Long? = null,
    hasEncoder: Boolean? = null
): DeepExportPreflightDeep {
    val expected = deepenExportExpected(project)
    val totalSec = expected.totalDurationSec
    val missingMedia = project.scenes.indices.filter {
        project.scenes[it].imageUri.isBlank() &&
            project.scenes[it].videoUri.isBlank()
    }
    val usable = project.scenes.size - missingMedia.size
    val failed = scenesWithFailedQuality(project)
    val unapproved = project.scenes.indices.filter {
        effectiveGenState(project.scenes[it]) != "approved"
    }

    val blockers = mutableListOf<String>()
    if (project.scenes.isEmpty()) {
        blockers += "لا توجد مشاهد في المشروع؛ أضف مشهدًا واحدًا على الأقل."
    }
    if (project.scenes.isNotEmpty() && usable == 0) {
        blockers += "لا يوجد أي مشهد صالح (الكل بلا وسائط) — أرفق وسائط قبل التصدير."
    }
    if (freeBytes != null && freeBytes >= 0 &&
        expected.estimatedBytes > freeBytes) {
        blockers += "مساحة غير كافية: التقدير ${expected.estimatedLabel} " +
            "والمتاح ${formatBytes(freeBytes)}."
    }
    if (hasEncoder == false) {
        blockers += "لا مرمّز H.264 متاحًا على الجهاز بهذه المواصفات."
    }

    val warnings = mutableListOf<String>()
    if (missingMedia.isNotEmpty()) {
        warnings += "مشاهد بلا وسائط لن تُنتج: ${deepenExportNumbers(missingMedia)}."
    }
    if (failed.isNotEmpty()) {
        warnings += "مقاطع بجودة ضعيفة ستُنتج كما هي: ${deepenExportNumbers(failed)}."
    }
    if (unapproved.isNotEmpty() && project.scenes.isNotEmpty()) {
        warnings += "يوجد ${unapproved.size} مشهد غير معتمد في لوحة التوليد — " +
            "سيُنتج رغم ذلك؛ راجع QC إن لم تقصد."
    }
    if (project.fps !in listOf(24, 30)) {
        warnings += "معدل الإطارات (${project.fps}) غير قياسي؛ القياسي 24 أو 30."
    }
    if (project.resolution !in listOf("720", "1080")) {
        warnings += "الدقة (${project.resolution}) غير قياسية وستقع على 1080."
    }
    if (project.bitrateMbps == 0) {
        warnings += "معدل البت تلقائي (افتراضي المرمّز) — الحجم التقديري تقريبي."
    }
    if (totalSec > 900) {
        warnings += "فيديو طويل (أكثر من 15 دقيقة): توقع حرارة وجهد بطارية كبيرين."
    }
    if (project.scenes.size > 35) {
        warnings += "عدد مشاهد كبير (${project.scenes.size}) — " +
            "فكّر بتصدير سريع 720p أولًا للمعاينة."
    }

    val storageOk = freeBytes == null || freeBytes < 0 ||
        expected.estimatedBytes <= freeBytes
    val checks = listOf(
        "يوجد مشهد واحد على الأقل" to project.scenes.isNotEmpty(),
        "يوجد مشهد صالح واحد على الأقل" to (usable > 0),
        "كل المشاهد لها وسائط" to
            (project.scenes.isNotEmpty() && missingMedia.isEmpty()),
        "لا مقاطع بجودة ضعيفة" to failed.isEmpty(),
        "إعدادات قياسية (دقة/إطارات/تخطيط)" to (
            project.fps in listOf(24, 30) &&
                project.resolution in listOf("720", "1080") &&
                project.frameLayout in listOf("crop", "fit", "stretch")
            ),
        "المساحة التقديرية كافية" to storageOk,
        "مرمّز H.264 متاح" to (hasEncoder != false)
    )

    return DeepExportPreflightDeep(
        blockers = blockers.toList(),
        warnings = warnings.toList(),
        checks = checks,
        checkPercent = qcScorePercent(checks),
        estimatedBytes = expected.estimatedBytes,
        estimatedLabel = expected.estimatedLabel
    )
}

// ---------- D) Progress, ETA smoothing, notification throttle ----------

data class DeepExportEta(
    val phaseLabel: String,
    val progress: Int?,
    val processedSec: Float,
    val totalDurationSec: Int,
    val etaSec: Int?,
    val speedFactor: Float?,
    val isComplete: Boolean
)

fun deepenExportEta(
    elapsedMs: Long,
    progress: Int?,
    durationSec: Int,
    previousEtaSec: Int? = null
): DeepExportEta {
    val raw = exportEtaSeconds(elapsedMs, progress)
    val eta = smoothEtaSeconds(previousEtaSec, raw)
    val processed = if (progress == null) 0f
    else durationSec * progress.coerceIn(0, 100) / 100f
    val phase = when {
        progress == null -> "تجهيز الوسائط"
        progress <= 0 -> "بدء الإنتاج"
        progress < 100 -> "جارٍ إنتاج الفيديو"
        else -> "اكتمل الإنتاج — فحص الملف الناتج"
    }
    return DeepExportEta(
        phaseLabel = phase,
        progress = progress,
        processedSec = processed,
        totalDurationSec = durationSec,
        etaSec = eta,
        speedFactor = renderSpeedFactor(elapsedMs, progress, durationSec),
        isComplete = (progress ?: 0) >= 100
    )
}

fun deepenExportShouldNotify(
    lastUpdateMs: Long,
    nowMs: Long,
    progress: Int?
): Boolean = shouldUpdateNotification(lastUpdateMs, nowMs, progress)

// ---------- E) Render-cache reuse plan ----------

data class DeepExportCachePlan(
    val hash: String,
    val canReuse: Boolean,
    val reason: String
)

fun deepenExportCachePlan(
    project: VideoProject,
    mediaSizes: List<Long>,
    cachedHash: String?,
    cachedPathBlank: Boolean,
    cachedFileExists: Boolean
): DeepExportCachePlan {
    val hash = renderInputHash(project, mediaSizes)
    return when {
        cachedHash.isNullOrBlank() -> DeepExportCachePlan(
            hash, false, "لا كاش سابق لهذا المشروع."
        )
        cachedHash != hash -> DeepExportCachePlan(
            hash, false,
            "تغيرت الإدخالات (مشاهد/وسائط/إعدادات) منذ آخر إنتاج."
        )
        cachedPathBlank -> DeepExportCachePlan(
            hash, false, "البصمة مطابقة لكن مسار النسخة الجاهزة مفقود."
        )
        !cachedFileExists -> DeepExportCachePlan(
            hash, false, "البصمة مطابقة لكن ملف النسخة الجاهزة حُذف."
        )
        else -> DeepExportCachePlan(
            hash, true, "البصمة مطابقة والنسخة الجاهزة موجودة — أعد استخدامها."
        )
    }
}

// ---------- F) Preview timeline ----------

data class DeepPreviewFrame(
    val sceneIndex: Int,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long,
    val mediaUri: String,
    val mediaKind: String,
    val hasMedia: Boolean,
    val cueText: String,
    val stateLabel: String
)

fun deepenPreviewTimeline(
    project: VideoProject,
    cues: List<SubtitleCue> = parseSrt(project.subtitlesSrt).first
): List<DeepPreviewFrame> {
    return storyboardFrames(project.scenes).map { frame ->
        val scene = project.scenes[frame.sceneIndex]
        val chosenUri: String
        val kind: String
        if (scene.preferredMedia == "image") {
            if (scene.imageUri.isNotBlank()) {
                chosenUri = scene.imageUri; kind = "صورة"
            } else if (scene.videoUri.isNotBlank()) {
                chosenUri = scene.videoUri; kind = "فيديو"
            } else {
                chosenUri = ""; kind = "بلا وسائط"
            }
        } else {
            if (scene.videoUri.isNotBlank()) {
                chosenUri = scene.videoUri; kind = "فيديو"
            } else if (scene.imageUri.isNotBlank()) {
                chosenUri = scene.imageUri; kind = "صورة"
            } else {
                chosenUri = ""; kind = "بلا وسائط"
            }
        }
        val cueText = cueIndicesForScene(cues, project.scenes, frame.sceneIndex)
            .joinToString(" ") {
                cues[it].text.replace('\n', ' ').trim()
            }.trim()
        DeepPreviewFrame(
            sceneIndex = frame.sceneIndex,
            title = scene.title,
            startMs = frame.startMs,
            endMs = frame.endMs,
            durationMs = frame.endMs - frame.startMs,
            mediaUri = chosenUri,
            mediaKind = kind,
            hasMedia = chosenUri.isNotBlank(),
            cueText = cueText,
            stateLabel = genStateLabel(effectiveGenState(scene))
        )
    }
}

fun deepenPreviewAtSecond(project: VideoProject, second: Int): Int? =
    storyboardSceneAt(project.scenes, second.coerceAtLeast(0) * 1000L)

fun deepenPreviewProgress(project: VideoProject, timeMs: Long): Float =
    storyboardProgress(project.scenes, timeMs)

fun deepenPreviewJumpToScene(project: VideoProject, sceneIndex: Int): Long {
    val frames = storyboardFrames(project.scenes)
    if (frames.isEmpty()) return 0L
    return frames[sceneIndex.coerceIn(0, frames.lastIndex)].startMs
}

fun deepenPreviewCueTextAt(cues: List<SubtitleCue>, timeMs: Long): String =
    storyboardCueAt(cues, timeMs)?.text?.replace('\n', ' ')?.trim() ?: ""

fun deepenPreviewScaledDurations(
    project: VideoProject,
    speed: Float
): List<Long> {
    val safeSpeed = speed.coerceIn(0.25f, 4f)
    return storyboardFrames(project.scenes).map {
        ((it.endMs - it.startMs) / safeSpeed).toLong().coerceAtLeast(1L)
    }
}

fun deepenPreviewTotalMs(project: VideoProject): Long =
    storyboardTotalMs(project.scenes)

// ---------- G) Preview audit ----------

data class DeepPreviewAudit(
    val totalScenes: Int,
    val totalMs: Long,
    val framesWithMedia: Int,
    val missingMediaScenes: List<Int>,
    val framesWithCues: Int,
    val missingCueScenes: List<Int>,
    val longestSceneIndex: Int?,
    val lines: List<String>
)

fun deepenPreviewAudit(
    project: VideoProject,
    cues: List<SubtitleCue> = parseSrt(project.subtitlesSrt).first
): DeepPreviewAudit {
    val timeline = deepenPreviewTimeline(project, cues)
    val missingMedia = timeline.filter { !it.hasMedia }.map { it.sceneIndex }
    val missingCues = timeline.filter { it.cueText.isBlank() }
        .map { it.sceneIndex }
    val longest = timeline.maxByOrNull { it.durationMs }?.sceneIndex
    val totalMs = deepenPreviewTotalMs(project)
    val totalSec = (totalMs / 1000L).toInt()
    val narrationEst = estimateSpeakingSeconds(project.narration)

    val lines = mutableListOf<String>()
    lines += "المدة الكلية للمعاينة: ${formatDuration(totalSec)} " +
        "(${project.scenes.size} مشهد)."
    if (missingMedia.isNotEmpty()) {
        lines += "مشاهد ستظهر فارغة في المعاينة: " +
            "${deepenExportNumbers(missingMedia)}."
    }
    if (cues.isNotEmpty() && missingCues.isNotEmpty()) {
        lines += "مشاهد بلا ترجمة ظاهرة: ${deepenExportNumbers(missingCues)}."
    }
    if (narrationEst > 0 && totalSec > 0 &&
        narrationEst > (totalSec * 5) / 4) {
        lines += "التعليق التقديري (${narrationEst}ث) أطول من مدة المعاينة " +
            "(${totalSec}ث) — راجع مدد المشاهد أو النص."
    }
    longest?.let {
        lines += "أطول مشهد في المعاينة: ${project.scenes[it].title}."
    }

    return DeepPreviewAudit(
        totalScenes = project.scenes.size,
        totalMs = totalMs,
        framesWithMedia = timeline.count { it.hasMedia },
        missingMediaScenes = missingMedia,
        framesWithCues = timeline.count { it.cueText.isNotBlank() },
        missingCueScenes = missingCues,
        longestSceneIndex = longest,
        lines = lines.toList()
    )
}

// ---------- H) Combined summary ----------

data class DeepExportPreviewSummary(
    val blockers: List<String>,
    val warnings: List<String>,
    val checkPercent: Int,
    val previewFrames: Int,
    val previewMissingMedia: Int,
    val modeAdvice: DeepExportModeAdvice,
    val estimatedSecondsForAdvice: Int,
    val lines: List<String>
)

fun deepenExportPreviewSummary(
    project: VideoProject,
    tier: DeviceTier,
    freeBytes: Long? = null,
    hasEncoder: Boolean? = null
): DeepExportPreviewSummary {
    val preflight = deepenExportPreflightDeep(project, freeBytes, hasEncoder)
    val audit = deepenPreviewAudit(project)
    val advice = deepenExportRecommendedMode(project, tier)
    val options = deepenExportCompareModes(project)
    val adviceSeconds = options.firstOrNull { it.mode == advice.mode }
        ?.estimatedSeconds ?: 0

    val lines = mutableListOf<String>()
    lines += "وضع موصى به (${advice.mode}): ${advice.reason}"
    lines += "تقدير زمن الإنتاج بهذا الوضع: ${adviceSeconds} ثانية " +
        "(تقدير ورقي — الفعلي يعتمد على مرمّز الجهاز والحرارة)."
    lines += "المعاينة: ${audit.framesWithMedia} من ${audit.totalScenes} مشهد " +
        "له وسيط ظاهر. المدة: ${formatDuration((audit.totalMs / 1000L).toInt())}."

    return DeepExportPreviewSummary(
        blockers = preflight.blockers,
        warnings = preflight.warnings,
        checkPercent = preflight.checkPercent,
        previewFrames = audit.totalScenes,
        previewMissingMedia = audit.missingMediaScenes.size,
        modeAdvice = advice,
        estimatedSecondsForAdvice = adviceSeconds,
        lines = lines.toList()
    )
}
