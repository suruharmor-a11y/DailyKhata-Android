package com.dailykhata.app

import android.content.Context
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

class PinSecurity(context: Context) {
    private val prefs = context.getSharedPreferences("dailykhata_security", Context.MODE_PRIVATE)

    fun hasPin(): Boolean = !prefs.getString("pin_hash", null).isNullOrBlank()

    @Synchronized
    fun setPin(pin: String) {
        require(pin.matches(Regex("[0-9]{4,8}"))) { "PIN 4 से 8 अंकों का होना चाहिए" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt)
        prefs.edit()
            .putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("pin_hash", Base64.encodeToString(hash, Base64.NO_WRAP))
            .putInt("pin_failed_attempts", 0)
            .putLong("pin_lock_until", 0L)
            .apply()
    }

    @Synchronized
    fun verifyPin(pin: String): Boolean {
        if (!hasPin() || !pin.matches(Regex("[0-9]{4,8}"))) return false
        if (System.currentTimeMillis() < prefs.getLong("pin_lock_until", 0L)) return false

        val verified = runCatching {
            val salt = Base64.decode(prefs.getString("pin_salt", null), Base64.NO_WRAP)
            val expected = Base64.decode(prefs.getString("pin_hash", null), Base64.NO_WRAP)
            MessageDigest.isEqual(expected, derive(pin, salt))
        }.getOrDefault(false)

        if (verified) {
            prefs.edit().putInt("pin_failed_attempts", 0).putLong("pin_lock_until", 0L).apply()
            return true
        }

        // Start cooldown after PBKDF2 verification finishes; deriving the hash can be slow on emulators.
        val failedAt = System.currentTimeMillis()
        val attempts = prefs.getInt("pin_failed_attempts", 0) + 1
        val cooldownMillis = when {
            attempts < 5 -> 0L
            attempts == 5 -> 30_000L
            attempts == 6 -> 60_000L
            attempts == 7 -> 5 * 60_000L
            else -> 15 * 60_000L
        }
        prefs.edit().putInt("pin_failed_attempts", attempts)
            .putLong("pin_lock_until", if (cooldownMillis > 0L) failedAt + cooldownMillis else 0L)
            .apply()
        return false
    }

    fun remainingPinLockMillis(): Long =
        (prefs.getLong("pin_lock_until", 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    @Synchronized
    fun removePin() {
        prefs.edit()
            .remove("pin_salt")
            .remove("pin_hash")
            .remove("pin_failed_attempts")
            .remove("pin_lock_until")
            .putBoolean("biometric_enabled", false)
            .remove("biometric_iv")
            .remove("biometric_ciphertext")
            .apply()
        runCatching {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            keyStore.deleteEntry(BIOMETRIC_KEY_ALIAS)
        }
    }

    fun biometricEnabled(): Boolean =
        prefs.getBoolean("biometric_enabled", false) && hasPin() &&
            prefs.getString("biometric_ciphertext", null) != null

    /**
     * Creates a biometric-per-use AES key protected by Android Keystore.
     * The key is invalidated when a new biometric is enrolled.
     */
    fun setBiometricEnabled(enabled: Boolean) {
        if (!enabled) disableBiometric()
        else throw IllegalStateException("Biometric enable करने के लिए prompt authentication जरूरी है")
    }

    fun biometricEnrollmentCipher(): Cipher {
        require(hasPin()) { "पहले PIN सेट करें" }
        return newBiometricCipher(Cipher.ENCRYPT_MODE)
    }

    fun completeBiometricEnrollment(cipher: Cipher) {
        val ciphertext = cipher.doFinal(BIOMETRIC_PROOF)
        prefs.edit()
            .putString("biometric_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("biometric_ciphertext", Base64.encodeToString(ciphertext, Base64.NO_WRAP))
            .putBoolean("biometric_enabled", true)
            .apply()
    }

    fun disableBiometric() {
        prefs.edit().remove("biometric_iv").remove("biometric_ciphertext")
            .putBoolean("biometric_enabled", false).apply()
        runCatching {
            val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            keyStore.deleteEntry(BIOMETRIC_KEY_ALIAS)
        }
    }

    fun biometricCipherForAuthentication(): Cipher {
        check(biometricEnabled()) { "Biometric unlock सक्षम नहीं है" }
        val iv = Base64.decode(prefs.getString("biometric_iv", null), Base64.NO_WRAP)
        return newBiometricCipher(Cipher.DECRYPT_MODE, iv)
    }

    fun verifyBiometricResult(cipher: Cipher?): Boolean {
        if (cipher == null || !biometricEnabled()) return false
        return runCatching {
            val encrypted = Base64.decode(prefs.getString("biometric_ciphertext", null), Base64.NO_WRAP)
            MessageDigest.isEqual(BIOMETRIC_PROOF, cipher.doFinal(encrypted))
        }.getOrDefault(false)
    }

    private fun newBiometricCipher(mode: Int, iv: ByteArray? = null): Cipher {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existingKey = runCatching {
            keyStore.getKey(BIOMETRIC_KEY_ALIAS, null) as? SecretKey
        }.getOrNull()
        val key = existingKey ?: run {
            runCatching { keyStore.deleteEntry(BIOMETRIC_KEY_ALIAS) }
            generateBiometricKey()
        }
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            if (mode == Cipher.ENCRYPT_MODE) init(mode, key)
            else init(mode, key, GCMParameterSpec(128, requireNotNull(iv)))
        }
    }

    private fun generateBiometricKey(): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val builder = KeyGenParameterSpec.Builder(
            BIOMETRIC_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setUserAuthenticationParameters(
                0,
                KeyProperties.AUTH_BIOMETRIC_STRONG
            )
        } else {
            @Suppress("DEPRECATION")
            builder.setUserAuthenticationValidityDurationSeconds(-1)
        }
        generator.init(builder.build())
        return generator.generateKey()
    }

    companion object {
        private const val BIOMETRIC_KEY_ALIAS = "dailykhata_biometric_unlock_v1"
        private val BIOMETRIC_PROOF = "DailyKhata biometric unlock v1".toByteArray(Charsets.UTF_8)
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 150_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

fun enrollBiometric(
    activity: FragmentActivity,
    security: PinSecurity,
    onComplete: () -> Unit,
    onError: (String) -> Unit = {}
) {
    val manager = BiometricManager.from(activity)
    if (manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) != BiometricManager.BIOMETRIC_SUCCESS) {
        onError("इस डिवाइस पर मजबूत Biometric उपलब्ध या नामांकित नहीं है")
        return
    }
    val cipher = try { security.biometricEnrollmentCipher() }
    catch (error: Exception) { onError(error.message ?: "Biometric key नहीं बन सकी"); return }
    val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val authorizedCipher = result.cryptoObject?.cipher
                if (authorizedCipher == null) onError("Biometric crypto verification उपलब्ध नहीं हुआ")
                else runCatching { security.completeBiometricEnrollment(authorizedCipher) }
                    .onSuccess { onComplete() }
                    .onFailure { onError(it.message ?: "Biometric enable नहीं हुआ") }
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_CANCELED) onError(errString.toString())
            }
            override fun onAuthenticationFailed() = onError("Fingerprint पहचान नहीं हुई")
        })
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("DailyKhata Biometric Setup")
        .setSubtitle("Biometric सुरक्षा चालू करने के लिए सत्यापन करें")
        .setNegativeButtonText("रद्द करें")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
}

