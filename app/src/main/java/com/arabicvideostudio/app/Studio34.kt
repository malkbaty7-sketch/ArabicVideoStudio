package com.arabicvideostudio.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// 3.4 generation pipeline: a real per-scene state machine replacing the
// free-text status, plus a generation board/queue. Pure logic first
// (unit-tested), then UI. Fully local: generation itself stays external,
// the app tracks prompt -> sent -> imported -> checked -> approved.
// ---------------------------------------------------------------------------

val genStates: List<Pair<String, String>> = listOf(
    "idea" to "فكرة",
    "prompt_ready" to "برومبت جاهز",
    "awaiting" to "بانتظار توليد",
    "imported" to "مقطع مستورد",
    "checked" to "مفحوص",
    "approved" to "معتمد",
    "redo" to tr("يحتاج إعادة", "Needs redo")
)

/** English rendering per state id; the ids themselves stay the logic keys. */
private val genStateLabelsEn: Map<String, String> = mapOf(
    "idea" to "Idea",
    "prompt_ready" to "Prompt ready",
    "awaiting" to "Awaiting generation",
    "imported" to "Clip imported",
    "checked" to "Checked",
    "approved" to "Approved",
    "redo" to "Needs redo"
)

fun genStateLabel(state: String): String {
    val arabic = genStates.firstOrNull { it.first == state }?.second ?: "فكرة"
    return tr(arabic, genStateLabelsEn[state] ?: "Idea")
}

fun isValidGenState(state: String): Boolean =
    genStates.any { it.first == state }

/** Allowed transitions; anything else is rejected so the board can never
 *  jump a scene from idea straight to approved without a clip. */
fun genTransitionsFrom(state: String): List<String> = when (state) {
    "idea" -> listOf("prompt_ready", "redo")
    "prompt_ready" -> listOf("awaiting", "idea", "redo")
    "awaiting" -> listOf("imported", "prompt_ready", "redo")
    "imported" -> listOf("checked", "awaiting", "redo")
    "checked" -> listOf("approved", "redo")
    "approved" -> listOf("redo")
    "redo" -> listOf("prompt_ready", "awaiting", "idea")
    else -> listOf("prompt_ready")
}

fun canGenTransition(from: String, to: String): Boolean =
    to in genTransitionsFrom(from)

/**
 * Effective generation state of a scene. New saves carry [Scene.genState];
 * older saves only have the free-text [Scene.status], migrated here by
 * keyword, then by attached media/prompts. Never throws.
 */
fun effectiveGenState(scene: Scene): String {
    if (isValidGenState(scene.genState)) return scene.genState
    val status = scene.status
    return when {
        status.contains("معتمد") -> "approved"
        status.contains("مفحوص") || status.contains("تم الفحص") -> "checked"
        status.contains("مستورد") -> "imported"
        status.contains("انتظار") || status.contains("أُرسل") ||
            status.contains("ارسل") -> "awaiting"
        status.contains("إعادة") || status.contains("اعادة") -> "redo"
        status.contains(tr("برومبت", "Prompt")) -> "prompt_ready"
        scene.videoUri.isNotBlank() -> "imported"
        scene.imagePrompt.isNotBlank() || scene.videoPrompt.isNotBlank() ->
            "prompt_ready"
        else -> "idea"
    }
}

/** Apply a validated transition; null when the transition is not allowed.
 *  Keeps the legacy free-text status in sync for older exports. */
fun transitionSceneGen(scene: Scene, to: String,
                       nowMs: Long = System.currentTimeMillis()): Scene? {
    val from = effectiveGenState(scene)
    if (!canGenTransition(from, to)) return null
    return scene.copy(
        genState = to,
        status = genStateLabel(to),
        genSentAt = if (to == "awaiting") nowMs else scene.genSentAt)
}

/** Automatic state after attaching media: a fresh clip always needs a
 *  check; a first image moves an idea to prompt-ready. */
fun sceneAfterMediaAttached(scene: Scene, kind: String, uri: String): Scene =
    when (kind) {
        // 3.6: replacing a clip keeps the previous one in scene history
        // and clears stale quality/regen reason.
        "video" -> sceneWithImportedClip(scene, uri)
        else -> {
            val state = if (effectiveGenState(scene) == "idea")
                "prompt_ready" else effectiveGenState(scene)
            scene.copy(imageUri = uri, genState = state,
                status = genStateLabel(state))
        }
    }

fun generationCounts(scenes: List<Scene>): Map<String, Int> =
    genStates.associate { (key, _) ->
        key to scenes.count { effectiveGenState(it) == key } }

