package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// Deepening pack A — AUDIO ONLY, recording -> export (additive, local-only):
// per-scene teleprompter scripts with pace vs scene duration, takes audit
// and latest-take canonicalization, DSP-chain audit, measured level advice
// (over the existing analyzePcm/normalizeGain math), a pre-export mix plan,
// TTS generation plan, and an ordered recording-session checklist.
// Pure logic over the existing model — no network, no device TTS here,
// no new dependencies.
// Integrated in 5.3 from محمد's code; every referenced function/field was
// verified against the current code (parseVoiceSegments, sceneStartSeconds,
// narrationToCues, cueIndicesForScene, countWords, estimateSpeakingSeconds,
// chunkTextForTts, voiceDspForProject, eqBandsFor, analyzePcm/AudioAnalysis,
// normalizeGain, duckingGain, exportAudioWarnings, voicePresetById,
// serializeVoiceSegments, formatDuration, estimateTtsSeconds). Only
// adaptation: parentheses around `if` expressions in string concatenation.
// ---------------------------------------------------------------------------

private fun deepenAudioNumbers(indices: List<Int>): String =
    indices.joinToString("، ") { (it + 1).toString() }

private fun deepenAudioHasSegments(project: VideoProject): Boolean =
    parseVoiceSegments(project.voiceSegmentsJson).any { it.uri.isNotBlank() }

// ---------- A) Per-scene teleprompter script + pace ----------

data class DeepAudioSceneScript(
    val sceneIndex: Int,
    val title: String,
    val startSec: Int,
    val durationSec: Int,
    val text: String,
    val source: String, // scene | narration | none
    val words: Int,
    val estimateSec: Int,
    val ratio: Float, // estimate / scene duration
    val pace: String, // مناسب | طويل على المشهد | قصير على المشهد | بلا نص
    val takeUri: String,
    val hasTake: Boolean,
    val presetId: String
)

data class DeepAudioSessionPlan(
    val scripts: List<DeepAudioSceneScript>,
    val totalDurationSec: Int,
    val totalEstimateSec: Int,
    val scenesWithoutText: List<Int>,
    val tooLongScenes: List<Int>,
    val tooShortScenes: List<Int>,
    val coveredTakes: Int,
    val ttsChunks: Int,
    val lines: List<String>
)

