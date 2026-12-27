package com.arabicvideostudio.app

import kotlin.math.max
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// StudioCinema — cinematic upgrades that the export engine can actually
// execute: colour grading presets, YouTube chapters, safe zones and the
// intro/outro slate plan.
//
// Everything here is pure Kotlin (except the small bitmap renderer at the
// bottom, which is used only on device). The rules are deliberately honest:
//  • A grading preset only writes the three channels the renderer supports
//    (brightness / contrast / saturation), so the preset name always matches
//    what the file really looks like.
//  • Chapters follow YouTube's real requirements (first at 00:00, at least
//    three chapters, each at least 10 seconds) and say so when they cannot.
//  • Safe zones are measured from the platforms' published UI areas instead
//    of a single generic inset.
//  • Slates are described as a plan here and rendered on device, so timing
//    math is unit-tested without Android.
// ---------------------------------------------------------------------------

/** One colour grade expressed in the channels the exporter supports. */
data class ColorGrade(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float
) {
    val isIdentity: Boolean
        get() = brightness == 0f && contrast == 1f && saturation == 1f
}

val colorGrades: List<ColorGrade> = listOf(
    ColorGrade("none", "بلا تلوين", "No grading", 0f, 1f, 1f),
    ColorGrade("yemeni_gold", "ذهبي يمني", "Yemeni gold", 0.05f, 1.12f, 1.18f),
    ColorGrade("cold_doc", "وثائقي بارد", "Cold documentary", -0.02f, 1.08f, 0.84f),
    ColorGrade("warm_cinema", "سينمائي دافئ", "Warm cinema", 0.03f, 1.15f, 1.04f),
    ColorGrade("high_contrast", "تباين عالٍ", "High contrast", 0f, 1.3f, 1.05f),
    ColorGrade("faded_film", "فيلم باهت", "Faded film", 0.08f, 0.92f, 0.9f)
)

/** Finds a grade by id, always returning a usable one. */
fun colorGradeById(id: String): ColorGrade =
    colorGrades.firstOrNull { it.id == id } ?: colorGrades.first()

/** Applies one grade to every scene (scene-level values are overwritten). */
fun applyColorGrade(scenes: List<Scene>, gradeId: String): List<Scene> {
    val grade = colorGradeById(gradeId)
    return scenes.map { scene ->
        scene.copy(
            brightness = grade.brightness.coerceIn(-1f, 1f),
            contrast = grade.contrast.coerceIn(0f, 2f),
            saturation = grade.saturation.coerceIn(0f, 2f)
        )
    }
}

/** Scenes whose current values differ from [gradeId] (batch preview). */
fun scenesDifferingFromGrade(scenes: List<Scene>, gradeId: String): Int {
    val grade = colorGradeById(gradeId)
    return scenes.count {
        it.brightness != grade.brightness ||
            it.contrast != grade.contrast ||
            it.saturation != grade.saturation
    }
}

fun colorGradeSummaryAr(scenes: List<Scene>, gradeId: String): String {
    val grade = colorGradeById(gradeId)
    val label = localizedLabel(grade.labelAr, grade.labelEn)
    if (grade.isIdentity) {
        return tr("بلا تلوين — القيم الأصلية لكل مشهد",
            "No grading - every scene keeps its original values")
    }
    val differing = scenesDifferingFromGrade(scenes, gradeId)
    return tr("$label: إضاءة ${grade.brightness} • " +
        "تباين ${grade.contrast} • تشبّع ${grade.saturation} " +
        "($differing من ${scenes.size} مشهدًا بحاجة للتطبيق)",
        "$label: brightness ${grade.brightness} • " +
            "contrast ${grade.contrast} • saturation ${grade.saturation} " +
            "($differing of ${scenes.size} scenes need applying)")
}

// --- YouTube chapters -------------------------------------------------------

/** One chapter: start second + title. */
data class Chapter(val startSec: Int, val title: String) {
    val timestamp: String
        get() {
            val safe = startSec.coerceAtLeast(0)
            return String.format(java.util.Locale.US, "%02d:%02d",
                safe / 60, safe % 60)
        }
}

/**
 * Builds chapters from real scene titles and durations. The first chapter is
 * forced to 00:00 (YouTube requirement); repeated consecutive times are
 * dropped so a 0-second scene cannot emit an invalid list.
 */
fun buildChapters(scenes: List<Scene>): List<Chapter> {
    if (scenes.isEmpty()) return emptyList()
    val out = mutableListOf<Chapter>()
    var cursor = 0
    scenes.forEach { scene ->
        val title = scene.title.ifBlank {
            tr("مشهد ${out.size + 1}", "Scene ${out.size + 1}")
        }
        if (out.isEmpty()) {
            out += Chapter(0, title)
        } else if (out.last().startSec != cursor) {
            out += Chapter(cursor, title)
        }
        cursor += scene.duration.coerceIn(1, 600)
    }
    return out
}

