package com.devsaged.lamma.stats

import com.devsaged.lamma.domain.stats.StatsCalculator
import com.devsaged.lamma.domain.stats.StatsCalculator.SessionSummary
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsCalculatorTest {

    private fun session(id: Long, game: String, totals: List<Int>, team: Int?, completed: Boolean = true) =
        SessionSummary(id, game, listOf("أحمد", "سامي", "ليلى", "نور"),
            listOf(0, 1, 0, 1), totals, completed, team, 0L)

    @Test fun `per player wins and losses`() {
        val sessions = listOf(
            session(1, "TRIX_NORMAL", listOf(100, -50, 50, -100), null),
            session(2, "TARNEEB_CLASSIC", listOf(20, 5, 21, 3), 0),
        )
        val stats = StatsCalculator.perPlayer(sessions)
        assertEquals(2, stats.getValue("أحمد").wins)   // top scorer s1 and team0 win s2
        assertEquals(1, stats.getValue("ليلى").wins)   // team0 win s2, but s1 top scorer is أحمد
        assertEquals(0, stats.getValue("نور").wins)
        assertEquals(2, stats.getValue("نور").sessions)
        assertEquals(100, stats.getValue("أحمد").bestScore)
    }

    @Test fun `leaderboard orders by wins`() {
        val sessions = listOf(
            session(1, "TRIX_NORMAL", listOf(100, -50, 50, -100), null),
            session(2, "TRIX_NORMAL", listOf(120, -60, 20, -80), null),
        )
        val board = StatsCalculator.leaderboard(sessions)
        assertEquals("أحمد", board.first().name)
    }

    @Test fun `head to head counts meetings`() {
        val sessions = listOf(
            session(1, "TRIX_NORMAL", listOf(100, -50, 50, -100), null),
            session(2, "TARNEEB_CLASSIC", listOf(20, 5, 21, 3), 0),
        )
        val h = StatsCalculator.headToHead(sessions, "أحمد", "نور")
        assertEquals(2, h.meetings)
        assertEquals(2, h.aWins)
        assertEquals(0, h.bWins)
    }

    @Test fun `timeline accumulates`() {
        val t = StatsCalculator.timeline(listOf(listOf(10, -5, 0, -5), listOf(0, 10, -5, -5)))
        assertEquals(listOf(listOf(10, -5, 0, -5), listOf(10, 5, -5, -10)), t)
    }
    @Test fun `partners do not count as opponents and ties are not wins`() {
        val game = session(1, "TARNEEB_CLASSIC", listOf(41, 20, 41, 20), 0).copy(partnership = true)
        val tie = session(2, "TARNEEB_CLASSIC", listOf(41, 41, 41, 41), null).copy(partnership = true)
        assertEquals(0, StatsCalculator.headToHead(listOf(game, tie), "أحمد", "ليلى").meetings)
        assertEquals(2, StatsCalculator.headToHead(listOf(game, tie), "أحمد", "سامي").meetings)
        assertEquals(1, StatsCalculator.perPlayer(listOf(game, tie)).getValue("أحمد").wins)
        assertEquals(2, StatsCalculator.partnerships(listOf(game, tie)).first().played)
    }
}