fun deepenAudioSessionPlan(project: VideoProject): DeepAudioSessionPlan {
    val segments = parseVoiceSegments(project.voiceSegmentsJson)
    val totalSec = project.scenes.sumOf { it.duration }
    val starts = sceneStartSeconds(project.scenes)
    val globalCues = if (project.narration.isBlank() || totalSec <= 0) {
        emptyList()
    } else {
        narrationToCues(project.narration, totalSec)
    }

    val scripts = project.scenes.mapIndexed { index, scene ->
        val own = scene.voiceText.trim()
        var source = "none"
        var text = ""
        if (own.isNotBlank()) {
            source = "scene"
            text = own
        } else {
            val cueIdx = cueIndicesForScene(globalCues, project.scenes, index)
            val joined = cueIdx.joinToString(" ") {
                globalCues[it].text.replace('\n', ' ').trim()
            }.trim()
            if (joined.isNotBlank()) {
                source = "narration"
                text = joined
            }
        }
        val words = countWords(text)
        val estimate = estimateSpeakingSeconds(text)
        val duration = scene.duration.coerceAtLeast(1)
        val ratio = estimate.toFloat() / duration.toFloat()
        val pace = when {
            text.isBlank() -> "بلا نص"
            ratio > 1.25f -> "طويل على المشهد"
            ratio < 0.6f -> "قصير على المشهد"
            else -> "مناسب"
        }
        val take = segments.lastOrNull {
            it.sceneId == scene.id && it.uri.isNotBlank()
        }
        DeepAudioSceneScript(
            sceneIndex = index,
            title = scene.title,
            startSec = starts[index],
            durationSec = scene.duration,
            text = text,
            source = source,
            words = words,
            estimateSec = estimate,
            ratio = ratio,
            pace = pace,
            takeUri = take?.uri ?: "",
            hasTake = take != null,
            presetId = scene.voicePreset.ifBlank { project.voicePreset }
        )
    }

    val withoutText = scripts.filter { it.text.isBlank() }.map { it.sceneIndex }
    val tooLong = scripts.filter { it.pace == "طويل على المشهد" }.map { it.sceneIndex }
    val tooShort = scripts.filter { it.pace == "قصير على المشهد" }.map { it.sceneIndex }
    val totalEstimate = scripts.sumOf { it.estimateSec }
    val chunks = if (project.narration.isBlank()) 0
    else chunkTextForTts(project.narration).size

    val lines = mutableListOf<String>()
    lines += "مدة المشاهد: ${formatDuration(totalSec)} • " +
        "تقدير قراءة النصوص: ${formatDuration(totalEstimate)}"
    lines += "نص جاهز للتلقين: ${scripts.count { it.text.isNotBlank() }} من ${scripts.size} مشهد"
    lines += "لقطات مسجلة مرتبطة: ${scripts.count { it.hasTake }} من ${scripts.size} مشهد"
    if (tooLong.isNotEmpty()) {
        lines += "نص أطول من مدة المشهد: ${deepenAudioNumbers(tooLong)} — " +
            "خفف النص أو أطل المشهد قبل التسجيل."
    }
    if (tooShort.isNotEmpty()) {
        lines += "نص قصير على مدة المشهد: ${deepenAudioNumbers(tooShort)} — " +
            "ستظهر فجوات صمت إن قُرئ بسرعة طبيعية."
    }
    if (withoutText.isNotEmpty()) {
        lines += "مشاهد بلا نص بعد: ${deepenAudioNumbers(withoutText)}."
    }

    return DeepAudioSessionPlan(
        scripts = scripts,
        totalDurationSec = totalSec,
        totalEstimateSec = totalEstimate,
        scenesWithoutText = withoutText,
        tooLongScenes = tooLong,
        tooShortScenes = tooShort,
        coveredTakes = scripts.count { it.hasTake },
        ttsChunks = chunks,
        lines = lines.toList()
    )
}

fun deepenAudioTooLongScenes(project: VideoProject): List<Int> =
    deepenAudioSessionPlan(project).tooLongScenes

fun deepenAudioMissingTextScenes(project: VideoProject): List<Int> =
    deepenAudioSessionPlan(project).scenesWithoutText

// ---------- B) Takes audit + latest-take canonicalization ----------

data class DeepAudioTakeAudit(
    val totalSegments: Int,
    val attachedSceneCount: Int,
    val missingScenes: List<Int>,
    val orphanSegments: Int,
    val duplicateScenes: List<Int>,
    val blankUriSegments: Int,
    val blankSceneSegments: Int,
    val lines: List<String>
)

fun deepenAudioSegmentsForScene(
    segments: List<VoiceSegment>,
    sceneId: String
): List<VoiceSegment> = segments.filter {
    it.sceneId == sceneId && it.uri.isNotBlank()
}

fun deepenAudioLatestTakeUri(
    segments: List<VoiceSegment>,
    sceneId: String
): String = deepenAudioSegmentsForScene(segments, sceneId)
    .lastOrNull()?.uri ?: ""

