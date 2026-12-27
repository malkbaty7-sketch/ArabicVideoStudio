package com.arabicvideostudio.app

import org.json.JSONArray
import org.json.JSONObject

// ---------------------------------------------------------------------------
// StudioExportQueue — a persistent, crash-resistant export queue.
//
// States are explicit and monotonic per attempt:
//   pending → running → done
//                     ↘ failed (kept, with the last real error)
//
// On start-up any item left "running" (the phone was killed mid-export) is
// returned to "pending" with an incremented attempt counter, so a batch of
// episodes can be resumed instead of restarted by hand. Everything here is
// pure JSON, so the queue survives process death without touching the
// project store.
// ---------------------------------------------------------------------------

/** Queue states as string constants (kept stable for serialization). */
object QueueState {
    const val PENDING = "pending"
    const val RUNNING = "running"
    const val DONE = "done"
    const val FAILED = "failed"
}

/** One queued export. */
data class QueueItem(
    val projectId: String,
    val title: String,
    val state: String = QueueState.PENDING,
    val addedAt: Long = 0L,
    val startedAt: Long = 0L,
    val finishedAt: Long = 0L,
    val attempts: Int = 0,
    val lastError: String = "",
    val outputPath: String = "",
    val audioOnly: Boolean = false
) {
    val isFinished: Boolean
        get() = state == QueueState.DONE || state == QueueState.FAILED
}

/** The queue in order; the first pending item is the next to export. */
data class ExportQueue(val items: List<QueueItem> = emptyList()) {

    val pendingCount: Int get() = items.count { it.state == QueueState.PENDING }
    val doneCount: Int get() = items.count { it.state == QueueState.DONE }
    val failedCount: Int get() = items.count { it.state == QueueState.FAILED }
    val running: QueueItem? get() = items.firstOrNull { it.state == QueueState.RUNNING }

    /** Next item to export, respecting the order the user added them. */
    fun nextPending(): QueueItem? =
        items.firstOrNull { it.state == QueueState.PENDING }

    /** Position of [projectId] in the queue (1-based) or null. */
    fun positionOf(projectId: String): Int? {
        val index = items.indexOfFirst { it.projectId == projectId }
        return if (index >= 0) index + 1 else null
    }
}

/** Adds a project once; a finished entry is re-queued instead of duplicated. */
fun enqueueProject(
    queue: ExportQueue,
    project: VideoProject,
    audioOnly: Boolean = false,
    now: Long = System.currentTimeMillis()
): ExportQueue {
    if (queue.items.any {
            it.projectId == project.id && !it.isFinished
        }) return queue
    val existing = queue.items.firstOrNull { it.projectId == project.id }
    val item = QueueItem(
        projectId = project.id,
        title = project.title,
        state = QueueState.PENDING,
        addedAt = now,
        attempts = existing?.attempts ?: 0,
        audioOnly = audioOnly
    )
    val rest = queue.items.filterNot { it.projectId == project.id }
    return queue.copy(items = rest + item)
}

/** Marks the item as running (start time + attempt counter). */
fun markQueueRunning(
    queue: ExportQueue,
    projectId: String,
    now: Long = System.currentTimeMillis()
): ExportQueue = queue.copy(items = queue.items.map {
    if (it.projectId == projectId)
        it.copy(state = QueueState.RUNNING, startedAt = now,
            attempts = it.attempts + 1, lastError = "")
    else it
})

/** Marks the item done with the real output path. */
fun markQueueDone(
    queue: ExportQueue,
    projectId: String,
    outputPath: String,
    now: Long = System.currentTimeMillis()
): ExportQueue = queue.copy(items = queue.items.map {
    if (it.projectId == projectId)
        it.copy(state = QueueState.DONE, outputPath = outputPath,
            finishedAt = now, lastError = "")
    else it
})

/** Marks the item failed, keeping the real error for the user. */
fun markQueueFailed(
    queue: ExportQueue,
    projectId: String,
    error: String,
    now: Long = System.currentTimeMillis()
): ExportQueue = queue.copy(items = queue.items.map {
    if (it.projectId == projectId)
        it.copy(state = QueueState.FAILED,
            lastError = error.ifBlank { tr("خطأ غير معروف", "Unknown error") },
            finishedAt = now)
    else it
})

/**
 * Called once on start-up: items stuck in "running" become "pending" so the
 * batch continues after a crash, and the attempt counter already moved.
 */
