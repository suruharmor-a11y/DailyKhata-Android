package com.dailykhata.app

import android.content.Intent
import androidx.biometric.BiometricManager
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(onOpenBackup: () -> Unit, onOpenUpi: () -> Unit, onThemeChange: (String) -> Unit = {}, onPinSaved: () -> Unit = {}, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val dao = remember { KhataDatabase.get(context).dao() }
    val transactions by dao.observeAll().collectAsStateWithLifecycle(emptyList())
    val udharRecords by dao.observeAllUdhar().collectAsStateWithLifecycle(emptyList())
    val repayments by dao.observeAllRepayments().collectAsStateWithLifecycle(emptyList())
    val parties by dao.observeParties().collectAsStateWithLifecycle(emptyList())
    val settings by KhataDatabase.get(context).dao().observeSettings().collectAsStateWithLifecycle(emptyList())
    val selectedTheme = settings.firstOrNull { it.key == "theme" }?.value ?: "dark"
    val speechEnabled = settings.firstOrNull { it.key == "speech_alerts" }?.value != "false"
    val settingsScope = rememberCoroutineScope()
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
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var securityMessage by remember { mutableStateOf("") }
    var biometricEnabled by remember { mutableStateOf(pinSecurity.biometricEnabled()) }
    val biometricAvailable = BiometricManager.from(context)
        .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineMedium)
        val cloud = remember { DailyKhataCloud(context) }
        var cloudLoggedIn by remember { mutableStateOf(cloud.hasSession()) }
        var cloudPhone by remember { mutableStateOf(cloud.phone()) }
        var cloudOtp by remember { mutableStateOf("") }
        var otpRequested by remember { mutableStateOf(false) }
        var cloudBusy by remember { mutableStateOf(false) }
        var cloudMessage by remember { mutableStateOf("मोबाइल नंबर से सुरक्षित लॉगिन और क्लाउड बैकअप") }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DailyKhata Cloud Sync", style = MaterialTheme.typography.titleMedium)
                Text("मोबाइल नंबर और SMS OTP से लॉगिन करें।")
                if (!cloudLoggedIn) {
                    OutlinedTextField(
                        value = cloudPhone,
                        onValueChange = { cloudPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(16) },
                        label = { Text("मोबाइल नंबर (+91)") },
                        placeholder = { Text("9876543210") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (otpRequested) {
                        OutlinedTextField(
                            value = cloudOtp,
                            onValueChange = { cloudOtp = it.filter(Char::isDigit).take(8) },
                            label = { Text("SMS से प्राप्त OTP") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            enabled = !cloudBusy && cloudOtp.length >= 4,
                            onClick = {
                                cloudBusy = true
                                settingsScope.launch {
                                    runCatching { cloud.verifyPhoneOtp(cloudPhone, cloudOtp) }
                                        .onSuccess { cloudMessage = it; cloudLoggedIn = true; cloudOtp = "" }
                                        .onFailure { cloudMessage = it.message ?: "OTP सत्यापन विफल" }
                                    cloudBusy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (cloudBusy) "सत्यापन हो रहा है…" else "OTP सत्यापित करें और लॉगिन") }
                        TextButton(
                            enabled = !cloudBusy,
                            onClick = {
                                cloudBusy = true
                                settingsScope.launch {
                                    runCatching { cloud.requestPhoneOtp(cloudPhone) }
                                        .onSuccess { cloudMessage = "नया OTP भेजने का अनुरोध किया गया" }
                                        .onFailure { cloudMessage = it.message ?: "OTP दोबारा नहीं भेजा गया" }
                                    cloudBusy = false
                                }
                            }
                        ) { Text("OTP दोबारा भेजें") }
                    } else {
                        Button(
                            enabled = !cloudBusy && cloudPhone.filter(Char::isDigit).length >= 10,
                            onClick = {
                                cloudBusy = true
                                settingsScope.launch {
                                    runCatching { cloud.requestPhoneOtp(cloudPhone) }
                                        .onSuccess { otpRequested = true; cloudMessage = "SMS OTP भेजा गया। अपना संदेश देखें।" }
                                        .onFailure { cloudMessage = it.message ?: "OTP भेजना विफल" }
                                    cloudBusy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (cloudBusy) "OTP भेजा जा रहा है…" else "SMS OTP भेजें") }
                    }
                } else {
                    Text("लॉगिन मोबाइल: ${cloud.phone()}")
                    Button(enabled = !cloudBusy, onClick = {
                        cloudBusy = true
                        settingsScope.launch {
                            runCatching { cloud.sync(KhataRepository(KhataDatabase.get(context))) }
                                .onSuccess { cloudMessage = it }
                                .onFailure { cloudMessage = it.message ?: "क्लाउड बैकअप विफल" }
                            cloudBusy = false
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (cloudBusy) "सिंक हो रहा है…" else "अभी क्लाउड बैकअप करें") }
                    OutlinedButton(onClick = { cloud.signOut(); cloudLoggedIn = false; otpRequested = false; cloudOtp = ""; cloudMessage = "लॉगआउट हो गया" }, modifier = Modifier.fillMaxWidth()) { Text("लॉगआउट") }
                }
                Text(cloudMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DailyKhata Cloud Sync", style = MaterialTheme.typography.titleMedium)
                Text("आपका डेटा आपके अपने DailyKhata खाते में सुरक्षित रहेगा।")
                if (!cloudLoggedIn) {
                    OutlinedTextField(value = cloudEmail, onValueChange = { cloudEmail = it }, label = { Text("ईमेल") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cloudPassword, onValueChange = { cloudPassword = it }, label = { Text("पासवर्ड (कम से कम 6 अक्षर)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !cloudCreate, onClick = { cloudCreate = false }, label = { Text("लॉगिन") })
                        FilterChip(selected = cloudCreate, onClick = { cloudCreate = true }, label = { Text("नया खाता") })
                    }
                    Button(enabled = !cloudBusy && cloudEmail.isNotBlank() && cloudPassword.length >= 6, onClick = {
                        cloudBusy = true
                        settingsScope.launch {
                            runCatching { cloud.authenticate(cloudEmail, cloudPassword, cloudCreate) }
                                .onSuccess { cloudMessage = it; cloudLoggedIn = true; cloudPassword = "" }
                                .onFailure { cloudMessage = it.message ?: "क्लाउड लॉगिन विफल" }
                            cloudBusy = false
                        }
                    }) { Text(if (cloudBusy) "कृपया प्रतीक्षा करें…" else if (cloudCreate) "खाता बनाएँ" else "लॉगिन करें") }
                } else {
                    Text("लॉगिन: ${cloud.email()}")
                    Button(enabled = !cloudBusy, onClick = {
                        cloudBusy = true
                        settingsScope.launch {
                            runCatching { cloud.sync(KhataRepository(KhataDatabase.get(context))) }
                                .onSuccess { cloudMessage = it }
                                .onFailure { cloudMessage = it.message ?: "क्लाउड बैकअप विफल" }
                            cloudBusy = false
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (cloudBusy) "सिंक हो रहा है…" else "अभी क्लाउड बैकअप करें") }
                    OutlinedButton(onClick = { cloud.signOut(); cloudLoggedIn = false; cloudMessage = "लॉगआउट हो गया" }, modifier = Modifier.fillMaxWidth()) { Text("लॉगआउट") }
                }
                Text(cloudMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) { Text(stringResource(R.string.speech_alerts), style = MaterialTheme.typography.titleMedium); Text(stringResource(R.string.speech_alerts_note), style = MaterialTheme.typography.bodySmall) }
                Switch(checked = speechEnabled, onCheckedChange = { enabled -> settingsScope.launch { dao.putSetting(AppSetting("speech_alerts", enabled.toString())) } })
            }
        }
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
                            newPin = ""
                            confirmPin = ""
                            securityMessage = "PIN lock सक्रिय है"
                            onPinSaved()
                        }.onFailure { securityMessage = it.message ?: "PIN सेव नहीं हुआ" }
                    }, enabled = newPin.length >= 4 && confirmPin.length >= 4) {
                        Text(stringResource(R.string.enable_pin_lock))
                    }
                } else {
                    Text(stringResource(R.string.pin_enabled))
                    OutlinedButton(onClick = onPinSaved, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.lock_now))
                    }
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) currentPin = it },
                        label = { Text(stringResource(R.string.current_pin)) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = currentPin.isNotBlank() && newPin.length >= 4 && confirmPin.length >= 4,
                            onClick = {
                                runCatching {
                                    require(pinSecurity.verifyPin(currentPin)) { "वर्तमान PIN गलत है" }
                                    require(newPin == confirmPin) { "दोनों PIN एक जैसे होने चाहिए" }
                                    pinSecurity.setPin(newPin)
                                }.onSuccess {
                                    currentPin = ""
                                    newPin = ""
                                    confirmPin = ""
                                    securityMessage = "PIN सफलतापूर्वक बदला गया"
                                }.onFailure { securityMessage = it.message ?: "PIN नहीं बदला गया" }
                            }
                        ) { Text(stringResource(R.string.change_pin)) }
                        OutlinedButton(
                            enabled = currentPin.isNotBlank(),
                            onClick = {
                                if (pinSecurity.verifyPin(currentPin)) {
                                    pinSecurity.removePin()
                                    pinSet = false
                                    biometricEnabled = false
                                    currentPin = ""
                                    newPin = ""
                                    confirmPin = ""
                                    securityMessage = "PIN lock बंद किया गया"
                                } else securityMessage = "वर्तमान PIN गलत है"
                            }
                        ) { Text(stringResource(R.string.disable_pin)) }
                    }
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
                            onCheckedChange = { enabled ->
                                if (!enabled) {
                                    pinSecurity.setBiometricEnabled(false)
                                    biometricEnabled = false
                                } else {
                                    val host = context as? androidx.fragment.app.FragmentActivity
                                    if (host == null) {
                                        securityMessage = "Biometric setup के लिए Activity उपलब्ध नहीं है"
                                    } else {
                                        enrollBiometric(
                                            host,
                                            pinSecurity,
                                            onComplete = {
                                                biometricEnabled = true
                                                securityMessage = "Biometric सुरक्षा चालू है"
                                            },
                                            onError = { error ->
                                                biometricEnabled = false
                                                securityMessage = error
                                            }
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
                if (securityMessage.isNotBlank()) Text(securityMessage, color = MaterialTheme.colorScheme.primary)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.appearance), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.choose_theme))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = selectedTheme == "dark", onClick = { onThemeChange("dark") }, label = { Text(stringResource(R.string.dark)) })
                    FilterChip(selected = selectedTheme == "light", onClick = { onThemeChange("light") }, label = { Text(stringResource(R.string.light)) })
                    FilterChip(selected = selectedTheme == "system", onClick = { onThemeChange("system") }, label = { Text(stringResource(R.string.system)) })
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.notification_access), style = MaterialTheme.typography.titleMedium)
                Text(if (notificationAccess) stringResource(R.string.active) else stringResource(R.string.not_allowed))
                OutlinedButton(
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (notificationAccess) stringResource(R.string.change_permission) else stringResource(R.string.enable_notification_access)) }
                Text(stringResource(R.string.upi_notifications_note),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.upi_review_inbox), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.upi_review_note))
                OutlinedButton(onClick = onOpenUpi, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.open_upi_inbox))
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.backup_restore), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.backup_note))
                Button(onClick = onOpenBackup, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.open_backup))
                }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.data_management), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.transactions_label, transactions.size + udharRecords.size + repayments.size))
                Text(stringResource(R.string.parties_label,parties.size))
                Text(stringResource(R.string.room_storage_note))
                OutlinedButton(onClick = { showDataInfo = true }) { Text(stringResource(R.string.data_security_info)) }
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.app_information), style = MaterialTheme.typography.titleMedium)
                Text("DailyKhata")
                Text(stringResource(R.string.app_version, version))
                Text(stringResource(R.string.package_name, context.packageName), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(intent)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.android_app_info)) }
            }
        }
    }

    if (showDataInfo) {
        AlertDialog(
            onDismissRequest = { showDataInfo = false },
            title = { Text(stringResource(R.string.your_data)) },
            text = { Text(stringResource(R.string.data_privacy_text)) },
            confirmButton = {
                TextButton(onClick = { showDataInfo = false }) { Text(stringResource(R.string.close)) }
            }
        )
    }
}