fun deepenAudioTakeAudit(
    project: VideoProject,
    segments: List<VoiceSegment> =
        parseVoiceSegments(project.voiceSegmentsJson)
): DeepAudioTakeAudit {
    val validByScene = project.scenes.mapIndexed { index, scene ->
        index to deepenAudioSegmentsForScene(segments, scene.id)
    }
    val attached = validByScene.filter { it.second.isNotEmpty() }
    val missing = validByScene.filter { it.second.isEmpty() }.map { it.first }
    val duplicates = validByScene.filter { it.second.size > 1 }.map { it.first }
    val sceneIds = project.scenes.map { it.id }.toSet()
    val orphans = segments.count {
        it.sceneId.isNotBlank() && it.sceneId !in sceneIds
    }

    val lines = mutableListOf<String>()
    lines += "مقاطع صوتية مسجلة: ${segments.size} • " +
        "مرتبطة بمشاهد: ${attached.size} من ${project.scenes.size}"
    if (duplicates.isNotEmpty()) {
        lines += "مشاهد لها أكثر من لقطة: ${deepenAudioNumbers(duplicates)} — " +
            "اختر لقطة واحدة لكل مشهد قبل التصدير لتفادي الازدواج."
    }
    if (missing.isNotEmpty()) {
        lines += "مشاهد بلا لقطة صوتية: ${deepenAudioNumbers(missing)}."
    }
    if (orphans > 0) {
        lines += "مقاطع يتيمة (مشهدها حُذف): $orphans — ستُحذف عند توحيد اللقطات."
    }

    return DeepAudioTakeAudit(
        totalSegments = segments.size,
        attachedSceneCount = attached.size,
        missingScenes = missing,
        orphanSegments = orphans,
        duplicateScenes = duplicates,
        blankUriSegments = segments.count { it.uri.isBlank() },
        blankSceneSegments = segments.count { it.sceneId.isBlank() },
        lines = lines.toList()
    )
}

/** Canonical project: keep only the LATEST take per scene (plus the latest
 *  global take), drop orphans/blank-URI segments. Pure copy — caller saves. */
fun deepenAudioWithLatestTakes(project: VideoProject): VideoProject {
    val segments = parseVoiceSegments(project.voiceSegmentsJson)
    val sceneIds = project.scenes.map { it.id }.toSet()
    val latestByScene = segments
        .filter { it.sceneId in sceneIds && it.uri.isNotBlank() }
        .groupBy { it.sceneId }
        .mapValues { (_, takes) -> takes.last() }
    val latestGlobal = segments.lastOrNull {
        it.sceneId.isBlank() && it.uri.isNotBlank()
    }
    val canonical = project.scenes.mapNotNull { latestByScene[it.id] } +
        listOfNotNull(latestGlobal)
    return project.copy(
        voiceSegmentsJson = serializeVoiceSegments(canonical)
    )
}

// ---------- C) DSP chain audit ----------

data class DeepAudioDspAudit(
    val presetId: String,
    val presetLabel: String,
    val eq: String,
    val eqBandCount: Int,
    val echo: Float,
    val reverb: Float,
    val gate: Boolean,
    val compress: Boolean,
    val deEss: Boolean,
    val isIdentity: Boolean,
    val lines: List<String>,
    val warnings: List<String>
)

fun deepenAudioDspAudit(project: VideoProject): DeepAudioDspAudit {
    val settings = voiceDspForProject(project)
    val preset = voicePresetById(project.voicePreset)
    val bands = eqBandsFor(settings.eq).size

    val warnings = mutableListOf<String>()
    if (settings.reverb > 0.6f) {
        warnings += "التردد (${settings.reverb}) عالٍ وقد يطمس وضوح الكلمات — " +
            "خفّضه للسرد الوثائقي."
    }
    if (settings.echo > 0.35f) {
        warnings += "الصدى (${settings.echo}) قوي وقد يشتت الانتباه في المشاهد القصيرة."
    }
    if (settings.eq !in listOf("none", "clarity", "warm", "radio", "cinematic")) {
        warnings += "معادل الصوت (${settings.eq}) غير معروف — سيعمل بلا نطاقات."
    }
    if (settings.echo < 0f || settings.reverb < 0f) {
        warnings += "قيم صدى/تردد سالبة خارج النطاق المتوقع."
    }

    val lines = listOf(
        "الشخصية: ${preset.label} • المعادل: ${settings.eq} ($bands نطاقات)",
        "بوابة الضوضاء: ${if (settings.gate) "مفعّلة" else "معطّلة"} • " +
            "الضاغط: ${if (settings.compress) "مفعّل" else "معطّل"} • " +
            "تخفيف الصفير: ${if (settings.deEss) "مفعّل" else "معطّل"}",
        "صدى ${settings.echo} • تردد ${settings.reverb}" +
            (if (settings.isIdentity) " • السلسلة محايدة (بلا معالجة)" else "")
    )

    return DeepAudioDspAudit(
        presetId = preset.id,
        presetLabel = preset.label,
        eq = settings.eq,
        eqBandCount = bands,
        echo = settings.echo,
        reverb = settings.reverb,
        gate = settings.gate,
        compress = settings.compress,
        deEss = settings.deEss,
        isIdentity = settings.isIdentity,
        lines = lines,
        warnings = warnings.toList()
    )
}