/** Plain-text chapter list ready for the YouTube description box. */
fun chaptersText(scenes: List<Scene>): String =
    buildChapters(scenes).joinToString("\n") { "${it.timestamp} ${it.title}" }

/**
 * Real YouTube chapter rules: at least three chapters, the first at 00:00 and
 * every chapter at least ten seconds. Returns human-readable problems.
 */
fun chapterWarnings(scenes: List<Scene>): List<String> {
    val chapters = buildChapters(scenes)
    val out = mutableListOf<String>()
    if (chapters.isEmpty()) {
        out += tr("لا مشاهد: لا يمكن بناء فصول",
            "No scenes: chapters cannot be built")
        return out
    }
    if (chapters.size < 3) {
        out += tr("يوتيوب يحتاج 3 فصول على الأقل (الموجود ${chapters.size})",
            "YouTube needs at least 3 chapters (found ${chapters.size})")
    }
    if (chapters.first().startSec != 0) {
        out += tr("الفصل الأول يجب أن يبدأ عند 00:00",
            "The first chapter must start at 00:00")
    }
    chapters.forEachIndexed { index, chapter ->
        val next = chapters.getOrNull(index + 1)
        val length = if (next != null) next.startSec - chapter.startSec
        else scenes.sumOf { it.duration.coerceIn(1, 600) } - chapter.startSec
        if (length < 10) {
            out += tr("الفصل «${chapter.title}» أقصر من 10 ثوانٍ ($length ث)",
                "Chapter \"${chapter.title}\" is shorter than 10 s ($length s)")
        }
    }
    return out
}

/** Copy-ready chapter block with an honest header. */
fun chaptersClipboardText(scenes: List<Scene>): String {
    if (scenes.isEmpty()) return ""
    val warnings = chapterWarnings(scenes)
    val body = chaptersText(scenes)
    return if (warnings.isEmpty()) body
    else body + tr("\n\n— ملاحظات: ", "\n\n- Notes: ") +
        warnings.joinToString(tr("؛ ", "; "))
}

// --- safe zones -------------------------------------------------------------

/** One safe-zone guide line in normalized 0..1 coordinates. */
data class SafeZoneGuide(
    val id: String,
    val labelAr: String,
    val xFraction: Float,
    val yFraction: Float,
    val vertical: Boolean
)

/**
 * Guide lines for the real UI areas of each platform:
 *  • Shorts / Reels / TikTok: right column of buttons, bottom caption block
 *    and the top status area.
 *  • YouTube 16:9: the progress bar strip at the bottom.
 *  • Podcast / square: only a small bottom inset.
 */
fun safeZoneGuides(platform: String): List<SafeZoneGuide> = when {
    platform.contains("9:16") -> listOf(
        // yFraction = distance from the bottom edge (0 = bottom, 1 = top).
        SafeZoneGuide("bottom_ui",
            tr("وصف ومعلومات (أسفل)", "Description & info (bottom)"),
            0.5f, 0.24f, false),
        SafeZoneGuide("right_ui",
            tr("أزرار التفاعل (يمين)", "Action buttons (right)"),
            0.82f, 0.5f, true),
        SafeZoneGuide("top_ui",
            tr("المنطقة العلوية", "Top safe area"), 0.5f, 0.90f, false)
    )
    platform.contains("1:1") -> listOf(
        SafeZoneGuide("bottom_ui",
            tr("شريط المعلومات (أسفل)", "Info bar (bottom)"),
            0.5f, 0.12f, false)
    )
    else -> listOf(
        SafeZoneGuide("progress_bar",
            tr("شريط التقدم (أسفل)", "Progress bar (bottom)"),
            0.5f, 0.03f, false),
        SafeZoneGuide("top_ui",
            tr("المنطقة العلوية", "Top safe area"), 0.5f, 0.95f, false)
    )
}

/**
 * True when the burned subtitle anchor sits inside a platform UI area, so the
 * editor can warn before the caption is hidden behind buttons.
 */
fun subtitleAnchorUnsafe(platform: String, position: String): Boolean {
    // media3 places y=+1 at the top and y=-1 at the bottom, so this is the
    // distance of the caption anchor from the bottom edge, 0..1.
    val anchorFromBottom = (subtitlePositionAnchorY(position) + 1f) / 2f
    return safeZoneGuides(platform).any { guide ->
        when {
            guide.vertical -> false
            // Bottom bands: anything at or below the band is covered by UI.
            guide.yFraction <= 0.5f ->
                anchorFromBottom <= guide.yFraction + 0.04f
            // Top bands: anything at or above the band collides with headers.
            else -> anchorFromBottom >= guide.yFraction - 0.04f
        }
    }
}

