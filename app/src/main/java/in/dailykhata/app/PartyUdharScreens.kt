package com.dailykhata.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun PartyManagementScreen(dao: KhataDao, repository: KhataRepository, onOpenUdhar: () -> Unit = {}, onOpenLedger: () -> Unit = {}, modifier: Modifier = Modifier) {
    val parties by dao.observeParties().collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<Party?>(null) }
    var show by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    Column(modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.party_management), style = MaterialTheme.typography.headlineSmall)
            Button(onClick = { editing = null; name = ""; mobile = ""; error = ""; show = true }) { Text(stringResource(R.string.new_party)) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onOpenUdhar, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.open_udhar))
            }
            OutlinedButton(onClick = onOpenLedger, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.open_ledger))
            }
        }
        LazyColumn {
            items(parties, key = { it.id }) { party ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(party.name, style = MaterialTheme.typography.titleMedium)
                            Text(party.mobile.ifBlank { stringResource(R.string.no_mobile) })
                        }
                        TextButton(onClick = { editing = party; name = party.name; mobile = party.mobile; error = ""; show = true }) { Text(stringResource(R.string.change)) }
                        TextButton(onClick = { scope.launch { runCatching { dao.deleteParty(party) }.onFailure { error = "इस पार्टी से उधार रिकॉर्ड जुड़े हैं; पहले रिकॉर्ड निपटाएँ" } } }) { Text(stringResource(R.string.remove)) }
                    }
                }
            }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    }
    if (show) AlertDialog(
        onDismissRequest = { show = false },
        title = { Text(if (editing == null) stringResource(R.string.new_party) else stringResource(R.string.change)) },
        text = { Column {
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.party_name)) })
            OutlinedTextField(mobile, { mobile = it }, label = { Text(stringResource(R.string.mobile_optional)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { TextButton(onClick = {
            scope.launch {
                runCatching {
                    if (editing == null) repository.addParty(name, mobile)
                    else repository.updateParty(editing!!, name, mobile, editing!!.notes)
                }.onSuccess { show = false }.onFailure { error = it.message ?: "सेव नहीं हुआ" }
            }
        }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = { show = false }) { Text(stringResource(R.string.cancel)) } }
    )
}

@Composable
fun UdharManagementScreen(dao: KhataDao, repository: KhataRepository, modifier: Modifier = Modifier) {
    val parties by dao.observeParties().collectAsStateWithLifecycle(emptyList())
    val records by dao.observeAllUdhar().collectAsStateWithLifecycle(emptyList())
    val appSettings by dao.observeSettings().collectAsStateWithLifecycle(emptyList())
    val speechEnabled = appSettings.firstOrNull { it.key == "speech_alerts" }?.value != "false"
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    var partyId by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("UDHAR_GIVEN") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var repaymentFor by remember { mutableStateOf<UdharRecord?>(null) }
    var repaymentAmount by remember { mutableStateOf("") }
    var editingRepayment by remember { mutableStateOf<Repayment?>(null) }
    var editRepaymentAmount by remember { mutableStateOf("") }
    var deletingRepayment by remember { mutableStateOf<Repayment?>(null) }
    Column(modifier.fillMaxSize().padding(12.dp)) {
        Text(stringResource(R.string.udhar_payment), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.choose_party))
        parties.forEach { p -> FilterChip(selected = partyId == p.id.toString(), onClick = { partyId = p.id.toString() }, label = { Text(p.name) }) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = kind == "UDHAR_GIVEN", onClick = { kind = "UDHAR_GIVEN" }, label = { Text(stringResource(R.string.udhar_given)) })
            FilterChip(selected = kind == "UDHAR_TAKEN", onClick = { kind = "UDHAR_TAKEN" }, label = { Text(stringResource(R.string.udhar_taken)) })
        }
        OutlinedTextField(amount, { amount = it }, label = { Text(stringResource(R.string.amount)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.description)) })
        Button(onClick = {
            val id = partyId.toLongOrNull()
            val paise = MoneyInput.parsePaise(amount)
            if (id == null || paise == null || paise <= 0) error = "पार्टी और सही राशि चुनें"
            else scope.launch {
                runCatching { repository.addUdhar(id, kind, paise, note = note) }
                    .onSuccess { val p = parties.firstOrNull { it.id == id }; if (p != null) { ShareHelper.shareUdhar(context, kind, p.name, paise, paise); if (speechEnabled && kind == "UDHAR_TAKEN") TransactionSpeech.speak(context, "उधार लिया गया ${paise / 100.0} रुपये") }; amount = ""; note = ""; error = "" }
                    .onFailure { error = it.message ?: "उधार सेव नहीं हुआ" }
            }
        }) { Text(stringResource(R.string.save_udhar)) }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Divider(Modifier.padding(vertical = 8.dp))
        Text(stringResource(R.string.udhar_records), style = MaterialTheme.typography.titleLarge)
        LazyColumn {
            items(records, key = { it.id }) { record ->
                val party = parties.firstOrNull { it.id == record.partyId }?.name ?: "Party #${record.partyId}"
                val direction = stringResource(if (record.kind == "UDHAR_GIVEN") R.string.udhar_given else R.string.udhar_taken)
                val repayments by dao.observeRepayments(record.id).collectAsStateWithLifecycle(emptyList())
                val paid = repayments.sumOf { it.amountPaise }
                val remaining = record.amountPaise - paid
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(10.dp)) {
                        Text("$party • $direction", style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.original_amount) + " " + "%.2f".format(record.amountPaise / 100.0) + " • " + record.status)
                        Text(stringResource(R.string.paid_remaining, paid / 100.0, remaining / 100.0))
                        Text(record.note)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { TextButton(onClick = { ShareHelper.shareUdhar(context, record.kind, party, record.amountPaise, remaining) }) { Text("हिंदी संदेश") }; TextButton(onClick = { ShareHelper.shareUdharEnglish(context, record.kind, party, record.amountPaise, remaining) }) { Text("English message") } }
                        repayments.forEach { payment ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stringResource(R.string.payment_amount_mode, payment.amountPaise / 100.0, payment.paymentMode), modifier = Modifier.weight(1f))
                                TextButton(onClick = { editingRepayment = payment; editRepaymentAmount = "%.2f".format(payment.amountPaise / 100.0) }) { Text(stringResource(R.string.change)) }
                                TextButton(onClick = { deletingRepayment = payment }) { Text(stringResource(R.string.remove)) }
                                Row { TextButton(onClick = { ShareHelper.shareUdhar(context, if (record.kind == "UDHAR_GIVEN") "REPAYMENT_IN" else "REPAYMENT_OUT", party, payment.amountPaise, remaining) }) { Text("हिंदी") }; TextButton(onClick = { ShareHelper.shareUdharEnglish(context, if (record.kind == "UDHAR_GIVEN") "REPAYMENT_IN" else "REPAYMENT_OUT", party, payment.amountPaise, remaining) }) { Text("English") } }
                            }
                        }
                        if (remaining > 0L) TextButton(onClick = { repaymentFor = record; repaymentAmount = "" }) { Text(if (record.kind == "UDHAR_GIVEN") stringResource(R.string.record_collection) else stringResource(R.string.record_payment)) }
                    }
                }
            }
        }
    }
    editingRepayment?.let { payment ->
        AlertDialog(
            onDismissRequest = { editingRepayment = null },
            title = { Text(stringResource(R.string.change_payment)) },
            text = { OutlinedTextField(editRepaymentAmount, { editRepaymentAmount = it }, label = { Text(stringResource(R.string.new_amount)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)) },
            confirmButton = { TextButton(onClick = {
                val paise = MoneyInput.parsePaise(editRepaymentAmount)
                if (paise == null || paise <= 0) error = "सही राशि लिखें"
                else scope.launch {
                    runCatching { repository.editRepayment(payment.id, paise, payment.paymentMode, payment.note) }
                        .onSuccess { editingRepayment = null; error = "" }
                        .onFailure { error = it.message ?: "भुगतान अपडेट नहीं हुआ" }
                }
            }) { Text(stringResource(R.string.update)) } },
            dismissButton = { TextButton(onClick = { editingRepayment = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    deletingRepayment?.let { payment ->
        AlertDialog(
            onDismissRequest = { deletingRepayment = null },
            title = { Text(stringResource(R.string.delete_payment)) },
            text = { Text(stringResource(R.string.delete_payment_text)) },
            confirmButton = { TextButton(onClick = {
                scope.launch {
                    runCatching { repository.deleteRepayment(payment.id) }
                        .onSuccess { deletingRepayment = null; error = "" }
                        .onFailure { error = it.message ?: "भुगतान नहीं हटाया गया" }
                }
            }) { Text(stringResource(R.string.remove)) } },
            dismissButton = { TextButton(onClick = { deletingRepayment = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    repaymentFor?.let { record ->
        AlertDialog(
            onDismissRequest = { repaymentFor = null },
            title = { Text(stringResource(R.string.payment_collection)) },
            text = { OutlinedTextField(repaymentAmount, { repaymentAmount = it }, label = { Text(stringResource(R.string.amount)) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)) },
            confirmButton = { TextButton(onClick = {
                val paise = MoneyInput.parsePaise(repaymentAmount)
                if (paise == null || paise <= 0) error = "सही राशि लिखें"
                else scope.launch {
                    runCatching { repository.addRepayment(record.id, paise, "CASH") }
                        .onSuccess { if (speechEnabled && record.kind == "UDHAR_GIVEN") TransactionSpeech.speak(context, "उधार का भुगतान प्राप्त हुआ ${paise / 100.0} रुपये") ; repaymentFor = null; error = "" }
                        .onFailure { error = it.message ?: "भुगतान सेव नहीं हुआ" }
                }
            }) { Text(stringResource(R.string.save)) } },
            dismissButton = { TextButton(onClick = { repaymentFor = null }) { Text("रद्द") } }
        )
    }
}
