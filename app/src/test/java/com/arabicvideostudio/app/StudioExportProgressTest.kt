package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioExportProgressTest {

    @Test
    fun preparationFillsItsBandProportionally() {
        assertEquals(0, preparationProgress(0, 10))
        assertEquals(7, preparationProgress(5, 10))
        assertEquals(PREP_PROGRESS_MAX, preparationProgress(10, 10))
        assertEquals(0, preparationProgress(3, 0))
        assertEquals(PREP_PROGRESS_MAX, preparationProgress(99, 10))
    }

    @Test
    fun analysisBandIsSkippedWithoutNarration() {
        assertEquals(PREP_PROGRESS_MAX, analysisProgress(false, false))
        assertEquals(PREP_PROGRESS_MAX, analysisProgress(false, true))
        assertEquals(PREP_PROGRESS_MAX, analysisProgress(true, false))
        assertEquals(ANALYSIS_PROGRESS_END, analysisProgress(true, true))
    }

    @Test
    fun encodingIsRescaledAndNeverGoesBackwards() {
        assertEquals(ANALYSIS_PROGRESS_END, encodingToOverallProgress(0))
        assertEquals(59, encodingToOverallProgress(50))
        assertEquals(99, encodingToOverallProgress(100))
        assertEquals(ANALYSIS_PROGRESS_END, encodingToOverallProgress(-20))
        assertEquals(99, encodingToOverallProgress(500))
        // Monotonic across the whole range.
        var previous = -1
        (0..100).forEach { p ->
            val mapped = encodingToOverallProgress(p)
            assertTrue(mapped >= previous)
            previous = mapped
        }
    }

    @Test
    fun labelsDescribeTheRealStage() {
        assertEquals("بدء التصدير", exportStageLabelAr(0))
        assertEquals("تحضير المشاهد", exportStageLabelAr(5))
        assertEquals("تحليل الصوت للخفض التلقائي", exportStageLabelAr(18))
        assertTrue(exportStageLabelAr(40).contains("40"))
        assertEquals("التحقق من الملف الناتج", exportStageLabelAr(99))
        assertEquals("اكتمل التصدير", exportStageLabelAr(100))
    }

    @Test
    fun progressLineAddsEtaOnlyWhileUseful() {
        val withEta = exportProgressLineAr(50, 65)
        assertTrue(withEta.contains("50٪"))
        assertTrue(withEta.contains("متبقٍ"))
        val noEta = exportProgressLineAr(50, null)
        assertTrue(noEta.contains("50٪"))
        assertTrue(!noEta.contains("متبقٍ"))
        assertTrue(!exportProgressLineAr(99, 30).contains("متبقٍ"))
        assertTrue(!exportProgressLineAr(20, 0).contains("متبقٍ"))
        assertTrue(exportProgressLineAr(150, null).contains("100٪"))
    }
}
