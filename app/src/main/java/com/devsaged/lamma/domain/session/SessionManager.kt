package com.devsaged.lamma.domain.session

import com.devsaged.lamma.domain.model.ScoreDelta

/**
 * Append-only score event log with undo/redo and audited corrections.
 * Pure domain logic; the repository persists each event row.
 *
 * Every recorded operation (round scored, correction applied, undo) is an event.
 * Totals are derived by folding events, so undo/redo and correction never lose data.
 */
data class ScoreEvent(
    val id: Long = 0,
    val seq: Int,
    /** Free-form payload key (e.g. "trix_deal", "tarneeb_round", "correction"). */
    val kind: String,
    val perSeatDelta: List<Int>,
    /** Set when this event supersedes an earlier one (correction). */
    val supersedesId: Long? = null,
    /** Set when this event undoes an earlier one. */
    val undoesSeq: Int? = null,
    val note: String = "",
    val createdAtEpochMs: Long = 0L,
)

class SessionManager {
    private val events = mutableListOf<ScoreEvent>()
    private var redoStack = ArrayDeque<ScoreEvent>()

    val currentEvents: List<ScoreEvent> get() = events.toList()
    val canUndo: Boolean get() = events.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val roundCount: Int get() = events.count { it.undoesSeq == null && it.supersedesId == null }

    fun totals(): List<Int> {
        val t = IntArray(4)
        events.forEach { e -> e.perSeatDelta.forEachIndexed { i, d -> t[i] += d } }
        return t.toList()
    }

    /** Apply a new scored entry. Clears the redo stack. */
    fun apply(kind: String, delta: ScoreDelta, note: String = "", now: Long = 0L): ScoreEvent {
        val e = ScoreEvent(seq = (events.maxOfOrNull { it.seq } ?: 0) + 1, kind = kind,
            perSeatDelta = delta.perSeat, note = note, createdAtEpochMs = now)
        events += e
        redoStack = ArrayDeque()
        return e
    }

    /** Undo the last non-undo event by appending its inverse (audit trail preserved). */
    fun undo(now: Long = 0L): ScoreEvent? {
        val last = events.lastOrNull { it.undoesSeq == null } ?: return null
        val inverse = ScoreEvent(seq = last.seq + 1, kind = "undo:" + last.kind,
            perSeatDelta = last.perSeatDelta.map { -it }, undoesSeq = last.seq, createdAtEpochMs = now)
        events += inverse
        redoStack.addLast(last)
        return inverse
    }

    /** Redo the last undone event by re-appending its delta. */
    fun redo(now: Long = 0L): ScoreEvent? {
        val original = redoStack.removeLastOrNull() ?: return null
        val e = ScoreEvent(seq = (events.maxOfOrNull { it.seq } ?: 0) + 1, kind = "redo:" + original.kind,
            perSeatDelta = original.perSeatDelta, note = original.note, createdAtEpochMs = now)
        events += e
        return e
    }

    /**
     * Correct a past entry: appends the inverse of the old event and the new delta,
     * both linked in the audit log. Nothing is deleted.
     */
    fun correct(targetSeq: Int, newKind: String, newDelta: ScoreDelta, note: String = "", now: Long = 0L): Pair<ScoreEvent, ScoreEvent>? {
        val target = events.firstOrNull { it.seq == targetSeq && it.undoesSeq == null } ?: return null
        val base = (events.maxOfOrNull { it.seq } ?: 0)
        val inverse = ScoreEvent(seq = base + 1, kind = "correct-revert:" + target.kind,
            perSeatDelta = target.perSeatDelta.map { -it }, undoesSeq = target.seq,
            note = note, createdAtEpochMs = now)
        val replacement = ScoreEvent(seq = base + 2, kind = newKind,
            perSeatDelta = newDelta.perSeat, supersedesId = target.id.takeIf { it != 0L },
            note = note, createdAtEpochMs = now)
        events += inverse
        events += replacement
        redoStack = ArrayDeque()
        return inverse to replacement
    }
}
