package com.dailykhata.app

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupManager {
    private val gson = Gson()
    private const val ITERATIONS = 310_000
    private const val KEY_BITS = 256
    private const val HEADER_V1 = "DKA1"
    private const val HEADER_V2 = "DKA2"

    private fun deriveKey(passphrase: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    fun encryptJson(rows: List<KhataTransaction>, passphrase: String): ByteArray {
        require(passphrase.length >= 10) { "पासफ्रेज कम से कम 10 अक्षर का होना चाहिए" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        val encrypted = cipher.doFinal(gson.toJson(rows).toByteArray(Charsets.UTF_8))
        return HEADER_V2.toByteArray(Charsets.US_ASCII) + salt + nonce + encrypted
    }

    fun encryptSnapshot(snapshot: BackupSnapshot, passphrase: String): ByteArray {
        require(passphrase.length >= 10) { "पासफ्रेज कम से कम 10 अक्षर का होना चाहिए" }
        snapshot.validate()
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val nonce = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(deriveKey(passphrase, salt), "AES"), GCMParameterSpec(128, nonce))
        val encrypted = cipher.doFinal(gson.toJson(snapshot).toByteArray(Charsets.UTF_8))
        return "DKA3".toByteArray(Charsets.US_ASCII) + salt + nonce + encrypted
    }

    fun decryptSnapshot(data: ByteArray, passphrase: String): BackupSnapshot {
        require(data.size > 32 && String(data.copyOfRange(0, 4), Charsets.US_ASCII) == "DKA3") { "पूर्ण DailyKhata बैकअप फॉर्मेट अमान्य है" }
        val salt = data.copyOfRange(4, 20)
        val nonce = data.copyOfRange(20, 32)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(deriveKey(passphrase, salt), "AES"), GCMParameterSpec(128, nonce))
        val json = cipher.doFinal(data.copyOfRange(32, data.size)).toString(Charsets.UTF_8)
        val snapshot = requireNotNull(gson.fromJson(json, BackupSnapshot::class.java)) { "बैकअप डेटा खाली है" }
        snapshot.validate()
        return snapshot
    }

    fun decryptJson(data: ByteArray, passphrase: String): List<KhataTransaction> {
        require(data.size > 32) { "बैकअप फाइल अधूरी है" }
        val header = String(data.copyOfRange(0, 4), Charsets.US_ASCII)
        require(header == HEADER_V1 || header == HEADER_V2) { "बैकअप फॉर्मेट समर्थित नहीं है" }
        val salt = data.copyOfRange(4, 20)
        val nonce = data.copyOfRange(20, 32)
        val key = if (header == HEADER_V2) deriveKey(passphrase, salt) else {
            // Read-only compatibility for backups created by v0.4.0; new exports always use DKA2.
            MessageDigest.getInstance("SHA-256").digest(passphrase.toByteArray(Charsets.UTF_8) + salt)
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        val json = cipher.doFinal(data.copyOfRange(32, data.size)).toString(Charsets.UTF_8)
        val type = object : TypeToken<List<KhataTransaction>>() {}.type
        return requireNotNull(gson.fromJson<List<KhataTransaction>>(json, type)) { "बैकअप डेटा खाली या अमान्य है" }
            .also { rows -> require(rows.all { it.amountPaise > 0L && it.kind.isNotBlank() && it.paymentMode.isNotBlank() }) { "बैकअप में अमान्य लेन-देन है" } }
    }
}
