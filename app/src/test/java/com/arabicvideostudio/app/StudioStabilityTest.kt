package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioStabilityTest {
    @Test
    fun safeModeTriggersAfterTwoStartupCrashes() {
        assertFalse(shouldEnterSafeMode(0))
        assertFalse(shouldEnterSafeMode(1))
        assertTrue(shouldEnterSafeMode(2))
        assertTrue(shouldEnterSafeMode(5))
    }

    @Test
    fun startupCrashWindowBounds() {
        assertTrue(isStartupCrashWindow(0L))
        assertTrue(isStartupCrashWindow(4_500L))
        assertTrue(isStartupCrashWindow(10_000L))
        assertFalse(isStartupCrashWindow(-10L))
        assertFalse(isStartupCrashWindow(12_000L))
    }

    @Test
    fun versionMigrationDetectsChangesOnly() {
        assertTrue(computeNextVersionMigration(67, 68))
        assertTrue(computeNextVersionMigration(0, 68))
        assertFalse(computeNextVersionMigration(68, 68))
        assertFalse(computeNextVersionMigration(68, 0))
    }

    @Test
    fun safeRepairJsonArrayKeepsValidObjectsAndDropsCorrupt() {
        val mixed = """[{"id":"1"}, "broken", 42, null, {"id":"2"}]"""
        val (cleaned, dropped) = safeRepairJsonArray(mixed)
        assertEquals(3, dropped)
        assertTrue(cleaned.contains("\"id\":\"1\""))
        assertTrue(cleaned.contains("\"id\":\"2\""))
    }

    @Test
    fun safeRepairJsonArrayHandlesInvalidJson() {
        val (cleaned, dropped) = safeRepairJsonArray("{not valid json")
        assertEquals("[]", cleaned)
        assertEquals(1, dropped)
    }

    @Test
    fun safeExtractIntClampsAndFallsBack() {
        assertEquals(30, safeExtractInt("30", 24, 10, 60))
        assertEquals(60, safeExtractInt("120", 24, 10, 60))
        assertEquals(10, safeExtractInt("-5", 24, 10, 60))
        assertEquals(24, safeExtractInt("abc", 24, 10, 60))
    }
}