// ---------- D) Measured level advice (over existing analysis) ----------

data class DeepAudioLevelAdvice(
    val peakDb: Double,
    val rmsDb: Double,
    val clippingSamples: Int,
    val durationMs: Long,
    val recommendedGain: Float,
    val suggestedTargetDb: Double,
    val leadingSilenceMs: Long,
    val trailingSilenceMs: Long,
    val lines: List<String>,
    val warnings: List<String>
)

/** Advice for one takes/voice file AFTER analyzePcm ran on it.
 *  Recommends the gain existing normalizeGain would apply toward -1 dBFS. */
fun deepenAudioLevelAdvice(
    analysis: AudioAnalysis,
    targetPeakDb: Double = -1.0
): DeepAudioLevelAdvice {
    val gain = normalizeGain(analysis.peakDb, targetPeakDb)
    val warnings = mutableListOf<String>()
    if (analysis.clippingSamples > 0) {
        warnings += "يوجد قصّ/تشويش في ${analysis.clippingSamples} عينة — " +
            "أعد التسجيل أبعد عن المؤثرات أو بمستوى أدنى."
    }
    if (analysis.durationMs <= 0L || analysis.peakDb <= -95.0) {
        warnings += "الملف صامت عمليًا أو فارغ — لا تطبيع ممكن."
    }
    if (analysis.leadingSilenceMs > 1_500L) {
        warnings += "بداية صامتة طويلة (${analysis.leadingSilenceMs}ms) — " +
            "قصّها قبل الرفع أو فعّل قص الصمت."
    }
    if (analysis.trailingSilenceMs > 1_500L) {
        warnings += "نهاية صامتة طويلة (${analysis.trailingSilenceMs}ms)."
    }
    val crest = analysis.peakDb - analysis.rmsDb
    if (crest > 18.0 && analysis.clippingSamples == 0) {
        warnings += "مدى ديناميكي واسع (قمة أعلى من الجذر بـ${"%.0f".format(crest)}dB) — " +
            "الضاغط سيساعد على تماسك المستوى."
    }

    val lines = listOf(
        "المدة: ${formatDuration((analysis.durationMs / 1000L).toInt())} • " +
            "الذروة: ${"%.1f".format(analysis.peakDb)}dBFS • " +
            "الجذر: ${"%.1f".format(analysis.rmsDb)}dBFS",
        "الكسب المقترح نحو ${targetPeakDb}dB: ×${"%.2f".format(gain)}",
        "مقاطع صمت مكتشفة: ${analysis.silenceSegments.size} • " +
            "عينات: ${analysis.sampleRate}Hz • قنوات: ${analysis.channels}"
    )

    return DeepAudioLevelAdvice(
        peakDb = analysis.peakDb,
        rmsDb = analysis.rmsDb,
        clippingSamples = analysis.clippingSamples,
        durationMs = analysis.durationMs,
        recommendedGain = gain,
        suggestedTargetDb = targetPeakDb,
        leadingSilenceMs = analysis.leadingSilenceMs,
        trailingSilenceMs = analysis.trailingSilenceMs,
        lines = lines,
        warnings = warnings.toList()
    )
}

