package com.devsaged.lamma.ui.stats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.devsaged.lamma.LammaApp
import com.devsaged.lamma.R
import com.devsaged.lamma.domain.model.SessionStatus
import com.devsaged.lamma.domain.stats.StatsCalculator
import com.devsaged.lamma.ui.home.gameCatalog
import kotlinx.serialization.json.Json

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(app: LammaApp, onBack: () -> Unit) {
    val sessions by app.gameRepository.observeSessions().collectAsState(initial = emptyList())
    val json = remember { Json { ignoreUnknownKeys = true } }
    val repo = app.gameRepository

    val summaries = remember(sessions) {
        sessions.map { s ->
            val seats = repo.seatsOf(s)
            StatsCalculator.SessionSummary(
                sessionId = s.id, gameKey = s.gameKey, seats = seats.seats,
                teamOfSeat = seats.teamOfSeat, totals = emptyList(),
                completed = s.status == SessionStatus.COMPLETED.name,
                winningTeam = s.winnerTeam, startedAtEpochMs = s.createdAt,
            )
        }
    }
    // Totals per session are loaded lazily for completed ones.
    var withTotals by remember { androidx.compose.runtime.mutableStateOf(summaries) }
    androidx.compose.runtime.LaunchedEffect(summaries) {
        withTotals = summaries.map { sum ->
            if (sum.completed) sum.copy(totals = repo.totals(sum.sessionId)) else sum
        }
    }

    val completed = withTotals.filter { it.completed }
    val board = remember(withTotals) { StatsCalculator.leaderboard(withTotals) }
    val perGame = remember(withTotals) { StatsCalculator.perGame(withTotals) }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_stats)) }) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(stringResource(R.string.stats_overview), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.stats_sessions_count, completed.size))
                    perGame.forEach { (game, count) ->
                        val g = gameCatalog.firstOrNull { it.key == game }
                        Text("• ${g?.let { stringResource(it.titleRes) } ?: game}: $count",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(stringResource(R.string.stats_leaderboard), style = MaterialTheme.typography.titleMedium)
                    if (board.isEmpty()) {
                        Text(stringResource(R.string.stats_empty), style = MaterialTheme.typography.bodyMedium)
                    }
                    board.forEachIndexed { i, p ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text("${i + 1}", Modifier.padding(end = 10.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(p.name, Modifier.weight(1f))
                            Text(stringResource(R.string.stats_w_l, p.wins, p.losses),
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            board.firstOrNull()?.let { top ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(stringResource(R.string.stats_best, top.name),
                            style = MaterialTheme.typography.titleSmall)
                        top.bestScore?.let {
                            Text(stringResource(R.string.stats_best_score, it),
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_back))
            }
        }
    }
}
