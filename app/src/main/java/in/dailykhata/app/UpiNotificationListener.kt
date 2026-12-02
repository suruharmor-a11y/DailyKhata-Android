package com.dailykhata.app
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.security.MessageDigest
class UpiNotificationListener:NotificationListenerService() {
 override fun onNotificationPosted(sbn:StatusBarNotification) {
  val pkg=sbn.packageName.lowercase()
  if(listOf("phonepe","google","paytm","bhim","upi").none { pkg.contains(it) }) return
  val ex=sbn.notification.extras
  val text=listOfNotNull(ex.getCharSequence("android.title")?.toString(),ex.getCharSequence("android.text")?.toString()).joinToString(" ")
  val match=Regex("""(?:₹|Rs\.?\s?)([0-9,]+(?:\.[0-9]{1,2})?)""",RegexOption.IGNORE_CASE).find(text) ?: return
  val amount=match.groupValues[1].replace(",","").toBigDecimalOrNull() ?: return
  val fp=MessageDigest.getInstance("SHA-256").digest("$pkg|${sbn.key}|$text".toByteArray()).joinToString("") { "%02x".format(it) }
  CoroutineScope(Dispatchers.IO).launch { KhataDatabase.get(applicationContext).dao().insert(KhataTransaction(amountPaise=amount.movePointRight(2).toLong(),kind="UPI_REVIEW",paymentMode="UPI_REVIEW",note=text.take(200),fingerprint=fp)) }
 }
}
