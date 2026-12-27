package com.arabicvideostudio.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// StudioProScreens — the "professional studio" surface built on top of the
// pure engines (StudioAudioLab, StudioCaptionLab, StudioVoicePlan,
// StudioCustomTemplates, StudioAssistantPro, StudioCacheManager).
//
// Everything here is additive: it reads the current project, shows what was
// actually measured, and writes changes back through onApply. Nothing in the
// dialog can crash the editor: audio decoding, file IO and template parsing
// are all wrapped in runCatching, and every engine call used here returns a
// safe value for empty/invalid input.
// ---------------------------------------------------------------------------

/** Tab labels for the professional studio dialog. */
/** Tab titles, resolved in the current UI language on every read. */
val proToolTabs: List<String>
    get() = listOf(
        tr("الصوت", "Audio"), tr("الترجمة", "Captions"),
        tr("سينمائي", "Cinema"), tr("القوالب", "Templates"),
        tr("الأصوات", "Voices"), tr("المساعد", "Assistant"),
        tr("المساحة", "Storage"), tr("الطابور", "Queue"),
        tr("الفحص", "Health"))

@Composable
fun StudioProToolsDialog(
    project: VideoProject,
    onApply: (VideoProject) -> Unit,
    onClose: () -> Unit,
    onAudioExport: () -> Unit = {},
    onBundleExport: () -> Unit = {},
    onBundleImport: () -> Unit = {},
    queue: ExportQueue = ExportQueue(),
    queueStatus: String = "",
    onQueueAdd: () -> Unit = {},
    onQueueNext: () -> Unit = {},
    onQueueRetry: () -> Unit = {},
    onQueueClearFinished: () -> Unit = {},
    onQueueRemove: (String) -> Unit = {}
) {
    var tab by remember { mutableStateOf(0) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(Modifier.fillMaxSize().padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Tune, contentDescription = null,
                        tint = StudioGoldBright)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(tr("الاستوديو الاحترافي", "Pro studio"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold)
                        Text(project.title.ifBlank { tr("مشروع بلا عنوان", "Untitled project") },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1)
                    }
                    TextButton(onClick = onClose) { Text(tr("إغلاق", "Close")) }
                }
                Spacer(Modifier.height(8.dp))
                ChoiceRow(tr("الأداة", "Tool"),
                    proToolTabs.mapIndexed { index, label ->
                        index.toString() to label
                    },
                    tab.toString()) { tab = it.toIntOrNull() ?: 0 }
                Spacer(Modifier.height(8.dp))
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (tab) {
                        0 -> Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProAudioTab(project, onApply)
                            ProSfxAndLoudness(project, onApply,
                                onAudioExport)
                        }
                        1 -> ProCaptionTab(project, onApply)
                        2 -> ProCinemaTab(project, onApply,
                            onBundleExport, onBundleImport)
                        3 -> ProTemplatesTab(project, onApply)
                        4 -> ProVoiceTab(project, onApply)
                        5 -> ProAssistantTab(project, onApply)
                        6 -> ProCacheTab()
                        7 -> ProQueueTab(queue, queueStatus,
                            onQueueAdd, onQueueNext, onQueueRetry,
                            onQueueClearFinished, onQueueRemove)
                        else -> ProSelfCheckTab(project)
                    }
                }
            }
        }
    }
}

// --- audio ------------------------------------------------------------------

