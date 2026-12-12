package com.devsaged.lamma.tarneeb

import com.devsaged.lamma.domain.rules.RulePresets
import com.devsaged.lamma.domain.tarneeb.Suit
import com.devsaged.lamma.domain.tarneeb.TarneebEngine
import com.devsaged.lamma.domain.tarneeb.TarneebRoundEntry
import com.devsaged.lamma.domain.tarneeb.TeamBid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TarneebEngineTest {

    // ---------- Classic ----------
    private val classic = RulePresets.tarneebClassic()

    @Test fun `classic made contract scores actual tricks, defenders zero`() {
        val e = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 9, trumpSuit = Suit.HEARTS),
            tricks = listOf(5, 1, 5, 2)) // bidder team (0,2) = 10 >= 9
        assertTrue(TarneebEngine.validate(classic, e).isValid)
        val d = TarneebEngine.score(classic, e)
        assertEquals(listOf(10, 0, 10, 0), d.perSeat)
    }

    @Test fun `classic broken contract loses bid, defenders score tricks`() {
        val e = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 1, bid = 9, trumpSuit = Suit.SPADES),
            tricks = listOf(3, 4, 2, 4)) // team1 = 8 < 9
        val d = TarneebEngine.score(classic, e)
        assertEquals(listOf(5, -9, 5, -9), d.perSeat)
    }

    @Test fun `classic kaboot scores 16 without bidding 13`() {
        val e = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 8, trumpSuit = Suit.CLUBS),
            tricks = listOf(7, 0, 6, 0))
        assertEquals(16, TarneebEngine.score(classic, e).perSeat[0])
    }

    @Test fun `classic kaboot with bid 13 scores 26`() {
        val e = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 13, trumpSuit = Suit.HEARTS),
            tricks = listOf(7, 0, 6, 0))
        assertEquals(26, TarneebEngine.score(classic, e).perSeat[0])
    }

    @Test fun `classic failed 13 costs the bid value 13`() {
        val e = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 13, trumpSuit = Suit.HEARTS),
            tricks = listOf(6, 0, 6, 1))
        assertEquals(-13, TarneebEngine.score(classic, e).perSeat[0])
        assertEquals(1, TarneebEngine.score(classic, e).perSeat[1])
    }

    @Test fun `classic tricks must sum to 13`() {
        val e = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 8, trumpSuit = Suit.HEARTS),
            tricks = listOf(5, 3, 3, 3))
        assertFalse(TarneebEngine.validate(classic, e).isValid)
    }

    @Test fun `classic trump required`() {
        val e = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 8, trumpSuit = null),
            tricks = listOf(5, 2, 4, 2))
        assertFalse(TarneebEngine.validate(classic, e).isValid)
    }

    @Test fun `classic win at target with higher total`() {
        val made = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 7, trumpSuit = Suit.HEARTS),
            tricks = listOf(5, 2, 5, 1))
        assertEquals(0, TarneebEngine.winner(classic, made, listOf(42, 10, 42, 10)))
        assertNull(TarneebEngine.winner(classic, made, listOf(21, 10, 21, 10)))
    }

    // ---------- Egyptian ----------
    private val egyptian = RulePresets.tarneebEgyptian()

    @Test fun `egyptian double multiplies bidder score both ways`() {
        val made = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 9, trumpSuit = Suit.HEARTS, multiplier = 2),
            tricks = listOf(5, 1, 5, 2)) // 10 tricks made -> 10*2
        assertEquals(20, TarneebEngine.score(egyptian, made).perSeat[0])
        val broken = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 9, trumpSuit = Suit.HEARTS, multiplier = 2),
            tricks = listOf(3, 3, 2, 5)) // team0 = 5 < 9 -> -9*2, defenders 8
        val d = TarneebEngine.score(egyptian, broken)
        assertEquals(-18, d.perSeat[0])
        assertEquals(8, d.perSeat[1])
    }

    @Test fun `egyptian redouble kaboot bid 13 scores 104`() {
        val e = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 2, bid = 13, trumpSuit = null, sun = true, multiplier = 4),
            tricks = listOf(6, 0, 7, 0))
        assertEquals(104, TarneebEngine.score(egyptian, e).perSeat[2])
    }

    @Test fun `egyptian failed bid 13 costs 16 times multiplier`() {
        val e = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 13, trumpSuit = Suit.HEARTS, multiplier = 2),
            tricks = listOf(6, 0, 6, 1))
        assertEquals(-32, TarneebEngine.score(egyptian, e).perSeat[0])
    }

    @Test fun `egyptian bid must name suit or sun`() {
        val e = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 8, trumpSuit = null, sun = false),
            tricks = listOf(5, 2, 4, 2))
        assertFalse(TarneebEngine.validate(egyptian, e).isValid)
    }

    @Test fun `egyptian multiplier rejected in classic`() {
        val e = TarneebRoundEntry(
            teamBid = TeamBid(bidderSeat = 0, bid = 8, trumpSuit = Suit.HEARTS, multiplier = 2),
            tricks = listOf(5, 2, 4, 2))
        assertFalse(TarneebEngine.validate(classic, e).isValid)
    }

    // ---------- 41 (individual) ----------
    private val sy41 = RulePresets.tarneebSyrian41()

    @Test fun `41 individual scoring doubles from five and triples from nine`() {
        val e = TarneebRoundEntry(bids = listOf(5, 9, 2, 3), tricks = listOf(5, 8, 0, 0))
        assertTrue(TarneebEngine.validate(sy41, e).isValid)
        val d = TarneebEngine.score(sy41, e)
        // seat0 made 5 -> +10; seat1 9 bid but 8 tricks -> -27; seat2 bid2 0 -> -2; seat3 bid3 0 -> -3
        assertEquals(listOf(10, -27, -2, -3), d.perSeat)
    }

    @Test fun `41 overtricks add nothing`() {
        val e = TarneebRoundEntry(bids = listOf(2, 3, 4, 2), tricks = listOf(6, 3, 4, 0))
        val d = TarneebEngine.score(sy41, e)
        assertEquals(2, d.perSeat[0]) // made 2 with 6 tricks: still +2
    }

    @Test fun `41 min total bids forces redeal`() {
        val e = TarneebRoundEntry(bids = listOf(2, 2, 2, 2), tricks = listOf(4, 3, 3, 3))
        assertFalse(TarneebEngine.validate(sy41, e).isValid) // sum 8 < 11
        val redeal = e.copy(tricks = listOf(0, 0, 0, 0), redeal = true)
        assertTrue(TarneebEngine.validate(sy41, redeal).isValid)
        assertEquals(listOf(0, 0, 0, 0), TarneebEngine.score(sy41, redeal).perSeat)
    }

    @Test fun `41 win needs partner above zero`() {
        val e = TarneebRoundEntry(bids = listOf(2, 3, 4, 2), tricks = listOf(6, 3, 4, 0))
        // seat0 at 41, partner seat2 at 0 -> not won
        assertNull(TarneebEngine.winner(sy41, e, listOf(41, 0, 0, 10)))
        // partner above zero -> team0 wins
        assertEquals(0, TarneebEngine.winner(sy41, e, listOf(41, 0, 1, 10)))
        // Both qualify: higher individual leader wins in the hearts variant.
        assertEquals(1, TarneebEngine.winner(sy41, e, listOf(41, 45, 1, 5)))
    }

    // ---------- 400 ----------
    private val fh = RulePresets.tarneeb400()

    @Test fun `400 bid 13 decides the game`() {
        val win = TarneebRoundEntry(bids = listOf(13, 2, 2, 2), tricks = listOf(13, 0, 0, 0))
        assertEquals(0, TarneebEngine.winner(fh, win, listOf(0, 0, 0, 0)))
        val lose = TarneebRoundEntry(bids = listOf(13, 2, 2, 2), tricks = listOf(12, 1, 0, 0))
        assertEquals(1, TarneebEngine.winner(fh, lose, listOf(0, 0, 0, 0)))
    }

    @Test fun `400 only one bidder may call 13`() {
        val e = TarneebRoundEntry(bids = listOf(13, 13, 2, 2), tricks = listOf(7, 6, 0, 0))
        assertFalse(TarneebEngine.validate(fh, e).isValid)
    }

    @Test fun `400 value table 9 to 12 is triple`() {
        assertEquals(27, fh.bidValue(9))
        assertEquals(36, fh.bidValue(12))
        assertEquals(10, fh.bidValue(5))
    }

    @Test fun `systems never share value tables`() {
        assertEquals(7, classic.bidValue(7))
        assertEquals(14, sy41.bidValue(7))
    }

    // ---------- Syrian 41 exposed-card variant ----------
    private val sy41x = RulePresets.tarneebSyrian41Exposed()

    @Test fun `exposed variant forbids bid 6 and doubles from 7`() {
        assertTrue(!sy41x.isBiddable(6))
        assertEquals(14, sy41x.bidValue(7))
        assertEquals(26, sy41x.bidValue(13))
        assertEquals(5, sy41x.bidValue(5))
    }

    @Test fun `exposed variant requires total 12`() {
        val e = TarneebRoundEntry(bids = listOf(2, 3, 3, 3), tricks = listOf(4, 3, 3, 3))
        assertFalse(TarneebEngine.validate(sy41x, e).isValid) // sum 11 < 12
        val ok = TarneebRoundEntry(bids = listOf(3, 3, 3, 3), tricks = listOf(4, 3, 3, 3), recordedTrump = Suit.SPADES)
        assertTrue(TarneebEngine.validate(sy41x, ok).isValid)
    }

    @Test fun `two syrian presets are independent systems`() {
        assertTrue(sy41.isBiddable(6))
        assertTrue(!sy41x.isBiddable(6))
        assertEquals(14, sy41.bidValue(7))
        assertEquals(14, sy41x.bidValue(7))
    }
    @Test fun `41 sources disagree on how tied individual leaders are resolved`() {
        val e = TarneebRoundEntry(bids = listOf(3, 3, 3, 3), tricks = listOf(4, 3, 3, 3))
        val totals = listOf(41, 41, 8, 2)
        assertNull(TarneebEngine.winner(sy41, e, totals))
        assertEquals(0, TarneebEngine.winner(sy41x, e, totals))
        assertNull(TarneebEngine.winner(fh, e, listOf(41, 42, 8, 7)))
    }
    @Test fun `classic thirteen requires recorded bidding threshold and rejects contradictory sun`() {
        val bid = TeamBid(0, 13, Suit.HEARTS)
        val round = TarneebRoundEntry(teamBid = bid, tricks = listOf(6, 0, 7, 0))
        assertFalse(TarneebEngine.validate(classic, round).isValid)
        assertTrue(TarneebEngine.validate(classic, round.copy(teamBid = bid.copy(auctionReachedTen = true))).isValid)
        assertFalse(TarneebEngine.validate(egyptian, round.copy(teamBid = bid.copy(sun = true))).isValid)
    }
    @Test fun `custom bid value is used when a team contract breaks`() {
        val custom = classic.copy(bidValueTable = classic.bidValueTable + (9 to 12))
        val round = TarneebRoundEntry(teamBid = TeamBid(0, 9, Suit.HEARTS), tricks = listOf(4, 3, 4, 2))
        assertEquals(listOf(-12, 5, -12, 5), TarneebEngine.score(custom, round).perSeat)
    }
    @Test fun `Masrawy excludes out-of-call bidders but still counts their team's tricks`() {
        val round = TarneebRoundEntry(teamBid = TeamBid(0, 7, Suit.HEARTS), tricks = listOf(5, 2, 3, 3))
        val valid = round.copy(outOfCallSeats = setOf(2))
        assertTrue(TarneebEngine.validate(egyptian, valid).isValid)
        assertEquals(listOf(8, 0, 8, 0), TarneebEngine.score(egyptian, valid).perSeat)
        assertFalse(TarneebEngine.validate(egyptian, round.copy(outOfCallSeats = setOf(0))).isValid)
        assertFalse(TarneebEngine.validate(classic, valid).isValid)
    }
    @Test fun `Masrawy records a draw only on equal team totals at target`() {
        assertTrue(TarneebEngine.isTerminalDraw(egyptian, listOf(31, 31, 31, 31)))
        assertFalse(TarneebEngine.isTerminalDraw(egyptian, listOf(30, 30, 30, 30)))
        assertFalse(TarneebEngine.isTerminalDraw(classic, listOf(41, 41, 41, 41)))
    }
}
