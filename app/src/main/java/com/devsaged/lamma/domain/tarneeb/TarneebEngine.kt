package com.devsaged.lamma.domain.tarneeb

import com.devsaged.lamma.domain.model.ScoreDelta
import com.devsaged.lamma.domain.validation.ValidationResult
import com.devsaged.lamma.domain.validation.ValidationIssue
import com.devsaged.lamma.domain.validation.issue

/**
 * Independent Tarneeb scoring engine. Pure functions, no Android dependencies.
 * Covers team auctions (classic, Egyptian with double/redouble) and individual-bid
 * systems (41 family, 400) through one parameterized rule set. Systems are never mixed.
 */
object TarneebEngine {

    fun validate(rules: TarneebRules, entry: TarneebRoundEntry): ValidationResult {
        val issues = mutableListOf<ValidationIssue>()

        if (entry.outOfCallSeats.isNotEmpty() && (!rules.outOfCallEnabled ||
                entry.outOfCallSeats.any { it !in 0..3 } || entry.teamBid?.bidderSeat in entry.outOfCallSeats ||
                entry.auction.any { it.seat in entry.outOfCallSeats })) issues += issue(
            "OUT_OF_CALL_CONFLICT", "المزايدة تشمل لاعبًا خارج الطلب", "An out-of-call player appears in the auction",
            "راجع اللاعبين خارج الطلب وسجل المزايدة", "Check out-of-call seats and the auction history")

        if (entry.redeal) {
            val bids = entry.bids
            val min = rules.minTotalBids
            val valid = rules.individualBidding && min != null && bids != null && bids.size == 4 &&
                bids.all(rules::isBiddable) && bids.sum() < min && entry.tricks == listOf(0, 0, 0, 0) && entry.teamBid == null
            return if (valid) ValidationResult.OK else ValidationResult.of(issue(
                "REDEAL_INVALID", "الطلبات لا تثبت إعادة التوزيع", "The bids do not justify a redeal",
                "أدخل الطلبات الأربعة قبل إعادة التوزيع", "Enter all four bids before recording the redeal"))
        }
        if (rules.trumpMode == TrumpMode.EXPOSED_CARD && entry.recordedTrump == null) issues += issue(
            "EXPOSED_TRUMP_MISSING", "الحكم من الورقة المكشوفة غير مسجّل", "Trump from the exposed card is not recorded",
            "سجّل الحكم الذي حدّدته الطاولة", "Record the suit determined at the table")

        if (entry.tricks.size != 4) {
            issues += issue("TRICKS_COUNT", "اللمّات يجب أن تكون لأربعة لاعبين",
                "Tricks must cover four players", "أكمل النتائج الأربع", "Complete all four results")
        } else {
            if (entry.tricks.any { it < 0 || it > 13 }) issues += issue("TRICKS_RANGE",
                "قيم اللمّات يجب أن تكون بين 0 و13", "Trick values must be between 0 and 13",
                "صحّح القيم", "Fix the values")
            if (entry.tricks.sum() != 13) issues += issue("TRICKS_SUM",
                "مجموع اللمّات يجب أن يساوي 13 وليس ${entry.tricks.sum()}",
                "Tricks must sum to 13, not ${entry.tricks.sum()}",
                "راجع توزيع اللمّات", "Check how the tricks are split")
        }

        if (rules.individualBidding) {
            val bids = entry.bids
            if (bids == null || bids.size != 4) {
                issues += issue("BIDS_MISSING", "طلبات اللاعبين الأربعة غير مكتملة",
                    "The four players' bids are incomplete", "أدخل طلب كل لاعب", "Enter every player's bid")
            } else {
                bids.forEachIndexed { seat, bid ->
                    if (!rules.isBiddable(bid)) issues += issue("BID_INVALID",
                        "الطلب $bid غير مسموح في هذا النظام",
                        "Bid $bid is not allowed in this system",
                        "اختر طلبًا من السلّم المعتمد", "Pick a bid from the allowed ladder")
                }
                rules.minTotalBids?.let { min ->
                    if (bids.sum() < min) issues += issue("BIDS_TOTAL_LOW",
                        "مجموع الطلبات ${bids.sum()} أقل من $min: هذه الجولة إعادة توزيع",
                        "Bid total ${bids.sum()} is below $min: this round is a redeal",
                        "سجّلها كإعادة توزيع", "Record it as a redeal")
                }
                if (rules.onlyOneBidder13 && bids.count { it == 13 } > 1) issues += issue("BID13_DUP",
                    "لاعب واحد فقط يمكنه طلب 13", "Only one player may bid 13",
                    "صحّح الطلبات", "Fix the bids")
            }
        } else {
            val tb = entry.teamBid
            if (tb == null) {
                issues += issue("BID_MISSING", "الطلب الفائز غير مدخل",
                    "The winning bid is missing", "أدخل الطلب والحكم", "Enter the bid and trump")
            } else {
                if (!rules.isBiddable(tb.bid)) issues += issue("BID_INVALID",
                    "الطلب ${tb.bid} غير مسموح في هذا النظام",
                    "Bid ${tb.bid} is not allowed in this system",
                    "اختر طلبًا صالحًا", "Pick a valid bid")
                if (tb.bid == 13 && rules.thirteenRequiresBiddingReached10 && !tb.auctionReachedTen) issues += issue(
                    "BID13_NEEDS_TEN", "طلب ١٣ يتطلب وصول المزايدة إلى ١٠ أولًا", "A bid of 13 requires the auction to have reached 10 first",
                    "أكّد وصول المزايدة إلى ١٠ أو صحّح الطلب", "Confirm that the auction reached 10 or correct the bid")
                if (tb.sun && (tb.trumpSuit != null || rules.trumpMode != TrumpMode.BID_INCLUDES_SUIT_OR_SUN)) issues += issue(
                    "SUN_CONFLICT", "الصن لا يجتمع مع حكم", "No-trump cannot name a trump suit",
                    "صحّح اختيار الحكم", "Correct the trump selection")
                issues += Auction.validate(rules, entry.auction, tb).issues
                if (tb.bidderSeat !in 0..3) issues += issue("SEAT_RANGE", "رقم مقعد غير صالح",
                    "Invalid seat number", "اختر لاعبًا من الأربعة", "Pick one of the four players")
                when (rules.trumpMode) {
                    TrumpMode.BIDDER_CHOOSES -> if (tb.trumpSuit == null) issues += issue("TRUMP_MISSING",
                        "لم يُختر الطرنيب", "Trump not selected", "حدّد نوع الطرنيب", "Name the trump suit")
                    TrumpMode.BID_INCLUDES_SUIT_OR_SUN ->
                        if (tb.trumpSuit == null && !tb.sun) issues += issue("TRUMP_MISSING",
                            "الطلب يجب أن يسمّي الحكم أو الصن", "A bid must name a suit or Sun",
                            "حدّد الحكم أو الصن", "Name the suit or Sun")
                    else -> Unit // trump fixed by the system
                }
                if (tb.multiplier !in setOf(1, 2, 4)) issues += issue("MULT_INVALID",
                    "المضاعِف يجب أن يكون 1 أو 2 أو 4", "Multiplier must be 1, 2 or 4",
                    "صحّح الدبل", "Fix the double")
                if (tb.multiplier != 1 && !rules.doubleRedoubleEnabled) issues += issue("MULT_DISABLED",
                    "الدبل غير مدعوم في هذا النظام", "Doubling is not supported in this system",
                    "احذف المضاعِف", "Remove the multiplier")
            }
        }
        return ValidationResult(issues)
    }

