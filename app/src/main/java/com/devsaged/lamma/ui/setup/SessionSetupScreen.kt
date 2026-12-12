package com.devsaged.lamma.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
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
import com.devsaged.lamma.data.db.RuleSetEntity
import com.devsaged.lamma.domain.tarneeb.TarneebRules
import com.devsaged.lamma.domain.tarneeb.QualifiedTieBreak
import com.devsaged.lamma.domain.trix.TrixContract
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

    val game = gameCatalog.firstOrNull { gameKey == it.key } ?: gameCatalog.first()
    val isTrix = game.family == "TRIX"
    val isPartnership = gameKey.contains("PARTNERSHIP") || !isTrix
    val baseGameKey = game.key
    val custom = baseGameKey == "TARNEEB_CUSTOM"
    val savedRules by app.database.ruleSets().observeAll().collectAsState(initial = emptyList())
    val choices = remember { listOf(RulePresets.tarneebClassic(), RulePresets.tarneebSyrian41(),
        RulePresets.tarneebSyrian41Exposed(), RulePresets.tarneebEgyptian(), RulePresets.tarneeb400()) }
    var customBase by remember { mutableStateOf<TarneebRules?>(null) }
    var customName by remember { mutableStateOf("") }
    var customMin by remember { mutableStateOf("") }
    var customKaboot by remember { mutableStateOf("") }
    var customKaboot13 by remember { mutableStateOf("") }
    val customValues = remember { mutableStateListOf<String>().apply { repeat(12) { add("") } } }
    var customActual by remember { mutableStateOf(false) }
    var customDefense by remember { mutableStateOf(false) }
    var customPartner by remember { mutableStateOf(false) }
    var customDecisive by remember { mutableStateOf(false) }
    var customTie by remember { mutableStateOf(QualifiedTieBreak.TEAM_TOTAL) }
    fun chooseCustom(base: TarneebRules, name: String = "") {
        customBase = base; customName = name
        customMin = (base.minTotalBids ?: 0).toString()
        for (bid in 2..13) customValues[bid - 2] = if (base.isBiddable(bid)) base.bidValue(bid).toString() else ""
        customActual = base.madeScoresActualTricks; customDefense = base.defendersScoreTricksWhenBroken
        customPartner = base.partnerMustBePositiveToWin; customDecisive = base.bid13DecidesGame
        customTie = base.qualifiedTieBreak
        customKaboot = base.kabootValue.toString(); customKaboot13 = base.kabootWhenBid13.toString()
    }

    val names = remember { mutableStateListOf("", "", "", "") }
    var kingdomOwner by remember { mutableStateOf<Int?>(null) }
    val openingScores = remember { mutableStateListOf("0", "0", "0", "0") }
    fun reorderSeats(order: List<Int>) {
        val oldNames = names.toList()
        val oldScores = openingScores.toList()
        val previousOwner = kingdomOwner
        for ((newSeat, oldSeat) in order.withIndex()) {
            names[newSeat] = oldNames[oldSeat]
            openingScores[newSeat] = oldScores[oldSeat]
        }
        kingdomOwner = previousOwner?.let(order::indexOf)
    }
    var firstRound by remember { mutableStateOf("1") }
    var creating by remember { mutableStateOf(false) }

    // Editable rule fields (review before the session starts, per the house rules).
    var tarneebTarget by remember { mutableStateOf("") }
    var trixDoubling by remember { mutableStateOf<Boolean?>(null) }
    var worstLoses by remember { mutableStateOf<Boolean?>(null) }
    var swappedPenalties by remember { mutableStateOf<Boolean?>(null) }
    var fixedOrder by remember { mutableStateOf<Boolean?>(null) }
    var firstKingdom by remember { mutableStateOf(1) }
    val alreadyPlayed = remember { mutableStateListOf<TrixContract>() }
    val documentedOrder = listOf(TrixContract.TRIX, TrixContract.BANAT, TrixContract.KING_OF_HEARTS, TrixContract.DINARI, TrixContract.LTOOSH)
    val canFixOrder = isTrix && !baseGameKey.contains("COMPLEX")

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
                    onValue = { names[i] = it.take(40) },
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
                        if (names.all { it.isNotBlank() }) {
                            OutlinedButton(onClick = {
                                reorderSeats(listOf(0, 2, 1, 3))
                            }) { Text(stringResource(R.string.setup_swap_partners)) }
                            OutlinedButton(onClick = {
                                reorderSeats(listOf(1, 2, 3, 0))
                            }) { Text(stringResource(R.string.setup_rotate_seats)) }
                        }
                    }
                }
            }
            if (isTrix) {
                Text(stringResource(R.string.setup_choose_kingdom))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (kingdom in 1..4) FilterChip(kingdom == firstKingdom, { firstKingdom = kingdom }, { Text(kingdom.toString()) })
                }
                Text(stringResource(R.string.setup_kingdom_owner), style = MaterialTheme.typography.titleMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    names.forEachIndexed { i, n ->
                        FilterChip(
                            selected = kingdomOwner == i,
                            onClick = { kingdomOwner = i },
                            label = { Text(n.ifBlank { "${i + 1}" }) },
                        )
                    }
                }
                Text(stringResource(R.string.setup_trix_doubling))
                RuleChoice(trixDoubling, { trixDoubling = it })
                Text(stringResource(R.string.setup_trix_penalties))
                RuleChoice(swappedPenalties, { swappedPenalties = it }, R.string.trix_swapped_penalties, R.string.trix_standard_penalties)
                if (canFixOrder) {
                    Text(stringResource(R.string.setup_trix_order))
                    RuleChoice(fixedOrder, { fixedOrder = it; alreadyPlayed.clear() }, R.string.trix_jordan_order, R.string.trix_free_order)
                }
                Text(stringResource(R.string.setup_played_contracts))
                val labels = mapOf(TrixContract.TRIX to R.string.contract_trix, TrixContract.BANAT to R.string.contract_banat,
                    TrixContract.KING_OF_HEARTS to R.string.contract_king, TrixContract.DINARI to R.string.contract_dinari,
                    TrixContract.LTOOSH to R.string.contract_ltoosh)
                val contractOptions = if (fixedOrder == true) documentedOrder else TrixContract.entries
                contractOptions.forEachIndexed { index, contract ->
                    FilterChip(contract in alreadyPlayed, {
                        if (fixedOrder == true) {
                            val count = if (alreadyPlayed.size == index + 1) index else index + 1
                            alreadyPlayed.clear(); alreadyPlayed.addAll(documentedOrder.take(count))
                        } else if (contract in alreadyPlayed) alreadyPlayed.remove(contract)
                        else if (alreadyPlayed.size < 4) alreadyPlayed.add(contract)
                    }, { Text(stringResource(labels.getValue(contract))) }, enabled = fixedOrder != true || index < 4)
                }
                if (isPartnership) {
                    Text(stringResource(R.string.setup_partnership_rule))
                    RuleChoice(worstLoses, { worstLoses = it }, R.string.rule_worst, R.string.rule_sum)
                }
            } else {
                if (custom) {
                    Text(stringResource(R.string.custom_base), style = MaterialTheme.typography.titleMedium)
                    val keys = listOf("TARNEEB_CLASSIC", "TARNEEB_SYRIAN41", "TARNEEB_SYRIAN41_EXPOSED", "TARNEEB_EGYPTIAN", "TARNEEB_400")
                    choices.forEachIndexed { i, options ->
                        FilterChip(selected = customBase == options, onClick = {
                            chooseCustom(options); tarneebTarget = options.targetScore.toString()
                        }, label = { Text(stringResource(gameCatalog.first { it.key == keys[i] }.titleRes)) })
                    }
                    savedRules.filter { it.family == "TARNEEB" }.forEach { stored ->
                        FilterChip(selected = customName == stored.name, onClick = {
                            runCatching { json.decodeFromString(TarneebRules.serializer(), stored.rulesJson) }.getOrNull()?.let {
                                chooseCustom(it, stored.name); tarneebTarget = it.targetScore.toString()
                            }
                        }, label = { Text(stored.name) })
                    }
                    if (customBase != null) {
                        OutlinedTextField(value = customName, onValueChange = { customName = it.take(40) },
                            label = { Text(stringResource(R.string.custom_name)) }, modifier = Modifier.fillMaxWidth())
                        if (customBase?.individualBidding == true) {
                            RuleNumber(customMin, { customMin = it }, R.string.custom_bid_total)
                            Text(stringResource(R.string.custom_partner_positive))
                            RuleChoice(customPartner, { customPartner = it })
                            Text(stringResource(R.string.custom_decisive_thirteen))
                            RuleChoice(customDecisive, { customDecisive = it })
                            Text(stringResource(R.string.custom_tie_rule))
                            val labels = listOf(R.string.custom_tie_total, R.string.custom_tie_leader, R.string.custom_tie_leader_team)
                            QualifiedTieBreak.entries.forEachIndexed { i, choice ->
                                FilterChip(customTie == choice, { customTie = choice }, { Text(stringResource(labels[i])) })
                            }
                        } else {
                            Text(stringResource(R.string.custom_actual_tricks))
                            RuleChoice(customActual, { customActual = it })
                            Text(stringResource(R.string.custom_defenders_score))
                            RuleChoice(customDefense, { customDefense = it })
                            RuleNumber(customKaboot, { customKaboot = it }, R.string.custom_kaboot)
                            RuleNumber(customKaboot13, { customKaboot13 = it }, R.string.custom_kaboot_13)
                        }
                        Text(stringResource(R.string.custom_bid_values))
                        for (bid in (customBase?.minBid ?: 2)..13) {
                            OutlinedTextField(customValues[bid - 2], { customValues[bid - 2] = it.filter(Char::isDigit).take(3) },
                                label = { Text(stringResource(R.string.custom_bid_points, bid)) }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                if (baseGameKey == "TARNEEB_EGYPTIAN" || customBase?.systemName == "EGYPTIAN") {
                    Text(stringResource(R.string.setup_masrawy_reference), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                RuleNumber(firstRound, { firstRound = it }, R.string.setup_starting_round)
                OutlinedTextField(
                    value = tarneebTarget,
                    onValueChange = { tarneebTarget = it.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.setup_target_score)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(stringResource(R.string.setup_starting_score), style = MaterialTheme.typography.titleSmall)
            for (seat in 0..3) {
                OutlinedTextField(value = openingScores[seat], onValueChange = { value ->
                    openingScores[seat] = value.filterIndexed { index, c -> c.isDigit() || (index == 0 && c == '-') }.take(5)
                }, label = { Text(names[seat].ifBlank { stringResource(R.string.setup_player_n, seat + 1) }) },
                    modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(4.dp))
            val valueTable = (2..13).mapNotNull { bid ->
                customValues[bid - 2].toIntOrNull()?.takeIf { it > 0 }?.let { bid to it }
            }.toMap()
            val customValid = !custom || (customBase != null && customName.isNotBlank() && valueTable.isNotEmpty() &&
                (!customDecisive || 13 in valueTable) &&
                (tarneebTarget.toIntOrNull() ?: 0) > 0 &&
                if (customBase?.individualBidding == true) (customMin.toIntOrNull() ?: -1) in 0..52
                else (customKaboot.toIntOrNull() ?: 0) > 0 && (customKaboot13.toIntOrNull() ?: 0) > 0)
            val rulesReady = if (isTrix) kingdomOwner != null && trixDoubling != null && swappedPenalties != null &&
                (!canFixOrder || fixedOrder != null) && (!isPartnership || worstLoses != null) else customValid
            val scoresValid = openingScores.all { it.toIntOrNull()?.let { value -> value in -9999..9999 } == true } &&
                (isTrix || (customBase?.individualBidding ?: (baseGameKey in setOf("TARNEEB_SYRIAN41", "TARNEEB_SYRIAN41_EXPOSED", "TARNEEB_400"))) ||
                    (openingScores[0].toIntOrNull() == openingScores[2].toIntOrNull() && openingScores[1].toIntOrNull() == openingScores[3].toIntOrNull()))
            val roundValid = isTrix || (firstRound.toIntOrNull() ?: 0) in 1..999
            val ready = !creating && roundValid && scoresValid && rulesReady && names.all { it.isNotBlank() } && names.map { it.trim().lowercase() }.toSet().size == 4
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_back))
                }
                Button(
                    onClick = {
                        creating = true
                        scope.launch {
                            try {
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
                                        base.copy(doublingEnabled = trixDoubling == true, partnershipWorstLoses = worstLoses == true,
                                            dinariPerCard = if (swappedPenalties == true) -15 else -10,
                                            ltooshPerTrick = if (swappedPenalties == true) -10 else -15,
                                            fixedContractOrder = if (fixedOrder == true) documentedOrder else null,
                                            firstKingdom = firstKingdom, firstKingdomPlayed = alreadyPlayed.toSet()))
                                }
                                else -> {
                                    val base = when (baseGameKey) {
                                        "TARNEEB_SYRIAN41" -> RulePresets.tarneebSyrian41()
                                        "TARNEEB_SYRIAN41_EXPOSED" -> RulePresets.tarneebSyrian41Exposed()
                                        "TARNEEB_EGYPTIAN" -> RulePresets.tarneebEgyptian()
                                        "TARNEEB_400" -> RulePresets.tarneeb400()
                                        "TARNEEB_CUSTOM" -> checkNotNull(customBase)
                                        else -> RulePresets.tarneebClassic()
                                    }
                                    val target = tarneebTarget.toIntOrNull()
                                    val resolved = if (custom) base.copy(
                                        targetScore = checkNotNull(target),
                                        minTotalBids = customMin.toIntOrNull()?.takeIf { base.individualBidding && it > 0 },
                                        systemName = "CUSTOM",
                                        bidValueTable = valueTable,
                                        forbiddenBids = (base.minBid..13).filterNot(valueTable::containsKey).toSet(),
                                        madeScoresActualTricks = customActual,
                                        defendersScoreTricksWhenBroken = customDefense,
                                        partnerMustBePositiveToWin = customPartner,
                                        bid13DecidesGame = customDecisive,
                                        onlyOneBidder13 = customDecisive || base.onlyOneBidder13,
                                        qualifiedTieBreak = customTie,
                                        kabootValue = customKaboot.toIntOrNull() ?: base.kabootValue,
                                        kabootWhenBid13 = customKaboot13.toIntOrNull() ?: base.kabootWhenBid13,
                                    ) else if (target != null && target > 0) base.copy(targetScore = target) else base
                                    val encoded = json.encodeToString(TarneebRules.serializer(), resolved)
                                    if (custom && savedRules.none { it.name == customName.trim() && it.rulesJson == encoded }) {
                                        app.database.ruleSets().insert(RuleSetEntity(name = customName.trim(), family = "TARNEEB",
                                            rulesJson = encoded, createdAt = System.currentTimeMillis()))
                                    }
                                    encoded
                                }
                            }
                            val id = app.gameRepository.createSession(
                                gameKey = baseGameKey,
                                family = if (isTrix) GameFamily.TRIX else GameFamily.TARNEEB,
                                rulesJson = rulesJson,
                                seats = SeatAssignment(names.map { it.trim() }),
                                kingdomOwnerSeat = if (isTrix) checkNotNull(kingdomOwner) else 0,
                                openingBalances = openingScores.map { it.toInt() },
                                startingRound = if (isTrix) 1 else firstRound.toInt(),
                            )
                            onStart(id)
                            } finally { creating = false }
                        }
                    },
                    enabled = ready,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.action_start_session))
                }
            }
            if (!roundValid) Text(stringResource(R.string.setup_round_invalid), color = MaterialTheme.colorScheme.error)
            if (!scoresValid) Text(stringResource(R.string.setup_opening_invalid), color = MaterialTheme.colorScheme.error)
            if (!rulesReady) Text(stringResource(R.string.setup_rules_required))
            if (names.any { it.isBlank() } || names.map { it.trim().lowercase() }.toSet().size != 4) {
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

@Composable
private fun RuleChoice(selected: Boolean?, onChange: (Boolean) -> Unit,
    yes: Int = R.string.rule_enabled, no: Int = R.string.rule_disabled) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected == true, { onChange(true) }, { Text(stringResource(yes)) })
        FilterChip(selected == false, { onChange(false) }, { Text(stringResource(no)) })
    }
}

@Composable
private fun RuleNumber(value: String, update: (String) -> Unit, label: Int) {
    OutlinedTextField(value, { update(it.filter(Char::isDigit).take(3)) },
        label = { Text(stringResource(label)) }, modifier = Modifier.fillMaxWidth())
}
