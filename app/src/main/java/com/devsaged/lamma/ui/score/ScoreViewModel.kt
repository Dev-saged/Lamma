package com.devsaged.lamma.ui.score

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devsaged.lamma.data.db.RoundEntity
import com.devsaged.lamma.data.db.SessionEntity
import com.devsaged.lamma.data.repo.GameRepository
import com.devsaged.lamma.domain.model.GameFamily
import com.devsaged.lamma.domain.model.SeatAssignment
import com.devsaged.lamma.domain.tarneeb.TarneebRoundEntry
import com.devsaged.lamma.domain.tarneeb.TarneebRules
import com.devsaged.lamma.domain.trix.TrixDealEntry
import com.devsaged.lamma.domain.trix.TrixGameState
import com.devsaged.lamma.domain.trix.TrixRules
import com.devsaged.lamma.domain.validation.ValidationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ScoreUiState(
    val loading: Boolean = true,
    val session: SessionEntity? = null,
    val seats: SeatAssignment? = null,
    val totals: List<Int> = listOf(0, 0, 0, 0),
    val rounds: List<RoundEntity> = emptyList(),
    val audit: List<RoundEntity> = emptyList(),
    val trixState: TrixGameState? = null,
    val trixRules: TrixRules? = null,
    val tarneebRules: TarneebRules? = null,
    val lastValidation: ValidationResult? = null,
    val revision: Int = 0,
    val canRedo: Boolean = false,
    val completed: Boolean = false,
    val winnerTeam: Int? = null,
)

class ScoreViewModel(
    private val repo: GameRepository,
    private val sessionId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(ScoreUiState())
    val state: StateFlow<ScoreUiState> = _state

    init { refresh() }

    fun refresh() {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
            val s = repo.session(sessionId) ?: run {
                _state.value = ScoreUiState(loading = false); return
            }
            val isTrix = s.family == GameFamily.TRIX.name
            _state.value = ScoreUiState(
                loading = false,
                session = s,
                seats = repo.seatsOf(s),
                totals = repo.totals(s.id),
                rounds = repo.effectiveRounds(s.id),
                audit = repo.rounds(s.id),
                revision = repo.revision(s.id),
                canRedo = repo.canRedo(s.id),
                trixState = if (isTrix) repo.trixState(s) else null,
                trixRules = if (isTrix) repo.trixRulesOf(s) else null,
                tarneebRules = if (!isTrix) repo.tarneebRulesOf(s) else null,
                completed = s.status == "COMPLETED",
                winnerTeam = s.winnerTeam,
            )
    }

    fun recordTrix(entry: TrixDealEntry, revision: Int, correction: Boolean, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val s = repo.session(sessionId) ?: return@launch
            val result = if (correction) repo.correctLatestTrix(s, entry, revision) else repo.recordTrixDeal(s, entry, revision)
            if (result.isValid) load()
            else _state.value = _state.value.copy(lastValidation = result)
            onDone(result.isValid)
        }
    }

    fun recordTarneeb(entry: TarneebRoundEntry, revision: Int, correction: Boolean, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val s = repo.session(sessionId) ?: return@launch
            val result = if (correction) repo.correctLatestTarneeb(s, entry, revision) else repo.recordTarneebRound(s, entry, revision)
            if (result.isValid) load()
            else _state.value = _state.value.copy(lastValidation = result)
            onDone(result.isValid)
        }
    }

    fun undo() {
        viewModelScope.launch {
            repo.session(sessionId)?.let { repo.undo(it) }
            refresh()
        }
    }

    fun redo() {
        viewModelScope.launch {
            repo.session(sessionId)?.let { repo.redo(it) }
            refresh()
        }
    }

    fun finish() {
        viewModelScope.launch {
            repo.completeSession(sessionId, null)
            refresh()
        }
    }
}
