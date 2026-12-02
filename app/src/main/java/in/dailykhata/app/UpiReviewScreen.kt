package com.dailykhata.app

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

@Composable
fun UpiReviewScreen(dao: KhataDao, repository: KhataRepository, modifier: Modifier = Modifier) {
    val reviews by dao.observePendingUpiReviews().collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxSize().padding(12.dp)) {
        Text("UPI पुष्टि इनबॉक्स", style = MaterialTheme.typography.headlineSmall)
        Text("हर भुगतान को सेव करने से पहले आय या खर्च चुनें।")
        if (reviews.isEmpty()) Text("कोई Pending Notification नहीं है।", modifier = Modifier.padding(16.dp))
        LazyColumn {
            items(reviews, key = { it.id }) { review ->
                Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(review.paymentApp, style = MaterialTheme.typography.titleMedium)
                        Text("राशि: ₹" + "%.2f".format(review.amountPaise / 100.0))
                        if (review.counterparty.isNotBlank()) Text("विवरण: " + review.counterparty)
                        Text("तिथि: " + java.text.SimpleDateFormat("dd-MM-yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(review.createdAt)))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                scope.launch {
                                    repository.approveUpiReview(review.id, "INCOME")
                                }
                            }) { Text("आय") }
                            Button(onClick = {
                                scope.launch {
                                    repository.approveUpiReview(review.id, "EXPENSE")
                                }
                            }) { Text("खर्च") }
                            OutlinedButton(onClick = {
                                scope.launch { repository.rejectUpiReview(review.id) }
                            }) { Text("रद्द") }
                        }
                    }
                }
            }
        }
    }
}
