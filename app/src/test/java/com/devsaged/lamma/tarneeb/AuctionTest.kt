package com.devsaged.lamma.tarneeb

import com.devsaged.lamma.domain.rules.RulePresets
import com.devsaged.lamma.domain.tarneeb.Auction
import com.devsaged.lamma.domain.tarneeb.AuctionAction
import com.devsaged.lamma.domain.tarneeb.AuctionCall
import com.devsaged.lamma.domain.tarneeb.Suit
import com.devsaged.lamma.domain.tarneeb.TeamBid
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuctionTest {
    @Test fun `Masrawy allows stronger suit at equal bid and opposing double`() {
        val rules = RulePresets.tarneebEgyptian()
        val bids = listOf(AuctionCall(0, AuctionAction.BID, 8, Suit.HEARTS),
            AuctionCall(1, AuctionAction.BID, 8, Suit.SPADES),
            AuctionCall(0, AuctionAction.DOUBLE), AuctionCall(1, AuctionAction.REDOUBLE))
        val final = TeamBid(1, 8, Suit.SPADES, multiplier = 4)
        assertTrue(Auction.validate(rules, bids, final).isValid)
        assertFalse(Auction.validate(rules, bids, final.copy(trumpSuit = Suit.HEARTS)).isValid)
        assertFalse(Auction.validate(rules, bids.toMutableList().apply { this[1] = this[1].copy(trump = Suit.DIAMONDS) }, final).isValid)
    }

    @Test fun `classic thirteen needs evidence in its auction history`() {
        val rules = RulePresets.tarneebClassic()
        val high = AuctionCall(1, AuctionAction.BID, 13)
        val final = TeamBid(1, 13, Suit.HEARTS, auctionReachedTen = true)
        assertFalse(Auction.validate(rules, listOf(high), final).isValid)
        assertTrue(Auction.validate(rules, listOf(AuctionCall(0, AuctionAction.BID, 10), high), final).isValid)
    }
}
