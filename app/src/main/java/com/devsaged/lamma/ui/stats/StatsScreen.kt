package com.devsaged.lamma.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.horizontalScroll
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(app: LammaApp, onBack: () -> Unit) {
    val sessions by app.gameRepository.observeSessions().collectAsState(initial = emptyList())
    val repo = app.gameRepository

    val summaries = remember(sessions) {
        sessions.map { s ->
            val seats = repo.seatsOf(s)
            StatsCalculator.SessionSummary(
                sessionId = s.id, gameKey = s.gameKey, seats = seats.seats,
                teamOfSeat = seats.teamOfSeat, totals = emptyList(),
                completed = s.status == SessionStatus.COMPLETED.name,
                winningTeam = s.winnerTeam, startedAtEpochMs = s.createdAt,
                partnership = s.family == "TARNEEB" || s.gameKey.contains("PARTNERSHIP"),
            )
        }
    }
    // Totals per session are loaded lazily for completed ones.
    var withTotals by remember { androidx.compose.runtime.mutableStateOf(emptyList<StatsCalculator.SessionSummary>()) }
    androidx.compose.runtime.LaunchedEffect(summaries) {
        withTotals = summaries.map { sum ->
            if (sum.completed) sum.copy(totals = repo.totals(sum.sessionId)) else sum
        }
    }

    var gameFilter by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val completed = withTotals.filter { it.completed && (gameFilter == null || it.gameKey == gameFilter) }
    val board = remember(completed) { StatsCalculator.leaderboard(completed) }
    val perGame = remember(withTotals) { StatsCalculator.perGame(withTotals) }
    val partnerships = remember(completed) { StatsCalculator.partnerships(completed) }
    val recent = completed.firstOrNull()
    var trajectory by remember { androidx.compose.runtime.mutableStateOf(emptyList<List<Int>>()) }
    androidx.compose.runtime.LaunchedEffect(recent) {
        trajectory = recent?.let { repo.scoreHistory(it.sessionId) } ?: emptyList()
    }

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
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(gameFilter == null, { gameFilter = null }, { Text(stringResource(R.string.stats_all_games)) })
                        perGame.keys.forEach { game ->
                            val item = gameCatalog.firstOrNull { it.key == game }
                            FilterChip(gameFilter == game, { gameFilter = game },
                                { Text(item?.let { stringResource(it.titleRes) } ?: game) })
                        }
                    }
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
            if (board.isNotEmpty()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        board.maxByOrNull { it.losses }?.takeIf { it.losses > 0 }?.let {
                            Text(stringResource(R.string.stats_most_losses, it.name, it.losses))
                        }
                        board.mapNotNull { it.bestScore }.maxOrNull()?.let { Text(stringResource(R.string.stats_best_score, it)) }
                        board.mapNotNull { it.worstScore }.minOrNull()?.let { Text(stringResource(R.string.stats_worst_score, it)) }
                    }
                }
            }
            if (partnerships.isNotEmpty()) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.stats_partnerships), style = MaterialTheme.typography.titleMedium)
                        partnerships.forEach {
                            Text(stringResource(R.string.stats_partnership_row, it.names.joinToString(" / "), it.wins, it.played))
                        }
                    }
                }
            }
            if (board.size >= 2) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.stats_meetings), style = MaterialTheme.typography.titleMedium)
                        var first by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
                        var second by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
                        repeat(2) { index ->
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                board.forEach { player ->
                                    FilterChip(if (index == 0) first == player.name else second == player.name,
                                        { if (index == 0) first = player.name else second = player.name },
                                        { Text(player.name) }, enabled = player.name != (if (index == 0) second else first))
                                }
                            }
                        }
                        val a = first?.takeIf { value -> board.any { it.name == value } }
                        val b = second?.takeIf { value -> board.any { it.name == value } }
                        if (a != null && b != null) {
                            val result = StatsCalculator.headToHead(completed, a, b)
                            Text(stringResource(R.string.stats_meeting_row, result.meetings, a, result.aWins, b, result.bWins))
                        }
                    }
                }
            }
            if (recent != null && trajectory.size > 1) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.stats_progress), style = MaterialTheme.typography.titleMedium)
                        ScoreProgressChart(trajectory, recent.seats)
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

@Composable
private fun ScoreProgressChart(values: List<List<Int>>, names: List<String>) {
    val scheme = MaterialTheme.colorScheme
    val colors = listOf(scheme.primary, scheme.tertiary, scheme.error, scheme.secondary)
    val series = values
    val low = minOf(0, series.minOf { it.min() })
    val high = maxOf(0, series.maxOf { it.max() })
    Canvas(Modifier.fillMaxWidth().height(128.dp)) {
        fun point(index: Int, score: Int): Offset = Offset(
            size.width * index / series.lastIndex,
            if (high <= low) size.height / 2f else size.height * (high - score).toFloat() / (high - low),
        )
        drawLine(scheme.outlineVariant, point(0, 0), point(series.lastIndex, 0), strokeWidth = 1.dp.toPx())
        for (seat in 0..3) {
            for (index in 1..series.lastIndex) {
                drawLine(colors[seat], point(index - 1, series[index - 1][seat]),
                    point(index, series[index][seat]), strokeWidth = 2.dp.toPx())
            }
            drawCircle(colors[seat], radius = 3.dp.toPx(), center = point(series.lastIndex, series.last()[seat]))
        }
    }
    names.forEachIndexed { index, name ->
        Text("$name: ${values.last()[index]}", color = colors[index], style = MaterialTheme.typography.bodySmall)
    }
}
