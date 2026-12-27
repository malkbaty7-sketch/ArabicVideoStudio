package com.arabicvideostudio.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.InputStream
import androidx.activity.result.ActivityResultLauncher

// ---------------------------------------------------------------------------
// 4.1: crash hardening helpers + global (Arabic/English) UI language.
// The app serves any creator worldwide: generic templates come first and
// Yemeni templates are an optional section. Visible shell UI (home, top
// bar, new-project dialog, onboarding, section nav, settings language)
// is bilingual with RTL/LTR switching; deep editor labels remain Arabic
// in this batch (documented honestly in README/CHANGELOG).
// ---------------------------------------------------------------------------

/** Live UI language ("ar" | "en"); snapshot state so switching in
 *  settings recomposes the shell instantly without restart. */
object UiLang {
    var code by mutableStateOf("ar")
    val isEnglish: Boolean get() = code == "en"
    fun apply(language: String) {
        code = if (language == "en") "en" else "ar"
    }
}

/** Bilingual string: Arabic first (default), English when selected. */
fun tr(ar: String, en: String): String = if (UiLang.isEnglish) en else ar

/** Picks the UI-language variant of a label pair stored on a data class. */
fun localizedLabel(labelAr: String, labelEn: String): String =
    if (UiLang.isEnglish && labelEn.isNotBlank()) labelEn else labelAr

/** Editor section label in the current UI language. */
fun sectionLabel41(section: EditorSection): String = when (section) {
    EditorSection.SCENES -> tr("المشاهد", "Scenes")
    EditorSection.AUDIO -> tr("الصوت", "Audio")
    EditorSection.SUBTITLES -> tr("الترجمة", "Subtitles")
    EditorSection.EXPORT -> tr("التصدير", "Export")
    EditorSection.PREVIEW -> tr("المعاينة", "Preview")
}

/** Template kinds that are Yemen-specific (optional section, not default). */
val yemeniTemplateKinds = setOf(
    "recipe_muluk", "recipe_city30", "muluk", "city_yemen")

fun isYemeniTemplate(kind: String): Boolean = kind in yemeniTemplateKinds

/** Generic-first template order check (pure, unit-tested): every generic
 *  kind must appear before the first Yemeni kind. */
fun genericTemplatesFirst(kinds: List<String>): Boolean {
    val firstYemeni = kinds.indexOfFirst { isYemeniTemplate(it) }
    if (firstYemeni < 0) return true
    return kinds.drop(firstYemeni).none { !isYemeniTemplate(it) }
}

/** Read at most [maxBytes] from a stream as UTF-8; null when the file is
 *  larger (a huge/corrupt import must never OOM the app). */
fun readTextCapped(input: InputStream, maxBytes: Int = 8 * 1024 * 1024): String? {
    val buffer = ByteArray(64 * 1024)
    val out = java.io.ByteArrayOutputStream()
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > maxBytes) return null
        out.write(buffer, 0, read)
    }
    return out.toString(Charsets.UTF_8.name())
}

/** Safe index into a list (onboarding slides etc.): never crashes on a
 *  stale/out-of-range index after rotation or state restore. */
fun <T> List<T>.safeGet41(index: Int): T? =
    if (isEmpty()) null else this[index.coerceIn(0, lastIndex)]

/** 4.1: launching a picker/permission/document intent must never crash
 *  (ActivityNotFoundException on phones without a matching app, or a
 *  launcher used after its activity finished). Returns success. */
fun <I> ActivityResultLauncher<I>.safeLaunch(input: I): Boolean =
    runCatching { launch(input) }.isSuccess

/** 4.1 editor-open hardening: repair loaded/imported projects so opening
 *  one can never crash Compose — duplicate/blank project or scene ids
 *  (duplicate key() / LazyColumn keys crash), out-of-range durations. */
