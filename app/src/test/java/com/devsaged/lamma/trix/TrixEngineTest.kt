package com.devsaged.lamma.trix

import com.devsaged.lamma.domain.trix.DoubledQueen
import com.devsaged.lamma.domain.trix.KingResult
import com.devsaged.lamma.domain.trix.TrixContract
import com.devsaged.lamma.domain.trix.TrixDealEntry
import com.devsaged.lamma.domain.trix.TrixEngine
import com.devsaged.lamma.domain.trix.TrixGameState
import com.devsaged.lamma.domain.trix.TrixRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrixEngineTest {

    private val rules = TrixRules()
    private fun state(r: TrixRules = rules, owner: Int = 0) = TrixGameState(r, owner)

    @Test fun `king of hearts plain penalty`() {
        val e = TrixDealEntry(setOf(TrixContract.KING_OF_HEARTS), king = KingResult(takerSeat = 2))
        assertTrue(TrixEngine.validate(state(), e).isValid)
        val d = TrixEngine.score(rules, e)
        assertEquals(listOf(0, 0, -75, 0), d.perSeat)
    }

    @Test fun `king doubled taken by other player`() {
        val e = TrixDealEntry(setOf(TrixContract.KING_OF_HEARTS),
            king = KingResult(takerSeat = 3, doubled = true, holderSeat = 1))
        val d = TrixEngine.score(rules, e)
        assertEquals(listOf(0, 75, 0, -150), d.perSeat)
    }

    @Test fun `king doubled holder takes own on another lead`() {
        val e = TrixDealEntry(setOf(TrixContract.KING_OF_HEARTS),
            king = KingResult(takerSeat = 1, doubled = true, holderSeat = 1,
                holderSelfTook = true, holderLedIt = false, leaderSeat = 0))
        assertTrue(TrixEngine.validate(state(), e).isValid)
        val d = TrixEngine.score(rules, e)
        assertEquals(listOf(75, -150, 0, 0), d.perSeat)
    }

    @Test fun `king doubled holder leads and wins it himself`() {
        val e = TrixDealEntry(setOf(TrixContract.KING_OF_HEARTS),
            king = KingResult(takerSeat = 1, doubled = true, holderSeat = 1,
                holderSelfTook = true, holderLedIt = true))
        val d = TrixEngine.score(rules, e)
        assertEquals(listOf(0, -75, 0, 0), d.perSeat)
    }

    @Test fun `dinari must sum to 13 and scores minus 10 each`() {
        val bad = TrixDealEntry(setOf(TrixContract.DINARI), dinari = listOf(4, 4, 4, 0))
        assertFalse(TrixEngine.validate(state(), bad).isValid)
        val good = TrixDealEntry(setOf(TrixContract.DINARI), dinari = listOf(4, 3, 3, 3))
        assertTrue(TrixEngine.validate(state(), good).isValid)
        val d = TrixEngine.score(rules, good)
        assertEquals(listOf(-40, -30, -30, -30), d.perSeat)
    }

    @Test fun `banat plain and doubled queens`() {
        val e = TrixDealEntry(setOf(TrixContract.BANAT),
            queens = listOf(1, 1, 0, 1),
            doubledQueens = listOf(DoubledQueen(holderSeat = 0, takerSeat = 2)))
        assertTrue(TrixEngine.validate(state(), e).isValid)
        val d = TrixEngine.score(rules, e)
        // plain: seats 0,1,3 take -25 each; doubled: taker seat2 -50, holder seat0 +25
        assertEquals(listOf(-25 + 25, -25, -50, -25), d.perSeat)
    }

    @Test fun `banat total must be four including doubled`() {
        val bad = TrixDealEntry(setOf(TrixContract.BANAT), queens = listOf(1, 1, 0, 1))
        assertFalse(TrixEngine.validate(state(), bad).isValid)
    }

    @Test fun `ltoosh sums to 13 at minus 15 per trick`() {
        val e = TrixDealEntry(setOf(TrixContract.LTOOSH), tricks = listOf(6, 3, 2, 2))
        assertTrue(TrixEngine.validate(state(), e).isValid)
        assertEquals(listOf(-90, -45, -30, -30), TrixEngine.score(rules, e).perSeat)
    }

    @Test fun `trix placement scores and order validation`() {
        val bad = TrixDealEntry(setOf(TrixContract.TRIX), trixOrder = listOf(0, 0, 1, 2))
        assertFalse(TrixEngine.validate(state(), bad).isValid)
        val good = TrixDealEntry(setOf(TrixContract.TRIX), trixOrder = listOf(2, 0, 3, 1))
        assertTrue(TrixEngine.validate(state(), good).isValid)
        assertEquals(listOf(150, 50, 200, 100), TrixEngine.score(rules, good).perSeat)
    }

    @Test fun `contract cannot repeat within a kingdom`() {
        val s = state().copy(playedContracts = setOf(TrixContract.DINARI))
        val e = TrixDealEntry(setOf(TrixContract.DINARI), dinari = listOf(4, 3, 3, 3))
        assertFalse(TrixEngine.validate(s, e).isValid)
    }

    @Test fun `complex merge scores both contracts in one deal`() {
        val r = TrixRules(complexEnabled = true)
        val e = TrixDealEntry(setOf(TrixContract.DINARI, TrixContract.LTOOSH),
            dinari = listOf(4, 3, 3, 3), tricks = listOf(6, 3, 2, 2))
        assertTrue(TrixEngine.validate(state(r), e).isValid)
        assertEquals(listOf(-130, -75, -60, -60), TrixEngine.score(r, e).perSeat)
    }

    @Test fun `complex disabled rejects merged deal`() {
        val e = TrixDealEntry(setOf(TrixContract.DINARI, TrixContract.LTOOSH),
            dinari = listOf(4, 3, 3, 3), tricks = listOf(6, 3, 2, 2))
        assertFalse(TrixEngine.validate(state(), e).isValid)
    }

    @Test fun `trix cannot merge in complex`() {
        val r = TrixRules(complexEnabled = true)
        val e = TrixDealEntry(setOf(TrixContract.TRIX, TrixContract.LTOOSH),
            trixOrder = listOf(0, 1, 2, 3), tricks = listOf(6, 3, 2, 2))
        assertFalse(TrixEngine.validate(state(r), e).isValid)
    }

    @Test fun `kingdom rotates after all five contracts and game ends after four`() {
        var s = state()
        val deals = listOf(
            TrixDealEntry(setOf(TrixContract.KING_OF_HEARTS), king = KingResult(0)),
            TrixDealEntry(setOf(TrixContract.DINARI), dinari = listOf(4, 3, 3, 3)),
            TrixDealEntry(setOf(TrixContract.BANAT), queens = listOf(1, 1, 1, 1)),
            TrixDealEntry(setOf(TrixContract.LTOOSH), tricks = listOf(4, 3, 3, 3)),
            TrixDealEntry(setOf(TrixContract.TRIX), trixOrder = listOf(0, 1, 2, 3)),
        )
        repeat(4) { kingdom ->
            assertEquals(kingdom, s.completedKingdoms)
            deals.forEach { d ->
                assertTrue("deal must validate in kingdom $kingdom", TrixEngine.validate(s, d).isValid)
                s = TrixEngine.advance(s, d, TrixEngine.score(rules, d))
            }
        }
        assertTrue(s.isGameOver)
        assertTrue(TrixEngine.tableSumIsZero(s.totals))
    }

    @Test fun `full kingdom with doubling nets to zero`() {
        // Doubling redistributes points inside a contract but keeps each contract's
        // table sum at its nominal total, so a complete kingdom always sums to zero.
        val deals = listOf(
            TrixDealEntry(setOf(TrixContract.KING_OF_HEARTS),
                king = KingResult(takerSeat = 3, doubled = true, holderSeat = 1)),
            TrixDealEntry(setOf(TrixContract.DINARI), dinari = listOf(4, 3, 3, 3)),
            TrixDealEntry(setOf(TrixContract.BANAT), queens = listOf(1, 0, 1, 1),
                doubledQueens = listOf(DoubledQueen(holderSeat = 0, takerSeat = 2))),
            TrixDealEntry(setOf(TrixContract.LTOOSH), tricks = listOf(4, 3, 3, 3)),
            TrixDealEntry(setOf(TrixContract.TRIX), trixOrder = listOf(0, 1, 2, 3)),
        )
        val totals = IntArray(4)
        deals.forEach { e ->
            val d = TrixEngine.score(rules, e)
            d.perSeat.forEachIndexed { i, v -> totals[i] += v }
        }
        assertEquals(0, totals.sum())
    }

    @Test fun `doubled king deal keeps nominal contract total`() {
        val e = TrixDealEntry(setOf(TrixContract.KING_OF_HEARTS),
            king = KingResult(takerSeat = 3, doubled = true, holderSeat = 1))
        assertEquals(-75, TrixEngine.score(rules, e).perSeat.sum())
    }

    @Test fun `partnership winner by summed team scores`() {
        val r = TrixRules(partnership = true)
        val totals = listOf(100, -50, 50, -100) // team0 = 150, team1 = -150
        assertEquals(0, TrixEngine.winningTeam(r, listOf(0, 1, 0, 1), totals))
    }

    @Test fun `partnership worst-loses variant`() {
        val r = TrixRules(partnership = true, partnershipWorstLoses = true)
        val totals = listOf(100, -50, 50, -300) // worst seat 3 is team1 -> team0 wins
        assertEquals(0, TrixEngine.winningTeam(r, listOf(0, 1, 0, 1), totals))
    }

    @Test fun `doubling disabled rejects doubled king`() {
        val r = TrixRules(doublingEnabled = false)
        val e = TrixDealEntry(setOf(TrixContract.KING_OF_HEARTS),
            king = KingResult(takerSeat = 2, doubled = true, holderSeat = 0))
        assertFalse(TrixEngine.validate(state(r), e).isValid)
    }

    @Test fun `full game totals stay zero`() {
        var s = state()
        val deals = listOf(
            TrixDealEntry(setOf(TrixContract.KING_OF_HEARTS), king = KingResult(takerSeat = 2)),
            TrixDealEntry(setOf(TrixContract.DINARI), dinari = listOf(5, 3, 3, 2)),
            TrixDealEntry(setOf(TrixContract.BANAT), queens = listOf(2, 1, 1, 0)),
            TrixDealEntry(setOf(TrixContract.LTOOSH), tricks = listOf(5, 4, 3, 1)),
            TrixDealEntry(setOf(TrixContract.TRIX), trixOrder = listOf(1, 3, 0, 2)),
        )
        repeat(4) {
            deals.forEach { d -> s = TrixEngine.advance(s, d, TrixEngine.score(rules, d)) }
        }
        assertEquals(0, s.totals.sum())
    }
    @Test fun `doubled custom contract keeps nominal score and rejects out of range holder`() {
        val custom = rules.copy(kingPenalty = -60)
        val entry = TrixDealEntry(setOf(TrixContract.KING_OF_HEARTS), king = KingResult(1, true, 0))
        assertTrue(TrixEngine.validate(state(custom), entry).isValid)
        assertEquals(listOf(60, -120, 0, 0), TrixEngine.score(custom, entry).perSeat)
        assertFalse(TrixEngine.validate(state(custom), entry.copy(king = KingResult(1, true, 4))).isValid)
    }
    @Test fun `mid-game setup starts at current kingdom and keeps existing scores`() {
        val mode = rules.copy(firstKingdom = 4, firstKingdomPlayed = setOf(TrixContract.KING_OF_HEARTS,
            TrixContract.DINARI, TrixContract.BANAT, TrixContract.LTOOSH))
        val state = TrixGameState.atOpening(mode, 2, listOf(50, -70, -50, 70))
        assertEquals(setOf(TrixContract.TRIX), state.remainingContracts)
        val last = TrixDealEntry(setOf(TrixContract.TRIX), trixOrder = listOf(2, 0, 3, 1))
        assertTrue(TrixEngine.validate(state, last).isValid)
        val over = TrixEngine.advance(state, last, TrixEngine.score(mode, last))
        assertTrue(over.isGameOver)
        assertEquals(listOf(200, -20, 150, 170), over.totals)
    }
}
