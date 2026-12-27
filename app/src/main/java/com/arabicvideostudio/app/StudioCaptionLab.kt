package com.arabicvideostudio.app

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// StudioCaptionLab — real subtitle QA, word-level timing and Arabic caption
// fonts (pure Kotlin, unit-tested; no Android imports).
//
//  • analyzeCaptions: finds the mistakes that actually hurt viewers
//    (line length, line count, reading speed in chars/second, too-short
//    cues, overlaps, empty cues) — the same rules broadcasters use.
//  • autoFixCaptions: fixes the whole file in one pass (re-wrap, split,
//    re-time, de-overlap) and reports how many cues it changed.
//  • WordTiming: per-word timing for karaoke / Hormozi highlight, derived
//    from the cue text proportionally by word length (no forced alignment,
//    so it is deterministic and cheap; long words get proportionally more
//    time, which is what the highlight needs).
// ---------------------------------------------------------------------------

/** Reading rules for Arabic captions (defaults match common social practice). */
data class CaptionRules(
    val maxCharsPerLine: Int = 42,
    val maxLines: Int = 2,
    val maxCps: Float = 17f,
    val minDurationMs: Int = 700,
    val minGapMs: Int = 40
) {
    val maxCharsPerCue: Int get() = max(8, maxCharsPerLine * maxLines)
}

/** Categories of caption defects. */
enum class CaptionIssueKind {
    EMPTY_CUE, LINE_TOO_LONG, TOO_MANY_LINES, TOO_FAST, TOO_SHORT,
    OVERLAP, BAD_DURATION
}

/** One defect at a specific cue index. */
data class CaptionIssue(
    val kind: CaptionIssueKind,
    val cueIndex: Int,
    val messageAr: String,
    val messageEn: String
)

/** Result of a caption audit. */
data class CaptionAnalysis(
    val issues: List<CaptionIssue>,
    val cueCount: Int,
    val totalMs: Long,
    val averageCps: Float
) {
    val isClean: Boolean get() = issues.isEmpty()
    val overlapCount: Int get() = issues.count { it.kind == CaptionIssueKind.OVERLAP }
    val tooFastCount: Int get() = issues.count { it.kind == CaptionIssueKind.TOO_FAST }
}

/** A word with its own time window, used for karaoke highlighting. */
data class WordTiming(val text: String, val startMs: Long, val endMs: Long)

/** Result of an auto-fix pass. */
data class CaptionFixResult(
    val cues: List<SubtitleCue>,
    val changedCount: Int,
    val addedCount: Int
)

/** Visible character count of a cue line, ignoring zero-width marks. */
fun captionCharCount(text: String): Int =
    text.count { it != '\u200F' && it != '\u200E' && it != '\uFEFF' }

/** Reading speed in characters per second for one cue (0 when empty). */
fun captionCps(cue: SubtitleCue): Float {
    val ms = cue.endMs - cue.startMs
    if (ms <= 0L) return if (cue.text.isBlank()) 0f else Float.MAX_VALUE
    return captionCharCount(cue.text).toFloat() / (ms / 1000f)
}

/**
 * Full audit of a subtitle list. Indices refer to the cue order in [cues],
 * so the UI can jump straight to the offending cue.
 */
