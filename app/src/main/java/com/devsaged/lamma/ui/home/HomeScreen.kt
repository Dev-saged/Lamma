package com.devsaged.lamma.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.devsaged.lamma.LammaApp
import com.devsaged.lamma.R
import com.devsaged.lamma.data.db.SessionEntity
import com.devsaged.lamma.domain.model.SessionStatus

data class GameEntry(val key: String, val titleRes: Int, val descRes: Int, val family: String)

val gameCatalog = listOf(
    GameEntry("TRIX_NORMAL", R.string.game_trix_normal, R.string.game_trix_normal_desc, "TRIX"),
    GameEntry("TRIX_COMPLEX", R.string.game_trix_complex, R.string.game_trix_complex_desc, "TRIX"),
    GameEntry("TRIX_PARTNERSHIP", R.string.game_trix_partnership, R.string.game_trix_partnership_desc, "TRIX"),
    GameEntry("TRIX_COMPLEX_PARTNERSHIP", R.string.game_trix_complex_partnership, R.string.game_trix_complex_partnership_desc, "TRIX"),
    GameEntry("TARNEEB_CLASSIC", R.string.game_tarneeb_classic, R.string.game_tarneeb_classic_desc, "TARNEEB"),
    GameEntry("TARNEEB_SYRIAN41", R.string.game_tarneeb_syrian41, R.string.game_tarneeb_syrian41_desc, "TARNEEB"),
    GameEntry("TARNEEB_SYRIAN41_EXPOSED", R.string.game_tarneeb_syrian41x, R.string.game_tarneeb_syrian41x_desc, "TARNEEB"),
    GameEntry("TARNEEB_EGYPTIAN", R.string.game_tarneeb_egyptian, R.string.game_tarneeb_egyptian_desc, "TARNEEB"),
    GameEntry("TARNEEB_400", R.string.game_tarneeb_400, R.string.game_tarneeb_400_desc, "TARNEEB"),
    GameEntry("TARNEEB_CUSTOM", R.string.game_tarneeb_custom, R.string.game_tarneeb_custom_desc, "TARNEEB"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    app: LammaApp,
    onNewSession: (String) -> Unit,
    onContinue: (Long) -> Unit,
    onStats: () -> Unit,
    onSettings: () -> Unit,
    onPlayers: () -> Unit,
) {
    val sessions by app.gameRepository.observeSessions()
        .collectAsState(initial = emptyList())
    val active = remember(sessions) { sessions.filter { it.status == SessionStatus.ACTIVE.name } }
    val history = remember(sessions) { sessions.filter { it.status == SessionStatus.COMPLETED.name } }

    Scaffold(
        topBar = {
            TopAppBar(title = {
                Column {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.app_tagline), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            })
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
        ) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (active.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(stringResource(R.string.home_active_sessions), style = MaterialTheme.typography.titleMedium)
                    }
                    items(active, key = { "session-${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { session ->
                        ActiveSessionCard(session, gameCatalog, onContinue)
                    }
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(R.string.home_choose_game), style = MaterialTheme.typography.titleMedium)
                }
                items(gameCatalog, key = { it.key }) { g ->
                    GameCard(g, onNewSession)
                }
                if (history.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Text(stringResource(R.string.home_history), style = MaterialTheme.typography.titleMedium)
                    }
                    items(history, key = { "history-${it.id}" }, span = { GridItemSpan(maxLineSpan) }) { session ->
                        ActiveSessionCard(session, gameCatalog, onContinue)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(onClick = onStats, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.nav_stats))
                }
                FilledTonalButton(onClick = onPlayers, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.nav_players))
                }
                OutlinedButton(onClick = onSettings, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.nav_settings))
                }
            }
        }
    }
}

@Composable
private fun ActiveSessionCard(s: SessionEntity, catalog: List<GameEntry>, onContinue: (Long) -> Unit) {
    val game = catalog.firstOrNull { s.gameKey == it.key } ?: catalog.firstOrNull { s.gameKey.startsWith(it.key) }
    Card(
        onClick = { onContinue(s.id) },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(game?.let { stringResource(it.titleRes) } ?: s.gameKey,
                    style = MaterialTheme.typography.titleMedium)
                Text(stringResource(if (s.status == SessionStatus.ACTIVE.name) R.string.home_tap_to_continue else R.string.home_tap_to_review),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun GameCard(g: GameEntry, onNewSession: (String) -> Unit) {
    Card(
        onClick = { onNewSession(g.key) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(14.dp)) {
            Image(painterResource(if (g.family == "TRIX") R.drawable.ic_game_trix else R.drawable.ic_game_tarneeb),
                contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(g.titleRes), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(g.descRes), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start)
        }
    }
}
