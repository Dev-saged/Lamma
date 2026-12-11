package com.devsaged.lamma.domain.stats

/** Aggregated statistics over completed and active sessions. Pure functions. */
object StatsCalculator {

    data class SessionSummary(
        val sessionId: Long,
        val gameKey: String,          // e.g. TRIX_NORMAL, TARNEEB_CLASSIC
        val seats: List<String>,
        val teamOfSeat: List<Int>,
        val totals: List<Int>,
        val completed: Boolean,
        val winningTeam: Int?,        // null for individual games / tie
        val startedAtEpochMs: Long,
        val partnership: Boolean = false,
    )

    data class PlayerStats(
        val name: String,
        val sessions: Int,
        val wins: Int,
        val losses: Int,
        val bestScore: Int?,
        val worstScore: Int?,
        val totalScore: Long,
    ) {
        val winRate: Double get() = if (sessions == 0) 0.0 else wins.toDouble() / sessions
    }

    data class HeadToHead(
        val playerA: String,
        val playerB: String,
        val meetings: Int,
        val aWins: Int,
        val bWins: Int,
    )

    fun perPlayer(sessions: List<SessionSummary>): Map<String, PlayerStats> {
        val acc = mutableMapOf<String, MutableList<Pair<Int, Boolean?>>>() // name -> (score, won?)
        for (s in sessions) {
            if (!s.completed) continue
            val winnerSeats = winnerSeats(s)
            s.seats.forEachIndexed { i, name ->
                acc.getOrPut(name) { mutableListOf() } +=
                    (s.totals[i] to winnerSeats?.contains(i))
            }
        }
        return acc.mapValues { (name, rows) ->
            PlayerStats(
                name = name,
                sessions = rows.size,
                wins = rows.count { it.second == true },
                losses = rows.count { it.second == false },
                bestScore = rows.maxOfOrNull { it.first },
                worstScore = rows.minOfOrNull { it.first },
                totalScore = rows.sumOf { it.first.toLong() },
            )
        }
    }

    /** Ranking by wins, then win rate, then average score. */
    fun leaderboard(sessions: List<SessionSummary>): List<PlayerStats> =
        perPlayer(sessions).values.sortedWith(
            compareByDescending<PlayerStats> { it.wins }
                .thenByDescending { it.winRate }
                .thenByDescending { it.totalScore }
        )

    fun headToHead(sessions: List<SessionSummary>, a: String, b: String): HeadToHead {
        var meetings = 0; var aWins = 0; var bWins = 0
        for (s in sessions) {
            if (!s.completed) continue
            val ia = s.seats.indexOf(a); val ib = s.seats.indexOf(b)
            if (ia < 0 || ib < 0 || (s.partnership && s.teamOfSeat[ia] == s.teamOfSeat[ib])) continue
            meetings++
            val winners = winnerSeats(s) ?: continue
            when {
                ia in winners && ib !in winners -> aWins++
                ib in winners && ia !in winners -> bWins++
            }
        }
        return HeadToHead(a, b, meetings, aWins, bWins)
    }

    fun perGame(sessions: List<SessionSummary>): Map<String, Int> =
        sessions.filter { it.completed }.groupingBy { it.gameKey }.eachCount()

    /** Seats that won a session: whole winning team, or the top scorer for individual games. */
    fun winnerSeats(s: SessionSummary): Set<Int>? {
        if (!s.completed) return null
        s.winningTeam?.let { team ->
            return s.teamOfSeat.indices.filter { s.teamOfSeat[it] == team }.toSet()
        }
        if (s.partnership) return null
        val best = s.totals.maxOrNull() ?: return null
        return s.totals.indices.filter { s.totals[it] == best }.toSet()
    }

    data class PartnershipStats(val names: List<String>, val played: Int, val wins: Int)

    fun partnerships(sessions: List<SessionSummary>): List<PartnershipStats> = sessions
        .filter { it.completed && it.partnership }
        .flatMap { session -> session.teamOfSeat.distinct().map { team ->
            session.teamOfSeat.indices.filter { session.teamOfSeat[it] == team }.map { session.seats[it] }.sorted() to
                (session.winningTeam == team)
        } }
        .groupBy({ it.first }, { it.second })
        .map { (players, results) -> PartnershipStats(players, results.size, results.count { it }) }
        .sortedWith(compareByDescending<PartnershipStats> { it.wins }.thenByDescending { it.played })

    /** Round-by-round cumulative totals for the timeline chart of one session. */
    fun timeline(deltasPerRound: List<List<Int>>): List<List<Int>> {
        val running = MutableList(4) { 0 }
        return deltasPerRound.map { d ->
            d.forEachIndexed { i, v -> running[i] += v }
            running.toList()
        }
    }
}