fun approvedSceneCount(scenes: List<Scene>): Int =
    scenes.count { effectiveGenState(it) == "approved" }

fun generationProgressLabel(scenes: List<Scene>): String =
    tr("${approvedSceneCount(scenes)}/${scenes.size} مشهد معتمد", "${approvedSceneCount(scenes)}/${scenes.size} scenes approved")

/** First scene not yet approved, or null when the board is complete. */
fun nextIncompleteSceneIndex(scenes: List<Scene>): Int? =
    scenes.indices.firstOrNull {
        effectiveGenState(scenes[it]) != "approved" }

data class GenTask(
    val sceneIndex: Int, val sceneId: String, val kind: String,
    val state: String
)

/** Ordered generation queue: every unapproved scene is one task. */
fun generationTasks(scenes: List<Scene>): List<GenTask> =
    scenes.mapIndexedNotNull { index, scene ->
        val state = effectiveGenState(scene)
        if (state == "approved") null
        else GenTask(index, scene.id,
            kind = if (state == "awaiting" || state == "imported" ||
                scene.videoPrompt.isNotBlank()) "فيديو" else "صورة",
            state = state)
    }

/** Scenes whose prompt still needs copying/sending to a platform. */
fun pendingPromptScenes(scenes: List<Scene>): List<Int> =
    scenes.indices.filter {
        effectiveGenState(scenes[it]) in
            listOf("idea", "prompt_ready", "redo") }

/** Bulk: mark every prompt-ready scene as sent (awaiting generation). */
fun markPromptReadySent(scenes: List<Scene>,
                        nowMs: Long = System.currentTimeMillis()):
        Pair<List<Scene>, Int> {
    var changed = 0
    val updated = scenes.map { scene ->
        if (effectiveGenState(scene) == "prompt_ready") {
            changed++
            transitionSceneGen(scene, "awaiting", nowMs) ?: scene
        } else scene
    }
    return updated to changed
}

/**
 * Assign imported clips to the scenes waiting for them first
 * (awaiting, then redo/prompt-ready/idea, then imported for replacement),
 * in scene order; extra clips become new imported scenes. Returns the
 * new scene list and how many existing scenes received a clip.
 */
fun assignImportedClips(scenes: List<Scene>, uris: List<String>):
        Pair<List<Scene>, Int> {
    if (uris.isEmpty()) return scenes to 0
    val priority = listOf("awaiting", "redo", "prompt_ready", "idea",
        "imported", "checked")
    val targets = priority.flatMap { state ->
        scenes.indices.filter { effectiveGenState(scenes[it]) == state } }
    val updated = scenes.toMutableList()
    var assigned = 0
    uris.forEachIndexed { i, uri ->
        val target = targets.getOrNull(i)
        if (target != null) {
            updated[target] = sceneAfterMediaAttached(
                updated[target], "video", uri)
            assigned++
        } else {
            updated += Scene(title = tr("مشهد ${updated.size + 1}", "Scene ${updated.size + 1}"),
                videoUri = uri, preferredMedia = "video",
                genState = "imported", status = genStateLabel("imported"))
        }
    }
    return updated to assigned
}

/** Prompt text for the pending scenes only (copy-to-platform pack). */
fun pendingPromptsText(project: VideoProject): String {
    val pending = pendingPromptScenes(project.scenes)
    if (pending.isEmpty()) return ""
    val sb = StringBuilder()
    sb.appendLine(tr("برومبتات معلّقة: ${project.title} ", "Pending prompts: ${project.title} ") +
        "(${pending.size} مشهد)")
    val sheet = characterSheetText(project)
    if (sheet.isNotBlank()) {
        sb.appendLine(tr("== ورقة ثبات الشخصية ==", "== Character consistency sheet =="))
        sb.appendLine(sheet)
    }
    val lockText = styleLockText(project)
    if (lockText.isNotBlank()) {
        sb.appendLine(tr("== قفل الأسلوب ==", "== Style lock =="))
        sb.appendLine(lockText)
    }
    val refList = referenceListText(project)
    if (refList.isNotBlank()) {
        sb.appendLine(tr("== الصور المرجعية (ارفعها للمنصة) ==", "== Reference images (upload them to the platform) =="))
        sb.appendLine(refList)
    }
    pending.forEach { index ->
        val scene = project.scenes[index]
        sb.appendLine()
        sb.appendLine(tr("== المشهد ${index + 1}: ${scene.title} ", "== Scene ${index + 1}: ${scene.title} ") +
            "(${scene.duration}ث، ${genStateLabel(effectiveGenState(scene))}) ==")
        sb.appendLine(tr("برومبت الصورة:", "Image prompt:"))
        sb.appendLine(withStyleLock(scene.imagePrompt.ifBlank {
            buildImagePrompt(project, scene) }, project))
        sb.appendLine(tr("برومبت الفيديو:", "Video prompt:"))
        sb.appendLine(withStyleLock(scene.videoPrompt.ifBlank {
            buildVideoPrompt(project, scene) }, project))
        sb.appendLine(tr("إعدادات التوليد: ", "Generation settings: ") +
            generationSettingsText(project, scene))
        val sceneRefs = sceneReferenceText(project, scene)
        if (sceneRefs.isNotBlank())
            sb.appendLine(tr("مراجع هذا المشهد: $sceneRefs", "References for this scene: $sceneRefs"))
        sb.appendLine(tr("البرومبت السلبي: ", "Negative prompt: ") + negativePromptText(project))
        if (regenReasonText(scene).isNotBlank())
            sb.appendLine(tr("سبب إعادة التوليد: ", "Regeneration reason: ") + regenReasonText(scene))
        sceneClipQuality(scene)?.let {
            sb.appendLine(tr("جودة المقطع الحالي: ", "Current clip quality: ") + clipQualitySummary(it)) }
    }
    return sb.toString()
}

