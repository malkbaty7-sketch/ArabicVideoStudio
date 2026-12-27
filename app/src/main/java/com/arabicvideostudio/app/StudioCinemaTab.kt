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

    SubHeader(Icons.Default.Movie, "الترقيات السينمائية")

    // --- colour grading -----------------------------------------------------
    Text("تلوين موحّد لكل المشاهد",
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.bodyMedium)
    ChoiceRow("فلتر التلوين",
        colorGrades.map { it.id to it.labelAr }, project.colorGrade) { id ->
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
            report = "نُقلت الترجمة إلى الوسط — خارج واجهة التطبيق"
        }) { Text("ارفع الترجمة إلى الوسط") }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, contentDescription = null,
                tint = StudioGoldBright)
            Text("  الترجمة داخل المنطقة الآمنة لـ ${platformLabelAr(project.platform)}",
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
            Text("فصول يوتيوب", fontWeight = FontWeight.Bold)
            Text(if (chapters.isBlank()) "أضف مشاهد لتُبنى الفصول"
                else chapters, style = MaterialTheme.typography.bodySmall)
            if (chapters.isNotBlank()) {
                TextButton(onClick = {
                    copyTextToClipboard(context, "chapters", chapters)
                    report = "نُسخت الفصول"
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                    Text("  انسخ الفصول")
                }
            }
        }
    }

    // --- intro / outro slates ----------------------------------------------
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = project.introCardEnabled,
            onCheckedChange = { onApply(project.copy(introCardEnabled = it)) })
        Text("مقدمة تلقائية (بطاقة عنوان)",
            style = MaterialTheme.typography.bodyMedium)
    }
    if (project.introCardEnabled) {
        Text("مدة المقدمة: ${project.introCardSeconds.roundToInt()}ث",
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
        Text("خاتمة تلقائية (شاشة CTA)",
            style = MaterialTheme.typography.bodyMedium)
    }
    if (project.outroCardEnabled) {
        Text("مدة الخاتمة: ${project.outroCardSeconds.roundToInt()}ث",
            style = MaterialTheme.typography.bodySmall)
        GoldSlider(value = project.outroCardSeconds,
            onValueChange = {
                onApply(project.copy(outroCardSeconds = it.coerceIn(1f, 10f)))
            },
            valueRange = 1f..10f, modifier = Modifier.fillMaxWidth())
        OutlinedTextInput(
            label = "نص الدعوة في الخاتمة",
            value = project.outroCtaText,
            onValueChange = { onApply(project.copy(outroCtaText = it)) })
    }
    OutlinedTextInput(
        label = "اسم العلامة/القناة على البطاقات",
        value = project.brandText,
        onValueChange = { onApply(project.copy(brandText = it)) })
    Text(slateSummaryAr(buildSlatePlan(project)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)

    // --- repurpose ----------------------------------------------------------
    val targetPlatform = oppositePlatform(project.platform)
    Deep3DButton51("حوّل إلى ${platformLabelAr(targetPlatform)}",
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
    Text("حزمة مشروع محمولة (.avs)",
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.bodyMedium)
    Text(bundleFormatNoteAr(), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onClick = onBundleExport) { Text("صدّر الحزمة") }
        TextButton(onClick = onBundleImport) { Text("استورد حزمة") }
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

    SubHeader(Icons.Default.LibraryMusic, "مؤثرات وتطبيع وتصدير صوتي")
    ChoiceRow("مؤثر الانتقال",
        sfxSpecs.map { it.id to it.labelAr }, project.sfxStyle) { id ->
        onApply(project.copy(sfxStyle = id))
    }
    if (sfxSpecById(project.sfxStyle).durationMs > 0) {
        Text("مستوى المؤثر: ${project.sfxVolumePercent}٪",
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
        Text("تطبيع مستوى تلقائي عند التصدير",
            style = MaterialTheme.typography.bodyMedium)
    }
    Text("الهدف: ${project.loudnessTargetLufs.roundToInt()} LUFS (تقريب)",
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
            loudnessReport = "جارٍ قياس المسارات…"
            scope.launch {
                val plan = withContext(Dispatchers.IO) {
                    runCatching { buildProjectLoudnessPlan(context, project) }
                        .getOrNull()
                }
                measuredPlan = plan
                measuring = false
                loudnessReport = if (plan == null) "تعذّر القياس"
                else autoLoudnessSummaryAr(plan)
            }
        }) { Text(if (measuring) "يقيس…" else "اقس مستوى الصوت الآن") }
        if (measuredPlan != null) {
            TextButton(onClick = {
                val plan = measuredPlan ?: return@TextButton
                onApply(applyAutoLoudness(project, plan))
                loudnessReport = "طُبّقت الموازنة على مستويات المشروع"
            }) { Text("طبّق الموازنة") }
        }
        TextButton(onClick = {
            onApply(resetLoudness(project))
            loudnessReport = "أُعيدت المستويات إلى 100٪"
        }) { Text("تصفير") }
    }
    if (loudnessReport.isNotBlank()) {
        Text(loudnessReport, style = MaterialTheme.typography.bodySmall,
            color = StudioGoldBright)
    }

    Deep3DButton51("تصدير صوتي فقط (بودكاست .m4a)",
        Icons.Default.Tune, Modifier.fillMaxWidth()) { onAudioExport() }
    Text("يُصدَّر المزيج الصوتي نفسه (راوٍ + موسيقى + خفض + مؤثرات) بلا فيديو.",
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
    SubHeader(Icons.Default.Storage, "طابور التصدير")
    Text(queueSummaryAr(queue), fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.bodyMedium)
    Text("الطابور يحفظ حالته على الهاتف؛ إن أُغلق التطبيق أثناء التصدير " +
        "يُستكمل العنصر تلقائيًا عند إعادة الفتح.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(onClick = onAdd) { Text("أضف المشروع الحالي") }
        TextButton(enabled = queue.nextPending() != null,
            onClick = onNext) { Text("صدّر التالي (صوتي)") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(enabled = queue.failedCount > 0,
            onClick = onRetry) { Text("أعد المحاولة للفاشلة") }
        TextButton(enabled = queue.doneCount > 0,
            onClick = onClearFinished) { Text("أفرغ المنتهية") }
    }
    if (status.isNotBlank()) {
        Text(status, style = MaterialTheme.typography.bodySmall,
            color = StudioGoldBright)
    }
    if (queue.items.isEmpty()) {
        Text("لا عناصر بعد.", style = MaterialTheme.typography.bodySmall)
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
                    Text("إزالة")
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

    SubHeader(Icons.Default.FactCheck, "فحص شامل للتطبيق")
    Text("يشغّل كل خدمة فعليًا على هذا الجهاز: تحليل الوسائط، الترجمة، " +
        "الطابور، القوالب، الكاش، المؤثرات والبطاقات — ويعرض القياس.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Deep3DButton51(
        if (running) "جارٍ الفحص…" else "ابدأ الفحص الشامل",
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
        Text("النتيجة: ${current.passed}/${current.total} ناجح " +
            "(${current.scorePercent}٪)",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = {
            copyTextToClipboard(context, "self-check",
                selfCheckReportText(current))
            copied = "نُسخ تقرير الفحص"
        }) { Text("انسخ التقرير") }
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
                        Text("إصلاح: ${result.fixHintAr}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