@Composable
private fun ProAudioTab(project: VideoProject, onApply: (VideoProject) -> Unit) {
    val context = LocalContext.current
    var decoded by remember { mutableStateOf<DecodedPcm?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(project.narrationAudioUri) {
        decoded = null
        failed = false
        if (project.narrationAudioUri.isBlank()) return@LaunchedEffect
        loading = true
        val result = withContext(Dispatchers.IO) {
            runCatching {
                decodeMonoPcmSafe(context, project.narrationAudioUri,
                    maxSeconds = 300)
            }.getOrNull()
        }
        loading = false
        decoded = result
        failed = result == null
    }

    SubHeader(Icons.Default.LibraryMusic, tr("الصوت والتعليق", "Audio and narration"))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = project.ducking,
            onCheckedChange = { onApply(project.copy(ducking = it)) })
        Text(tr("خفض الموسيقى أثناء كلام الراوي فقط (Sidechain حقيقي)", "Duck the music only while the narrator speaks (real sidechain)"),
            style = MaterialTheme.typography.bodyMedium)
    }
    if (project.ducking) {
        Text(tr("عمق الخفض: ${project.duckingLevelPercent}٪ ", "Ducking depth: ${project.duckingLevelPercent}% ") +
            "(≈ ${(20.0 * kotlin.math.log10(
                (project.duckingLevelPercent / 100f).coerceAtLeast(0.05f)))
                .roundToInt()} dB أثناء الكلام)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        GoldSlider(value = project.duckingLevelPercent / 100f,
            onValueChange = {
                onApply(project.copy(
                    duckingLevelPercent = (it * 100).toInt().coerceIn(0, 100)))
            },
            valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
        Text(tr("التطبيق يحدث تلقائيًا عند التصدير: يُفكّ صوت الراوي، ", "Applied automatically on export: the narration is decoded, ") +
            tr("تُستخرج مناطق الكلام، ثم تُخفَّض الموسيقى داخلها فقط.", "speech regions are detected and the music drops only inside them."),
            style = MaterialTheme.typography.bodySmall)
    }

    when {
        project.narrationAudioUri.isBlank() ->
            Text(tr("لا يوجد ملف تعليق مرفق — أرفق تعليقًا لتحليل الموجة والمستوى.", "No narration file attached - attach one to analyse the waveform and level."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        loading -> Text(tr("جارٍ فك وتحليل صوت التعليق…", "Decoding and analysing the narration…"),
            style = MaterialTheme.typography.bodySmall)
        failed -> Text(tr("تعذّر تحليل الصوت (صيغة غير مدعومة). ", "The audio could not be analysed (unsupported format). ") +
            tr("سيبقى التصدير يعمل بالخفض الثابت الآمن.", "Export keeps working with the safe fixed ducking."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error)
    }

    val pcm = decoded
    val wave = remember(pcm) {
        pcm?.let { downsampleWaveform(it.samples, buckets = 160, channels = 1) }
    }
    if (pcm != null && wave != null && wave.isNotEmpty()) {
        Canvas(Modifier.fillMaxWidth().height(70.dp)) {
            val barWidth = size.width / wave.size
            wave.forEachIndexed { index, value ->
                val h = (value.coerceIn(0f, 1f) * size.height)
                drawRect(
                    color = StudioGoldBright,
                    topLeft = Offset(index * barWidth, size.height - h),
                    size = Size(barWidth.coerceAtLeast(1f) * 0.82f,
                        h.coerceAtLeast(1f)))
            }
        }
        Text(tr("موجة حقيقية من ملف التعليق: ${formatDuration(pcm.durationMs / 1000)}", "Real waveform from the narration file: ${formatDuration(pcm.durationMs / 1000)}"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)

        val mix = remember(pcm) {
            runCatching {
                analyzeNarrationMix(pcm.samples, pcm.sampleRate)
            }.getOrNull()
        }
        if (mix != null) {
            Text(tr("المستوى التقريبي ${mix.measuredLufs.roundToInt()} ", "Approximate level ${mix.measuredLufs.roundToInt()} ") +
                tr("• الذروة ${mix.peakDb.roundToInt()} dB • ${mix.noteAr}", "• peak ${mix.peakDb.roundToInt()} dB • ${mix.noteEn}"),
                style = MaterialTheme.typography.bodySmall)
            Text(tr("تقدير مبسّط (ليس شهادة EBU R128).", "A simplified estimate (not an EBU R128 certificate)."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (mix.gainDb > 1.5f || mix.gainDb < -1.5f) {
                TextButton(onClick = {
                    onApply(project.copy(
                        narrationVolume = (project.narrationVolume * mix.gain)
                            .coerceIn(0.1f, 2f)))
                }) { Text(tr("اضبط مستوى التعليق حسب القياس", "Set the narration level from the measurement")) }
            }
        }

        val trimPlan = remember(pcm) {
            runCatching {
                planSilenceTrim(pcm.samples, pcm.sampleRate)
            }.getOrNull()
        }
        if (trimPlan != null && trimPlan.silences.isNotEmpty()) {
            Text(tr("صمت مكتشف: ${formatDuration(trimPlan.removedMs / 1000)} ", "Silence detected: ${formatDuration(trimPlan.removedMs / 1000)} ") +
                tr("(${trimPlan.removedPercent.roundToInt()}٪ من المسار) ", "(${trimPlan.removedPercent.roundToInt()}% of the track) ") +
                tr("في ${trimPlan.silences.size} موضعًا", "in ${trimPlan.silences.size} places"),
                style = MaterialTheme.typography.bodySmall)
            val leading = trimPlan.silences.firstOrNull { it.startMs == 0 }
            val trailing = trimPlan.silences.lastOrNull()
                ?.takeIf { it.endMs >= trimPlan.totalMs - 60 }
            if (leading != null || trailing != null) {
                TextButton(onClick = {
                    onApply(project.copy(
                        narrationTrimStartSec =
                            (leading?.endMs ?: 0) / 1000f,
                        narrationTrimEndSec = trailing?.let { it.startMs / 1000f }
                            ?: 0f))
                }) { Text(tr("قصّ الصمت من طرفي التعليق", "Trim the silence from both ends of the narration")) }
            }
        }
    }
}

// --- captions ---------------------------------------------------------------

@Composable
private fun ProCaptionTab(project: VideoProject, onApply: (VideoProject) -> Unit) {
    val cues = remember(project.subtitlesSrt) { parseSrt(project.subtitlesSrt).first }
    val analysis = remember(cues) { analyzeCaptions(cues) }
    var report by remember { mutableStateOf("") }
    var fontId by remember { mutableStateOf("system") }

    SubHeader(Icons.Default.Subtitles, tr("الترجمة والتدقيق", "Captions and audit"))
    Text(captionAuditSummary(analysis),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold)
    if (analysis.issues.isNotEmpty()) {
        analysis.issues.take(6).forEach { issue ->
            Text(tr("• ${issue.messageAr} — المقطع ${issue.cueIndex + 1}", "• ${issue.messageEn} - cue ${issue.cueIndex + 1}"),
                style = MaterialTheme.typography.bodySmall)
        }
        if (analysis.issues.size > 6) {
            Text(tr("… و${analysis.issues.size - 6} ملاحظة أخرى", "… and ${analysis.issues.size - 6} more issues"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Deep3DButton51(tr("إصلاح الترجمة تلقائيًا", "Repair the captions automatically"),
            Icons.Default.AutoAwesome, Modifier.fillMaxWidth()) {
            val fixed = autoFixCaptions(cues)
            if (fixed.cues.isEmpty()) {
                report = tr("لا شيء لإصلاحه", "Nothing to repair")
            } else {
                onApply(project.copy(
                    subtitlesSrt = formatSrt(fixed.cues),
                    subtitleBurnIn = true))
                report = tr("أُصلح ${fixed.changedCount} مقطعًا", "Repaired ${fixed.changedCount} cues") +
                    if (fixed.addedCount > 0) tr(" وأُضيف ${fixed.addedCount}", " and added ${fixed.addedCount}") else ""
            }
        }
    } else if (analysis.cueCount > 0) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.CheckCircle, contentDescription = null,
                tint = StudioGoldBright)
            Spacer(Modifier.width(6.dp))
            Text(tr("لا ملاحظات على التوقيت أو الطول", "No timing or length issues"),
                style = MaterialTheme.typography.bodySmall)
        }
    }
    if (report.isNotBlank()) {
        Text(report, style = MaterialTheme.typography.bodySmall,
            color = StudioGoldBright)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = project.subtitleBurnIn,
            onCheckedChange = { onApply(project.copy(subtitleBurnIn = it)) })
        Text(tr("حرق الترجمة داخل الفيديو", "Burn the captions into the video"),
            style = MaterialTheme.typography.bodyMedium)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = project.subtitleBackground,
            onCheckedChange = { onApply(project.copy(subtitleBackground = it)) })
        Text(tr("خلفية نصية خلف الترجمة", "Text background behind the captions"),
            style = MaterialTheme.typography.bodyMedium)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = project.karaokeHighlight,
            onCheckedChange = { onApply(project.copy(karaokeHighlight = it)) })
        Text(tr("تمييز الكلمة المنطوقة (Karaoke) عند الحرق", "Highlight the spoken word (karaoke) when burning in"),
            style = MaterialTheme.typography.bodyMedium)
    }
    Text(tr("حجم الترجمة: ${(project.subtitleScale * 100).roundToInt()}٪", "Caption size: ${(project.subtitleScale * 100).roundToInt()}%"),
        style = MaterialTheme.typography.bodySmall)
    GoldSlider(value = project.subtitleScale,
        onValueChange = {
            onApply(project.copy(subtitleScale = it.coerceIn(0.6f, 2f)))
        },
        valueRange = 0.6f..2f, modifier = Modifier.fillMaxWidth())
    ChoiceRow(tr("موضع الترجمة", "Caption position"),
        listOf("bottom" to tr("أسفل", "Bottom"), "center" to tr("وسط", "Center"), "top" to tr("أعلى", "Top")),
        project.subtitlePosition) { onApply(project.copy(subtitlePosition = it)) }

    ChoiceRow(tr("خط الترجمة", "Caption font"),
        arabicCaptionFonts.map { it.id to it.labelAr }, fontId) {
        fontId = it
    }
    val fontNote = arabicCaptionFontById(fontId)
    Text(localizedLabel(fontNote.noteAr, fontNote.noteEn) +
        tr(" — الخطوط المضمّنة ", " - bundled fonts ") +
        tr("قيد الإضافة؛ الحالي يستخدم خط النظام العربي الآمن.", "Coming soon; the app currently uses the safe Arabic system font."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
}

// --- templates --------------------------------------------------------------

private fun templatesFile(context: Context): File =
    File(context.filesDir, "studio_templates.json")

private fun loadTemplates(context: Context): List<CustomTemplate> = runCatching {
    val file = templatesFile(context)
    parseTemplates(if (file.exists()) file.readText(Charsets.UTF_8) else null)
}.getOrDefault(emptyList())

private fun storeTemplates(context: Context, templates: List<CustomTemplate>) {
    runCatching {
        atomicWriteText(templatesFile(context), serializeTemplates(templates))
    }
}

@Composable
private fun ProTemplatesTab(project: VideoProject, onApply: (VideoProject) -> Unit) {
    val context = LocalContext.current
    var templates by remember { mutableStateOf(loadTemplates(context)) }
    var report by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }
    var showImport by remember { mutableStateOf(false) }

    SubHeader(Icons.Default.Save, tr("القوالب المخصصة", "Custom templates"))
    Text(tr("يحفظ القالب الأسلوب والصوت والترجمة وإعدادات التصدير ", "A template stores the style, audio, captions and export settings ") +
        tr("وهيكل المشاهد — بلا أي وسائط. لذلك يصلح لكل الحلقات.", "plus the scene structure - with no media, so it fits every episode."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Deep3DButton51(tr("احفظ هذا المشروع كقالب", "Save this project as a template"),
        Icons.Default.Save, Modifier.fillMaxWidth()) {
        val name = project.title.ifBlank { tr("قالب ${templates.size + 1}", "Template ${templates.size + 1}") }
        val template = templateFromProject(project, name)
        templates = upsertTemplate(templates, template)
        storeTemplates(context, templates)
        report = tr("حُفظ «${template.name}» (${template.sceneCount} مشاهد)", "Saved \"${template.name}\" (${template.sceneCount} scenes)")
    }
    if (report.isNotBlank()) {
        Text(report, style = MaterialTheme.typography.bodySmall,
            color = StudioGoldBright)
    }
    if (templates.isEmpty()) {
        Text(tr("لا قوالب بعد.", "No templates yet."), style = MaterialTheme.typography.bodySmall)
    }
    templates.forEach { template ->
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(template.name, fontWeight = FontWeight.Bold)
                Text(templateSummary(template),
                    style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        onApply(applyTemplateToProject(project, template))
                        report = tr("طُبّق «${template.name}» على هذا المشروع", "Applied \"${template.name}\" to this project")
                    }) { Text(tr("طبّق", "Apply")) }
                    TextButton(onClick = {
                        templates = deleteTemplate(templates, template.id)
                        storeTemplates(context, templates)
                        report = tr("حُذف «${template.name}»", "Deleted \"${template.name}\"")
                    }) { Text(tr("حذف", "Delete")) }
                }
            }
        }
    }
    TextButton(onClick = { showImport = !showImport }) {
        Text(if (showImport) tr("إخفاء الاستيراد", "Hide the import") else tr("استورد حزمة قوالب من نص", "Import a template bundle from text"))
    }
    if (showImport) {
        OutlinedTextField(
            value = importText,
            onValueChange = { importText = it },
            label = { Text(tr("الصق حزمة القوالب هنا", "Paste the template bundle here")) },
            modifier = Modifier.fillMaxWidth())
        TextButton(onClick = {
            val imported = readTemplatePack(importText)
            if (imported.isEmpty()) {
                report = tr("لا قوالب صالحة في هذا النص", "No valid templates in this text")
            } else {
                var merged = templates
                imported.forEach { merged = upsertTemplate(merged, it) }
                templates = merged
                storeTemplates(context, merged)
                importText = ""
                showImport = false
                report = tr("استُوردت ${imported.size} قالبًا", "Imported ${imported.size} templates")
            }
        }) { Text(tr("استورد", "Import")) }
    }
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(tr("تقرير جودة المشروع", "Project quality report"), fontWeight = FontWeight.Bold)
            Text(buildProjectQualityReport(project),
                style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = {
                val clipboard = context.getSystemService(
                    Context.CLIPBOARD_SERVICE) as? ClipboardManager
                runCatching {
                    clipboard?.setPrimaryClip(ClipData.newPlainText(
                        "quality-report",
                        buildProjectQualityReport(project)))
                }
                report = tr("نُسخ تقرير الجودة", "Quality report copied")
            }) { Text(tr("انسخ التقرير", "Copy the report")) }
        }
    }
    if (templates.isNotEmpty()) {
        TextButton(onClick = {
            val pack = buildTemplatePack(templates, tr("قوالب ${project.title}", "Templates for ${project.title}"))
            val clipboard = context.getSystemService(
                Context.CLIPBOARD_SERVICE) as? ClipboardManager
            runCatching {
                clipboard?.setPrimaryClip(
                    ClipData.newPlainText("templates", pack))
            }
            report = tr("نُسخت حزمة القوالب — يمكنك لصقها في أي تطبيق أو ملف", "Template bundle copied - paste it into any app or file")
        }) { Text(tr("انسخ حزمة القوالب (نص)", "Copy the template bundle (text)")) }
    }
}

