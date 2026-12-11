package com.devsaged.lamma.domain.tarneeb

enum class QualifiedTieBreak { TEAM_TOTAL, LEADER_ONLY, LEADER_THEN_TEAM }

enum class Suit { CLUBS, DIAMONDS, HEARTS, SPADES }

/** How the trump is decided in a Tarneeb system. */
enum class TrumpMode {
    /** Winner of the auction names the trump (classic). */
    BIDDER_CHOOSES,
    /** Hearts are always trump (41 family, 400). */
    ALWAYS_HEARTS,
    /** Trump comes from a revealed card's paired suit (documented Syrian variant). */
    EXPOSED_CARD,
    /** Each bid names its suit or Sun (no trump); suits are ranked in the auction (Egyptian). */
    BID_INCLUDES_SUIT_OR_SUN,
}

/**
 * Complete rule set for one Tarneeb system. All values are data; every system
 * (classic, Syrian 41, Egyptian, 400, custom) is an instance of this.
 */
@kotlinx.serialization.Serializable
data class TarneebRules(
    val systemName: String,
    /** True for individual-bid systems (41, 400); false for team auctions. */
    val individualBidding: Boolean,
    val passAllowed: Boolean,
    val minBid: Int,
    val maxBid: Int = 13,
    /** Bids that cannot be made (e.g. 6 in one documented Syrian variant). */
    val forbiddenBids: Set<Int> = emptySet(),
    /** Minimum sum of the four bids in individual systems; null = no such rule. */
    val minTotalBids: Int? = null,
    val onlyOneBidder13: Boolean = false,
    val trumpMode: TrumpMode,
    val targetScore: Int,
    /** Points value of a made (or failed) bid. */
    val bidValueTable: Map<Int, Int>,
    val kabootValue: Int = 16,
    val kabootWhenBid13: Int = 26,
    /** Team systems: a made contract scores the actual tricks taken. */
    val madeScoresActualTricks: Boolean,
    /** Team systems: defenders score their tricks when the contract breaks. */
    val defendersScoreTricksWhenBroken: Boolean = true,
    val doubleRedoubleEnabled: Boolean = false,
    val outOfCallEnabled: Boolean = false,
    val dakakRuleEnabled: Boolean = false,
    val partnerMustBePositiveToWin: Boolean = false,
    val bid13DecidesGame: Boolean = false,
    val qualifiedTieBreak: QualifiedTieBreak = QualifiedTieBreak.TEAM_TOTAL,
    val tieEndsTeamGame: Boolean = false,
    /** Classic detail: 13 becomes biddable only once the auction reaches 10. */
    val thirteenRequiresBiddingReached10: Boolean = false,
    /** Egyptian: a failed 13 contract costs 16, not 13 (classic costs the bid). */
    val failedBid13UsesKabootValue: Boolean = false,
) {
    init {
        require(minBid in 1..maxBid) { "minBid out of range" }
        require(targetScore > 0) { "targetScore must be positive" }
    }

    fun bidValue(bid: Int): Int = bidValueTable[bid]
        ?: throw IllegalArgumentException("No value for bid $bid in $systemName")

    fun isBiddable(bid: Int): Boolean =
        bid in minBid..maxBid && bid !in forbiddenBids && bidValueTable.containsKey(bid)
}

/** A recorded bid in a team-auction system. */
@kotlinx.serialization.Serializable
data class TeamBid(
    val bidderSeat: Int,
    val bid: Int,
    val trumpSuit: Suit?,
    val sun: Boolean = false,
    /** 1, 2 (double) or 4 (redouble). Egyptian only. */
    val multiplier: Int = 1,
    val auctionReachedTen: Boolean = false,
) {
    val team: Int get() = bidderSeat % 2 // seats 0+2 vs 1+3
}

/** One Tarneeb round as recorded at the table. */
@kotlinx.serialization.Serializable
data class TarneebRoundEntry(
    /** Team systems: the winning bid. Null in individual systems. */
    val teamBid: TeamBid? = null,
    /** Individual systems: bid of each seat (null seat = system not individual). */
    val bids: List<Int>? = null,
    /** Tricks taken per seat; must sum to 13. */
    val tricks: List<Int>,
    /** The round was a redeal (min total bids not met): recorded, not scored. */
    val redeal: Boolean = false,
    val recordedTrump: Suit? = null,
    val auction: List<AuctionCall> = emptyList(),
    val outOfCallSeats: Set<Int> = emptySet(),
) {
    fun teamTricks(team: Int): Int =
        tricks.filterIndexed { i, _ -> i % 2 == team }.sum()
}
