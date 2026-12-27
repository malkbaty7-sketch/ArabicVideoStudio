package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioBundleTest {

    private fun project(): VideoProject = VideoProject(
        title = "حلقة حضرمية",
        subtitlesSrt = formatSrt(listOf(
            SubtitleCue(0, 1500, "السلام عليكم"),
            SubtitleCue(1600, 3000, "أهلًا بكم"))),
        scenes = listOf(
            Scene(title = "المشهد الأول", duration = 5,
                videoPrompt = "prompt one", imagePrompt = "image one"),
            Scene(title = "المشهد الثاني", duration = 7,
                videoPrompt = "prompt two")))

    @Test
    fun bundleCarriesEveryArtefact() {
        val bytes = buildPortableBundle(project())
        val contents = readPortableBundle(bytes)
        assertTrue(contents.verified)
        assertTrue(contents.problems.isEmpty())
        assertNotNull(contents.project)
        assertEquals("حلقة حضرمية", contents.project?.title)
        assertEquals(2, contents.project?.scenes?.size)
        assertTrue(contents.subtitlesSrt.contains("السلام عليكم"))
        assertTrue(contents.prompts.contains("prompt one"))
        assertTrue(contents.qualityReport.contains("حلقة حضرمية"))
        assertTrue(contents.chapters.contains("00:00"))
        assertEquals(BUNDLE_FORMAT_VERSION, contents.formatVersion)
        assertTrue(contents.summaryAr.contains("تحقق السلامة"))
        assertTrue(contents.entries.contains(BundleEntries.MANIFEST))
    }

    @Test
    fun bundleRoundTripsTheWholeProject() {
        val original = project()
        val back = readPortableBundle(buildPortableBundle(original)).project!!
        assertEquals(original.id, back.id)
        assertEquals(original.scenes.map { it.videoPrompt },
            back.scenes.map { it.videoPrompt })
        assertEquals(original.subtitlesSrt, back.subtitlesSrt)
        assertEquals(7, back.scenes[1].duration)
    }

    @Test
    fun tamperedBundleIsReportedInsteadOfImportedSilently() {
        val contents = readPortableBundle(bundleWithWrongChecksum())
        assertFalse(contents.verified)
        assertTrue(contents.problems.any { it.contains("بصمة") })
        assertNotNull(contents.project)
    }

    /** A readable bundle whose manifest lies about one payload checksum. */
    private fun bundleWithWrongChecksum(): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(out).use { zip ->
            val manifest = org.json.JSONObject()
                .put("format", BUNDLE_FORMAT_VERSION)
                .put("createdAt", 1L)
                .put("checksums", org.json.JSONObject()
                    .put(BundleEntries.PROJECT, 123456L))
                .toString().toByteArray(Charsets.UTF_8)
            zip.putNextEntry(java.util.zip.ZipEntry(BundleEntries.MANIFEST))
            zip.write(manifest)
            zip.closeEntry()
            val projectJson = serializeProjects(listOf(project()))
                .toByteArray(Charsets.UTF_8)
            zip.putNextEntry(java.util.zip.ZipEntry(BundleEntries.PROJECT))
            zip.write(projectJson)
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    @Test
    fun garbageInputNeverThrows() {
        val empty = readPortableBundle(ByteArray(0))
        assertNull(empty.project)
        assertTrue(empty.problems.isNotEmpty())
        assertTrue(empty.summaryAr.contains("غير صالحة"))

        val random = readPortableBundle(ByteArray(500) { (it * 7).toByte() })
        assertNull(random.project)
        assertTrue(random.problems.isNotEmpty())
        assertFalse(random.verified)
    }

    @Test
    fun bundleWithoutSubtitlesOrPromptsStillOpens() {
        val bare = VideoProject(title = "مشروع صغير",
            scenes = listOf(Scene(title = "أ", duration = 3)))
        val contents = readPortableBundle(buildPortableBundle(bare))
        assertTrue(contents.verified)
        assertEquals("", contents.subtitlesSrt)
        assertNotNull(contents.project)
    }

    @Test
    fun fileNameIsSafeAndPrefixedWithTheTitle() {
        val name = bundleFileName(project().copy(title = "حلقة / تجربة: 1"))
        assertTrue(name.endsWith(".avs"))
        assertFalse(name.contains("/"))
        assertFalse(name.contains(":"))
        assertTrue(bundleFileName(VideoProject(title = "")).endsWith(".avs"))
    }

    @Test
    fun formatNoteIsHonestAboutEncryption() {
        val note = bundleFormatNoteAr()
        assertTrue(note.contains("CRC32"))
        assertTrue(note.contains("ليس تشفير"))
    }
}
