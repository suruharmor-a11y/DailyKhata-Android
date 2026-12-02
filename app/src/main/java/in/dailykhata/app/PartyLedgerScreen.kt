package com.dailykhata.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun PartyLedgerScreen(dao: KhataDao, modifier: Modifier = Modifier) {
    val parties by dao.observeParties().collectAsStateWithLifecycle(emptyList())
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
        Text("पार्टी लेजर", style = MaterialTheme.typography.headlineSmall)
        if (parties.isEmpty()) {
            Text("पहले पार्टी स्क्रीन से नई पार्टी जोड़ें।", modifier = Modifier.padding(16.dp))
        } else {
            parties.forEach { party ->
                FilterChip(selected = selected?.id == party.id, onClick = { selectedId = party.id }, label = { Text(party.name) })
            }
            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text(selected?.name.orEmpty(), style = MaterialTheme.typography.titleLarge)
                    Text("कुल उधार दिया: ₹" + "%.2f".format(given / 100.0))
                    Text("कुल उधार लिया: ₹" + "%.2f".format(taken / 100.0))
                    Text("कुल वसूली: ₹" + "%.2f".format(recovered / 100.0))
                    Text("कुल भुगतान: ₹" + "%.2f".format(paid / 100.0))
                    Text("वर्तमान Receivable: ₹" + "%.2f".format((given - recovered) / 100.0))
                    Text("वर्तमान Payable: ₹" + "%.2f".format((taken - paid) / 100.0))
                    Text("Net Balance: ₹" + "%.2f".format(((given - recovered) - (taken - paid)) / 100.0), style = MaterialTheme.typography.titleMedium)
                }
            }
            Text("उधार इतिहास", style = MaterialTheme.typography.titleMedium)
            LazyColumn {
                items(udhar, key = { it.id }) { item ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Column(Modifier.padding(8.dp)) {
                            Text(if (item.kind == "UDHAR_GIVEN") "उधार दिया" else "उधार लिया")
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
}
