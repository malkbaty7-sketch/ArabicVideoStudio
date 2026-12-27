package com.arabicvideostudio.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class StudioCacheManagerTest {

    private lateinit var root: File

    @Before
    fun setUp() {
        root = Files.createTempDirectory("studio-cache-test").toFile()
    }

    @After
    fun tearDown() {
        deleteRecursively(root)
    }

    private fun writeFile(relative: String, bytes: Int): File {
        val file = File(root, relative)
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(bytes))
        return file
    }

    @Test
    fun bucketsMeasureOnlyTheirOwnFolders() {
        writeFile("thumbnails/a.jpg", 1000)
        writeFile("thumbnails/nested/b.jpg", 500)
        writeFile("exports/video.mp4", 3000)
        writeFile("unrelated/keep.txt", 9999)

        val buckets = studioCacheBuckets(root, root, null)
        val usages = measureCache(buckets)

        val thumbs = usages.first { it.bucketId == "thumbnails" }
        assertEquals(1500L, thumbs.bytes)
        assertEquals(2, thumbs.files)

        val exports = usages.first { it.bucketId == "exported" }
        assertEquals(3000L, exports.bytes)

        // An unrelated folder must never be counted or deleted.
        assertEquals(9999L, File(root, "unrelated/keep.txt").length())
    }

    @Test
    fun clearingABucketFreesBytesButKeepsTheFolder() {
        writeFile("thumbnails/a.jpg", 1000)
        writeFile("thumbnails/nested/b.jpg", 500)
        val buckets = studioCacheBuckets(root, root, null)
        val thumbsBucket = buckets.first { it.id == "thumbnails" }

        val freed = clearCacheBucket(thumbsBucket)
        assertEquals(1500L, freed)
        assertTrue(File(root, "thumbnails").exists())
        assertFalse(File(root, "thumbnails/a.jpg").exists())
        assertFalse(File(root, "thumbnails/nested/b.jpg").exists())
        assertEquals(0L, folderSizeBytes(File(root, "thumbnails")))
    }

    @Test
    fun clearingAllBucketsNeverTouchesOtherFolders() {
        writeFile("thumbnails/a.jpg", 100)
        writeFile("exports/b.mp4", 200)
        writeFile("recordings/c.m4a", 300)
        writeFile("projects/keep.json", 400)
        val buckets = studioCacheBuckets(root, root, null)
        val before = totalCacheBytes(measureCache(buckets))
        assertEquals(600L, before)

        val freed = clearCacheBuckets(buckets)
        assertEquals(600L, freed)
        assertTrue(File(root, "projects/keep.json").exists())
    }

    @Test
    fun missingFoldersReportZeroAndDoNotThrow() {
        val buckets = studioCacheBuckets(
            File(root, "nope"), File(root, "nope2"), null)
        val usages = measureCache(buckets)
        assertTrue(usages.all { it.bytes == 0L && it.files == 0 })
        assertEquals(0L, totalCacheBytes(usages))
        assertEquals(0L, clearCacheBuckets(buckets))
    }

    @Test
    fun exportBucketIsFlaggedAsUnsafeWithAWarning() {
        val buckets = studioCacheBuckets(root, root, null)
        val exports = buckets.first { it.id == "exported" }
        assertFalse(isCacheBucketSafeToClear(exports))
        assertTrue(cacheBucketWarningAr(exports).isNotBlank())
        val thumbs = buckets.first { it.id == "thumbnails" }
        assertTrue(isCacheBucketSafeToClear(thumbs))
        assertEquals("", cacheBucketWarningAr(thumbs))
    }

    @Test
    fun summaryAndShareAreReadable() {
        writeFile("thumbnails/a.jpg", 1000)
        val buckets = studioCacheBuckets(root, root, null)
        val usages = measureCache(buckets)
        val summary = cacheSummaryAr(usages, buckets)
        assertTrue(summary.contains("الإجمالي"))
        assertTrue(summary.contains("مصغرات"))
        assertEquals(100, cacheSharePercent(CacheUsage("thumbnails", 1000, 1), 1000))
        assertEquals(0, cacheSharePercent(CacheUsage("thumbnails", 1000, 1), 0))
        assertTrue(cacheSummaryAr(emptyList(), buckets).isNotBlank())
    }

    @Test
    fun deleteRecursivelyHandlesNestedTrees() {
        writeFile("a/b/c/d.txt", 10)
        val top = File(root, "a")
        assertTrue(deleteRecursively(top))
        assertFalse(top.exists())
        assertTrue(deleteRecursively(File(root, "does-not-exist")))
    }
}