fun sanitizeProjects41(projects: List<VideoProject>): List<VideoProject> {
    val seenProjects = HashSet<String>()
    return projects.map { project ->
        val projectId = if (project.id.isBlank() ||
            !seenProjects.add(project.id))
            java.util.UUID.randomUUID().toString() else project.id
        seenProjects.add(projectId)
        val seenScenes = HashSet<String>()
        project.copy(
            id = projectId,
            title = project.title.ifBlank { "مشروع بلا عنوان" },
            fps = if (project.fps == 24) 24 else 30,
            scenes = project.scenes.map { scene ->
                val sceneId = if (scene.id.isBlank() ||
                    !seenScenes.add(scene.id))
                    java.util.UUID.randomUUID().toString() else scene.id
                seenScenes.add(sceneId)
                scene.copy(id = sceneId,
                    duration = scene.duration.coerceIn(1, 600))
            })
    }
}

/** Full linkage map (pure, unit-tested): every screen/section and how it
 *  is reached; no orphan screen in 4.1. */
val appLinkMap41: List<Pair<String, String>> = listOf(
    "الرئيسية" to "قائمة المشاريع، بحث، نسخ احتياطي، إعدادات، دليل",
    "المشاهد" to "لوحة توليد واستيراد ذكي، خط زمني، بطاقات، مكتبة وسائط بإعادة ربط",
    "الصوت" to "راوٍ ومقاطع مشاهد وموسيقى وتسجيل وتحليل وشعار",
    "الترجمة" to "أسطر مرتبطة بالمشاهد، تغطية، معاينة على إطار حقيقي وحرق",
    "التصدير" to "فحص جودة قابل للضغط للإصلاح، تحذيرات صوت، إنتاج وسجل",
    "المعاينة" to "لوحة قصصية بوسيطك المختار، آخر فيديو، سجل مصفّى بالمشروع",
    "الإعدادات" to "لغة وثيمات وافتراضيات ودليل وفحص ترابط")

/** 4.1 screen upgrade: global skyline art (mountains, towers, crescent
 *  replaced by a rising sun) — worldwide identity, not one city. */
@androidx.compose.runtime.Composable
fun GlobalSkyline41(modifier: androidx.compose.ui.Modifier =
        androidx.compose.ui.Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val w = size.width; val h = size.height
        val gold = StudioGoldBright
        val dim = StudioBronze
        // rising sun
        drawCircle(gold.copy(alpha = 0.85f), radius = h * 0.16f,
            center = androidx.compose.ui.geometry.Offset(w * 0.82f, h * 0.30f))
        // mountain ridge
        val ridge = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, h)
            lineTo(w * 0.18f, h * 0.45f); lineTo(w * 0.34f, h * 0.72f)
            lineTo(w * 0.52f, h * 0.38f); lineTo(w * 0.70f, h * 0.70f)
            lineTo(w * 0.88f, h * 0.50f); lineTo(w, h * 0.75f)
            lineTo(w, h); close()
        }
        drawPath(ridge, dim.copy(alpha = 0.35f))
        // generic city towers with lit windows
        val towers = listOf(0.06f to 0.55f, 0.16f to 0.38f,
            0.28f to 0.62f, 0.42f to 0.45f, 0.56f to 0.66f,
            0.68f to 0.42f, 0.80f to 0.58f, 0.90f to 0.48f)
        towers.forEach { (xFrac, topFrac) ->
            val tw = w * 0.07f; val top = h * topFrac
            drawRect(dim.copy(alpha = 0.55f),
                topLeft = androidx.compose.ui.geometry.Offset(w * xFrac, top),
                size = androidx.compose.ui.geometry.Size(tw, h - top))
            var wy = top + h * 0.08f
            while (wy < h * 0.92f) {
                drawRect(gold.copy(alpha = 0.9f),
                    topLeft = androidx.compose.ui.geometry.Offset(
                        w * xFrac + tw * 0.35f, wy),
                    size = androidx.compose.ui.geometry.Size(
                        tw * 0.3f, h * 0.045f))
                wy += h * 0.11f
            }
        }
    }
}
