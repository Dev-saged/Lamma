package com.devsaged.lamma.data.repo

import androidx.room.withTransaction
import com.devsaged.lamma.data.db.LammaDatabase
import com.devsaged.lamma.data.db.RoundEntity
import com.devsaged.lamma.data.db.SessionEntity
import com.devsaged.lamma.domain.model.GameFamily
import com.devsaged.lamma.domain.model.SeatAssignment
import com.devsaged.lamma.domain.model.SessionStatus
import com.devsaged.lamma.domain.tarneeb.TarneebEngine
import com.devsaged.lamma.domain.tarneeb.TarneebRoundEntry
import com.devsaged.lamma.domain.tarneeb.TarneebRules
import com.devsaged.lamma.domain.trix.TrixDealEntry
import com.devsaged.lamma.domain.trix.TrixEngine
import com.devsaged.lamma.domain.trix.TrixGameState
import com.devsaged.lamma.domain.trix.TrixRules
import com.devsaged.lamma.domain.validation.ValidationResult
import com.devsaged.lamma.domain.validation.issue
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Single entry point for session lifecycle and scoring.
 * The persisted round rows are the authoritative event log: totals are always
 * derived by folding them, so undo and corrections can never corrupt state.
 * An invalid entry is rejected by the owning engine and never saved.
 */
class GameRepository(private val db: LammaDatabase) {

    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun observeSessions(): Flow<List<SessionEntity>> = db.sessions().observeAll()
    suspend fun session(id: Long): SessionEntity? = db.sessions().byId(id)
    suspend fun latestActive(): SessionEntity? = db.sessions().latestActive()
    suspend fun rounds(sessionId: Long): List<RoundEntity> = db.rounds().forSession(sessionId)

    suspend fun createSession(
        gameKey: String,
        family: GameFamily,
        rulesJson: String,
        seats: SeatAssignment,
        kingdomOwnerSeat: Int = 0,
        now: Long = System.currentTimeMillis(),
        openingBalances: List<Int> = listOf(0, 0, 0, 0),
        startingRound: Int = 1,
    ): Long = db.withTransaction {
        require(openingBalances.size == 4 && openingBalances.all { it in -9999..9999 })
        require(kingdomOwnerSeat in 0..3)
        require(startingRound in 1..999 && (family == GameFamily.TARNEEB || startingRound == 1))
        val session = SessionEntity(
            gameKey = gameKey, family = family.name, rulesJson = rulesJson,
            seatsJson = json.encodeToString(SeatAssignment.serializer(), seats),
            status = SessionStatus.ACTIVE.name, kingdomOwnerSeat = kingdomOwnerSeat,
            createdAt = now, updatedAt = now, startingRound = startingRound,
        )
        val id = db.sessions().insert(session)
        if (openingBalances.any { it != 0 }) append(session.copy(id = id), "opening_balance", null, openingBalances, note = "opening")
        id
    }

    fun seatsOf(session: SessionEntity): SeatAssignment =
        json.decodeFromString(SeatAssignment.serializer(), session.seatsJson)

    fun trixRulesOf(session: SessionEntity): TrixRules =
        json.decodeFromString(TrixRules.serializer(), session.rulesJson)

    fun tarneebRulesOf(session: SessionEntity): TarneebRules =
        json.decodeFromString(TarneebRules.serializer(), session.rulesJson)

    /** Running per-seat totals, folded from every persisted row. */
    suspend fun totals(sessionId: Long): List<Int> {
        val t = IntArray(4)
        rounds(sessionId).forEach { r ->
            val d: List<Int> = json.decodeFromString(r.deltasJson)
            d.forEachIndexed { i, v -> t[i] += v }
        }
        return t.toList()
    }

    /** Current Trix game state, folded from the session's scored deals. */
    suspend fun trixState(session: SessionEntity): TrixGameState {
        val rules = trixRulesOf(session)
        val opening = scoreHistory(session.id).first()
        var state = TrixGameState.atOpening(rules, session.kingdomOwnerSeat, opening)
        effectiveRounds(session.id)
            .filter { it.kind == "trix_deal" }
            .forEach { row ->
                val entry = json.decodeFromString(TrixDealEntry.serializer(), row.payloadJson!!)
                state = TrixEngine.advance(state, entry, TrixEngine.score(rules, entry))
            }
        return state
    }

