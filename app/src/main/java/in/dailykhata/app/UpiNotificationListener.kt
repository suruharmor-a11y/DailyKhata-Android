package com.dailykhata.app

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.Locale

/** Captures supported payment-app notifications as unverified review suggestions. */
class UpiNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val pkg = sbn.packageName.lowercase(Locale.ROOT)
        val app = when {
            pkg.contains("phonepe") -> "PhonePe"
            pkg.contains("nbu.paisa") || pkg.contains("googlepay") -> "Google Pay"
            pkg.contains("paytm") -> "Paytm"
            pkg.contains("bhim") || pkg == "in.org.npci.upiapp" -> "BHIM"
            pkg.contains("amazon") && pkg.contains("shopping") -> "Amazon Pay"
            pkg.contains("dreamplug") -> "CRED"
            pkg.contains("freecharge") -> "Freecharge"
            else -> return
        }
        val extras = sbn.notification.extras
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val body = extras.getCharSequence("android.text")?.toString().orEmpty()
        val visibleText = "$title $body"
        val amountMatch = Regex(
            """(?:₹|INR\s?|Rs\.?\s?)([0-9,]+(?:\.[0-9]{1,2})?)""",
            RegexOption.IGNORE_CASE
        ).find(visibleText) ?: return
        val amount = amountMatch.groupValues[1].replace(",", "").toBigDecimalOrNull() ?: return
        val amountPaise = runCatching { amount.movePointRight(2).longValueExact() }.getOrNull() ?: return
        if (amountPaise <= 0L) return

        val direction = when {
            Regex("(received|credited|deposited|refund|added to|प्राप्त|जमा|मिले|वापस)", RegexOption.IGNORE_CASE)
                .containsMatchIn(visibleText) -> "IN"
            Regex("(sent|paid|debited|payment to|transferred|भेजा|भुगतान|कटा|भेजे)", RegexOption.IGNORE_CASE)
                .containsMatchIn(visibleText) -> "OUT"
            else -> "UNKNOWN"
        }
        val safeCounterparty = title.replace(Regex("""[^\p{L}\p{N} ._-]"""), "").trim().take(60)
        val fingerprintInput = pkg + "|" + sbn.key + "|" + amountPaise + "|" + direction + "|" + sbn.postTime
        val fingerprint = MessageDigest.getInstance("SHA-256")
            .digest(fingerprintInput.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val dao = KhataDatabase.get(applicationContext).dao()
                val insertedId = dao.insertUpiReview(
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
                if (insertedId > 0L) {
                    val speechEnabled = dao.allSettings()
                        .firstOrNull { it.key == "speech_alerts" }?.value != "false"
                    if (speechEnabled) {
                        val rupees = amount.stripTrailingZeros().toPlainString()
                        val message = when (direction) {
                            "IN" -> "$app पर $rupees रुपये प्राप्त होने का नोटिफिकेशन आया है। बैंक खाते में पुष्टि करें।"
                            "OUT" -> "$app से $rupees रुपये का भुगतान भेजने का नोटिफिकेशन आया है। बैंक खाते में पुष्टि करें।"
                            else -> "$app पर $rupees रुपये का UPI नोटिफिकेशन आया है। कृपया जाँच करें।"
                        }
                        TransactionSpeech.speak(applicationContext, message)
                    }
                }
            }
        }
    }
}
