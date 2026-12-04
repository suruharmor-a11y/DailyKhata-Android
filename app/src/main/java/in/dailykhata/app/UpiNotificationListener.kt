package com.dailykhata.app

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.security.MessageDigest

class UpiNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName.lowercase()
        val app = when {
            pkg.contains("phonepe") -> "PhonePe"
            pkg == "com.google.android.apps.nbu.paisa.user" || pkg.contains("googlepay") -> "Google Pay"
            pkg.contains("paytm") -> "Paytm"
            pkg.contains("bhim") -> "BHIM"
            pkg.contains("upi") -> "UPI"
            else -> return
        }
        val extras = sbn.notification.extras
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val body = extras.getCharSequence("android.text")?.toString().orEmpty()
        val visibleText = "$title $body"
        val match = Regex("""(?:₹|Rs\.?\s?)([0-9,]+(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE).find(visibleText) ?: return
        val amount = match.groupValues[1].replace(",", "").toBigDecimalOrNull() ?: return
        val amountPaise = runCatching { amount.movePointRight(2).longValueExact() }.getOrNull() ?: return
        if (amountPaise <= 0L) return

        // Store only a minimal review record. Never persist notification body or credential-like text.
        val direction = when {
            Regex("(received|credited|got|प्राप्त|जमा हुए|आए)", RegexOption.IGNORE_CASE).containsMatchIn(visibleText) -> "IN"
            Regex("(sent|paid|debited|payment to|भेजे|भुगतान|कटे)", RegexOption.IGNORE_CASE).containsMatchIn(visibleText) -> "OUT"
            else -> "UNKNOWN"
        }
        val safeCounterparty = title.replace(Regex("""[^\p{L}\p{N} ._-]"""), "").trim().take(60)
        val fingerprintInput = "$pkg|${sbn.key}|$amountPaise|${sbn.postTime}"
        val fingerprint = MessageDigest.getInstance("SHA-256")
            .digest(fingerprintInput.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        CoroutineScope(Dispatchers.IO).launch {
            KhataDatabase.get(applicationContext).dao().insertUpiReview(
                UpiReview(
                    fingerprint = fingerprint,
                    amountPaise = amountPaise,
                    direction = direction,
                    counterparty = safeCounterparty,
                    paymentApp = app,
                    createdAt = sbn.postTime,
                    status = "PENDING"
                )
            )
        }
    }
}