    suspend fun recordTrixDeal(session: SessionEntity, entry: TrixDealEntry, expectedRevision: Int? = null): ValidationResult = db.withTransaction {
        guardRecording(session.id, expectedRevision)?.let { return@withTransaction it }
        val rules = trixRulesOf(session)
        val state = trixState(session)
        val result = TrixEngine.validate(state, entry)
        if (!result.isValid) return@withTransaction result
        val delta = TrixEngine.score(rules, entry)
        append(session, "trix_deal", json.encodeToString(TrixDealEntry.serializer(), entry), delta.perSeat)
        if (TrixEngine.advance(state, entry, delta).isGameOver) {
            completeSession(session.id, TrixEngine.winningTeam(rules, seatsOf(session).teamOfSeat,
                TrixEngine.advance(state, entry, delta).totals))
        }
        result
    }

    suspend fun recordTarneebRound(session: SessionEntity, entry: TarneebRoundEntry, expectedRevision: Int? = null): ValidationResult = db.withTransaction {
        guardRecording(session.id, expectedRevision)?.let { return@withTransaction it }
        val rules = tarneebRulesOf(session)
        val result = TarneebEngine.validate(rules, entry)
        if (!result.isValid) return@withTransaction result
        val delta = TarneebEngine.score(rules, entry)
        append(session, "tarneeb_round", json.encodeToString(TarneebRoundEntry.serializer(), entry), delta.perSeat)
        val updatedTotals = totals(session.id)
        val winner = TarneebEngine.winner(rules, entry, updatedTotals)
        if (!entry.redeal && (winner != null || TarneebEngine.isTerminalDraw(rules, updatedTotals))) completeSession(session.id, winner)
        result
    }

    suspend fun revision(sessionId: Long): Int = db.rounds().maxSeq(sessionId)

    private suspend fun guardRecording(sessionId: Long, expected: Int?): ValidationResult? {
        if (db.sessions().byId(sessionId)?.status != SessionStatus.ACTIVE.name) return ValidationResult.of(
            issue("SESSION_CLOSED", "الجلسة ليست مفتوحة", "Session is not open",
                "ارجع لقائمة الجلسات", "Go back to the session list"))
        if (expected != null && expected != revision(sessionId)) return ValidationResult.of(
            issue("ROUND_CHANGED", "تغيّر سجل الجلسة", "The session changed",
                "راجع النقاط وافتح إدخال جولة جديدة", "Review the scores and open a new round"))
        return null
    }

    private val journal = com.devsaged.lamma.domain.session.RoundJournal<RoundEntity>(
        { it.seq }, { it.undoesSeq }, { it.kind },
    )

    suspend fun effectiveRounds(sessionId: Long): List<RoundEntity> = journal.active(rounds(sessionId))
        .filter { it.kind == "trix_deal" || it.kind == "tarneeb_round" }

    suspend fun scoreHistory(sessionId: Long): List<List<Int>> {
        val active = journal.active(rounds(sessionId))
        val scores = IntArray(4)
        fun accumulate(row: RoundEntity) = json.decodeFromString<List<Int>>(row.deltasJson)
            .forEachIndexed { index, delta -> scores[index] += delta }
        active.filter { it.kind == "opening_balance" }.forEach(::accumulate)
        val history = mutableListOf(scores.toList())
        active.filter { it.kind == "trix_deal" || it.kind == "tarneeb_round" }.forEach {
            accumulate(it)
            history += scores.toList()
        }
        return history
    }

    /** Undo in reverse scoring order; negative compensations are never target rounds. */
    suspend fun undo(session: SessionEntity): Boolean = db.withTransaction {
        val last = effectiveRounds(session.id).lastOrNull() ?: return@withTransaction false
        val deltas: List<Int> = json.decodeFromString(last.deltasJson)
        append(session, "undo:" + last.kind, null, deltas.map { -it }, undoesSeq = last.seq)
        setOutcome(session.id, false, null)
        true
    }

    suspend fun canRedo(sessionId: Long): Boolean = journal.redoTarget(rounds(sessionId)) != null

    suspend fun redo(session: SessionEntity): Boolean = db.withTransaction {
        val undone = journal.redoTarget(rounds(session.id)) ?: return@withTransaction false
        val inverse: List<Int> = json.decodeFromString(undone.deltasJson)
        append(session, "redo", null, inverse.map { -it }, undoesSeq = undone.seq)
        val winner: Int?
        val finished: Boolean
        if (session.family == GameFamily.TRIX.name) {
            val state = trixState(session)
            finished = state.isGameOver
            winner = if (finished) TrixEngine.winningTeam(state.rules, seatsOf(session).teamOfSeat, state.totals) else null
        } else {
            val last = effectiveRounds(session.id).lastOrNull()
            val entry = last?.payloadJson?.let { json.decodeFromString<TarneebRoundEntry>(it) }
            val rules = tarneebRulesOf(session)
            val updatedTotals = totals(session.id)
            winner = entry?.let { TarneebEngine.winner(rules, it, updatedTotals) }
            finished = entry != null && !entry.redeal && (winner != null || TarneebEngine.isTerminalDraw(rules, updatedTotals))
        }
        setOutcome(session.id, finished, winner)
        true
    }