/** Human warning for the current subtitle position (empty when safe). */
fun subtitleSafeZoneWarningAr(platform: String, position: String): String =
    if (subtitleAnchorUnsafe(platform, position)) {
        tr("موضع الترجمة الحالي قد يُغطّى بواجهة ${platformLabelAr(platform)}؛ " +
            "ارفعها للأعلى قليلًا أو استخدم موضع «وسط».",
            "The current caption position may be covered by the " +
            "${platformLabelAr(platform)} UI; move it up a little or " +
            "use the \"center\" position.")
    } else ""

fun platformLabelAr(platform: String): String = when {
    platform.contains("9:16") -> tr("الشورتس/الريلز", "Shorts/Reels")
    platform.contains("1:1") -> tr("المنشور المربع", "Square post")
    else -> tr("يوتيوب", "YouTube")
}

// --- intro / outro slates ---------------------------------------------------

/** What an intro/outro card should show, and for how long. */
data class SlatePlan(
    val introMs: Long,
    val outroMs: Long,
    val titleText: String,
    val subtitleText: String,
    val ctaText: String,
    val brandText: String
) {
    val hasIntro: Boolean get() = introMs >= 500L
    val hasOutro: Boolean get() = outroMs >= 500L
    val extraMs: Long get() = (if (hasIntro) introMs else 0L) +
        (if (hasOutro) outroMs else 0L)
}

/**
 * Builds the slate plan from project settings. Titles fall back to the project
 * title, and the CTA falls back to a neutral Arabic call to action, so the
 * cards are never blank.
 */
fun buildSlatePlan(project: VideoProject): SlatePlan {
    val introMs = if (project.introCardEnabled)
        (project.introCardSeconds.coerceIn(1f, 8f) * 1000f).toLong() else 0L
    val outroMs = if (project.outroCardEnabled)
        (project.outroCardSeconds.coerceIn(1f, 10f) * 1000f).toLong() else 0L
    val title = project.title.ifBlank { tr("حلقة جديدة", "New episode") }
    val subtitle = project.characterName.ifBlank {
        if (project.platform.contains("9:16")) tr("سلسلة قصيرة", "Short series")
        else tr("وثائقي", "Documentary")
    }
    val cta = project.outroCtaText.ifBlank {
        tr("تابعنا للمزيد • شارك الحلقة",
            "Follow for more • Share the episode")
    }
    val brand = project.brandText.ifBlank { "Arabic Video Studio" }
    return SlatePlan(introMs, outroMs, title, subtitle, cta, brand)
}

/** Timeline offsets of the real video scenes once slates are added. */
fun slateShiftedSceneStarts(scenes: List<Scene>, plan: SlatePlan): List<Int> {
    val starts = mutableListOf<Int>()
    var cursor = (if (plan.hasIntro) plan.introMs else 0L) / 1000L
    scenes.forEach { scene ->
        starts += cursor.toInt()
        cursor += scene.duration.coerceIn(1, 600)
    }
    return starts
}

/** Chapters adjusted for an intro card (they must stay truthful). */
fun chaptersWithSlates(scenes: List<Scene>, plan: SlatePlan): List<Chapter> {
    val shift = (if (plan.hasIntro) plan.introMs else 0L) / 1000L
    return buildChapters(scenes).map {
        it.copy(startSec = (it.startSec + shift).toInt())
    }
}

/** Human summary of what the exporter will add. */
fun slateSummaryAr(plan: SlatePlan): String {
    if (!plan.hasIntro && !plan.hasOutro) {
        return tr("بلا مقدمة/خاتمة تلقائية", "No automatic intro/outro")
    }
    val parts = mutableListOf<String>()
    if (plan.hasIntro) {
        parts += tr("مقدمة ${plan.introMs / 1000}ث: «${plan.titleText}»",
            "Intro ${plan.introMs / 1000}s: \"${plan.titleText}\"")
    }
    if (plan.hasOutro) {
        parts += tr("خاتمة ${plan.outroMs / 1000}ث: «${plan.ctaText}»",
            "Outro ${plan.outroMs / 1000}s: \"${plan.ctaText}\"")
    }
    return parts.joinToString(" • ")
}

/** Total export duration including slates (used for progress and QA). */
fun totalDurationWithSlates(scenes: List<Scene>, plan: SlatePlan): Int {
    val scenesSec = scenes.sumOf { it.duration.coerceIn(1, 600) }
    return scenesSec + (plan.extraMs / 1000L).toInt()
}

/** Percentage of the export taken by the slates (0..100). */
fun slateSharePercent(scenes: List<Scene>, plan: SlatePlan): Int {
    val totalSec = totalDurationWithSlates(scenes, plan)
    if (totalSec <= 0) return 0
    val extraSec = (plan.extraMs / 1000L).toInt()
    return (extraSec * 100 / totalSec).coerceIn(0, 100)
}
