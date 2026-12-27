package com.arabicvideostudio.app

import java.util.Locale
import kotlin.math.max

// ---------------------------------------------------------------------------
// StudioTextCore - the text/time core extracted from MainActivity.kt as the
// first step of the gradual split the user asked for.
//
// Only pure, dependency-free declarations live here: the SRT model and its
// parser/formatter, cue lookup, duration formatting, output sizes and the byte
// formatter. They are used by the editor, the exporter, the caption engine and
// the self-check, and they are covered by the existing unit tests - moving
// them changes no behaviour and no call site because they stay in the same
// package.
// ---------------------------------------------------------------------------

data class SubtitleCue(val startMs: Long, val endMs: Long, val text: String)

private fun parseSrtTime(value: String): Long? {
    val m = Regex("""(\d+):(\d{2}):(\d{2})[,.](\d{1,3})""").matchEntire(value.trim())
        ?: return null
    val (h, min, sec, ms) = m.destructured
    return h.toLong() * 3600000 + min.toLong() * 60000 + sec.toLong() * 1000 +
        ms.padEnd(3, '0').toLong()
}

fun parseSrt(srt: String): Pair<List<SubtitleCue>, List<String>> {
    val cues = mutableListOf<SubtitleCue>()
    val errors = mutableListOf<String>()
    if (srt.isBlank()) return cues to errors
    val blocks = srt.replace("\r\n", "\n").trim().split(Regex("\n\\s*\n"))
    blocks.forEachIndexed { index, block ->
        val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return@forEachIndexed
        val timeLineIndex = lines.indexOfFirst { it.contains("-->") }
        if (timeLineIndex < 0) {
            errors += "كتلة ${index + 1}: لا يوجد سطر توقيت"
            return@forEachIndexed
        }
        val parts = lines[timeLineIndex].split("-->")
        val start = parts.getOrNull(0)?.let { parseSrtTime(it) }
        val end = parts.getOrNull(1)?.let { parseSrtTime(it) }
        val text = lines.drop(timeLineIndex + 1).joinToString("\n")
        when {
            start == null || end == null ->
                errors += "كتلة ${index + 1}: توقيت غير صالح"
            end <= start ->
                errors += "كتلة ${index + 1}: نهاية قبل البداية"
            text.isBlank() ->
                errors += "كتلة ${index + 1}: نص فارغ"
            else -> cues += SubtitleCue(start, end, text)
        }
    }
    return cues.sortedBy { it.startMs } to errors
}

private fun formatSrtTime(ms: Long): String {
    val safe = max(0L, ms)
    return String.format(
        Locale.US, "%02d:%02d:%02d,%03d",
        safe / 3600000, (safe % 3600000) / 60000, (safe % 60000) / 1000, safe % 1000
    )
}

fun formatSrt(cues: List<SubtitleCue>): String =
    cues.sortedBy { it.startMs }.mapIndexed { index, cue ->
        "${index + 1}\n${formatSrtTime(cue.startMs)} --> ${formatSrtTime(cue.endMs)}\n${cue.text}"
    }.joinToString("\n\n") + if (cues.isEmpty()) "" else "\n"

fun cueAt(cues: List<SubtitleCue>, timeMs: Long): SubtitleCue? =
    cues.firstOrNull { timeMs >= it.startMs && timeMs < it.endMs }

fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val hours = safe / 3600
    val minutes = (safe % 3600) / 60
    val secs = safe % 60
    return if (hours > 0) String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, secs)
    else String.format(Locale.US, "%02d:%02d", minutes, secs)
}

fun outputSizeForPlatform(platform: String): Pair<Int, Int> =
    if (platform.contains("9:16")) 1080 to 1920 else 1920 to 1080

fun outputSizeFor(platform: String, resolution: String): Pair<Int, Int> {
    val portrait = platform.contains("9:16")
    return if (resolution == "720") {
        if (portrait) 720 to 1280 else 1280 to 720
    } else {
        if (portrait) 1080 to 1920 else 1920 to 1080
    }
}

fun formatBytes(bytes: Long): String = when {
    bytes < 0 -> "غير معروف"
    bytes < 1024 -> "$bytes بايت"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 ->
        String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
    else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
}
