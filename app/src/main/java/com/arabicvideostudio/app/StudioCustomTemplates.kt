package com.arabicvideostudio.app

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// ---------------------------------------------------------------------------
// StudioCustomTemplates — save any project as a reusable «قالب مخصص» and
// move it between devices as a small text package. Pure Kotlin + org.json,
// unit-tested; nothing here touches files or network by itself.
//
// A template captures the *look and sound* (style lock, palette, era,
// forbidden list, voice preset/pitch/rate/eq, subtitle look + caption font,
// export defaults, scene skeleton with durations and motions) but never
// media URIs, so applying it can not break a project's media.
// ---------------------------------------------------------------------------

/** Reusable style+voice+export recipe derived from a project. */
data class CustomTemplate(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val platform: String,
    val style: String,
    val styleLock: String,
    val colorPalette: String,
    val eraEnvironment: String,
    val forbiddenElements: String,
    val voicePreset: String,
    val voicePitch: Float,
    val voiceRate: Float,
    val voiceEq: String,
    val subtitleBurnIn: Boolean,
    val subtitleColor: String,
    val subtitleScale: Float,
    val subtitleBackground: Boolean,
    val captionFontId: String,
    val resolution: String,
    val fps: Int,
    val bitrateMbps: Int,
    val renderMode: String,
    val sceneTitles: List<String>,
    val sceneDurationsSec: List<Int>,
    val sceneMotions: List<String>,
    val isBuiltIn: Boolean = false
) {
    val sceneCount: Int get() = sceneTitles.size
    val totalSec: Int get() = sceneDurationsSec.sum()
}

/** Builds a template from the project's current locks and scene skeleton. */
fun templateFromProject(
    project: VideoProject,
    name: String,
    captionFontId: String = "system"
): CustomTemplate = CustomTemplate(
    name = name.trim().ifBlank {
        project.title.ifBlank { tr("قالب بلا اسم", "Untitled template") }
    },
    platform = project.platform,
    style = project.style,
    styleLock = project.styleLock,
    colorPalette = project.colorPalette,
    eraEnvironment = project.eraEnvironment,
    forbiddenElements = project.forbiddenElements,
    voicePreset = project.voicePreset,
    voicePitch = project.voicePitch,
    voiceRate = project.voiceRate,
    voiceEq = project.voiceEq,
    subtitleBurnIn = project.subtitleBurnIn,
    subtitleColor = project.subtitleColor,
    subtitleScale = project.subtitleScale,
    subtitleBackground = project.subtitleBackground,
    captionFontId = arabicCaptionFontById(captionFontId).id,
    resolution = project.resolution,
    fps = project.fps,
    bitrateMbps = project.bitrateMbps,
    renderMode = project.renderMode,
    sceneTitles = project.scenes.map { it.title },
    sceneDurationsSec = project.scenes.map { it.duration },
    sceneMotions = project.scenes.map { it.motion }
)

/**
 * Applies a template to a project.
 * - Lock/voice/export/subtitle defaults are always applied.
 * - When [applySceneSkeleton] is true and the project has no scenes yet, the
 *   template's scene skeleton is materialised (titles/durations/motions) so a
 *   new episode starts from the saved structure. Existing scenes are never
 *   overwritten or deleted.
 */
fun applyTemplateToProject(
    project: VideoProject,
    template: CustomTemplate,
    applySceneSkeleton: Boolean = true
): VideoProject {
    val base = project.copy(
        platform = template.platform,
        style = template.style,
        styleLock = template.styleLock,
        colorPalette = template.colorPalette,
        eraEnvironment = template.eraEnvironment,
        forbiddenElements = template.forbiddenElements,
        voicePreset = template.voicePreset,
        voicePitch = template.voicePitch,
        voiceRate = template.voiceRate,
        voiceEq = template.voiceEq,
        subtitleBurnIn = template.subtitleBurnIn,
        subtitleColor = template.subtitleColor,
        subtitleScale = template.subtitleScale,
        subtitleBackground = template.subtitleBackground,
        resolution = template.resolution,
        fps = template.fps,
        bitrateMbps = template.bitrateMbps,
        renderMode = template.renderMode,
        updatedAt = System.currentTimeMillis()
    )
    if (!applySceneSkeleton || project.scenes.isNotEmpty()) return base
    if (template.sceneTitles.isEmpty()) return base
    val scenes = template.sceneTitles.indices.map { i ->
        Scene(
            title = template.sceneTitles[i],
            duration = template.sceneDurationsSec.getOrNull(i) ?: 6,
            motion = template.sceneMotions.getOrNull(i) ?: "ken_burns",
            imagePrompt = "",
            videoPrompt = "",
            genState = "prompt_ready"
        )
    }
    return base.copy(scenes = scenes)
}