fun analyzeCaptions(
    cues: List<SubtitleCue>,
    rules: CaptionRules = CaptionRules()
): CaptionAnalysis {
    val issues = mutableListOf<CaptionIssue>()
    var totalChars = 0
    var totalMs = 0L
    cues.forEachIndexed { index, cue ->
        val text = cue.text.trim()
        if (text.isEmpty()) {
            issues += CaptionIssue(
                CaptionIssueKind.EMPTY_CUE, index,
                "المقطع ${index + 1} فارغ بلا نص",
                "Cue ${index + 1} has no text")
        }
        val lines = text.split("\n").filter { it.isNotBlank() }
        val longest = lines.maxOfOrNull { captionCharCount(it) } ?: 0
        if (longest > rules.maxCharsPerLine) {
            issues += CaptionIssue(
                CaptionIssueKind.LINE_TOO_LONG, index,
                "المقطع ${index + 1}: سطر بطول $longest حرفًا (الحد ${rules.maxCharsPerLine})",
                "Cue ${index + 1}: line is $longest chars (limit ${rules.maxCharsPerLine})")
        }
        if (lines.size > rules.maxLines) {
            issues += CaptionIssue(
                CaptionIssueKind.TOO_MANY_LINES, index,
                "المقطع ${index + 1}: ${lines.size} أسطر (الحد ${rules.maxLines})",
                "Cue ${index + 1}: ${lines.size} lines (limit ${rules.maxLines})")
        }
        val durationMs = cue.endMs - cue.startMs
        if (durationMs <= 0L) {
            issues += CaptionIssue(
                CaptionIssueKind.BAD_DURATION, index,
                "المقطع ${index + 1}: زمن غير صالح (${cue.startMs}→${cue.endMs})",
                "Cue ${index + 1}: invalid timing (${cue.startMs}→${cue.endMs})")
        } else if (text.isNotEmpty()) {
            if (durationMs < rules.minDurationMs) {
                issues += CaptionIssue(
                    CaptionIssueKind.TOO_SHORT, index,
                    "المقطع ${index + 1}: ${durationMs}مللي ثانية فقط " +
                        "(الحد ${rules.minDurationMs})",
                    "Cue ${index + 1}: only ${durationMs} ms (min ${rules.minDurationMs})")
            }
            val cps = captionCps(cue)
            if (cps > rules.maxCps) {
                issues += CaptionIssue(
                    CaptionIssueKind.TOO_FAST, index,
                    "المقطع ${index + 1}: قراءة سريعة ${cps.roundToInt()} حرف/ثانية " +
                        "(الحد ${rules.maxCps.roundToInt()})",
                    "Cue ${index + 1}: ${cps.roundToInt()} chars/sec " +
                        "(limit ${rules.maxCps.roundToInt()})")
            }
        }
        totalChars += captionCharCount(text)
        totalMs += max(0L, durationMs)
    }
    for (i in 1 until cues.size) {
        if (cues[i].startMs < cues[i - 1].endMs - rules.minGapMs) {
            issues += CaptionIssue(
                CaptionIssueKind.OVERLAP, i,
                "المقطع ${i + 1} يتداخل مع ${i}",
                "Cue ${i + 1} overlaps cue $i")
        }
    }
    val avgCps = if (totalMs <= 0L) 0f else totalChars.toFloat() / (totalMs / 1000f)
    return CaptionAnalysis(issues, cues.size, totalMs, avgCps)
}

/** Greedy word wrap that respects [maxCharsPerLine] and [maxLines]. */
fun wrapCaptionText(
    text: String,
    maxCharsPerLine: Int = 42,
    maxLines: Int = 2
): String {
    val words = text.replace("\n", " ").split(" ").filter { it.isNotBlank() }
    if (words.isEmpty()) return ""
    val lines = mutableListOf<String>()
    val builder = StringBuilder()
    for (word in words) {
        val candidate = if (builder.isEmpty()) word else "$builder $word"
        if (captionCharCount(candidate) > maxCharsPerLine && builder.isNotEmpty()) {
            lines += builder.toString()
            builder.clear()
            builder.append(word)
        } else {
            builder.clear()
            builder.append(candidate)
        }
    }
    if (builder.isNotEmpty()) lines += builder.toString()
    return lines.joinToString("\n")
}

/**
 * Splits one cue into cues that satisfy the rules (char budget, reading
 * speed and minimum duration), distributing time by character share so the
 * speech and the caption stay close.
 */