private fun copyGenText(context: Context, label: String, text: String) {
    val manager = context.getSystemService(ClipboardManager::class.java)
    manager?.setPrimaryClip(ClipData.newPlainText(label, text))
}

// ---------------------------------------------------------------------------
// 3.4 UI: generation board (scenes section) + per-scene generation panel.
// ---------------------------------------------------------------------------

@Composable
fun GenerationBoard(
    project: VideoProject,
    onChange: (VideoProject) -> Unit,
    onOpenScene: (Int) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var filter by remember(project.id) { mutableStateOf("all") }
    var qualityFilter by remember(project.id) { mutableStateOf("all") }
    val counts = remember(project.scenes) { generationCounts(project.scenes) }
    val approved = approvedSceneCount(project.scenes)
    val tasks = remember(project.scenes) { generationTasks(project.scenes) }
    // 4.3: state and quality filters intersect; approved scenes are
    // listable too (generationTasks excludes them from the queue).
    val allTasks = project.scenes.mapIndexed { index, scene ->
        GenTask(index, scene.id,
            kind = if (scene.videoPrompt.isNotBlank() ||
                scene.videoUri.isNotBlank()) "فيديو" else "صورة",
            state = effectiveGenState(scene)) }
    val visibleTasks = allTasks.filter { task ->
        (filter == "all" && task.state != "approved" ||
            filter != "all" && task.state == filter) &&
        (qualityFilter == "all" ||
            task.sceneIndex in scenesWithQualityVerdict(
                project, qualityFilter)) }
    StudioCard {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.AutoAwesome,
                contentDescription = tr("لوحة توليد المشاهد", "Scene generation board"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("لوحة توليد المشاهد", "Scene generation board"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f))
            MetaChip(generationProgressLabel(project.scenes),
                Icons.Default.CheckCircle)
        }
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (scenesMissingCharacterReference(project).isEmpty())
                    Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = tr("جاهزية المراجع", "Reference readiness"),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp))
            Text(referenceReadinessLabel(project),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (project.scenes.isNotEmpty()) {
            LinearProgressIndicator(
                progress = { approved.toFloat() / project.scenes.size },
                modifier = Modifier.fillMaxWidth().height(8.dp))
        }
        Text(tr("خط إنتاج كل مشهد: فكرة ← برومبت جاهز ← بانتظار توليد ", "Every scene's pipeline: idea -> prompt ready -> awaiting generation ") +
            "← مقطع مستورد ← مفحوص ← معتمد. التوليد نفسه خارجي، " +
            "والتطبيق يتتبع ويربط ويفحص هنا دون إنترنت.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = filter == "all",
                onClick = { filter = "all" },
                label = { Text(tr("الكل (${tasks.size})", "All (${tasks.size})")) },
                modifier = Modifier.heightIn(min = 48.dp))
            genStates.forEach { (key, label) ->
                FilterChip(selected = filter == key,
                    onClick = { filter = key },
                    label = { Text("$label (${counts[key] ?: 0})") },
                    modifier = Modifier.heightIn(min = 48.dp))
            }
        }
        Text(qualityCountsLabel(project),
            style = MaterialTheme.typography.bodySmall,
            color = if (scenesWithFailedQuality(project).isEmpty())
                MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.error)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("all" to "كل الجودات", "poor" to "ضعيف",
                "warn" to "تحذير", "good" to "جيد",
                "unchecked" to "غير مفحوص").forEach { (key, label) ->
                FilterChip(selected = qualityFilter == key,
                    onClick = { qualityFilter = key },
                    label = { Text(label +
                        if (key == "all") ""
                        else " (${scenesWithQualityVerdict(project, key).size})") },
                    modifier = Modifier.heightIn(min = 48.dp))
            }
            QualityCheckAllButton(project, onChange, onMessage)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                    val text = pendingPromptsText(project)
                    if (text.isBlank()) onMessage(
                        tr("لا برومبتات معلّقة؛ كل المشاهد أُرسلت أو اعتُمدت", "No pending prompts; every scene was sent or approved"))
                    else {
                        copyGenText(context, "برومبتات معلّقة", text)
                        onMessage(tr("نُسخت برومبتات المشاهد المعلّقة", "The pending scenes' prompts were copied"))
                    }
                }, modifier = Modifier.heightIn(min = 52.dp)) {
                Icon(Icons.Default.ContentCopy,
                    contentDescription = tr("نسخ برومبتات المعلّقة", "Copy the pending prompts"))
                Spacer(Modifier.width(6.dp))
                Text(tr("نسخ برومبتات المعلّقة", "Copy the pending prompts"))
            }
            OutlinedButton(onClick = {
                    val sentIds = project.scenes.filter {
                        effectiveGenState(it) == "prompt_ready" }
                        .map { it.id }
                    val (scenes, changed) =
                        markPromptReadySent(project.scenes)
                    if (changed == 0) onMessage(
                        tr("لا مشاهد «برومبت جاهز» لتعليمها مُرسلة", "No scene is in 'prompt ready' to be marked as sent"))
                    else {
                        onChange(logGenSent(
                            project.copy(scenes = scenes), sentIds))
                        onMessage(tr("عُلّم $changed مشهد «بانتظار توليد»", "$changed scene(s) marked as awaiting generation"))
                    }
                }, modifier = Modifier.heightIn(min = 52.dp)) {
                Icon(Icons.Default.Send,
                    contentDescription = tr("تعليم الجاهز مُرسلًا", "Mark the ready ones as sent"))
                Spacer(Modifier.width(6.dp))
                Text(tr("تعليم الجاهز مُرسلًا", "Mark the ready ones as sent"))
            }
            SmartImportButton(project, onChange, onMessage)
            OutlinedButton(onClick = {
                    val next = nextIncompleteSceneIndex(project.scenes)
                    if (next == null) onMessage(
                        tr("كل المشاهد معتمدة؛ لوحة التوليد مكتملة", "Every scene is approved; the generation board is complete"))
                    else onOpenScene(next)
                }, modifier = Modifier.heightIn(min = 52.dp)) {
                Icon(Icons.Default.SkipNext,
                    contentDescription = tr("المشهد التالي الناقص", "Next incomplete scene"))
                Spacer(Modifier.width(6.dp))
                Text(tr("المشهد التالي الناقص", "Next incomplete scene"))
            }
        }
        if (project.scenes.isEmpty()) {
            Text(tr("أضف مشاهد أولًا، وستظهر مهام توليدها هنا مرتبة.", "Add scenes first and their generation tasks will appear here in order."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (visibleTasks.isEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CheckCircle,
                    contentDescription = tr("لا مهام في هذه الحالة", "No tasks in this state"),
                    tint = MaterialTheme.colorScheme.primary)
                Text(if (qualityFilter != "all")
                    tr("لا مقاطع بجودة «${clipQualityLabel(qualityFilter)}».", "No clips with quality '${clipQualityLabel(qualityFilter)}'.")
                    else if (filter == "all")
                        tr("كل المشاهد معتمدة؛ جاهز للإنتاج النهائي.", "Every scene is approved; ready for the final production.")
                    else "لا مشاهد في حالة «${genStateLabel(filter)}».",
                    style = MaterialTheme.typography.bodySmall)
            }
        } else {
            visibleTasks.forEach { task ->
                val scene = project.scenes[task.sceneIndex]
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 52.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("${task.sceneIndex + 1}. ${scene.title}",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium)
                        Text(tr("${genStateLabel(task.state)} · مهمة ${task.kind}", "${genStateLabel(task.state)} · ${task.kind} task") +
                            if (scene.genPlatform.isNotBlank())
                                " · ${scene.genPlatform}" else "" +
                            if (scene.videoUri.isNotBlank())
                                tr(" · جودة: ", " · quality: ") + clipQualityLabel(
                                    sceneQualityVerdict(scene)) else "" +
                            if (regenReasonText(scene).isNotBlank())
                                tr(" · إعادة: ${regenReasonText(scene)}", " · redo: ${regenReasonText(scene)}") else "" +
                            if (!sceneReferenceReady(project, scene))
                                tr(" · مرجع شخصية ناقص", " · character reference missing") else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant)
                    }
                    TextButton(onClick = {
                            copyGenText(context, "برومبت مشهد",
                                withStyleLock(
                                    if (task.kind == "صورة")
                                        scene.imagePrompt.ifBlank {
                                            buildImagePrompt(project, scene) }
                                    else scene.videoPrompt.ifBlank {
                                        buildVideoPrompt(project, scene) },
                                    project))
                            onMessage(tr("نُسخ برومبت المشهد ", "Scene prompt copied for ") +
                                "${task.sceneIndex + 1}")
                        }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.ContentCopy,
                            contentDescription = tr("نسخ برومبت المشهد", "Copy the scene prompt"),
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr("برومبت", "Prompt"))
                    }
                    TextButton(onClick = { onOpenScene(task.sceneIndex) },
                        modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Default.PlayArrow,
                            contentDescription = tr("فتح المشهد", "Open the scene"),
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr("فتح", "Open"))
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** Per-scene generation panel inside the expanded scene card. */
@Composable
fun GenerationScenePanel(
    project: VideoProject,
    scene: Scene,
    onChange: (Scene) -> Unit,
    onProjectChange: (VideoProject) -> Unit = {},
    onMessage: (String) -> Unit
) {
    val state = effectiveGenState(scene)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (state == "approved") Icons.Default.CheckCircle
                else if (state == "redo") Icons.Default.Warning
                else Icons.Default.AutoAwesome,
                contentDescription = tr("حالة توليد المشهد", "Scene generation state"),
                tint = MaterialTheme.colorScheme.primary)
            Text(tr("حالة التوليد: ${genStateLabel(state)}", "Generation state: ${genStateLabel(state)}"),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f))
            if (scene.genSentAt > 0) Text(
                tr("أُرسل ", "Sent ") + SimpleDateFormat("dd/MM HH:mm", Locale.US)
                    .format(Date(scene.genSentAt)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedTextField(scene.genPlatform,
            { onChange(scene.copy(genPlatform = it)) },
            label = { Text(tr("منصة التوليد المقصودة (اختياري)", "Target generation platform (optional)")) },
            modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            genTransitionsFrom(state).forEach { target ->
                val needsClip = target == "imported" &&
                    scene.videoUri.isBlank()
                val needsPrompt = target == "prompt_ready" &&
                    scene.imagePrompt.isBlank() &&
                    scene.videoPrompt.isBlank()
                OutlinedButton(onClick = {
                        when {
                            needsClip -> onMessage(
                                tr("اربط مقطع فيديو بالمشهد أولًا ", "Link a video clip to the scene first ") +
                                    "ليصير «مقطع مستورد»")
                            needsPrompt -> onMessage(
                                tr("اكتب برومبت صورة أو فيديو أولًا ", "Write an image or video prompt first ") +
                                    "ليصير «برومبت جاهز»")
                            else -> {
                                val moved = transitionSceneGen(scene, target)
                                if (moved == null) onMessage(
                                    tr("انتقال غير مسموح من ", "Transition not allowed from ") +
                                        "«${genStateLabel(state)}»")
                                else {
                                    // 3.7: log the attempt lifecycle.
                                    var updated = project.copy(
                                        scenes = project.scenes.map {
                                            if (it.id == moved.id) moved
                                            else it })
                                    updated = when (target) {
                                        "awaiting" -> logGenSent(
                                            updated, listOf(scene.id))
                                        "approved" -> logGenVerdict(
                                            updated, scene.id, "approved")
                                        "redo" -> logGenVerdict(
                                            updated, scene.id, "rejected",
                                            regenReasonText(scene))
                                        else -> updated
                                    }
                                    onProjectChange(updated)
                                }
                            }
                        }
                    }, modifier = Modifier.heightIn(min = 48.dp)) {
                    if (target == "redo") {
                        Icon(Icons.Default.Refresh,
                            contentDescription = tr("يحتاج إعادة", "Needs redo"),
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(tr("إلى: ${genStateLabel(target)}", "To: ${genStateLabel(target)}"))
                }
            }
        }
        if (state == "approved") Text(
            tr("مشهد معتمد؛ «يحتاج إعادة» يعيده لخط التوليد دون مس بقية المشاهد.", "The scene is approved; 'needs redo' sends it back to the pipeline without touching the other scenes."),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
