package com.arabicvideostudio.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

// ---------------------------------------------------------------------------
// 3.7 generation history + cost/time tracking. Every generation attempt is
// logged locally with the project (platform/model/seed, sent/imported
// times, clip quality, verdict, user-entered cost). The app never pays or
// connects anywhere; costs are estimates the user types in.
// ---------------------------------------------------------------------------

const val MAX_GEN_ATTEMPTS = 500

data class GenAttempt(
    val id: String = UUID.randomUUID().toString(),
    val sceneId: String = "",
    val sceneTitle: String = "",
    val platform: String = "",
    val model: String = "",
    val seed: String = "",
    val sentAtMs: Long = 0L,
    val importedAtMs: Long = 0L,
    val quality: String = "",          // good|warn|poor|"" unchecked
    val verdict: String = "pending",   // pending|approved|rejected
    val reason: String = "",
    val cost: Double = 0.0,
    val currency: String = "USD"
)

fun genVerdictLabel(verdict: String): String = when (verdict) {
    "approved" -> tr("معتمدة", "Approved")
    "rejected" -> tr("مرفوضة", "Rejected")
    else -> tr("قيد الانتظار", "Pending")
}

fun parseGenHistory(json: String): List<GenAttempt> = try {
    val arr = JSONArray(json.ifBlank { "[]" })
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        GenAttempt(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            sceneId = o.optString("sceneId"),
            sceneTitle = o.optString("sceneTitle"),
            platform = o.optString("platform"),
            model = o.optString("model"),
            seed = o.optString("seed"),
            sentAtMs = o.optLong("sentAtMs"),
            importedAtMs = o.optLong("importedAtMs"),
            quality = o.optString("quality"),
            verdict = o.optString("verdict", "pending")
                .takeIf { it in listOf("pending", "approved", "rejected") }
                ?: "pending",
            reason = o.optString("reason"),
            cost = o.optDouble("cost", 0.0).coerceIn(0.0, 1_000_000.0),
            currency = o.optString("currency", "USD").ifBlank { "USD" })
    }.takeLast(MAX_GEN_ATTEMPTS)
} catch (_: Exception) {
    emptyList()
}

fun genHistoryToJson(attempts: List<GenAttempt>): String {
    val arr = JSONArray()
    attempts.takeLast(MAX_GEN_ATTEMPTS).forEach { a ->
        arr.put(JSONObject().put("id", a.id).put("sceneId", a.sceneId)
            .put("sceneTitle", a.sceneTitle).put("platform", a.platform)
            .put("model", a.model).put("seed", a.seed)
            .put("sentAtMs", a.sentAtMs).put("importedAtMs", a.importedAtMs)
            .put("quality", a.quality).put("verdict", a.verdict)
            .put("reason", a.reason).put("cost", a.cost)
            .put("currency", a.currency))
    }
    return arr.toString()
}

fun projectGenHistory(project: VideoProject): List<GenAttempt> =
    parseGenHistory(project.genHistoryJson)

fun withGenHistory(
    project: VideoProject, attempts: List<GenAttempt>
): VideoProject = project.copy(
    genHistoryJson = genHistoryToJson(attempts.takeLast(MAX_GEN_ATTEMPTS)))

/** Per-platform estimated cost map (user-entered), JSON object. */
fun parsePlatformCosts(json: String): Map<String, Double> = try {
    val o = JSONObject(json.ifBlank { "{}" })
    o.keys().asSequence().mapNotNull { key ->
        val value = o.optDouble(key, -1.0)
        if (key.isBlank() || value < 0) null else key to value
    }.toMap()
} catch (_: Exception) {
    emptyMap()
}

fun platformCostsToJson(costs: Map<String, Double>): String {
    val o = JSONObject()
    costs.entries.sortedBy { it.key }.forEach { (k, v) ->
        if (k.isNotBlank() && v >= 0) o.put(k, v) }
    return o.toString()
}

/** Estimated cost for one attempt on [platform]: platform price wins,
 *  then the project default. Currency is the project's. */
fun estimatedAttemptCost(project: VideoProject, platform: String): Double =
    parsePlatformCosts(project.genPlatformCostsJson)[platform]
        ?: project.genCostPerAttempt