/** One-line description used in the template list. */
fun templateSummary(template: CustomTemplate): String {
    val font = arabicCaptionFontById(template.captionFontId)
    return tr("${template.sceneCount} مشهدًا • ${template.totalSec}ث • " +
        "${template.resolution}p/${template.fps}fps • " +
        "صوت ${template.voicePreset} • خط ${font.labelAr}",
        "${template.sceneCount} scenes • ${template.totalSec}s • " +
            "${template.resolution}p/${template.fps}fps • " +
            "voice ${template.voicePreset} • font " +
            "${localizedLabel(font.labelAr, font.labelEn)}")
}

/** Serialises templates to a compact JSON array (safe to store in prefs). */
fun serializeTemplates(templates: List<CustomTemplate>): String {
    val arr = JSONArray()
    templates.forEach { t ->
        arr.put(JSONObject()
            .put("id", t.id)
            .put("name", t.name)
            .put("at", t.createdAtMs)
            .put("platform", t.platform)
            .put("style", t.style)
            .put("lock", t.styleLock)
            .put("palette", t.colorPalette)
            .put("era", t.eraEnvironment)
            .put("avoid", t.forbiddenElements)
            .put("voice", t.voicePreset)
            .put("pitch", t.voicePitch.toDouble())
            .put("rate", t.voiceRate.toDouble())
            .put("eq", t.voiceEq)
            .put("burn", t.subtitleBurnIn)
            .put("sColor", t.subtitleColor)
            .put("sScale", t.subtitleScale.toDouble())
            .put("sBg", t.subtitleBackground)
            .put("font", t.captionFontId)
            .put("res", t.resolution)
            .put("fps", t.fps)
            .put("bitrate", t.bitrateMbps)
            .put("mode", t.renderMode)
            .put("titles", JSONArray(t.sceneTitles))
            .put("durations", JSONArray(t.sceneDurationsSec))
            .put("motions", JSONArray(t.sceneMotions))
            .put("builtIn", t.isBuiltIn))
    }
    return arr.toString()
}

/** Parses templates, skipping entries that are corrupt instead of failing. */
fun parseTemplates(json: String?): List<CustomTemplate> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(json)
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val titles = o.optJSONArray("titles") ?: JSONArray()
            val durations = o.optJSONArray("durations") ?: JSONArray()
            val motions = o.optJSONArray("motions") ?: JSONArray()
            CustomTemplate(
                id = o.optString("id", UUID.randomUUID().toString()),
                name = o.optString("name", "قالب"),
                createdAtMs = o.optLong("at", 0L),
                platform = o.optString("platform", "YouTube 16:9"),
                style = o.optString("style", ""),
                styleLock = o.optString("lock", ""),
                colorPalette = o.optString("palette", ""),
                eraEnvironment = o.optString("era", ""),
                forbiddenElements = o.optString("avoid", ""),
                voicePreset = o.optString("voice", "documentary"),
                voicePitch = o.optDouble("pitch", 0.82).toFloat(),
                voiceRate = o.optDouble("rate", 0.92).toFloat(),
                voiceEq = o.optString("eq", "cinematic"),
                subtitleBurnIn = o.optBoolean("burn", false),
                subtitleColor = o.optString("sColor", "white"),
                subtitleScale = o.optDouble("sScale", 1.0).toFloat(),
                subtitleBackground = o.optBoolean("sBg", true),
                captionFontId = arabicCaptionFontById(
                    o.optString("font", "system")).id,
                resolution = o.optString("res", "720"),
                fps = o.optInt("fps", 24),
                bitrateMbps = o.optInt("bitrate", 4),
                renderMode = o.optString("mode", "fast"),
                sceneTitles = (0 until titles.length()).map { titles.optString(it) },
                sceneDurationsSec = (0 until durations.length())
                    .map { durations.optInt(it, 6) },
                sceneMotions = (0 until motions.length())
                    .map { motions.optString(it) },
                isBuiltIn = o.optBoolean("builtIn", false)
            )
        }
    } catch (_: Throwable) {
        emptyList()
    }
}

/** Adds or replaces a template by name (case/space insensitive). */
fun upsertTemplate(
    existing: List<CustomTemplate>,
    template: CustomTemplate
): List<CustomTemplate> {
    val key = template.name.trim().lowercase()
    val without = existing.filter { it.name.trim().lowercase() != key }
    return listOf(template) + without
}

/** Deletes a template by id, never throwing on unknown ids. */
fun deleteTemplate(existing: List<CustomTemplate>, id: String): List<CustomTemplate> =
    existing.filterNot { it.id == id }

