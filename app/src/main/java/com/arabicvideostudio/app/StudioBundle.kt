package com.arabicvideostudio.app

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

// ---------------------------------------------------------------------------
// StudioBundle — one portable .avs file (a real ZIP) that carries everything
// needed to move a production between devices or hand it to a collaborator:
//
//   manifest.json      format version, timestamp, per-entry CRC32 checksums
//   project.json       the project itself (same schema the app already loads)
//   subtitles.srt      the captions
//   prompts.md         the generation prompt pack
//   quality-report.txt the real QA report
//   chapters.txt       YouTube chapters (if the episode has chapters)
//
// Integrity is honest: the manifest stores a CRC32 per entry and the reader
// verifies it, reporting a tampered/corrupted file instead of importing
// silently. There is no encryption, and the UI says so — it is an integrity
// check, not a password.
// ---------------------------------------------------------------------------

const val BUNDLE_FORMAT_VERSION: Int = 1

/** File names used inside the archive. */
object BundleEntries {
    const val MANIFEST = "manifest.json"
    const val PROJECT = "project.json"
    const val SUBTITLES = "subtitles.srt"
    const val PROMPTS = "prompts.md"
    const val QUALITY = "quality-report.txt"
    const val CHAPTERS = "chapters.txt"
}

/** Result of reading a bundle back. */
data class BundleContents(
    val project: VideoProject?,
    val subtitlesSrt: String,
    val prompts: String,
    val qualityReport: String,
    val chapters: String,
    val verified: Boolean,
    val formatVersion: Int,
    val createdAt: Long,
    val problems: List<String>,
    val entries: List<String>
) {
    val hasProject: Boolean get() = project != null
    val summaryAr: String
        get() {
            if (project == null) {
                return tr("حزمة غير صالحة: ", "Invalid bundle: ") +
                    (problems.firstOrNull() ?: tr("لا مشروع", "no project"))
            }
            val state = if (verified) tr("تحقق السلامة ✓", "integrity verified ✓")
            else tr("تحذير: ${problems.size}", "warning: ${problems.size}")
            return tr("«${project.title}» — ${project.scenes.size} مشهدًا • " +
                "${entries.size} ملفًا • $state",
                "\"${project.title}\" - ${project.scenes.size} scenes • " +
                    "${entries.size} files • $state")
        }
}

private fun crcOf(bytes: ByteArray): Long {
    val crc = CRC32()
    crc.update(bytes)
    return crc.value
}

/** Builds the .avs bytes for [project] (deterministic for the same inputs). */
fun buildPortableBundle(
    project: VideoProject,
    createdAt: Long = System.currentTimeMillis(),
    includePromptPack: Boolean = true
): ByteArray {
    val files = LinkedHashMap<String, ByteArray>()
    files[BundleEntries.PROJECT] =
        serializeProjects(listOf(project)).toByteArray(Charsets.UTF_8)
    if (project.subtitlesSrt.isNotBlank()) {
        files[BundleEntries.SUBTITLES] =
            project.subtitlesSrt.toByteArray(Charsets.UTF_8)
    }
    if (includePromptPack) {
        val prompts = runCatching { buildPromptPack(project) }.getOrDefault("")
        if (prompts.isNotBlank()) {
            files[BundleEntries.PROMPTS] = prompts.toByteArray(Charsets.UTF_8)
        }
    }
    val quality = runCatching { buildProjectQualityReport(project) }
        .getOrDefault("")
    if (quality.isNotBlank()) {
        files[BundleEntries.QUALITY] = quality.toByteArray(Charsets.UTF_8)
    }
    val chapters = runCatching { chaptersText(project.scenes) }.getOrDefault("")
    if (chapters.isNotBlank()) {
        files[BundleEntries.CHAPTERS] = chapters.toByteArray(Charsets.UTF_8)
    }

    val checksums = JSONObject()
    files.forEach { (name, bytes) -> checksums.put(name, crcOf(bytes)) }
    val manifest = JSONObject()
        .put("format", BUNDLE_FORMAT_VERSION)
        .put("createdAt", createdAt)
        .put("title", project.title)
        .put("projectId", project.id)
        .put("sceneCount", project.scenes.size)
        .put("checksums", checksums)
        .put("encrypted", false)

    val out = ByteArrayOutputStream()
    ZipOutputStream(out).use { zip ->
        zip.putNextEntry(ZipEntry(BundleEntries.MANIFEST))
        zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
        zip.closeEntry()
        files.forEach { (name, bytes) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(bytes)
            zip.closeEntry()
        }
    }
    return out.toByteArray()
}