// --- voice plan -------------------------------------------------------------

@Composable
private fun ProVoiceTab(project: VideoProject, onApply: (VideoProject) -> Unit) {
    var dialectId by remember {
        mutableStateOf(taifDialects.firstOrNull()?.id ?: "hadhrami")
    }
    var roleId by remember {
        mutableStateOf(taifVoiceRoles.firstOrNull()?.id ?: "narrator_boy14")
    }
    var alternate by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf("") }

    SubHeader(Icons.Default.RecordVoiceOver, tr("طيف — اللهجة والشخصيات", "Taif - dialect and characters"))
    Text(tr("تُبنى خطة صوت لكل مشهد من تعليقه، ويُطبَّق الأسلوب على ", "A voice plan is built per scene from its narration, and the style is applied to ") +
        tr("الصوت فقط — لا تُمس الوسائط ولا النصوص.", "audio only - media and text are untouched."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    ChoiceRow(tr("اللهجة", "Dialect"),
        taifDialects.map { it.id to it.labelAr }, dialectId) { dialectId = it }
    ChoiceRow(tr("الشخصية", "Character"),
        taifVoiceRoles.map { it.id to it.labelAr }, roleId) { roleId = it }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = alternate,
            onCheckedChange = { alternate = it })
        Text(tr("أدوار متبادلة بين المشاهد (حلقة بمتحدثين)", "Alternating roles between scenes (two-host episode)"),
            style = MaterialTheme.typography.bodyMedium)
    }
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(tr("معاينة السطر الافتتاحي", "Opening line preview"),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold)
            Text(taifPreviewLine(dialectId, roleId),
                style = MaterialTheme.typography.bodyMedium)
        }
    }
    val plan = remember(project.scenes, dialectId, roleId, alternate) {
        buildSceneVoiceAssignments(
            project.scenes, dialectId, roleId, alternate)
    }
    Text(voicePlanSummary(plan), style = MaterialTheme.typography.bodySmall)
    if (plan.isNotEmpty()) {
        plan.take(4).forEach { assignment ->
            Text("• ${assignment.sceneIndex + 1}. ${assignment.sceneTitle} — " +
                assignment.labelAr,
                style = MaterialTheme.typography.bodySmall)
        }
    }
    Deep3DButton51(tr("طبّق خطة الأصوات على المشاهد", "Apply the voice plan to the scenes"),
        Icons.Default.RecordVoiceOver, Modifier.fillMaxWidth()) {
        onApply(applySceneVoiceAssignments(project, plan))
        report = tr("طُبّقت الخطة على ${plan.size} مشهدًا", "The plan was applied to ${plan.size} scenes")
    }
    if (report.isNotBlank()) {
        Text(report, style = MaterialTheme.typography.bodySmall,
            color = StudioGoldBright)
    }
}