// ---------- E) Pre-export mix plan (what will actually be heard) ----------

data class DeepAudioMixPlan(
    val hasNarration: Boolean,
    val hasSegments: Boolean,
    val hasFullNarration: Boolean,
    val hasMusic: Boolean,
    val narrationPercent: Int,
    val musicPercent: Int,
    val musicPercentUnderNarration: Int,
    val videoAudioScenes: Int,
    val lines: List<String>,
    val warnings: List<String>
)

fun deepenAudioMixPlan(project: VideoProject): DeepAudioMixPlan {
    val segments = parseVoiceSegments(project.voiceSegmentsJson)
    val hasSegments = segments.any { it.uri.isNotBlank() }
    val hasFull = project.narrationAudioUri.isNotBlank()
    val hasNarration = hasFull || hasSegments
    val hasMusic = project.musicAudioUri.isNotBlank()
    val totalSec = project.scenes.sumOf { it.duration }
    val narrationEst = estimateSpeakingSeconds(project.narration)

    val narrationPercent = (project.narrationVolume * 100).toInt()
    val musicPercent = (project.musicVolume * 100).toInt()
    val musicUnder = if (hasNarration && project.ducking) {
        (project.musicVolume *
            duckingGain(project.duckingLevelPercent) * 100).toInt()
    } else {
        musicPercent
    }
    val videoAudioScenes = project.scenes.count {
        it.videoUri.isNotBlank() && !it.muteVideoAudio &&
            it.preferredMedia != "image"
    }

    val lines = mutableListOf<String>()
    lines += when {
        hasFull && hasSegments ->
            "مصدر التعليق: كامل + مقاطع مشاهد (سيُسمع الاثنان — راجع التحذير)"
        hasFull -> "مصدر التعليق: ملف راوٍ واحد كامل"
        hasSegments -> "مصدر التعليق: مقاطع صوتية لكل مشهد"
        else -> "مصدر التعليق: لا يوجد — سيخرج الفيديو بلا راوٍ"
    }
    lines += "مستوى الراوي: $narrationPercent٪" +
        (if (hasSegments && !hasFull) {
            " (مستوى كل مقطع من ضبطه الخاص)"
        } else {
            ""
        })
    lines += "الموسيقى: " + (if (hasMusic) {
        "$musicPercent٪ — وتحت التعليق: $musicUnder٪" +
            (if (project.ducking) " (خفض تلقائي مفعّل)" else " (بلا خفض)")
    } else {
        "غير مرفقة"
    })
    if (hasMusic) {
        lines += "مستوى مقدمة الموسيقى ${project.musicIntroLevelPercent}٪ • " +
            "خاتمتها ${project.musicOutroLevelPercent}٪ • " +
            "قص من ${project.musicTrimStartSec} ثانية"
    }
    lines += "إزاحة الراوي: ${project.narrationOffsetSec} ثانية • " +
        "إزاحة الموسيقى: ${project.musicOffsetSec} ثانية"
    lines += "تلاشي الراوي دخول ${project.narrationFadeInSec} ثانية / " +
        "خروج ${project.narrationFadeOutSec} ثانية • " +
        "الموسيقى دخول ${project.musicFadeInSec} / خروج ${project.musicFadeOutSec}"
    if (videoAudioScenes > 0) {
        lines += "مشاهد يظهر صوت فيديوها الأصلي في المزيج: $videoAudioScenes " +
            "(ما لم تكتُمها من بطاقة المشهد)"
    }

    val warnings = mutableListOf<String>()
    warnings += exportAudioWarnings(project)
    if (project.narrationOffsetSec > totalSec && totalSec > 0) {
        warnings += "إزاحة الراوي (${project.narrationOffsetSec}ث) تتجاوز مدة الفيديو (${totalSec}ث) — سيبدأ بعد النهاية."
    }
    if (project.musicOffsetSec > totalSec && totalSec > 0) {
        warnings += "إزاحة الموسيقى (${project.musicOffsetSec}ث) تتجاوز مدة الفيديو (${totalSec}ث)."
    }
    if (narrationEst > 0 &&
        project.narrationFadeOutSec > narrationEst.toFloat()
    ) {
        warnings += "تلاشي خروج الراوي أطول من التعليق التقديري كله."
    }
    if (project.musicTrimEndSec in 1..project.musicTrimStartSec) {
        warnings += "نهاية قص الموسيقى قبل بدايتها — راجع قص الموسيقى."
    }
    if (narrationPercent > 150 || musicPercent > 150) {
        warnings += "مستوى فوق 150٪ سيُسوَّى تلقائيًا نحو ذروة -1dBFS عند الإنتاج."
    }
    if (hasMusic && totalSec > 0 &&
        project.musicTrimStartSec >= totalSec
    ) {
        warnings += "قص بداية الموسيقى يتجاوز مدة الفيديو — لن يُسمع منها شيء."
    }

    return DeepAudioMixPlan(
        hasNarration = hasNarration,
        hasSegments = hasSegments,
        hasFullNarration = hasFull,
        hasMusic = hasMusic,
        narrationPercent = narrationPercent,
        musicPercent = musicPercent,
        musicPercentUnderNarration = musicUnder,
        videoAudioScenes = videoAudioScenes,
        lines = lines.toList(),
        warnings = warnings.distinct().toList()
    )
}

