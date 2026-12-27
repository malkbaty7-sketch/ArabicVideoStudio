package com.arabicvideostudio.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// StudioCinemaTab — the UI half of the cinematic stage: colour grading,
// chapters, intro/outro slates, safe-zone warnings, procedural SFX, automatic
// loudness balancing, cross-platform repurpose and the export queue.
//
// Every action here calls a tested pure engine (StudioCinema, StudioSfx,
// StudioMastering, StudioRepurpose, StudioExportQueue) and every heavy step
// (track measurement) runs on Dispatchers.IO inside runCatching.
// ---------------------------------------------------------------------------

@Composable
fun ProCinemaTab(
    project: VideoProject,
    onApply: (VideoProject) -> Unit,
    onBundleExport: () -> Unit,
    onBundleImport: () -> Unit
) {
    val context = LocalContext.current
    var report by remember { mutableStateOf("") }
    var repurposeReport by remember { mutableStateOf("") }

    SubHeader(Icons.Default.Movie, tr("الترقيات السينمائية", "Cinematic upgrades"))

    // --- colour grading -----------------------------------------------------
    Text(tr("تلوين موحّد لكل المشاهد", "One grade for every scene"),
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.bodyMedium)
    ChoiceRow(tr("فلتر التلوين", "Colour grade"),
        colorGrades.map { it.id to localizedLabel(it.labelAr, it.labelEn) },
        project.colorGrade) { id ->
        // Applying the grade writes the real channels the exporter uses, so
        // the editor preview and the exported file agree.
        onApply(project.copy(
            colorGrade = id,
            scenes = applyColorGrade(project.scenes, id)))
        report = colorGradeSummaryAr(
            applyColorGrade(project.scenes, id), id)
    }
    Text(colorGradeSummaryAr(project.scenes, project.colorGrade),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)

    // --- safe zones ---------------------------------------------------------
    val zoneWarning = subtitleSafeZoneWarningAr(
        project.platform, project.subtitlePosition)
    if (zoneWarning.isNotBlank()) {
        Text(zoneWarning, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error)
        TextButton(onClick = {
            onApply(project.copy(subtitlePosition = "center"))
            report = tr("نُقلت الترجمة إلى الوسط — خارج واجهة التطبيق",
                "Captions moved to the center - clear of the app UI")
        }) { Text(tr("ارفع الترجمة إلى الوسط", "Move captions to the center")) }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, contentDescription = null,
                tint = StudioGoldBright)
            Text(tr("  الترجمة داخل المنطقة الآمنة لـ " +
                "${platformLabelAr(project.platform)}",
                "  Captions sit inside the ${platformLabelAr(project.platform)} " +
                    "safe area"),
                style = MaterialTheme.typography.bodySmall)
        }
    }

    // --- chapters -----------------------------------------------------------
    val chapters = remember(project.scenes) {
        chaptersClipboardText(project.scenes)
    }
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(tr("فصول يوتيوب", "YouTube chapters"),
                fontWeight = FontWeight.Bold)
            Text(if (chapters.isBlank())
                tr("أضف مشاهد لتُبنى الفصول",
                    "Add scenes and the chapters are built")
                else chapters, style = MaterialTheme.typography.bodySmall)
            if (chapters.isNotBlank()) {
                TextButton(onClick = {
                    copyTextToClipboard(context, "chapters", chapters)
                    report = tr("نُسخت الفصول", "Chapters copied")
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Text(tr("  انسخ الفصول", "  Copy chapters"))
                }
            }
        }
    }

    // --- intro / outro slates ----------------------------------------------
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = project.introCardEnabled,
            onCheckedChange = { onApply(project.copy(introCardEnabled = it)) })
        Text(tr("مقدمة تلقائية (بطاقة عنوان)",
            "Automatic intro (title card)"),
            style = MaterialTheme.typography.bodyMedium)
    }
    if (project.introCardEnabled) {
        Text(tr("مدة المقدمة: ${project.introCardSeconds.roundToInt()}ث",
            "Intro length: ${project.introCardSeconds.roundToInt()} s"),
            style = MaterialTheme.typography.bodySmall)
        GoldSlider(value = project.introCardSeconds,
            onValueChange = {
                onApply(project.copy(introCardSeconds = it.coerceIn(1f, 8f)))
            },
            valueRange = 1f..8f, modifier = Modifier.fillMaxWidth())
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = project.outroCardEnabled,
            onCheckedChange = { onApply(project.copy(outroCardEnabled = it)) })
        Text(tr("خاتمة تلقائية (شاشة CTA)", "Automatic outro (CTA screen)"),
            style = MaterialTheme.typography.bodyMedium)
    }
    if (project.outroCardEnabled) {
        Text(tr("مدة الخاتمة: ${project.outroCardSeconds.roundToInt()}ث",
            "Outro length: ${project.outroCardSeconds.roundToInt()} s"),
            style = MaterialTheme.typography.bodySmall)
        GoldSlider(value = project.outroCardSeconds,
            onValueChange = {
                onApply(project.copy(outroCardSeconds = it.coerceIn(1f, 10f)))
            },
            valueRange = 1f..10f, modifier = Modifier.fillMaxWidth())
        OutlinedTextInput(
            label = tr("نص الدعوة في الخاتمة", "Call-to-action text on the outro"),
            value = project.outroCtaText,
            onValueChange = { onApply(project.copy(outroCtaText = it)) })
    }
    OutlinedTextInput(
        label = tr("اسم العلامة/القناة على البطاقات",
            "Brand/channel name on the cards"),
        value = project.brandText,
        onValueChange = { onApply(project.copy(brandText = it)) })
    Text(slateSummaryAr(buildSlatePlan(project)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)

    // --- repurpose ----------------------------------------------------------
    val targetPlatform = oppositePlatform(project.platform)
    Deep3DButton51(
        tr("حوّل إلى ${platformLabelAr(targetPlatform)}",
            "Convert to ${platformLabelAr(targetPlatform)}"),
        Icons.Default.AutoAwesome, Modifier.fillMaxWidth()) {
        val (copy, changes) = buildRepurposedProject(project, targetPlatform)
        onApply(copy)
        repurposeReport = repurposeSummaryAr(changes)
    }
    if (repurposeReport.isNotBlank()) {
        Text(repurposeReport, style = MaterialTheme.typography.bodySmall,
            color = StudioGoldBright)
    }

    // --- portable bundle ----------------------------------------------------
    Text(tr("حزمة مشروع محمولة (.avs)", "Portable project bundle (.avs)"),
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.bodyMedium)
    Text(bundleFormatNoteAr(), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onClick = onBundleExport) {
            Text(tr("صدّر الحزمة", "Export bundle"))
        }
        TextButton(onClick = onBundleImport) {
            Text(tr("استورد حزمة", "Import bundle"))
        }
    }

    if (report.isNotBlank()) {
        Text(report, style = MaterialTheme.typography.bodySmall,
            color = StudioGoldBright)
    }
}

