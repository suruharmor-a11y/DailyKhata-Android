package com.dailykhata.app

import android.content.Intent
import androidx.biometric.BiometricManager
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SettingsScreen(onOpenBackup: () -> Unit, onOpenUpi: () -> Unit, onThemeChange: (String) -> Unit = {}, onPinSaved: () -> Unit = {}, modifier: Modifier = Modifier) {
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
    val pinSecurity = remember { PinSecurity(context) }
    var pinSet by remember { mutableStateOf(pinSecurity.hasPin()) }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var securityMessage by remember { mutableStateOf("") }
    var biometricEnabled by remember { mutableStateOf(pinSecurity.biometricEnabled()) }
    val biometricAvailable = BiometricManager.from(context)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    Column(
        modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = java.util.Locale.getDefault().language == "hi",
                        onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("hi")) },
                        label = { Text(stringResource(R.string.hindi)) }
                    )
                    FilterChip(
                        selected = java.util.Locale.getDefault().language == "en",
                        onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en")) },
                        label = { Text(stringResource(R.string.english)) }
                    )
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.app_lock_biometric), style = MaterialTheme.typography.titleMedium)
                if (!pinSet) {
                    Text(stringResource(R.string.pin_create_hint))
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) newPin = it },
                        label = { Text(stringResource(R.string.new_pin)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = confirmPin,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) confirmPin = it },
                        label = { Text(stringResource(R.string.confirm_pin)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = {
                        runCatching {
                            require(newPin == confirmPin) { "दोनों PIN एक जैसे होने चाहिए" }
                            pinSecurity.setPin(newPin)
                        }.onSuccess {
                            pinSet = true
                            securityMessage = "PIN lock सक्रिय है"
                            onPinSaved()
                        }.onFailure { securityMessage = it.message ?: "PIN सेव नहीं हुआ" }
                    }, enabled = newPin.length >= 4 && confirmPin.length >= 4) {
                        Text(stringResource(R.string.enable_pin_lock))
                    }
                } else {
                    Text(stringResource(R.string.pin_enabled))
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.biometric_unlock))
                            Text(
                                if (biometricAvailable) stringResource(R.string.biometric_available)
                                else stringResource(R.string.biometric_unavailable),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Switch(
                            checked = biometricEnabled,
                            enabled = biometricAvailable,
                            onCheckedChange = {
                                biometricEnabled = it
                                pinSecurity.setBiometricEnabled(it)
                            }
                        )
                    }
                }
                if (securityMessage.isNotBlank()) Text(securityMessage, color = MaterialTheme.colorScheme.primary)
            }
        }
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