fun splitCueForRules(cue: SubtitleCue, rules: CaptionRules = CaptionRules()): List<SubtitleCue> {
    val cleanText = cue.text.replace("\n", " ").trim()
    if (cleanText.isEmpty()) return emptyList()
    val span = max(1L, cue.endMs - cue.startMs)
    val maxChars = rules.maxCharsPerCue
    // How many chunks does the char budget need?
    val byChars = ceil(cleanText.length.toFloat() / maxChars).toInt().coerceAtLeast(1)
    // How many chunks does the reading-speed limit need?
    val allowedCharsForSpan = max(
        rules.maxCharsPerCue,
        (rules.maxCps * (span / 1000f)).roundToInt())
    val bySpeed = ceil(cleanText.length.toFloat() / allowedCharsForSpan)
        .toInt().coerceAtLeast(1)
    // Never create chunks shorter than the minimum duration allows.
    val maxChunksByDuration = max(1, (span / rules.minDurationMs).toInt())
    val chunks = min(max(byChars, bySpeed), maxChunksByDuration)
    if (chunks <= 1 && cleanText.length <= maxChars) {
        return listOf(cue.copy(text = wrapCaptionText(
            cleanText, rules.maxCharsPerLine, rules.maxLines)))
    }
    val words = cleanText.split(" ").filter { it.isNotBlank() }
    if (words.isEmpty()) return emptyList()
    val targetCharsPerChunk = ceil(cleanText.length.toFloat() / chunks)
        .toInt().coerceAtLeast(1)
    val groups = mutableListOf<MutableList<String>>()
    var current = mutableListOf<String>()
    var currentChars = 0
    for (word in words) {
        val wouldBe = currentChars + word.length + if (current.isEmpty()) 0 else 1
        if (current.isNotEmpty() && wouldBe > targetCharsPerChunk &&
            groups.size < chunks - 1) {
            groups += current
            current = mutableListOf(word)
            currentChars = word.length
        } else {
            current.add(word)
            currentChars = wouldBe
        }
    }
    if (current.isNotEmpty()) groups += current
    if (groups.isEmpty()) return emptyList()
    val totalChars = groups.sumOf { group -> group.sumOf { it.length + 1 } }
        .coerceAtLeast(1)
    var cursor = cue.startMs
    val out = mutableListOf<SubtitleCue>()
    groups.forEachIndexed { index, group ->
        val share = group.sumOf { it.length + 1 }.toFloat() / totalChars
        val isLast = index == groups.lastIndex
        val length = if (isLast) max(1L, cue.endMs - cursor)
        else max(1L, (span * share).toLong())
        val end = if (isLast) max(cursor + 1, cue.endMs) else cursor + length
        out += SubtitleCue(
            startMs = cursor,
            endMs = end,
            text = wrapCaptionText(
                group.joinToString(" "), rules.maxCharsPerLine, rules.maxLines))
        cursor = end
    }
    return out
}

/**
 * One-pass repair of a whole subtitle file: drops empties, re-wraps, splits
 * over-long or over-fast cues, enforces the minimum duration and removes
 * overlaps. Returns the new list plus how many cues were changed/added, so
 * the UI can report an honest number instead of "fixed!".
 */
fun autoFixCaptions(
    cues: List<SubtitleCue>,
    rules: CaptionRules = CaptionRules()
): CaptionFixResult {
    val normalized = mutableListOf<SubtitleCue>()
    var changed = 0
    for (cue in cues) {
        val clean = cue.text.replace("\r", "").trim()
        if (clean.isEmpty()) { changed++; continue }
        val start = max(0L, cue.startMs)
        val end = max(start + 1L, cue.endMs)
        if (start != cue.startMs || end != cue.endMs) changed++
        val pieces = splitCueForRules(SubtitleCue(start, end, clean), rules)
        if (pieces.size > 1) changed++
        if (pieces.size == 1 && pieces[0].text != cue.text) changed++
        normalized += pieces
    }
    // Enforce minimum duration without pushing into the next cue.
    for (i in normalized.indices) {
        val cue = normalized[i]
        val next = normalized.getOrNull(i + 1)
        val wanted = cue.startMs + rules.minDurationMs
        if (cue.endMs - cue.startMs < rules.minDurationMs) {
            val limit = if (next != null) next.startMs - rules.minGapMs else wanted
            val end = min(wanted, max(cue.startMs + 1, limit))
            if (end != cue.endMs) {
                normalized[i] = cue.copy(endMs = end)
                changed++
            }
        }
    }
    // Remove overlaps by trimming the earlier cue.
    for (i in 0 until normalized.size - 1) {
        val current = normalized[i]
        val next = normalized[i + 1]
        if (current.endMs + rules.minGapMs > next.startMs) {
            val end = max(current.startMs + 1, next.startMs - rules.minGapMs)
            if (end != current.endMs) {
                normalized[i] = current.copy(endMs = end)
                changed++
            }
        }
    }
    val before = cues.size
    val added = max(0, normalized.size - before)
    return CaptionFixResult(normalized, changed, added)
}

