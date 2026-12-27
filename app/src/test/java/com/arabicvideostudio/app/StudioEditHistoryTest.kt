package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioEditHistoryTest {

    @Test
    fun recordUndoRedoRoundTrip() {
        val history = EditHistory<String>()
        history.reset("a")
        assertEquals("a", history.current)
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)

        history.record("تعديل 1", "b")
        history.record("تعديل 2", "c")
        assertEquals("c", history.current)
        assertEquals(2, history.undoDepth)
        assertEquals("تعديل 2", history.currentLabel)

        assertEquals("b", history.undo())
        assertEquals("تعديل 1", history.currentLabel)
        assertEquals(1, history.redoDepth)

        assertEquals("a", history.undo())
        assertNull(history.undo())
        assertEquals("a", history.current)

        assertEquals("b", history.redo())
        assertEquals("c", history.redo())
        assertNull(history.redo())
        assertFalse(history.canRedo)
    }

    @Test
    fun identicalValuesAreNotRecorded() {
        val history = EditHistory<String>()
        history.reset("a")
        history.record("نفس الحالة", "a")
        assertFalse(history.canUndo)
        assertEquals(0, history.undoDepth)
    }

    @Test
    fun capacityDropsOldestStepsFirst() {
        val history = EditHistory<Int>(capacity = 3)
        history.reset(0)
        (1..6).forEach { history.record("خطوة $it", it) }
        assertEquals(6, history.current)
        assertEquals(3, history.undoDepth)
        assertEquals(5, history.undo())
        assertEquals(4, history.undo())
        assertEquals(3, history.undo())
        assertNull(history.undo())
    }

    @Test
    fun coalescedEditsCollapseIntoOneStep() {
        val history = EditHistory<Int>()
        history.reset(0)
        history.recordCoalesced("سحب الشريط", 10)
        assertEquals(1, history.undoDepth)
        history.recordCoalesced("سحب الشريط", 20)
        history.recordCoalesced("سحب الشريط", 30)
        assertEquals(1, history.undoDepth)
        assertEquals(30, history.current)
        assertEquals(0, history.undo())
        assertEquals(30, history.redo())
    }

    @Test
    fun recordClearsRedoStack() {
        val history = EditHistory<String>()
        history.reset("a")
        history.record("1", "b")
        history.undo()
        assertTrue(history.canRedo)
        history.record("مسار جديد", "z")
        assertFalse(history.canRedo)
        assertEquals("z", history.current)
    }

    @Test
    fun clearKeepsCurrentValueButDropsStacks() {
        val history = EditHistory<String>()
        history.reset("a")
        history.record("1", "b")
        history.clear()
        assertEquals("b", history.current)
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
    }

    @Test
    fun labelsAreReadable() {
        val history = EditHistory<String>()
        history.reset("a")
        assertTrue(undoLabel(history).contains("لا شيء"))
        history.record("حذف مشهد", "b")
        assertTrue(undoLabel(history).contains("حذف مشهد"))
        history.undo()
        assertTrue(redoLabel(history).isNotBlank())
        assertTrue(historyStatusLabel(history).contains("خطوات"))
    }

    @Test
    fun identityChangeResetsHistory() {
        val history = EditHistory<String>()
        history.reset("project-a")
        history.record("1", "edited-a")
        assertTrue(keepHistoryFor(history, "project-b", "project-a", "project-b"))
        assertEquals("project-b", history.current)
        assertFalse(history.canUndo)
        assertFalse(keepHistoryFor(history, "project-b", "project-b", "x"))
        assertEquals("project-b", history.current)
    }
}
