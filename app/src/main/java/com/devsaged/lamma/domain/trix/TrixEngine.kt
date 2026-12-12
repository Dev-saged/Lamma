package com.devsaged.lamma.domain.trix

import com.devsaged.lamma.domain.model.ScoreDelta
import com.devsaged.lamma.domain.validation.ValidationResult
import com.devsaged.lamma.domain.validation.issue

/**
 * Independent Trix scoring engine. Pure functions, no Android dependencies.
 * Handles normal, complex, partnership and complex-partnership scoring,
 * including doubling on the King of Hearts and Queens.
 */
object TrixEngine {

    const val KING_DOUBLED_TAKER = -150
    const val KING_DOUBLED_HOLDER_BONUS = 75
    const val QUEEN_DOUBLED_TAKER = -50
    const val QUEEN_DOUBLED_HOLDER_BONUS = 25

    /** Validate a deal entry against the selected rules and current kingdom state. */
    fun validate(state: TrixGameState, entry: TrixDealEntry): ValidationResult {
        val issues = mutableListOf<com.devsaged.lamma.domain.validation.ValidationIssue>()
        val rules = state.rules

        if (state.isGameOver) {
            issues += issue("GAME_OVER", "اللعبة انتهت بالفعل", "The game is already over",
                "ابدأ جلسة جديدة", "Start a new session")
            return ValidationResult(issues)
        }
        if (entry.contracts.isEmpty()) {
            issues += issue("NO_CONTRACT", "لم يُختر أي عقد", "No contract selected",
                "اختر عقدًا واحدًا على الأقل", "Select at least one contract")
        }
        if (entry.contracts.size > 1 && !rules.complexEnabled) {
            issues += issue("COMPLEX_DISABLED", "دمج العقود غير مفعّل في هذا النظام",
                "Merging contracts is not enabled in this system",
                "سجّل كل عقد في جولته الخاصة", "Record each contract in its own deal")
        }
        if (TrixContract.TRIX in entry.contracts && entry.contracts.size > 1) {
            issues += issue("TRIX_MERGED", "عقد تركس لا يُدمج مع غيره",
                "The Trix contract cannot be merged with others",
                "سجّل تركس في جولة مستقلة", "Record Trix in its own deal")
        }
        val repeated = entry.contracts intersect state.playedContracts
        if (repeated.isNotEmpty()) {
            issues += issue("CONTRACT_REPLAYED", "هذا العقد لُعب بالفعل في هذه المملكة",
                "A selected contract was already played in this kingdom",
                "اختر عقدًا لم يُلعب بعد", "Pick a contract not yet played")
        }
        rules.fixedContractOrder?.let { order ->
            val expected = order.firstOrNull { it !in state.playedContracts }
            if (expected != null && entry.contracts.size == 1 && entry.contracts.first() != expected) {
                issues += issue("FIXED_ORDER", "الترتيب الثابت يتطلب عقدًا آخر الآن",
                    "The fixed order requires a different contract now",
                    "العب العقود بالترتيب المتفق عليه", "Play the contracts in the agreed order")
            }
        }

        fun requireSum(values: List<Int>?, expected: Int, code: String, labelAr: String, labelEn: String) {
            when {
                values == null -> issues += issue("${code}_MISSING", "نتائج $labelAr غير مدخلة",
                    "$labelEn results are missing", "أدخل نتيجة كل لاعب", "Enter every player's result")
                values.size != 4 -> issues += issue("${code}_COUNT", "نتائج $labelAr يجب أن تكون لأربعة لاعبين",
                    "$labelEn results must cover four players", "أكمل النتائج الأربع", "Complete all four results")
                values.any { it < 0 } -> issues += issue("${code}_NEGATIVE", "قيم $labelAr لا يمكن أن تكون سالبة",
                    "$labelEn values cannot be negative", "صحّح القيم السالبة", "Fix the negative values")
                values.sum() != expected -> issues += issue("${code}_SUM",
                    "مجموع $labelAr يجب أن يساوي $expected وليس ${values.sum()}",
                    "$labelEn must sum to $expected, not ${values.sum()}",
                    "راجع توزيع $labelAr على اللاعبين", "Check how $labelEn is split between players")
            }
        }

        fun checkDoubledCard(holder: Int?, taker: Int, selfTook: Boolean, selfLed: Boolean, leader: Int?) {
            val valid = holder != null && holder in 0..3 && taker in 0..3 && selfTook == (holder == taker) &&
                (!selfLed || selfTook) && (leader == null || leader in 0..3) &&
                (!selfTook || selfLed || (leader != null && leader != holder))
            if (!valid) issues += issue("DOUBLE_CONFLICT", "تفاصيل التدبيل متعارضة",
                "Doubled card details are inconsistent", "راجع حامل الورقة وآخذها وبادئ اللمّة", "Check holder, taker and trick leader")
        }

        if (TrixContract.KING_OF_HEARTS in entry.contracts) {
            val k = entry.king
            if (k == null) {
                issues += issue("KING_MISSING", "لم يُحدَّد من أخذ شايب الكبة",
                    "The King of Hearts taker is not set", "حدّد من أخذ الشايب", "Set who took the king")
            } else {
                if (k.takerSeat !in 0..3) issues += issue("SEAT_RANGE", "رقم مقعد غير صالح",
                    "Invalid seat number", "اختر لاعبًا من الأربعة", "Pick one of the four players")
                if (k.doubled) checkDoubledCard(k.holderSeat, k.takerSeat, k.holderSelfTook, k.holderLedIt, k.leaderSeat)
                if (k.doubled && !rules.doublingEnabled) issues += issue("DOUBLE_DISABLED",
                    "التدبيل غير مفعّل في هذا النظام", "Doubling is not enabled in this system",
                    "سجّل الجولة بدون تدبيل", "Record the deal without doubling")
                if (k.doubled && k.holderSeat == null) issues += issue("HOLDER_MISSING",
                    "حدّد من كان معه الشايب المدبَّل", "Set who held the doubled king",
                    "أدخل حامل الورقة", "Enter the card holder")
                if (k.doubled && k.holderSelfTook && !k.holderLedIt && k.leaderSeat == null) issues += issue(
                    "LEADER_MISSING", "حدّد من بدأ اللمّة التي أخذ فيها الحامل شايبه المدبَّل",
                    "Set who led the trick where the holder took his doubled king",
                    "أدخل بادئ اللمّة", "Enter the trick leader")
            }
        }
        if (TrixContract.DINARI in entry.contracts) {
            requireSum(entry.dinari, 13, "DINARI", "الديناري", "Diamonds")
            entry.dinari?.forEachIndexed { seat, c ->
                if (c > 13) issues += issue("DINARI_RANGE", "لاعب لا يمكن أن يأخذ أكثر من 13 ديناري",
                    "A player cannot take more than 13 diamonds", "صحّح العدد", "Fix the count")
            }
        }
        if (TrixContract.BANAT in entry.contracts) {
            val plain = entry.queens
            val doubled = entry.doubledQueens
            if (plain == null && doubled.isEmpty()) {
                issues += issue("BANAT_MISSING", "نتائج البنات غير مدخلة", "Queens results are missing",
                    "أدخل نتيجة كل لاعب", "Enter every player's result")
            } else {
                val total = (plain?.sum() ?: 0) + doubled.size
                if (total != 4) issues += issue("BANAT_SUM",
                    "مجموع البنات يجب أن يساوي 4 وليس $total",
                    "Queens must total 4, not $total",
                    "راجع البنات العاديات والمدبَّلات", "Check plain and doubled queens")
                plain?.let { if (it.size != 4 || it.any { q -> q < 0 || q > 4 }) issues += issue(
                    "BANAT_RANGE", "قيم البنات غير منطقية", "Queens values are implausible",
                    "كل لاعب بين 0 و4 بنات", "Each player holds 0 to 4 queens") }
                doubled.forEach { dq ->
                    checkDoubledCard(dq.holderSeat, dq.takerSeat, dq.holderSelfTook, dq.holderLedIt, dq.leaderSeat)
                    if (!rules.doublingEnabled) issues += issue("DOUBLE_DISABLED",
                        "التدبيل غير مفعّل في هذا النظام", "Doubling is not enabled in this system",
                        "سجّل الجولة بدون تدبيل", "Record the deal without doubling")
                    if (dq.holderSelfTook && !dq.holderLedIt && dq.leaderSeat == null) issues += issue(
                        "LEADER_MISSING", "حدّد من بدأ اللمّة التي أخذ فيها الحامل بنته المدبَّلة",
                        "Set who led the trick where the holder took his doubled queen",
                        "أدخل بادئ اللمّة", "Enter the trick leader")
                }
            }
        }
        if (TrixContract.LTOOSH in entry.contracts) {
            requireSum(entry.tricks, 13, "TRICKS", "اللمّات", "Tricks")
        }
        if (TrixContract.TRIX in entry.contracts) {
            val order = entry.trixOrder
            if (order == null || order.size != 4 || order.toSet() != setOf(0, 1, 2, 3)) {
                issues += issue("TRIX_ORDER", "ترتيب إنهاء تركس يجب أن يشمل اللاعبين الأربعة دون تكرار",
                    "The Trix finish order must list all four players once",
                    "رتّب اللاعبين حسب إنهاء أوراقهم", "Order players by when they went out")
            }
        }
        return ValidationResult(issues)
    }