fun newAttemptForScene(
    project: VideoProject, scene: Scene, nowMs: Long,
    imported: Boolean = false
): GenAttempt = GenAttempt(
    sceneId = scene.id, sceneTitle = scene.title,
    platform = scene.genPlatform,
    model = scene.genModel.ifBlank { project.genModelDefault },
    seed = scene.genSeed.ifBlank { project.projectSeed },
    sentAtMs = if (imported) 0L else nowMs,
    importedAtMs = if (imported) nowMs else 0L,
    cost = estimatedAttemptCost(project, scene.genPlatform),
    currency = project.genCostCurrency.ifBlank { "USD" })

/** Log a sent attempt for each given scene (bulk mark-sent / panel). */
fun logGenSent(
    project: VideoProject, sceneIds: Collection<String>,
    nowMs: Long = System.currentTimeMillis()
): VideoProject {
    if (sceneIds.isEmpty()) return project
    val attempts = projectGenHistory(project).toMutableList()
    project.scenes.filter { it.id in sceneIds }.forEach { scene ->
        attempts += newAttemptForScene(project, scene, nowMs)
    }
    return withGenHistory(project, attempts)
}

private fun updateLatestAttempt(
    project: VideoProject, sceneId: String,
    createIfMissing: (Scene) -> GenAttempt?,
    update: (GenAttempt) -> GenAttempt
): VideoProject {
    val attempts = projectGenHistory(project).toMutableList()
    val index = attempts.indexOfLast { it.sceneId == sceneId }
    if (index >= 0) {
        attempts[index] = update(attempts[index])
    } else {
        val scene = project.scenes.firstOrNull { it.id == sceneId }
            ?: return project
        val created = createIfMissing(scene) ?: return project
        attempts += update(created)
    }
    return withGenHistory(project, attempts)
}

/** A clip arrived for a scene: close its pending attempt's wait time. */
fun logGenImported(
    project: VideoProject, sceneIds: Collection<String>,
    nowMs: Long = System.currentTimeMillis()
): VideoProject {
    var result = project
    sceneIds.forEach { sceneId ->
        result = updateLatestAttempt(result, sceneId,
            createIfMissing = { scene ->
                newAttemptForScene(result, scene, nowMs, imported = true) },
            update = { it.copy(importedAtMs = nowMs,
                sceneTitle = result.scenes.firstOrNull { s ->
                    s.id == sceneId }?.title ?: it.sceneTitle) })
    }
    return result
}

fun logGenQuality(
    project: VideoProject, sceneId: String, quality: String,
    nowMs: Long = System.currentTimeMillis()
): VideoProject = updateLatestAttempt(project, sceneId,
    createIfMissing = { scene ->
        newAttemptForScene(project, scene, nowMs, imported = true) },
    update = { it.copy(quality = quality) })

fun logGenVerdict(
    project: VideoProject, sceneId: String, verdict: String,
    reason: String = "", nowMs: Long = System.currentTimeMillis()
): VideoProject = updateLatestAttempt(project, sceneId,
    createIfMissing = { scene ->
        newAttemptForScene(project, scene, nowMs, imported = true) },
    update = { it.copy(verdict = verdict,
        reason = reason.ifBlank { it.reason }) })

/** 4.3: a verdict moves the scene itself, not only the history log.
 *  Approve requires attached media and walks imported->checked->approved;
 *  reject marks the scene for regeneration. Pure and unit-tested. */
fun applyGenVerdict(project: VideoProject, sceneId: String,
                    verdict: String): VideoProject {
    val scene = project.scenes.firstOrNull { it.id == sceneId }
        ?: return project
    val updated = when (verdict) {
        "approved" -> {
            if (scene.videoUri.isBlank() && scene.imageUri.isBlank())
                return project
            var current = scene
            if (effectiveGenState(current) == "imported")
                current = transitionSceneGen(current, "checked") ?: current
            transitionSceneGen(current, "approved") ?: current.copy(
                genState = "approved", status = genStateLabel("approved"))
        }
        "rejected" -> markSceneNeedsRegen(scene, "manual",
            scene.regenReason)
        else -> scene
    }
    return project.copy(scenes = project.scenes.map {
        if (it.id == sceneId) updated else it })
}