// ---------- F) TTS generation plan (full narration) ----------

data class DeepAudioTtsPlan(
    val presetId: String,
    val presetLabel: String,
    val pitch: Float,
    val rate: Float,
    val chars: Int,
    val chunks: Int,
    val chunkEstimatesSec: List<Int>,
    val totalEstimateSec: Int,
    val hasSpecificDeviceVoice: Boolean,
    val warnings: List<String>
)

fun deepenAudioTtsPlan(project: VideoProject): DeepAudioTtsPlan {
    val preset = voicePresetById(project.voicePreset)
    val chunkTexts = chunkTextForTts(project.narration)
    val estimates = chunkTexts.map {
        estimateTtsSeconds(it, project.voiceRate)
    }
    val warnings = mutableListOf<String>()
    if (project.narration.isBlank()) {
        warnings += "لا نص تعليق — لا شيء ليُولَّد. اكتب التعليق أولًا."
    }
    if (chunkTexts.size > 12) {
        warnings += "النص طويل وسيُولَّد على ${chunkTexts.size} دفعة — " +
            "توقع زمنًا أطول وتحقق من كل دفعة بعد التوليد."
    }
    if (project.voiceRate !in 0.5f..2f) {
        warnings += "سرعة الصوت (${project.voiceRate}) خارج النطاق الآمن 0.5–2.0."
    }
    if (project.voicePitch !in 0.5f..2f) {
        warnings += "طبقة الصوت (${project.voicePitch}) خارج النطاق الآمن 0.5–2.0."
    }
    return DeepAudioTtsPlan(
        presetId = preset.id,
        presetLabel = preset.label,
        pitch = project.voicePitch,
        rate = project.voiceRate,
        chars = project.narration.trim().length,
        chunks = chunkTexts.size,
        chunkEstimatesSec = estimates,
        totalEstimateSec = estimates.sum(),
        hasSpecificDeviceVoice = project.voiceName.isNotBlank(),
        warnings = warnings.toList()
    )
}

// ---------- G) Ordered recording-session checklist ----------

data class DeepAudioStep(
    val title: String,
    val detail: String,
    val sceneIndex: Int? = null,
    val done: Boolean
)

