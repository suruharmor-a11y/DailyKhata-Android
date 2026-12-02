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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun UpiReviewScreen(dao: KhataDao, repository: KhataRepository, modifier: Modifier = Modifier) {
    val allReviews by dao.observeAllUpiReviews().collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var showHistory by remember { mutableStateOf(false) }
    var actionReview by remember { mutableStateOf<UpiReview?>(null) }
    var actionKind by remember { mutableStateOf("INCOME") }
    var correctedAmount by remember { mutableStateOf("") }
    var correctedParty by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val visibleReviews = if (showHistory) allReviews.filter { it.status != "PENDING" } else allReviews.filter { it.status == "PENDING" }

    Column(modifier.fillMaxSize().padding(12.dp)) {
        Text("UPI पुष्टि इनबॉक्स", style = MaterialTheme.typography.headlineSmall)
        Text("Notification से मिली राशि पहले समीक्षा में आती है। पुष्टि के बाद ही लेन-देन सेव होगा।")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showHistory, onClick = { showHistory = false }, label = { Text("Pending") })
            FilterChip(selected = showHistory, onClick = { showHistory = true }, label = { Text("History") })
        }
        if (visibleReviews.isEmpty()) {
            Text(if (showHistory) "अभी कोई निपटाया गया UPI रिकॉर्ड नहीं है।" else "कोई Pending Notification नहीं है।", modifier = Modifier.padding(16.dp))
        }
        LazyColumn {
            items(visibleReviews, key = { it.id }) { review ->
                Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(review.paymentApp, style = MaterialTheme.typography.titleMedium)
                        Text("राशि: ₹" + "%.2f".format(review.amountPaise / 100.0))
                        if (review.counterparty.isNotBlank()) Text("विवरण: " + review.counterparty)
                        Text("तिथि: " + java.text.SimpleDateFormat("dd-MM-yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(review.createdAt)))
                        if (review.status == "PENDING") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    actionReview = review
                                    actionKind = "INCOME"
                                    correctedAmount = "%.2f".format(review.amountPaise / 100.0)
                                    correctedParty = review.counterparty
                                    error = ""
                                }) { Text("आय की पुष्टि") }
                                Button(onClick = {
                                    actionReview = review
                                    actionKind = "EXPENSE"
                                    correctedAmount = "%.2f".format(review.amountPaise / 100.0)
                                    correctedParty = review.counterparty
                                    error = ""
                                }) { Text("खर्च की पुष्टि") }
                                OutlinedButton(onClick = {
                                    scope.launch { runCatching { repository.rejectUpiReview(review.id) }.onFailure { error = it.message ?: "अपडेट नहीं हुआ" } }
                                }) { Text("Reject") }
                            }
                        } else {
                            Text("स्थिति: ${review.status} • वर्गीकरण: ${review.direction}")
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
            title = { Text(if (actionKind == "INCOME") "UPI आय की पुष्टि" else "UPI खर्च की पुष्टि") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("राशि और पार्टी का विवरण जाँचें। पुष्टि के बाद ही Financial Entry बनेगी।")
                    OutlinedTextField(
                        value = correctedAmount,
                        onValueChange = { correctedAmount = it },
                        label = { Text("सही राशि ₹") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                    OutlinedTextField(
                        value = correctedParty,
                        onValueChange = { correctedParty = it },
                        label = { Text("पार्टी / विवरण") }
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
                                actionReview = null
                                error = ""
                            }.onFailure {
                                error = it.message ?: "UPI Transaction सेव नहीं हुआ"
                            }
                        }
                    }
                }) { Text("पुष्टि करके सेव करें") }
            },
            dismissButton = {
                TextButton(onClick = { actionReview = null; error = "" }) { Text("रद्द") }
            }
        )
    }
}
