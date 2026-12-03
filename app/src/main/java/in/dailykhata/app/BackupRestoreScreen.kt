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
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.launch

@Composable
fun BackupRestoreScreen(repository: KhataRepository, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var passphrase by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pendingSnapshot by remember { mutableStateOf<BackupSnapshot?>(null) }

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
                BackupManager.decryptSnapshot(bytes, passphrase)
            }.onSuccess { snapshot -> pendingSnapshot = snapshot; status = "Backup सही है। Restore करने से पहले पुष्टि करें।" }
                .onFailure { status = "Restore असफल: " + (it.message ?: "अमान्य Backup") }
            busy = false
        }
    }

    pendingSnapshot?.let { snapshot ->
        AlertDialog(
            onDismissRequest = { pendingSnapshot = null },
            title = { Text(stringResource(R.string.restore_confirm)) },
            text = { Text(stringResource(R.string.restore_warning,snapshot.transactions.size,snapshot.parties.size)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        busy = true
                        runCatching { repository.restoreBackupSnapshot(snapshot) }
                            .onSuccess { status = "Restore सफल। सभी Backup Records आयात किए गए।"; pendingSnapshot = null }
                            .onFailure { status = "Restore असफल: " + (it.message ?: "डेटा अमान्य") }
                        busy = false
                    }
                }) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = { TextButton(onClick = { pendingSnapshot = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.backup_restore), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(R.string.passphrase_note))
        OutlinedTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            label = { Text(stringResource(R.string.backup_passphrase)) },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            enabled = !busy && passphrase.length >= 10,
            onClick = { saveLauncher.launch("DailyKhata-Backup.dka") },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.save_encrypted_backup)) }
        OutlinedButton(
            enabled = !busy && passphrase.length >= 10,
            onClick = { restoreLauncher.launch(arrayOf("application/octet-stream", "application/*", "*/*")) },
            modifier = Modifier.fillMaxWidth()
        ) { Text(stringResource(R.string.restore_backup)) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.backup_check_note))
    }
}