fun deepenAudioSessionSteps(project: VideoProject): List<DeepAudioStep> {
    val session = deepenAudioSessionPlan(project)
    val takes = deepenAudioTakeAudit(project)
    val mix = deepenAudioMixPlan(project)
    val totalSec = project.scenes.sumOf { it.duration }

    return listOf(
        DeepAudioStep(
            title = "جهّز نص كل مشهد",
            detail = if (session.scenesWithoutText.isEmpty() &&
                project.scenes.isNotEmpty()
            ) {
                "كل المشاهد لها نص للتلقين."
            } else {
                "مشاهد بلا نص: ${deepenAudioNumbers(session.scenesWithoutText)} — " +
                    "اكتب نص المشهد أو نص التعليق الكلي أولًا."
            },
            sceneIndex = session.scenesWithoutText.firstOrNull(),
            done = project.scenes.isNotEmpty() &&
                session.scenesWithoutText.isEmpty()
        ),
        DeepAudioStep(
            title = "راجع إيقاع النص مقابل المدد",
            detail = buildString {
                if (session.tooLongScenes.isNotEmpty()) {
                    append("نص أطول من المشهد في: " +
                        "${deepenAudioNumbers(session.tooLongScenes)}. ")
                }
                if (session.tooShortScenes.isNotEmpty()) {
                    append("نص قصير على المشهد في: " +
                        "${deepenAudioNumbers(session.tooShortScenes)}.")
                }
                if (session.tooLongScenes.isEmpty() &&
                    session.tooShortScenes.isEmpty()
                ) {
                    append("الإيقاع متوازن مع مدد المشاهد.")
                }
            }.trim(),
            sceneIndex = (session.tooLongScenes +
                session.tooShortScenes).firstOrNull(),
            done = session.tooLongScenes.isEmpty() &&
                session.tooShortScenes.isEmpty() &&
                project.scenes.isNotEmpty()
        ),
        DeepAudioStep(
            title = "سجّل لقطة لكل مشهد",
            detail = "مرتبط الآن: ${takes.attachedSceneCount} من ${project.scenes.size} مشهد.",
            sceneIndex = takes.missingScenes.firstOrNull(),
            done = project.scenes.isNotEmpty() &&
                takes.missingScenes.isEmpty()
        ),
        DeepAudioStep(
            title = "اختر لقطة واحدة نهائية لكل مشهد",
            detail = if (takes.duplicateScenes.isEmpty()) {
                "لا ازدواج في اللقطات."
            } else {
                "لقطات مكررة في: ${deepenAudioNumbers(takes.duplicateScenes)} — " +
                    "توحيد اللقطات سيبقي الأحدث لكل مشهد."
            },
            sceneIndex = takes.duplicateScenes.firstOrNull(),
            done = takes.duplicateScenes.isEmpty()
        ),
        DeepAudioStep(
            title = "جهّز مصدر التعليق النهائي",
            detail = if (mix.hasNarration) {
                "يوجد صوت راوٍ جاهز للمزج."
            } else {
                "ولّد التعليق الكامل بـTTS أو سجّل مقاطع المشاهد."
            },
            done = mix.hasNarration
        ),
        DeepAudioStep(
            title = "راجع تحذيرات المزج قبل التصدير",
            detail = if (mix.warnings.isEmpty()) {
                "لا تحذيرات مزج ظاهرة."
            } else {
                "${mix.warnings.size} تحذير: ${mix.warnings.first()}"
            },
            done = mix.warnings.isEmpty()
        ),
        DeepAudioStep(
            title = "صدّر الفيديو واستمع للناتج",
            detail = "مدة الفيديو التقديرية: ${formatDuration(totalSec)} — " +
                "استمع للناتج كاملًا وتأكد من مستويات الراوي والموسيقى.",
            done = mix.hasNarration &&
                project.scenes.isNotEmpty() &&
                takes.missingScenes.isEmpty()
        )
    )
}