/** SFX + loudness controls shown inside the audio tab. */
@Composable
fun ProSfxAndLoudness(
    project: VideoProject,
    onApply: (VideoProject) -> Unit,
    onAudioExport: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loudnessReport by remember { mutableStateOf("") }
    var measuring by remember { mutableStateOf(false) }
    var measuredPlan by remember { mutableStateOf<AutoLoudnessPlan?>(null) }

    SubHeader(Icons.Default.LibraryMusic,
        tr("مؤثرات وتطبيع وتصدير صوتي", "SFX, loudness and audio export"))
    ChoiceRow(tr("مؤثر الانتقال", "Transition SFX"),
        sfxSpecs.map { it.id to localizedLabel(it.labelAr, it.labelEn) },
        project.sfxStyle) { id ->
        onApply(project.copy(sfxStyle = id))
    }
    if (sfxSpecById(project.sfxStyle).durationMs > 0) {
        Text(tr("مستوى المؤثر: ${project.sfxVolumePercent}٪",
            "SFX level: ${project.sfxVolumePercent}%"),
            style = MaterialTheme.typography.bodySmall)
        GoldSlider(value = project.sfxVolumePercent / 100f,
            onValueChange = {
                onApply(project.copy(
                    sfxVolumePercent = (it * 100).roundToInt().coerceIn(0, 100)))
            },
            valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
        Text(sfxSummaryAr(project.scenes, project.sfxStyle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = project.autoLoudness,
            onCheckedChange = { onApply(project.copy(autoLoudness = it)) })
        Text(tr("تطبيع مستوى تلقائي عند التصدير",
            "Automatic level balancing on export"),
            style = MaterialTheme.typography.bodyMedium)
    }
    Text(tr("الهدف: ${project.loudnessTargetLufs.roundToInt()} LUFS (تقريب)",
        "Target: ${project.loudnessTargetLufs.roundToInt()} LUFS (approximate)"),
        style = MaterialTheme.typography.bodySmall)
    GoldSlider(value = project.loudnessTargetLufs,
        onValueChange = {
            onApply(project.copy(
                loudnessTargetLufs = it.coerceIn(-23f, -9f)))
        },
        valueRange = -23f..-9f, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(enabled = !measuring, onClick = {
            measuring = true
            loudnessReport = tr("جارٍ قياس المسارات…",
                "Measuring the tracks…")
            scope.launch {
                val plan = withContext(Dispatchers.IO) {
                    runCatching { buildProjectLoudnessPlan(context, project) }
                        .getOrNull()
                }
                measuredPlan = plan
                measuring = false
                loudnessReport = if (plan == null)
                    tr("تعذّر القياس", "Measurement failed")
                else autoLoudnessSummaryAr(plan)
            }
        }) {
            Text(if (measuring) tr("يقيس…", "Measuring…")
            else tr("اقس مستوى الصوت الآن", "Measure the level now"))
        }
        if (measuredPlan != null) {
            TextButton(onClick = {
                val plan = measuredPlan ?: return@TextButton
                onApply(applyAutoLoudness(project, plan))
                loudnessReport = tr(
                    "طُبّقت الموازنة على مستويات المشروع",
                    "Balancing applied to the project levels")
            }) { Text(tr("طبّق الموازنة", "Apply balancing")) }
        }
        TextButton(onClick = {
            onApply(resetLoudness(project))
            loudnessReport = tr("أُعيدت المستويات إلى 100٪",
                "Levels reset to 100%")
        }) { Text(tr("تصفير", "Reset")) }
    }
    if (loudnessReport.isNotBlank()) {
        Text(loudnessReport, style = MaterialTheme.typography.bodySmall,
            color = StudioGoldBright)
    }

    Deep3DButton51(tr("تصدير صوتي فقط (بودكاست .m4a)",
        "Audio-only export (podcast .m4a)"),
        Icons.Default.Tune, Modifier.fillMaxWidth()) { onAudioExport() }
    Text(tr("يُصدَّر المزيج الصوتي نفسه (راوٍ + موسيقى + خفض + مؤثرات) بلا فيديو.",
        "Exports the same audio mix (voice + music + ducking + SFX) " +
            "without video."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Export queue tab: inspect, add, retry and run the next audio export. */
@Composable
fun ProQueueTab(
    queue: ExportQueue,
    status: String,
    onAdd: () -> Unit,
    onNext: () -> Unit,
    onRetry: () -> Unit,
    onClearFinished: () -> Unit,
    onRemove: (String) -> Unit
) {
    SubHeader(Icons.Default.Storage, tr("طابور التصدير", "Export queue"))
    Text(queueSummaryAr(queue), fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.bodyMedium)
    Text(tr("الطابور يحفظ حالته على الهاتف؛ إن أُغلق التطبيق أثناء التصدير " +
        "يُستكمل العنصر تلقائيًا عند إعادة الفتح.",
        "The queue is stored on the phone; if the app is closed while " +
            "exporting, the item resumes automatically on reopening."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onClick = onAdd) {
            Text(tr("أضف المشروع الحالي", "Add the current project"))
        }
        TextButton(enabled = queue.nextPending() != null,
            onClick = onNext) {
            Text(tr("صدّر التالي (صوتي)", "Export the next one (audio)"))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(enabled = queue.failedCount > 0,
            onClick = onRetry) {
            Text(tr("أعد المحاولة للفاشلة", "Retry the failed ones"))
        }
        TextButton(enabled = queue.doneCount > 0,
            onClick = onClearFinished) {
            Text(tr("أفرغ المنتهية", "Clear the finished ones"))
        }
    }
    if (status.isNotBlank()) {
        Text(status, style = MaterialTheme.typography.bodySmall,
            color = StudioGoldBright)
    }
    if (queue.items.isEmpty()) {
        Text(tr("لا عناصر بعد.", "No items yet."),
            style = MaterialTheme.typography.bodySmall)
    }
    queue.items.forEach { item ->
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(10.dp)) {
                Text(item.title.ifBlank { item.projectId },
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium)
                Text(queueItemLabelAr(item),
                    style = MaterialTheme.typography.bodySmall)
                if (item.outputPath.isNotBlank()) {
                    Text(item.outputPath,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { onRemove(item.projectId) }) {
                    Text(tr("إزالة", "Remove"))
                }
            }
        }
    }
}

/** Small labelled text input used by the cinema tab. */
@Composable
private fun OutlinedTextInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth())
}

/** Clipboard helper that never throws (some devices deny the service). */
fun copyTextToClipboard(context: Context, label: String, text: String) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
            as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}

/** Files the queue writes completed audio exports into. */
fun queueExportDir(context: Context): java.io.File {
    val base = context.getExternalFilesDir(null) ?: context.filesDir
    val dir = java.io.File(base, "exports")
    if (!dir.exists()) dir.mkdirs()
    return dir
}

/** Where the persistent queue lives. */
fun queueFile(context: Context): java.io.File =
    java.io.File(context.filesDir, "export_queue.json")

/** Loads the queue, resuming anything that was interrupted. */
fun loadResumedQueue(context: Context): Pair<ExportQueue, Int> {
    val raw = runCatching {
        val file = queueFile(context)
        if (file.exists()) file.readText(Charsets.UTF_8) else null
    }.getOrNull()
    return resumeQueue(parseQueue(raw))
}

/** Persists the queue atomically (safe against a kill mid-write). */
fun saveQueue(context: Context, queue: ExportQueue) {
    runCatching {
        atomicWriteText(queueFile(context), serializeQueue(queue))
    }
}

/** Full in-app health check: every service reports what it really measured. */
@Composable
fun ProSelfCheckTab(project: VideoProject) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<SelfCheckReport?>(null) }
    var running by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf("") }

    SubHeader(Icons.Default.FactCheck,
        tr("فحص شامل للتطبيق", "Full app health check"))
    Text(tr("يشغّل كل خدمة فعليًا على هذا الجهاز: تحليل الوسائط، الترجمة، " +
        "الطابور، القوالب، الكاش، المؤثرات والبطاقات — ويعرض القياس.",
        "Runs every service for real on this device - media analysis, " +
            "captions, queue, templates, cache, SFX and slate rendering - " +
            "and shows the measurement."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Deep3DButton51(
        if (running) tr("جارٍ الفحص…", "Checking…")
        else tr("ابدأ الفحص الشامل", "Start the full check"),
        Icons.Default.FactCheck, Modifier.fillMaxWidth()) {
        if (!running) {
            running = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching { runFullSelfCheck(context, project) }
                        .getOrNull()
                }
                report = result
                running = false
            }
        }
    }
    val current = report
    if (current != null) {
        Text(tr("النتيجة: ${current.passed}/${current.total} ناجح " +
            "(${current.scorePercent}٪)",
            "Result: ${current.passed}/${current.total} passed " +
                "(${current.scorePercent}%)"),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = {
            copyTextToClipboard(context, "self-check",
                selfCheckReportText(current))
            copied = tr("نُسخ تقرير الفحص", "Health report copied")
        }) { Text(tr("انسخ التقرير", "Copy the report")) }
        if (copied.isNotBlank()) {
            Text(copied, style = MaterialTheme.typography.bodySmall,
                color = StudioGoldBright)
        }
        current.results.forEach { result ->
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (result.ok) Icons.Default.CheckCircle
                            else Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (result.ok) StudioGoldBright
                            else MaterialTheme.colorScheme.error)
                        Text("  ${result.titleAr}",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(result.detailAr,
                        style = MaterialTheme.typography.bodySmall)
                    if (!result.ok && result.fixHintAr.isNotBlank()) {
                        Text(tr("إصلاح: ${result.fixHintAr}",
                            "Fix: ${result.fixHintAr}"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
