package com.devsaged.lamma.domain.trix

/** The five Trix contracts. */
enum class TrixContract { KING_OF_HEARTS, DINARI, BANAT, LTOOSH, TRIX }

/**
 * Trix scoring rules. All values are data so house rules can override any of them.
 * Disputed regional options (doubling on/off, fixed order, value swaps) are flags here.
 */
@kotlinx.serialization.Serializable
data class TrixRules(
    val kingPenalty: Int = -75,
    val dinariPerCard: Int = -10,
    val banatPerQueen: Int = -25,
    val ltooshPerTrick: Int = -15,
    val trixPlacement: List<Int> = listOf(200, 150, 100, 50),
    /** Doubling (tadbil) on King of Hearts and Queens. Regional option - default ON (Sham tables). */
    val doublingEnabled: Boolean = true,
    /** Complex mode: several of the first four contracts may be merged into one deal. */
    val complexEnabled: Boolean = false,
    /** Partnership: seats 0+2 vs 1+3, scores summed per team. */
    val partnership: Boolean = false,
    /** Partnership variant: the team of the worst individual score loses. Off by default. */
    val partnershipWorstLoses: Boolean = false,
    /** Fixed contract order per kingdom (regional option, e.g. Jordan). Null = dealer chooses. */
    val fixedContractOrder: List<TrixContract>? = null,
    val firstKingdom: Int = 1,
    val firstKingdomPlayed: Set<TrixContract> = emptySet(),
) {
    init {
        require(listOf(kingPenalty, dinariPerCard, banatPerQueen, ltooshPerTrick).all { it in -999..-1 })
        require(firstKingdom in 1..4 && firstKingdomPlayed.size < 5)
        require(fixedContractOrder == null || fixedContractOrder.size == 5 && fixedContractOrder.toSet().size == 5)
        require(fixedContractOrder == null || firstKingdomPlayed == fixedContractOrder.take(firstKingdomPlayed.size).toSet())
        require(trixPlacement.all { it in 0..999 } && trixPlacement.zipWithNext().all { (a, b) -> a > b })
        require(trixPlacement.size == 4) { "Trix placement scores must cover four places" }
    }

    val dinariTotal: Int get() = dinariPerCard * 13
    val banatTotal: Int get() = banatPerQueen * 4
    val ltooshTotal: Int get() = ltooshPerTrick * 13
}

/** Doubling details for the King of Hearts. */
@kotlinx.serialization.Serializable
data class KingResult(
    val takerSeat: Int,
    val doubled: Boolean = false,
    val holderSeat: Int? = null,
    /** True when the holder won the trick containing his own doubled king. */
    val holderSelfTook: Boolean = false,
    /** True when the holder led the king himself into that trick. */
    val holderLedIt: Boolean = false,
    /** Seat that led the trick the doubled king was taken in (needed for the +75 bonus). */
    val leaderSeat: Int? = null,
)

/** One doubled queen: scored separately from the plain queen counts. */
@kotlinx.serialization.Serializable
data class DoubledQueen(
    val holderSeat: Int,
    val takerSeat: Int,
    val holderSelfTook: Boolean = false,
    val holderLedIt: Boolean = false,
    val leaderSeat: Int? = null,
)

/**
 * One Trix deal. In complex mode [contracts] holds 1-4 merged trick contracts;
 * TRIX is always played alone. Only the fields of the contracts being played are set.
 */
@kotlinx.serialization.Serializable
data class TrixDealEntry(
    val contracts: Set<TrixContract>,
    val king: KingResult? = null,
    /** Diamonds taken per seat; must sum to 13. */
    val dinari: List<Int>? = null,
    /** Plain (non-doubled) queens taken per seat; plus [doubledQueens] must sum to 4. */
    val queens: List<Int>? = null,
    val doubledQueens: List<DoubledQueen> = emptyList(),
    /** Tricks taken per seat; must sum to 13. */
    val tricks: List<Int>? = null,
    /** Finish order (seat numbers, first finisher first); a permutation of 0..3. */
    val trixOrder: List<Int>? = null,
)

/** Running state of a whole Trix game (four kingdoms). */
data class TrixGameState(
    val rules: TrixRules,
    val kingdomOwnerSeat: Int,
    /** Contracts already played in the current kingdom. */
    val playedContracts: Set<TrixContract> = emptySet(),
    /** Deals played per completed kingdom, in order. */
    val completedKingdoms: Int = 0,
    val totals: List<Int> = listOf(0, 0, 0, 0),
) {
    companion object {
        fun atOpening(rules: TrixRules, ownerSeat: Int, totals: List<Int> = listOf(0, 0, 0, 0)) =
            TrixGameState(rules, ownerSeat, rules.firstKingdomPlayed, rules.firstKingdom - 1, totals)
    }

    val remainingContracts: Set<TrixContract>
        get() = TrixContract.entries.toSet() - playedContracts

    val isGameOver: Boolean get() = completedKingdoms >= 4

    /** Next kingdom owner: kingdom passes to the player on the owner's right. */
    fun nextKingdomOwner(): Int = (kingdomOwnerSeat + 1) % 4
}