data class GenStats(
    val attempts: Int,
    val approved: Int,
    val rejected: Int,
    val pending: Int,
    val successRatePercent: Int,   // approved / decided, 0 when none decided
    val avgWaitMs: Long,           // sent -> imported, 0 when unknown
    val totalWaitMs: Long,
    val costByCurrency: Map<String, Double>,
    val attemptsByPlatform: Map<String, Int>,
    val attemptsByScene: Map<String, Int>
)

fun generationStats(attempts: List<GenAttempt>): GenStats {
    val approved = attempts.count { it.verdict == "approved" }
    val rejected = attempts.count { it.verdict == "rejected" }
    val decided = approved + rejected
    val waits = attempts.filter {
        it.sentAtMs > 0 && it.importedAtMs >= it.sentAtMs
    }.map { it.importedAtMs - it.sentAtMs }
    return GenStats(
        attempts = attempts.size,
        approved = approved,
        rejected = rejected,
        pending = attempts.size - decided,
        successRatePercent = if (decided == 0) 0
            else (approved * 100.0 / decided).toInt(),
        avgWaitMs = if (waits.isEmpty()) 0L else waits.sum() / waits.size,
        totalWaitMs = waits.sum(),
        costByCurrency = attempts.filter { it.cost > 0 }
            .groupBy { it.currency.ifBlank { "USD" } }
            .mapValues { (_, list) -> list.sumOf { it.cost } },
        attemptsByPlatform = attempts
            .groupBy { it.platform.ifBlank { tr("بلا منصة", "No platform") } }
            .mapValues { it.value.size },
        attemptsByScene = attempts.groupBy { it.sceneId }
            .mapValues { it.value.size })
}

fun formatCost(amount: Double, currency: String): String =
    String.format(Locale.US, "%.2f %s", amount, currency)

fun formatWaitMs(ms: Long): String = when {
    ms <= 0 -> tr("غير معروف", "Unknown")
    ms < 60_000 -> tr("${ms / 1000}ث", "${ms / 1000}s")
    ms < 3_600_000 -> tr("${ms / 60_000}د", "${ms / 60_000}m")
    else -> String.format(Locale.US, "%.1fساعة", ms / 3_600_000.0)
}

fun genStatsLabel(project: VideoProject): String {
    val stats = generationStats(projectGenHistory(project))
    if (stats.attempts == 0)
        return tr("سجل التوليد: لا محاولات مسجلة بعد", "Generation log: no attempts recorded yet")
    val cost = if (stats.costByCurrency.isEmpty()) tr("بلا كلفة مدخلة", "no cost entered")
        else stats.costByCurrency.entries.joinToString(" + ") {
            formatCost(it.value, it.key) }
    return tr("سجل التوليد: ${stats.attempts} محاولة، ", "Generation log: ${stats.attempts} attempts, ") +
        tr("معتمدة ${stats.approved}، مرفوضة ${stats.rejected}، ",
            "approved ${stats.approved}, rejected ${stats.rejected}, ") +
        tr("نجاح ${stats.successRatePercent}٪، ",
            "${stats.successRatePercent}% success, ") +
        tr("متوسط انتظار ${formatWaitMs(stats.avgWaitMs)}، الكلفة $cost",
            "average wait ${formatWaitMs(stats.avgWaitMs)}, cost $cost")
}