    /** Score a round. Call only after [validate] passes. Returns per-seat deltas. */
    fun score(rules: TarneebRules, entry: TarneebRoundEntry): ScoreDelta {
        if (entry.redeal) return ScoreDelta(listOf(0, 0, 0, 0))
        return if (rules.individualBidding) scoreIndividual(rules, entry)
        else scoreTeam(rules, entry)
    }

    private fun scoreIndividual(rules: TarneebRules, entry: TarneebRoundEntry): ScoreDelta {
        val bids = requireNotNull(entry.bids)
        val delta = IntArray(4)
        for (seat in 0..3) {
            val bid = bids[seat]
            val made = entry.tricks[seat] >= bid
            val value = rules.bidValue(bid)
            delta[seat] = if (made) value else -value
        }
        return ScoreDelta(delta.toList())
    }

    private fun scoreTeam(rules: TarneebRules, entry: TarneebRoundEntry): ScoreDelta {
        val tb = requireNotNull(entry.teamBid)
        val bidderTeam = tb.team
        val defenderTeam = 1 - bidderTeam
        val bidderTricks = entry.teamTricks(bidderTeam)
        val defenderTricks = entry.teamTricks(defenderTeam)
        val made = bidderTricks >= tb.bid

        var bidderScore: Int
        var defenderScore = 0
        if (made) {
            bidderScore = when {
                bidderTricks == 13 && tb.bid == 13 -> rules.kabootWhenBid13
                bidderTricks == 13 -> rules.kabootValue
                rules.madeScoresActualTricks -> bidderTricks
                else -> rules.bidValue(tb.bid)
            }
        } else {
            bidderScore = -(if (tb.bid == 13 && rules.failedBid13UsesKabootValue) rules.kabootValue else rules.bidValue(tb.bid))
            if (rules.defendersScoreTricksWhenBroken) {
                defenderScore = if (defenderTricks == 13) rules.kabootValue else defenderTricks
            }
        }
        bidderScore *= tb.multiplier

        val delta = IntArray(4)
        for (seat in 0..3) {
            delta[seat] = if (seat % 2 == bidderTeam) bidderScore else defenderScore
        }
        return ScoreDelta(delta.toList())
    }