fun authenticateBiometric(
    activity: FragmentActivity,
    security: PinSecurity,
    onSuccess: () -> Unit,
    onError: (String) -> Unit = {}
) {
    val manager = BiometricManager.from(activity)
    val availability = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG)
    if (availability != BiometricManager.BIOMETRIC_SUCCESS) {
        onError("इस डिवाइस पर मजबूत Biometric उपलब्ध या नामांकित नहीं है")
        return
    }
    val cipher = try {
        security.biometricCipherForAuthentication()
    } catch (error: Exception) {
        security.disableBiometric()
        onError("Biometric key उपलब्ध नहीं है। Settings में इसे फिर से चालू करें।")
        return
    }
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (security.verifyBiometricResult(result.cryptoObject?.cipher)) onSuccess()
                else {
                    security.disableBiometric()
                    onError("Biometric key सत्यापन विफल। Settings में इसे फिर से चालू करें।")
                }
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                    errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                    errorCode != BiometricPrompt.ERROR_CANCELED
                ) onError(errString.toString())
            }
            override fun onAuthenticationFailed() = onError("Fingerprint पहचान नहीं हुई")
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("DailyKhata Unlock")
        .setSubtitle("ऐप खोलने के लिए fingerprint या biometric सत्यापित करें")
        .setNegativeButtonText("PIN इस्तेमाल करें")
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
}

@Composable
fun PinLockScreen(activity: FragmentActivity, onUnlocked: () -> Unit) {
    val security = remember { PinSecurity(activity) }
    var pin by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("DailyKhata", style = MaterialTheme.typography.headlineLarge)
        Text(stringResource(R.string.pin_prompt), style = MaterialTheme.typography.bodyLarge)
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
            label = { Text(stringResource(R.string.pin_label)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                if (security.verifyPin(pin)) onUnlocked()
                else {
                    val remaining = security.remainingPinLockMillis()
                    message = if (remaining > 0L) {
                        "कई गलत प्रयास हुए। ${(remaining + 999L) / 1000L} सेकंड बाद फिर प्रयास करें।"
                    } else activity.getString(R.string.pin_wrong)
                    pin = ""
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        ) { Text(stringResource(R.string.unlock)) }
        if (security.biometricEnabled()) {
            Button(
                onClick = { authenticateBiometric(activity, security, onUnlocked) { message = it } },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) { Text(stringResource(R.string.biometric_unlock)) }
        }
        if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
    }
}