/** Full exportable generation report (copy/save). */
fun generationReportText(project: VideoProject): String {
    val attempts = projectGenHistory(project)
    val stats = generationStats(attempts)
    val sb = StringBuilder()
    sb.appendLine(tr("تقرير توليد: ${project.title}", "Generation report: ${project.title}"))
    sb.appendLine(genStatsLabel(project))
    sb.appendLine(tr("المشاهد المعتمدة: ${generationProgressLabel(project.scenes)}", "Approved scenes: ${generationProgressLabel(project.scenes)}"))
    if (stats.attemptsByPlatform.isNotEmpty()) {
        sb.appendLine(tr("المحاولات حسب المنصة: ", "Attempts per platform: ") +
            stats.attemptsByPlatform.entries.sortedByDescending { it.value }
                .joinToString(tr("، ", ", ")) { "${it.key}: ${it.value}" })
    }
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    project.scenes.forEachIndexed { index, scene ->
        val sceneAttempts = attempts.filter { it.sceneId == scene.id }
        sb.appendLine()
        sb.appendLine(tr("المشهد ${index + 1}: ${scene.title} — ", "Scene ${index + 1}: ${scene.title} - ") +
            "${genStateLabel(effectiveGenState(scene))} - " +
            tr("${sceneAttempts.size} محاولة", "${sceneAttempts.size} attempt(s)"))
        sceneAttempts.forEachIndexed { i, a ->
            sb.appendLine("  ${i + 1}) ${a.platform.ifBlank { tr("بلا منصة", "No platform") }}" +
                (if (a.model.isNotBlank()) " / ${a.model}" else "") +
                (if (a.seed.isNotBlank()) tr(" / بذرة ${a.seed}", " / seed ${a.seed}") else "") +
                " — ${genVerdictLabel(a.verdict)}" +
                (if (a.quality.isNotBlank())
                    tr(" — جودة ${clipQualityLabel(a.quality)}", " - quality ${clipQualityLabel(a.quality)}") else "") +
                (if (a.sentAtMs > 0)
                    tr(" — أُرسل ${fmt.format(Date(a.sentAtMs))}", " - sent ${fmt.format(Date(a.sentAtMs))}") else "") +
                (if (a.importedAtMs > 0)
                    tr(" — استُورد ${fmt.format(Date(a.importedAtMs))}", " - imported ${fmt.format(Date(a.importedAtMs))}") else "") +
                (if (a.sentAtMs > 0 && a.importedAtMs >= a.sentAtMs)
                    tr(" — انتظار ${formatWaitMs(a.importedAtMs - a.sentAtMs)}", " - wait ${formatWaitMs(a.importedAtMs - a.sentAtMs)}")
                 else "") +
                (if (a.cost > 0)
                    " — ${formatCost(a.cost, a.currency)}" else "") +
                (if (a.reason.isNotBlank()) " — ${a.reason}" else ""))
        }
    }
    val orphans = attempts.filter { a ->
        project.scenes.none { it.id == a.sceneId } }
    if (orphans.isNotEmpty()) {
        sb.appendLine()
        sb.appendLine(tr("محاولات لمشاهد محذوفة: ${orphans.size}", "Attempts for deleted scenes: ${orphans.size}"))
        orphans.forEach { a ->
            sb.appendLine("  - ${a.sceneTitle.ifBlank { "مشهد محذوف" }} — " +
                "${a.platform.ifBlank { tr("بلا منصة", "No platform") }} — " +
                genVerdictLabel(a.verdict) +
                if (a.cost > 0) " — ${formatCost(a.cost, a.currency)}"
                else "")
        }
    }
    sb.appendLine()
    sb.appendLine(tr("ملاحظة: الكلف تقديرية يدخلها المستخدم؛ التطبيق محلي ", "Note: the cost is an estimate the user enters; the app is local ") +
        "ولا يدفع ولا يتصل بأي منصة.")
    return sb.toString()
}

private fun copyGenHistoryText(context: Context, label: String, text: String) {
    val manager = context.getSystemService(ClipboardManager::class.java)
    manager?.setPrimaryClip(ClipData.newPlainText(label, text))
}

// ---------------------------------------------------------------------------
// UI: project generation dashboard (under the board) + per-scene history.
// ---------------------------------------------------------------------------