    /**
     * Did the game end, and who won? Returns team 0/1, or null if play continues.
     * [totals] are running per-seat totals after the round.
     */
    fun isTerminalDraw(rules: TarneebRules, totals: List<Int>): Boolean =
        !rules.individualBidding && rules.tieEndsTeamGame && totals[0] == totals[1] && totals[0] >= rules.targetScore

    fun winner(rules: TarneebRules, entry: TarneebRoundEntry, totals: List<Int>): Int? {
        // 400 rule: a bid of 13 decides the whole game at the end of its round.
        if (rules.bid13DecidesGame && !entry.redeal) {
            val bids = entry.bids
            val bidder13 = bids?.indexOfFirst { it == 13 } ?: -1
            if (bidder13 >= 0) {
                return if (entry.tricks[bidder13] == 13) bidder13 % 2 else (bidder13 + 1) % 2
            }
        }
        fun compare(a: Int, b: Int): Int? = when {
            a > b -> 0
            b > a -> 1
            else -> null
        }
        // Team variants mirror the team's score into both seats for display.
        // Adding the two seats would incorrectly double the real team score.
        if (!rules.individualBidding) {
            val a = totals[0]
            val b = totals[1]
            return if (maxOf(a, b) >= rules.targetScore) compare(a, b) else null
        }
        val teamTotals = intArrayOf(totals[0] + totals[2], totals[1] + totals[3])
        val lead0 = maxOf(totals[0], totals[2])
        val lead1 = maxOf(totals[1], totals[3])
        return if (rules.partnerMustBePositiveToWin) {
            val q0 = (totals[0] >= rules.targetScore && totals[2] > 0) ||
                     (totals[2] >= rules.targetScore && totals[0] > 0)
            val q1 = (totals[1] >= rules.targetScore && totals[3] > 0) ||
                     (totals[3] >= rules.targetScore && totals[1] > 0)
            when {
                q0 && q1 -> when (rules.qualifiedTieBreak) {
                    QualifiedTieBreak.TEAM_TOTAL -> compare(teamTotals[0], teamTotals[1])
                    QualifiedTieBreak.LEADER_ONLY -> compare(lead0, lead1)
                    QualifiedTieBreak.LEADER_THEN_TEAM -> compare(lead0, lead1)
                        ?: compare(teamTotals[0], teamTotals[1])
                }
                q0 -> 0
                q1 -> 1
                else -> null
            }
        } else {
            val r0 = teamTotals[0] >= rules.targetScore
            val r1 = teamTotals[1] >= rules.targetScore
            when {
                r0 && r1 -> if (teamTotals[0] > teamTotals[1]) 0 else if (teamTotals[1] > teamTotals[0]) 1 else null
                r0 -> 0
                r1 -> 1
                else -> null
            }
        }
    }
}