    /** Score a deal. Call only after [validate] passes. */
    fun score(rules: TrixRules, entry: TrixDealEntry): ScoreDelta {
        val delta = IntArray(4)
        for (contract in entry.contracts) {
            when (contract) {
                TrixContract.KING_OF_HEARTS -> {
                    val k = requireNotNull(entry.king)
                    if (!k.doubled) {
                        delta[k.takerSeat] += rules.kingPenalty
                    } else {
                        val holder = requireNotNull(k.holderSeat)
                        when {
                            k.holderSelfTook && k.holderLedIt ->
                                delta[holder] += rules.kingPenalty // -75, no bonus
                            k.holderSelfTook -> {
                                delta[holder] += 2 * rules.kingPenalty
                                delta[requireNotNull(k.leaderSeat)] -= rules.kingPenalty
                            }
                            else -> {
                                delta[k.takerSeat] += 2 * rules.kingPenalty
                                delta[holder] -= rules.kingPenalty
                            }
                        }
                    }
                }
                TrixContract.DINARI -> entry.dinari?.forEachIndexed { seat, count ->
                    delta[seat] += count * rules.dinariPerCard
                }
                TrixContract.BANAT -> {
                    entry.queens?.forEachIndexed { seat, count ->
                        delta[seat] += count * rules.banatPerQueen
                    }
                    entry.doubledQueens.forEach { dq ->
                        when {
                            dq.holderSelfTook && dq.holderLedIt ->
                                delta[dq.holderSeat] += rules.banatPerQueen // -25, no bonus
                            dq.holderSelfTook -> {
                                delta[dq.holderSeat] += 2 * rules.banatPerQueen
                                delta[requireNotNull(dq.leaderSeat)] -= rules.banatPerQueen
                            }
                            else -> {
                                delta[dq.takerSeat] += 2 * rules.banatPerQueen
                                delta[dq.holderSeat] -= rules.banatPerQueen
                            }
                        }
                    }
                }
                TrixContract.LTOOSH -> entry.tricks?.forEachIndexed { seat, count ->
                    delta[seat] += count * rules.ltooshPerTrick
                }
                TrixContract.TRIX -> entry.trixOrder?.forEachIndexed { place, seat ->
                    delta[seat] += rules.trixPlacement[place]
                }
            }
        }
        return ScoreDelta(delta.toList())
    }

