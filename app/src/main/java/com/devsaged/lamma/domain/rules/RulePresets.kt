package com.devsaged.lamma.domain.rules

import com.devsaged.lamma.domain.tarneeb.QualifiedTieBreak
import com.devsaged.lamma.domain.tarneeb.TarneebRules
import com.devsaged.lamma.domain.tarneeb.TrumpMode
import com.devsaged.lamma.domain.trix.TrixRules

/**
 * Preset rule sets. Every numeric value is editable per session (house rules) and through
 * custom rule systems; presets are starting points, not locked choices.
 *
 * Values marked PENDING DECISION are exactly the disputed points reported for the owner's
 * decision; the engine never hardcodes them - they live here as data only.
 */
object RulePresets {

    fun trixNormal() = TrixRules()
    fun trixComplex() = TrixRules(complexEnabled = true)
    fun trixPartnership() = TrixRules(partnership = true)
    fun trixComplexPartnership() = TrixRules(complexEnabled = true, partnership = true)

    /** Classic team-bidding Tarneeb (diwaniye reference). */
    fun tarneebClassic() = TarneebRules(
        systemName = "CLASSIC",
        individualBidding = false,
        passAllowed = true,
        minBid = 7,
        trumpMode = TrumpMode.BIDDER_CHOOSES,
        targetScore = 41,
        bidValueTable = (7..13).associateWith { it },
        kabootValue = 16,
        kabootWhenBid13 = 26,
        madeScoresActualTricks = true,
        defendersScoreTricksWhenBroken = true,
        thirteenRequiresBiddingReached10 = true,
    )

    /**
     * Syrian 41. PENDING DECISION: two documented variants exist -
     * (i) hearts always trump, bids 2-13, min total 11, values x2 from 5, x3 from 9;
     * (ii) trump by exposed card, no bid 6, min total 12, values x2 from 7 (max 26).
     * This preset ships neither as "the" default; session setup asks which table rules apply.
     * The values below are variant (i) and are replaced by the owner's pick.
     */
    fun tarneebSyrian41() = TarneebRules(
        systemName = "SYRIAN_41",
        individualBidding = true,
        passAllowed = false,
        minBid = 2,
        forbiddenBids = emptySet(), // variant (ii) uses setOf(6)
        minTotalBids = 11,          // variant (ii) uses 12
        trumpMode = TrumpMode.ALWAYS_HEARTS, // variant (ii) uses EXPOSED_CARD
        targetScore = 41,
        bidValueTable = buildMap {           // variant (ii): x2 from 7 up to 26
            for (b in 2..13) put(b, if (b <= 4) b else if (b <= 8) b * 2 else b * 3)
        },
        kabootValue = 16,
        kabootWhenBid13 = 26,
        madeScoresActualTricks = false,
        partnerMustBePositiveToWin = true,
        qualifiedTieBreak = QualifiedTieBreak.LEADER_ONLY,
    )

    /**
     * Syrian 41, exposed-card variant (dananeer): trump from the dealer's revealed card,
     * bid 6 forbidden, min bid total 12, values x2 from 7 up to 26.
     * Kept as a separate system from the hearts-always variant - the player picks
     * the table's rules before the session; neither is treated as the default.
     */
    fun tarneebSyrian41Exposed() = tarneebSyrian41().copy(
        systemName = "SYRIAN_41_EXPOSED",
        trumpMode = TrumpMode.EXPOSED_CARD,
        qualifiedTieBreak = QualifiedTieBreak.LEADER_THEN_TEAM,
        forbiddenBids = setOf(6),
        minTotalBids = 12,
        bidValueTable = buildMap {
            for (b in listOf(2, 3, 4, 5, 7, 8, 9, 10, 11, 12, 13)) put(b, if (b <= 5) b else b * 2)
        },
    )

    /** Egyptian Tarneeb (Masrawy): bid number+suit or Sun, double x2 / redouble x4. */
    fun tarneebEgyptian() = TarneebRules(
        systemName = "EGYPTIAN",
        individualBidding = false,
        passAllowed = true,
        minBid = 7,
        trumpMode = TrumpMode.BID_INCLUDES_SUIT_OR_SUN,
        targetScore = 31,
        bidValueTable = (7..13).associateWith { it },
        kabootValue = 16,
        kabootWhenBid13 = 26,
        madeScoresActualTricks = true,
        defendersScoreTricksWhenBroken = true,
        doubleRedoubleEnabled = true,
        outOfCallEnabled = true,
        dakakRuleEnabled = false,
        tieEndsTeamGame = true,
        failedBid13UsesKabootValue = true,
    )

    /** 400 (Lebanese family): individual bids, hearts always trump, 13 decides the game. */
    fun tarneeb400() = TarneebRules(
        systemName = "FOUR_HUNDRED",
        individualBidding = true,
        passAllowed = false,
        minBid = 2,
        minTotalBids = 11,
        trumpMode = TrumpMode.ALWAYS_HEARTS,
        targetScore = 41,
        bidValueTable = buildMap {
            for (b in 2..13) put(b, if (b <= 4) b else if (b <= 8) b * 2 else b * 3)
        },
        kabootValue = 16,
        kabootWhenBid13 = 26,
        madeScoresActualTricks = false,
        partnerMustBePositiveToWin = true,
        bid13DecidesGame = true,
        onlyOneBidder13 = true,
    )
}
