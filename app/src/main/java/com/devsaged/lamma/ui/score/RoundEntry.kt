package com.devsaged.lamma.ui.score

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.devsaged.lamma.R
import com.devsaged.lamma.domain.tarneeb.AuctionAction
import com.devsaged.lamma.domain.tarneeb.AuctionCall
import com.devsaged.lamma.domain.tarneeb.Suit
import com.devsaged.lamma.domain.tarneeb.TarneebRoundEntry
import com.devsaged.lamma.domain.tarneeb.TarneebRules
import com.devsaged.lamma.domain.tarneeb.TeamBid
import com.devsaged.lamma.domain.tarneeb.TrumpMode
import com.devsaged.lamma.domain.trix.TrixContract
import com.devsaged.lamma.domain.trix.TrixDealEntry
import com.devsaged.lamma.domain.trix.TrixGameState
import com.devsaged.lamma.domain.trix.KingResult
import com.devsaged.lamma.domain.trix.DoubledQueen
import com.devsaged.lamma.domain.validation.ValidationResult

/** Fast Trix deal entry: contract(s), then only the fields those contracts need. */
@Composable
fun TrixDealDialog(
    seats: List<String>,
    state: TrixGameState,
    onDismiss: () -> Unit,
    onSave: (TrixDealEntry) -> Unit,
    validation: ValidationResult?,
    initial: TrixDealEntry? = null,
) {
    val remaining = if (initial != null) TrixContract.entries.toSet() else {
        val next = state.rules.fixedContractOrder?.firstOrNull { it in state.remainingContracts }
        next?.let(::setOf) ?: state.remainingContracts
    }
    val selected = remember { mutableStateListOf(*initial?.contracts.orEmpty().toTypedArray()) }
    val complex = state.rules.complexEnabled

    var kingTaker by remember { mutableStateOf(initial?.king?.takerSeat ?: 0) }
    var kingDoubled by remember { mutableStateOf(initial?.king?.doubled == true) }
    var kingHolder by remember { mutableStateOf(initial?.king?.holderSeat ?: 0) }
    var kingLeader by remember { mutableStateOf(initial?.king?.leaderSeat ?: if (initial?.king?.holderLedIt == true) initial.king.holderSeat ?: -1 else -1) }
    val doubledQueens = remember { mutableStateListOf(*initial?.doubledQueens.orEmpty().toTypedArray()) }
    val dinari = remember { mutableStateListOf(*Array(4) { initial?.dinari?.getOrNull(it)?.toString().orEmpty() }) }
    val queens = remember { mutableStateListOf(*Array(4) { initial?.queens?.getOrNull(it)?.toString().orEmpty() }) }
    val tricks = remember { mutableStateListOf(*Array(4) { initial?.tricks?.getOrNull(it)?.toString().orEmpty() }) }
    val trixOrder = remember { mutableStateListOf(*Array(4) { initial?.trixOrder?.getOrNull(it) ?: -1 }) } // trixOrder[place] = seat

    @Composable
    fun contractName(c: TrixContract) = stringResource(when (c) {
        TrixContract.KING_OF_HEARTS -> R.string.contract_king
        TrixContract.DINARI -> R.string.contract_dinari
        TrixContract.BANAT -> R.string.contract_banat
        TrixContract.LTOOSH -> R.string.contract_ltoosh
        TrixContract.TRIX -> R.string.contract_trix
    })

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.entry_new_deal)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).heightIn(max = 480.dp)) {
                Text(stringResource(R.string.entry_choose_contract), style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    remaining.forEach { c ->
                        FilterChip(
                            selected = c in selected,
                            onClick = {
                                if (c in selected) selected.remove(c)
                                else {
                                    if (!complex || c == TrixContract.TRIX) { selected.clear() }
                                    if (TrixContract.TRIX in selected) selected.remove(TrixContract.TRIX)
                                    selected.add(c)
                                }
                            },
                            label = { Text(contractName(c)) },
                        )
                    }
                }
                if (TrixContract.KING_OF_HEARTS in selected) {
                    SectionLabel(stringResource(R.string.contract_king))
                    SeatPicker(stringResource(R.string.entry_king_taker), seats, kingTaker) { kingTaker = it }
                    if (state.rules.doublingEnabled) {
                        RowSwitch(stringResource(R.string.entry_doubled), kingDoubled) { kingDoubled = it }
                        if (kingDoubled) {
                            SeatPicker(stringResource(R.string.entry_king_holder), seats, kingHolder) { kingHolder = it; kingLeader = -1 }
                            if (kingHolder == kingTaker) SeatPicker(stringResource(R.string.entry_card_leader), seats, kingLeader) { kingLeader = it }
                        }
                    }
                }
                if (TrixContract.DINARI in selected) {
                    SectionLabel(stringResource(R.string.contract_dinari))
                    PerSeatNumbers(seats, dinari)
                }
                if (TrixContract.BANAT in selected) {
                    SectionLabel(stringResource(R.string.contract_banat))
                    Text(stringResource(R.string.entry_plain_queens))
                    PerSeatNumbers(seats, queens)
                    if (state.rules.doublingEnabled) {
                        doubledQueens.forEachIndexed { index, item ->
                            SectionLabel(stringResource(R.string.entry_doubled_queen, index + 1))
                            SeatPicker(stringResource(R.string.entry_card_holder), seats, item.holderSeat) { holder ->
                                doubledQueens[index] = item.copy(holderSeat = holder, holderSelfTook = holder == item.takerSeat,
                                    holderLedIt = false, leaderSeat = null)
                            }
                            SeatPicker(stringResource(R.string.entry_card_taker), seats, item.takerSeat) { taker ->
                                doubledQueens[index] = item.copy(takerSeat = taker, holderSelfTook = taker == item.holderSeat,
                                    holderLedIt = false, leaderSeat = null)
                            }
                            if (item.holderSelfTook) {
                                SeatPicker(stringResource(R.string.entry_card_leader), seats, item.leaderSeat ?: -1) { leader ->
                                    doubledQueens[index] = item.copy(leaderSeat = leader, holderLedIt = leader == item.holderSeat)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(enabled = doubledQueens.size < 4, onClick = { doubledQueens.add(DoubledQueen(-1, -1)) }) {
                                Text(stringResource(R.string.action_add_doubled_queen))
                            }
                            if (doubledQueens.isNotEmpty()) OutlinedButton(onClick = { doubledQueens.removeAt(doubledQueens.lastIndex) }) {
                                Text(stringResource(R.string.action_delete))
                            }
                        }
                    }
                }
                if (TrixContract.LTOOSH in selected) {
                    SectionLabel(stringResource(R.string.contract_ltoosh))
                    PerSeatNumbers(seats, tricks)
                }
                if (TrixContract.TRIX in selected) {
                    SectionLabel(stringResource(R.string.entry_trix_order))
                    (0..3).forEach { place ->
                        SeatPicker(
                            stringResource(R.string.entry_trix_place, place + 1),
                            seats,
                            trixOrder[place],
                        ) { trixOrder[place] = it }
                    }
                }
                ValidationView(validation)
            }
        },
        confirmButton = {
            Button(onClick = {
                val entry = TrixDealEntry(
                    contracts = selected.toSet(),
                    king = if (TrixContract.KING_OF_HEARTS in selected)
                        KingResult(takerSeat = kingTaker, doubled = kingDoubled,
                            holderSeat = if (kingDoubled) kingHolder else null,
                            holderSelfTook = kingDoubled && kingHolder == kingTaker,
                            holderLedIt = kingDoubled && kingHolder == kingTaker && kingLeader == kingHolder,
                            leaderSeat = kingLeader.takeIf { kingDoubled && kingHolder == kingTaker && it in 0..3 })
                    else null,
                    doubledQueens = if (TrixContract.BANAT in selected) doubledQueens.toList() else emptyList(),
                    dinari = if (TrixContract.DINARI in selected) dinari.map { it.toIntOrNull() ?: -1 } else null,
                    queens = if (TrixContract.BANAT in selected) queens.map { it.toIntOrNull() ?: -1 } else null,
                    tricks = if (TrixContract.LTOOSH in selected) tricks.map { it.toIntOrNull() ?: -1 } else null,
                    trixOrder = if (TrixContract.TRIX in selected) trixOrder.toList() else null,
                )
                onSave(entry)
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

/** Tarneeb round entry: team auction systems and individual-bid systems. */
@Composable
fun TarneebRoundDialog(
    seats: List<String>,
    rules: TarneebRules,
    onDismiss: () -> Unit,
    onSave: (TarneebRoundEntry) -> Unit,
    validation: ValidationResult?,
    initial: TarneebRoundEntry? = null,
) {
    var redeal by remember { mutableStateOf(initial?.redeal == true) }
    val tricks = remember { mutableStateListOf(*Array(4) { initial?.tricks?.getOrNull(it)?.toString().orEmpty() }) }
    val bids = remember { mutableStateListOf(*Array(4) { initial?.bids?.getOrNull(it)?.toString().orEmpty() }) }
    var bidderSeat by remember { mutableStateOf(initial?.teamBid?.bidderSeat ?: 0) }
    var teamBid by remember { mutableStateOf(initial?.teamBid?.bid?.toString().orEmpty()) }
    var trumpSuit by remember { mutableStateOf(initial?.teamBid?.trumpSuit ?: Suit.HEARTS) }
    var sun by remember { mutableStateOf(initial?.teamBid?.sun == true) }
    val outOfCall = remember { mutableStateListOf(*initial?.outOfCallSeats.orEmpty().toTypedArray()) }
    val auction = remember { mutableStateListOf(*initial?.auction.orEmpty().toTypedArray()) }
    var captureAuction by remember { mutableStateOf(auction.isNotEmpty()) }
    var reachedTen by remember { mutableStateOf(initial?.teamBid?.auctionReachedTen == true) }
    var exposedTrump by remember { mutableStateOf(initial?.recordedTrump) }
    var multiplier by remember { mutableStateOf(initial?.teamBid?.multiplier ?: 1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.entry_new_round)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).heightIn(max = 480.dp)) {
                if (rules.minTotalBids != null) {
                    RowSwitch(stringResource(R.string.entry_redeal), redeal) { redeal = it }
                }
                if (!redeal || rules.individualBidding) {
                    if (rules.individualBidding) {
                        SectionLabel(stringResource(R.string.entry_bids))
                        PerSeatNumbers(seats, bids)
                        if (!redeal && rules.trumpMode == TrumpMode.EXPOSED_CARD) {
                            SuitPicker(exposedTrump) { exposedTrump = it }
                        }
                        rules.minTotalBids?.let {
                            Text(stringResource(R.string.entry_min_total, it),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        SectionLabel(stringResource(R.string.entry_winning_bid))
                        if (rules.outOfCallEnabled) {
                            Text(stringResource(R.string.entry_out_of_call))
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                seats.forEachIndexed { seat, name -> FilterChip(seat in outOfCall, {
                                    if (seat in outOfCall) outOfCall.remove(seat) else outOfCall.add(seat)
                                }, { Text(name) }) }
                            }
                        }
                        SeatPicker(stringResource(R.string.entry_bidder), seats, bidderSeat) { bidderSeat = it }
                        OutlinedTextField(
                            value = teamBid,
                            onValueChange = { teamBid = it.filter(Char::isDigit).take(2) },
                            label = { Text(stringResource(R.string.entry_bid_value)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (rules.thirteenRequiresBiddingReached10 && teamBid.toIntOrNull() == 13) {
                            RowSwitch(stringResource(R.string.entry_reached_ten), reachedTen) { reachedTen = it }
                        }
                        when (rules.trumpMode) {
                            TrumpMode.BIDDER_CHOOSES -> SuitPicker(trumpSuit) { trumpSuit = it }
                            TrumpMode.BID_INCLUDES_SUIT_OR_SUN -> {
                                RowSwitch(stringResource(R.string.entry_sun), sun) { sun = it }
                                if (!sun) SuitPicker(trumpSuit) { trumpSuit = it }
                            }
                            else -> Unit
                        }
                        RowSwitch(stringResource(R.string.entry_auction_history), captureAuction) { captureAuction = it }
                        if (captureAuction) AuctionEditor(rules, seats, auction)
                        if (rules.doubleRedoubleEnabled) {
                            SectionLabel(stringResource(R.string.entry_multiplier))
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(1, 2, 4).forEach { m ->
                                    FilterChip(selected = multiplier == m, onClick = { multiplier = m },
                                        label = { Text("x$m") })
                                }
                            }
                        }
                    }
                    if (!redeal) {
                        SectionLabel(stringResource(R.string.entry_tricks))
                        PerSeatNumbers(seats, tricks)
                    }
                }
                ValidationView(validation)
            }
        },
        confirmButton = {
            Button(onClick = {
                val tricksInt = tricks.map { it.toIntOrNull() ?: -1 }
                val entry = if (redeal) {
                    TarneebRoundEntry(bids = bids.map { it.toIntOrNull() ?: -1 }, tricks = listOf(0, 0, 0, 0), redeal = true)
                } else if (rules.individualBidding) {
                    TarneebRoundEntry(bids = bids.map { it.toIntOrNull() ?: -1 }, tricks = tricksInt, recordedTrump = exposedTrump)
                } else {
                    TarneebRoundEntry(
                        teamBid = TeamBid(
                            bidderSeat = bidderSeat,
                            bid = teamBid.toIntOrNull() ?: -1,
                            trumpSuit = if (sun) null else trumpSuit,
                            sun = sun,
                            multiplier = multiplier,
                            auctionReachedTen = reachedTen,
                        ),
                        tricks = tricksInt,
                        auction = if (captureAuction) auction.toList() else emptyList(),
                        outOfCallSeats = outOfCall.toSet(),
                    )
                }
                onSave(entry)
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
}

@Composable
private fun SeatPicker(label: String, seats: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodyMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        seats.forEachIndexed { i, n ->
            FilterChip(selected = selected == i, onClick = { onSelect(i) }, label = { Text(n) })
        }
    }
}

@Composable
private fun SuitPicker(selected: Suit?, onSelect: (Suit) -> Unit) {
    Text(stringResource(R.string.entry_trump), style = MaterialTheme.typography.bodyMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Suit.entries.forEach { s ->
            FilterChip(selected = selected == s, onClick = { onSelect(s) }, label = {
                Text(stringResource(when (s) {
                    Suit.CLUBS -> R.string.suit_clubs
                    Suit.DIAMONDS -> R.string.suit_diamonds
                    Suit.HEARTS -> R.string.suit_hearts
                    Suit.SPADES -> R.string.suit_spades
                }))
            })
        }
    }
}

@Composable
private fun PerSeatNumbers(seats: List<String>, values: androidx.compose.runtime.snapshots.SnapshotStateList<String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        seats.forEachIndexed { i, n ->
            OutlinedTextField(
                value = values[i],
                onValueChange = { values[i] = it.filter(Char::isDigit).take(2) },
                label = { Text(n, maxLines = 1) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RowSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun ValidationView(validation: ValidationResult?) {
    if (validation == null || validation.isValid) return
    val ar = LocalConfiguration.current.locales[0].language == "ar"
    Column(Modifier.padding(top = 8.dp)) {
        validation.errors.forEach { issue ->
            Text(
                if (ar) "${issue.messageAr}. ${issue.fixHintAr}" else "${issue.messageEn}. ${issue.fixHintEn}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        validation.warnings.forEach { issue ->
            Text(
                if (ar) issue.messageAr else issue.messageEn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.tertiary,
            )
        }
    }
}

@Composable
private fun AuctionEditor(rules: TarneebRules, seats: List<String>, calls: MutableList<AuctionCall>) {
    var actor by remember { mutableStateOf(-1) }
    var action by remember { mutableStateOf(AuctionAction.BID) }
    var amount by remember { mutableStateOf("") }
    var suit by remember { mutableStateOf<Suit?>(null) }
    var sun by remember { mutableStateOf(false) }
    val namedSuit = rules.trumpMode == TrumpMode.BID_INCLUDES_SUIT_OR_SUN
    val actions = if (rules.doubleRedoubleEnabled) AuctionAction.entries else listOf(AuctionAction.BID, AuctionAction.PASS)
    val labels = mapOf(AuctionAction.BID to R.string.entry_bid_value, AuctionAction.PASS to R.string.auction_pass,
        AuctionAction.DOUBLE to R.string.auction_double, AuctionAction.REDOUBLE to R.string.auction_redouble)
    calls.forEachIndexed { index, call ->
        val name = seats.getOrNull(call.seat).orEmpty()
        val description = stringResource(labels.getValue(call.action))
        Text(stringResource(R.string.auction_line, index + 1, name, description, call.value?.toString().orEmpty()))
    }
    if (calls.isNotEmpty()) OutlinedButton(onClick = { calls.removeAt(calls.lastIndex) }) {
        Text(stringResource(R.string.auction_remove))
    }
    SeatPicker(stringResource(R.string.auction_actor), seats, actor) { actor = it }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        actions.forEach { candidate -> FilterChip(action == candidate, { action = candidate }, {
            Text(stringResource(labels.getValue(candidate)))
        }) }
    }
    if (action == AuctionAction.BID) {
        OutlinedTextField(amount, { amount = it.filter(Char::isDigit).take(2) },
            label = { Text(stringResource(R.string.entry_bid_value)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        if (namedSuit) {
            RowSwitch(stringResource(R.string.entry_sun), sun) { sun = it }
            if (!sun) SuitPicker(suit) { suit = it }
        }
    }
    val value = amount.toIntOrNull()
    val valid = actor in 0..3 && (action != AuctionAction.BID || (value != null && rules.isBiddable(value) &&
        (!namedSuit || sun || suit != null)))
    OutlinedButton(enabled = valid && calls.size < 65, onClick = {
        calls.add(AuctionCall(actor, action,
            value.takeIf { action == AuctionAction.BID }, suit.takeIf { action == AuctionAction.BID && namedSuit && !sun },
            action == AuctionAction.BID && namedSuit && sun))
        actor = -1; amount = ""; suit = null; sun = false
    }) { Text(stringResource(R.string.auction_add)) }
}
