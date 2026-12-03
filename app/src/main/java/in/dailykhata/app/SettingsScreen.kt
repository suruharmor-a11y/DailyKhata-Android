package com.dailykhata.app

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsScreen(onOpenBackup: () -> Unit, onOpenUpi: () -> Unit, onThemeChange: (String) -> Unit = {}, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val transactions by KhataDatabase.get(context).dao().observeAll().collectAsStateWithLifecycle(emptyList())
    val parties by KhataDatabase.get(context).dao().observeParties().collectAsStateWithLifecycle(emptyList())
    val settings by KhataDatabase.get(context).dao().observeSettings().collectAsStateWithLifecycle(emptyList())
    val selectedTheme = settings.firstOrNull { it.key == "theme" }?.value ?: "dark"
    val enabledListeners = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    ).orEmpty()
    val notificationAccess = enabledListeners.split(':').any { component ->
        component.startsWith(context.packageName + "/")
    }
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "Unknown"
        }.getOrDefault("Unknown")
    }
    var showDataInfo by remember { mutableStateOf(false) }

    Column(
        modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("सेटिंग्स", style = MaterialTheme.typography.headlineMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Text("ऐप की रंग-थीम चुनें")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedTheme == "dark", onClick = { onThemeChange("dark") }, label = { Text("Dark") })
                    FilterChip(selected = selectedTheme == "light", onClick = { onThemeChange("light") }, label = { Text("Light") })
                    FilterChip(selected = selectedTheme == "system", onClick = { onThemeChange("system") }, label = { Text("System") })
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Notification Access", style = MaterialTheme.typography.titleMedium)
                Text(if (notificationAccess) "सक्रिय" else "अभी अनुमति नहीं दी गई")
                OutlinedButton(
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (notificationAccess) "अनुमति सेटिंग बदलें" else "Notification Access चालू करें") }
                Text("UPI सूचनाएँ केवल Review Inbox में आएँगी। आपकी पुष्टि के बिना कोई लेन-देन सेव नहीं होगा।",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("UPI Review Inbox", style = MaterialTheme.typography.titleMedium)
                Text("UPI notifications पहले review होंगी; आपकी पुष्टि के बिना ledger में entry नहीं बनेगी।")
                OutlinedButton(onClick = onOpenUpi, modifier = Modifier.fillMaxWidth()) {
                    Text("UPI Inbox खोलें")
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Backup और Restore", style = MaterialTheme.typography.titleMedium)
                Text("पासफ्रेज से encrypted backup बनाएं या पुराने backup को restore करें।")
                Button(onClick = onOpenBackup, modifier = Modifier.fillMaxWidth()) {
                    Text("Backup / Restore खोलें")
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Data Management", style = MaterialTheme.typography.titleMedium)
                Text("लेन-देन: ${transactions.size}")
                Text("पार्टियाँ: ${parties.size}")
                Text("डेटा इस डिवाइस के Room Database में रखा जाता है।")
                OutlinedButton(onClick = { showDataInfo = true }) { Text("डेटा सुरक्षा जानकारी") }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("App Information", style = MaterialTheme.typography.titleMedium)
                Text("DailyKhata")
                Text("Version: $version")
                Text("Package: ${context.packageName}", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Android App Info खोलें") }
            }
        }
    }

    if (showDataInfo) {
        AlertDialog(
            onDismissRequest = { showDataInfo = false },
            title = { Text("आपका डेटा") },
            text = { Text("डेटा इस फोन के निजी App Storage में रहता है। App हटाने से पहले Backup बनाएं। Restore मौजूदा डेटा को बदलता है और उसके लिए अलग पुष्टि ली जाती है।") },
            confirmButton = {
                TextButton(onClick = { showDataInfo = false }) { Text("ठीक है") }
            }
        )
    }
}