// --- assistant --------------------------------------------------------------

@Composable
private fun ProAssistantTab(project: VideoProject, onApply: (VideoProject) -> Unit) {
    val issues = remember(project) { analyzeProjectIssues(project) }
    SubHeader(Icons.Default.AutoAwesome, tr("المساعد الذكي", "Smart assistant"))
    if (issues.isEmpty()) {
        Text(tr("لا ملاحظات: كل ما يمكن إصلاحه سليم في هذا المشروع.", "No notes: everything repairable is already healthy in this project."),
            style = MaterialTheme.typography.bodyMedium)
    }
    issues.forEach { issue ->
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(issue.titleAr, fontWeight = FontWeight.Bold)
                if (issue.detailAr.isNotBlank()) {
                    Text(issue.detailAr,
                        style = MaterialTheme.typography.bodySmall)
                }
                if (issue.fixId.isNotBlank()) {
                    TextButton(onClick = {
                        onApply(applyAssistantFix(project, issue.fixId))
                    }) { Text(tr("أصلح الآن", "Repair now")) }
                }
            }
        }
    }
    if (oneTapFixIds(issues).isNotEmpty()) {
        Deep3DButton51(tr("أصلح كل الملاحظات دفعة واحدة", "Repair every note in one tap"),
            Icons.Default.DoneAll, Modifier.fillMaxWidth()) {
            val (fixed, _) = applyAllAssistantFixes(project, issues)
            onApply(fixed)
        }
    }
}