    private suspend fun setOutcome(sessionId: Long, finished: Boolean, winner: Int?) {
        db.sessions().byId(sessionId)?.let {
            db.sessions().update(it.copy(status = if (finished) SessionStatus.COMPLETED.name else SessionStatus.ACTIVE.name,
                winnerTeam = winner, updatedAt = System.currentTimeMillis()))
        }
    }

    private class RejectedCorrection(val validation: ValidationResult) : RuntimeException()

    private suspend fun correctRound(session: SessionEntity, revision: Int, targetSeq: Int?,
                                     replace: suspend (SessionEntity) -> ValidationResult): ValidationResult {
        return try {
            db.withTransaction {
                val check = ValidationResult.of(issue("ROUND_CHANGED", "تغيّر سجل الجلسة", "The session changed",
                    "أغلق التعديل وافتحه من جديد", "Close the edit and reopen it"))
                val effective = effectiveRounds(session.id)
                val index = if (targetSeq == null) effective.lastIndex else effective.indexOfFirst { it.seq == targetSeq }
                if (revision(session.id) != revision || index < 0) return@withTransaction check
                val suffix = effective.drop(index)
                for (row in suffix.asReversed()) {
                    val old = json.decodeFromString<List<Int>>(row.deltasJson)
                    append(session, "correction_revert", null, old.map { -it }, undoesSeq = row.seq)
                }
                setOutcome(session.id, false, null)
                val current = db.sessions().byId(session.id) ?: throw RejectedCorrection(check)
                val result = replace(current)
                if (!result.isValid) throw RejectedCorrection(result)
                for ((offset, row) in suffix.drop(1).withIndex()) {
                    val live = db.sessions().byId(session.id) ?: throw RejectedCorrection(check)
                    val payload = requireNotNull(row.payloadJson)
                    val replay = when (row.kind) {
                        "trix_deal" -> recordTrixDeal(live, json.decodeFromString<TrixDealEntry>(payload))
                        "tarneeb_round" -> recordTarneebRound(live, json.decodeFromString<TarneebRoundEntry>(payload))
                        else -> throw RejectedCorrection(check)
                    }
                    if (!replay.isValid) {
                        val ordinal = index + offset + 2
                        throw RejectedCorrection(ValidationResult(listOf(issue("REPLAY_CONFLICT",
                            "التعديل يتعارض مع الجولة $ordinal", "This edit conflicts with round $ordinal",
                            "لم تتغيّر أي جولة", "No rounds were changed")) + replay.issues))
                    }
                }
                result
            }
        } catch (rejected: RejectedCorrection) { rejected.validation }
    }

    suspend fun correctTrix(session: SessionEntity, entry: TrixDealEntry, revision: Int, targetSeq: Int? = null) =
        correctRound(session, revision, targetSeq) { recordTrixDeal(it, entry) }

    suspend fun correctTarneeb(session: SessionEntity, entry: TarneebRoundEntry, revision: Int, targetSeq: Int? = null) =
        correctRound(session, revision, targetSeq) { recordTarneebRound(it, entry) }

    suspend fun completeSession(sessionId: Long, winnerTeam: Int?) {
        db.sessions().byId(sessionId)?.let {
            db.sessions().update(it.copy(status = SessionStatus.COMPLETED.name,
                winnerTeam = winnerTeam, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteSession(sessionId: Long) {
        db.rounds().deleteForSession(sessionId)
        db.sessions().delete(sessionId)
    }

    private suspend fun append(
        session: SessionEntity, kind: String, payload: String?, deltas: List<Int>,
        undoesSeq: Int? = null, note: String = "",
    ) {
        val seq = db.rounds().maxSeq(session.id) + 1
        db.rounds().insert(
            RoundEntity(sessionId = session.id, seq = seq, kind = kind, payloadJson = payload,
                deltasJson = json.encodeToString(deltas), undoesSeq = undoesSeq, note = note,
                createdAt = System.currentTimeMillis())
        )
        db.sessions().update(session.copy(updatedAt = System.currentTimeMillis()))
    }
}
