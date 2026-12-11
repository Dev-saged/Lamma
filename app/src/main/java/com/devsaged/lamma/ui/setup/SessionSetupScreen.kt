package com.devsaged.lamma.ui.setup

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.devsaged.lamma.LammaApp
import com.devsaged.lamma.R
import com.devsaged.lamma.data.db.PlayerEntity
import com.devsaged.lamma.domain.model.GameFamily
import com.devsaged.lamma.domain.model.SeatAssignment
import com.devsaged.lamma.domain.rules.RulePresets
import com.devsaged.lamma.ui.home.gameCatalog
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionSetupScreen(
    app: LammaApp,
    gameKey: String,
    onStart: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val json = remember { Json { ignoreUnknownKeys = true; encodeDefaults = true } }
    val players by app.database.players().observeAll().collectAsState(initial = emptyList())

    val game = gameCatalog.firstOrNull { gameKey.startsWith(it.key) } ?: gameCatalog.first()
    val isTrix = game.family == "TRIX"
    val isPartnership = gameKey.contains("PARTNERSHIP") || !isTrix
    val baseGameKey = game.key

    val names = remember { mutableStateListOf("", "", "", "") }
    var kingdomOwner by remember { mutableStateOf(0) }
    var startingScore by remember { mutableStateOf("0") }

    // Editable rule fields (review before the session starts, per the house rules).
    var tarneebTarget by remember { mutableStateOf("") }
    var trixDoubling by remember { mutableStateOf(true) }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(game.titleRes)) }) },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.setup_players), style = MaterialTheme.typography.titleMedium)
            names.forEachIndexed { i, _ ->
                PlayerNameField(
                    label = stringResource(R.string.setup_player_n, i + 1),
                    value = names[i],
                    registry = players,
                    onValue = { names[i] = it },
                )
            }
            if (isPartnership) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(stringResource(R.string.setup_teams), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.setup_teams_hint,
                                names[0].ifBlank { "1" }, names[2].ifBlank { "3" },
                                names[1].ifBlank { "2" }, names[3].ifBlank { "4" }),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            if (isTrix) {
                Text(stringResource(R.string.setup_kingdom_owner), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    names.forEachIndexed { i, n ->
                        FilterChip(
                            selected = kingdomOwner == i,
                            onClick = { kingdomOwner = i },
                            label = { Text(n.ifBlank { "${i + 1}" }) },
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.setup_trix_doubling))
                    Switch(checked = trixDoubling, onCheckedChange = { trixDoubling = it })
                }
            } else {
                OutlinedTextField(
                    value = tarneebTarget,
                    onValueChange = { tarneebTarget = it.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.setup_target_score)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            OutlinedTextField(
                value = startingScore,
                onValueChange = { startingScore = it.filter { c -> c.isDigit() || c == '-' }.take(4) },
                label = { Text(stringResource(R.string.setup_starting_score)) },
                supportingText = { Text(stringResource(R.string.setup_starting_score_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            val ready = names.all { it.isNotBlank() } && names.toSet().size == 4
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_back))
                }
                Button(
                    onClick = {
                        scope.launch {
                            // Register new names in the players registry.
                            names.forEach { n ->
                                if (players.none { it.name.equals(n, ignoreCase = true) }) {
                                    app.database.players().insert(
                                        PlayerEntity(name = n.trim(), createdAt = System.currentTimeMillis()))
                                }
                            }
                            val rulesJson = when {
                                isTrix -> {
                                    val base = when (baseGameKey) {
                                        "TRIX_COMPLEX" -> RulePresets.trixComplex()
                                        "TRIX_PARTNERSHIP" -> RulePresets.trixPartnership()
                                        "TRIX_COMPLEX_PARTNERSHIP" -> RulePresets.trixComplexPartnership()
                                        else -> RulePresets.trixNormal()
                                    }
                                    json.encodeToString(
                                        com.devsaged.lamma.domain.trix.TrixRules.serializer(),
                                        base.copy(doublingEnabled = trixDoubling))
                                }
                                else -> {
                                    val base = when (baseGameKey) {
                                        "TARNEEB_SYRIAN41" -> RulePresets.tarneebSyrian41()
                                        "TARNEEB_SYRIAN41_EXPOSED" -> RulePresets.tarneebSyrian41Exposed()
                                        "TARNEEB_EGYPTIAN" -> RulePresets.tarneebEgyptian()
                                        "TARNEEB_400" -> RulePresets.tarneeb400()
                                        "TARNEEB_CUSTOM" -> RulePresets.tarneebClassic() // edited after creation
                                        else -> RulePresets.tarneebClassic()
                                    }
                                    val target = tarneebTarget.toIntOrNull()
                                    json.encodeToString(
                                        com.devsaged.lamma.domain.tarneeb.TarneebRules.serializer(),
                                        if (target != null && target > 0) base.copy(targetScore = target) else base)
                                }
                            }
                            val id = app.gameRepository.createSession(
                                gameKey = baseGameKey,
                                family = if (isTrix) GameFamily.TRIX else GameFamily.TARNEEB,
                                rulesJson = rulesJson,
                                seats = SeatAssignment(names.map { it.trim() }),
                                kingdomOwnerSeat = if (isTrix) kingdomOwner else 0,
                            )
                            val start = startingScore.toIntOrNull() ?: 0
                            if (start != 0) {
                                app.gameRepository.session(id)?.let { s ->
                                    app.gameRepository.recordOpeningBalance(s,
                                        listOf(start, start, start, start))
                                }
                            }
                            onStart(id)
                        }
                    },
                    enabled = ready,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.action_start_session))
                }
            }
            if (!ready) {
                Text(stringResource(R.string.setup_names_required),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerNameField(
    label: String,
    value: String,
    registry: List<PlayerEntity>,
    onValue: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = value,
            onValueChange = onValue,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(),
        )
        ExposedDropdownMenu(expanded = expanded && registry.isNotEmpty(),
            onDismissRequest = { expanded = false }) {
            registry.forEach { p ->
                DropdownMenuItem(text = { Text(p.name) }, onClick = {
                    onValue(p.name); expanded = false
                })
            }
        }
    }
}