// --- cache ------------------------------------------------------------------

@Composable
private fun ProCacheTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var buckets by remember { mutableStateOf(emptyList<CacheBucket>()) }
    var usages by remember { mutableStateOf(emptyList<CacheUsage>()) }
    var loading by remember { mutableStateOf(true) }
    var report by remember { mutableStateOf("") }

    fun refresh() {
        scope.launch {
            loading = true
            val built = runCatching {
                studioCacheBuckets(context.filesDir, context.cacheDir,
                    context.getExternalFilesDir(null))
            }.getOrDefault(emptyList())
            buckets = built
            usages = withContext(Dispatchers.IO) {
                runCatching { measureCache(built) }.getOrDefault(emptyList())
            }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    SubHeader(Icons.Default.Storage, tr("المساحة والكاش", "Storage and cache"))
    Text(cacheSummaryAr(usages, buckets),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold)
    Text(tr("التنظيف لا يمس المشاريع ولا ملفات المصادر أبدًا.", "Cleaning never touches the projects or the source files."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (loading) {
        Text(tr("جارٍ القياس…", "Measuring…"), style = MaterialTheme.typography.bodySmall)
    }
    buckets.forEach { bucket ->
        val usage = usages.firstOrNull { it.bucketId == bucket.id }
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(bucket.labelAr, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f))
                    Text(formatBytes(usage?.bytes ?: 0L),
                        style = MaterialTheme.typography.bodySmall)
                }
                Text(localizedLabel(bucket.noteAr, bucket.noteEn),
                    style = MaterialTheme.typography.bodySmall)
                if (!isCacheBucketSafeToClear(bucket)) {
                    Text(cacheBucketWarningAr(bucket),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                } else {
                    TextButton(onClick = {
                        val freed = clearCacheBucket(bucket)
                        report = tr("حُرّر ${formatBytes(freed)} من ${bucket.labelAr}", "Freed ${formatBytes(freed)} from ${bucket.labelEn}")
                        refresh()
                    }) { Text(tr("نظّف الآن", "Clean now")) }
                }
            }
        }
    }
    if (report.isNotBlank()) {
        Text(report, style = MaterialTheme.typography.bodySmall,
            color = StudioGoldBright)
    }
    TextButton(onClick = {
        val safe = buckets.filter { isCacheBucketSafeToClear(it) }
        val freed = clearCacheBuckets(safe)
        report = tr("حُرّر ${formatBytes(freed)} من الكاش الآمن", "Freed ${formatBytes(freed)} of safe cache")
        refresh()
    }) { Text(tr("نظّف كل الكاش الآمن", "Clean all safe cache")) }
}
