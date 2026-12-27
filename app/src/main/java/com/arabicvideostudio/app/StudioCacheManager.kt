package com.arabicvideostudio.app

import java.io.File

// ---------------------------------------------------------------------------
// StudioCacheManager — one safe screen for storage: measure the caches the app
// really writes (exported videos, thumbnails, voice recordings, temp files)
// and clean them selectively. Projects and their media references are never
// touched: only the listed cache folders are deleted, and every file
// operation is wrapped so a missing folder can not crash anything.
// ---------------------------------------------------------------------------

/** A named group of cache folders the user can clear independently. */
data class CacheBucket(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val noteAr: String,
    val paths: List<File>,
    val noteEn: String = ""
)

/** Measured size of one bucket. */
data class CacheUsage(
    val bucketId: String,
    val bytes: Long,
    val files: Int
)

/** Builds the standard buckets for this app from the app's own directories. */
fun studioCacheBuckets(
    filesDir: File,
    cacheDir: File,
    externalFilesDir: File?
): List<CacheBucket> = listOf(
    CacheBucket(
        id = "thumbnails",
        labelAr = "مصغرات المشاهد",
        labelEn = "Scene thumbnails",
        noteAr = "تُعاد تلقائيًا عند الحاجة، آمنة للحذف",
        noteEn = "Rebuilt automatically when needed, safe to delete",
        paths = listOf(File(cacheDir, "thumbnails"), File(cacheDir, "thumbs"))
    ),
    CacheBucket(
        id = "exported",
        labelAr = "فيديوهات مصدّرة",
        labelEn = "Exported videos",
        noteAr = "انسخ ما تحتاجه إلى المعرض قبل الحذف",
        noteEn = "Copy what you need to the gallery before deleting",
        paths = listOfNotNull(
            File(filesDir, "exports"),
            externalFilesDir?.let { File(it, "exports") })
    ),
    CacheBucket(
        id = "recordings",
        labelAr = "تسجيلات الصوت المؤقتة",
        labelEn = "Temporary recordings",
        noteAr = "تسجيلات الراوي والموسيقى المؤقتة",
        noteEn = "Temporary narration and music recordings",
        paths = listOf(File(filesDir, "recordings"), File(cacheDir, "audio"))
    ),
    CacheBucket(
        id = "temp",
        labelAr = "ملفات مؤقتة",
        labelEn = "Temporary files",
        noteAr = "ملفات وسيطة يستخدمها التصدير",
        noteEn = "Intermediate files used by the exporter",
        paths = listOf(File(cacheDir, "export_tmp"), File(cacheDir, "audio_tmp"))
    ),
    CacheBucket(
        id = "images",
        labelAr = "مصغرات الصور",
        labelEn = "Image cache",
        noteAr = "يُعاد توليدها من المشاهد",
        noteEn = "Regenerated from the scenes",
        paths = listOf(File(cacheDir, "images"), File(cacheDir, "frames"))
    )
)

/** Total bytes used by a folder tree (follows no links, never throws). */
fun folderSizeBytes(folder: File): Long = runCatching {
    if (!folder.exists()) return@runCatching 0L
    if (folder.isFile) return@runCatching folder.length()
    var total = 0L
    folder.walkTopDown().forEach { file ->
        if (file.isFile) total += runCatching { file.length() }.getOrDefault(0L)
    }
    total
}.getOrDefault(0L)

/** Number of files in a folder tree. */
fun folderFileCount(folder: File): Int = runCatching {
    if (!folder.exists()) return@runCatching 0
    if (folder.isFile) return@runCatching 1
    folder.walkTopDown().count { it.isFile }
}.getOrDefault(0)

/** Measures one bucket. */
fun measureBucket(bucket: CacheBucket): CacheUsage = CacheUsage(
    bucketId = bucket.id,
    bytes = bucket.paths.sumOf { folderSizeBytes(it) },
    files = bucket.paths.sumOf { folderFileCount(it) }
)

/** Measures all buckets in one pass. */
fun measureCache(buckets: List<CacheBucket>): List<CacheUsage> =
    buckets.map { measureBucket(it) }

/** Sum of all measured buckets. */
fun totalCacheBytes(usages: List<CacheUsage>): Long =
    usages.sumOf { it.bytes }

/**
 * Deletes the files inside a bucket's folders but keeps the folders
 * themselves, so the app can recreate content immediately.
 * Returns the number of bytes freed.
 */
fun clearCacheBucket(bucket: CacheBucket): Long {
    var freed = 0L
    bucket.paths.forEach { folder ->
        runCatching {
            if (!folder.exists()) return@runCatching
            if (folder.isFile) {
                val size = folder.length()
                if (folder.delete()) freed += size
                return@runCatching
            }
            folder.listFiles()?.forEach { child ->
                val size = folderSizeBytes(child)
                if (deleteRecursively(child)) freed += size
            }
        }
    }
    return freed
}

/** Recursive delete that never throws and reports success honestly. */
fun deleteRecursively(file: File): Boolean = runCatching {
    if (!file.exists()) return@runCatching true
    if (file.isDirectory) {
        file.listFiles()?.forEach { deleteRecursively(it) }
    }
    file.delete()
}.getOrDefault(false)

/** Clears several buckets and returns total freed bytes. */
fun clearCacheBuckets(buckets: List<CacheBucket>): Long =
    buckets.sumOf { clearCacheBucket(it) }

/** Human summary line: "المصغرات: 12.4MB • ..." using the app's formatter. */
fun cacheSummaryAr(usages: List<CacheUsage>, buckets: List<CacheBucket>): String {
    if (usages.isEmpty()) return tr("لا كاش", "No cache")
    val total = totalCacheBytes(usages)
    val parts = usages.filter { it.bytes > 0 }.map { usage ->
        val bucket = buckets.firstOrNull { it.id == usage.bucketId }
        val label = bucket?.let { localizedLabel(it.labelAr, it.labelEn) }
            ?: usage.bucketId
        "$label ${formatBytes(usage.bytes)}"
    }
    return if (parts.isEmpty()) tr("الكاش فارغ (0 بايت)",
        "The cache is empty (0 bytes)")
    else tr("الإجمالي ${formatBytes(total)} — ", "Total ${formatBytes(total)} - ") +
        parts.joinToString(" • ")
}

/**
 * True when it is safe to clear a bucket: the export bucket is the only one
 * that holds user-facing output, so the UI warns instead of clearing blindly.
 */
fun isCacheBucketSafeToClear(bucket: CacheBucket): Boolean =
    bucket.id != "exported"

/** Warning text for a bucket, empty when clearing needs no confirmation. */
fun cacheBucketWarningAr(bucket: CacheBucket): String = when (bucket.id) {
    "exported" -> tr(
        "هذا المجلد يحوي فيديوهات صدّرتها. احذفها فقط بعد نسخها.",
        "This folder holds videos you exported. Delete them only after copying.")
    "recordings" -> tr(
        "تسجيلات الراوي قد تكون مصدر الصوت في مشاريعك.",
        "Narration recordings may be the audio source of your projects.")
    else -> ""
}

/** Percentage of a bucket relative to the whole cache, clamped 0..100. */
fun cacheSharePercent(usage: CacheUsage, total: Long): Int {
    if (total <= 0L) return 0
    return ((usage.bytes * 100) / total).toInt().coerceIn(0, 100)
}