/**
 * Export package: a human-readable header plus the JSON body, so the user can
 * share it as text (WhatsApp/notes/email) and paste it back on another phone.
 */
fun buildTemplatePack(templates: List<CustomTemplate>, name: String): String =
    buildString {
        appendLine(tr("=== حزمة قوالب استوديو الفيديو العربي ===",
            "=== Arabic Video Studio template pack ==="))
        appendLine(tr("الاسم: ", "Name: ") +
            name.trim().ifBlank { tr("حزمة قوالب", "Template pack") })
        appendLine(tr("عدد القوالب: ${templates.size}",
            "Templates: ${templates.size}"))
        appendLine(tr("التاريخ: ", "Date: ") +
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",
                java.util.Locale.US).format(java.util.Date()))
        appendLine("--- BEGIN TEMPLATE PACK JSON ---")
        appendLine(serializeTemplates(templates))
        appendLine("--- END TEMPLATE PACK JSON ---")
    }

/** Reads a package back; returns an empty list when the text is not a pack. */
fun readTemplatePack(text: String?): List<CustomTemplate> {
    if (text.isNullOrBlank()) return emptyList()
    val begin = text.indexOf("--- BEGIN TEMPLATE PACK JSON ---")
    val end = text.indexOf("--- END TEMPLATE PACK JSON ---")
    val body = if (begin >= 0 && end > begin) {
        text.substring(begin + "--- BEGIN TEMPLATE PACK JSON ---".length, end)
    } else {
        text
    }.trim()
    if (body.isEmpty()) return emptyList()
    return parseTemplates(body)
}

/**
 * Quality report attached to a project export: scene/media/prompt health plus
 * the subtitle audit, as plain text. Deliberately defensive: it never throws,
 * so exporting a pack can not crash on odd project data.
 */
fun buildProjectQualityReport(
    project: VideoProject,
    rules: CaptionRules = CaptionRules()
): String {
    val scenes = project.scenes
    val withVideo = scenes.count { it.videoUri.isNotBlank() }
    val withImage = scenes.count { it.imageUri.isNotBlank() }
    val withPrompt = scenes.count { it.videoPrompt.isNotBlank() }
    val withoutMedia = scenes.count {
        it.videoUri.isBlank() && it.imageUri.isBlank()
    }
    val totalSec = scenes.sumOf { it.duration }
    val cues = runCatching { parseSrt(project.subtitlesSrt).first }
        .getOrDefault(emptyList())
    val audit = analyzeCaptions(cues, rules)
    return buildString {
        appendLine(tr("=== تقرير جودة المشروع ===",
            "=== Project quality report ==="))
        appendLine(tr("المشروع: ${project.title}", "Project: ${project.title}"))
        appendLine(tr("المشاهد: ${scenes.size} • المدة: ${totalSec}ث • " +
            "المقاس: ${project.platform}",
            "Scenes: ${scenes.size} • duration: ${totalSec}s • " +
                "platform: ${project.platform}"))
        appendLine(tr("مقاطع فيديو مرفقة: $withVideo • صور: $withImage • " +
            "بلا وسائط: $withoutMedia",
            "Attached video clips: $withVideo • images: $withImage • " +
                "no media: $withoutMedia"))
        appendLine(tr("برومبتات فيديو جاهزة: $withPrompt من ${scenes.size}",
            "Ready video prompts: $withPrompt of ${scenes.size}"))
        appendLine(tr("الترجمة: ${cues.size} مقطعًا — ${captionAuditSummary(audit)}",
            "Captions: ${cues.size} cues - ${captionAuditSummary(audit)}"))
        appendLine(tr("الصوت: ", "Audio: ") +
            (if (project.voicePreset.isBlank()) tr("—", "-") else project.voicePreset) +
            tr(" • خفض الموسيقى: ${if (project.ducking) "مفعّل" else "متوقف"}",
                " • music ducking: ${if (project.ducking) "on" else "off"}"))
        appendLine(tr("التصدير: ${project.resolution}p • ${project.fps}fps • " +
            "${project.bitrateMbps}Mbps • ${project.renderMode}",
            "Export: ${project.resolution}p • ${project.fps}fps • " +
                "${project.bitrateMbps}Mbps • ${project.renderMode}"))
        val top = audit.issues.take(6)
        if (top.isNotEmpty()) {
            appendLine(tr("أهم ملاحظات الترجمة:", "Top caption issues:"))
            top.forEach { appendLine("• ${localizedLabel(it.messageAr, it.messageEn)}") }
        }
    }
}
