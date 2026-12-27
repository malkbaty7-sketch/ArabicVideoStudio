package com.arabicvideostudio.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioExportQueueTest {

    private fun project(id: String, title: String) =
        VideoProject(id = id, title = title)

    @Test
    fun enqueueKeepsOrderAndAvoidsDuplicates() {
        var queue = ExportQueue()
        queue = enqueueProject(queue, project("a", "أول"), now = 1L)
        queue = enqueueProject(queue, project("b", "ثاني"), now = 2L)
        queue = enqueueProject(queue, project("a", "أول"), now = 3L)
        assertEquals(2, queue.items.size)
        assertEquals("a", queue.nextPending()?.projectId)
        assertEquals(2, queue.pendingCount)
        assertEquals(0, queue.doneCount)
        assertEquals(2, queue.positionOf("b"))
        assertEquals(null, queue.positionOf("zzz"))
    }

    @Test
    fun stateTransitionsKeepRealAttemptsAndErrors() {
        var queue = enqueueProject(ExportQueue(), project("a", "حلقة"), now = 10L)
        queue = markQueueRunning(queue, "a", now = 20L)
        assertEquals(QueueState.RUNNING, queue.items[0].state)
        assertEquals(1, queue.items[0].attempts)
        assertEquals(20L, queue.items[0].startedAt)
        assertNotNull(queue.running)

        queue = markQueueFailed(queue, "a", "مساحة غير كافية", now = 30L)
        assertEquals(QueueState.FAILED, queue.items[0].state)
        assertEquals("مساحة غير كافية", queue.items[0].lastError)
        assertTrue(queueItemLabelAr(queue.items[0]).contains("فشل"))
        assertEquals(1, queue.failedCount)
        assertNull(queue.nextPending())

        queue = markQueueRunning(queue, "a", now = 40L)
        queue = markQueueDone(queue, "a", "/out/a.mp4", now = 50L)
        assertEquals(QueueState.DONE, queue.items[0].state)
        assertEquals("/out/a.mp4", queue.items[0].outputPath)
        assertEquals("", queue.items[0].lastError)
        assertEquals(2, queue.items[0].attempts)
    }

    @Test
    fun resumeAfterACrashRequeuesRunningItems() {
        var queue = enqueueProject(ExportQueue(), project("a", "حلقة"), now = 1L)
        queue = enqueueProject(queue, project("b", "ثانية"), now = 2L)
        queue = markQueueRunning(queue, "a", now = 3L)
        val (resumed, count) = resumeQueue(queue)
        assertEquals(1, count)
        assertEquals(QueueState.PENDING, resumed.items[0].state)
        assertEquals(1, resumed.items[0].attempts)
        assertEquals(2, resumed.pendingCount)
        // A second resume does nothing: no item is running any more.
        val (again, countAgain) = resumeQueue(resumed)
        assertEquals(0, countAgain)
        assertEquals(2, again.items.size)
    }

    @Test
    fun retryRequeuesFailuresOnly() {
        var queue = enqueueProject(ExportQueue(), project("a", "أ"), now = 1L)
        queue = enqueueProject(queue, project("b", "ب"), now = 2L)
        queue = markQueueRunning(queue, "a", now = 3L)
        queue = markQueueFailed(queue, "a", "خطأ", now = 4L)
        val (retried, count) = retryFailedQueue(queue)
        assertEquals(1, count)
        assertEquals(QueueState.PENDING, retried.items[0].state)
        assertEquals("", retried.items[0].lastError)
        assertEquals(QueueState.PENDING, retried.items[1].state)
    }

    @Test
    fun serializationSurvivesCorruptInput() {
        var queue = ExportQueue()
        queue = enqueueProject(queue, project("a", "أ"), now = 5L)
        queue = markQueueRunning(queue, "a", now = 6L)
        queue = markQueueDone(queue, "a", "/x.mp4", now = 7L)
        val json = serializeQueue(queue)
        val back = parseQueue(json)
        assertEquals(1, back.items.size)
        assertEquals("/x.mp4", back.items[0].outputPath)
        assertEquals(QueueState.DONE, back.items[0].state)

        assertTrue(parseQueue(null).items.isEmpty())
        assertTrue(parseQueue("not json").items.isEmpty())
        assertTrue(parseQueue("[{}]").items.isEmpty())
        // Unknown state values fall back to pending instead of crashing.
        val weird = parseQueue("""[{"projectId":"a","state":"exploded"}]""")
        assertEquals(QueueState.PENDING, weird.items[0].state)
    }

    @Test
    fun housekeepingKeepsRealWork() {
        var queue = ExportQueue()
        queue = enqueueProject(queue, project("a", "أ"), now = 1L)
        queue = enqueueProject(queue, project("b", "ب"), now = 2L)
        queue = markQueueRunning(queue, "a", now = 3L)
        queue = markQueueDone(queue, "a", "/a.mp4", now = 4L)
        assertTrue(queueHasWork(queue))
        val trimmed = dropFinishedQueue(queue)
        assertEquals(1, trimmed.items.size)
        assertEquals("b", trimmed.items[0].projectId)
        assertEquals(0, removeQueueItem(trimmed, "b").items.size)
        assertEquals(1, removeQueueItem(trimmed, "nope").items.size)
    }

    @Test
    fun summaryReadsLikeAHumanStatusLine() {
        assertEquals("طابور التصدير فارغ", queueSummaryAr(ExportQueue()))
        var queue = enqueueProject(ExportQueue(), project("a", "أ"), now = 1L)
        queue = enqueueProject(queue, project("b", "ب"), now = 2L)
        queue = markQueueRunning(queue, "a", now = 3L)
        val summary = queueSummaryAr(queue)
        assertTrue(summary.contains("قيد التصدير"))
        assertTrue(summary.contains("متبقٍ"))
        val pendingOnly = markQueueDone(queue, "a", "/a.mp4", now = 4L)
        assertFalse(queueSummaryAr(pendingOnly).contains("فشل"))
    }
}
