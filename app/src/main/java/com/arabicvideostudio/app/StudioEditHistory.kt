package com.arabicvideostudio.app

// ---------------------------------------------------------------------------
// StudioEditHistory — real Undo / Redo for editor-level edits (scenes, audio,
// subtitles). Pure Kotlin, allocation-bounded, unit-tested.
//
// The project list itself is immutable data classes, so history is just a
// bounded ring of snapshots. Every entry carries a human label so the editor
// can show "تراجع: حذف مشهد" instead of a blind arrow, and repeated edits of
// the same kind can be coalesced to keep one undo step per user intention.
// ---------------------------------------------------------------------------

/** One undoable state with the label of the action that produced it. */
data class EditStep<T>(
    val value: T,
    val labelAr: String,
    val atMs: Long = System.currentTimeMillis()
)

/**
 * Bounded undo/redo store.
 *
 * - [capacity] caps how many steps are kept (oldest dropped first), so memory
 *   stays flat on large projects.
 * - [reset] seeds the history without creating an undo step.
 * - [record] pushes the current value and makes [next] current; the redo
 *   stack is cleared, exactly like a text editor.
 * - [undo]/[redo] return the new current value, or null when there is
 *   nothing to do (so callers never need to track flags themselves).
 */
class EditHistory<T>(private val capacity: Int = 40) {

    private val past = ArrayList<EditStep<T>>()
    private val future = ArrayList<EditStep<T>>()

    var current: T? = null
        private set

    /** Label of the step that produced [current]. */
    var currentLabel: String = ""
        private set

    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()
    val undoDepth: Int get() = past.size
    val redoDepth: Int get() = future.size

    /** Seeds history with an initial value; no undo step is created. */
    fun reset(value: T, labelAr: String = "الحالة الأولى") {
        past.clear()
        future.clear()
        current = value
        currentLabel = labelAr
    }

    /** Records [next] as the new current value under [labelAr]. */
    fun record(labelAr: String, next: T) {
        val previous = current
        if (previous != null && previous == next) return
        if (previous != null) {
            past += EditStep(previous, currentLabel)
            trim()
        }
        future.clear()
        current = next
        currentLabel = labelAr
    }

    /**
     * Records [next], coalescing it with the previous step when the label
     * repeats within [coalesceMs]. Prevents a slider drag from producing
     * hundreds of undo steps.
     */
    fun recordCoalesced(labelAr: String, next: T, coalesceMs: Long = 900L) {
        val previous = current
        if (previous != null && previous == next) return
        val last = past.lastOrNull()
        val now = System.currentTimeMillis()
        if (last != null && previous != null &&
            currentLabel == labelAr && now - last.atMs <= coalesceMs) {
            // Keep the older snapshot; just move the current value forward.
            future.clear()
            current = next
            currentLabel = labelAr
            return
        }
        record(labelAr, next)
    }

    fun undo(): T? {
        val step = past.removeLastOrNull() ?: return null
        val previous = current
        if (previous != null) future += EditStep(previous, currentLabel)
        current = step.value
        currentLabel = step.labelAr
        return step.value
    }

    fun redo(): T? {
        val step = future.removeLastOrNull() ?: return null
        val previous = current
        if (previous != null) {
            past += EditStep(previous, currentLabel)
            trim()
        }
        current = step.value
        currentLabel = step.labelAr
        return step.value
    }

    /** Drops all history but keeps the current value. */
    fun clear() {
        past.clear()
        future.clear()
        currentLabel = ""
    }

    private fun trim() {
        while (past.size > capacity) past.removeAt(0)
    }
}

/** Compact label for undo/redo buttons: "تراجع: حذف مشهد". */
fun undoLabel(history: EditHistory<*>): String =
    if (history.canUndo) tr("تراجع: ${history.currentLabel}", "Undo: ${history.currentLabel}") else tr("لا شيء للتراجع", "Nothing to undo")

/** Compact label for the redo button. */
fun redoLabel(history: EditHistory<*>): String =
    if (history.canRedo) tr("إعادة", "Redo") else tr("لا شيء للإعادة", "Nothing to redo")

/** Small status line: depth of both stacks. */
fun historyStatusLabel(history: EditHistory<*>): String =
    tr("خطوات للتراجع: ${history.undoDepth} • للإعادة: ${history.redoDepth}", "Undo steps: ${history.undoDepth} • redo: ${history.redoDepth}")

/**
 * Convenience wrapper: records an edit, then re-seeds history when the
 * project identity changes (opening another project must not share steps).
 */
fun <T> keepHistoryFor(
    history: EditHistory<T>,
    identity: String,
    currentIdentity: String,
    value: T
): Boolean {
    if (identity != currentIdentity) {
        history.reset(value)
        return true
    }
    return false
}
