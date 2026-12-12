package com.devsaged.lamma.session

import com.devsaged.lamma.domain.session.RoundJournal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoundJournalTest {
    data class Row(val sequence: Int, val reverse: Int? = null, val kind: String = "trix_deal")
    private val journal = RoundJournal(Row::sequence, Row::reverse, Row::kind)
    private fun scored(rows: List<Row>) = journal.active(rows).filter { it.reverse == null }.map { it.sequence }

    @Test fun `undo and redo replay after reopening from stored rows`() {
        val rows = listOf(Row(1), Row(2), Row(3, 2, "undo:trix_deal"), Row(4, 1, "undo:trix_deal"))
        assertEquals(emptyList<Int>(), scored(rows))
        assertEquals(4, journal.redoTarget(rows)?.sequence)
        val once = rows + Row(5, 4, "redo")
        assertEquals(listOf(1), scored(once))
        assertEquals(3, journal.redoTarget(once)?.sequence)
        val twice = once + Row(6, 3, "redo")
        assertEquals(listOf(1, 2), scored(twice))
        assertNull(journal.redoTarget(twice))
    }

    @Test fun `a new scored round invalidates earlier redo without losing audit rows`() {
        val rows = listOf(Row(1), Row(2, 1, "undo:trix_deal"), Row(3))
        assertEquals(listOf(3), scored(rows))
        assertNull(journal.redoTarget(rows))
        assertEquals(3, rows.size)
    }
}
