package com.dailykhata.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun BackupRestoreScreen(repository: KhataRepository, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var passphrase by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }\n    var pendingSnapshot by remember { mutableStateOf<BackupSnapshot?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            runCatching {
                val snapshot = repository.createBackupSnapshot()
                val bytes = BackupManager.encryptSnapshot(snapshot, passphrase)
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("Backup file नहीं खुली")
            }.onSuccess { status = "Encrypted Backup सफलतापूर्वक सेव हुआ" }
                .onFailure { status = it.message ?: "Backup असफल" }
            busy = false
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Backup file नहीं पढ़ी जा सकी")
                val snapshot = BackupManager.decryptSnapshot(bytes, passphrase)
                repository.restoreBackupSnapshot(snapshot)
            }.onSuccess { snapshot -> pendingSnapshot = snapshot; status = "Backup सही है। Restore करने से पहले पुष्टि करें।" }
                .onFailure { status = "Restore असफल: " + (it.message ?: "अमान्य Backup") }
            busy = false
        }
    }

    pendingSnapshot?.let { snapshot ->
        AlertDialog(
            onDismissRequest = { pendingSnapshot = null },
            title = { Text("Restore की पुष्टि") },
            text = { Text("यह Backup मौजूदा App Data को बदल देगा। Backup में ${snapshot.transactions.size} लेन-देन और ${snapshot.parties.size} पार्टियाँ हैं। क्या Restore करना है?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        busy = true
                        runCatching { repository.restoreBackupSnapshot(snapshot) }
                            .onSuccess { status = "Restore सफल। सभी Backup Records आयात किए गए।"; pendingSnapshot = null }
                            .onFailure { status = "Restore असफल: " + (it.message ?: "डेटा अमान्य") }
                        busy = false
                    }
                }) { Text("Restore करें") }
            },
            dismissButton = { TextButton(onClick = { pendingSnapshot = null }) { Text("रद्द") } }
        )
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Backup और Restore", style = MaterialTheme.typography.headlineSmall)
        Text("अपना मजबूत पासफ्रेज याद रखें। इसके बिना Encrypted Backup नहीं खुलेगा।")
        OutlinedTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            label = { Text("Backup Passphrase") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            enabled = !busy && passphrase.length >= 10,
            onClick = { saveLauncher.launch("DailyKhata-Backup.dka") },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Encrypted Backup सेव करें") }
        OutlinedButton(
            enabled = !busy && passphrase.length >= 10,
            onClick = { restoreLauncher.launch(arrayOf("application/octet-stream", "application/*", "*/*")) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Backup Restore करें") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.primary)
        Text("Restore से पहले Backup की जाँच होगी। गलत पासफ्रेज या अमान्य डेटा पर मौजूदा डेटा नहीं बदलेगा।")
    }
}
