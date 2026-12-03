package com.dailykhata.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun PartyLedgerScreen(dao: KhataDao, modifier: Modifier = Modifier) {
    val parties by dao.observeParties().collectAsStateWithLifecycle(emptyList())
    val context = LocalContext.current
    val today = java.time.LocalDate.now()
    var startText by remember { mutableStateOf(today.withDayOfMonth(1).toString()) }
    var endText by remember { mutableStateOf(today.toString()) }
    var rangeRows by remember { mutableStateOf<List<KhataTransaction>?>(null) }
    var rangeError by remember { mutableStateOf("") }
    var shareText by remember { mutableStateOf("") }
    var shareOpen by remember { mutableStateOf(false) }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    val selected = parties.firstOrNull { it.id == selectedId } ?: parties.firstOrNull()
    val partyId = selected?.id ?: -1L
    val udhar by dao.observeUdharForParty(partyId).collectAsStateWithLifecycle(emptyList())
    val transactions by (selected?.let { dao.observeTransactionsForParty(it.name) }
        ?: kotlinx.coroutines.flow.flowOf(emptyList())).collectAsStateWithLifecycle(emptyList())
    val recovered by dao.observePartyRecovered(partyId).collectAsStateWithLifecycle(0L)
    val paid by dao.observePartyPaid(partyId).collectAsStateWithLifecycle(0L)
    val given = udhar.filter { it.kind == "UDHAR_GIVEN" }.sumOf { it.amountPaise }
    val taken = udhar.filter { it.kind == "UDHAR_TAKEN" }.sumOf { it.amountPaise }
    Column(modifier.fillMaxSize().padding(12.dp)) {
        Text(stringResource(R.string.party_ledger), style = MaterialTheme.typography.headlineSmall)
        if (parties.isEmpty()) {
            Text(stringResource(R.string.party_first_add), modifier = Modifier.padding(16.dp))
        } else {
            parties.forEach { party ->
                FilterChip(selected = selected?.id == party.id, onClick = { selectedId = party.id }, label = { Text(party.name) })
            }
            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(selected?.name.orEmpty(), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.total_credit_given,"%.2f".format(given / 100.0)))
                    Text(stringResource(R.string.total_credit_taken,"%.2f".format(taken / 100.0)))
                    Text(stringResource(R.string.total_recovered,"%.2f".format(recovered / 100.0)))
                    Text(stringResource(R.string.total_paid,"%.2f".format(paid / 100.0)))
                    Text(stringResource(R.string.current_receivable,"%.2f".format((given - recovered) / 100.0)))
                    Text(stringResource(R.string.current_payable,"%.2f".format((taken - paid) / 100.0)))
                    Text(stringResource(R.string.net_balance_amount,"%.2f".format(((given - recovered) - (taken - paid)) / 100.0)), style = MaterialTheme.typography.titleMedium)
                }
            }
            Text(stringResource(R.string.party_report_date), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(startText, { startText = it; rangeRows = null }, label = { Text(stringResource(R.string.start_date)) }, singleLine = true)
            OutlinedTextField(endText, { endText = it; rangeRows = null }, label = { Text(stringResource(R.string.end_date)) }, singleLine = true)
            Button(onClick = {
                runCatching {
                    KhataAnalytics.forDateRange(transactions, java.time.LocalDate.parse(startText.trim()), java.time.LocalDate.parse(endText.trim()))
                }.onSuccess { rangeRows = it; rangeError = "" }
                    .onFailure { rangeRows = null; rangeError = it.message ?: "तारीख सही लिखें" }
            }) { Text(stringResource(R.string.show_report)) }
            if (rangeError.isNotBlank()) Text(rangeError, color = MaterialTheme.colorScheme.error)
            rangeRows?.let { filtered ->
                val reportIncome = MoneyMath.total(filtered, "INCOME")
                val reportExpense = MoneyMath.total(filtered, "EXPENSE")
                Text(stringResource(R.string.period_transactions, filtered.size, reportIncome / 100.0, reportExpense / 100.0))
                OutlinedButton(onClick = {
                    shareText = listOf(
                        "DailyKhata • ${selected?.name.orEmpty()}",
                        context.getString(R.string.period_label, startText, endText),
                        context.getString(R.string.income_in_period, "%.2f".format(reportIncome / 100.0)),
                        context.getString(R.string.expense_in_period, "%.2f".format(reportExpense / 100.0)),
                        context.getString(R.string.credit_given_label, "%.2f".format(given / 100.0)),
                        context.getString(R.string.total_recovered, "%.2f".format(recovered / 100.0)),
                        context.getString(R.string.remaining_receivable, "%.2f".format((given - recovered) / 100.0)),
                        context.getString(R.string.credit_taken_label, "%.2f".format(taken / 100.0)),
                        context.getString(R.string.total_paid, "%.2f".format(paid / 100.0)),
                        context.getString(R.string.remaining_payable, "%.2f".format((taken - paid) / 100.0))
                    ).joinToString("\n")
                    shareOpen = true
                }) { Text(stringResource(R.string.share_report)) }
            }
            Text(stringResource(R.string.credit_history), style = MaterialTheme.typography.titleMedium)
            LazyColumn {
                items(udhar, key = { it.id }) { item ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Column(Modifier.padding(8.dp)) {
                            Text(stringResource(if (item.kind == "UDHAR_GIVEN") R.string.udhar_given else R.string.udhar_taken))
                            Text("₹" + "%.2f".format(item.amountPaise / 100.0) + " • " + item.status)
                            Text(item.note)
                        }
                    }
                }
                items(transactions, key = { "t-${it.id}" }) { item ->
                    ListItem(headlineContent = { Text(item.kind) }, supportingContent = { Text(item.note) }, trailingContent = { Text("₹" + "%.2f".format(item.amountPaise / 100.0)) })
                }
            }
        }
    }
    if (shareOpen) AlertDialog(onDismissRequest = { shareOpen = false }, title = { Text(stringResource(R.string.party_report_title)) }, text = { Text(shareText) }, confirmButton = { TextButton(onClick = { ShareHelper.shareText(context, "DailyKhata Party Report", shareText); shareOpen = false }) { Text(stringResource(R.string.share)) } }, dismissButton = { TextButton(onClick = { shareOpen = false }) { Text(stringResource(R.string.close)) } })
}
