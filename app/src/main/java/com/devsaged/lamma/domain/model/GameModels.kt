package com.devsaged.lamma.domain.model

/** The two game families Lamma scores. */
enum class GameFamily { TRIX, TARNEEB }

enum class TrixMode(val family: GameFamily = GameFamily.TRIX) {
    NORMAL, COMPLEX, PARTNERSHIP, COMPLEX_PARTNERSHIP
}

enum class TarneebSystem(val family: GameFamily = GameFamily.TARNEEB) {
    CLASSIC, SYRIAN_41, EGYPTIAN, FOUR_HUNDRED, CUSTOM
}

/** One row in the players registry. Engines address players by seat index 0..3. */
@kotlinx.serialization.Serializable
data class SeatAssignment(
    /** Seats in table order. Index is the seat number used by the engines. */
    val seats: List<String>,
    /** Team of each seat for partnership games: seats 0+2 vs 1+3 by default. */
    val teamOfSeat: List<Int> = listOf(0, 1, 0, 1),
) {
    init {
        require(seats.size == 4) { "Exactly four seats are required" }
        require(teamOfSeat.size == 4) { "teamOfSeat must cover all four seats" }
        require(seats.all { it.isNotBlank() }) { "Seat names must not be blank" }
    }

    val isPartnership: Boolean get() = teamOfSeat.toSet().size == 2

    fun teamSeats(team: Int): List<Int> = teamOfSeat.indices.filter { teamOfSeat[it] == team }
}

/** Lifecycle of a session. */
enum class SessionStatus { ACTIVE, COMPLETED, ARCHIVED }

/** What a single recorded entry changed; used for the audit log and undo/redo. */
data class ScoreDelta(val perSeat: List<Int>) {
    init { require(perSeat.size == 4) }
    fun forTeam(teamOfSeat: List<Int>, team: Int): Int =
        perSeat.filterIndexed { i, _ -> teamOfSeat[i] == team }.sum()
}
