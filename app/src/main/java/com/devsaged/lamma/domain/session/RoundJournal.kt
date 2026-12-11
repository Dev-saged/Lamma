package com.devsaged.lamma.domain.session

/** Computes effective journal rows without removing the original scoring events. */
internal class RoundJournal<T>(
    private val sequence: (T) -> Int,
    private val reverses: (T) -> Int?,
    private val kind: (T) -> String,
) {
    fun active(orderedRows: List<T>): List<T> {
        val disabled = mutableSetOf<Int>()
        return orderedRows.asReversed().filter { row ->
            if (sequence(row) in disabled) false else {
                reverses(row)?.let(disabled::add)
                true
            }
        }.asReversed()
    }

    fun redoTarget(orderedRows: List<T>): T? {
        val latestBase = orderedRows.lastOrNull { reverses(it) == null }?.let(sequence) ?: 0
        return active(orderedRows).lastOrNull { sequence(it) > latestBase && kind(it).startsWith("undo:") }
    }
}
