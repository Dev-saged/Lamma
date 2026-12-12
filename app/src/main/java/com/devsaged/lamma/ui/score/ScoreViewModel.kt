package com.devsaged.lamma.ui.score

import com.devsaged.lamma.sound.SoundManager
import com.devsaged.lamma.data.prefs.SettingsStore
import com.devsaged.lamma.domain.sound.CommentaryEngine
import kotlinx.coroutines.flow.first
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
    private val sound: SoundManager,
    private val settings: SettingsStore,
) : ViewModel() {

    private val _state = MutableStateFlow(ScoreUiState())
    val state: StateFlow<ScoreUiState> = _state

    private val voice = CommentaryEngine()
    private var quietRounds = 0

    private suspend fun scoreAudio(before: ScoreUiState, after: ScoreUiState, sweep: Boolean) {
        val level = settings.commentary.first()
        val volume = settings.volume.first()
        val clips = sound.availableClips()
        val gameFinished = after.completed && !before.completed
        val teamGame = after.tarneebRules != null || after.trixRules?.partnership == true
        fun groupScores(state: ScoreUiState): List<Int> = when {
            state.tarneebRules?.individualBidding == false -> listOf(state.totals[0], state.totals[1])
            state.trixRules?.partnership == true -> listOf(state.totals[0] + state.totals[2], state.totals[1] + state.totals[3])
            else -> state.totals
        }
        val currentScores = groupScores(after)
        val justWon = gameFinished && (after.winnerTeam != null || (!teamGame && currentScores.count { it == currentScores.max() } == 1))
        if (settings.sfxEnabled.first()) {
            val category = if (justWon) CommentaryEngine.Category.CELEBRATION_SFX else CommentaryEngine.Category.ROUND_SFX
            clips.firstOrNull { it.category == category }?.let { sound.play(it.id, volume * .6f) }
        }
        if (level == SettingsStore.CommentaryLevel.OFF || (gameFinished && !justWon)) return
        val mode = if (level == SettingsStore.CommentaryLevel.HEAVY) CommentaryEngine.Intensity.HEAVY else CommentaryEngine.Intensity.LIGHT
        val previousScores = groupScores(before)
        val previous = previousScores.indices.maxByOrNull { previousScores[it] }
            ?.takeIf { seat -> previousScores.count { it == previousScores[seat] } == 1 }
        val delta = after.totals.zip(before.totals) { now, was -> now - was }
        val choice = if (justWon) CommentaryEngine.Category.WINNER_ANNOUNCE
            else voice.classifyRound(delta, currentScores, previous, sweep, after.tarneebRules?.targetScore)
        val category = choice ?: if (voice.shouldPlayRandomBanter(++quietRounds, mode)) {
            quietRounds = 0
            when {
                mode == CommentaryEngine.Intensity.HEAVY && (delta.minOrNull() ?: 0) < 0 -> CommentaryEngine.Category.BAD_SCORE_TAUNT
                (delta.maxOrNull() ?: 0) > 0 -> CommentaryEngine.Category.LEADER_PRAISE
                else -> CommentaryEngine.Category.RANDOM_BANTER
            }
        } else null
        category?.let { voice.pick(it, clips, mode) }?.let { sound.play(it.id, volume) }
    }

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

    fun recordTrix(entry: TrixDealEntry, revision: Int, correctionSeq: Int?, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val s = repo.session(sessionId) ?: return@launch
            val before = _state.value
            val result = if (correctionSeq != null) repo.correctTrix(s, entry, revision, correctionSeq) else repo.recordTrixDeal(s, entry, revision)
            if (result.isValid) {
                load()
                if (correctionSeq == null) scoreAudio(before, _state.value, false)
            }
            else _state.value = _state.value.copy(lastValidation = result)
            onDone(result.isValid)
        }
    }

    fun recordTarneeb(entry: TarneebRoundEntry, revision: Int, correctionSeq: Int?, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val s = repo.session(sessionId) ?: return@launch
            val before = _state.value
            val result = if (correctionSeq != null) repo.correctTarneeb(s, entry, revision, correctionSeq) else repo.recordTarneebRound(s, entry, revision)
            if (result.isValid) {
                load()
                if (correctionSeq == null && !entry.redeal) {
                    val sweep = entry.tricks[0] + entry.tricks[2] == 13 || entry.tricks[1] + entry.tricks[3] == 13
                    scoreAudio(before, _state.value, sweep)
                }
            }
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