/**
 * Per-word timing for karaoke-style highlighting. Time is distributed by
 * visible character count, so longer words hold the highlight longer.
 */
fun splitCueIntoWordTimings(cue: SubtitleCue): List<WordTiming> {
    val words = cue.text.replace("\n", " ")
        .split(" ").filter { it.isNotBlank() }
    if (words.isEmpty()) return emptyList()
    val span = max(1L, cue.endMs - cue.startMs)
    val weights = words.map { max(1, captionCharCount(it)) }
    val totalWeight = weights.sum().coerceAtLeast(1)
    var cursor = cue.startMs
    val out = mutableListOf<WordTiming>()
    words.forEachIndexed { index, word ->
        val isLast = index == words.lastIndex
        val length = if (isLast) max(1L, cue.endMs - cursor)
        else max(1L, span * weights[index] / totalWeight)
        val end = if (isLast) max(cursor + 1, cue.endMs) else cursor + length
        out += WordTiming(word, cursor, end)
        cursor = end
    }
    return out
}

/** Index of the word that should be highlighted at [timeMs] (-1 if none). */
fun karaokeWordIndex(words: List<WordTiming>, timeMs: Long): Int {
    if (words.isEmpty()) return -1
    for (i in words.indices) {
        if (timeMs >= words[i].startMs && timeMs < words[i].endMs) return i
    }
    return if (timeMs < words.first().startMs) -1 else words.lastIndex
}

/**
 * Character range of the word that should be highlighted inside [text] at
 * [timeMs], or null when nothing should be highlighted.
 *
 * Newlines are flattened to spaces so the returned offsets always index the
 * same string the renderer draws; words are located sequentially, which keeps
 * repeated words in the right place. Pure and unit-tested: the burned-in
 * karaoke highlight and the editor preview share it.
 */
fun karaokeHighlightRange(
    text: String,
    startMs: Long,
    endMs: Long,
    timeMs: Long
): Pair<Int, Int>? {
    val flat = text.replace('\n', ' ')
    if (flat.isBlank()) return null
    val words = splitCueIntoWordTimings(
        SubtitleCue(startMs, max(startMs + 1, endMs), flat))
    val index = karaokeWordIndex(words, timeMs)
    if (index < 0) return null
    var cursor = 0
    var found: Pair<Int, Int>? = null
    words.forEachIndexed { wordIndex, word ->
        val position = flat.indexOf(word.text, cursor)
        if (position >= 0) {
            cursor = position + word.text.length
            if (wordIndex == index) found = position to cursor
        }
    }
    return found
}

/** Progress 0..1 of the active word, for a highlight sweep animation. */
fun karaokeWordProgress(words: List<WordTiming>, timeMs: Long): Float {
    val index = karaokeWordIndex(words, timeMs)
    if (index < 0) return 0f
    val word = words[index]
    val span = (word.endMs - word.startMs).coerceAtLeast(1L)
    val inside = (timeMs - word.startMs).coerceIn(0L, span)
    return (inside.toFloat() / span).coerceIn(0f, 1f)
}

