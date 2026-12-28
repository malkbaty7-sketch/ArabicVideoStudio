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
    lines += tr("مدة المشاهد: ${formatDuration(totalSec)} • ", "Scene duration: ${formatDuration(totalSec)} • ") +
        tr("تقدير قراءة النصوص: ${formatDuration(totalEstimate)}", "Estimated reading time: ${formatDuration(totalEstimate)}")
    lines += tr("نص جاهز للتلقين: ${scripts.count { it.text.isNotBlank() }} من ${scripts.size} مشهد", "Teleprompter-ready scripts: ${scripts.count { it.text.isNotBlank() }} of ${scripts.size} scenes")
    lines += tr("لقطات مسجلة مرتبطة: ${scripts.count { it.hasTake }} من ${scripts.size} مشهد", "Recorded takes attached: ${scripts.count { it.hasTake }} of ${scripts.size} scenes")
    if (tooLong.isNotEmpty()) {
        lines += tr("نص أطول من مدة المشهد: ${deepenAudioNumbers(tooLong)} — ", "Text longer than the scene: ${deepenAudioNumbers(tooLong)} - ") +
            tr("خفف النص أو أطل المشهد قبل التسجيل.", "shorten the text or lengthen the scene before recording.")
    }
    if (tooShort.isNotEmpty()) {
        lines += tr("نص قصير على مدة المشهد: ${deepenAudioNumbers(tooShort)} — ", "Text shorter than the scene: ${deepenAudioNumbers(tooShort)} - ") +
            tr("ستظهر فجوات صمت إن قُرئ بسرعة طبيعية.", "silence gaps will appear at a natural reading speed.")
    }
    if (withoutText.isNotEmpty()) {
        lines += tr("مشاهد بلا نص بعد: ${deepenAudioNumbers(withoutText)}.", "Scenes without text yet: ${deepenAudioNumbers(withoutText)}.")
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
    lines += tr("مقاطع صوتية مسجلة: ${segments.size} • ", "Recorded audio clips: ${segments.size} • ") +
        tr("مرتبطة بمشاهد: ${attached.size} من ${project.scenes.size}", "attached to scenes: ${attached.size} of ${project.scenes.size}")
    if (duplicates.isNotEmpty()) {
        lines += tr("مشاهد لها أكثر من لقطة: ${deepenAudioNumbers(duplicates)} — ", "Scenes with more than one take: ${deepenAudioNumbers(duplicates)} - ") +
            tr("اختر لقطة واحدة لكل مشهد قبل التصدير لتفادي الازدواج.", "pick one take per scene before export to avoid duplicates.")
    }
    if (missing.isNotEmpty()) {
        lines += tr("مشاهد بلا لقطة صوتية: ${deepenAudioNumbers(missing)}.", "Scenes without an audio take: ${deepenAudioNumbers(missing)}.")
    }
    if (orphans > 0) {
        lines += tr("مقاطع يتيمة (مشهدها حُذف): $orphans — ستُحذف عند توحيد اللقطات.", "Orphan clips (their scene was deleted): $orphans - they are removed when takes are unified.")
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
        warnings += tr("التردد (${settings.reverb}) عالٍ وقد يطمس وضوح الكلمات — ", "Reverb (${settings.reverb}) is high and may blur word clarity - ") +
            tr("خفّضه للسرد الوثائقي.", "lower it for documentary narration.")
    }
    if (settings.echo > 0.35f) {
        warnings += tr("الصدى (${settings.echo}) قوي وقد يشتت الانتباه في المشاهد القصيرة.", "Echo (${settings.echo}) is strong and may distract in short scenes.")
    }
    if (settings.eq !in listOf("none", "clarity", "warm", "radio", "cinematic")) {
        warnings += tr("معادل الصوت (${settings.eq}) غير معروف — سيعمل بلا نطاقات.", "The EQ (${settings.eq}) is unknown - it will run without bands.")
    }
    if (settings.echo < 0f || settings.reverb < 0f) {
        warnings += tr("قيم صدى/تردد سالبة خارج النطاق المتوقع.", "Negative echo/reverb values are outside the expected range.")
    }

    val lines = listOf(
        tr("الشخصية: ${preset.label} • المعادل: ${settings.eq} ($bands نطاقات)",
            "Voice: ${preset.label} • EQ: ${settings.eq} ($bands bands)"),
        tr("بوابة الضوضاء: ", "Noise gate: ") +
            tr(if (settings.gate) "مفعّلة" else "معطّلة",
                if (settings.gate) "on" else "off") +
            tr(" • الضاغط: ", " • Compressor: ") +
            tr(if (settings.compress) "مفعّل" else "معطّل",
                if (settings.compress) "on" else "off") +
            tr(" • تخفيف الصفير: ", " • De-esser: ") +
            tr(if (settings.deEss) "مفعّل" else "معطّل",
                if (settings.deEss) "on" else "off"),
        tr("صدى ${settings.echo} • تردد ${settings.reverb}",
            "Echo ${settings.echo} • Reverb ${settings.reverb}") +
            (if (settings.isIdentity)
                tr(" • السلسلة محايدة (بلا معالجة)", " • chain is neutral (no processing)")
            else "")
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
        warnings += tr("يوجد قصّ/تشويش في ${analysis.clippingSamples} عينة — ", "Clipping on ${analysis.clippingSamples} samples - ") +
            tr("أعد التسجيل أبعد عن المؤثرات أو بمستوى أدنى.", "re-record further from the effects or at a lower level.")
    }
    if (analysis.durationMs <= 0L || analysis.peakDb <= -95.0) {
        warnings += tr("الملف صامت عمليًا أو فارغ — لا تطبيع ممكن.", "The file is practically silent or empty - normalisation is not possible.")
    }
    if (analysis.leadingSilenceMs > 1_500L) {
        warnings += tr("بداية صامتة طويلة (${analysis.leadingSilenceMs}ms) — ", "Long leading silence (${analysis.leadingSilenceMs}ms) - ") +
            tr("قصّها قبل الرفع أو فعّل قص الصمت.", "trim it before uploading or enable silence trimming.")
    }
    if (analysis.trailingSilenceMs > 1_500L) {
        warnings += tr("نهاية صامتة طويلة (${analysis.trailingSilenceMs}ms).", "Long trailing silence (${analysis.trailingSilenceMs}ms).")
    }
    val crest = analysis.peakDb - analysis.rmsDb
    if (crest > 18.0 && analysis.clippingSamples == 0) {
        warnings += tr("مدى ديناميكي واسع (قمة أعلى من الجذر بـ${"%.0f".format(crest)}dB) — ",
            "Wide dynamic range (peak ${"%.0f".format(crest)}dB above RMS) - ") +
            tr("الضاغط سيساعد على تماسك المستوى.",
                "the compressor will help hold the level together.")
    }

    val lines = listOf(
        tr("المدة: ${formatDuration((analysis.durationMs / 1000L).toInt())} • ",
            "Duration: ${formatDuration((analysis.durationMs / 1000L).toInt())} • ") +
            tr("الذروة: ${"%.1f".format(analysis.peakDb)}dBFS • ",
                "Peak: ${"%.1f".format(analysis.peakDb)}dBFS • ") +
            tr("الجذر: ${"%.1f".format(analysis.rmsDb)}dBFS",
                "RMS: ${"%.1f".format(analysis.rmsDb)}dBFS"),
        tr("الكسب المقترح نحو ${targetPeakDb}dB: ×${"%.2f".format(gain)}",
            "Suggested gain towards ${targetPeakDb}dB: ×${"%.2f".format(gain)}"),
        tr("مقاطع صمت مكتشفة: ${analysis.silenceSegments.size} • ",
            "Silence segments found: ${analysis.silenceSegments.size} • ") +
            tr("عينات: ${analysis.sampleRate}Hz • قنوات: ${analysis.channels}",
                "samples: ${analysis.sampleRate}Hz • channels: ${analysis.channels}")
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
            tr("مصدر التعليق: كامل + مقاطع مشاهد (سيُسمع الاثنان — راجع التحذير)", "Narration source: full track + per-scene clips (both will play - see the warning)")
        hasFull -> tr("مصدر التعليق: ملف راوٍ واحد كامل", "Narration source: one full narration file")
        hasSegments -> tr("مصدر التعليق: مقاطع صوتية لكل مشهد", "Narration source: audio clips per scene")
        else -> tr("مصدر التعليق: لا يوجد — سيخرج الفيديو بلا راوٍ", "Narration source: none - the video will render without narration")
    }
    lines += tr("مستوى الراوي: $narrationPercent٪", "Narration level: $narrationPercent%") +
        (if (hasSegments && !hasFull) {
            tr(" (مستوى كل مقطع من ضبطه الخاص)", " (each clip keeps its own level)")
        } else {
            ""
        })
    lines += tr("الموسيقى: ", "Music: ") + (if (hasMusic) {
        tr("$musicPercent٪ — وتحت التعليق: $musicUnder٪", "$musicPercent% - ducked under narration: $musicUnder%") +
            (if (project.ducking) tr(" (خفض تلقائي مفعّل)", " (auto ducking on)") else tr(" (بلا خفض)", " (no ducking)"))
    } else {
        tr("غير مرفقة", "Not attached")
    })
    if (hasMusic) {
        lines += tr("مستوى مقدمة الموسيقى ${project.musicIntroLevelPercent}٪ • ", "Music intro level ${project.musicIntroLevelPercent}% • ") +
            tr("خاتمتها ${project.musicOutroLevelPercent}٪ • ", "outro ${project.musicOutroLevelPercent}% • ") +
            tr("قص من ${project.musicTrimStartSec} ثانية", "trimmed from ${project.musicTrimStartSec} seconds")
    }
    lines += tr("إزاحة الراوي: ${project.narrationOffsetSec} ثانية • ", "Narration offset: ${project.narrationOffsetSec} seconds • ") +
        tr("إزاحة الموسيقى: ${project.musicOffsetSec} ثانية", "music offset: ${project.musicOffsetSec} seconds")
    lines += tr("تلاشي الراوي دخول ${project.narrationFadeInSec} ثانية / ", "Narration fade in ${project.narrationFadeInSec} seconds / ") +
        tr("خروج ${project.narrationFadeOutSec} ثانية • ", "out ${project.narrationFadeOutSec} seconds • ") +
        tr("الموسيقى دخول ${project.musicFadeInSec} / خروج ${project.musicFadeOutSec}", "music in ${project.musicFadeInSec} / out ${project.musicFadeOutSec}")
    if (videoAudioScenes > 0) {
        lines += tr("مشاهد يظهر صوت فيديوها الأصلي في المزيج: $videoAudioScenes ", "Scenes whose original video audio plays in the mix: $videoAudioScenes ") +
            tr("(ما لم تكتُمها من بطاقة المشهد)", "(unless you muted it from the scene card)")
    }

    val warnings = mutableListOf<String>()
    warnings += exportAudioWarnings(project)
    if (project.narrationOffsetSec > totalSec && totalSec > 0) {
        warnings += tr("إزاحة الراوي (${project.narrationOffsetSec}ث) تتجاوز مدة الفيديو (${totalSec}ث) — سيبدأ بعد النهاية.", "The narration offset (${project.narrationOffsetSec}s) exceeds the video length (${totalSec}s) - it would start after the end.")
    }
    if (project.musicOffsetSec > totalSec && totalSec > 0) {
        warnings += tr("إزاحة الموسيقى (${project.musicOffsetSec}ث) تتجاوز مدة الفيديو (${totalSec}ث).", "The music offset (${project.musicOffsetSec}s) exceeds the video length (${totalSec}s).")
    }
    if (narrationEst > 0 &&
        project.narrationFadeOutSec > narrationEst.toFloat()
    ) {
        warnings += tr("تلاشي خروج الراوي أطول من التعليق التقديري كله.", "The narration fade-out is longer than the whole estimated narration.")
    }
    if (project.musicTrimEndSec in 1..project.musicTrimStartSec) {
        warnings += tr("نهاية قص الموسيقى قبل بدايتها — راجع قص الموسيقى.", "The music trim end is before its start - review the music trim.")
    }
    if (narrationPercent > 150 || musicPercent > 150) {
        warnings += tr("مستوى فوق 150٪ سيُسوَّى تلقائيًا نحو ذروة -1dBFS عند الإنتاج.", "A level above 150% is normalised automatically towards a -1dBFS peak on production.")
    }
    if (hasMusic && totalSec > 0 &&
        project.musicTrimStartSec >= totalSec
    ) {
        warnings += tr("قص بداية الموسيقى يتجاوز مدة الفيديو — لن يُسمع منها شيء.", "The music trim start exceeds the video length - nothing of it will be heard.")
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
        warnings += tr("لا نص تعليق — لا شيء ليُولَّد. اكتب التعليق أولًا.", "No narration text - nothing to generate. Write the narration first.")
    }
    if (chunkTexts.size > 12) {
        warnings += tr("النص طويل وسيُولَّد على ${chunkTexts.size} دفعة — ", "The text is long and will be generated in ${chunkTexts.size} batches - ") +
            tr("توقع زمنًا أطول وتحقق من كل دفعة بعد التوليد.", "expect a longer wait and check every batch after generating.")
    }
    if (project.voiceRate !in 0.5f..2f) {
        warnings += tr("سرعة الصوت (${project.voiceRate}) خارج النطاق الآمن 0.5–2.0.", "The voice rate (${project.voiceRate}) is outside the safe 0.5-2.0 range.")
    }
    if (project.voicePitch !in 0.5f..2f) {
        warnings += tr("طبقة الصوت (${project.voicePitch}) خارج النطاق الآمن 0.5–2.0.", "The voice pitch (${project.voicePitch}) is outside the safe 0.5-2.0 range.")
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
            title = tr("جهّز نص كل مشهد", "Prepare the text for every scene"),
            detail = if (session.scenesWithoutText.isEmpty() &&
                project.scenes.isNotEmpty()
            ) {
                tr("كل المشاهد لها نص للتلقين.", "Every scene has teleprompter text.")
            } else {
                tr("مشاهد بلا نص: ${deepenAudioNumbers(session.scenesWithoutText)} — ", "Scenes without text: ${deepenAudioNumbers(session.scenesWithoutText)} - ") +
                    tr("اكتب نص المشهد أو نص التعليق الكلي أولًا.", "write the scene text or the overall narration first.")
            },
            sceneIndex = session.scenesWithoutText.firstOrNull(),
            done = project.scenes.isNotEmpty() &&
                session.scenesWithoutText.isEmpty()
        ),
        DeepAudioStep(
            title = tr("راجع إيقاع النص مقابل المدد", "Check the text pace against the durations"),
            detail = buildString {
                if (session.tooLongScenes.isNotEmpty()) {
                    append(tr("نص أطول من المشهد في: ", "Text longer than the scene in: ") +
                        "${deepenAudioNumbers(session.tooLongScenes)}. ")
                }
                if (session.tooShortScenes.isNotEmpty()) {
                    append(tr("نص قصير على المشهد في: ", "Text short for the scene in: ") +
                        "${deepenAudioNumbers(session.tooShortScenes)}.")
                }
                if (session.tooLongScenes.isEmpty() &&
                    session.tooShortScenes.isEmpty()
                ) {
                    append(tr("الإيقاع متوازن مع مدد المشاهد.", "The pace is balanced with the scene durations."))
                }
            }.trim(),
            sceneIndex = (session.tooLongScenes +
                session.tooShortScenes).firstOrNull(),
            done = session.tooLongScenes.isEmpty() &&
                session.tooShortScenes.isEmpty() &&
                project.scenes.isNotEmpty()
        ),
        DeepAudioStep(
            title = tr("سجّل لقطة لكل مشهد", "Record a take for every scene"),
            detail = tr("مرتبط الآن: ${takes.attachedSceneCount} من ${project.scenes.size} مشهد.", "Attached now: ${takes.attachedSceneCount} of ${project.scenes.size} scenes."),
            sceneIndex = takes.missingScenes.firstOrNull(),
            done = project.scenes.isNotEmpty() &&
                takes.missingScenes.isEmpty()
        ),
        DeepAudioStep(
            title = tr("اختر لقطة واحدة نهائية لكل مشهد", "Pick one final take per scene"),
            detail = if (takes.duplicateScenes.isEmpty()) {
                tr("لا ازدواج في اللقطات.", "No duplicate takes.")
            } else {
                tr("لقطات مكررة في: ${deepenAudioNumbers(takes.duplicateScenes)} — ", "Duplicate takes in: ${deepenAudioNumbers(takes.duplicateScenes)} - ") +
                    tr("توحيد اللقطات سيبقي الأحدث لكل مشهد.", "unifying the takes keeps the newest one per scene.")
            },
            sceneIndex = takes.duplicateScenes.firstOrNull(),
            done = takes.duplicateScenes.isEmpty()
        ),
        DeepAudioStep(
            title = tr("جهّز مصدر التعليق النهائي", "Prepare the final narration source"),
            detail = if (mix.hasNarration) {
                tr("يوجد صوت راوٍ جاهز للمزج.", "There is narration audio ready to mix.")
            } else {
                tr("ولّد التعليق الكامل بـTTS أو سجّل مقاطع المشاهد.", "generate the full narration with TTS or record the scene clips.")
            },
            done = mix.hasNarration
        ),
        DeepAudioStep(
            title = tr("راجع تحذيرات المزج قبل التصدير", "Review the mix warnings before export"),
            detail = if (mix.warnings.isEmpty()) {
                tr("لا تحذيرات مزج ظاهرة.", "No mix warnings shown.")
            } else {
                tr("${mix.warnings.size} تحذير: ${mix.warnings.first()}", "${mix.warnings.size} warning(s): ${mix.warnings.first()}")
            },
            done = mix.warnings.isEmpty()
        ),
        DeepAudioStep(
            title = tr("صدّر الفيديو واستمع للناتج", "Export the video and listen to the result"),
            detail = tr("مدة الفيديو التقديرية: ${formatDuration(totalSec)} — ", "Estimated video length: ${formatDuration(totalSec)} - ") +
                tr("استمع للناتج كاملًا وتأكد من مستويات الراوي والموسيقى.", "listen to the whole result and check the narration and music levels."),
            done = mix.hasNarration &&
                project.scenes.isNotEmpty() &&
                takes.missingScenes.isEmpty()
        )
    )
}