/** Reads a bundle back, verifying every checksum it can. */
fun readPortableBundle(bytes: ByteArray): BundleContents {
    val problems = mutableListOf<String>()
    val files = LinkedHashMap<String, ByteArray>()
    if (bytes.isEmpty()) {
        return BundleContents(null, "", "", "", "", false, 0, 0L,
            listOf(tr("الملف فارغ", "The file is empty")), emptyList())
    }
    val readOk = runCatching {
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            var total = 0
            while (entry != null) {
                if (!entry.isDirectory) {
                    val buffer = ByteArrayOutputStream()
                    val chunk = ByteArray(8 * 1024)
                    while (true) {
                        val read = zip.read(chunk)
                        if (read <= 0) break
                        buffer.write(chunk, 0, read)
                        total += read
                        // Refuse absurd archives instead of exhausting memory.
                        if (total > 64 * 1024 * 1024) {
                            error(tr("حزمة أكبر من الحد المسموح",
                                "The bundle exceeds the size limit"))
                        }
                    }
                    files[entry.name] = buffer.toByteArray()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
    }.isSuccess
    if (!readOk) {
        return BundleContents(null, "", "", "", "", false, 0, 0L,
            listOf(tr("الملف ليس حزمة .avs صالحة (ZIP تالف)",
                "The file is not a valid .avs bundle (broken ZIP)")),
            files.keys.toList())
    }
    val manifestBytes = files[BundleEntries.MANIFEST]
    if (manifestBytes == null) {
        problems += tr("لا يوجد manifest.json — حزمة غير موثوقة",
            "No manifest.json - the bundle is not verifiable")
    }
    var version = 0
    var createdAt = 0L
    var verified = manifestBytes != null
    if (manifestBytes != null) {
        val manifest = runCatching {
            JSONObject(String(manifestBytes, Charsets.UTF_8))
        }.getOrNull()
        if (manifest == null) {
            problems += tr("manifest.json غير قابل للقراءة",
                "manifest.json cannot be read")
            verified = false
        } else {
            version = manifest.optInt("format", 0)
            createdAt = manifest.optLong("createdAt", 0L)
            if (version <= 0 || version > BUNDLE_FORMAT_VERSION) {
                problems += tr("إصدار حزمة غير مدعوم ($version)",
                    "Unsupported bundle version ($version)")
                verified = false
            }
            val checksums = manifest.optJSONObject("checksums")
            if (checksums == null) {
                problems += "لا توجد بصمات تحقق في الحزمة"
                verified = false
            } else {
                checksums.keys().forEach { name ->
                    val expected = checksums.optLong(name, -1L)
                    val actual = files[name]?.let { crcOf(it) }
                    when {
                        actual == null -> {
                            problems += "ملف مفقود: $name"
                            verified = false
                        }
                        expected != actual -> {
                            problems += "بصمة غير مطابقة: $name (تلف أو تعديل)"
                            verified = false
                        }
                    }
                }
            }
        }
    }

    val project = files[BundleEntries.PROJECT]?.let { raw ->
        runCatching {
            parseProjects(String(raw, Charsets.UTF_8)).firstOrNull()
        }.getOrNull().also {
            if (it == null) problems += "project.json غير قابل للقراءة"
        }
    }
    fun text(name: String): String =
        files[name]?.let { String(it, Charsets.UTF_8) } ?: ""

    return BundleContents(
        project = project,
        subtitlesSrt = text(BundleEntries.SUBTITLES),
        prompts = text(BundleEntries.PROMPTS),
        qualityReport = text(BundleEntries.QUALITY),
        chapters = text(BundleEntries.CHAPTERS),
        verified = verified && project != null,
        formatVersion = version,
        createdAt = createdAt,
        problems = problems,
        entries = files.keys.toList()
    )
}

/** Suggested file name (extension .avs = a ZIP, stated plainly in the UI). */
fun bundleFileName(project: VideoProject): String {
    val safe = project.title
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .replace(" ", "_")
        .ifBlank { "project" }
        .take(48)
    return "$safe.avs"
}

/** Honest one-liner about what the format does and does not protect. */
fun bundleFormatNoteAr(): String =
    tr("ملف .avs هو ZIP قياسي يحوي المشروع والترجمة والبرومبتات والتقرير " +
        "مع بصمات CRC32 لفحص التلف — فحص سلامة، وليس تشفيرًا بكلمة مرور.",
        "An .avs file is a standard ZIP holding the project, captions, " +
            "prompts and the report, with CRC32 checksums to detect " +
            "corruption - an integrity check, not password encryption.")
