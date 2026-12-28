package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// StudioExportProgress — honest export progress mapping.
//
// AndroidX Transformer only reports one overall percentage for the encoding
// pass; everything before it (probing media, decoding motion effects,
// analysing narration for ducking) used to be invisible, so the UI sat on
// 0% and then jumped. These helpers split the *real* milestones into bands
// without inventing per-stage numbers:
//
//   preparation (0..15)  — scenes actually prepared (depends on scene count)
//   analysis    (15..20) — narration decoded for sidechain ducking
//   encoding    (20..99) — Transformer's own progress, rescaled
//   finished    (100)    — after the output file was verified
//
// Because the bands are derived from measurements, the percentage only moves
// when work really happened, and the labels below never claim a stage the
// encoder is not actually in.
// ---------------------------------------------------------------------------

/** Percentage range reserved for scene preparation. */
const val PREP_PROGRESS_MAX: Int = 15

/** Percentage range reserved for narration analysis (ducking). */
const val ANALYSIS_PROGRESS_END: Int = 20

/** Progress while preparing scene [done] of [total] (0..PREP_PROGRESS_MAX). */
fun preparationProgress(done: Int, total: Int): Int {
    if (total <= 0) return 0
    val finished = done.coerceIn(0, total)
    return (PREP_PROGRESS_MAX.toLong() * finished / total).toInt()
        .coerceIn(0, PREP_PROGRESS_MAX)
}

/** Progress while analysing narration (between prep and encoding). */
fun analysisProgress(hasNarration: Boolean, done: Boolean): Int =
    if (!hasNarration) PREP_PROGRESS_MAX
    else if (done) ANALYSIS_PROGRESS_END else PREP_PROGRESS_MAX

/**
 * Rescales Transformer's own 0..100 into the encoding band, so the bar never
 * runs backwards when preparation already filled its part.
 */
fun encodingToOverallProgress(encodePercent: Int): Int {
    val clamped = encodePercent.coerceIn(0, 100)
    val span = 99 - ANALYSIS_PROGRESS_END
    return (ANALYSIS_PROGRESS_END + span.toLong() * clamped / 100).toInt()
        .coerceIn(ANALYSIS_PROGRESS_END, 99)
}

/** Honest stage label for a real percentage. */
fun exportStageLabelAr(percent: Int): String = when {
    percent >= 100 -> tr("اكتمل التصدير", "Export finished")
    percent >= 99 -> tr("التحقق من الملف الناتج", "Verifying the output file")
    percent > ANALYSIS_PROGRESS_END -> tr("الترميز: ${percent.coerceAtMost(100)}٪", "Encoding: ${percent.coerceAtMost(100)}%")
    percent > PREP_PROGRESS_MAX -> tr("تحليل الصوت للخفض التلقائي", "Analysing audio for auto ducking")
    percent > 0 -> tr("تحضير المشاهد", "Preparing the scenes")
    else -> tr("بدء التصدير", "Starting the export")
}

/** Short progress line: stage + percentage + optional remaining estimate. */
fun exportProgressLineAr(percent: Int, etaSeconds: Int?): String {
    val safe = percent.coerceIn(0, 100)
    val stage = exportStageLabelAr(safe)
    val eta = etaSeconds?.takeIf { it > 0 && safe < 99 }
    return if (eta == null) tr("$stage — $safe٪", "$stage - $safe%")
    else "$stage — $safe٪ • متبقٍ نحو ${formatDuration(eta)}"
}