@Composable
fun GenerationDashboard(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onOpenScene: (Int) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val attempts = remember(project.genHistoryJson) {
        projectGenHistory(project) }
    val stats = remember(attempts) { generationStats(attempts) }
    var confirmClearHistory by remember(project.id) {
        mutableStateOf(false) }
    var costText by remember(project.id, project.genCostPerAttempt) {
        mutableStateOf(if (project.genCostPerAttempt > 0)
            String.format(Locale.US, "%.2f", project.genCostPerAttempt)
            else "") }
    var platformName by remember(project.id) { mutableStateOf("") }
    var platformCostText by remember(project.id) { mutableStateOf("") }
    val platformCosts = remember(project.genPlatformCostsJson) {
        parsePlatformCosts(project.genPlatformCostsJson) }
    val reportSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(generationReportText(project)
                        .toByteArray(Charsets.UTF_8))
                } != null
            }.getOrDefault(false)
            onMessage(if (ok) tr("حُفظ تقرير التوليد", "The generation report was saved")
                else tr("تعذّر حفظ تقرير التوليد", "The generation report could not be saved"))
        }
    }
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.History,
                contentDescription = tr("سجل التوليد والكلفة والوقت", "Generation log, cost and time"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("سجل التوليد والكلفة والوقت", "Generation log, cost and time"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f))
            MetaChip(tr("${stats.attempts} محاولة", "${stats.attempts} attempts"), Icons.Default.History)
        }
        Text(genStatsLabel(project),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (stats.attempts > 0) {
            Row(Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetaChip(tr("نجاح ${stats.successRatePercent}٪", "success ${stats.successRatePercent}%"),
                    Icons.Default.CheckCircle)
                MetaChip(tr("متوسط انتظار ${formatWaitMs(stats.avgWaitMs)}", "average wait ${formatWaitMs(stats.avgWaitMs)}"),
                    Icons.Default.Schedule)
                stats.costByCurrency.forEach { (currency, total) ->
                    MetaChip(formatCost(total, currency),
                        Icons.Default.Payments)
                }
                stats.attemptsByPlatform.entries
                    .sortedByDescending { it.value }.forEach { (name, n) ->
                        MetaChip("$name: $n", Icons.Default.History) }
            }
            // Scenes needing the most attempts first — where cost goes.
            val heavy = project.scenes.indices
                .map { it to (stats.attemptsByScene[
                    project.scenes[it].id] ?: 0) }
                .filter { it.second > 0 }
                .sortedByDescending { it.second }.take(5)
            heavy.forEach { (index, count) ->
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)) {
                    Text("${index + 1}. ${project.scenes[index].title} — " +
                        "$count محاولة — " +
                        genStateLabel(effectiveGenState(
                            project.scenes[index])),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = { onOpenScene(index) },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.PlayArrow,
                            contentDescription = tr("فتح المشهد", "Open the scene"),
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr("فتح", "Open"))
                    }
                }
            }
        } else {
            Text(tr("تُسجَّل المحاولة تلقائيًا عند تعليم المشهد «بانتظار ", "The attempt is logged automatically when the scene is marked 'awaiting ") +
                "توليد» وعند استيراد مقطعه وفحصه واعتماده أو رفضه، " +
                "ويمكن إضافة محاولة يدويًا من بطاقة المشهد.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(tr("كلفة تقديرية لكل محاولة (يدخلها المستخدم؛ التطبيق لا يدفع)", "Estimated cost per attempt (entered by the user; the app never pays)"),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("USD", "EUR", "SAR", "AED", "YER", "EGP", "نقاط")
                .forEach { currency ->
                    FilterChip(
                        selected = project.genCostCurrency == currency,
                        onClick = { onChange(project.copy(
                            genCostCurrency = currency)) },
                        label = { Text(currency) },
                        modifier = Modifier.heightIn(min = 48.dp))
                }
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(costText, { costText = it },
                label = { Text(tr("كلفة المحاولة الافتراضية", "Default attempt cost")) },
                modifier = Modifier.weight(1f), singleLine = true)
            OutlinedButton(onClick = {
                    val value = costText.trim().replace(',', '.')
                        .toDoubleOrNull()
                    if (value == null || value < 0) onMessage(
                        tr("أدخل رقم كلفة صحيحًا (مثال 0.50) أو صفرًا للإلغاء", "Enter a valid cost number (e.g. 0.50) or zero to clear"))
                    else {
                        onChange(project.copy(genCostPerAttempt = value))
                        onMessage(tr("حُفظت كلفة المحاولة الافتراضية: ", "Default attempt cost saved: ") +
                            formatCost(value, project.genCostCurrency))
                    }
                }, modifier = Modifier.heightIn(min = 52.dp)) {
                Text(tr("حفظ", "Save")) }
        }
        Text(tr("كلفة خاصة بمنصة (تتغلب على الافتراضية)", "Platform-specific cost (overrides the default)"),
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodySmall)
        platformCosts.entries.sortedBy { it.key }.forEach { (name, cost) ->
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("$name: ${formatCost(cost, project.genCostCurrency)}" +
                    " / محاولة",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f))
                TextButton(onClick = {
                        onChange(project.copy(genPlatformCostsJson =
                            platformCostsToJson(platformCosts - name)))
                        onMessage(tr("حُذفت كلفة منصة $name", "Platform cost deleted for $name"))
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(tr("حذف", "Delete")) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(platformName, { platformName = it },
                label = { Text(tr("اسم المنصة", "Platform name")) },
                modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(platformCostText, { platformCostText = it },
                label = { Text(tr("الكلفة", "Cost")) },
                modifier = Modifier.width(110.dp), singleLine = true)
            OutlinedButton(onClick = {
                    val name = platformName.trim()
                    val value = platformCostText.trim().replace(',', '.')
                        .toDoubleOrNull()
                    if (name.isBlank() || value == null || value < 0)
                        onMessage(tr("أدخل اسم منصة ورقم كلفة صحيحًا", "Enter a platform name and a valid cost number"))
                    else {
                        onChange(project.copy(genPlatformCostsJson =
                            platformCostsToJson(
                                platformCosts + (name to value))))
                        platformName = ""
                        platformCostText = ""
                        onMessage(tr("حُفظت كلفة منصة $name", "Platform cost saved for $name"))
                    }
                }, modifier = Modifier.heightIn(min = 52.dp)) {
                Text(tr("إضافة", "Add")) }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                    copyGenHistoryText(context, "تقرير توليد",
                        generationReportText(project))
                    onMessage(tr("نُسخ تقرير التوليد كاملًا", "The full generation report was copied"))
                }, modifier = Modifier.heightIn(min = 52.dp)) {
                Icon(Icons.Default.ContentCopy,
                    contentDescription = tr("نسخ تقرير التوليد", "Copy the generation report"))
                Spacer(Modifier.width(6.dp))
                Text(tr("نسخ التقرير", "Copy the report"))
            }
            OutlinedButton(onClick = {
                    reportSaver.safeLaunch(
                        "generation-report-${project.title}.txt")
                }, modifier = Modifier.heightIn(min = 52.dp)) {
                Icon(Icons.Default.Save,
                    contentDescription = tr("حفظ تقرير التوليد ملفًا", "Save the generation report as a file"))
                Spacer(Modifier.width(6.dp))
                Text(tr("حفظ التقرير ملفًا", "Save the report as a file"))
            }
            if (attempts.isNotEmpty()) OutlinedButton(onClick = {
                    confirmClearHistory = true
                }, modifier = Modifier.heightIn(min = 52.dp)) {
                Icon(Icons.Default.Warning,
                    contentDescription = tr("مسح سجل التوليد", "Clear the generation log"))
                Spacer(Modifier.width(6.dp))
                Text(tr("مسح السجل", "Clear the log"))
            }
        }
    }
    if (confirmClearHistory) AlertDialog(
        onDismissRequest = { confirmClearHistory = false },
        title = { Text(tr("مسح سجل التوليد؟", "Clear the generation log?")) },
        text = { Text(tr("سيُحذف سجل محاولات هذا المشروع وكلفته ", "This project's attempts and cost will be deleted ") +
            "المسجلة نهائيًا. المشاهد والمقاطع لا تتأثر.") },
        confirmButton = {
            TextButton(onClick = {
                confirmClearHistory = false
                onChange(withGenHistory(project, emptyList()))
                onMessage(tr("مُسح سجل توليد المشروع", "The project's generation log was cleared"))
            }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("مسح نهائي", "Clear for good")) } },
        dismissButton = {
            TextButton(onClick = { confirmClearHistory = false },
                modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("إلغاء", "Cancel")) } })
    Spacer(Modifier.height(14.dp))
}

