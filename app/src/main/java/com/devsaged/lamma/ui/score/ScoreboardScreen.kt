package com.devsaged.lamma.ui.score

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import kotlinx.serialization.decodeFromString
import com.devsaged.lamma.domain.trix.TrixDealEntry
import com.devsaged.lamma.domain.tarneeb.TarneebRoundEntry
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.devsaged.lamma.LammaApp
import com.devsaged.lamma.R
import com.devsaged.lamma.domain.model.GameFamily
import com.devsaged.lamma.ui.home.gameCatalog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScoreboardScreen(
    app: LammaApp,
    sessionId: Long,
    onBack: () -> Unit,
    onHome: () -> Unit,
) {
    val vm: ScoreViewModel = viewModel(factory = object : ViewModelProvider.Factory {
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return ScoreViewModel(app.gameRepository, sessionId, app.soundManager, app.settings) as T
        }
    })
    val ui by vm.state.collectAsState()
    var showEntry by remember { mutableStateOf(false) }
    var correctionSeq by remember { mutableStateOf<Int?>(null) }
    var entryRevision by remember { mutableStateOf(0) }
    var showLog by remember { mutableStateOf(false) }
    var finishDialog by remember { mutableStateOf(false) }

    val session = ui.session
    val seats = ui.seats

    Scaffold(
        topBar = {
            TopAppBar(title = {
                val game = gameCatalog.firstOrNull { session?.gameKey == it.key }
                Column {
                    Text(game?.let { stringResource(it.titleRes) } ?: (session?.gameKey ?: ""))
                    session?.let {
                        Text(roundLabel(ui), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            })
        },
    ) { padding ->
        if (ui.loading || session == null || seats == null) {
            Column(Modifier.fillMaxSize().padding(padding)) { }
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp)) {
            val highest = ui.totals.max()
            val lowest = ui.totals.min()
            val latest = ui.rounds.lastOrNull()?.let { app.gameRepository.json.decodeFromString<List<Int>>(it.deltasJson) }
            val trix = ui.trixState
            if (trix != null && !ui.completed) {
                Text(stringResource(R.string.score_kingdom_owner, seats.seats[trix.kingdomOwnerSeat]))
                Spacer(Modifier.height(6.dp))
            }
            seats.seats.forEachIndexed { seat, name ->
                val score = ui.totals[seat]
                PlayerScoreRow(
                    name = name,
                    total = score,
                    rank = ui.totals.count { it > score } + 1,
                    highlight = when {
                        highest == lowest -> RowHighlight.NONE
                        score == highest -> RowHighlight.LEADER
                        score == lowest -> RowHighlight.LAST
                        else -> RowHighlight.NONE
                    },
                    previous = latest?.get(seat)?.let { score - it },
                )
                Spacer(Modifier.height(6.dp))
            }
            if (ui.completed) {
                Card(colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()) {
                    Text(
                        winnerText(ui),
                        Modifier.padding(14.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { vm.undo() }, enabled = ui.rounds.isNotEmpty(),
                    modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_undo))
                }
                OutlinedButton(onClick = { showLog = true }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_log))
                }
                if (!ui.completed) {
                    Button(onClick = { correctionSeq = null; entryRevision = ui.revision; showEntry = true }, modifier = Modifier.weight(1.4f)) {
                        Text(stringResource(R.string.action_new_round))
                    }
                } else {
                    Button(onClick = onHome, modifier = Modifier.weight(1.4f)) {
                        Text(stringResource(R.string.action_home))
                    }
                }
            }
            if (ui.canRedo) {
                OutlinedButton(onClick = { vm.redo() }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_redo))
                }
            }
            if (!ui.completed) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { finishDialog = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.action_finish_session))
                }
            }
        }
    }

    if (finishDialog) androidx.compose.material3.AlertDialog(
        onDismissRequest = { finishDialog = false },
        title = { Text(stringResource(R.string.action_finish_session)) },
        text = { Text(stringResource(R.string.finish_confirmation)) },
        confirmButton = { Button(onClick = { finishDialog = false; vm.finish() }) {
            Text(stringResource(R.string.action_finish_session))
        } },
        dismissButton = { OutlinedButton(onClick = { finishDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
    )

    if (showEntry && seats != null && session != null) {
        if (session.family == GameFamily.TRIX.name) {
            TrixDealDialog(
                seats = seats.seats,
                state = ui.trixState!!,
                onDismiss = { showEntry = false },
                onSave = { entry ->
                    vm.recordTrix(entry, entryRevision, correctionSeq) { ok -> if (ok) showEntry = false }
                },
                validation = ui.lastValidation,
                initial = if (correctionSeq != null) ui.rounds.firstOrNull { it.seq == correctionSeq }?.payloadJson?.let { app.gameRepository.json.decodeFromString<TrixDealEntry>(it) } else null,
            )
        } else {
            TarneebRoundDialog(
                seats = seats.seats,
                rules = ui.tarneebRules!!,
                onDismiss = { showEntry = false },
                onSave = { entry ->
                    vm.recordTarneeb(entry, entryRevision, correctionSeq) { ok -> if (ok) showEntry = false }
                },
                validation = ui.lastValidation,
                initial = if (correctionSeq != null) ui.rounds.firstOrNull { it.seq == correctionSeq }?.payloadJson?.let { app.gameRepository.json.decodeFromString<TarneebRoundEntry>(it) } else null,
            )
        }
    }
    if (showLog) {
        RoundLogDialog(ui = ui, onDismiss = { showLog = false }, onCorrect = { seq ->
            correctionSeq = seq; entryRevision = ui.revision; showLog = false; showEntry = true
        })
    }
}

enum class RowHighlight { NONE, LEADER, LAST }

@Composable
fun PlayerScoreRow(name: String, total: Int, rank: Int, highlight: RowHighlight, previous: Int? = null) {
    val colors = when (highlight) {
        RowHighlight.LEADER -> CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer)
        RowHighlight.LAST -> CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer)
        RowHighlight.NONE -> CardDefaults.cardColors()
    }
    Card(colors = colors, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("$rank", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                if (previous != null) Text(stringResource(R.string.score_previous, formatScore(previous)),
                    style = MaterialTheme.typography.bodySmall)
            }
            Text(formatScore(total), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
        }
    }
}

