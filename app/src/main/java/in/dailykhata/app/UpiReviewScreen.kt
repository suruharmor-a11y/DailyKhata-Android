package com.dailykhata.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
fun UpiReviewScreen(dao: KhataDao, repository: KhataRepository, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val allReviews by dao.observeAllUpiReviews().collectAsStateWithLifecycle(emptyList())
    val appSettings by dao.observeSettings().collectAsStateWithLifecycle(emptyList())
    val speechEnabled = appSettings.firstOrNull { it.key == "speech_alerts" }?.value != "false"
    val scope = rememberCoroutineScope()
    var showHistory by remember { mutableStateOf(false) }
    var actionReview by remember { mutableStateOf<UpiReview?>(null) }
    var actionKind by remember { mutableStateOf("INCOME") }
    var correctedAmount by remember { mutableStateOf("") }
    var correctedParty by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var searchQuery by remember { mutableStateOf("") }
    val pendingReviews = allReviews.filter { it.status == "PENDING" }
    val pendingTotal = pendingReviews.sumOf { it.amountPaise }
    val baseReviews = if (showHistory) allReviews.filter { it.status != "PENDING" } else pendingReviews
    val visibleReviews = baseReviews.filter { review -> searchQuery.isBlank() || review.paymentApp.contains(searchQuery, ignoreCase = true) || review.counterparty.contains(searchQuery, ignoreCase = true) }

    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal=18.dp, vertical=16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.upi_confirm_inbox), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.upi_review_note_long), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column { Text("कुल UPI सूचनाएँ", style = MaterialTheme.typography.labelMedium); Text("${allReviews.size}", style = MaterialTheme.typography.titleLarge) }
                Column { Text("जाँच बाकी", style = MaterialTheme.typography.labelMedium); Text("${pendingReviews.size}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary) }
                Column { Text("कुल राशि", style = MaterialTheme.typography.labelMedium); Text("₹%.2f".format(pendingTotal / 100.0), style = MaterialTheme.typography.titleLarge) }
            }
        }
        OutlinedTextField(value = searchQuery, onValueChange = { searchQuery = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("ऐप या पार्टी खोजें") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showHistory, onClick = { showHistory = false }, label = { Text(stringResource(R.string.pending)) })
            FilterChip(selected = showHistory, onClick = { showHistory = true }, label = { Text(stringResource(R.string.history)) })
        }
        if (visibleReviews.isEmpty()) {
            Text(if (searchQuery.isNotBlank()) "कोई मिलान नहीं मिला।" else if (showHistory) stringResource(R.string.no_settled_upi) else stringResource(R.string.no_pending_upi), modifier = Modifier.padding(16.dp))
        }
        LazyColumn {
            items(visibleReviews, key = { it.id }) { review ->
                Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), shape = RoundedCornerShape(18.dp), elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(review.paymentApp, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Text(stringResource(R.string.amount_label,"%.2f".format(review.amountPaise / 100.0)))
                        if (review.counterparty.isNotBlank()) Text(stringResource(R.string.details_label,review.counterparty))
                        Text(stringResource(R.string.date_label,java.text.SimpleDateFormat("dd-MM-yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(review.createdAt))))
                        if (review.status == "PENDING") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    actionReview = review
                                    actionKind = "INCOME"
                                    correctedAmount = "%.2f".format(review.amountPaise / 100.0)
                                    correctedParty = review.counterparty
                                    error = ""
                                }) { Text(stringResource(R.string.confirm_income)) }
                                Button(onClick = {
                                    actionReview = review
                                    actionKind = "EXPENSE"
                                    correctedAmount = "%.2f".format(review.amountPaise / 100.0)
                                    correctedParty = review.counterparty
                                    error = ""
                                }) { Text(stringResource(R.string.confirm_expense)) }
                                OutlinedButton(onClick = {
                                    scope.launch { runCatching { repository.rejectUpiReview(review.id) }.onFailure { error = it.message ?: "अपडेट नहीं हुआ" } }
                                }) { Text(stringResource(R.string.reject)) }
                            }
                        } else {
                            Text(stringResource(R.string.status_classification,review.status,review.direction))
                        }
                    }
                }
            }
        }
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
    }

    actionReview?.let { review ->
        AlertDialog(
            onDismissRequest = { actionReview = null },
            title = { Text(if (actionKind == "INCOME") stringResource(R.string.confirm_income) else stringResource(R.string.confirm_expense)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.check_details))
                    OutlinedTextField(
                        value = correctedAmount,
                        onValueChange = { correctedAmount = it },
                        label = { Text(stringResource(R.string.correct_amount)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    OutlinedTextField(
                        value = correctedParty,
                        onValueChange = { correctedParty = it },
                        label = { Text(stringResource(R.string.party_details)) }
                    )
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val paise = MoneyInput.parsePaise(correctedAmount)
                    if (paise == null || paise <= 0L) {
                        error = "सही राशि दर्ज करें"
                    } else {
                        scope.launch {
                            runCatching {
                                repository.approveUpiReview(review.id, actionKind, paise, correctedParty)
                            }.onSuccess {
                                if (speechEnabled) TransactionSpeech.speak(context = context, message = if (actionKind == "INCOME") "आय की पुष्टि हुई है। राशि ${paise / 100.0} रुपये। ${correctedParty}" else "खर्च की पुष्टि हुई है। राशि ${paise / 100.0} रुपये। ${correctedParty}")
                                actionReview = null
                                error = ""
                            }.onFailure {
                                error = it.message ?: "UPI Transaction सेव नहीं हुआ"
                            }
                        }
                    }
                }) { Text(stringResource(R.string.confirm_save)) }
            },
            dismissButton = {
                TextButton(onClick = { actionReview = null; error = "" }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
