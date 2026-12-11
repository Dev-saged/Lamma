package com.devsaged.lamma.domain.tarneeb

import com.devsaged.lamma.domain.validation.ValidationResult
import com.devsaged.lamma.domain.validation.issue
import kotlinx.serialization.Serializable

@Serializable
enum class AuctionAction { BID, PASS, DOUBLE, REDOUBLE }

@Serializable
data class AuctionCall(val seat: Int, val action: AuctionAction, val value: Int? = null,
                       val trump: Suit? = null, val sun: Boolean = false)

/** Validates the optional captured auction against the final table result, without playing the cards. */
object Auction {
    fun validate(rules: TarneebRules, calls: List<AuctionCall>, finalBid: TeamBid): ValidationResult {
        if (calls.isEmpty()) return ValidationResult.OK
        fun invalid() = ValidationResult.of(issue("AUCTION_CONFLICT", "سجل المزايدة لا يطابق الطلب الفائز",
            "Auction history does not match the winning bid", "راجع الطلبات والتمرير والدبل", "Check bids, passes and doubles"))
        if (rules.individualBidding || calls.size > 65) return invalid()
        val usesSuit = rules.trumpMode == TrumpMode.BID_INCLUDES_SUIT_OR_SUN
        val passed = mutableSetOf<Int>()
        var bid: AuctionCall? = null
        var multiplication = 1
        var reachedTen = false
        fun suitRank(call: AuctionCall) = if (call.sun) 4 else call.trump?.ordinal ?: -1
        for (call in calls) {
            if (call.seat !in 0..3 || call.seat in passed) return invalid()
            val current = bid
            if (multiplication == 4 || (multiplication == 2 && call.action != AuctionAction.REDOUBLE)) return invalid()
            when (call.action) {
                AuctionAction.PASS -> {
                    if (!rules.passAllowed || call.value != null || call.trump != null || call.sun) return invalid()
                    passed += call.seat
                }
                AuctionAction.BID -> {
                    val value = call.value ?: return invalid()
                    if (!rules.isBiddable(value)) return invalid()
                    if (usesSuit && ((call.trump == null) == !call.sun)) return invalid()
                    if (!usesSuit && (call.trump != null || call.sun)) return invalid()
                    if (current != null && (value < current.value!! ||
                        (value == current.value && (!usesSuit || suitRank(call) <= suitRank(current))))) return invalid()
                    if (value == 13 && rules.thirteenRequiresBiddingReached10 && !reachedTen) return invalid()
                    if (value in 10..12) reachedTen = true
                    bid = call
                }
                AuctionAction.DOUBLE -> {
                    if (!rules.doubleRedoubleEnabled || current == null || multiplication != 1 ||
                        call.seat % 2 == current.seat % 2 || call.value != null || call.trump != null || call.sun) return invalid()
                    multiplication = 2
                }
                AuctionAction.REDOUBLE -> {
                    if (!rules.doubleRedoubleEnabled || current?.seat != call.seat || multiplication != 2 ||
                        call.value != null || call.trump != null || call.sun) return invalid()
                    multiplication = 4
                }
            }
        }
        val winning = bid ?: return invalid()
        if (winning.seat != finalBid.bidderSeat || winning.value != finalBid.bid || multiplication != finalBid.multiplier) return invalid()
        if (usesSuit && (winning.trump != finalBid.trumpSuit || winning.sun != finalBid.sun)) return invalid()
        if (rules.thirteenRequiresBiddingReached10 && finalBid.bid == 13 && !reachedTen) return invalid()
        return ValidationResult.OK
    }
}