/** Per-scene attempt history inside the expanded scene card. */
@Composable
fun GenerationHistoryScenePanel(
    project: VideoProject,
    scene: Scene,
    onProjectChange: (VideoProject) -> Unit,
    onMessage: (String) -> Unit
) {
    val attempts = remember(project.genHistoryJson, scene.id) {
        projectGenHistory(project).filter { it.sceneId == scene.id } }
    var costText by remember(scene.id) { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("dd/MM HH:mm", Locale.US) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.History,
                contentDescription = tr("سجل محاولات توليد المشهد", "Scene generation attempts log"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("سجل محاولات التوليد (${attempts.size})", "Generation attempts log (${attempts.size})"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f))
            if (attempts.isNotEmpty()) MetaChip(
                tr("كلفة المشهد: ", "Scene cost: ") + attempts.filter { it.cost > 0 }
                    .groupBy { it.currency }
                    .entries.joinToString(" + ") {
                        formatCost(it.value.sumOf { a -> a.cost }, it.key) }
                    .ifBlank { "—" }, Icons.Default.Payments)
        }
        if (attempts.isEmpty()) Text(
            tr("لا محاولات مسجلة لهذا المشهد بعد؛ تُسجَّل عند الإرسال ", "No attempts recorded for this scene yet; they are logged when sending ") +
                "والاستيراد والفحص والاعتماد، أو أضف محاولة يدويًا.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        attempts.takeLast(6).reversed().forEach { a ->
            Text("${a.platform.ifBlank { tr("بلا منصة", "No platform") }}" +
                (if (a.model.isNotBlank()) " / ${a.model}" else "") +
                (if (a.seed.isNotBlank()) tr(" / بذرة ${a.seed}", " / seed ${a.seed}") else "") +
                " — ${genVerdictLabel(a.verdict)}" +
                (if (a.quality.isNotBlank())
                    tr(" — جودة ${clipQualityLabel(a.quality)}", " - quality ${clipQualityLabel(a.quality)}") else "") +
                (if (a.sentAtMs > 0)
                    tr(" — أُرسل ${fmt.format(Date(a.sentAtMs))}", " - sent ${fmt.format(Date(a.sentAtMs))}") else "") +
                (if (a.importedAtMs > 0)
                    tr(" — استُورد ${fmt.format(Date(a.importedAtMs))}", " - imported ${fmt.format(Date(a.importedAtMs))}") else "") +
                (if (a.cost > 0)
                    " — ${formatCost(a.cost, a.currency)}" else "") +
                (if (a.reason.isNotBlank()) " — ${a.reason}" else ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = {
                    onProjectChange(logGenSent(project, listOf(scene.id)))
                    onMessage(tr("سُجّلت محاولة إرسال جديدة للمشهد", "A new submission attempt was logged for the scene"))
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("تسجيل محاولة إرسال", "Log a submission attempt")) }
            OutlinedButton(onClick = {
                    if (scene.videoUri.isBlank() &&
                        scene.imageUri.isBlank())
                        onMessage(tr("لا وسائط مرفقة بالمشهد بعد؛ ", "The scene has no media attached yet; ") +
                            "اربط مقطعًا أو صورة قبل الاعتماد")
                    else {
                        onProjectChange(logGenVerdict(
                            applyGenVerdict(project, scene.id, "approved"),
                            scene.id, "approved"))
                        onMessage(tr("اعتُمد المشهد وصار «معتمد» ", "The scene was approved and is now 'approved' ") +
                            "في اللوحة وQC")
                    }
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("اعتماد آخر محاولة", "Approve the last attempt")) }
            OutlinedButton(onClick = {
                    onProjectChange(logGenVerdict(
                        applyGenVerdict(project, scene.id, "rejected"),
                        scene.id, "rejected", regenReasonText(scene)))
                    onMessage(tr("رُفضت المحاولة وصار المشهد ", "The attempt was rejected and the scene is now ") +
                        "«يحتاج إعادة»")
                }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tr("رفض آخر محاولة", "Reject the last attempt")) }
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(costText, { costText = it },
                label = { Text(tr("كلفة آخر محاولة (${project.genCostCurrency})", "Last attempt cost (${project.genCostCurrency})")) },
                modifier = Modifier.weight(1f), singleLine = true)
            OutlinedButton(onClick = {
                    val value = costText.trim().replace(',', '.')
                        .toDoubleOrNull()
                    val all = projectGenHistory(project)
                    val index = all.indexOfLast { it.sceneId == scene.id }
                    when {
                        value == null || value < 0 -> onMessage(
                            tr("أدخل رقم كلفة صحيحًا", "Enter a valid cost number"))
                        index < 0 -> onMessage(
                            tr("لا محاولة مسجلة بعد لتعديل كلفتها", "No attempt is recorded yet to edit its cost"))
                        else -> {
                            val updated = all.toMutableList()
                            updated[index] = updated[index].copy(
                                cost = value,
                                currency = project.genCostCurrency)
                            onProjectChange(withGenHistory(project, updated))
                            costText = ""
                            onMessage(tr("حُدّثت كلفة آخر محاولة: ", "Last attempt cost updated: ") +
                                formatCost(value, project.genCostCurrency))
                        }
                    }
                }, modifier = Modifier.heightIn(min = 52.dp)) {
                Text(tr("حفظ الكلفة", "Save the cost")) }
        }
    }
}