fun resumeQueue(queue: ExportQueue): Pair<ExportQueue, Int> {
    var resumed = 0
    val items = queue.items.map {
        if (it.state == QueueState.RUNNING) {
            resumed++
            it.copy(state = QueueState.PENDING, lastError = "")
        } else it
    }
    return queue.copy(items = items) to resumed
}

/** Re-queues failed items (one tap "أعد المحاولة"). */
fun retryFailedQueue(queue: ExportQueue): Pair<ExportQueue, Int> {
    var retried = 0
    val items = queue.items.map {
        if (it.state == QueueState.FAILED) {
            retried++
            it.copy(state = QueueState.PENDING, lastError = "", finishedAt = 0L)
        } else it
    }
    return queue.copy(items = items) to retried
}

/** Removes finished items, keeping pending/running ones. */
fun dropFinishedQueue(queue: ExportQueue): ExportQueue =
    queue.copy(items = queue.items.filterNot { it.isFinished })

/** Removes one item by id. */
fun removeQueueItem(queue: ExportQueue, projectId: String): ExportQueue =
    queue.copy(items = queue.items.filterNot { it.projectId == projectId })

fun serializeQueue(queue: ExportQueue): String {
    val arr = JSONArray()
    queue.items.forEach { item ->
        arr.put(JSONObject()
            .put("projectId", item.projectId)
            .put("title", item.title)
            .put("state", item.state)
            .put("addedAt", item.addedAt)
            .put("startedAt", item.startedAt)
            .put("finishedAt", item.finishedAt)
            .put("attempts", item.attempts)
            .put("lastError", item.lastError)
            .put("outputPath", item.outputPath)
            .put("audioOnly", item.audioOnly))
    }
    return arr.toString()
}

/** Parses the queue, dropping corrupt entries instead of throwing. */
fun parseQueue(json: String?): ExportQueue {
    if (json.isNullOrBlank()) return ExportQueue()
    val arr = runCatching { JSONArray(json) }.getOrNull() ?: return ExportQueue()
    val items = mutableListOf<QueueItem>()
    for (index in 0 until arr.length()) {
        val obj = arr.optJSONObject(index) ?: continue
        val projectId = obj.optString("projectId", "")
        if (projectId.isBlank()) continue
        val state = obj.optString("state", QueueState.PENDING).let {
            if (it in listOf(QueueState.PENDING, QueueState.RUNNING,
                    QueueState.DONE, QueueState.FAILED)) it
            else QueueState.PENDING
        }
        items += QueueItem(
            projectId = projectId,
            title = obj.optString("title", ""),
            state = state,
            addedAt = obj.optLong("addedAt", 0L),
            startedAt = obj.optLong("startedAt", 0L),
            finishedAt = obj.optLong("finishedAt", 0L),
            attempts = obj.optInt("attempts", 0).coerceAtLeast(0),
            lastError = obj.optString("lastError", ""),
            outputPath = obj.optString("outputPath", ""),
            audioOnly = obj.optBoolean("audioOnly", false)
        )
    }
    return ExportQueue(items)
}

/** Short Arabic status line for the UI header. */
fun queueSummaryAr(queue: ExportQueue): String {
    if (queue.items.isEmpty()) {
        return tr("طابور التصدير فارغ", "The export queue is empty")
    }
    val parts = mutableListOf<String>()
    parts += tr("متبقٍ: ${queue.pendingCount}",
        "Remaining: ${queue.pendingCount}")
    if (queue.running != null) {
        parts += tr("قيد التصدير الآن", "Exporting now")
    }
    parts += tr("تم: ${queue.doneCount}", "Done: ${queue.doneCount}")
    if (queue.failedCount > 0) {
        parts += tr("فشل: ${queue.failedCount}", "Failed: ${queue.failedCount}")
    }
    return parts.joinToString(" • ")
}

/** Per-item label: state, attempts and the real error when there is one. */
fun queueItemLabelAr(item: QueueItem): String {
    val state = when (item.state) {
        QueueState.RUNNING -> tr("قيد التصدير", "Exporting")
        QueueState.DONE -> tr("تم", "Done")
        QueueState.FAILED -> tr("فشل", "Failed")
        else -> tr("في الانتظار", "Pending")
    }
    val attempts = if (item.attempts > 0)
        tr(" • محاولات: ${item.attempts}", " • attempts: ${item.attempts}")
    else ""
    val error = if (item.lastError.isNotBlank()) " • ${item.lastError}" else ""
    return "$state$attempts$error"
}

/** True when there is real work left to do. */
fun queueHasWork(queue: ExportQueue): Boolean =
    queue.items.any { it.state == QueueState.PENDING || it.state == QueueState.RUNNING }