fun formatScore(v: Int): String = if (v > 0) "+$v" else "$v"

@Composable
fun roundLabel(ui: ScoreUiState): String {
    val s = ui.session ?: return ""
    return if (s.family == GameFamily.TRIX.name) {
        val st = ui.trixState ?: return ""
        if (ui.completed) stringResource(R.string.score_completed)
        else if (st.rules.complexEnabled) stringResource(R.string.score_kingdom_pending,
            st.completedKingdoms + 1, st.remainingContracts.size)
        else stringResource(R.string.score_kingdom_round, st.completedKingdoms + 1, st.playedContracts.size + 1)
    } else {
        stringResource(R.string.score_round_n, s.startingRound + ui.rounds.count { it.kind == "tarneeb_round" })
    }
}

@Composable
fun winnerText(ui: ScoreUiState): String {
    val seats = ui.seats ?: return ""
    val team = ui.winnerTeam
    return if (team != null) {
        val names = seats.teamOfSeat.indices.filter { seats.teamOfSeat[it] == team }
            .joinToString(" · ") { seats.seats[it] }
        stringResource(R.string.score_winner_team, names)
    } else {
        if (ui.session?.family == GameFamily.TARNEEB.name || ui.trixRules?.partnership == true) {
            stringResource(R.string.score_no_decided_winner)
        } else {
            val leaders = ui.totals.indices.filter { ui.totals[it] == ui.totals.max() }
            if (leaders.size == 1) stringResource(R.string.score_winner_player, seats.seats[leaders.single()])
            else stringResource(R.string.score_no_decided_winner)
        }
    }
}

@Composable
fun RoundLogDialog(ui: ScoreUiState, onDismiss: () -> Unit, onCorrect: (Int) -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        },
        title = { Text(stringResource(R.string.log_title)) },
        text = {
            LazyColumn(Modifier.height(320.dp)) {
                items(ui.audit.reversed(), key = { it.seq }) { r ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        val kind = when {
                            r.kind == "opening_balance" -> R.string.audit_opening
                            r.kind == "redo" -> R.string.action_redo
                            r.kind.startsWith("undo:") -> R.string.action_undo
                            r.kind == "correction_revert" -> R.string.audit_correction
                            else -> R.string.audit_score
                        }
                        Text(stringResource(R.string.audit_line, r.seq, stringResource(kind)),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        val deltas = r.deltasJson.removePrefix("[").removeSuffix("]")
                        Text(deltas, style = MaterialTheme.typography.bodyMedium)
                        if (ui.rounds.any { it.seq == r.seq }) OutlinedButton(onClick = { onCorrect(r.seq) }) {
                            Text(stringResource(R.string.action_correct_round))
                        }
                    }
                    HorizontalDivider()
                }
            }
        },
    )
}