/**
 * Embedded Arabic caption fonts. The ids are what the user picks; the
 * resource names match res/font entries when present, and the renderer
 * falls back to the system font when a resource is missing — so a missing
 * asset can never crash the export.
 */
data class ArabicCaptionFont(
    val id: String,
    val labelAr: String,
    val resName: String,
    val noteAr: String,
    val labelEn: String = "",
    val noteEn: String = ""
)

val arabicCaptionFonts: List<ArabicCaptionFont> = listOf(
    ArabicCaptionFont("system", "خط النظام", "", "الافتراضي الآمن في كل الأجهزة",
        "System font", "The safe default on every device"),
    ArabicCaptionFont("cairo", "القاهرة (Cairo)", "cairo", "حديث واضح للشورتس",
        "Cairo", "Modern and clear for Shorts"),
    ArabicCaptionFont("tajawal", "تجوال (Tajawal)", "tajawal",
        "نظيف ومقروء على الشاشات الصغيرة",
        "Tajawal", "Clean and readable on small screens"),
    ArabicCaptionFont("amiri", "أميري (Amiri)", "amiri", "نسخي كلاسيكي للوثائقيات",
        "Amiri", "Classic Naskh for documentaries")
)

/** Finds a font by id, always returning something usable. */
fun arabicCaptionFontById(id: String): ArabicCaptionFont =
    arabicCaptionFonts.firstOrNull { it.id == id } ?: arabicCaptionFonts.first()

/** Short human summary of an audit for a status line. */
fun captionAuditSummary(analysis: CaptionAnalysis): String {
    if (analysis.cueCount == 0) return tr("لا ترجمة بعد", "No captions yet")
    if (analysis.isClean) {
        return tr("الترجمة سليمة: ${analysis.cueCount} مقطعًا، " +
            "متوسط ${analysis.averageCps.roundToInt()} حرفًا/ثانية",
            "Captions are clean: ${analysis.cueCount} cues, " +
                "${analysis.averageCps.roundToInt()} chars/second on average")
    }
    val kinds = analysis.issues.map { it.kind }.distinct().size
    return tr("الترجمة تحتاج مراجعة: ${analysis.issues.size} ملاحظة " +
        "في $kinds نوعًا من أصل ${analysis.cueCount} مقطعًا",
        "Captions need a review: ${analysis.issues.size} issues " +
            "in $kinds kinds across ${analysis.cueCount} cues")
}

/** True when two cues overlap by more than the allowed gap. */
fun cuesOverlap(a: SubtitleCue, b: SubtitleCue, minGapMs: Int = 0): Boolean =
    a.startMs < b.endMs - minGapMs && b.startMs < a.endMs - minGapMs

/** Absolute difference between two cue lists, for change detection in UI. */
fun cuesDiffer(a: List<SubtitleCue>, b: List<SubtitleCue>): Boolean {
    if (a.size != b.size) return true
    for (i in a.indices) {
        if (a[i].startMs != b[i].startMs || a[i].endMs != b[i].endMs ||
            a[i].text != b[i].text) return true
    }
    return false
}

/** Clamps a cue to a sane window (guards the renderer against bad data). */
fun sanitizeCue(cue: SubtitleCue, maxMs: Long = Long.MAX_VALUE): SubtitleCue {
    val start = cue.startMs.coerceIn(0L, max(0L, maxMs))
    val end = cue.endMs.coerceIn(start + 1L, max(start + 1L, maxMs))
    return cue.copy(startMs = start, endMs = end)
}

/** Average words per cue, a quick quality signal for the panel. */
fun averageWordsPerCue(cues: List<SubtitleCue>): Float {
    if (cues.isEmpty()) return 0f
    val words = cues.sumOf { cue ->
        cue.text.split(" ").count { it.isNotBlank() }
    }
    return words.toFloat() / cues.size
}

/** True when [cps] is within the comfortable reading band. */
fun isComfortableReadingSpeed(cps: Float, rules: CaptionRules = CaptionRules()): Boolean =
    cps in 1f..rules.maxCps
