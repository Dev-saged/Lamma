package com.devsaged.lamma.session

import com.devsaged.lamma.domain.model.ScoreDelta
import com.devsaged.lamma.domain.session.SessionManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionManagerTest {

    @Test fun `apply accumulates totals`() {
        val m = SessionManager()
        m.apply("round", ScoreDelta(listOf(10, -5, 0, -5)))
        m.apply("round", ScoreDelta(listOf(0, 20, -10, -10)))
        assertEquals(listOf(10, 15, -10, -15), m.totals())
    }

    @Test fun `undo inverts last event and redo reapplies it`() {
        val m = SessionManager()
        m.apply("round", ScoreDelta(listOf(10, 0, 0, -10)))
        m.apply("round", ScoreDelta(listOf(0, 5, 5, -10)))
        assertTrue(m.canUndo)
        m.undo()
        assertEquals(listOf(10, 0, 0, -10), m.totals())
        assertTrue(m.canRedo)
        m.redo()
        assertEquals(listOf(10, 5, 5, -20), m.totals())
    }

    @Test fun `new entry clears redo stack`() {
        val m = SessionManager()
        m.apply("round", ScoreDelta(listOf(1, 0, 0, -1)))
        m.undo()
        m.apply("round", ScoreDelta(listOf(2, 0, 0, -2)))
        assertFalse(m.canRedo)
    }

    @Test fun `correction keeps audit and fixes totals`() {
        val m = SessionManager()
        val first = m.apply("round", ScoreDelta(listOf(10, 0, 0, -10)))
        m.apply("round", ScoreDelta(listOf(0, 8, 0, -8)))
        val pair = m.correct(first.seq, "round", ScoreDelta(listOf(12, 0, 0, -12)), note = "fix")
        assertTrue(pair != null)
        assertEquals(listOf(12, 8, 0, -20), m.totals())
        // audit: original, second, inverse, replacement
        assertEquals(4, m.currentEvents.size)
    }

    @Test fun `undo of nothing returns null`() {
        val m = SessionManager()
        assertEquals(null, m.undo())
    }
}
