package com.arabicvideostudio.app

import org.junit.Assert.assertTrue
import org.junit.Test

class StudioDeepen3Test {
    private val project = VideoProject(title = "حلقة",
        narration = "نص تعليق طويل للتجربة",
        scenes = listOf(Scene(title = "أ", duration = 5,
            imageUri = "content://x/1")))

    @Test fun summaries() {
        assertTrue(deep3LifecycleSummary(project).contains("مرحلة"))
        assertTrue(deep3TimelineSummary(project).contains("مشهد"))
        assertTrue(deep3ExportEstimate(project).contains("الإخراج"))
        assertTrue(deep3QcSummary(project).contains("فحص الجودة"))
        assertTrue(deep3VoiceSummary(project).contains("شخصية الصوت"))
        assertTrue(deep3AssistantGuide().contains("حالة مشروعي"))
    }

    @Test fun audits() {
        assertTrue(deep3BackupAudit(listOf(project))
            .contains("استعادة تجريبية 1"))
        assertTrue(deep3SettingsAudit(
            serializeSettings(AppSettings())).contains("إعدادات سليمة"))
        assertTrue(deep3ThemeSummary(AppSettings().themeId)
            .contains("الثيم"))
        assertTrue(deep3RecipeTagsSummary(project).contains("وسوم"))
    }
}