    /** Advance the game state after a recorded deal. */
    fun advance(state: TrixGameState, entry: TrixDealEntry, delta: ScoreDelta): TrixGameState {
        val newPlayed = state.playedContracts + entry.contracts
        val newTotals = state.totals.mapIndexed { i, t -> t + delta.perSeat[i] }
        return if (newPlayed.size == TrixContract.entries.size) {
            TrixGameState(state.rules, state.nextKingdomOwner(), emptySet(),
                state.completedKingdoms + 1, newTotals)
        } else {
            state.copy(playedContracts = newPlayed, totals = newTotals)
        }
    }

    /**
     * Verify the invariant that all four kingdoms must net to zero overall.
     * Used by tests and by the end-of-game check. Doubling redistributes points but keeps
     * the table sum at zero, so a non-zero total always means a recording error.
     */
    fun tableSumIsZero(totals: List<Int>): Boolean = totals.sum() == 0

    /** Final standings; in partnership mode also the winning team. */
    fun standings(totals: List<Int>): List<Int> =
        totals.indices.sortedByDescending { totals[it] }

    fun winningTeam(rules: TrixRules, teamOfSeat: List<Int>, totals: List<Int>): Int? {
        if (!rules.partnership) return null
        if (rules.partnershipWorstLoses) {
            val lowest = totals.minOrNull() ?: return null
            val worstTeams = totals.indices.filter { totals[it] == lowest }.map { teamOfSeat[it] }.distinct()
            return worstTeams.singleOrNull()?.let { 1 - it }
        }
        val t0 = totals.filterIndexed { i, _ -> teamOfSeat[i] == 0 }.sum()
        val t1 = totals.filterIndexed { i, _ -> teamOfSeat[i] == 1 }.sum()
        return when {
            t0 > t1 -> 0
            t1 > t0 -> 1
            else -> null
        }
    }
}
